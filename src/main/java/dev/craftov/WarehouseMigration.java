package dev.craftov;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.limited.LimitedStorage;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.storage.StorageRepository;
import com.refinedmods.refinedstorage.common.storage.StorageRepositoryImpl;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.IOUtilities;

final class WarehouseMigration {
    private static final String FILE = "craftov_warehouse_migration.dat";
    private record Slot(BlockPos pos, int index, ItemStack stack) {}
    private record Plan(List<Slot> slots, List<UUID> diskIds) {}

    static void run(ServerLevel level, RaidConfig.Base base, TeamData team) throws IOException {
        if (team.baseStorageUpdated) return;
        Path data = level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
        Files.createDirectories(data);
        Path journal = data.resolve(FILE);
        Plan plan;
        if (Files.exists(journal)) {
            plan = read(level, base.origin(), journal);
        } else {
            var slots = snapshot(level, base.origin());
            int disks = Math.max(2, Math.toIntExact(Math.ceilDiv(countSlots(merge(slots)), StorageDisk.LARGE_SLOTS)));
            var ids = new ArrayList<UUID>(disks);
            for (int i = 0; i < disks; i++) ids.add(UUID.randomUUID());
            plan = new Plan(slots, ids);
            write(level, base.origin(), journal, plan);
        }

        var groups = merge(plan.slots());
        var diskContents = split(groups, plan.diskIds().size());
        var repository = RefinedStorageApi.INSTANCE.getStorageRepository(level);
        int columns = BaseStorage.galleryColumns(plan.diskIds().size());
        var rack = BaseStorage.rack(base, columns);
        var containers = validateSources(level, plan.slots());
        rack.check(level, warehouseContainers(level, base.origin()));

        // Commit the exact contents under the journaled IDs before touching a source slot.
        writeDisks(repository, plan.diskIds(), diskContents);
        verifyDisks(repository, plan.diskIds(), diskContents);
        level.getDataStorage().save();
        IOUtilities.waitUntilIOWorkerComplete();
        var saved = savedData(level, StorageRepositoryImpl.NAME);
        verifyDisks(new StorageRepositoryImpl(saved, level.registryAccess()), plan.diskIds(), diskContents);

        Set<BlockPos> changed = new LinkedHashSet<>(rack.blocks().keySet());
        changed.addAll(containers.keySet());
        for (var slot : plan.slots()) {
            var container = containers.get(slot.pos());
            if (container == null || container.getItem(slot.index()).isEmpty()) continue;
            container.removeItemNoUpdate(slot.index());
            if (!container.getItem(slot.index()).isEmpty()) {
                throw new IllegalStateException("Could not clear warehouse source at " + slot.pos() + " slot " + slot.index());
            }
        }
        containers.values().forEach(Container::setChanged);
        retireStockContainers(level, base.origin(), changed);
        rack.install(level);
        mountDisks(level, rack, plan.diskIds());
        for (var pos : changed) level.getChunkAt(pos).setUnsaved(true);
        level.save(null, true, false);
        verifyChunks(level, changed);

        team.boughtStorageDisks = 0;
        team.storageGalleryColumns = columns;
        team.baseStorageUpdated = true;
        team.setDirty();
        level.getDataStorage().save();
        IOUtilities.waitUntilIOWorkerComplete();
        if (!savedData(level, "craftov_team").getBoolean("baseStorageUpdated")) {
            throw new IOException("Could not persist Craftov warehouse migration completion");
        }
        // Reading saved data queues a NeoForge directory scan that can still see the journal.
        IOUtilities.waitUntilIOWorkerComplete();
        Files.deleteIfExists(journal);
        Craftov.LOG.info("Initialized Craftov warehouse with {} 54-slot disks and {} migrated slots",
                plan.diskIds().size(), countSlots(groups));
    }

    private static List<BlockPos> warehouseContainers(ServerLevel level, BlockPos origin) {
        var result = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(origin.offset(1, 1, 7), origin.offset(10, 6, 23))) {
            if (level.getBlockEntity(pos) instanceof Container) result.add(pos.immutable());
        }
        return result;
    }

    private static List<Slot> snapshot(ServerLevel level, BlockPos origin) {
        var slots = new ArrayList<Slot>();
        for (var pos : warehouseContainers(level, origin)) {
            // Each half of a double chest is its own block entity and appears here once.
            var container = (Container) level.getBlockEntity(pos);
            for (int index = 0; index < container.getContainerSize(); index++) {
                var stack = container.getItem(index);
                if (!stack.isEmpty()) slots.add(new Slot(pos, index, stack.copy()));
            }
        }
        return slots;
    }

    private static Map<BlockPos, Container> validateSources(ServerLevel level, List<Slot> slots) {
        var containers = new LinkedHashMap<BlockPos, Container>();
        for (var slot : slots) {
            BlockEntity entity = level.getBlockEntity(slot.pos());
            if (!(entity instanceof Container container)) continue;
            if (slot.index() < 0 || slot.index() >= container.getContainerSize()) {
                throw new IllegalStateException("Invalid warehouse migration source slot at " + slot.pos());
            }
            var item = container.getItem(slot.index());
            if (!item.isEmpty() && !ItemStack.matches(item, slot.stack())) {
                throw new IllegalStateException("Warehouse migration source changed at " + slot.pos() + " slot " + slot.index());
            }
            containers.put(slot.pos(), container);
        }
        return containers;
    }

    private static Map<ItemResource, Long> merge(List<Slot> slots) {
        var result = new LinkedHashMap<ItemResource, Long>();
        for (var slot : slots) result.merge(ItemResource.ofItemStack(slot.stack()), (long) slot.stack().getCount(), Math::addExact);
        return result;
    }

    static long countSlots(Map<ItemResource, Long> groups) {
        return groups.entrySet().stream().mapToLong(entry -> StackDiskStorage.slots(entry.getKey(), entry.getValue())).sum();
    }

    static List<List<ResourceAmount>> split(Map<ItemResource, Long> groups, int disks) {
        var result = new ArrayList<List<ResourceAmount>>(disks);
        for (int disk = 0; disk < disks; disk++) result.add(new ArrayList<>());
        int disk = 0;
        long free = StorageDisk.LARGE_SLOTS;
        for (var group : groups.entrySet()) {
            var item = group.getKey();
            int limit = StackDiskStorage.stackSize(item);
            long remaining = group.getValue();
            while (remaining > 0) {
                if (free == 0) {
                    disk++;
                    free = StorageDisk.LARGE_SLOTS;
                }
                long amount = Math.min(remaining, free * limit);
                result.get(disk).add(new ResourceAmount(item, amount));
                remaining -= amount;
                free -= StackDiskStorage.slots(item, amount);
            }
        }
        return result;
    }

    private static void writeDisks(StorageRepository repository, List<UUID> ids, List<List<ResourceAmount>> contents) {
        for (int i = 0; i < ids.size(); i++) {
            var id = ids.get(i);
            if (repository.get(id).isPresent()) continue;
            var storage = StackDiskStorage.TYPE.create((long) StorageDisk.LARGE_SLOTS, repository::markAsChanged);
            for (var entry : contents.get(i)) {
                if (storage.insert(entry.resource(), entry.amount(), Action.EXECUTE, Actor.EMPTY) != entry.amount()) {
                    throw new IllegalStateException("Migrated items would not fit on disk " + id);
                }
            }
            repository.set(id, storage);
        }
    }

    private static void verifyDisks(StorageRepository repository, List<UUID> ids, List<List<ResourceAmount>> contents) {
        for (int i = 0; i < ids.size(); i++) {
            var disk = repository.get(ids.get(i)).orElseThrow();
            if (disk.getType() != StackDiskStorage.TYPE || !(disk instanceof LimitedStorage limited)
                    || limited.getCapacity() != StorageDisk.LARGE_SLOTS || !List.copyOf(disk.getAll()).equals(contents.get(i))) {
                throw new IllegalStateException("Could not verify migration disk " + ids.get(i));
            }
        }
    }

    private static void mountDisks(ServerLevel level, BaseStorage.Rack rack, List<UUID> ids) {
        for (int index = 0; index < ids.size(); index++) {
            var drive = rack.drive(level, index);
            var inventory = drive.getDiskInventory();
            int slot = index % BaseStorage.DISKS_PER_DRIVE;
            var disk = new ItemStack(Craftov.LARGE_STORAGE_DISK.get());
            disk.set(StorageDisk.diskId(), ids.get(index));
            var existing = inventory.getItem(slot);
            if (!existing.isEmpty() && !ItemStack.matches(existing, disk)) {
                throw new IllegalStateException("A different disk occupies a migration slot at " + drive.getBlockPos());
            }
            if (existing.isEmpty()) inventory.setItem(slot, disk);
            drive.setChanged();
        }
    }

    private static void retireStockContainers(ServerLevel level, BlockPos origin, Set<BlockPos> changed) {
        for (int z : new int[]{10, 14, 18}) {
            for (int x : new int[]{2, 3, 7, 8}) retire(level, origin.offset(x, 1, z), Blocks.CHEST, changed);
        }
        for (int x : new int[]{1, 9}) retire(level, origin.offset(x, 1, 21), Blocks.BARREL, changed);
        for (int x : new int[]{3, 4, 6, 7}) retire(level, origin.offset(x, 4, 23), Blocks.BARREL, changed);
    }

    private static void retire(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.Block block, Set<BlockPos> changed) {
        if (level.getBlockState(pos).is(block) && level.getBlockEntity(pos) instanceof Container container && container.isEmpty()) {
            level.removeBlock(pos, false);
            changed.add(pos);
        }
    }

    private static void verifyChunks(ServerLevel level, Set<BlockPos> changed) throws IOException {
        var byChunk = new HashMap<ChunkPos, Map<BlockPos, CompoundTag>>();
        for (var pos : changed) {
            var chunk = new ChunkPos(pos);
            var tiles = byChunk.get(chunk);
            if (tiles == null) {
                var root = level.getChunkSource().chunkMap.read(chunk).join()
                        .orElseThrow(() -> new IOException("Could not read saved warehouse chunk " + chunk));
                tiles = new HashMap<>();
                for (Tag tag : root.getList("block_entities", Tag.TAG_COMPOUND)) {
                    var tile = (CompoundTag) tag;
                    tiles.put(new BlockPos(tile.getInt("x"), tile.getInt("y"), tile.getInt("z")), tile);
                }
                byChunk.put(chunk, tiles);
            }
            var expected = level.getChunkAt(pos).getBlockEntityNbtForSaving(pos, level.registryAccess());
            if (!java.util.Objects.equals(expected, tiles.get(pos))) {
                throw new IOException("Could not verify saved warehouse block entity at " + pos);
            }
        }
    }

    private static CompoundTag savedData(ServerLevel level, String id) throws IOException {
        int version = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
        return level.getDataStorage().readTagFromDisk(id, null, version).getCompound("data");
    }

    private static Plan read(ServerLevel level, BlockPos origin, Path journal) throws IOException {
        var root = NbtIo.readCompressed(journal, NbtAccounter.unlimitedHeap());
        if (root.getInt("format") != 1 || root.getLong("origin") != origin.asLong()) {
            throw new IOException("Invalid warehouse migration journal: " + journal);
        }
        var slots = new ArrayList<Slot>();
        for (Tag tag : root.getList("slots", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) tag;
            ItemStack stack = ItemStack.parse(level.registryAccess(), entry.get("stack"))
                    .orElseThrow(() -> new IOException("Invalid item in warehouse migration journal: " + entry));
            slots.add(new Slot(BlockPos.of(entry.getLong("pos")), entry.getInt("index"), stack));
        }
        var ids = new ArrayList<UUID>();
        for (Tag tag : root.getList("disks", Tag.TAG_COMPOUND)) ids.add(((CompoundTag) tag).getUUID("id"));
        int required = Math.max(2, Math.toIntExact(Math.ceilDiv(countSlots(merge(slots)), StorageDisk.LARGE_SLOTS)));
        if (ids.size() != required || Set.copyOf(ids).size() != required) {
            throw new IOException("Invalid disk list in warehouse migration journal");
        }
        return new Plan(slots, ids);
    }

    private static void write(ServerLevel level, BlockPos origin, Path journal, Plan plan) throws IOException {
        var root = new CompoundTag();
        root.putInt("format", 1);
        root.putLong("origin", origin.asLong());
        var slots = new ListTag();
        for (var slot : plan.slots()) {
            var entry = new CompoundTag();
            entry.putLong("pos", slot.pos().asLong());
            entry.putInt("index", slot.index());
            entry.put("stack", slot.stack().save(level.registryAccess()));
            slots.add(entry);
        }
        root.put("slots", slots);
        var ids = new ListTag();
        for (var id : plan.diskIds()) {
            var entry = new CompoundTag();
            entry.putUUID("id", id);
            ids.add(entry);
        }
        root.put("disks", ids);
        Path staging = journal.resolveSibling(FILE + ".tmp");
        NbtIo.writeCompressed(root, staging);
        try (var file = FileChannel.open(staging, StandardOpenOption.WRITE)) {
            file.force(true);
        }
        Files.move(staging, journal, StandardCopyOption.ATOMIC_MOVE);
    }
}

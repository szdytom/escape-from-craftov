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
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.IOUtilities;

final class WarehouseMigration {
    private static final String FILE = "craftov_warehouse_migration.dat";
    private record Slot(BlockPos pos, int index, ItemStack stack) {}
    private record Disk(int slot, UUID id) {}
    private record Plan(List<Slot> slots, List<BlockPos> chests, List<Disk> disks, boolean legacyJournal,
                        boolean recoverBaseContents) {}

    static void run(ServerLevel level, RaidConfig.Base base, TeamData team) throws IOException {
        run(level, base, team, false);
    }

    static void run(ServerLevel level, RaidConfig.Base base, TeamData team, boolean recoverBaseContents) throws IOException {
        if (recoverBaseContents ? team.baseRedesignStorageMigrated : team.baseChestsMigrated) return;
        Path data = level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
        Files.createDirectories(data);
        Path journal = data.resolve(FILE);
        if (Files.exists(journal)) {
            var pending = read(level, base.origin(), journal);
            if (pending.legacyJournal() && team.baseStorageUpdated) Files.delete(journal);
            else apply(level, base, team, journal, pending);
            if (recoverBaseContents ? team.baseRedesignStorageMigrated : team.baseChestsMigrated) return;
        }
        var plan = plan(level, base, team, recoverBaseContents);
        if (plan.disks().isEmpty()) {
            markComplete(team, plan);
            return;
        }
        write(level, base.origin(), journal, plan);
        apply(level, base, team, journal, plan);
    }

    private static Plan plan(ServerLevel level, RaidConfig.Base base, TeamData team, boolean recoverBaseContents) {
        var chests = new ArrayList<BlockPos>();
        var baseContents = new LinkedHashSet<BlockPos>();
        var souvenirs = new ArrayList<Slot>();
        var interior = BaseLayout.interior(base);
        var rack = BaseStorage.rack(base, team.storageGalleryColumns);
        for (var pos : positions(interior)) {
            var state = level.getBlockState(pos);
            var entity = level.getBlockEntity(pos);
            if ((state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST))
                    && entity instanceof ChestBlockEntity && !BaseBedroom.isFurniture(entity)) chests.add(pos.immutable());
            if (!recoverBaseContents || rack.blocks().containsKey(pos)) continue;
            if (entity instanceof Container) baseContents.add(pos.immutable());
            if (BaseSouvenirs.contains(state) && BaseSouvenirs.dropPosition(state, pos).equals(pos)) {
                for (var drop : net.minecraft.world.level.block.Block.getDrops(state, level, pos, entity)) {
                    souvenirs.add(new Slot(pos.immutable(), -1, drop));
                }
            }
        }
        var sources = new LinkedHashSet<>(chests);
        sources.addAll(baseContents);
        if (!team.baseStorageUpdated) sources.addAll(legacyWarehouseContainers(level, base));
        var slots = snapshot(level, sources);
        slots.addAll(souvenirs);
        int count = diskCount(chests.size(), countSlots(merge(slots)), !team.baseStorageUpdated);
        var disks = new ArrayList<Disk>(count);
        for (int slot = 0; disks.size() < count; slot++) {
            if (rack.emptyDiskSlot(level, slot)) disks.add(new Disk(slot, UUID.randomUUID()));
        }
        return new Plan(slots, chests, disks, false, recoverBaseContents);
    }

    static int diskCount(int chests, long slots, boolean initializeStorage) {
        int needed = Math.max(Math.ceilDiv(chests, 2), Math.toIntExact(Math.ceilDiv(slots, StorageDisk.LARGE_SLOTS)));
        return initializeStorage && chests == 0 ? Math.max(2, needed) : needed;
    }

    private static void apply(ServerLevel level, RaidConfig.Base base, TeamData team, Path journal, Plan plan) throws IOException {
        var groups = merge(plan.slots());
        var ids = plan.disks().stream().map(Disk::id).toList();
        var diskContents = split(groups, ids.size());
        var repository = RefinedStorageApi.INSTANCE.getStorageRepository(level);
        int requiredSlots = Math.addExact(plan.disks().stream().mapToInt(Disk::slot).max().orElseThrow(), 1);
        int columns = Math.max(team.storageGalleryColumns, BaseStorage.galleryColumns(base, requiredSlots));
        var rack = BaseStorage.rack(base, columns);
        var containers = validateSources(level, plan.slots());
        var sources = new LinkedHashSet<>(plan.chests());
        sources.addAll(containers.keySet());
        if (!team.baseStorageUpdated) sources.addAll(legacyWarehouseContainers(level, base));
        rack.check(level, List.copyOf(sources));
        checkMounts(level, rack, plan.disks());

        // Commit the exact contents under the journaled IDs before touching a source slot.
        writeDisks(repository, ids, diskContents);
        verifyDisks(repository, ids, diskContents);
        level.getDataStorage().save();
        IOUtilities.waitUntilIOWorkerComplete();
        var saved = savedData(level, StorageRepositoryImpl.NAME);
        verifyDisks(new StorageRepositoryImpl(saved, level.registryAccess()), ids, diskContents);

        Set<BlockPos> changed = new LinkedHashSet<>(rack.blocks().keySet());
        changed.addAll(containers.keySet());
        for (var slot : plan.slots()) {
            if (slot.index() == -1) continue;
            var container = containers.get(slot.pos());
            if (container == null || container.getItem(slot.index()).isEmpty()) continue;
            container.removeItemNoUpdate(slot.index());
            if (!container.getItem(slot.index()).isEmpty()) {
                throw new IllegalStateException("Could not clear warehouse source at " + slot.pos() + " slot " + slot.index());
            }
        }
        containers.values().forEach(Container::setChanged);
        for (var chest : plan.chests()) {
            retire(level, chest, Blocks.CHEST, changed);
            retire(level, chest, Blocks.TRAPPED_CHEST, changed);
        }
        if (!team.baseStorageUpdated && !BaseLayout.redesigned(base)) retireStockContainers(level, base.origin(), changed);
        rack.install(level);
        mountDisks(level, rack, plan.disks());
        for (var pos : changed) level.getChunkAt(pos).setUnsaved(true);
        level.save(null, true, false);
        verifyChunks(level, changed);

        if (!team.baseStorageUpdated) team.boughtStorageDisks = 0;
        team.storageGalleryColumns = columns;
        team.baseStorageUpdated = true;
        markComplete(team, plan);
        level.getDataStorage().save();
        IOUtilities.waitUntilIOWorkerComplete();
        var completion = savedData(level, "craftov_team");
        if (!completion.getBoolean("baseStorageUpdated")
                || (!plan.legacyJournal() && !completion.getBoolean("baseChestsMigrated"))
                || (plan.recoverBaseContents() && !completion.getBoolean("baseRedesignStorageMigrated"))) {
            throw new IOException("Could not persist Craftov warehouse migration completion");
        }
        // Reading saved data queues a NeoForge directory scan that can still see the journal.
        IOUtilities.waitUntilIOWorkerComplete();
        Files.deleteIfExists(journal);
        Craftov.LOG.info("Migrated {} base chest blocks and {} item stacks to {} 54-slot disks",
                plan.chests().size(), countSlots(groups), ids.size());
    }

    private static void markComplete(TeamData team, Plan plan) {
        if (!plan.legacyJournal()) team.baseChestsMigrated = true;
        if (plan.recoverBaseContents()) team.baseRedesignStorageMigrated = true;
        team.setDirty();
    }

    private static List<BlockPos> legacyWarehouseContainers(ServerLevel level, RaidConfig.Base base) {
        var result = new ArrayList<BlockPos>();
        if (BaseLayout.redesigned(base)) return result;
        for (var pos : positions(BaseStorage.warehouseBounds(base))) {
            if (level.getBlockEntity(pos) instanceof Container) result.add(pos.immutable());
        }
        return result;
    }

    private static Iterable<BlockPos> positions(BoundingBox bounds) {
        return BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ());
    }

    private static List<Slot> snapshot(ServerLevel level, Set<BlockPos> sources) {
        var slots = new ArrayList<Slot>();
        for (var pos : sources) {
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
            if (slot.index() == -1) continue;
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

    private static void checkMounts(ServerLevel level, BaseStorage.Rack rack, List<Disk> disks) {
        for (var disk : disks) {
            if (!rack.emptyDiskSlot(level, disk.slot())) {
                var drive = rack.drive(level, disk.slot());
                var stack = drive.getDiskInventory().getItem(disk.slot() % BaseStorage.DISKS_PER_DRIVE);
                if (!stack.is(Craftov.LARGE_STORAGE_DISK.get()) || !disk.id().equals(stack.get(StorageDisk.diskId()))) {
                    throw new IllegalStateException("A different disk occupies a migration slot at " + drive.getBlockPos());
                }
            }
        }
    }

    private static void mountDisks(ServerLevel level, BaseStorage.Rack rack, List<Disk> disks) {
        for (var disk : disks) {
            var drive = rack.drive(level, disk.slot());
            var inventory = drive.getDiskInventory();
            int slot = disk.slot() % BaseStorage.DISKS_PER_DRIVE;
            if (inventory.getItem(slot).isEmpty()) {
                var stack = new ItemStack(Craftov.LARGE_STORAGE_DISK.get());
                stack.set(StorageDisk.diskId(), disk.id());
                inventory.setItem(slot, stack);
            }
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
        int format = root.getInt("format");
        if ((format != 1 && format != 2) || root.getLong("origin") != origin.asLong()) {
            throw new IOException("Invalid warehouse migration journal: " + journal);
        }
        var slots = new ArrayList<Slot>();
        for (Tag tag : root.getList("slots", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) tag;
            ItemStack stack = ItemStack.parse(level.registryAccess(), entry.get("stack"))
                    .orElseThrow(() -> new IOException("Invalid item in warehouse migration journal: " + entry));
            slots.add(new Slot(BlockPos.of(entry.getLong("pos")), entry.getInt("index"), stack));
        }
        var chests = java.util.Arrays.stream(root.getLongArray("chests")).mapToObj(BlockPos::of).toList();
        var disks = new ArrayList<Disk>();
        for (Tag tag : root.getList("disks", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) tag;
            disks.add(new Disk(format == 1 ? disks.size() : entry.getInt("slot"), entry.getUUID("id")));
        }
        int needed = diskCount(chests.size(), countSlots(merge(slots)), format == 1);
        if (disks.isEmpty() || disks.size() < needed
                || disks.stream().map(Disk::id).distinct().count() != disks.size()
                || disks.stream().map(Disk::slot).distinct().count() != disks.size()
                || disks.stream().anyMatch(disk -> disk.slot() < 0)) {
            throw new IOException("Invalid disk list in warehouse migration journal");
        }
        return new Plan(slots, chests, disks, format == 1, root.getBoolean("recoverBaseContents"));
    }

    private static void write(ServerLevel level, BlockPos origin, Path journal, Plan plan) throws IOException {
        var root = new CompoundTag();
        root.putInt("format", 2);
        root.putBoolean("recoverBaseContents", plan.recoverBaseContents());
        root.putLong("origin", origin.asLong());
        root.putLongArray("chests", plan.chests().stream().mapToLong(BlockPos::asLong).toArray());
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
        for (var disk : plan.disks()) {
            var entry = new CompoundTag();
            entry.putUUID("id", disk.id());
            entry.putInt("slot", disk.slot());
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

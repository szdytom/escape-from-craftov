package dev.craftov;

import com.refinedmods.refinedstorage.common.storage.diskdrive.AbstractDiskDriveBlockEntity;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.IOUtilities;

final class BaseLayout {
    private static final String JOURNAL = "craftov_base_redesign.dat";
    private static final String FURNITURE = "craftov_base_furniture";
    private static final int HEIGHT = 8;
    private static final int DEPTH = 25;
    private static final StructureProcessor PAINTING_ANCHORS = new StructureProcessor() {
        @Override
        public StructureTemplate.StructureEntityInfo processEntity(LevelReader level, BlockPos origin,
                StructureTemplate.StructureEntityInfo local, StructureTemplate.StructureEntityInfo placed,
                StructurePlaceSettings settings, StructureTemplate template) {
            if (!placed.nbt.getString("id").equals("minecraft:painting")) return placed;
            var data = placed.nbt.copy();
            data.putInt("TileX", placed.blockPos.getX());
            data.putInt("TileY", placed.blockPos.getY());
            data.putInt("TileZ", placed.blockPos.getZ());
            return new StructureTemplate.StructureEntityInfo(placed.pos, placed.blockPos, data);
        }

        @Override
        protected StructureProcessorType<?> getType() { return StructureProcessorType.NOP; }
    };

    private record Disk(int slot, ItemStack stack) {}

    static boolean redesigned(RaidConfig.Base base) {
        return base.structure().equals(Craftov.id("base/redesigned"));
    }

    static RaidConfig.Base legacy(RaidConfig.Base base) {
        var origin = base.origin();
        return new RaidConfig.Base(Craftov.id("base"), origin, origin.offset(16, 1, 17),
                origin.offset(16, 1, 4), Map.of());
    }

    static BoundingBox interior(RaidConfig.Base base) {
        var origin = base.origin();
        return BoundingBox.fromCorners(origin.offset(1, 1, 1), origin.offset(width(base) - 2, HEIGHT - 2, DEPTH - 2));
    }

    static BoundingBox traderFloor(RaidConfig.Base base) {
        var origin = base.origin();
        BoundingBox floor;
        if (redesigned(base)) {
            // Merchant room interior, excluding the thresholds shared with its neighbors.
            floor = BoundingBox.fromCorners(origin.offset(1, 1, 11), origin.offset(7, 1, 15));
        } else if (base.structure().equals(Craftov.id("base"))) {
            floor = BoundingBox.fromCorners(origin.offset(14, 1, 4), origin.offset(18, 1, 6));
        } else {
            return new BoundingBox(base.trader());
        }
        return floor.isInside(base.trader()) ? floor : new BoundingBox(base.trader());
    }

    private static int width(RaidConfig.Base base) { return redesigned(base) ? 41 : 33; }

    static void install(ServerLevel level, RaidConfig.Base base, TeamData team) throws IOException {
        var journal = level.getServer().getWorldPath(LevelResource.ROOT).resolve("data").resolve(JOURNAL);
        if (team.baseRedesigned) {
            Files.deleteIfExists(journal);
            return;
        }
        var origin = base.origin();
        var legacy = legacy(base);
        var previous = BaseStorage.rack(legacy, team.storageGalleryColumns);
        List<Disk> disks = List.of();
        if (Files.exists(journal)) {
            disks = readDisks(level, origin, journal);
        } else if (team.basePlaced) {
            WarehouseMigration.run(level, legacy, team, true);
            if (!team.craftUiMigrated) Manufacturing.load(level.getServer(), legacy).prepareBase(level, team, false);
            previous = BaseStorage.rack(legacy, team.storageGalleryColumns);
            disks = collectDisks(level, previous);
            saveDisks(level, origin, journal, disks);
        }

        // The journal holds the mounted item stacks, including each Refined Storage disk ID.
        int slots = disks.isEmpty() ? 0 : disks.getLast().slot() + 1;
        int columns = BaseStorage.galleryColumns(base, slots);
        var rack = BaseStorage.rack(base, columns);
        // Replace the old gallery and base without dropping fixtures as their supports disappear.
        // The structure template reconciles block shapes after writing the new base.
        int replacementFlags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        if (Files.exists(journal)) {
            var mounted = new LinkedHashSet<>(previous.drives());
            mounted.addAll(rack.drives());
            for (var pos : mounted) {
                if (level.getBlockEntity(pos) instanceof AbstractDiskDriveBlockEntity drive) {
                    drive.getDiskInventory().clearContent();
                }
            }
            for (var pos : previous.blocks().keySet()) {
                if (pos.getY() >= origin.getY()) continue;
                level.removeBlockEntity(pos);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), replacementFlags);
            }
        }
        var footprint = AABB.encapsulatingFullBlocks(origin, origin.offset(width(base) - 1, HEIGHT - 1, DEPTH - 1));
        level.getEntities((Entity) null, footprint, entity -> entity.getTags().contains(FURNITURE)).forEach(Entity::discard);
        var random = RandomSource.create(1L);
        var placement = new StructurePlaceSettings().setRandom(random).addProcessor(PAINTING_ANCHORS);
        ArenaWorld.place(level, base.structure(), origin, placement, random, replacementFlags);
        // Keep occupied slots in order. Four upstairs drives can absorb up to two old overflow drives.
        rack.install(level);
        for (var disk : disks) {
            var drive = rack.drive(level, disk.slot());
            drive.getDiskInventory().setItem(disk.slot() % BaseStorage.DISKS_PER_DRIVE, disk.stack());
            drive.setChanged();
        }
        level.setDefaultSpawnPos(base.spawn(), 0);
        level.save(null, true, false);
        IOUtilities.waitUntilIOWorkerComplete();
        team.storageGalleryColumns = columns;
        team.repairAnvil = origin.offset(1, 1, 21);
        team.basePlaced = true;
        team.baseRedesigned = true;
        team.baseSignsMigrated = true;
        team.setDirty();
        level.getDataStorage().save();
        IOUtilities.waitUntilIOWorkerComplete();
        Files.deleteIfExists(journal);
    }

    private static List<Disk> collectDisks(ServerLevel level, BaseStorage.Rack rack) {
        var disks = new ArrayList<Disk>();
        for (int slot = 0; slot < rack.drives().size() * BaseStorage.DISKS_PER_DRIVE; slot++) {
            if (!rack.emptyDiskSlot(level, slot)) {
                var stack = rack.drive(level, slot).getDiskInventory().getItem(slot % BaseStorage.DISKS_PER_DRIVE);
                disks.add(new Disk(slot, stack.copy()));
            }
        }
        return disks;
    }

    private static void saveDisks(ServerLevel level, BlockPos origin, Path journal, List<Disk> disks) throws IOException {
        Files.createDirectories(journal.getParent());
        var root = new CompoundTag();
        root.putLong("origin", origin.asLong());
        var items = new ListTag();
        for (var disk : disks) {
            var entry = new CompoundTag();
            entry.putInt("slot", disk.slot());
            entry.put("stack", disk.stack().save(level.registryAccess()));
            items.add(entry);
        }
        root.put("disks", items);
        var staging = journal.resolveSibling(JOURNAL + ".tmp");
        NbtIo.writeCompressed(root, staging);
        try (var file = FileChannel.open(staging, StandardOpenOption.WRITE)) {
            file.force(true);
        }
        Files.move(staging, journal, StandardCopyOption.ATOMIC_MOVE);
    }

    private static List<Disk> readDisks(ServerLevel level, BlockPos origin, Path journal) throws IOException {
        var root = NbtIo.readCompressed(journal, NbtAccounter.unlimitedHeap());
        if (root.getLong("origin") != origin.asLong() || !root.contains("disks", Tag.TAG_LIST)) {
            throw new IOException("Invalid base redesign journal: " + journal);
        }
        var disks = new ArrayList<Disk>();
        int previous = -1;
        for (var item : root.getList("disks", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) item;
            int slot = entry.getInt("slot");
            if (slot <= previous) throw new IOException("Invalid base redesign disk slot: " + slot);
            var stack = ItemStack.parse(level.registryAccess(), entry.get("stack"))
                    .orElseThrow(() -> new IOException("Invalid base redesign disk: " + entry));
            disks.add(new Disk(slot, stack));
            previous = slot;
        }
        return disks;
    }
}

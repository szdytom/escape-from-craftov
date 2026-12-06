package dev.craftov;

import com.refinedmods.refinedstorage.api.storage.Storage;
import com.refinedmods.refinedstorage.common.content.Blocks;
import com.refinedmods.refinedstorage.common.grid.GridBlockEntity;
import com.refinedmods.refinedstorage.common.storage.diskdrive.AbstractDiskDriveBlockEntity;
import com.refinedmods.refinedstorage.common.support.direction.BiDirection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

final class BaseStorage {
    static final int DISKS_PER_DRIVE = 8;
    private static final List<BlockPos> MAIN_DRIVES = List.of(new BlockPos(2, 1, 10), new BlockPos(2, 2, 10));
    private static final BlockPos TERMINAL = new BlockPos(3, 1, 10);
    private static final int SHAFT_Z = 12;
    private static final int FIRST_RACK_Z = SHAFT_Z + 1;

    static BlockPos terminal(RaidConfig.Base base) {
        return base.origin().offset(TERMINAL);
    }

    static Storage itemStorage(ServerLevel level, RaidConfig.Base base) {
        if (level.getBlockEntity(terminal(base)) instanceof GridBlockEntity grid && grid.isGridActive()) {
            return grid.getItemStorage();
        }
        return null;
    }

    static int galleryColumns(int disks) {
        int overflow = Math.max(0, disks - MAIN_DRIVES.size() * DISKS_PER_DRIVE);
        return Math.ceilDiv(overflow, 2 * DISKS_PER_DRIVE);
    }

    static boolean insideGallery(RaidConfig.Base base, int columns, Vec3 position) {
        if (columns == 0) return false;
        var bounds = galleryBounds(base, columns);
        return position.x >= bounds.minX() && position.x < bounds.maxX() + 1
                && position.y >= bounds.minY() && position.y <= bounds.maxY()
                && position.z >= bounds.minZ() && position.z < bounds.maxZ() + 1;
    }

    static BoundingBox galleryBounds(RaidConfig.Base base, int columns) {
        var origin = base.origin();
        return BoundingBox.fromCorners(origin.offset(3, -4, SHAFT_Z), origin.offset(4, 1, FIRST_RACK_Z + columns - 1));
    }

    record Rack(List<BlockPos> drives, Map<BlockPos, BlockState> blocks) {
        void check(ServerLevel level, List<BlockPos> sourceContainers) {
            for (var entry : blocks.entrySet()) {
                var entity = level.getBlockEntity(entry.getKey());
                if (entity != null && !sourceContainers.contains(entry.getKey())
                        && level.getBlockState(entry.getKey()).getBlock() != entry.getValue().getBlock()) {
                    throw new IllegalStateException("A block entity obstructs the warehouse rack at " + entry.getKey());
                }
            }
        }

        void install(ServerLevel level) {
            blocks.forEach((pos, state) -> {
                if (level.getBlockState(pos).getBlock() != state.getBlock()) level.setBlock(pos, state, Block.UPDATE_ALL);
            });
        }

        AbstractDiskDriveBlockEntity drive(ServerLevel level, int diskIndex) {
            var pos = drives.get(diskIndex / DISKS_PER_DRIVE);
            if (!(level.getBlockEntity(pos) instanceof AbstractDiskDriveBlockEntity drive)) {
                throw new IllegalStateException("Missing disk drive at " + pos);
            }
            return drive;
        }
    }

    static Rack rack(RaidConfig.Base base, int columns) {
        var origin = base.origin();
        var blocks = new LinkedHashMap<BlockPos, BlockState>();
        var drives = new ArrayList<BlockPos>();
        blocks.put(terminal(base), Blocks.INSTANCE.getGrid().getDefault().rotated(BiDirection.SOUTH));
        for (var local : MAIN_DRIVES) {
            var drive = origin.offset(local);
            drives.add(drive);
            blocks.put(drive, Blocks.INSTANCE.getDiskDrive().rotated(BiDirection.SOUTH));
        }
        if (columns > 0) addGallery(origin, columns, blocks, drives);
        return new Rack(List.copyOf(drives), blocks);
    }

    private static void addGallery(BlockPos origin, int columns, Map<BlockPos, BlockState> blocks, List<BlockPos> drives) {
        var stone = net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        var light = net.minecraft.world.level.block.Blocks.SEA_LANTERN.defaultBlockState();
        var ladder = net.minecraft.world.level.block.Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST);
        var cable = Blocks.INSTANCE.getCable().getDefault().defaultBlockState();
        int wallZ = FIRST_RACK_Z + columns;
        for (int z = SHAFT_Z - 1; z <= wallZ; z++) {
            for (int x = 1; x <= 5; x++) {
                blocks.put(origin.offset(x, -5, z), x == 3 && z % 4 == 0 ? light : stone);
                blocks.put(origin.offset(x, -2, z), stone);
                for (int y = -4; y <= -3; y++) {
                    boolean wall = x == 1 || x == 5 || z == SHAFT_Z - 1 || z == wallZ;
                    blocks.put(origin.offset(x, y, z), wall ? stone : air);
                }
            }
        }
        for (int y = -4; y <= 0; y++) {
            blocks.put(origin.offset(4, y, SHAFT_Z), stone);
            blocks.put(origin.offset(3, y, SHAFT_Z), ladder);
            blocks.put(origin.offset(2, y, 10), cable);
        }
        blocks.put(origin.offset(2, -4, 11), cable);
        blocks.put(origin.offset(2, -4, SHAFT_Z), cable);
        for (int z = FIRST_RACK_Z; z < wallZ; z++) {
            for (int y = -4; y <= -3; y++) {
                var drive = origin.offset(2, y, z);
                drives.add(drive);
                blocks.put(drive, Blocks.INSTANCE.getDiskDrive().rotated(BiDirection.EAST));
            }
        }
    }
}

package dev.craftov;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

enum RoadLamp {
    A1(5, true), A2(11, false), A3(11, false), A4(15, false), A5(11, false),
    B1(5, true), B2(9, false), B4(15, false), B5(7, false),
    C1(9, true), C2(9, false), C3(9, true);

    final int spacing;
    final boolean staggered;

    RoadLamp(int spacing, boolean staggered) {
        this.spacing = spacing;
        this.staggered = staggered;
    }

    interface Stamp {
        void put(int along, int up, int inward, BlockState state);

        default void put(int along, int up, int inward, Block block) {
            put(along, up, inward, block.defaultBlockState());
        }
    }

    static RoadLamp forRoad(boolean cinder, RaidLayout.RoadKind kind) {
        return switch (kind) {
            case HIGHWAY -> cinder ? B1 : A1;
            case PAVED -> cinder ? B2 : A2;
            case TRACK -> cinder ? null : A3;
            case TRAIL -> cinder ? B4 : A4;
            case DRIVE -> cinder ? B5 : A5;
            default -> null;
        };
    }

    void build(Stamp stamp, Direction forward, Direction inward) {
        var hanging = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        var darkWall = Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState().setValue(WallBlock.UP, true);
        switch (this) {
            case A1 -> {
                stamp.put(0, 1, 0, Blocks.POLISHED_ANDESITE);
                for (int y = 2; y <= 5; y++) stamp.put(0, y, 0, darkWall);
                stamp.put(0, 6, 0, Blocks.SMOOTH_STONE_SLAB);
                stamp.put(0, 6, 1, Blocks.SMOOTH_STONE_SLAB);
                stamp.put(0, 5, 1, hanging);
            }
            case A2 -> {
                stamp.put(0, 1, 0, Blocks.STONE_BRICKS);
                var shaft = Blocks.STONE_BRICK_WALL.defaultBlockState().setValue(WallBlock.UP, true);
                stamp.put(0, 2, 0, shaft);
                stamp.put(0, 3, 0, shaft);
                for (int x = -1; x <= 1; x++) stamp.put(x, 4, 0, Blocks.POLISHED_ANDESITE);
                stamp.put(-1, 3, 0, hanging);
                stamp.put(1, 3, 0, hanging);
            }
            case A3 -> {
                stamp.put(0, 1, -1, Blocks.STRIPPED_SPRUCE_LOG);
                stamp.put(0, 2, -1, Blocks.STRIPPED_SPRUCE_LOG);
                stamp.put(0, 1, 0, Blocks.SPRUCE_SLAB.defaultBlockState()
                        .setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP));
                stamp.put(0, 2, 0, Blocks.LANTERN);
            }
            case A4 -> {
                stamp.put(0, 1, -1, Blocks.COBBLESTONE_SLAB);
                stamp.put(0, 1, 0, Blocks.SPRUCE_FENCE);
                stamp.put(0, 2, 0, Blocks.LANTERN);
            }
            case A5 -> {
                stamp.put(0, 1, 0, Blocks.POLISHED_ANDESITE);
                stamp.put(0, 2, 0, Blocks.GLOWSTONE);
                stamp.put(0, 3, 0, Blocks.POLISHED_ANDESITE_SLAB);
            }
            case B1 -> {
                stamp.put(0, 0, 0, Blocks.CHISELED_POLISHED_BLACKSTONE);
                for (int y = 1; y <= 3; y++) stamp.put(0, y, 0, Blocks.NETHER_BRICK_FENCE);
                stamp.put(0, 4, 0, Blocks.SHROOMLIGHT);
                stamp.put(0, 5, 0, Blocks.RED_NETHER_BRICK_SLAB);
            }
            case B2 -> {
                stamp.put(0, 1, -1, Blocks.POLISHED_BASALT.defaultBlockState()
                        .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
                stamp.put(0, 2, -1, Blocks.WARPED_FENCE);
                stamp.put(0, 3, -1, Blocks.WARPED_FENCE);
                var branch = Blocks.WARPED_FENCE.defaultBlockState();
                stamp.put(0, 4, -1, connectFence(branch, inward));
                stamp.put(0, 4, 0, connectFence(branch, inward.getOpposite()));
                stamp.put(0, 5, -1, trapdoor(Blocks.WARPED_TRAPDOOR, inward));
                stamp.put(0, 5, 0, trapdoor(Blocks.WARPED_TRAPDOOR, inward));
                stamp.put(0, 3, 0, hanging);
            }
            case B4 -> {
                stamp.put(0, 1, -1, Blocks.POLISHED_BASALT);
                stamp.put(0, 2, -1, Blocks.POLISHED_BASALT);
                stamp.put(0, 1, 0, Blocks.CHISELED_POLISHED_BLACKSTONE);
                stamp.put(0, 2, 0, Blocks.LANTERN);
            }
            case B5 -> {
                stamp.put(0, 0, 0, Blocks.CHISELED_POLISHED_BLACKSTONE);
                for (int y = 1; y <= 3; y++) stamp.put(0, y, 0, Blocks.NETHER_BRICK_FENCE);
                stamp.put(0, 4, 0, Blocks.LAVA);
                stamp.put(0, 5, 0, Blocks.NETHER_BRICK_SLAB);
                stamp.put(-1, 4, 0, trapdoor(Blocks.CRIMSON_TRAPDOOR, forward.getOpposite()));
                stamp.put(1, 4, 0, trapdoor(Blocks.CRIMSON_TRAPDOOR, forward));
                stamp.put(0, 4, -1, trapdoor(Blocks.CRIMSON_TRAPDOOR, inward.getOpposite()));
                stamp.put(0, 4, 1, trapdoor(Blocks.CRIMSON_TRAPDOOR, inward));
            }
            case C1 -> {
                stamp.put(0, 0, 0, Blocks.POLISHED_DEEPSLATE);
                stamp.put(0, 1, 0, Blocks.WHITE_CONCRETE);
                stamp.put(0, 2, 0, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, true));
                stamp.put(0, 3, 0, Blocks.DAYLIGHT_DETECTOR.defaultBlockState()
                        .setValue(DaylightDetectorBlock.INVERTED, true).setValue(BlockStateProperties.POWER, 15));
            }
            case C2 -> {
                stamp.put(0, 1, 0, darkWall);
                stamp.put(0, 2, 0, Blocks.YELLOW_CONCRETE);
                stamp.put(0, 3, 0, Blocks.LANTERN);
            }
            case C3 -> {
                stamp.put(0, 0, 0, Blocks.POLISHED_DEEPSLATE);
                stamp.put(-1, 1, 0, Blocks.WHITE_CONCRETE);
                stamp.put(0, 1, 0, Blocks.SEA_LANTERN);
                stamp.put(1, 1, 0, Blocks.WHITE_CONCRETE);
                stamp.put(0, 2, 0, Craftov.WHITE_CONCRETE_SLAB.get());
            }
        }
    }

    private static BlockState trapdoor(Block block, Direction facing) {
        return block.defaultBlockState().setValue(TrapDoorBlock.FACING, facing);
    }

    private static BlockState connectFence(BlockState state, Direction direction) {
        return state.setValue(switch (direction) {
            case NORTH -> FenceBlock.NORTH;
            case SOUTH -> FenceBlock.SOUTH;
            case EAST -> FenceBlock.EAST;
            case WEST -> FenceBlock.WEST;
            default -> throw new IllegalArgumentException("Expected a horizontal fence connection");
        }, true);
    }

    static BlockState copper(Block block) {
        return block.defaultBlockState().setValue(CopperBulbBlock.LIT, true);
    }
}

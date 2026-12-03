package dev.craftov;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import static dev.craftov.SnowLayout.*;

final class SnowMetro {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState STONE = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState FLOORING = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState WOOD = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
    private static final BlockState LIGHT = Blocks.SEA_LANTERN.defaultBlockState();
    private final Station station;
    private int departureTicks;

    SnowMetro(Station station) {
        this.station = station;
    }

    List<BlockPos> build(ServerLevel level) {
        for (int a = -14; a <= 14; a++) {
            for (int side = 1; side <= 23; side++) {
                boolean shell = side == 23 || Math.abs(a) == 14 && side >= 4;
                boolean beam = a % 7 == 0;
                set(level, a, RAIL - 1, side, side == 1 ? Blocks.YELLOW_CONCRETE.defaultBlockState()
                        : a % 4 == 0 && side % 4 == 0 ? LIGHT : FLOORING);
                for (int y = RAIL; y <= RAIL + 4; y++) {
                    set(level, a, y, side, shell || y == RAIL + 4 ? (beam ? WOOD : STONE) : AIR);
                }
                if (!shell && a % 6 == 0 && side % 5 == 0) set(level, a, RAIL + 3, side, LIGHT);
            }
        }

        for (int a = -10; a <= 10; a++) {
            for (int side = 14; side <= 23; side++) {
                for (int y = RAIL; y <= FLOOR; y++) {
                    set(level, a, y, side, side == 14 || side == 23 ? STONE : AIR);
                }
            }
        }
        for (int offset = 0; offset < 20; offset++) {
            stair(level, -10 + offset, RAIL - 1 + offset, 15, station.travel());
            stair(level, 9 - offset, RAIL + 19 + offset, 20, station.travel().opposite());
        }
        for (int a = 10; a <= 11; a++) {
            for (int side = 15; side <= 22; side++) {
                set(level, a, RAIL + 18, side, a == 10 && (side == 17 || side == 21) ? LIGHT : FLOORING);
                for (int y = RAIL + 19; y <= RAIL + 23; y++) set(level, a, y, side, AIR);
            }
        }
        for (int a = -11; a <= 11; a++) {
            for (int side : new int[]{14, 23}) {
                set(level, a, FLOOR + 1, side, Blocks.IRON_BARS.defaultBlockState());
            }
        }
        for (int side = 15; side <= 22; side++) {
            set(level, 11, FLOOR + 1, side, Blocks.IRON_BARS.defaultBlockState());
            if (side < 20) set(level, -11, FLOOR + 1, side, Blocks.IRON_BARS.defaultBlockState());
            else {
                set(level, -11, FLOOR, side, FLOORING);
                for (int y = FLOOR + 1; y <= FLOOR + 3; y++) set(level, -11, y, side, AIR);
            }
        }

        var stock = at(1, RAIL, 4);
        level.setBlock(stock, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(stock) instanceof ChestBlockEntity chest)) throw new IllegalStateException("Missing minecart stock");
        for (int i = 0; i < 8; i++) chest.setItem(i, new ItemStack(Items.MINECART));
        chest.setChanged();

        set(level, -3, RAIL, 3, WOOD);
        set(level, -3, RAIL + 1, 3, Blocks.STONE_BUTTON.defaultBlockState()
                .setValue(net.minecraft.world.level.block.ButtonBlock.FACE,
                        net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
        for (int a : new int[]{-10, 8}) {
            set(level, a, RAIL + 1, 2, LIGHT);
            set(level, a, RAIL, 2, WOOD);
        }

        var loot = new ArrayList<BlockPos>();
        for (int a : new int[]{-10, -7, -4, 4, 7, 10}) {
            loot.add(at(a, RAIL, 8));
            loot.add(at(a, RAIL, 11));
        }
        return List.copyOf(loot);
    }

    private void stair(ServerLevel level, int along, int y, int side, RaidLayout.Facing direction) {
        var stair = Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, direction(direction));
        for (int width = 0; width < 3; width++) {
            set(level, along, y - 1, side + width, FLOORING);
            set(level, along, y, side + width, stair);
            for (int dy = 1; dy <= 4; dy++) set(level, along, y + dy, side + width, AIR);
        }
        int edge = direction == station.travel() ? side - 1 : side + 3;
        if (along % 3 == 0) set(level, along, y + 2, edge, LIGHT);
        set(level, along, y + 1, direction == station.travel() ? side + 3 : side - 1, Blocks.IRON_BARS.defaultBlockState());
    }

    boolean start(ServerLevel level, BlockPos button) {
        if (!button.equals(at(-3, RAIL + 1, 3))) return false;
        power(level, true);
        departureTicks = 36;
        var start = at(-5, RAIL, 0);
        var end = at(5, RAIL + 2, 0);
        var bounds = new AABB(start).minmax(new AABB(end));
        for (var cart : level.getEntitiesOfClass(Minecart.class, bounds,
                entity -> entity.isVehicle() && entity.getDeltaMovement().horizontalDistanceSqr() < 0.02)) {
            var travel = station.travel();
            cart.setDeltaMovement(travel.dx * 0.35, 0, travel.dz * 0.35);
            cart.hurtMarked = true;
        }
        return true;
    }

    void tick(ServerLevel level) {
        if (departureTicks > 0 && --departureTicks == 0) power(level, false);
    }

    private void power(ServerLevel level, boolean on) {
        for (int a = -4; a <= 4; a++) {
            var rail = at(a, RAIL, 0);
            var state = level.getBlockState(rail);
            if (state.is(Blocks.POWERED_RAIL)) {
                set(level, a, RAIL - 1, 0, on ? Blocks.REDSTONE_BLOCK.defaultBlockState() : FLOORING);
                level.setBlock(rail, state.setValue(PoweredRailBlock.POWERED, on), Block.UPDATE_CLIENTS);
            }
        }
    }

    BlockPos at(int along, int y, int side) {
        var point = station.track().step(station.travel(), along).step(station.platform(), side);
        return new BlockPos(point.x(), y, point.z());
    }

    private void set(ServerLevel level, int along, int y, int side, BlockState state) {
        level.setBlock(at(along, y, side), state, Block.UPDATE_CLIENTS);
    }

    static Direction direction(RaidLayout.Facing facing) {
        return switch (facing) {
            case NORTH -> Direction.NORTH;
            case EAST -> Direction.EAST;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
        };
    }
}

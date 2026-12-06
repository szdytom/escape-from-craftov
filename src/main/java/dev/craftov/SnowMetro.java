package dev.craftov;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;

import static dev.craftov.SnowLayout.*;

final class SnowMetro {
    private final Station station;
    private final Map<BlockPos, BlockState> damagedStairs = new LinkedHashMap<>();
    private int departureTicks;

    SnowMetro(Station station) {
        this.station = station;
    }

    List<BlockPos> build(ServerLevel level) {
        var rotation = ArenaWorld.rotation(station.travel()).getRotated(Rotation.COUNTERCLOCKWISE_90);
        var platform = ArenaWorld.rotation(station.platform()).rotate(Direction.NORTH);
        var placement = new StructurePlaceSettings().setRotation(rotation)
                .setMirror(rotation.rotate(Direction.SOUTH) == platform ? Mirror.NONE : Mirror.LEFT_RIGHT);
        SnowArchitecture.place(level, "metro_platform", at(-14, RAIL - 2, 1), placement);

        var stock = at(1, RAIL, 4);
        if (!(level.getBlockEntity(stock) instanceof ChestBlockEntity chest)) {
            throw new IllegalStateException("Missing minecart stock");
        }
        for (int i = 0; i < 8; i++) chest.setItem(i, new ItemStack(Items.MINECART));
        chest.setChanged();

        var loot = new ArrayList<BlockPos>();
        for (int a : new int[]{-10, -7, -4, 4, 7, 10}) {
            loot.add(at(a, RAIL, 8));
            loot.add(at(a, RAIL, 11));
        }
        return List.copyOf(loot);
    }

    void damageStairs(ServerLevel level) {
        for (int side = 18; side <= 22; side++) {
            for (int offset = 2; offset <= 6; offset++) {
                replace(level, at(-10 + offset, FLOOR - (offset + 1) / 2, side), Blocks.AIR);
            }
            // Close the street-side entry while the stair flight is missing.
            for (int y = FLOOR + 1; y <= FLOOR + 2; y++) {
                replace(level, at(-11, y, side), Blocks.IRON_BARS);
            }
        }
    }

    private void replace(ServerLevel level, BlockPos position, Block damage) {
        damagedStairs.put(position, level.getBlockState(position));
        level.setBlock(position, damage.defaultBlockState(), Block.UPDATE_ALL);
    }

    void repair(ServerLevel level) {
        damagedStairs.forEach((position, state) -> level.setBlock(position, state, Block.UPDATE_ALL));
        damagedStairs.clear();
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
                level.setBlock(rail.below(), (on ? Blocks.REDSTONE_BLOCK : Blocks.SMOOTH_STONE).defaultBlockState(),
                        Block.UPDATE_CLIENTS);
                level.setBlock(rail, state.setValue(PoweredRailBlock.POWERED, on), Block.UPDATE_CLIENTS);
            }
        }
    }

    BlockPos at(int along, int y, int side) {
        var point = station.track().step(station.travel(), along).step(station.platform(), side);
        return new BlockPos(point.x(), y, point.z());
    }
}

package dev.craftov;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.VanillaGameEvent;

import static dev.craftov.SnowLayout.*;

final class SnowMetro {
    private final Station station;
    private final AABB stairwellShell;
    private final Map<BlockPos, BlockState> damagedStairs = new LinkedHashMap<>();

    record StairDefense(List<BlockPos> guards, BlockPos sentry, AABB lane, AABB upperApproach, Direction facing) {}

    SnowMetro(Station station) {
        this.station = station;
        stairwellShell = new AABB(at(-12, RAIL - 1, 13)).minmax(new AABB(at(12, FLOOR, 24)));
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

    StairDefense defendResearchExit(ServerLevel level) {
        // On the street side of the upper flight. The landing below its first turn stays behind solid stone.
        var facing = Direction.getNearest(station.travel().dx, 0, station.travel().dz);
        var approachStep = Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, facing.getOpposite());
        for (int along = -17; along <= -12; along++) {
            for (int side = 16; side <= 24; side++) {
                SnowDefense.set(level, at(along, FLOOR + 2, side), Blocks.POLISHED_DEEPSLATE);
                for (int y = 3; y <= 6; y++) SnowDefense.set(level, at(along, FLOOR + y, side), Blocks.AIR);
                if (along == -12 && (side < 18 || side > 21)) {
                    SnowDefense.set(level, at(along, FLOOR + 3, side), Blocks.STONE_BRICKS);
                }
            }
        }
        var streetStep = approachStep.setValue(StairBlock.FACING, facing);
        for (int side = 18; side <= 20; side++) {
            SnowDefense.set(level, at(-20, FLOOR, side), Blocks.POLISHED_DEEPSLATE);
            for (int along = -20; along <= -18; along++) {
                int floor = FLOOR + along + 20;
                SnowDefense.set(level, at(along, floor + 1, side), Blocks.AIR);
                SnowDefense.set(level, at(along, floor + 2, side), Blocks.AIR);
            }
            SnowDefense.set(level, at(-19, FLOOR, side), Blocks.POLISHED_DEEPSLATE);
            level.setBlock(at(-19, FLOOR + 1, side), streetStep, Block.UPDATE_CLIENTS);
            SnowDefense.set(level, at(-18, FLOOR + 1, side), Blocks.POLISHED_DEEPSLATE);
            level.setBlock(at(-18, FLOOR + 2, side), streetStep, Block.UPDATE_CLIENTS);
            level.setBlock(at(-12, FLOOR + 2, side), approachStep, Block.UPDATE_CLIENTS);
            SnowDefense.set(level, at(-11, FLOOR, side), Blocks.POLISHED_DEEPSLATE);
            level.setBlock(at(-11, FLOOR + 1, side), approachStep, Block.UPDATE_CLIENTS);
        }
        for (int side : new int[]{16, 24}) {
            SnowDefense.set(level, at(-15, FLOOR + 1, side), Blocks.STONE_BRICKS);
            SnowDefense.set(level, at(-15, FLOOR, side + (side == 16 ? -1 : 1)), Blocks.STONE_BRICKS);
            SnowDefense.set(level, at(-15, FLOOR + 2, side), Blocks.AIR);
        }
        for (int[] pocket : new int[][]{{-8, 18}, {-5, 22}}) {
            int base = FLOOR - (pocket[0] + 10) / 2;
            for (int y = 1; y <= 3; y++) {
                SnowDefense.set(level, at(pocket[0], base + y, pocket[1]), Blocks.STONE_BRICKS);
            }
        }
        var sentry = at(-12, FLOOR + 3, 21);
        SnowDefense.set(level, sentry.above(), Blocks.STONE_BRICKS);
        var lane = new AABB(at(-11, FLOOR - 5, 18)).minmax(new AABB(at(-3, FLOOR + 2, 22)));
        var approach = new AABB(at(-20, FLOOR, 13)).minmax(new AABB(at(-10, FLOOR + 5, 27)));
        var guards = List.of(at(-13, FLOOR + 3, 17), at(-13, FLOOR + 3, 22),
                at(-15, FLOOR + 3, 18), at(-15, FLOOR + 3, 22), at(-16, FLOOR + 3, 20));
        return new StairDefense(guards, sentry, lane, approach, facing);
    }

    boolean researchStairwell(Vec3 point) {
        var lower = new AABB(at(-12, RAIL - 1, 13));
        return lower.minmax(new AABB(at(12, FLOOR + 3, 23))).contains(point);
    }

    void damageStairs(ServerLevel level) {
        for (int side = 18; side <= 22; side++) {
            for (int offset = 2; offset <= 6; offset++) {
                replace(level, at(-10 + offset, FLOOR - (offset + 1) / 2, side), Blocks.AIR);
            }
            // Seal the opening from above. A broken flight alone can still be climbed or jumped into.
            for (int along = -10; along <= -1; along++) {
                replace(level, at(along, FLOOR, side), Blocks.REINFORCED_DEEPSLATE);
            }
        }
        // Keep the platform accessible from the tracks while sealing the passage into the shaft.
        for (int along = 10; along <= 11; along++) {
            for (int y = RAIL; y < RAIL + 4; y++) {
                replace(level, at(along, y, 14), Blocks.REINFORCED_DEEPSLATE);
            }
        }
    }

    boolean protectsDamagedStairs(BlockPos pos) {
        return !damagedStairs.isEmpty() && stairwellShell.contains(Vec3.atCenterOf(pos));
    }

    private void replace(ServerLevel level, BlockPos position, Block damage) {
        damagedStairs.putIfAbsent(position, level.getBlockState(position));
        level.setBlock(position, damage.defaultBlockState(), Block.UPDATE_ALL);
    }

    void repair(ServerLevel level) {
        damagedStairs.forEach((position, state) -> level.setBlock(position, state, Block.UPDATE_ALL));
        damagedStairs.clear();
    }

    static void depart(VanillaGameEvent event) {
        if (!event.getVanillaEvent().equals(GameEvent.ENTITY_MOUNT)
                || !(event.getCause() instanceof ServerPlayer player) || !(player.getVehicle() instanceof Minecart cart)
                || !Craftov.onSnowMetroTrack(event.getLevel(), cart.blockPosition())
                || cart.getDeltaMovement().horizontalDistanceSqr() >= 0.01) return;

        var level = event.getLevel();
        var pos = cart.blockPosition();
        var rail = level.getBlockState(pos);
        if (!rail.is(Blocks.POWERED_RAIL) || !rail.getValue(PoweredRailBlock.POWERED)) return;

        // A cactus can't kick-start a powered rail like a full block can.
        var direction = rail.getValue(PoweredRailBlock.SHAPE) == RailShape.EAST_WEST ? Direction.EAST : Direction.SOUTH;
        if (level.getBlockState(pos.relative(direction)).is(Blocks.CACTUS)) direction = direction.getOpposite();
        else if (!level.getBlockState(pos.relative(direction.getOpposite())).is(Blocks.CACTUS)) return;
        cart.setDeltaMovement(direction.getStepX() * 0.35, 0, direction.getStepZ() * 0.35);
        cart.hurtMarked = true;
    }

    BlockPos at(int along, int y, int side) {
        var point = station.track().step(station.travel(), along).step(station.platform(), side);
        return new BlockPos(point.x(), y, point.z());
    }
}

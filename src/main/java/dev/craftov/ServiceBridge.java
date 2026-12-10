package dev.craftov;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import static dev.craftov.RaidLayout.*;

final class ServiceBridge {
    private static final int WESTMOST_CUT = -9;
    private static final int EASTMOST_CUT = 8;
    private static final int[] WEST_CUT = {WESTMOST_CUT, -7, -5, -6, -8};
    private static final int[] EAST_CUT = {5, EASTMOST_CUT, 6, 4, 7};
    private static final int RADIUS = RoadKind.SERVICE_BRIDGE.radius;
    private static final int UPDATE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    record Gap(Point center) {
        Rect bounds() {
            return new Rect(center.x() + WESTMOST_CUT, center.z() - RADIUS,
                    center.x() + EASTMOST_CUT, center.z() + RADIUS + 1);
        }

        int westEdge(int z) { return center.x() + WEST_CUT[z - center.z() + RADIUS]; }
        int eastEdge(int z) { return center.x() + EAST_CUT[z - center.z() + RADIUS]; }

        boolean contains(int x, int z) {
            return Math.abs(z - center.z()) <= RADIUS && x >= westEdge(z) && x < eastEdge(z);
        }
    }

    private final Gap gap;
    private final Point station;
    private final Map<BlockPos, BlockState> originalBlocks = new LinkedHashMap<>();

    ServiceBridge(ServerLevel level, Layout layout) {
        var crossing = layout.crossings().stream().filter(value -> value.kind() == RoadKind.SERVICE_BRIDGE)
                .findFirst().orElseThrow();
        gap = gap(crossing);
        station = station(crossing);
        var terrain = layout.terrain();
        var bounds = gap.bounds();
        for (int z = bounds.minZ(); z < bounds.maxZ(); z++) {
            int west = gap.westEdge(z);
            int east = gap.eastEdge(z);
            for (int x = west; x < east; x++) {
                breakSpan(level, terrain, x, z);
            }
            chipEdge(level, terrain, west - 1, z, -1);
            chipEdge(level, terrain, east, z, 1);
        }
    }

    private void breakSpan(ServerLevel level, RaidTerrain terrain, int x, int z) {
        int deck = terrain.walkingFloor(x, z);
        int pierTop = RaidTerrain.WATER + 1 + (int) (terrain.scatter(211, x, z) * 3);
        var pier = new BlockPos(x, pierTop, z);
        if (level.getBlockState(pier).is(Blocks.STONE_BRICKS)) {
            replace(level, pier, Blocks.CRACKED_STONE_BRICKS);
        }
        for (int y = pierTop + 1; y <= deck + 1; y++) {
            replace(level, new BlockPos(x, y, z), Blocks.AIR);
        }
        removeLampPair(level, terrain, x, z);
    }

    private void chipEdge(ServerLevel level, RaidTerrain terrain, int x, int z, int towardBank) {
        int deck = terrain.walkingFloor(x, z);
        double wear = terrain.scatter(227, x, z);
        Block surface = wear < 0.40 ? Blocks.COBBLESTONE_SLAB
                : wear < 0.75 ? Blocks.CRACKED_STONE_BRICKS : Blocks.COBBLESTONE;
        replace(level, new BlockPos(x, deck, z), surface);
        if (Math.abs(z - gap.center().z()) == RADIUS) {
            replace(level, new BlockPos(x, deck + 1, z), Blocks.AIR);
            removeLampPair(level, terrain, x, z);
            if (wear < 0.60) {
                int back = x + towardBank;
                int backDeck = terrain.walkingFloor(back, z);
                replace(level, new BlockPos(back, backDeck + 1, z), Blocks.AIR);
                removeLampPair(level, terrain, back, z);
            }
        }
    }

    private void removeLampPair(ServerLevel level, RaidTerrain terrain, int x, int z) {
        if (Math.abs(z - gap.center().z()) != RADIUS) return;
        for (int rail = gap.center().z() - RADIUS; rail <= gap.center().z() + RADIUS; rail += 2 * RADIUS) {
            var lantern = new BlockPos(x, terrain.walkingFloor(x, rail) + 2, rail);
            if (!level.getBlockState(lantern).is(Blocks.SEA_LANTERN)) continue;
            replace(level, lantern, Blocks.AIR);
            replace(level, lantern.above(), Blocks.AIR);
        }
    }

    private void replace(ServerLevel level, BlockPos pos, Block replacement) {
        var original = level.getBlockState(pos);
        var state = replacement.defaultBlockState();
        if (original == state) return;
        originalBlocks.putIfAbsent(pos, original);
        level.setBlock(pos, state, UPDATE_FLAGS);
    }

    static Gap gap(Crossing crossing) {
        return new Gap(new Point((crossing.west().x() + crossing.east().x()) / 2, crossing.west().z()));
    }

    static Point station(Crossing crossing) {
        return new Point(gap(crossing).bounds().minX() - 3, crossing.west().z() + 1);
    }

    Gap gap() { return gap; }
    Point station() { return station; }
    boolean damaged() { return !originalBlocks.isEmpty(); }

    void repair(ServerLevel level) {
        originalBlocks.forEach((pos, state) -> level.setBlock(pos, state, UPDATE_FLAGS));
        originalBlocks.clear();
    }
}

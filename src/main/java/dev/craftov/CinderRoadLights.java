package dev.craftov;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.state.BlockState;

import static dev.craftov.RaidTerrain.EDGE;

final class CinderRoadLights {
    static final BlockState BULB = Blocks.EXPOSED_COPPER_BULB.defaultBlockState()
            .setValue(CopperBulbBlock.LIT, true);
    static final int MIN_LIGHT = 5;
    private static final int SPACING = 7;
    private static final int MAX_SHOULDER_TRIM = 2;
    private static final int REACH = BULB.getLightEmission() - MIN_LIGHT;
    private static final Direction[] DIRECTIONS = Direction.values();

    private final RaidTerrain terrain;
    private final short[] roadFloors = new short[EDGE * EDGE];
    private final short[] lampFloors = new short[EDGE * EDGE];
    private final Long2ByteOpenHashMap lit = new Long2ByteOpenHashMap();

    CinderRoadLights(RaidLayout.Layout layout) {
        terrain = layout.terrain();
        for (int z = 0; z < EDGE; z++) {
            for (int x = 0; x < EDGE; x++) {
                if (terrain.road(x, z) && !terrain.bridge(x, z) && !terrain.yard(x, z)
                        && terrain.ground(x, z) > RaidTerrain.WATER) {
                    roadFloors[index(x, z)] = (short) terrain.walkingFloor(x, z);
                }
            }
        }
        for (var road : layout.roads()) {
            if (road.kind() == RaidLayout.RoadKind.TRACK) alternate(road.points());
        }
        fillGaps();
    }

    int lampFloor(int x, int z) {
        return lampFloors[index(x, z)];
    }

    private void alternate(List<RaidLayout.Point> points) {
        if (points.size() < 2) return;
        for (int i = 0; i < points.size(); i += SPACING) {
            var at = points.get(i);
            if (roadFloor(at.x(), at.z()) == 0 || !terrain.track(at.x(), at.z())) continue;
            var from = points.get(Math.min(i, points.size() - 2));
            var to = points.get(Math.min(i + 1, points.size() - 1));
            int side = i / SPACING % 2 == 0 ? 1 : -1;
            int dx = (to.z() - from.z()) * side;
            int dz = (from.x() - to.x()) * side;
            int y = roadFloor(at.x() + dx, at.z() + dz);
            int x = at.x() + 2 * dx;
            int z = at.z() + 2 * dz;
            if (y != 0 && shoulderTrim(x, y, z) <= MAX_SHOULDER_TRIM) {
                place(x, y, z);
            }
        }
    }

    private void fillGaps() {
        for (int z = 0; z < EDGE; z++) {
            for (int x = 0; x < EDGE; x++) {
                int floor = roadFloor(x, z);
                if (floor == 0 || !terrain.track(x, z)) continue;
                long feet = BlockPos.asLong(x, floor + 1, z);
                if (lit.get(feet) >= MIN_LIGHT) continue;
                var shoulder = findShoulder(feet);
                // A junction can have no usable shoulder within reach. A flush bulb keeps the lane passable.
                if (shoulder == null) place(x, floor, z);
                else place(shoulder.getX(), shoulder.getY(), shoulder.getZ());
            }
        }
    }

    private BlockPos findShoulder(long feet) {
        var distance = new Long2ByteOpenHashMap();
        var queue = new LongArrayFIFOQueue();
        distance.put(feet, (byte) 0);
        queue.enqueue(feet);
        BlockPos best = null;
        BlockPos edge = null;
        int bestScore = Integer.MAX_VALUE;
        while (!queue.isEmpty()) {
            long current = queue.dequeueLong();
            int cost = distance.get(current);
            int roadX = BlockPos.getX(current), roadZ = BlockPos.getZ(current);
            int floor = roadFloor(roadX, roadZ);
            int reach = cost + 1 + BlockPos.getY(current) - floor;
            for (Direction direction : DIRECTIONS) {
                long next = BlockPos.offset(current, direction);
                int x = BlockPos.getX(next), z = BlockPos.getZ(next);
                if (direction.getAxis().isHorizontal() && reach <= REACH) {
                    int trim = shoulderTrim(x, floor, z);
                    if (trim <= MAX_SHOULDER_TRIM) {
                        int score = trim * REACH + reach;
                        if (score < bestScore) {
                            best = new BlockPos(x, floor, z);
                            bestScore = score;
                        }
                    }
                    if (edge == null && inside(x, z) && !terrain.road(x, z)
                            && terrain.track(roadX, roadZ) && lampFloor(roadX, roadZ) == 0) {
                        edge = new BlockPos(roadX, floor, roadZ);
                    }
                }
                if (cost + 1 < REACH && !distance.containsKey(next) && openRoad(next)) {
                    distance.put(next, (byte) (cost + 1));
                    queue.enqueue(next);
                }
            }
        }
        return best == null ? edge : best;
    }

    private void place(int x, int y, int z) {
        lampFloors[index(x, z)] = (short) y;
        var queue = new LongArrayFIFOQueue();
        if (roadFloor(x, z) == y) brighten(queue, BlockPos.asLong(x, y + 1, z), BULB.getLightEmission() - 1);
        // Enter the road directly or through air above the lamp, then count only clear road columns.
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            int px = x + direction.getStepX(), pz = z + direction.getStepZ();
            int floor = roadFloor(px, pz);
            if (floor == 0) continue;
            int entry = Math.max(y, floor + 1);
            brighten(queue, BlockPos.asLong(px, entry, pz), BULB.getLightEmission() - 1 - (entry - y));
        }
        while (!queue.isEmpty()) {
            long current = queue.dequeueLong();
            int nextLight = lit.get(current) - 1;
            if (nextLight < MIN_LIGHT) continue;
            for (Direction direction : DIRECTIONS) {
                long next = BlockPos.offset(current, direction);
                if (openRoad(next)) brighten(queue, next, nextLight);
            }
        }
    }

    private void brighten(LongArrayFIFOQueue queue, long pos, int light) {
        if (light < MIN_LIGHT || light <= lit.get(pos)) return;
        lit.put(pos, (byte) light);
        queue.enqueue(pos);
    }

    private boolean openRoad(long pos) {
        int floor = roadFloor(BlockPos.getX(pos), BlockPos.getZ(pos));
        return floor != 0 && BlockPos.getY(pos) > floor;
    }

    private int shoulderTrim(int x, int y, int z) {
        if (!inside(x, z) || terrain.road(x, z) || terrain.yard(x, z) || lampFloor(x, z) != 0) return Integer.MAX_VALUE;
        int ground = terrain.ground(x, z);
        return ground > RaidTerrain.WATER ? Math.abs(ground - y) : Integer.MAX_VALUE;
    }

    void checkLightAtEdges(ThreadedLevelLightEngine lights, ChunkPos chunk) {
        // The neighboring chunk may have been lit before this road section was open.
        for (int i = 0; i < 16; i++) {
            checkColumn(lights, chunk.getMinBlockX() + i, chunk.getMinBlockZ());
            checkColumn(lights, chunk.getMinBlockX() + i, chunk.getMaxBlockZ());
            if (i == 0 || i == 15) continue;
            checkColumn(lights, chunk.getMinBlockX(), chunk.getMinBlockZ() + i);
            checkColumn(lights, chunk.getMaxBlockX(), chunk.getMinBlockZ() + i);
        }
    }

    private void checkColumn(ThreadedLevelLightEngine lights, int x, int z) {
        int floor = roadFloor(x, z);
        if (floor == 0) return;
        for (int y = floor + 1; y <= floor + 2 * REACH; y++) {
            long pos = BlockPos.asLong(x, y, z);
            if (lit.get(pos) >= MIN_LIGHT) lights.checkBlock(BlockPos.of(pos));
        }
    }

    private int roadFloor(int x, int z) {
        return inside(x, z) ? roadFloors[index(x, z)] : 0;
    }

    private static boolean inside(int x, int z) {
        return x >= 0 && x < EDGE && z >= 0 && z < EDGE;
    }

    private static int index(int x, int z) {
        return z * EDGE + x;
    }
}

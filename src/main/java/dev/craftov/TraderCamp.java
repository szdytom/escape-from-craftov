package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import static dev.craftov.RaidLayout.*;

record TraderCamp(Point gate, Facing front, int y, int approachLength) {
    private static final int HALF_WIDTH = 6;
    private static final int DEPTH = 10;

    private Point at(int sideways, int depth) {
        return new Point(gate.x() - front.dz * sideways - front.dx * depth,
                gate.z() + front.dx * sideways - front.dz * depth);
    }

    Rect bounds() {
        return Rect.between(at(-HALF_WIDTH, 0), at(HALF_WIDTH, DEPTH));
    }

    Point trader() {
        return at(4, 4);
    }

    BlockPos traderPosition() {
        var point = trader();
        return new BlockPos(point.x(), y + 1, point.z());
    }

    Point roadConnection() {
        return gate.step(front, approachLength);
    }

    Road approach() {
        var points = new ArrayList<Point>();
        for (int distance = approachLength; distance >= 0; distance--) {
            points.add(gate.step(front, distance));
        }
        return new Road(RoadKind.DRIVE, List.copyOf(points));
    }

    static TraderCamp plan(RaidTerrain terrain, List<Road> roads, Building start, Random random) {
        var candidates = new ArrayList<TraderCamp>();
        for (var road : roads) {
            if (road.kind().bridge() || road.kind() == RoadKind.DRIVE) continue;
            for (int i = 0; i < road.points().size(); i += 3) {
                var point = road.points().get(i);
                if (point.x() < 32 || point.x() > FREIGHT_START - 32 || point.z() < 32 || point.z() > EDGE - 33
                        || point.distanceSquared(start.door()) < 96 * 96) continue;
                for (var front : Facing.values()) {
                    var edge = point.step(front.opposite(), road.kind().radius);
                    if (edge.x() >= terrain.river(edge.z()) || terrain.bridge(edge.x(), edge.z())) continue;
                    int y = terrain.walkingFloor(edge.x(), edge.z());
                    if (y <= RaidTerrain.WATER + 2) continue;
                    int length = random.nextInt(7, 15);
                    candidates.add(new TraderCamp(edge.step(front.opposite(), length), front, y, length));
                }
            }
        }
        Collections.shuffle(candidates, random);
        for (var camp : candidates) {
            var lot = camp.bounds();
            if (!camp.fits(terrain, lot)) continue;
            terrain.develop(lot, camp.y, RaidTerrain.Surface.YARD);
            terrain.connectParcel(camp.approach().points(), camp.y, false);
            return camp;
        }
        throw new UnusableLayout("No roadside site for the field trader");
    }

    private boolean fits(RaidTerrain terrain, Rect lot) {
        for (int z = lot.minZ(); z < lot.maxZ(); z++) {
            for (int x = lot.minX(); x < lot.maxX(); x++) {
                if (!openGround(terrain, x, z)) return false;
            }
        }
        for (int distance = 1; distance < approachLength; distance++) {
            var point = gate.step(front, distance);
            if (!openGround(terrain, point.x(), point.z())) return false;
        }
        return true;
    }

    private boolean openGround(RaidTerrain terrain, int x, int z) {
        int floor = terrain.ground(x, z);
        return x < terrain.river(z) && floor > RaidTerrain.WATER + 1 && Math.abs(floor - y) <= 5
                && !terrain.road(x, z) && !terrain.yard(x, z);
    }

    void place(ServerLevel level) {
        // Striped A-frame canopy, open at the front, with a clear path to the trader beside it.
        for (int depth = 3; depth <= 9; depth++) {
            for (int sideways = -5; sideways <= 1; sideways++) {
                int roof = 6 - Math.abs(sideways + 2);
                set(level, sideways, roof, depth, depth == 3 || depth == 9 ? Blocks.GREEN_WOOL : Blocks.WHITE_WOOL);
            }
        }
        for (int sideways = -4; sideways <= 0; sideways++) {
            for (int height = 1; height < 6 - Math.abs(sideways + 2); height++) {
                set(level, sideways, height, 9, Blocks.GREEN_WOOL);
            }
        }
        for (int depth = 3; depth <= 9; depth += 3) {
            for (int height = 1; height <= 2; height++) {
                set(level, -5, height, depth, Blocks.SPRUCE_FENCE);
                set(level, 1, height, depth, Blocks.SPRUCE_FENCE);
            }
        }
        set(level, -2, 5, 5, Blocks.GLOWSTONE);
        set(level, -2, 5, 7, Blocks.GLOWSTONE);
        set(level, 2, 1, 4, Blocks.CRAFTING_TABLE);
        set(level, 4, 1, 6, Blocks.SPRUCE_FENCE);
        set(level, 4, 2, 6, Blocks.GLOWSTONE);
    }

    private void set(ServerLevel level, int sideways, int height, int depth, Block material) {
        level.setBlock(block(sideways, height, depth), material.defaultBlockState(), Block.UPDATE_ALL);
    }

    private BlockPos block(int sideways, int height, int depth) {
        var point = at(sideways, depth);
        return new BlockPos(point.x(), y + height, point.z());
    }
}

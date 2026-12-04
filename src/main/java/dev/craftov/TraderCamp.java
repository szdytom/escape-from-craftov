package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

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
        return at(-2, 7);
    }

    BlockPos traderPosition() {
        var point = trader();
        return new BlockPos(point.x(), y + 1, point.z());
    }

    BoundingBox tentFloor() {
        // Inside the side walls and behind the entrance carpet in the trader_camp template.
        var a = at(-4, 3);
        var b = at(4, 9);
        return BoundingBox.fromCorners(new BlockPos(a.x(), y + 1, a.z()), new BlockPos(b.x(), y + 1, b.z()));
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

    List<BlockPos> place(ServerLevel level) {
        var origin = at(-HALF_WIDTH, 0);
        return ArenaWorld.placeDevelopment(level, "trader_camp", new BlockPos(origin.x(), y, origin.z()), front);
    }
}

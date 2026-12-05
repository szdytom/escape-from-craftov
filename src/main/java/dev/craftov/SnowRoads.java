package dev.craftov;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

import static dev.craftov.RaidLayout.*;
import static dev.craftov.SnowLayout.EDGE;

final class SnowRoads {
    private static final int STEP = 5;
    private static final int GRID = EDGE / STEP;
    private static final int CELLS = GRID * GRID;

    record Route(List<Point> points, int width) {}
    record Drive(Point door, Facing front, int region) {}
    private record Node(int cell, double cost, double priority) {}

    private final SnowLayout snow;
    private final byte[] zones = new byte[CELLS];
    private final byte[] heights = new byte[CELLS];
    private final boolean[] network = new boolean[CELLS];
    private final List<Route> routes = new ArrayList<>();

    SnowRoads(SnowLayout snow) {
        this.snow = snow;
        Arrays.fill(zones, (byte) -1);
        for (int cell = 0; cell < CELLS; cell++) {
            var point = point(cell);
            int x = point.x();
            int z = point.z();
            if (x < 12 || x >= EDGE - 12 || z < 12 || z >= EDGE - 12) continue;
            int region = snow.region(x, z);
            boolean allowed = true;
            for (int zz = z - 5; zz <= z + 5 && allowed; zz += 5) {
                for (int xx = x - 5; xx <= x + 5; xx += 5) {
                    if (snow.pad(xx, zz) || snow.wall(xx, zz) != 0 || snow.region(xx, zz) != region
                            || snow.terrainLake(xx, zz) || snow.terrainPeak(xx, zz)) {
                        allowed = false;
                        break;
                    }
                }
            }
            if (allowed) zones[cell] = (byte) region;
            heights[cell] = (byte) snow.terrainHeight(x, z);
        }
    }

    List<Route> connect(List<Drive> drives) {
        var outer = snow.rings.gates.subList(0, 4);
        var inner = snow.rings.gates.subList(4, 8);
        var outside = approaches(outer, true, 0);
        var middleOuter = approaches(outer, false, 1);
        var middleInner = approaches(inner, true, 1);
        var deep = approaches(inner, false, 2);
        loop(outside, 0);
        loop(middleOuter, 1);
        loop(middleInner, 1);
        loop(deep, 2);
        for (int index = 0; index < 4; index++) {
            route(middleOuter.get(index), middleInner.get(index), 1, 7, false);
        }
        for (var gate : snow.rings.gates) {
            var outsideApproach = anchor(gate.approach(true), gate.ring() - 1, 13);
            var insideApproach = anchor(gate.approach(false), gate.ring(), 13);
            routes.add(new Route(List.of(point(outsideApproach), gate.center().step(gate.outward(), 10),
                    gate.center(), gate.center().step(gate.outward().opposite(), 10), point(insideApproach)),
                    gate.width() == 13 ? 7 : 3));
        }
        for (var drive : drives) connect(drive);
        return List.copyOf(routes);
    }

    private List<Integer> approaches(List<SnowRings.Gate> gates, boolean outside, int region) {
        return gates.stream().map(gate -> anchor(gate.approach(outside), region, 13)).toList();
    }

    private void loop(List<Integer> stops, int region) {
        for (int index = 0; index < stops.size(); index++) {
            route(stops.get(index), stops.get((index + 1) % stops.size()), region, 7, true);
        }
    }

    private void connect(Drive drive) {
        var apron = drive.door.step(drive.front, 9);
        int start = anchor(apron, drive.region, 12);
        int target = -1;
        int distance = Integer.MAX_VALUE;
        for (int cell = 0; cell < CELLS; cell++) {
            if (!network[cell] || zones[cell] != drive.region) continue;
            int next = point(cell).distanceSquared(apron);
            if (next < distance) {
                target = cell;
                distance = next;
            }
        }
        route(start, target, drive.region, 3, false);
        routes.add(new Route(List.of(drive.door, drive.door.step(drive.front, 4), point(start)), 3));
    }

    private int anchor(Point desired, int region, int limit) {
        int best = -1;
        int closest = limit * limit + 1;
        for (int z = Math.max(0, (desired.z() - limit) / STEP); z <= Math.min(GRID - 1, (desired.z() + limit) / STEP); z++) {
            for (int x = Math.max(0, (desired.x() - limit) / STEP); x <= Math.min(GRID - 1, (desired.x() + limit) / STEP); x++) {
                int cell = z * GRID + x;
                if (zones[cell] != region) continue;
                int distance = point(cell).distanceSquared(desired);
                if (distance >= closest) continue;
                closest = distance;
                best = cell;
            }
        }
        if (best < 0) throw new UnusableLayout("No Frostfield road approach at " + desired);
        return best;
    }

    private void route(int start, int target, int region, int width, boolean preferSeparate) {
        var open = new PriorityQueue<Node>(Comparator.comparingDouble(Node::priority).thenComparingInt(Node::cell));
        var costs = new double[CELLS];
        var parent = new int[CELLS];
        Arrays.fill(costs, Double.POSITIVE_INFINITY);
        Arrays.fill(parent, -1);
        costs[start] = 0;
        open.add(new Node(start, 0, 0));
        Point end = point(target);
        while (!open.isEmpty()) {
            var node = open.remove();
            int cell = node.cell;
            if (node.cost > costs[cell]) continue;
            if (cell == target) {
                var path = new ArrayList<Point>();
                for (int at = cell; at != -1; at = parent[at]) {
                    path.add(point(at));
                    network[at] = true;
                }
                Collections.reverse(path);
                routes.add(new Route(path, width));
                return;
            }
            for (int z = -1; z <= 1; z++) {
                for (int x = -1; x <= 1; x++) {
                    if (x == 0 && z == 0) continue;
                    int next = cell + z * GRID + x;
                    if (zones[next] != region) continue;
                    boolean diagonal = x != 0 && z != 0;
                    if (diagonal && (zones[cell + x] != region || zones[cell + z * GRID] != region)) continue;
                    int ascent = Math.abs(heights[next] - heights[cell]);
                    if (ascent > 5) continue;
                    double cost = node.cost + (diagonal ? Math.sqrt(2) : 1)
                            * (1 + ascent * 0.55 + (preferSeparate && network[next] ? 2.2 : 0));
                    if (cost >= costs[next]) continue;
                    costs[next] = cost;
                    parent[next] = cell;
                    open.add(new Node(next, cost, cost + Math.sqrt(point(next).distanceSquared(end)) / STEP));
                }
            }
        }
        throw new UnusableLayout("Disconnected Frostfield road from " + point(start) + " to " + end);
    }

    private static Point point(int cell) { return new Point((cell % GRID) * STEP, (cell / GRID) * STEP); }
}

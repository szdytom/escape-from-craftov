package dev.craftov;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

import static dev.craftov.RaidLayout.*;

final class RaidRoutes {
    private static final int STEP = 5;
    private static final int GRID = EDGE / STEP;
    private static final int[] DX = {1, 1, 0, -1, -1, -1, 0, 1};
    private static final int[] DZ = {0, 1, 1, 1, 0, -1, -1, -1};
    private final RaidTerrain terrain;
    private final List<Building> buildings;
    private final List<RaidDevelopments.Parcel> parcels;
    private final List<Road> roads = new ArrayList<>();
    private boolean[] obstacles;

    RaidRoutes(RaidTerrain terrain, List<Building> buildings, List<RaidDevelopments.Parcel> parcels) {
        this.terrain = terrain;
        this.buildings = buildings;
        this.parcels = parcels;
    }

    List<Road> result() { return List.copyOf(roads); }

    boolean onSide(int x, int z, Role role) {
        if (x < 12 || x > EDGE - 13 || z < 12 || z > EDGE - 13) return false;
        if (terrain.cinder()) {
            if (terrain.ground(x, z) <= RaidTerrain.WATER + 4) return false;
            return switch (role) {
                case SERVICE -> x < Math.min(FREIGHT_START, terrain.river(z) - 30);
                case FREIGHT -> x > Math.max(FREIGHT_START - 1, terrain.river(z) + 30)
                        && x < Math.min(BONDED_START, terrain.ridge(z) - 27);
                case BONDED -> x > Math.max(BONDED_START - 1, terrain.ridge(z) + 27);
                default -> false;
            };
        }
        return switch (role) {
            case SERVICE -> x < Math.min(FREIGHT_START, terrain.river(z) - 26);
            case FREIGHT -> x > Math.max(FREIGHT_START - 1, terrain.river(z) + 26)
                    && x < Math.min(BONDED_START, terrain.ridge(z) - 20);
            case BONDED -> x > Math.max(BONDED_START - 1, terrain.ridge(z) + 20);
            default -> false;
        };
    }

    void drive(Building building) {
        direct(building.door().step(building.front(), 9), building.door(), RoadKind.DRIVE);
    }

    void direct(Point from, Point to, RoadKind kind) {
        roads.add(new Road(kind, raster(List.of(from, to))));
    }

    void route(Point from, Point to, RoadKind kind, Role role) {
        if (from.equals(to)) return;
        if (obstacles == null) {
            obstacles = new boolean[GRID * GRID];
            for (int z = 0; z < GRID; z++) {
                for (int x = 0; x < GRID; x++) {
                    final int px = x * STEP + STEP / 2;
                    final int pz = z * STEP + STEP / 2;
                    obstacles[z * GRID + x] = buildings.stream().anyMatch(b -> b.bounds().expand(4).contains(px, pz))
                            || parcels.stream().anyMatch(parcel -> parcel.bounds().expand(3).contains(px, pz));
                }
            }
        }
        var coarse = find(from, to, role);
        if (coarse.isEmpty()) throw new UnusableLayout("Disconnected terrain route " + from + " to " + to);
        var points = new ArrayList<Point>();
        points.add(from);
        points.addAll(coarse);
        points.add(to);
        // Round coarse-grid corners before visiting individual block columns.
        points = cornerCut(cornerCut(points));
        roads.add(new Road(kind, raster(points)));
    }

    private List<Point> find(Point from, Point to, Role role) {
        int start = nearest(from, role);
        int finish = nearest(to, role);
        if (start < 0 || finish < 0) return List.of();
        var open = new PriorityQueue<Node>(Comparator.comparingDouble(Node::priority).thenComparingInt(Node::cell));
        var costs = new double[GRID * GRID];
        var parent = new int[GRID * GRID];
        Arrays.fill(costs, Double.POSITIVE_INFINITY);
        Arrays.fill(parent, -1);
        costs[start] = 0;
        open.add(new Node(start, 0, 0));
        while (!open.isEmpty()) {
            var node = open.remove();
            if (node.cost > costs[node.cell]) continue;
            if (node.cell == finish) {
                var path = new ArrayList<Point>();
                for (int cell = finish; cell != -1; cell = parent[cell]) path.add(at(cell));
                Collections.reverse(path);
                return path;
            }
            int x = node.cell % GRID;
            int z = node.cell / GRID;
            Point origin = at(node.cell);
            for (int direction = 0; direction < DX.length; direction++) {
                int tx = x + DX[direction];
                int tz = z + DZ[direction];
                if (tx < 0 || tx >= GRID || tz < 0 || tz >= GRID) continue;
                int next = tz * GRID + tx;
                Point p = at(next);
                if (obstacles[next] || !onSide(p.x(), p.z(), role)) continue;
                double steep = terrain.ground(p.x(), p.z()) - terrain.ground(origin.x(), origin.z());
                double cost = node.cost + (direction % 2 == 0 ? 1.0 : 1.414)
                        * (terrain.routingCost(p.x(), p.z()) + steep * steep * 0.36);
                if (cost >= costs[next]) continue;
                costs[next] = cost;
                parent[next] = node.cell;
                double remaining = Math.sqrt(p.distanceSquared(at(finish))) / STEP;
                open.add(new Node(next, cost, cost + remaining * 0.85));
            }
        }
        return List.of();
    }

    private int nearest(Point point, Role role) {
        int best = -1;
        int distance = Integer.MAX_VALUE;
        for (int z = Math.max(0, point.z() / STEP - 8); z < Math.min(GRID, point.z() / STEP + 9); z++) {
            for (int x = Math.max(0, point.x() / STEP - 8); x < Math.min(GRID, point.x() / STEP + 9); x++) {
                int cell = z * GRID + x;
                Point p = at(cell);
                if (obstacles[cell] || !onSide(p.x(), p.z(), role)) continue;
                int delta = point.distanceSquared(p);
                if (delta < distance) {
                    best = cell;
                    distance = delta;
                }
            }
        }
        return best;
    }

    private static Point at(int cell) {
        return new Point((cell % GRID) * STEP + STEP / 2, (cell / GRID) * STEP + STEP / 2);
    }

    private static ArrayList<Point> cornerCut(List<Point> points) {
        var rounded = new ArrayList<Point>();
        rounded.add(points.getFirst());
        for (int i = 0; i + 1 < points.size(); i++) {
            var a = points.get(i);
            var b = points.get(i + 1);
            rounded.add(new Point(Math.round((3 * a.x() + b.x()) / 4.0f), Math.round((3 * a.z() + b.z()) / 4.0f)));
            rounded.add(new Point(Math.round((a.x() + 3 * b.x()) / 4.0f), Math.round((a.z() + 3 * b.z()) / 4.0f)));
        }
        rounded.add(points.getLast());
        return rounded;
    }

    static List<Point> raster(List<Point> control) {
        var points = new ArrayList<Point>();
        points.add(control.getFirst());
        for (int i = 1; i < control.size(); i++) {
            Point from = points.getLast();
            Point to = control.get(i);
            int x = from.x();
            int z = from.z();
            int dx = Math.abs(to.x() - x);
            int dz = Math.abs(to.z() - z);
            int sx = Integer.compare(to.x(), x);
            int sz = Integer.compare(to.z(), z);
            int error = 0;
            while (x != to.x() || z != to.z()) {
                if (x != to.x() && (z == to.z() || error <= 0)) {
                    x += sx;
                    error += dz;
                } else {
                    z += sz;
                    error -= dx;
                }
                points.add(new Point(x, z));
            }
        }
        return List.copyOf(points);
    }

    private record Node(int cell, double cost, double priority) {}
}

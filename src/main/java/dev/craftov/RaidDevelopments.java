package dev.craftov;

import java.util.ArrayList;
import java.util.List;

import static dev.craftov.RaidLayout.*;

final class RaidDevelopments {
    enum Kind {
        SERVICE_ROW(48, 32, false), MOTOR_POOL(48, 33, false), ALLOTMENTS(58, 36, false),
        DISTRIBUTION(76, 51, true), RAIL_TERMINAL(63, 40, true), TANK_FARM(46, 35, true),
        SECURITY_YARD(66, 46, true), UTILITIES(38, 30, true);

        final int width;
        final int depth;
        final boolean paved;

        Kind(int width, int depth, boolean paved) {
            this.width = width;
            this.depth = depth;
            this.paved = paved;
        }
    }

    record Request(Kind kind, Building anchor) {}

    record Parcel(Kind kind, Role district, Rect bounds, Facing front, int y) {
        Point local(int u, int v) {
            return switch (front) {
                case NORTH -> new Point(bounds.minX() + u, bounds.minZ() + v);
                case EAST -> new Point(bounds.maxX() - 1 - v, bounds.minZ() + u);
                case SOUTH -> new Point(bounds.maxX() - 1 - u, bounds.maxZ() - 1 - v);
                case WEST -> new Point(bounds.minX() + v, bounds.maxZ() - 1 - u);
            };
        }

        Point gate() {
            return local(kind.width / 2, 0);
        }
    }

    private record Placement(Parcel parcel, List<Point> approach, double cost) {}
    private static final int[] DISTANCES = {35, 46, 58, 73, 91};
    private static final int[] DX = {0, 1, 0, -1, 1, 1, -1, -1};
    private static final int[] DZ = {-1, 0, 1, 0, -1, 1, 1, -1};
    private final RaidTerrain terrain;
    private final RaidRoutes routes;
    private final List<Rect> occupied;
    private final List<Road> roads;
    private final List<Parcel> parcels = new ArrayList<>();

    RaidDevelopments(RaidTerrain terrain, RaidRoutes routes, List<Building> buildings, List<Road> roads,
                     List<Parcel> mainParcels) {
        this.terrain = terrain;
        this.routes = routes;
        this.roads = roads;
        occupied = new ArrayList<>(buildings.stream().map(building -> building.bounds().expand(9)).toList());
        mainParcels.stream().map(parcel -> parcel.bounds.expand(4)).forEach(occupied::add);
        parcels.addAll(mainParcels);
    }

    List<Parcel> build(List<Request> requests) {
        for (var request : requests) {
            Placement placement = find(request);
            if (placement == null) continue;
            var parcel = placement.parcel;
            occupied.add(parcel.bounds.expand(3));
            parcels.add(parcel);
            terrain.develop(parcel);
            terrain.connectParcel(placement.approach, parcel.y, parcel.kind.paved);
            roads.add(new Road(RoadKind.DRIVE, placement.approach));
        }
        return List.copyOf(parcels);
    }

    static Parcel reserve(Kind kind, Role role, Point center, Facing front, RaidTerrain terrain,
                          RaidRoutes routes, List<Rect> unavailable) {
        Parcel best = null;
        double bestCost = Double.POSITIVE_INFINITY;
        for (int dz = -45; dz <= 45; dz += 5) {
            for (int dx = -40; dx <= 40; dx += 5) {
                int x = center.x() + dx;
                int z = center.z() + dz;
                var bounds = bounds(x, z, kind, front);
                var clearance = bounds.expand(6);
                if (unavailable.stream().anyMatch(clearance::overlaps)) continue;
                int low = Integer.MAX_VALUE;
                int high = Integer.MIN_VALUE;
                int sum = 0;
                int samples = 0;
                boolean fits = true;
                for (int sz = clearance.minZ(); sz < clearance.maxZ(); sz += 4) {
                    for (int sx = clearance.minX(); sx < clearance.maxX(); sx += 4) {
                        if (!routes.onSide(sx, sz, role)) {
                            fits = false;
                            break;
                        }
                        int height = terrain.ground(sx, sz);
                        low = Math.min(low, height);
                        high = Math.max(high, height);
                        sum += height;
                        samples++;
                    }
                    if (!fits) break;
                }
                if (!fits || low < RaidTerrain.WATER) continue;
                double cost = Math.hypot(dx, dz) + (high - low) * 2;
                if (cost < bestCost) {
                    best = new Parcel(kind, role, bounds, front, Math.round((float) sum / samples));
                    bestCost = cost;
                }
            }
        }
        if (best == null) throw new UnusableLayout("No land for " + kind);
        return best;
    }

    private Placement find(Request request) {
        var anchor = request.anchor.bounds();
        int x = (anchor.minX() + anchor.maxX()) / 2;
        int z = (anchor.minZ() + anchor.maxZ()) / 2;
        var role = district(x);
        Placement best = null;
        for (int distance : DISTANCES) {
            if (best != null && best.cost < distance + 10) break;
            for (int direction = 0; direction < DX.length; direction++) {
                int step = direction < 4 ? distance : (int) (distance * 0.71);
                int cx = x + step * DX[direction];
                int cz = z + step * DZ[direction];
                for (var facing : Facing.values()) {
                    var lot = bounds(cx, cz, request.kind, facing);
                    if (!available(lot, role)) continue;
                    var placement = attach(request.kind, role, lot, facing, distance);
                    if (placement != null && (best == null || placement.cost < best.cost)) best = placement;
                }
            }
        }
        return best;
    }

    private boolean available(Rect lot, Role role) {
        var margin = lot.expand(4);
        if (!routes.onSide(margin.minX(), margin.minZ(), role)
                || !routes.onSide(margin.maxX() - 1, margin.maxZ() - 1, role)
                || occupied.stream().anyMatch(margin::overlaps)) return false;
        for (int z = lot.minZ(); z < lot.maxZ(); z++) {
            if (!routes.onSide(lot.minX(), z, role) || !routes.onSide(lot.maxX() - 1, z, role)) return false;
            for (int x = lot.minX(); x < lot.maxX(); x++) {
                if (terrain.road(x, z) || terrain.ground(x, z) <= RaidTerrain.WATER) return false;
            }
        }
        return true;
    }

    private Placement attach(Kind kind, Role role, Rect lot, Facing facing, int distance) {
        var gate = new Parcel(kind, role, lot, facing, 0).gate();
        Point target = null;
        int best = 26 * 26;
        for (int outward = 2; outward <= 24; outward++) {
            for (int lateral = -12; lateral <= 12; lateral++) {
                int x = gate.x() + facing.dx * outward + facing.dz * lateral;
                int z = gate.z() + facing.dz * outward - facing.dx * lateral;
                if (!routes.onSide(x, z, role) || !terrain.road(x, z) || terrain.bridge(x, z)) continue;
                int d = outward * outward + lateral * lateral;
                if (d >= best) continue;
                target = new Point(x, z);
                best = d;
            }
        }
        if (target == null) return null;
        var approach = RaidRoutes.raster(List.of(gate, gate.step(facing, 2), target));
        int y = terrain.walkingFloor(target.x(), target.z());
        for (var p : approach) {
            if (!routes.onSide(p.x(), p.z(), role)
                    || occupied.stream().anyMatch(rect -> rect.contains(p.x(), p.z()))) return null;
            if (terrain.road(p.x(), p.z()) && Math.abs(terrain.walkingFloor(p.x(), p.z()) - y) > 1) return null;
        }
        int cuts = 0;
        int count = 0;
        for (int z = lot.minZ(); z < lot.maxZ(); z += 6) {
            for (int x = lot.minX(); x < lot.maxX(); x += 6) {
                int difference = Math.abs(terrain.ground(x, z) - y);
                if (difference > 18) return null;
                cuts += difference;
                count++;
            }
        }
        return new Placement(new Parcel(kind, role, lot, facing, y), approach, distance * 0.64 + Math.sqrt(best)
                + 4.0 * cuts / count);
    }

    private static Rect bounds(int x, int z, Kind kind, Facing facing) {
        boolean alongX = facing == Facing.EAST || facing == Facing.WEST;
        int width = alongX ? kind.depth : kind.width;
        int depth = alongX ? kind.width : kind.depth;
        return new Rect(x - width / 2, z - depth / 2, x - width / 2 + width, z - depth / 2 + depth);
    }
}

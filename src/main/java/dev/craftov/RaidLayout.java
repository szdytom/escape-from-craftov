package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

final class RaidLayout {
    static final int EDGE = 120;
    static final int FREIGHT_START = 43;
    static final int BONDED_START = 77;

    enum Role { START, EXIT, SERVICE, FREIGHT, BONDED, HIGH }
    private static final List<Role> DISTRICTS = List.of(Role.SERVICE, Role.FREIGHT, Role.BONDED);
    enum RoadKind { AVENUE, LANE, DRIVE }

    enum Facing {
        NORTH(0, -1), EAST(1, 0), SOUTH(0, 1), WEST(-1, 0);

        final int dx;
        final int dz;

        Facing(int dx, int dz) {
            this.dx = dx;
            this.dz = dz;
        }

        Facing opposite() {
            return values()[(ordinal() + 2) % 4];
        }
    }

    record Point(int x, int z) {
        Point step(Facing facing, int length) {
            return new Point(x + facing.dx * length, z + facing.dz * length);
        }
    }

    // Maximum coordinates are exclusive.
    record Rect(int minX, int minZ, int maxX, int maxZ) {
        static Rect between(Point a, Point b) {
            return new Rect(Math.min(a.x, b.x), Math.min(a.z, b.z), Math.max(a.x, b.x) + 1,
                    Math.max(a.z, b.z) + 1);
        }

        Rect expand(int distance) {
            return new Rect(minX - distance, minZ - distance, maxX + distance, maxZ + distance);
        }

        boolean overlaps(Rect other) {
            return minX < other.maxX && maxX > other.minX && minZ < other.maxZ && maxZ > other.minZ;
        }
    }

    record Road(Point start, Point end, RoadKind kind, int radius, Rect ground) {
        Road(Point start, Point end, RoadKind kind, int radius) {
            this(start, end, kind, radius, surface(start, end, radius));
        }

        private static Rect surface(Point start, Point end, int radius) {
            if (start.equals(end) || start.x != end.x && start.z != end.z) {
                throw new IllegalArgumentException("Expected a straight road between " + start + " and " + end);
            }
            Rect strip = Rect.between(start, end);
            if (start.z == end.z) {
                return new Rect(strip.minX, strip.minZ - radius, strip.maxX, strip.maxZ + radius);
            }
            return new Rect(strip.minX - radius, strip.minZ, strip.maxX + radius, strip.maxZ);
        }
    }

    record Footprint(int width, int depth) {}

    // All templates have a centered entrance on the north face in their local coordinates.
    record Building(Role role, int variant, Footprint size, Point door, Facing front) {
        Point at(int x, int z) {
            int sideways = x - size.width / 2;
            return new Point(door.x - front.dz * sideways - front.dx * z,
                    door.z + front.dx * sideways - front.dz * z);
        }

        Rect bounds() {
            return Rect.between(at(0, 0), at(size.width - 1, size.depth - 1));
        }
    }

    record Layout(List<Road> roads, Building start, Building high, List<Building> exits, List<Building> buildings,
                  List<Integer> coast) {
        // Stepped corners form a waterfront edge, with the middle of each side available for buildings.
        int inset(int x, int z) {
            int edge = x < EDGE / 2 ? x : EDGE - 1 - x;
            int corner = (x < EDGE / 2 ? 0 : 1) + (z < EDGE / 2 ? 0 : 2);
            int cut = coast.get(corner);
            return Math.max(2, cut - edge * 2 / 3);
        }

        boolean onLand(int x, int z) {
            if (x < 2 || x >= EDGE - 2 || z < 0 || z >= EDGE) return false;
            int inset = inset(x, z);
            return z >= inset && z < EDGE - inset;
        }
    }

    private record Frontage(Point point, Facing outward, int radius) {}
    private record Street(int fromX, int toX, int fromZ, int middleZ, int toZ, int firstBend, int secondBend) {
        int at(int x) {
            if (x < firstBend) return fromZ;
            return x < secondBend ? middleZ : toZ;
        }

        void pave(List<Road> roads) {
            var points = List.of(new Point(fromX, fromZ), new Point(firstBend, fromZ),
                    new Point(firstBend, middleZ), new Point(secondBend, middleZ),
                    new Point(secondBend, toZ), new Point(toX, toZ));
            for (int i = 1; i < points.size(); i++) {
                roads.add(new Road(points.get(i - 1), points.get(i), RoadKind.AVENUE, 2));
            }
        }
    }

    static Role district(int x) {
        if (x < FREIGHT_START) return Role.SERVICE;
        return x < BONDED_START ? Role.FREIGHT : Role.BONDED;
    }

    static Layout generate(long seed, Map<Role, List<Footprint>> pool) {
        var random = new Random(seed);
        Layout best = null;
        int bestCoverage = -1;
        for (int attempt = 0; attempt < 24; attempt++) {
            Layout layout = assemble(random, pool);
            int coverage = 0;
            for (Role role : DISTRICTS) {
                int minimum = role == Role.BONDED ? 2 : 3; // The vault is an additional bonded site.
                coverage += Math.min(minimum, (int) layout.buildings.stream().filter(b -> b.role == role).count());
            }
            if (coverage == 8) return layout;
            if (coverage > bestCoverage) {
                best = layout;
                bestCoverage = coverage;
            }
        }
        return best;
    }

    private static Layout assemble(Random random, Map<Role, List<Footprint>> pool) {
        var roads = new ArrayList<Road>();
        var buildings = new ArrayList<Building>();
        int west = 11 + random.nextInt(5);
        int east = 102 + random.nextInt(6);
        var north = street(random, west, east, 29);
        var south = street(random, west, east, 90);
        north.pave(roads);
        south.pave(roads);
        link(roads, north, south, west, west);
        link(roads, north, south, east, east);
        link(roads, north, south, 48 + random.nextInt(10), 56 + random.nextInt(5));

        boolean startOnNorth = random.nextBoolean();
        var start = terminal(roads, buildings, pool, random, Role.START, startOnNorth ? north : south,
                startOnNorth ? Facing.NORTH : Facing.SOUTH, west + 5);
        var safe = terminal(roads, buildings, pool, random, Role.EXIT, startOnNorth ? south : north,
                startOnNorth ? Facing.SOUTH : Facing.NORTH, 23 + random.nextInt(6));
        var deep = terminal(roads, buildings, pool, random, Role.EXIT, startOnNorth ? north : south,
                startOnNorth ? Facing.NORTH : Facing.SOUTH, east - 4);

        int vaultVariant = random.nextInt(pool.get(Role.HIGH).size());
        var vaultSize = pool.get(Role.HIGH).get(vaultVariant);
        int vaultX = Math.min(88 + random.nextInt(5), east - vaultSize.width / 2 - 2);
        int vaultZ = 45 + random.nextInt(7);
        var vault = new Building(Role.HIGH, vaultVariant, vaultSize, new Point(vaultX, vaultZ), Facing.NORTH);
        buildings.add(vault);
        var rear = vault.at(vault.size.width / 2, vault.size.depth - 1);
        roads.add(drive(new Point(vaultX, north.at(vaultX)), vault.door, Facing.NORTH));
        roads.add(drive(new Point(vaultX, south.at(vaultX)), rear, Facing.SOUTH));

        var streets = new ArrayList<>(roads.stream().filter(road -> road.kind != RoadKind.DRIVE).toList());
        growLanes(roads, streets, buildings, north, south, random);

        var candidates = new ArrayList<Frontage>();
        for (Road road : streets) {
            Rect bounds = Rect.between(road.start, road.end);
            boolean horizontal = road.start.z == road.end.z;
            int begin = (horizontal ? bounds.minX : bounds.minZ) + 3;
            int end = (horizontal ? bounds.maxX : bounds.maxZ) - 3;
            for (int offset = begin + random.nextInt(3); offset < end; offset += 2 + random.nextInt(3)) {
                if (horizontal) {
                    candidates.add(new Frontage(new Point(offset, road.start.z), Facing.NORTH, road.radius));
                    candidates.add(new Frontage(new Point(offset, road.start.z), Facing.SOUTH, road.radius));
                } else {
                    candidates.add(new Frontage(new Point(road.start.x, offset), Facing.EAST, road.radius));
                    candidates.add(new Frontage(new Point(road.start.x, offset), Facing.WEST, road.radius));
                }
            }
        }
        Collections.shuffle(candidates, random);
        for (Role role : DISTRICTS) {
            fillFrontage(roads, buildings, candidates, pool.get(role), role, random);
        }

        return new Layout(List.copyOf(roads), start, vault, List.of(safe, deep), List.copyOf(buildings),
                random.ints(4, 6, 11).boxed().toList());
    }

    private static Street street(Random random, int west, int east, int height) {
        int variation = random.nextBoolean() ? 1 : -1;
        return new Street(west - 4, east + 4, height + random.nextInt(5) - 2,
                height + (4 + random.nextInt(4)) * variation,
                height - (2 + random.nextInt(4)) * variation,
                40 + random.nextInt(5), 65 + random.nextInt(9));
    }

    private static void link(List<Road> roads, Street north, Street south, int x1, int x2) {
        int middle = (north.at(x1) + south.at(x2)) / 2;
        var start = new Point(x1, north.at(x1));
        var end = new Point(x2, south.at(x2));
        if (x1 == x2) {
            roads.add(new Road(start, end, RoadKind.LANE, 1));
            return;
        }
        var a = new Point(x1, middle);
        var b = new Point(x2, middle);
        roads.add(new Road(start, a, RoadKind.LANE, 1));
        roads.add(new Road(a, b, RoadKind.LANE, 1));
        roads.add(new Road(b, end, RoadKind.LANE, 1));
    }

    private static void growLanes(List<Road> roads, List<Road> streets, List<Building> buildings,
                                  Street north, Street south, Random random) {
        int remaining = 1 + random.nextInt(3);
        for (int attempt = 0; attempt < 20 && remaining > 0; attempt++) {
            boolean upper = random.nextBoolean();
            var avenue = upper ? north : south;
            int x = 19 + random.nextInt(78);
            if (Math.abs(x - avenue.firstBend) < 5 || Math.abs(x - avenue.secondBend) < 5) continue;
            var joint = new Point(x, avenue.at(x));
            Facing inward = upper ? Facing.SOUTH : Facing.NORTH;
            var corner = joint.step(inward, 8 + random.nextInt(10));
            var tip = corner.step(random.nextBoolean() ? Facing.EAST : Facing.WEST, 5 + random.nextInt(10));
            if (tip.x < 7 || tip.x > EDGE - 7) continue;
            var branch = new Road(joint, corner, RoadKind.LANE, 1);
            var bend = new Road(corner, tip, RoadKind.LANE, 1);
            var awayFromJunction = new Road(joint.step(inward, 4), corner, RoadKind.LANE, 1);
            if (roads.stream().anyMatch(road -> road.ground.overlaps(awayFromJunction.ground.expand(1))
                    || road.ground.overlaps(bend.ground.expand(1)))
                    || buildings.stream().anyMatch(building -> building.bounds().expand(2).overlaps(branch.ground)
                    || building.bounds().expand(2).overlaps(bend.ground))) continue;
            roads.add(branch);
            roads.add(bend);
            streets.add(branch);
            streets.add(bend);
            remaining--;
        }
    }

    private static Building terminal(List<Road> roads, List<Building> buildings, Map<Role, List<Footprint>> pool,
                                     Random random, Role role, Street street, Facing outward, int x) {
        var options = pool.get(role);
        int variant = random.nextInt(options.size());
        var junction = new Point(x, street.at(x));
        var door = junction.step(outward, 5 + random.nextInt(3));
        var building = new Building(role, variant, options.get(variant), door, outward.opposite());
        buildings.add(building);
        roads.add(drive(junction, door, building.front));
        return building;
    }

    private static void fillFrontage(List<Road> roads, List<Building> buildings, List<Frontage> candidates,
                                     List<Footprint> options, Role role, Random random) {
        var order = new ArrayList<Integer>();
        for (int i = 0; i < options.size(); i++) order.add(i);
        Collections.shuffle(order, random);
        var used = new ArrayList<Integer>();
        int placed = 0;
        for (Frontage frontage : candidates) {
            if (placed == 5) break;
            var door = frontage.point.step(frontage.outward, frontage.radius + 2 + random.nextInt(3));
            if (district(door.x) != role) continue;
            var front = frontage.outward.opposite();
            var approach = drive(frontage.point, door, front);
            if (buildings.stream().anyMatch(other -> other.bounds().expand(1).overlaps(approach.ground))) continue;
            if (used.size() == options.size()) used.clear();
            for (int variant : order) {
                if (used.contains(variant)) continue;
                var lot = new Building(role, variant, options.get(variant), door, front);
                Rect bounds = lot.bounds();
                if (!fitsDistrict(bounds, role) || roads.stream().anyMatch(r -> r.ground.overlaps(bounds.expand(1)))
                        || buildings.stream().anyMatch(other -> other.bounds().expand(2).overlaps(bounds))) continue;
                buildings.add(lot);
                roads.add(approach);
                used.add(variant);
                placed++;
                break;
            }
        }
    }

    private static boolean fitsDistrict(Rect rect, Role role) {
        return rect.minX >= 4 && rect.maxX <= EDGE - 4 && rect.minZ >= 9 && rect.maxZ <= EDGE - 9
                && district(rect.minX) == role && district(rect.maxX - 1) == role;
    }

    private static Road drive(Point junction, Point door, Facing front) {
        return new Road(junction, door.step(front, 1), RoadKind.DRIVE, 1);
    }
}

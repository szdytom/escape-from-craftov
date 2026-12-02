package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static dev.craftov.RaidLayout.*;

final class CinderLayout {
    private static final List<Role> BANKS = List.of(Role.SERVICE, Role.FREIGHT, Role.BONDED);

    static Layout generate(long seed, Map<Role, List<Footprint>> pool) {
        var rerolls = new Random(seed);
        long candidate = seed;
        for (int attempt = 0; ; attempt++) {
            try {
                return new CinderLayout(candidate, pool).build();
            } catch (UnusableLayout failure) {
                if (attempt == 7) throw failure;
                candidate = rerolls.nextLong();
            }
        }
    }

    private final Random random;
    private final boolean mirrored;
    private final RaidTerrain terrain;
    private final RaidRoutes routes;
    private final Map<Role, List<Footprint>> pool;
    private final Map<Role, List<Integer>> variants = new EnumMap<>(Role.class);
    private final List<Building> buildings = new ArrayList<>();
    private final List<Crossing> crossings = new ArrayList<>();
    private final List<Rect> bridgeLots = new ArrayList<>();
    private final List<Rect> junctionLots = new ArrayList<>();

    private CinderLayout(long seed, Map<Role, List<Footprint>> pool) {
        this.pool = pool;
        random = new Random(seed);
        mirrored = random.nextBoolean();
        terrain = new RaidTerrain(seed, true, mirrored);
        routes = new RaidRoutes(terrain, buildings, List.of());
        for (var role : Role.values()) {
            var choices = pool.get(role);
            var order = new ArrayList<Integer>();
            for (int i = 0; i < choices.size(); i++) order.add(i);
            // Keep the extraction structures on their respective shores.
            if (role != Role.EXIT) Collections.shuffle(order, random);
            variants.put(role, order);
        }
    }

    private record Plot(int x, int z, Facing front, int junction) {}

    private static final List<List<Plot>> SITES = List.of(
            List.of(new Plot(85, 147, Facing.EAST, 0), new Plot(159, 200, Facing.WEST, 1),
                    new Plot(152, 311, Facing.WEST, 2), new Plot(87, 411, Facing.EAST, 2),
                    new Plot(155, 495, Facing.WEST, 4), new Plot(85, 637, Facing.EAST, 5)),
            List.of(new Plot(375, 123, Facing.SOUTH, 0), new Plot(439, 177, Facing.WEST, 0),
                    new Plot(369, 285, Facing.EAST, 1), new Plot(441, 387, Facing.WEST, 2),
                    new Plot(373, 489, Facing.EAST, 3), new Plot(441, 601, Facing.WEST, 4),
                    new Plot(383, 677, Facing.EAST, 5)),
            List.of(new Plot(700, 171, Facing.WEST, 0), new Plot(627, 289, Facing.EAST, 1),
                    new Plot(725, 281, Facing.WEST, 1), new Plot(617, 412, Facing.EAST, 3),
                    new Plot(716, 539, Facing.WEST, 4), new Plot(636, 633, Facing.EAST, 5)));

    private Layout build() {
        var west = new ArrayList<Point>();
        var middle = new ArrayList<Point>();
        var east = new ArrayList<Point>();
        var junctions = List.of(west, middle, east);
        RoadKind[] westBridges = {RoadKind.SERVICE_BRIDGE, RoadKind.FORTRESS_BRIDGE, RoadKind.HIGHWAY_BRIDGE,
                RoadKind.FOOTBRIDGE, RoadKind.FORTRESS_BRIDGE, RoadKind.SERVICE_BRIDGE};
        RoadKind[] eastBridges = {RoadKind.FOOTBRIDGE, RoadKind.HIGHWAY_BRIDGE, RoadKind.FORTRESS_BRIDGE,
                RoadKind.SERVICE_BRIDGE, RoadKind.FOOTBRIDGE, RoadKind.FORTRESS_BRIDGE};
        for (int i = 0; i < westBridges.length; i++) {
            int z = 143 + i * 104 + random.nextInt(-7, 8);
            int secondZ = z + (i % 2 == 0 ? 19 : -15);
            west.add(junction(141, z));
            middle.add(junction(403, (z + secondZ) / 2));
            east.add(junction(657, secondZ));
            crossing(z, false, westBridges[i]);
            crossing(secondZ, true, eastBridges[i]);
        }

        var start = site(Role.START, Role.SERVICE, 85, 73, Facing.EAST);
        var westExit = site(Role.EXIT, Role.SERVICE, 111, 731, Facing.EAST);
        var eastExit = site(Role.EXIT, Role.BONDED, 635, 723, Facing.NORTH);
        var keep = site(Role.HIGH, Role.BONDED, 719, 421, Facing.WEST);
        var districts = new ArrayList<List<Building>>();
        for (int i = 0; i < BANKS.size(); i++) {
            var bank = BANKS.get(i);
            districts.add(SITES.get(i).stream().map(p -> site(bank, bank, p.x, p.z, p.front)).toList());
        }

        for (int i = 0; i < BANKS.size(); i++) {
            var bank = junctions.get(i);
            var role = BANKS.get(i);
            for (int j = 1; j < bank.size(); j++) {
                routes.route(bank.get(j - 1), bank.get(j), i == 1 ? RoadKind.HIGHWAY : RoadKind.PAVED, role);
            }
            for (int j = 0; j < districts.get(i).size(); j++) {
                connect(districts.get(i).get(j), bank.get(SITES.get(i).get(j).junction), role);
            }
        }
        for (int i = 0; i < westBridges.length; i++) {
            link(crossings.get(2 * i), west.get(i), middle.get(i), Role.SERVICE, Role.FREIGHT);
            link(crossings.get(2 * i + 1), middle.get(i), east.get(i), Role.FREIGHT, Role.BONDED);
        }
        connect(start, west.getFirst(), Role.SERVICE);
        connect(westExit, west.getLast(), Role.SERVICE);
        connect(eastExit, east.getLast(), Role.BONDED);
        connect(keep, east.get(2), Role.BONDED);

        // The rear gate has its own trail to the southern crossings and eastern extraction.
        var rear = keep.rear().step(keep.front().opposite(), 9);
        routes.direct(rear, keep.rear(), RoadKind.DRIVE);
        routes.route(rear, east.get(4), RoadKind.TRACK, Role.BONDED);
        routes.route(approach(districts.getFirst().getLast()), approach(westExit), RoadKind.TRAIL, Role.SERVICE);

        var roads = routes.result();
        var eastFortress = crossings.get(5);
        terrain.trace(roads, eastFortress.west().z());
        verifyRoutes(roads);
        terrain.finish();
        return new Layout(roads, start, keep, List.of(westExit, eastExit), List.copyOf(buildings),
                terrain, List.copyOf(crossings), eastFortress.west().z(), List.of(), null);
    }

    private Point junction(int x, int z) {
        var point = new Point(x + random.nextInt(-5, 6), mapZ(z));
        junctionLots.add(Rect.between(point, point).expand(6));
        return point;
    }

    private void crossing(int z, boolean second, RoadKind kind) {
        z = mapZ(z);
        int x = second ? terrain.ridge(z) : terrain.river(z);
        int half = second ? 64 : 69;
        var west = new Point(x - half, z);
        var east = new Point(x + half, z);
        crossings.add(new Crossing(west, east, kind));
        bridgeLots.add(Rect.between(west, east).expand(Math.max(5, kind.radius + 2)));
    }

    private void link(Crossing crossing, Point west, Point east, Role from, Role to) {
        var approach = switch (crossing.kind()) {
            case HIGHWAY_BRIDGE, FORTRESS_BRIDGE -> RoadKind.HIGHWAY;
            case SERVICE_BRIDGE -> RoadKind.PAVED;
            default -> RoadKind.TRACK;
        };
        routes.route(west, crossing.west(), approach, from);
        routes.direct(crossing.west(), crossing.east(), crossing.kind());
        routes.route(crossing.east(), east, approach, to);
    }

    private void connect(Building building, Point junction, Role bank) {
        routes.route(junction, approach(building), RoadKind.TRACK, bank);
        routes.drive(building);
    }

    private static Point approach(Building building) {
        return building.door().step(building.front(), 9);
    }

    private int mapZ(int z) {
        return mirrored ? EDGE - 1 - z : z;
    }

    private Building site(Role role, Role bank, int x, int z, Facing front) {
        if (mirrored && (front == Facing.NORTH || front == Facing.SOUTH)) front = front.opposite();
        var order = variants.get(role);
        int index = (int) buildings.stream().filter(b -> b.role() == role).count();
        int variant = order.get(index % order.size());
        var size = pool.get(role).get(variant);
        var target = new Point(x, mapZ(z));
        Building best = null;
        double bestCost = Double.POSITIVE_INFINITY;
        for (int attempt = 0; attempt < 320; attempt++) {
            int radius = attempt < 80 ? 12 : attempt < 210 ? 26 : 39;
            var door = new Point(x + random.nextInt(-radius, radius + 1), mapZ(z + random.nextInt(-Math.min(radius, 29), Math.min(radius, 29) + 1)));
            int floor = terrain.ground(door.x(), door.z());
            var building = new Building(role, variant, size, door, front, floor);
            var apron = building.bounds().expand(6);
            var drive = Rect.between(door, approach(building)).expand(3);
            if (buildings.stream().anyMatch(other -> apron.overlaps(other.bounds().expand(4))
                    || drive.overlaps(other.bounds().expand(3)))) continue;
            if (bridgeLots.stream().anyMatch(bridge -> bridge.overlaps(apron) || bridge.overlaps(drive))
                    || junctionLots.stream().anyMatch(junction -> junction.overlaps(apron))) continue;
            if (!routes.onSide(approach(building).x(), approach(building).z(), bank)) continue;
            int low = floor;
            int high = floor;
            boolean dry = true;
            for (int pz = apron.minZ(); pz < apron.maxZ() && dry; pz++) {
                for (int px = apron.minX(); px < apron.maxX(); px++) {
                    if (!routes.onSide(px, pz, bank)) {
                        dry = false;
                        break;
                    }
                    low = Math.min(low, terrain.ground(px, pz));
                    high = Math.max(high, terrain.ground(px, pz));
                }
            }
            if (!dry) continue;
            double cost = (high - low) * 2 + door.distanceSquared(target) * 0.027;
            if (cost < bestCost) {
                best = building;
                bestCost = cost;
            }
            if (cost < 10) break;
        }
        if (best == null) throw new UnusableLayout("No dry cinder site for " + role + " near " + target);
        buildings.add(best);
        terrain.terrace(best);
        return best;
    }

    private void verifyRoutes(List<Road> roads) {
        for (var road : roads) {
            Point previous = null;
            for (var point : road.points()) {
                int x = point.x();
                int z = point.z();
                if (terrain.lava(x, z) && !terrain.bridge(x, z)) {
                    throw new UnusableLayout("Unbridged road crosses lava at " + point);
                }
                if (previous != null && Math.abs(terrain.walkingFloor(x, z)
                        - terrain.walkingFloor(previous.x(), previous.z())) > 1) {
                    throw new UnusableLayout("Conflicting cinder road grades at " + previous + " and " + point);
                }
                previous = point;
            }
        }
    }
}

package dev.craftov;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

final class RaidLayout {
    static final int EDGE = 800;
    static final int FREIGHT_START = 272;
    static final int BONDED_START = 529;
    static final int START_BUFFER = 123;

    enum Role { START, EXIT, SERVICE, FREIGHT, BONDED, HIGH }
    enum RoadKind {
        TRAIL(0), TRACK(1), PAVED(1), DRIVE(1), HIGHWAY(3),
        FOOTBRIDGE(1), SERVICE_BRIDGE(2), HIGHWAY_BRIDGE(3), FORTRESS_BRIDGE(7);

        final int radius;

        RoadKind(int radius) {
            this.radius = radius;
        }

        boolean bridge() {
            return ordinal() >= FOOTBRIDGE.ordinal();
        }

        boolean highway() {
            return this == HIGHWAY || this == HIGHWAY_BRIDGE || this == FORTRESS_BRIDGE;
        }
    }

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

        int distanceSquared(Point other) {
            int dx = x - other.x;
            int dz = z - other.z;
            return dx * dx + dz * dz;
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

        boolean contains(int x, int z) {
            return x >= minX && x < maxX && z >= minZ && z < maxZ;
        }
    }

    record Road(RoadKind kind, List<Point> points) {}
    record Footprint(int width, int depth) {}
    record Crossing(Point west, Point east, RoadKind kind) {}

    static final class UnusableLayout extends RuntimeException {
        UnusableLayout(String message) {
            super(message);
        }
    }

    // The local north face of a template contains its centered entrance.
    record Building(Role role, int variant, Footprint size, Point door, Facing front, int y) {
        Point at(int x, int z) {
            int sideways = x - size.width / 2;
            return new Point(door.x - front.dz * sideways - front.dx * z,
                    door.z + front.dx * sideways - front.dz * z);
        }

        Rect bounds() {
            return Rect.between(at(0, 0), at(size.width - 1, size.depth - 1));
        }

        Point rear() {
            return at(size.width / 2, size.depth - 1);
        }
    }

    record Layout(List<Road> roads, Building start, Building high, List<Building> exits, List<Building> buildings,
                  RaidTerrain terrain, List<Crossing> crossings, int passZ, List<RaidDevelopments.Parcel> parcels,
                  TraderCamp traderCamp, SnowLayout snow) {
        Layout(List<Road> roads, Building start, Building high, List<Building> exits, List<Building> buildings,
               RaidTerrain terrain, List<Crossing> crossings, int passZ, List<RaidDevelopments.Parcel> parcels,
               TraderCamp traderCamp) {
            this(roads, start, high, exits, buildings, terrain, crossings, passZ, parcels, traderCamp, null);
        }

        int walkingFloor(int x, int z) {
            return snow == null ? terrain.walkingFloor(x, z) : snow.ground(x, z);
        }

        Point spawn() {
            return start.at(start.size.width / 2, 6);
        }

        int bridgeZ() {
            return crossings.getFirst().west.z;
        }
    }

    static Role district(int x) {
        if (x < FREIGHT_START) return Role.SERVICE;
        return x < BONDED_START ? Role.FREIGHT : Role.BONDED;
    }

    static int region(RaidDestination destination, Layout layout, int x, int z) {
        return switch (destination) {
            case YARD -> x < FREIGHT_START ? 0 : x < BONDED_START ? 1 : 2;
            case CINDER -> x < layout.terrain().river(z) ? 0 : x < layout.terrain().ridge(z) ? 1 : 2;
            case SNOW -> layout.snow().region(x, z);
        };
    }

    static Layout generate(long seed, Map<Role, List<Footprint>> pool) {
        var rerolls = new Random(seed);
        long candidate = seed;
        for (int attempt = 0; ; attempt++) {
            try {
                return new Planner(new RaidTerrain(candidate), pool, new Random(candidate)).build();
            } catch (UnusableLayout failure) {
                if (attempt >= 5) throw failure;
                candidate = rerolls.nextLong();
            }
        }
    }

    private static final class Planner {
        private final RaidTerrain terrain;
        private final Map<Role, List<Footprint>> pool;
        private final Random random;
        private final RaidRoutes routes;
        private final boolean northbound;
        private final List<Building> buildings = new ArrayList<>();
        private final List<RaidDevelopments.Parcel> mainParcels = new ArrayList<>();
        private final List<Rect> bridgeClearances = new ArrayList<>();

        Planner(RaidTerrain terrain, Map<Role, List<Footprint>> pool, Random random) {
            this.terrain = terrain;
            this.pool = pool;
            this.random = random;
            northbound = random.nextBoolean();
            routes = new RaidRoutes(terrain, buildings, mainParcels);
        }

        Layout build() {
            var start = site(Role.START, 83, 103, Facing.EAST, 11);
            var safeExit = site(Role.EXIT, 109, 683, horizontal(), 10);
            var westFork = around(157, 235, 12);
            var marshTurn = around(168, 395, 12);
            var extractionFork = around(147, 563, 13);
            var highwayBridge = crossing(348 + random.nextInt(72), RoadKind.HIGHWAY_BRIDGE, 48);
            var serviceBridge = crossing(147 + random.nextInt(41), RoadKind.SERVICE_BRIDGE, 45);
            var footbridge = crossing(585 + random.nextInt(55), RoadKind.FOOTBRIDGE, 44);
            var freightJunction = around(391, 389, 15);
            var switchyard = around(441, 545, 14);
            int passZ = mapZ(random.nextBoolean() ? 224 + random.nextInt(64) : 480 + random.nextInt(73));
            int ridgeX = terrain.ridge(passZ);
            var passWest = new Point(ridgeX - 34, passZ);
            var passEast = new Point(ridgeX + 34, passZ);
            var bondedHill = around(632, 323, 14);
            var quarryRoad = around(633, 560, 13);
            var high = site(Role.HIGH, 701, 413, horizontal(), 14);
            var deepExit = site(Role.EXIT, 713, 680, horizontal(), 10);
            var reserved = new ArrayList<>(buildings.stream().map(building -> building.bounds().expand(13)).toList());
            reserved.addAll(bridgeClearances);
            for (var junction : List.of(westFork, marshTurn, extractionFork, freightJunction, switchyard,
                    passWest, passEast, bondedHill, quarryRoad, approach(high), high.rear().step(high.front.opposite(), 9))) {
                reserved.add(Rect.between(junction, junction).expand(11));
            }
            var depotSite = reserve(RaidDevelopments.Kind.DISTRIBUTION, Role.FREIGHT, 413, 455, Facing.NORTH, reserved);
            var switchSite = reserve(RaidDevelopments.Kind.RAIL_TERMINAL, Role.FREIGHT, 405, 620, Facing.EAST, reserved);
            var bondedSite = reserve(RaidDevelopments.Kind.SECURITY_YARD, Role.BONDED, 688, 480, Facing.NORTH, reserved);
            var hamletSite = reserve(RaidDevelopments.Kind.SERVICE_ROW, Role.SERVICE, 127, 289, Facing.EAST, reserved);

            var repair = site(Role.SERVICE, 168, 168, horizontal(), 11);
            var woodland = site(Role.SERVICE, 75, 373, horizontal(), 12);
            var wharf = site(Role.SERVICE, 176, 333, horizontal(), 9);
            var turbines = site(Role.SERVICE, 79, 529, horizontal(), 12);
            var roadside = site(Role.SERVICE, 179, 624, horizontal(), 11);
            var siding = site(Role.FREIGHT, 376, 187, horizontal(), 11);
            var dryDock = site(Role.FREIGHT, 432, 303, horizontal(), 10);
            var freight = site(Role.FREIGHT, 356, 520, horizontal(), 11);
            var loading = site(Role.FREIGHT, 368, 620, horizontal(), 10);
            var coldStore = site(Role.FREIGHT, 436, 688, horizontal(), 10);
            var watch = site(Role.BONDED, 627, 179, horizontal(), 10);
            var gatehouse = site(Role.BONDED, 607, 431, horizontal(), 10);
            var relay = site(Role.BONDED, 713, 265, horizontal(), 11);
            var quarry = site(Role.BONDED, 731, 561, horizontal(), 9);
            var depot = site(Role.BONDED, 635, 679, horizontal(), 12);

            routes.drive(start);
            routes.drive(safeExit);
            routes.drive(deepExit);
            routes.drive(high);
            var rear = high.rear().step(high.front.opposite(), 9);
            routes.direct(rear, high.rear(), RoadKind.DRIVE);

            path(approach(start), westFork, RoadKind.TRAIL, Role.SERVICE);
            path(westFork, marshTurn, RoadKind.HIGHWAY, Role.SERVICE);
            path(marshTurn, extractionFork, RoadKind.TRAIL, Role.SERVICE);
            path(extractionFork, approach(safeExit), RoadKind.TRACK, Role.SERVICE);
            connect(highwayBridge, marshTurn, freightJunction, RoadKind.HIGHWAY);
            path(freightJunction, switchyard, RoadKind.HIGHWAY, Role.FREIGHT);
            path(passZInNorth(passZ) ? freightJunction : switchyard, passWest, RoadKind.TRACK, Role.FREIGHT);
            // Two short bends break the line of sight through the cut in the ridge.
            var saddle = new Point(ridgeX - 7, passZ - 5);
            var turn = new Point(ridgeX + 7, passZ + 5);
            routes.direct(passWest, saddle, RoadKind.TRAIL);
            routes.direct(saddle, turn, RoadKind.TRAIL);
            routes.direct(turn, passEast, RoadKind.TRAIL);
            path(passEast, passZInNorth(passZ) ? bondedHill : quarryRoad, RoadKind.TRAIL, Role.BONDED);
            path(bondedHill, quarryRoad, RoadKind.PAVED, Role.BONDED);
            path(bondedHill, approach(high), RoadKind.PAVED, Role.BONDED);
            path(quarryRoad, rear, RoadKind.TRAIL, Role.BONDED);
            path(quarryRoad, approach(deepExit), RoadKind.TRAIL, Role.BONDED);

            parcelRoad(westFork, hamletSite);
            parcelRoad(freightJunction, depotSite);
            parcelRoad(switchyard, switchSite);
            parcelRoad(quarryRoad, bondedSite);

            spur(westFork, repair);
            spur(westFork, woodland);
            spur(marshTurn, wharf);
            spur(extractionFork, turbines);
            spur(extractionFork, roadside);
            spur(freightJunction, dryDock);
            spur(approach(dryDock), siding);
            spur(switchyard, freight);
            spur(switchyard, loading);
            spur(approach(loading), coldStore);
            spur(bondedHill, watch);
            spur(approach(watch), relay);
            spur(quarryRoad, gatehouse);
            spur(quarryRoad, quarry);
            spur(approach(deepExit), depot);

            connect(serviceBridge, approach(repair), approach(siding), RoadKind.TRACK);
            connect(footbridge, approach(roadside), approach(loading), RoadKind.TRAIL);
            path(approach(woodland), approach(turbines), RoadKind.TRAIL, Role.SERVICE);
            path(approach(freight), approach(dryDock), RoadKind.PAVED, Role.FREIGHT);
            path(approach(gatehouse), approach(watch), RoadKind.TRACK, Role.BONDED);

            var roads = new ArrayList<>(routes.result());
            terrain.trace(roads, passZ);
            var developments = new RaidDevelopments(terrain, routes, buildings, roads, mainParcels);
            var parcels = developments.build(List.of(
                    new RaidDevelopments.Request(RaidDevelopments.Kind.MOTOR_POOL, repair),
                    new RaidDevelopments.Request(RaidDevelopments.Kind.TANK_FARM, dryDock),
                    new RaidDevelopments.Request(RaidDevelopments.Kind.ALLOTMENTS, turbines),
                    new RaidDevelopments.Request(RaidDevelopments.Kind.TANK_FARM, quarry),
                    new RaidDevelopments.Request(RaidDevelopments.Kind.UTILITIES, relay),
                    new RaidDevelopments.Request(RaidDevelopments.Kind.MOTOR_POOL, roadside),
                    new RaidDevelopments.Request(RaidDevelopments.Kind.UTILITIES, siding)));
            var traderCamp = TraderCamp.plan(terrain, roads, start, random);
            roads.add(traderCamp.approach());
            for (var road : roads) {
                for (int i = 1; i < road.points.size(); i++) {
                    var a = road.points.get(i - 1);
                    var b = road.points.get(i);
                    if (Math.abs(terrain.walkingFloor(a.x, a.z) - terrain.walkingFloor(b.x, b.z)) > 1) {
                        throw new UnusableLayout("Conflicting road grades at " + a + " and " + b);
                    }
                }
            }
            terrain.finish();
            return new Layout(List.copyOf(roads), start, high, List.of(safeExit, deepExit),
                    List.copyOf(buildings), terrain, List.of(highwayBridge, serviceBridge, footbridge), passZ, parcels,
                    traderCamp);
        }

        private Crossing crossing(int z, RoadKind kind, int halfSpan) {
            z = mapZ(z);
            int x = terrain.river(z);
            var west = new Point(x - halfSpan, z);
            var east = new Point(x + halfSpan, z);
            bridgeClearances.add(Rect.between(west, east).expand(9));
            return new Crossing(west, east, kind);
        }

        private void connect(Crossing crossing, Point west, Point east, RoadKind approach) {
            path(west, crossing.west, approach, Role.SERVICE);
            routes.direct(crossing.west, crossing.east, crossing.kind);
            path(crossing.east, east, approach, Role.FREIGHT);
        }

        private boolean passZInNorth(int z) {
            return northbound ? z > EDGE / 2 : z < EDGE / 2;
        }

        private Facing horizontal() {
            // Rotate most entrances across the grain of the valleys.
            return random.nextInt(4) < 3 ? (random.nextBoolean() ? Facing.EAST : Facing.WEST)
                    : random.nextBoolean() ? Facing.NORTH : Facing.SOUTH;
        }

        private Point around(int x, int z, int variation) {
            return new Point(x + random.nextInt(-variation, variation + 1),
                    mapZ(z + random.nextInt(-variation, variation + 1)));
        }

        private int mapZ(int z) {
            return northbound ? EDGE - 1 - z : z;
        }

        private Building site(Role role, int x, int z, Facing front, int variation) {
            var choices = pool.get(role);
            int variant = random.nextInt(choices.size());
            var footprint = choices.get(variant);
            Role district = role == Role.EXIT ? (x < FREIGHT_START ? Role.SERVICE : Role.BONDED)
                    : role == Role.START ? Role.SERVICE : role == Role.HIGH ? Role.BONDED : role;
            Building best = null;
            double bestCost = Double.POSITIVE_INFINITY;
            for (int attempt = 0; attempt < 96; attempt++) {
                Point door = around(x, z, attempt < 48 ? variation : variation + 17);
                int y = Math.max(terrain.ground(door.x, door.z), RaidTerrain.WATER + 4);
                var candidate = new Building(role, variant, footprint, door, front, y);
                var apron = candidate.bounds().expand(8);
                var approach = Rect.between(door, approach(candidate)).expand(4);
                if (bridgeClearances.stream().anyMatch(rect -> rect.overlaps(apron) || rect.overlaps(approach))) continue;
                if (buildings.stream().anyMatch(building -> apron.overlaps(building.bounds().expand(8)))
                        || mainParcels.stream().anyMatch(parcel -> apron.overlaps(parcel.bounds().expand(5))
                        || approach.overlaps(parcel.bounds().expand(4)))) continue;
                int low = Integer.MAX_VALUE;
                int high = Integer.MIN_VALUE;
                boolean fits = true;
                for (int sz = apron.minZ(); sz < apron.maxZ(); sz += 5) {
                    for (int sx = apron.minX(); sx < apron.maxX(); sx += 5) {
                        if (!routes.onSide(sx, sz, district)) fits = false;
                        int elevation = terrain.ground(sx, sz);
                        low = Math.min(low, elevation);
                        high = Math.max(high, elevation);
                    }
                }
                if (!fits) continue;
                double cost = (high - low) * 2 + door.distanceSquared(new Point(x, mapZ(z))) * 0.035;
                if (cost < bestCost) {
                    bestCost = cost;
                    best = candidate;
                }
                if (cost < 12) break;
            }
            if (best == null) throw new UnusableLayout("No dry building site for " + role + " near " + x + "," + z);
            buildings.add(best);
            terrain.terrace(best);
            return best;
        }

        private RaidDevelopments.Parcel reserve(RaidDevelopments.Kind kind, Role role, int x, int z, Facing front,
                                               List<Rect> reserved) {
            if (northbound && (front == Facing.NORTH || front == Facing.SOUTH)) front = front.opposite();
            var center = around(x, z, 12);
            var parcel = RaidDevelopments.reserve(kind, role, center, front, terrain, routes, reserved);
            mainParcels.add(parcel);
            reserved.add(parcel.bounds().expand(7));
            terrain.develop(parcel);
            return parcel;
        }

        private void parcelRoad(Point junction, RaidDevelopments.Parcel parcel) {
            var gate = parcel.gate();
            var outside = gate.step(parcel.front(), 10);
            path(junction, outside, parcel.kind().paved ? RoadKind.PAVED : RoadKind.TRACK, parcel.district());
            routes.direct(outside, gate, RoadKind.DRIVE);
        }

        private void spur(Point from, Building building) {
            path(from, approach(building), RoadKind.TRAIL, building.role);
            routes.drive(building);
        }

        private void path(Point from, Point to, RoadKind kind, Role role) {
            routes.route(from, to, kind, role);
        }

        private Point approach(Building building) {
            return building.door.step(building.front, 9);
        }
    }
}

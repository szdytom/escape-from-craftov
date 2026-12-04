package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static dev.craftov.RaidLayout.*;

final class SnowLayout {
    static final int EDGE = 1000;
    static final int BOTTOM = 16;
    static final int TOP = 191;
    static final int FLOOR = 76;
    static final int RAIL = 37;
    static final int LAKE_HEIGHT = 72;
    static final Rect OUTER = new Rect(376, 388, 624, 612);
    static final Rect INNER = new Rect(417, 428, 583, 572);
    static final Point START = new Point(149, 838);
    static final List<Point> EXITS = List.of(new Point(111, 106), new Point(878, 862));

    enum Model {
        CABIN(17, 13), WEATHER(25, 17), PUMP(25, 17), DEPOT(39, 25), GRID(39, 25),
        STATION(35, 27), ENTRY(17, 13),
        COLD(25, 22), ARCHIVE(25, 22), CLEAN(25, 22), POWER(25, 22), WORKSHOP(25, 22),
        OBSERVATION(25, 22), ARMORY(25, 22), CONTAINMENT(25, 22);

        final Footprint size;

        Model(int width, int depth) {
            size = new Footprint(width, depth);
        }
    }

    record Module(Model model, Point door, Facing front, int floor, int crates) {
        Building footprint() {
            return new Building(Role.SERVICE, 0, model.size, door, front, floor);
        }

        Point at(int x, int z) { return footprint().at(x, z); }
        Rect bounds() { return footprint().bounds(); }
    }

    record Station(Module headhouse, Point track, Facing travel, Facing platform) {}
    record Link(Point first, Point second, int floor) {}
    record Peak(Point center, int radius, int height) {}
    record Feature(Point center, int height, boolean tree) {}

    private static final int[][] SITES = {
            {91, 225}, {285, 132}, {588, 175}, {734, 344}, {119, 655},
            {193, 459}, {330, 227}, {800, 534}, {508, 711}, {703, 861}, {914, 613},
            {164, 571}, {321, 624}, {718, 583}, {534, 296}
    };

    final long seed;
    final List<Module> outposts;
    final List<Module> service;
    final List<Module> rooms;
    final List<Station> stations;
    final List<Link> links;
    final List<Link> sideLinks;
    final List<Peak> peaks;
    final List<Point> traps;
    final List<Point> lakeOpenings;
    final List<Feature> features;
    final Rect track;
    private final byte[] road = new byte[EDGE * EDGE];
    private final byte[] pads = new byte[EDGE * EDGE];
    private final int lakeX;
    private final int lakeZ;

    static Layout generate(long seed) {
        var snow = new SnowLayout(seed);
        return new Layout(List.of(), null, null, List.of(), List.of(), null, List.of(), 0, List.of(), null, snow);
    }

    private SnowLayout(long seed) {
        this.seed = seed;
        var random = new Random(seed);
        lakeX = 232 + random.nextInt(-7, 8);
        lakeZ = 342 + random.nextInt(-7, 8);
        peaks = List.of(peak(random, 448, 133, 54), peak(random, 830, 211, 62),
                peak(random, 810, 670, 54), peak(random, 346, 853, 58));
        var lakeTrack = new Point(213 + random.nextInt(4) * 9, 507 + random.nextInt(4) * 6);
        var labTrack = new Point(642 + random.nextInt(4) * 8, 440 + random.nextInt(4) * 21);
        var southTrack = new Point(615 - random.nextInt(4) * 15, 737 + random.nextInt(4) * 10);
        track = new Rect(lakeTrack.x(), 338, labTrack.x() + 1, southTrack.z() + 1);
        // Keep the southern station on the straight even when the eastern edge moves.
        southTrack = new Point(Math.min(labTrack.x() - 36, southTrack.x()), southTrack.z());
        stations = List.of(station(lakeTrack, Facing.NORTH, Facing.WEST),
                station(labTrack, Facing.SOUTH, Facing.EAST), station(southTrack, Facing.WEST, Facing.SOUTH));

        var posts = new ArrayList<Module>();
        for (int index = 0; index < SITES.length; index++) {
            int[] site = SITES[index];
            var model = index < 5 ? Model.CABIN : index < 11
                    ? (index == 5 || index % 2 == 0 ? Model.PUMP : Model.WEATHER)
                    : (index % 2 == 0 ? Model.GRID : Model.DEPOT);
            int crates = index < 5 ? 8 : index < 11 ? 15 : random.nextInt(40, 46);
            posts.add(new Module(model, new Point(site[0] + random.nextInt(-4, 5),
                    site[1] + random.nextInt(-4, 5)), index == 5 ? Facing.EAST : Facing.SOUTH, FLOOR, crates));
        }
        outposts = List.copyOf(posts);

        var support = new ArrayList<Module>();
        var servicePositions = List.of(new Point(405, 441), new Point(405, 566),
                new Point(595, 441), new Point(595, 566), new Point(493, 423), new Point(506, 594));
        int outsideCount = random.nextInt(54, 65);
        for (int index = 0; index < servicePositions.size(); index++) {
            Facing facing = index < 2 ? Facing.EAST : index < 4 ? Facing.WEST : index == 4 ? Facing.SOUTH : Facing.NORTH;
            support.add(new Module(index % 2 == 0 ? Model.WEATHER : Model.PUMP, servicePositions.get(index),
                    facing, FLOOR, outsideCount / 6 + (index < outsideCount % 6 ? 1 : 0)));
        }
        service = List.copyOf(support);

        var roomPlans = new ArrayList<Module>();
        var connectors = new ArrayList<Link>();
        int lower = random.nextInt(6, 9);
        int upper = random.nextInt(6, 9);
        int insideCount = random.nextInt(120, 141);
        var models = new ArrayList<>(List.of(Model.COLD, Model.ARCHIVE, Model.CLEAN, Model.POWER,
                Model.WORKSHOP, Model.OBSERVATION, Model.ARMORY));
        Collections.shuffle(models, random);
        for (int floor = 0; floor < 2; floor++) {
            var slots = new ArrayList<Integer>();
            for (int index = 0; index < 10; index++) slots.add(index);
            Collections.shuffle(slots, random);
            for (int slot : slots.subList(0, floor == 0 ? lower : upper)) {
                int x = 446 + (slot % 5) * 27;
                boolean north = slot < 5;
                int z = north ? 482 - random.nextInt(0, 13) : 518 + random.nextInt(0, 13);
                int y = FLOOR + floor * 8;
                int index = roomPlans.size();
                Model model = index == 0 ? Model.CONTAINMENT : models.get((index - 1) % models.size());
                var module = new Module(model, new Point(x, z), north ? Facing.SOUTH : Facing.NORTH, y,
                        insideCount / (lower + upper) + (index < insideCount % (lower + upper) ? 1 : 0));
                roomPlans.add(module);
                connectors.add(new Link(new Point(x, north ? z + 1 : z - 1),
                        new Point(x, north ? 496 : 504), y));
            }
        }
        rooms = List.copyOf(roomPlans);
        links = List.copyOf(connectors);
        var sidePassages = new ArrayList<Link>();
        for (var west : rooms) {
            for (var east : rooms) {
                if (west.floor != east.floor || west.front != east.front
                        || east.door.x() - west.door.x() != 27) continue;
                if (random.nextInt(4) == 0) continue;
                var a = west.bounds();
                var b = east.bounds();
                int minZ = Math.max(a.minZ(), b.minZ()) + 4;
                int maxZ = Math.min(a.maxZ(), b.maxZ()) - 5;
                if (minZ > maxZ) continue;
                int z = random.nextInt(minZ, maxZ + 1);
                sidePassages.add(new Link(new Point(a.maxX() - 1, z), new Point(b.minX(), z), west.floor));
            }
        }
        sideLinks = List.copyOf(sidePassages);
        reserve(OUTER);
        for (var module : outposts) reserve(module.bounds().expand(2));
        for (var station : stations) reserve(station.headhouse.bounds().expand(2));
        reserve(entry(START).bounds().expand(2));
        for (var exit : EXITS) reserve(entry(exit).bounds().expand(2));

        var networks = List.of(
                List.of(START, new Point(62, 838), new Point(62, 122), new Point(111, 122), EXITS.getFirst()),
                List.of(START, new Point(149, 756), new Point(449, 756), new Point(449, 659),
                        new Point(653, 659), new Point(653, 811), new Point(878, 811), EXITS.getLast()),
                List.of(new Point(62, 481), new Point(366, 481), new Point(366, 500), new Point(630, 500),
                        new Point(630, 399), new Point(744, 399), new Point(744, 483), new Point(938, 483),
                        new Point(938, 811), new Point(878, 811)),
                List.of(new Point(111, 122), new Point(239, 122), new Point(239, 62), new Point(640, 62),
                        new Point(640, 218), new Point(684, 218), new Point(684, 344), new Point(744, 399)),
                List.of(new Point(366, 502), new Point(366, 241), new Point(542, 241),
                        new Point(542, 331), new Point(633, 331), new Point(633, 399)));
        var anchors = new ArrayList<Point>();
        for (var network : networks) {
            for (int i = 1; i < network.size(); i++) {
                for (var point : RaidRoutes.raster(List.of(network.get(i - 1), network.get(i)))) {
                    stripe(point, 3, (byte) 2);
                    anchors.add(point);
                }
            }
        }
        for (var module : outposts) connect(module, anchors);
        for (var station : stations) connect(station.headhouse, anchors);
        // Yard service lanes flank the inner wall and join both gate aprons.
        for (var lane : List.of(List.of(new Point(398, 503), new Point(398, 410), new Point(601, 410), new Point(601, 500)),
                List.of(new Point(398, 503), new Point(398, 586), new Point(601, 586), new Point(601, 500)))) {
            for (var point : RaidRoutes.raster(lane)) stripe(point, 2, (byte) 2);
        }

        var patches = new ArrayList<Point>();
        var details = new ArrayList<Feature>();
        for (int tries = 0; tries < 4500 && (details.size() < 147 || patches.size() < 17); tries++) {
            var p = new Point(random.nextInt(18, EDGE - 18), random.nextInt(18, EDGE - 18));
            if (!clear(p, 7)) continue;
            if (patches.size() < 17 && patches.stream().noneMatch(other -> p.distanceSquared(other) < 46 * 46)) {
                patches.add(p);
                continue;
            }
            if (details.size() < 147 && details.stream().noneMatch(other -> p.distanceSquared(other.center) < 11 * 11)) {
                boolean tree = random.nextInt(3) != 0;
                details.add(new Feature(p, tree ? random.nextInt(5, 10) : random.nextInt(4, 12), tree));
            }
        }
        traps = List.copyOf(patches);
        features = List.copyOf(details);
        lakeOpenings = List.of(new Point(lakeX - 103, lakeZ - 20), new Point(lakeX + 5, lakeZ - 86),
                new Point(lakeX + 45, lakeZ + 70));
    }

    private Peak peak(Random random, int x, int z, int radius) {
        return new Peak(new Point(x + random.nextInt(-9, 10), z + random.nextInt(-9, 10)),
                radius, random.nextInt(58, 91));
    }

    static Module entry(Point point) {
        return new Module(Model.ENTRY, point, Facing.SOUTH, FLOOR, 0);
    }

    private static Station station(Point rail, Facing travel, Facing platform) {
        var center = rail.step(platform, 22);
        var door = center.step(platform, 13);
        return new Station(new Module(Model.STATION, door, platform, FLOOR, 12), rail, travel, platform);
    }

    private void reserve(Rect lot) {
        for (int z = lot.minZ(); z < lot.maxZ(); z++) {
            for (int x = lot.minX(); x < lot.maxX(); x++) pads[index(x, z)] = 1;
        }
    }

    private void connect(Module module, List<Point> anchors) {
        Point apron = module.door.step(module.front, 6);
        Point target = anchors.stream().filter(p -> !module.bounds().contains(p.x(), p.z()))
                .min(java.util.Comparator.comparingInt(apron::distanceSquared)).orElseThrow();
        for (var point : RaidRoutes.raster(List.of(module.door, apron, target))) stripe(point, 1, (byte) 1);
    }

    private void stripe(Point point, int radius, byte kind) {
        for (int z = point.z() - radius; z <= point.z() + radius; z++) {
            for (int x = point.x() - radius; x <= point.x() + radius; x++) {
                int i = index(x, z);
                road[i] = (byte) Math.max(road[i], kind);
            }
        }
    }

    private boolean clear(Point p, int margin) {
        for (int z = p.z() - margin; z <= p.z() + margin; z++) {
            for (int x = p.x() - margin; x <= p.x() + margin; x++) {
                if (road(x, z) || pad(x, z) || lake(x, z) || peak(x, z)) return false;
            }
        }
        return true;
    }

    boolean road(int x, int z) { return road[index(x, z)] != 0; }
    boolean mainRoad(int x, int z) { return road[index(x, z)] == 2; }
    boolean pad(int x, int z) { return pads[index(x, z)] != 0; }

    private double lakeRadius(int x, int z) {
        double dx = (x - lakeX) / 138.0;
        double dz = (z - lakeZ) / 114.0;
        return dx * dx + dz * dz + Math.sin(z * 0.071) * 0.07 + Math.sin(x * 0.042) * 0.06;
    }

    boolean lake(int x, int z) { return !road(x, z) && !pad(x, z) && lakeRadius(x, z) < 1.0; }

    boolean lakeOpening(int x, int z) {
        for (var center : lakeOpenings) {
            int dx = x - center.x();
            int dz = z - center.z();
            if (dx * dx + dz * dz <= 16) return true;
        }
        return false;
    }

    private double peakRadius(Peak peak, int x, int z) {
        long dx = x - peak.center.x();
        long dz = z - peak.center.z();
        return (dx * dx + dz * dz) / (double) (peak.radius * peak.radius)
                + Math.sin(x * 0.21) * Math.cos(z * 0.16) * 0.13;
    }

    boolean peak(int x, int z) {
        if (road(x, z) || pad(x, z)) return false;
        for (var peak : peaks) if (peakRadius(peak, x, z) < 1) return true;
        return false;
    }

    int ground(int x, int z) {
        if (!inBounds(x, z)) return FLOOR;
        if (road(x, z) || pad(x, z)) return FLOOR;
        double lake = lakeRadius(x, z);
        if (lake < 1) return LAKE_HEIGHT;
        int slope = (int) ((Math.sin(x * 0.028) * Math.sin(z * 0.017)
                + Math.sin(x * 0.011 + z * 0.018)) * 2.9);
        int base = FLOOR + slope;
        if (lake < 1.26) base = LAKE_HEIGHT + (int) ((base - LAKE_HEIGHT) * (lake - 1) / 0.26);
        for (var peak : peaks) {
            double radius = peakRadius(peak, x, z);
            if (radius < 1) return base + 8 + (int) ((1 - Math.max(0, radius)) * peak.height);
        }
        return base;
    }

    static boolean inBounds(int x, int z) { return x >= 0 && z >= 0 && x < EDGE && z < EDGE; }

    int railDistance(int x, int z) {
        int dx = Math.max(track.minX() - x, x - track.maxX() + 1);
        int dz = Math.max(track.minZ() - z, z - track.maxZ() + 1);
        return dx <= 0 && dz <= 0 ? -Math.max(dx, dz) : Math.max(dx, dz);
    }

    int crateCount() {
        return stations.stream().mapToInt(s -> s.headhouse.crates).sum()
                + outposts.stream().mapToInt(Module::crates).sum()
                + service.stream().mapToInt(Module::crates).sum()
                + rooms.stream().mapToInt(Module::crates).sum();
    }

    double grain(int x, int z) {
        long value = seed + x * 0x9e3779b9L + z * 0x632be59bL;
        value = (value ^ value >>> 30) * 0xbf58476d1ce4e5b9L;
        return ((value ^ value >>> 27) & 65535) / 65536.0;
    }

    private static int index(int x, int z) { return z * EDGE + x; }
}

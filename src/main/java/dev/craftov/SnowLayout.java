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

    private record Site(String code, int region, Model model, int crates) {}

    private static final List<Site> OUTPOSTS = List.of(
            new Site("P01", 0, Model.CABIN, 8), new Site("P02", 0, Model.CABIN, 8),
            new Site("P03", 0, Model.WEATHER, 16), new Site("P04", 0, Model.CABIN, 8),
            new Site("P05", 0, Model.WEATHER, 16),
            new Site("S01", 1, Model.GRID, 34), new Site("S02", 1, Model.DEPOT, 34),
            new Site("S03", 1, Model.PUMP, 14), new Site("S04", 1, Model.DEPOT, 34),
            new Site("S05", 1, Model.WEATHER, 14), new Site("S06", 1, Model.DEPOT, 34));
    private static final List<Site> RESEARCH = List.of(
            new Site("L02", 2, Model.DEPOT, 34), new Site("L03", 2, Model.GRID, 34),
            new Site("L04", 2, Model.GRID, 34), new Site("L05", 2, Model.DEPOT, 34));

    final long seed;
    final SnowRings rings;
    final Point lab;
    final Rect labBounds;
    final Module deployment;
    final List<Module> extractions;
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
        UnusableLayout problem = null;
        for (var candidate : SnowRings.candidates(seed)) {
            try {
                var snow = new SnowLayout(seed, candidate.get());
                return new Layout(List.of(), null, null, List.of(), List.of(), null, List.of(), 0, List.of(), null, snow);
            } catch (UnusableLayout failure) {
                problem = failure;
            }
        }
        throw new UnusableLayout("No Frostfield layout for seed " + seed + ": " + problem);
    }

    private SnowLayout(long seed, SnowRings rings) {
        this.seed = seed;
        this.rings = rings;
        var random = new Random(seed);
        lakeX = 232 + random.nextInt(-7, 8);
        lakeZ = 342 + random.nextInt(-7, 8);
        peaks = List.of(peak(random, 448, 133, 54), peak(random, 830, 211, 62),
                peak(random, 810, 670, 54), peak(random, 346, 853, 58));
        lakeOpenings = List.of(new Point(lakeX - 103, lakeZ - 20), new Point(lakeX + 5, lakeZ - 86),
                new Point(lakeX + 45, lakeZ + 70));
        var drives = new ArrayList<SnowRoads.Drive>();

        lab = rings.site("L01");
        labBounds = new Rect(lab.x() - 80, lab.z() - 54, lab.x() + 80, lab.z() + 54);
        if (!available(labBounds.expand(4), 2)) throw new UnusableLayout("Laboratory parcel crosses terrain or a wall");
        reserve(labBounds);
        drives.add(new SnowRoads.Drive(labPoint(420, 500), Facing.WEST, 2));
        drives.add(new SnowRoads.Drive(labPoint(579, 500), Facing.EAST, 2));
        deployment = site(new Site("D", 0, Model.ENTRY, 0), drives);
        extractions = List.of(site(new Site("E1", 0, Model.ENTRY, 0), drives),
                site(new Site("E2", 2, Model.ENTRY, 0), drives));

        var lake = site(new Site("T1", 0, Model.STATION, 12), drives, Facing.WEST);
        var supply = site(new Site("T2", 1, Model.STATION, 12), drives, Facing.SOUTH);
        var research = site(new Site("T3", 2, Model.STATION, 12), drives, Facing.WEST);
        var lakeTrack = station(lake, Facing.NORTH);
        var supplyTrack = station(supply, Facing.EAST);
        var researchTrack = station(research, Facing.SOUTH);
        track = new Rect(lakeTrack.track.x(), supplyTrack.track.z(), researchTrack.track.x() + 1,
                researchTrack.track.z() + 55);
        stations = List.of(lakeTrack, supplyTrack, researchTrack);
        for (var station : stations) {
            for (int distance : new int[]{-29, 29}) {
                var end = station.track.step(station.travel, distance);
                if (railDistance(end.x(), end.z()) != 0) throw new UnusableLayout("Platform too close to railway bend");
            }
        }

        outposts = OUTPOSTS.stream().map(site -> site(site, drives)).toList();
        service = RESEARCH.stream().map(site -> site(site, drives)).toList();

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
                var module = new Module(model, labPoint(x, z), north ? Facing.SOUTH : Facing.NORTH, y,
                        insideCount / (lower + upper) + (index < insideCount % (lower + upper) ? 1 : 0));
                roomPlans.add(module);
                connectors.add(new Link(labPoint(x, north ? z + 1 : z - 1),
                        labPoint(x, north ? 496 : 504), y));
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
        for (var path : new SnowRoads(this).connect(drives)) {
            for (var point : RaidRoutes.raster(path.points())) {
                stripe(point, path.width() / 2, (byte) (path.width() == 7 ? 2 : 1));
            }
        }

        for (var gate : rings.gates) {
            var tangent = gate.outward().dx == 0 ? Facing.EAST : Facing.SOUTH;
            reserve(Rect.between(gate.center().step(gate.outward(), -4).step(tangent, -gate.width() / 2),
                    gate.center().step(gate.outward(), 4).step(tangent, gate.width() / 2)));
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
    }

    String siteName(Module module) {
        int outpost = outposts.indexOf(module);
        var site = outpost >= 0 ? OUTPOSTS.get(outpost) : RESEARCH.get(service.indexOf(module));
        return "snow_" + site.code.toLowerCase(java.util.Locale.ROOT);
    }

    Point labPoint(int x, int z) {
        return new Point(lab.x() + x - 500, lab.z() + z - 500);
    }

    int region(int x, int z) { return rings.region(x, z); }
    int wall(int x, int z) { return rings.wall(x, z); }
    Point lakeCenter() { return new Point(lakeX, lakeZ); }

    private Module site(Site site, List<SnowRoads.Drive> drives) {
        return site(site, drives, rings.frontage(site.code));
    }

    private Module site(Site site, List<SnowRoads.Drive> drives, Facing preferred) {
        var location = rings.site(site.code);
        for (int radius = 0; radius <= 30; radius += 5) {
            for (int z = -radius; z <= radius; z += 5) {
                for (int x = -radius; x <= radius; x += 5) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                    var center = new Point(location.x() + x, location.z() + z);
                    var door = center.step(preferred, (site.model.size.depth() - 1) / 2);
                    var module = new Module(site.model, door, preferred, FLOOR, site.crates);
                    if (!available(module.bounds().expand(5), site.region)
                            || !available(Rect.between(door, door.step(preferred, 10)), site.region)) continue;
                    reserve(module.bounds().expand(1));
                    drives.add(new SnowRoads.Drive(door, preferred, site.region));
                    return module;
                }
            }
        }
        throw new UnusableLayout("No parcel for " + site.code);
    }

    private boolean available(Rect bounds, int region) {
        if (!inBounds(bounds.minX(), bounds.minZ()) || !inBounds(bounds.maxX() - 1, bounds.maxZ() - 1)) return false;
        for (int z = bounds.minZ(); z < bounds.maxZ(); z++) {
            for (int x = bounds.minX(); x < bounds.maxX(); x++) {
                if (region(x, z) != region || wall(x, z) != 0 || pad(x, z)
                        || terrainLake(x, z) || terrainPeak(x, z)) return false;
            }
        }
        for (var gate : rings.gates) {
            var apron = Rect.between(gate.approach(true), gate.approach(false)).expand(11);
            if (bounds.overlaps(apron)) return false;
        }
        return true;
    }

    private Peak peak(Random random, int x, int z, int radius) {
        return new Peak(new Point(x + random.nextInt(-9, 10), z + random.nextInt(-9, 10)),
                radius, random.nextInt(58, 91));
    }

    private static Station station(Module headhouse, Facing travel) {
        var platform = headhouse.front;
        return new Station(headhouse, headhouse.door.step(platform.opposite(), 35), travel, platform);
    }

    private void reserve(Rect lot) {
        for (int z = lot.minZ(); z < lot.maxZ(); z++) {
            for (int x = lot.minX(); x < lot.maxX(); x++) pads[index(x, z)] = 1;
        }
    }

    private void stripe(Point point, int radius, byte kind) {
        for (int z = point.z() - radius; z <= point.z() + radius; z++) {
            for (int x = point.x() - radius; x <= point.x() + radius; x++) {
                if (!inBounds(x, z) || wall(x, z) != 0 && wall(x, z) != SnowRings.PORTAL
                        || terrainLake(x, z) || terrainPeak(x, z)) continue;
                int i = index(x, z);
                road[i] = (byte) Math.max(road[i], kind);
            }
        }
    }

    private boolean clear(Point p, int margin) {
        for (int z = p.z() - margin; z <= p.z() + margin; z++) {
            for (int x = p.x() - margin; x <= p.x() + margin; x++) {
                if (road(x, z) || pad(x, z) || wall(x, z) != 0 || lake(x, z) || peak(x, z)) return false;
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

    boolean lake(int x, int z) { return !road(x, z) && !pad(x, z) && terrainLake(x, z); }

    boolean terrainLake(int x, int z) { return lakeRadius(x, z) < 1.0; }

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
        return !road(x, z) && !pad(x, z) && terrainPeak(x, z);
    }

    boolean terrainPeak(int x, int z) {
        for (var peak : peaks) if (peakRadius(peak, x, z) < 1) return true;
        return false;
    }

    int ground(int x, int z) {
        if (!inBounds(x, z)) return FLOOR;
        if (road(x, z) || pad(x, z) || wall(x, z) == SnowRings.PORTAL) return FLOOR;
        return terrainHeight(x, z);
    }

    int terrainHeight(int x, int z) {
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

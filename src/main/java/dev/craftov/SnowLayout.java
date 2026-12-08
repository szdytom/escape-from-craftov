package dev.craftov;

import java.util.ArrayList;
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
        LAKE_PATROL(19, 17), SOUTH_PATROL(19, 17), SOUTH_WEATHER(25, 19), NORTH_PATROL(19, 17),
        EAST_SUPPLY(23, 19), GRID_STATION(39, 27), NORTH_WAREHOUSE(37, 27), EAST_PUMP(27, 21),
        LOADING_SHED(37, 27), SERVICE_STATION(25, 19), STORAGE_YARD(39, 29),
        COLD_TRIAL(37, 27), HILL_OBSERVATORY(31, 23), QUARANTINE_SHOP(29, 23), SAMPLE_YARD(37, 27),
        LAKE_RESCUE(33, 23), FISHING_SHED(17, 13), FORESTRY(23, 19), DORMITORY(33, 24),
        GRIT_SHELTER(23, 15), SNOWPLOW(37, 27), AVALANCHE(19, 16), RADIO_RELAY(27, 21),
        FIELD_INFIRMARY(31, 23),
        HEATING_PLANT(41, 31), CRAWLER_SHOP(39, 31, 2), FUEL_FARM(43, 32),
        CROP_GREENHOUSE(41, 27), ICE_DRILL(35, 27, 6),
        DEPLOYMENT(25, 21), NORTHWEST_EXIT(23, 19), SOUTHEAST_EXIT(25, 23),
        LAKE_STATION(35, 27), FIELD_STATION(35, 27), RESEARCH_STATION(35, 27),
        RECEPTION(17, 15), SORTING(17, 15), AIRLOCK(17, 15), CHANGING(17, 15), TRIAGE(17, 15),
        PRETREATMENT(17, 15), COLD(17, 15), WORKSHOP(17, 15), SECURITY(17, 15), CONTAINMENT(17, 15),
        OBSERVATION(17, 7), ARCHIVE(17, 15), DATA(17, 15), MICROSCOPY(17, 15), CHEMISTRY(17, 15),
        THERMAL(17, 15), MATERIALS(17, 15), GROWTH(17, 15), OFFICE(17, 15), POWER(17, 15),
        EXCHANGER(17, 15), REFRIGERATION(17, 15), EFFLUENT(17, 15), SEALED_STORAGE(17, 15);

        final Footprint size;
        final int belowGrade;

        Model(int width, int depth) {
            this(width, depth, 0);
        }

        Model(int width, int depth, int belowGrade) {
            size = new Footprint(width, depth);
            this.belowGrade = belowGrade;
        }

        boolean supportsSentries() {
            return switch (this) {
                case DEPLOYMENT, NORTHWEST_EXIT, SOUTHEAST_EXIT, LAKE_STATION, FIELD_STATION, RESEARCH_STATION -> false;
                default -> true;
            };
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
    enum FeatureKind { SPRUCE, BIRCH, TALL_BIRCH, LAND_ICE, LAKE_ICE }
    record Feature(Point center, int height, int radius, FeatureKind kind) {
        boolean tree() { return kind != FeatureKind.LAND_ICE && kind != FeatureKind.LAKE_ICE; }
    }

    private record Site(String code, int region, Model model, int crates) {}
    private record Room(Model model, int column, boolean north, int storey, int crates) {}

    private static final List<Site> OUTPOSTS = List.of(
            new Site("P01", 0, Model.LAKE_PATROL, 7), new Site("P02", 0, Model.SOUTH_PATROL, 7),
            new Site("P03", 0, Model.SOUTH_WEATHER, 12), new Site("P04", 0, Model.NORTH_PATROL, 7),
            new Site("P05", 0, Model.EAST_SUPPLY, 12),
            new Site("S01", 1, Model.GRID_STATION, 17), new Site("S02", 1, Model.NORTH_WAREHOUSE, 18),
            new Site("S03", 1, Model.EAST_PUMP, 12), new Site("S04", 1, Model.LOADING_SHED, 16),
            new Site("S05", 1, Model.SERVICE_STATION, 12), new Site("S06", 1, Model.STORAGE_YARD, 17),
            new Site("P06", 0, Model.LAKE_RESCUE, 16), new Site("P07", 0, Model.FISHING_SHED, 7),
            new Site("P08", 0, Model.FORESTRY, 12), new Site("P09", 0, Model.DORMITORY, 12),
            new Site("P10", 0, Model.GRIT_SHELTER, 7), new Site("P11", 0, Model.SNOWPLOW, 16),
            new Site("P12", 0, Model.AVALANCHE, 7), new Site("P13", 0, Model.RADIO_RELAY, 12),
            new Site("P14", 0, Model.FIELD_INFIRMARY, 16),
            new Site("S07", 1, Model.HEATING_PLANT, 18), new Site("S08", 1, Model.CRAWLER_SHOP, 16),
            new Site("S09", 1, Model.FUEL_FARM, 13));
    private static final List<Site> RESEARCH = List.of(
            new Site("L02", 2, Model.COLD_TRIAL, 16), new Site("L03", 2, Model.HILL_OBSERVATORY, 15),
            new Site("L04", 2, Model.QUARANTINE_SHOP, 15), new Site("L05", 2, Model.SAMPLE_YARD, 16),
            new Site("L06", 2, Model.CROP_GREENHOUSE, 14), new Site("L07", 2, Model.ICE_DRILL, 14));
    private static final List<Room> LAB = List.of(
            new Room(Model.CONTAINMENT, 4, true, 0, 8),
            new Room(Model.RECEPTION, 0, true, 0, 5), new Room(Model.CHANGING, 1, true, 0, 5),
            new Room(Model.PRETREATMENT, 0, false, 0, 6), new Room(Model.COLD, 3, true, 0, 10),
            new Room(Model.SORTING, 2, true, 0, 6), new Room(Model.AIRLOCK, 1, false, 0, 4),
            new Room(Model.TRIAGE, 2, false, 0, 5), new Room(Model.WORKSHOP, 3, false, 0, 6),
            new Room(Model.SECURITY, 4, false, 0, 6),
            new Room(Model.ARCHIVE, 0, true, 1, 5), new Room(Model.DATA, 1, true, 1, 5),
            new Room(Model.MICROSCOPY, 2, true, 1, 5), new Room(Model.CHEMISTRY, 3, true, 1, 6),
            new Room(Model.OBSERVATION, 4, true, 1, 4), new Room(Model.THERMAL, 0, false, 1, 4),
            new Room(Model.MATERIALS, 1, false, 1, 5), new Room(Model.GROWTH, 2, false, 1, 5),
            new Room(Model.OFFICE, 3, false, 1, 5),
            new Room(Model.POWER, 0, true, -1, 4), new Room(Model.EXCHANGER, 1, true, -1, 4),
            new Room(Model.REFRIGERATION, 2, true, -1, 5), new Room(Model.EFFLUENT, 3, true, -1, 5),
            new Room(Model.SEALED_STORAGE, 4, true, -1, 6));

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
    final List<Peak> peaks;
    final List<Point> traps;
    final List<Point> lakeOpenings;
    final Point fishingShedHole;
    final Point lakeRescueHole;
    final List<Feature> features;
    final List<SnowDefense.Work> works;
    private final SnowLandscape landscape;
    final Rect track;
    private final byte[] road = new byte[EDGE * EDGE];
    private final byte[] waterfront = new byte[EDGE * EDGE];
    private final byte[] aprons = new byte[EDGE * EDGE];
    private final byte[] foothills = new byte[EDGE * EDGE];
    private final byte[] shoreDepth = new byte[EDGE * EDGE];
    private final byte[] shoulderDistance = new byte[EDGE * EDGE];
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
        deployment = site(new Site("D", 0, Model.DEPLOYMENT, 0), drives);
        extractions = List.of(site(new Site("E1", 0, Model.NORTHWEST_EXIT, 0), drives),
                site(new Site("E2", 2, Model.SOUTHEAST_EXIT, 0), drives));

        var lake = site(new Site("T1", 0, Model.LAKE_STATION, 12), drives, Facing.WEST);
        var supply = site(new Site("T2", 1, Model.FIELD_STATION, 12), drives, Facing.SOUTH);
        var research = site(new Site("T3", 2, Model.RESEARCH_STATION, 12), drives, Facing.WEST);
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
        for (var room : LAB) {
            int x = 480 + room.column % 3 * 17;
            int spine = room.column < 3 ? 476 : 526;
            int z = switch (room.model) {
                case CONTAINMENT -> spine - 5;
                case OBSERVATION -> spine - 3;
                default -> spine + (room.north ? -5 : 5) + random.nextInt(-1, 2);
            };
            int y = FLOOR + room.storey * 8;
            var front = room.north ? Facing.SOUTH : Facing.NORTH;
            var module = new Module(room.model, labPoint(x, z), front, y, room.crates);
            roomPlans.add(module);
            connectors.add(new Link(module.door.step(front, 1), labPoint(x, spine + (room.north ? -2 : 2)), y));
        }
        rooms = List.copyOf(roomPlans);
        links = List.copyOf(connectors);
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

        for (var waterfront : outposts) {
            if (waterfront.model == Model.LAKE_RESCUE) cutInlet(waterfront.at(21, -9), 12);
            if (waterfront.model == Model.FISHING_SHED) cutInlet(waterfront.at(9, 21), 11);
        }
        cutInlet(lake.at(42, 14), 12);
        for (int z = 1; z <= 25; z++) {
            for (int x = 34; x <= 51; x++) {
                var p = lake.at(x, z);
                if (!inBounds(p.x(), p.z()) || road(p.x(), p.z()) || wall(p.x(), p.z()) != 0) continue;
                if (x <= 35) waterfront[index(p.x(), p.z())] = 1;
                if (x > 35 && lake(p.x(), p.z()) && (x - 42) * (x - 42) + (z - 14) * (z - 14) / 2 < 59) {
                    waterfront[index(p.x(), p.z())] = 2;
                }
            }
        }
        for (var module : outposts) {
            if (module.model != Model.LAKE_RESCUE) continue;
            for (int x = 5; x <= 25; x++) {
                for (int z = -6; z < 0; z++) {
                    var p = module.at(x, z);
                    if (!inBounds(p.x(), p.z()) || road(p.x(), p.z()) || pad(p.x(), p.z()) || wall(p.x(), p.z()) != 0) continue;
                    int i = index(p.x(), p.z());
                    shoreDepth[i] = (byte) Math.min(4, (-z + 1) / 2);
                    if (z >= -4) waterfront[i] = 3;
                }
            }
        }
        var fishingShed = outposts.stream().filter(module -> module.model == Model.FISHING_SHED).findFirst().orElseThrow();
        var lakeRescue = outposts.stream().filter(module -> module.model == Model.LAKE_RESCUE).findFirst().orElseThrow();
        fishingShedHole = openFishingHole(fishingShed.at(9, 21));
        lakeRescueHole = openFishingHole(lakeRescue.at(21, -9));

        var patches = new ArrayList<Point>();
        var sampled = new ArrayList<Point>();
        var details = new ArrayList<Feature>();
        // Retain the original mixed scatter so the land ice and traps stay in place for each seed.
        for (int tries = 0; tries < 4500 && (sampled.size() < 147 || patches.size() < 17); tries++) {
            var p = new Point(random.nextInt(18, EDGE - 18), random.nextInt(18, EDGE - 18));
            if (!clear(p, 7)) continue;
            if (patches.size() < 17 && patches.stream().noneMatch(other -> p.distanceSquared(other) < 46 * 46)) {
                patches.add(p);
                continue;
            }
            if (sampled.size() < 147 && sampled.stream().noneMatch(other -> p.distanceSquared(other) < 11 * 11)) {
                sampled.add(p);
                boolean formerTree = random.nextInt(3) != 0;
                int height = formerTree ? random.nextInt(5, 10) : random.nextInt(4, 12);
                if (!formerTree) details.add(new Feature(p, height, 2, FeatureKind.LAND_ICE));
            }
        }
        traps = List.copyOf(patches);

        outposts.forEach(this::finishGround);
        service.forEach(this::finishGround);
        finishGround(deployment);
        extractions.forEach(this::finishGround);
        stations.forEach(station -> finishGround(station.headhouse));
        gradeShoulders();

        landscape = new SnowLandscape(this, details);
        landscape.addTrees(details);
        landscape.addLakeIce(details);
        features = List.copyOf(details);
        works = SnowDefense.works(this);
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
        return site(site, drives, site.model == Model.LAKE_RESCUE ? Facing.EAST : rings.frontage(site.code));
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

    private void finishGround(Module module) {
        int width = module.model.size.width();
        int depth = module.model.size.depth();
        boolean workYard = switch (module.model) {
            case GRIT_SHELTER, SNOWPLOW, HEATING_PLANT, CRAWLER_SHOP, FIELD_STATION,
                    FIELD_INFIRMARY, DEPLOYMENT, NORTHWEST_EXIT, SOUTHEAST_EXIT,
                    FUEL_FARM, ICE_DRILL, CROP_GREENHOUSE -> true;
            default -> false;
        };
        boolean rearYard = module.model == Model.HEATING_PLANT || module.model == Model.FUEL_FARM;
        if (workYard) {
            for (int x = 1; x < width - 1; x++) {
                for (int z = -16; z <= 4; z++) {
                    if (z < -6 && (x < 3 || x > width - 5)) continue;
                    var p = module.at(x, rearYard ? depth - 1 - z : z);
                    if (!inBounds(p.x(), p.z()) || wall(p.x(), p.z()) != 0 || lake(p.x(), p.z())
                            || terrainPeak(p.x(), p.z()) || pad(p.x(), p.z()) && !module.bounds().expand(1).contains(p.x(), p.z())) continue;
                    aprons[index(p.x(), p.z())] = (byte) (module.model == Model.FIELD_STATION ? 2 : 1);
                }
            }
        }
        // Low wooded shoulders behind the buildings give the lakeside station,
        // forestry cabin and service entrances a natural slope within the snowfield.
        boolean crosswise = module.model == Model.LAKE_STATION || module.model == Model.RESEARCH_STATION;
        for (int i = 0; i < 3; i++) {
            int side = -12 + i * 25;
            var center = crosswise ? module.at(-21 - i * 4, side) : module.at(side, rearYard ? -22 - 4 * i : depth + 22 + 4 * i);
            int radius = 15 + i * 2;
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    int x = center.x() + dx, z = center.z() + dz;
                    if (!inBounds(x, z) || wall(x, z) != 0 || pad(x, z) || road(x, z) || lake(x, z)) continue;
                    double profile = 1.0 - (dx * dx + dz * dz) / (double) (radius * radius);
                    int rise = (int) Math.round(Math.max(0, profile) * (9 + 3 * i));
                    int index = index(x, z);
                    foothills[index] = (byte) Math.max(foothills[index], rise);
                }
            }
        }
    }

    int waterfront(int x, int z) { return waterfront[index(x, z)]; }

    int apron(int x, int z) { return aprons[index(x, z)]; }

    int ridgeHeight(int x, int z) { return landscape.ridgeHeight(x, z); }

    boolean clear(Point p, int margin) {
        if (!inBounds(p.x() - margin, p.z() - margin) || !inBounds(p.x() + margin, p.z() + margin)) return false;
        for (int z = p.z() - margin; z <= p.z() + margin; z++) {
            for (int x = p.x() - margin; x <= p.x() + margin; x++) {
                if (road(x, z) || pad(x, z) || apron(x, z) != 0 || wall(x, z) != 0 || lake(x, z) || peak(x, z)) return false;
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

    private void cutInlet(Point mouth, int width) {
        // Clip the shallow estuary to terrain outside parcels and roads. A
        // four-step snowy bank drops from road grade to the existing lake level.
        int dx = lakeX - mouth.x(), dz = lakeZ - mouth.z();
        int length = Math.max(Math.abs(dx), Math.abs(dz));
        for (int i = 0; i <= length; i++) {
            int cx = mouth.x() + dx * i / length, cz = mouth.z() + dz * i / length;
            if (terrainLake(cx, cz)) break;
            for (int z = cz - width; z <= cz + width; z++) {
                for (int x = cx - width; x <= cx + width; x++) {
                    int radiusSquared = (x - cx) * (x - cx) + (z - cz) * (z - cz);
                    if (radiusSquared >= width * width || !inBounds(x,z) || pad(x,z) || road(x,z)
                            || wall(x,z) != 0 || terrainPeak(x,z)) continue;
                    int depth = Math.min(4,width - (int)Math.sqrt(radiusSquared));
                    int index = index(x,z);
                    shoreDepth[index] = (byte)Math.max(shoreDepth[index], depth);
                }
            }
        }
    }

    private Point openFishingHole(Point mouth) {
        final int radius = 4;
        Point center = null;
        int closest = 32 * 32;
        for (int z = mouth.z() - 31; z <= mouth.z() + 31; z++) {
            for (int x = mouth.x() - 31; x <= mouth.x() + 31; x++) {
                var candidate = new Point(x, z);
                int distance = candidate.distanceSquared(mouth);
                if (distance >= closest || !fitsFishingHole(candidate, radius)) continue;
                center = candidate;
                closest = distance;
            }
        }
        if (center == null) throw new UnusableLayout("No fishable inlet near " + mouth);
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                if (dx * dx + dz * dz <= radius * radius) waterfront[index(center.x() + dx, center.z() + dz)] = 2;
            }
        }
        return center;
    }

    private boolean fitsFishingHole(Point center, int radius) {
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                if (dx * dx + dz * dz > radius * radius) continue;
                int x = center.x() + dx;
                int z = center.z() + dz;
                if (!inBounds(x, z) || !lake(x, z) || wall(x, z) != 0 || apron(x, z) != 0
                        || waterfront(x, z) == 1 || waterfront(x, z) == 3) return false;
            }
        }
        return true;
    }

    boolean lake(int x, int z) {
        return !road(x,z) && !pad(x,z) && (terrainLake(x,z) || shoreDepth[index(x,z)] == 4);
    }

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

    private void gradeShoulders() {
        // Manhattan distance to the nearest finished pad or carriageway, capped at twelve blocks.
        for (int z = 0; z < EDGE; z++) {
            for (int x = 0; x < EDGE; x++) {
                int i = index(x, z);
                int distance = 12;
                if (x > 0) distance = Math.min(distance, shoulderDistance[i - 1] + 1);
                if (z > 0) distance = Math.min(distance, shoulderDistance[i - EDGE] + 1);
                shoulderDistance[i] = (byte) (pads[i] != 0 || road[i] != 0 || aprons[i] != 0 ? 0 : distance);
            }
        }
        for (int z = EDGE - 1; z >= 0; z--) {
            for (int x = EDGE - 1; x >= 0; x--) {
                int i = index(x, z);
                int distance = shoulderDistance[i];
                if (x + 1 < EDGE) distance = Math.min(distance, shoulderDistance[i + 1] + 1);
                if (z + 1 < EDGE) distance = Math.min(distance, shoulderDistance[i + EDGE] + 1);
                shoulderDistance[i] = (byte) distance;
            }
        }
    }

    int ground(int x, int z) {
        if (!inBounds(x, z)) return FLOOR;
        if (road(x, z) || pad(x, z) || apron(x, z) != 0 || wall(x, z) == SnowRings.PORTAL) return FLOOR;
        int bank = shoreDepth[index(x,z)];
        if (bank > 0 && !terrainLake(x,z)) return FLOOR - bank;
        double lake = lakeRadius(x, z);
        int peak = peakRise(x, z);
        int slope;
        if (peak == 0 && lake >= 1.50) {
            slope = (int) Math.round(landscape.relief(x, z));
        } else {
            slope = oldSlope(x, z);
            if (peak == 0 && lake > 1.26) {
                double blend = (lake - 1.26) / (1.50 - 1.26);
                slope = (int) Math.round(slope + blend * (landscape.relief(x, z) - slope));
            }
        }
        int natural = terrainHeight(lake, slope, peak) + foothills[index(x, z)] + ridgeHeight(x, z);
        int distance = shoulderDistance[index(x, z)];
        if (distance >= 12 || lake < 1 || peak > 0) return natural;
        return Math.clamp(natural, FLOOR - distance / 2, FLOOR + distance / 2);
    }

    int terrainHeight(int x, int z) {
        return terrainHeight(lakeRadius(x, z), oldSlope(x, z), peakRise(x, z));
    }

    private static int oldSlope(int x, int z) {
        return (int) ((Math.sin(x * 0.028) * Math.sin(z * 0.017)
                + Math.sin(x * 0.011 + z * 0.018)) * 2.9);
    }

    private static int terrainHeight(double lake, int slope, int peak) {
        if (lake < 1) return LAKE_HEIGHT;
        int base = FLOOR + slope;
        if (lake < 1.26) base = LAKE_HEIGHT + (int) ((base - LAKE_HEIGHT) * (lake - 1) / 0.26);
        return base + peak;
    }

    private int peakRise(int x, int z) {
        for (var peak : peaks) {
            double radius = peakRadius(peak, x, z);
            if (radius < 1) return 8 + (int) ((1 - Math.max(0, radius)) * peak.height);
        }
        return 0;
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

package dev.craftov;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.loading.LoadingModList;

public final class RaidLayoutCheck {
    private static final int SEEDS = 128;

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        require(RaidLayout.EDGE == 800, 0, "Both raid maps must cover 800 by 800 blocks");
        checkStaffingScaling();
        checkRaiderRelations();
        var pool = loadFootprints();
        var cinderPool = loadFootprints("cinder_layout");
        var starts = new HashSet<Boolean>();
        var passages = new HashSet<List<Integer>>();
        var traderLocations = new HashSet<RaidLayout.Point>();
        var cinderStarts = new HashSet<Boolean>();
        var yardSpecies = new HashSet<WildlifeLayout.Species>();
        var yardPotCounts = new HashSet<Integer>();
        var cinderPotCounts = new HashSet<Integer>();
        var blazeGroupCounts = new HashSet<Integer>();
        var blazeGroupSizes = new HashSet<Integer>();
        for (long index = 0; index < SEEDS; index++) {
            long seed = (index % 2 == 0 ? index : -index) * 0x9E3779B97F4A7C15L;
            var layout = RaidLayout.generate(seed, pool);
            checkExtent(layout, seed);
            check(layout, seed);
            checkDamagedServiceBridge(layout, seed);
            checkManufacturingSites(layout, seed);
            checkYardWildlife(layout, seed, yardSpecies);
            checkRoadPatrols(layout, seed, (int) (index % 6) + 1);
            yardPotCounts.add(checkPots(RaidDestination.YARD, layout, seed));
            checkFishingSpots(RaidDestination.YARD, layout, seed);
            if (index % 6 != 5) checkRoadPatrols(layout, seed, 6);
            starts.add(layout.start().door().z() < RaidLayout.EDGE / 2);
            passages.add(List.of(layout.bridgeZ(), layout.passZ()));
            traderLocations.add(layout.traderCamp().trader());
            var cinder = CinderLayout.generate(seed, cinderPool);
            checkExtent(cinder, seed);
            checkCinder(cinder, seed);
            checkCinderWildlife(cinder, seed);
            var blazes = checkCinderBlazes(cinder, seed);
            blazeGroupCounts.add(blazes.size());
            blazes.forEach(group -> blazeGroupSizes.add(group.size()));
            checkRoadPatrols(cinder, seed, (int) (index % 4) + 1);
            cinderPotCounts.add(checkPots(RaidDestination.CINDER, cinder, seed));
            checkFishingSpots(RaidDestination.CINDER, cinder, seed);
            if (index % 4 != 3) checkRoadPatrols(cinder, seed, 4);
            cinderStarts.add(cinder.start().door().z() < RaidLayout.EDGE / 2);
            if (index % 16 == 0) {
                var repeat = RaidLayout.generate(seed, pool);
                require(layout.roads().equals(repeat.roads()) && layout.buildings().equals(repeat.buildings())
                        && layout.traderCamp().equals(repeat.traderCamp())
                        && layout.terrain().trees().equals(repeat.terrain().trees()), seed, "Non-reproducible layout");
                var repeatCinder = CinderLayout.generate(seed, cinderPool);
                require(cinder.buildings().equals(repeatCinder.buildings()) && cinder.roads().equals(repeatCinder.roads())
                        && cinder.terrain().trees().equals(repeatCinder.terrain().trees()), seed, "Non-reproducible Cinder layout");
            }
        }
        require(starts.size() == 2 && passages.size() > SEEDS / 2, 0, "Too little variation in passages or spawn regions");
        require(traderLocations.size() > SEEDS / 2, 0, "Trader locations should vary across raids");
        require(cinderStarts.size() == 2, 0, "Cinder layout never mirrors deployment");
        require(yardSpecies.size() == 10, 0, "Not all ten Cargo Yard animals appeared");
        require(blazeGroupCounts.equals(Set.of(6, 7, 8)) && blazeGroupSizes.equals(Set.of(2, 3, 4)),
                0, "Missing Cinder blaze group count or size");
        require(yardPotCounts.size() > 10 && cinderPotCounts.size() > 10, 0, "Pot counts did not vary enough");
        RaidAmbushCheck.check();
        System.out.printf("Validated %d seeds each for Cargo Yard and Cinder Reach, including road grades, "
                + "independent crossings, fortress sentry lanes, the service bridge gap, bridge-free trader access, safe extraction, "
                + "road patrol capacity, mercenary squads, recipe sites, wildlife habitats, blaze groups and pot groups.%n", SEEDS);
    }


    private static void checkStaffingScaling() {
        double health = 0;
        double direct = 0;
        double resistance = 1.01;
        for (int squad = 1; squad <= 6; squad++) {
            var staffing = RaidStaffing.forSquad(squad);
            require(staffing.npcHealthScale >= health && staffing.directFireScale >= direct
                            && staffing.playerBulletResistanceScale <= resistance && staffing.directFireScale > 0
                            && staffing.playerBulletResistanceScale > 0,
                    0, "Raid difficulty scaling must not get easier with more players");
            health = staffing.npcHealthScale;
            direct = staffing.directFireScale;
            resistance = staffing.playerBulletResistanceScale;
        }
        require(RaidStaffing.FULL.npcHealthScale > 1 && RaidStaffing.FULL.directFireScale > 1
                        && RaidStaffing.FULL.playerBulletResistanceScale < 1,
                0, "Four-player raids should receive the systematic difficulty increase");
    }

    private static List<CinderBlazes.Group> checkCinderBlazes(RaidLayout.Layout layout, long seed) {
        Predicate<BlockPos> clear = pos -> (pos.getX() / 8 + pos.getZ() / 8) % 5 != 0;
        var groups = CinderBlazes.plan(layout, seed, clear);
        require(groups.size() >= 6 && groups.size() <= 8, seed, "Incorrect number of blaze groups");
        require(groups.size() == CinderBlazes.plan(layout, seed, pos -> true).size(), seed,
                "Obstructed ground reduced the number of blaze groups");
        require(groups.equals(CinderBlazes.plan(layout, seed, clear)), seed, "Unstable blaze plan");
        var banks = new HashSet<RaidLayout.Role>();
        for (var group : groups) {
            var anchor = group.anchor();
            int x = anchor.getX();
            int z = anchor.getZ();
            banks.add(RaidLayout.district(x));
            require(group.size() >= 2 && group.size() <= 4, seed, "Incorrect blaze group size");
            require(!layout.terrain().lava(x, z) && !layout.terrain().road(x, z)
                    && !layout.terrain().yard(x, z), seed, "Blaze group on unsuitable ground");
            require(layout.crossings().stream().noneMatch(crossing ->
                    RaidLayout.Rect.between(crossing.west(), crossing.east()).expand(42).contains(x, z)),
                    seed, "Blaze group too close to a bridge");
        }
        require(banks.size() == 3, seed, "Missing blaze groups on one or more banks");
        return groups;
    }

    private static void checkFishingSpots(RaidDestination destination, RaidLayout.Layout layout, long seed) {
        for (var spot : FishingSpots.plan(destination, layout)) {
            var shore = spot.shore();
            var water = spot.water();
            var terrain = layout.terrain();
            require(terrain.ground(shore.x(), shore.z()) >= RaidTerrain.WATER
                    && terrain.ground(water.x(), water.z()) < RaidTerrain.WATER
                    && !terrain.bridge(water.x(), water.z())
                    && spot.reached(new BlockPos(water.x(), RaidTerrain.WATER, water.z()),
                            new BlockPos(shore.x(), terrain.ground(shore.x(), shore.z()) + 1, shore.z())),
                    seed, "Fishing spot misses the bank or fluid " + spot);
        }
    }

    static int checkPots(RaidDestination destination, RaidLayout.Layout layout, long seed) {
        // Simulate occupied blocks after terrain and structures are assembled.
        Predicate<BlockPos> clear = pos -> (pos.getX() / 16 + pos.getZ() / 16) % 7 != 0;
        var groups = RaidPots.plan(destination, layout, seed, List.of(), clear);
        if ((seed & 15) == 0) {
            require(groups.equals(RaidPots.plan(destination, layout, seed, List.of(), clear)), seed, "Pot plan is not deterministic");
        }
        var positions = new HashSet<BlockPos>();
        var counts = new int[3];
        boolean snow = destination == RaidDestination.SNOW;
        for (var group : groups) {
            int count = group.positions().size();
            require(count >= 4 && count <= 10, seed, "Invalid pot group size in " + destination);
            counts[group.zone()] += count;
            for (var pos : group.positions()) {
                require(clear.test(pos) && positions.add(pos), seed, "Occupied pot position at " + pos);
                int x = pos.getX();
                int z = pos.getZ();
                require(pos.getY() == layout.walkingFloor(x, z) + 1, seed, "Pot at the wrong height " + pos);
                require(snow ? !layout.snow().road(x, z) && !layout.snow().lake(x, z)
                        : !layout.terrain().road(x, z) && !layout.terrain().lava(x, z)
                                && layout.terrain().ground(x, z) > RaidTerrain.WATER, seed, "Pot on road or in fluid at " + pos);
            }
        }
        for (int count : counts) {
            require(snow ? count >= 61 && count <= 72 : count >= 45 && count <= 55,
                    seed, "Wrong pot count in " + destination + ": " + count);
        }
        return positions.size();
    }

    private static void checkYardWildlife(RaidLayout.Layout layout, long seed, HashSet<WildlifeLayout.Species> allSpecies) {
        var groups = WildlifeLayout.plan(RaidDestination.YARD, layout, seed);
        var terrain = layout.terrain();
        long species = groups.stream().map(WildlifeLayout.Group::species).distinct().count();
        require(species >= 7 && species <= 10, seed, "Wrong Cargo Yard wildlife diversity: " + species);
        require(groups.equals(WildlifeLayout.plan(RaidDestination.YARD, layout, seed)), seed, "Unstable wildlife plan");
        require(groups.stream().anyMatch(group -> group.species() == WildlifeLayout.Species.FROG), seed, "Frogs missing from riverbank");
        require(groups.stream().anyMatch(group -> group.species() == WildlifeLayout.Species.SALMON
                && layout.crossings().stream().anyMatch(crossing -> crossing.kind() == RaidLayout.RoadKind.FOOTBRIDGE
                        && Math.abs(group.anchor().getZ() - crossing.west().z()) <= 32)), seed, "No salmon near a footbridge");
        for (var group : groups) {
            allSpecies.add(group.species());
            var pos = group.anchor();
            int x = pos.getX();
            int z = pos.getZ();
            require(!terrain.road(x, z) && !terrain.yard(x, z), seed, "Wildlife occupies a road or yard");
            require(group.species().aquatic() ? pos.getY() > terrain.ground(x, z) && pos.getY() <= RaidTerrain.WATER
                    : pos.getY() > RaidTerrain.WATER, seed, "Wildlife in wrong medium: " + group);
        }
    }

    private static void checkCinderWildlife(RaidLayout.Layout layout, long seed) {
        var groups = WildlifeLayout.plan(RaidDestination.CINDER, layout, seed);
        var terrain = layout.terrain();
        require(groups.size() == 2, seed, "Both lava rivers need a strider group");
        for (var group : groups) {
            var pos = group.anchor();
            require(group.species() == WildlifeLayout.Species.STRIDER && group.size() <= 2
                    && terrain.lava(pos.getX(), pos.getZ()) && !terrain.bridge(pos.getX(), pos.getZ()), seed,
                    "Cinder wildlife outside its lava habitat");
        }
    }

    private static void checkRaiderRelations() {
        var raiders = YardGunner.Faction.RAIDERS;
        var relationships = Map.of(
                YardGunner.Faction.SCAVENGERS, YardGunner.Attitude.HOSTILE,
                YardGunner.Faction.SECURITY, YardGunner.Attitude.ALLIED,
                YardGunner.Faction.FREIGHT_CREW, YardGunner.Attitude.NEUTRAL,
                YardGunner.Faction.BOMBERS, YardGunner.Attitude.NEUTRAL,
                raiders, YardGunner.Attitude.ALLIED);
        relationships.forEach((other, attitude) -> require(raiders.attitudeTo(other) == attitude
                && other.attitudeTo(raiders) == attitude, 0, "Incorrect mutual raider relation with " + other));
    }

    private static void checkExtent(RaidLayout.Layout layout, long seed) {
        int edge = RaidLayout.EDGE;
        var spawn = layout.spawn();
        var westExit = layout.exits().getFirst().door();
        var eastExit = layout.exits().getLast().door();
        require(spawn.x() < edge / 4 && eastExit.x() > edge * 3 / 4
                        && Math.abs(westExit.z() - spawn.z()) > edge * 3 / 5,
                seed, "Deployment and extraction should span the expanded districts");
    }

    private static void checkManufacturingSites(RaidLayout.Layout layout, long seed) {
        for (var kind : RaidDevelopments.Kind.values()) {
            var target = ManufacturingLoot.parcelDestination(layout, kind);
            var parcels = layout.parcels().stream().filter(parcel -> parcel.kind() == target).toList();
            var marked = parcels.stream().filter(parcel -> ManufacturingLoot.designatedParcel(layout, parcel)).toList();
            require(marked.size() == 1 && parcels.stream().allMatch(parcel -> parcel.gate().z() >= marked.getFirst().gate().z()),
                    seed, "Manufacturing crate must be at the northern " + kind);
        }
    }

    private static void checkRoadPatrols(RaidLayout.Layout layout, long seed, int squadSize) {
        var start = new BlockPos(layout.spawn().x(), layout.start().y() + 1, layout.spawn().z());
        var exits = new ArrayList<ArenaWorld.Exit>();
        var sites = new ArrayList<BlockPos>();
        for (var building : layout.buildings()) {
            var bounds = building.bounds();
            if (building.role() == RaidLayout.Role.EXIT) {
                var area = new AABB(bounds.minX(), building.y(), bounds.minZ(), bounds.maxX(), building.y() + 5, bounds.maxZ());
                exits.add(new ArenaWorld.Exit(BlockPos.ZERO, BlockPos.ZERO, area));
            } else if (building.role() != RaidLayout.Role.START) {
                addSiteCorners(sites, bounds);
            }
        }
        layout.parcels().forEach(parcel -> addSiteCorners(sites, parcel.bounds()));
        for (var crossing : layout.crossings()) {
            if (crossing.kind() != RaidLayout.RoadKind.FORTRESS_BRIDGE) continue;
            sites.add(new BlockPos(crossing.west().x() + 21, 0, crossing.west().z()));
            sites.add(new BlockPos(crossing.east().x() - 21, 0, crossing.east().z()));
        }
        boolean cinder = layout.terrain().cinder();
        var districts = RaidPatrols.mercenaryDistricts(cinder, squadSize);
        var patrols = RaidPatrols.plan(layout, start, exits, sites, districts, new java.util.Random(seed), pos -> true);
        int archers = 0;
        for (var region : List.of(RaidLayout.Role.SERVICE, RaidLayout.Role.FREIGHT, RaidLayout.Role.BONDED)) {
            int count = (int) patrols.stream().filter(p -> p.kind() == RaidPatrols.Kind.ARCHER
                    && RaidLayout.district(p.pos().getX()) == region).count();
            require(cinder ? count == 3 || count == 4 : count == 0, seed, "Wrong extra archer count in " + region + ": " + count);
            archers += count;
        }
        require(patrols.size() == RaidPatrols.QUOTA + archers, seed,
                "Road network supports only " + patrols.size() + " patrol gunners, Cinder=" + cinder + ", players=" + squadSize);
        var groupSizes = new HashMap<Integer, Integer>();
        var mercenaries = new HashMap<Integer, RaidPatrols.Patrol>();
        var spawns = new HashSet<BlockPos>();
        var roadPoints = new HashSet<RaidLayout.Point>();
        for (var road : layout.roads()) {
            if (!road.kind().bridge() && road.kind() != RaidLayout.RoadKind.DRIVE) roadPoints.addAll(road.points());
        }
        for (int i = 0; i < patrols.size(); i++) {
            var patrol = patrols.get(i);
            require(spawns.add(patrol.pos()), seed, "Patrols should have distinct spawns");
            int size = groupSizes.merge(patrol.group(), 1, Integer::sum);
            require(size <= (patrol.mercenary() ? 3 : 2), seed, "Patrol group is too large");
            var anchor = patrol.pos();
            if (patrol.mercenary()) {
                var leader = mercenaries.putIfAbsent(patrol.group(), patrol);
                if (leader != null) require(patrol.route().equals(leader.route()), seed, "Mercenaries must share a route");
                anchor = patrol.route().getFirst();
                require(mercenaries.get(patrol.group()).pos().equals(anchor), seed, "Route must start at the mercenary anchor");
                require(RaidEncounters.horizontalDistanceSquared(anchor, patrol.pos()) <= 10 * 10, seed,
                        "Mercenary member is too far from its spawn group");
            }
            require(patrol.route().stream().distinct().count() >= 3, seed, "Patrol has too few distinct waypoints");
            for (BlockPos point : patrol.route()) {
                require(point.distSqr(anchor) <= 16 * 16 && RaidEncounters.allowed(point, start, exits)
                        && RaidLayout.district(point.getX()) == RaidLayout.district(patrol.pos().getX())
                        && roadPoints.contains(new RaidLayout.Point(point.getX(), point.getZ())), seed,
                        "Patrol waypoint is outside its permitted path");
                if (patrol.mercenary() && RaidLayout.district(anchor.getX()) == RaidLayout.Role.SERVICE) {
                    require(point.getX() >= RaidLayout.FREIGHT_START / 2, seed,
                            "Service mercenaries should stay in the eastern half");
                }
            }
            require(sites.stream().allMatch(site -> RaidEncounters.horizontalDistanceSquared(patrol.pos(), site)
                    >= RaidPatrols.SITE_CLEARANCE * RaidPatrols.SITE_CLEARANCE), seed, "Patrol too close to a site");
            for (int j = 0; j < i; j++) {
                var other = patrols.get(j);
                if (patrol.group() == other.group()) continue;
                int minimum = Math.min(patrol.pos().getX(), other.pos().getX()) < RaidLayout.FREIGHT_START
                        ? RaidPatrols.WEST_SPACING : RaidPatrols.SPACING;
                if (size == 2 || groupSizes.get(other.group()) == 2) minimum = RaidPatrols.SITE_CLEARANCE;
                if (patrol.kind() == RaidPatrols.Kind.ARCHER || other.kind() == RaidPatrols.Kind.ARCHER) {
                    minimum = RaidPatrols.ARCHER_SPACING;
                }
                require(RaidEncounters.horizontalDistanceSquared(patrol.pos(), other.pos()) >= minimum * minimum,
                        seed, "Patrols are too close horizontally");
            }
        }
        int expected = cinder ? Math.min(5, squadSize + 2) : squadSize <= 2 ? 2 : 3;
        require(mercenaries.size() == expected, seed, "Expected " + expected + " mercenary squads for "
                + squadSize + " players, Cinder=" + cinder + ", got " + mercenaries.size());
        var remainingDistricts = new ArrayList<>(districts);
        for (var entry : mercenaries.entrySet()) {
            require(groupSizes.get(entry.getKey()) == 3, seed, "Expected a complete mercenary squad");
            var anchor = entry.getValue().pos();
            require(remainingDistricts.remove(RaidLayout.district(anchor.getX())), seed, "Unexpected mercenary district");
            for (var other : mercenaries.values()) {
                require(other.pos().equals(anchor) || RaidEncounters.horizontalDistanceSquared(anchor, other.pos())
                        >= RaidPatrols.MERCENARY_SPACING * RaidPatrols.MERCENARY_SPACING, seed, "Mercenary squads are too close");
            }
        }
    }

    private static void addSiteCorners(List<BlockPos> sites, RaidLayout.Rect bounds) {
        for (int x : new int[] {bounds.minX(), bounds.maxX() - 1}) {
            for (int z : new int[] {bounds.minZ(), bounds.maxZ() - 1}) sites.add(new BlockPos(x, 0, z));
        }
    }

    static Map<RaidLayout.Role, List<RaidLayout.Footprint>> loadFootprints() throws Exception {
        return loadFootprints("settlement_layout");
    }

    static Map<RaidLayout.Role, List<RaidLayout.Footprint>> loadFootprints(String catalog) throws Exception {
        var pool = new EnumMap<RaidLayout.Role, List<RaidLayout.Footprint>>(RaidLayout.Role.class);
        try (var stream = RaidLayoutCheck.class.getResourceAsStream("/data/craftov/craftov/" + catalog + ".json");
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            var modules = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("modules");
            for (var entry : modules) {
                var module = entry.getAsJsonObject();
                var size = module.getAsJsonArray("size");
                var role = RaidLayout.Role.valueOf(module.get("role").getAsString());
                pool.computeIfAbsent(role, ignored -> new ArrayList<>())
                        .add(new RaidLayout.Footprint(size.get(0).getAsInt(), size.get(2).getAsInt()));
            }
        }
        return pool;
    }

    private static void checkCinder(RaidLayout.Layout layout, long seed) {
        require(layout.traderCamp() == null, seed, "The trader should only appear in Cargo Yard");
        var terrain = layout.terrain();
        int lava = 0;
        int aroundAsh = 0;
        int underCanopy = 0;
        var cover = new HashSet<RaidTerrain.Surface>();
        for (int z = 0; z < RaidLayout.EDGE; z++) {
            require(terrain.ground(terrain.river(z), z) < RaidTerrain.WATER
                    && terrain.ground(terrain.ridge(z), z) < RaidTerrain.WATER, seed, "Broken lava river");
            for (int x = 0; x < RaidLayout.EDGE; x++) {
                if (terrain.ground(x, z) < RaidTerrain.WATER) lava++;
                var surface = terrain.surface(x, z);
                cover.add(surface);
                switch (surface) {
                    case ASHFALL, SOUL, BASALT -> aroundAsh++;
                    case CRIMSON, WARPED -> underCanopy++;
                    default -> { }
                }
            }
        }
        require(lava >= RaidLayout.EDGE * RaidLayout.EDGE * 0.30
                && cover.containsAll(List.of(RaidTerrain.Surface.CRIMSON, RaidTerrain.Surface.WARPED,
                RaidTerrain.Surface.BASALT, RaidTerrain.Surface.SOUL)), seed, "Cinder terrain lacks lava or biomes");
        require(aroundAsh > underCanopy * 1.9 && terrain.trees().size() < RaidLayout.EDGE * RaidLayout.EDGE * (650.0 / 360_000)
                && terrain.trees().stream().anyMatch(RaidTerrain.Tree::pine)
                && terrain.trees().stream().anyMatch(tree -> !tree.pine()), seed, "Cinder fungal stands should be sparse");
        for (var road : layout.roads()) {
            for (int i = 1; i < road.points().size(); i++) {
                var a = road.points().get(i - 1);
                var b = road.points().get(i);
                require(a.distanceSquared(b) == 1 && terrain.road(a.x(), a.z()) && terrain.road(b.x(), b.z())
                        && Math.abs(terrain.walkingFloor(a.x(), a.z()) - terrain.walkingFloor(b.x(), b.z())) <= 1,
                        seed, "Cinder road has a gap or impassable grade");
            }
        }
        var spawn = layout.spawn();
        var reached = flood(terrain, spawn, unused -> true);
        require(layout.buildings().size() >= 23, seed, "Missing Cinder structures");
        for (var building : layout.buildings()) {
            require(contains(reached, building.door()), seed, "Cinder site is unreachable: " + building.role());
            var lot = building.bounds();
            for (int z = lot.minZ(); z < lot.maxZ(); z++) {
                for (int x = lot.minX(); x < lot.maxX(); x++) {
                    require(!terrain.lava(x, z) && terrain.walkingFloor(x, z) == building.y(), seed, "Unsafe Cinder pad");
                }
            }
        }
        var westExit = layout.exits().getFirst().door();
        var eastExit = layout.exits().getLast().door();
        require(spawn.distanceSquared(westExit) > 350 * 350, seed, "Cinder west extraction is too close");
        var noBridges = flood(terrain, spawn, point -> !terrain.lava(point.x(), point.z()));
        require(contains(noBridges, westExit) && !contains(noBridges, eastExit), seed, "Incorrect Cinder extraction routing");
        var rear = flood(terrain, spawn, point -> !point.equals(layout.high().door()));
        require(contains(rear, layout.high().rear()), seed, "Cinder citadel needs an independent rear approach");
        var crossings = layout.crossings();
        require(crossings.size() == 12 && crossings.stream()
                .filter(crossing -> crossing.kind() == RaidLayout.RoadKind.FORTRESS_BRIDGE).count() == 4,
                seed, "Expected twelve Cinder bridges including four fortress corridors");
        for (var crossing : crossings) {
            if (crossing.kind() != RaidLayout.RoadKind.FORTRESS_BRIDGE) continue;
            int west = crossing.west().x();
            int east = crossing.east().x();
            int z = crossing.west().z();
            require(east - west >= 90 && terrain.bridgeKind((west + east) / 2, z - 7) == crossing.kind()
                    && terrain.bridgeKind((west + east) / 2, z + 7) == crossing.kind(), seed, "Fortress deck is too small");
            int wetSpan = 0;
            for (int x = west + 12; x <= east - 12; x++) {
                if (terrain.lava(x, z)) wetSpan++;
                require(terrain.walkingFloor(x, z) == terrain.walkingFloor(x, z + 4)
                        && terrain.walkingFloor(x, z) == terrain.walkingFloor(x, z - 4), seed, "Unlevel fortress gallery");
            }
            require(wetSpan >= 40, seed, "Fortress should cross a broad lava channel");
        }
        for (var bridge : CinderBridge.in(layout)) checkBridgeSentryLanes(layout, bridge, seed);
        for (int i = 0; i < 6; i++) {
            var first = crossings.get(i * 2);
            var second = crossings.get(((i + 1) % 6) * 2 + 1);
            var pair = flood(terrain, spawn, point -> !terrain.lava(point.x(), point.z())
                    || onBridge(first, point) || onBridge(second, point));
            require(contains(pair, eastExit), seed, "Cinder crossing pair cannot reach east extraction");
        }
    }

    private static void checkBridgeSentryLanes(RaidLayout.Layout layout, CinderBridge bridge, long seed) {
        var bounds = bridge.bounds();
        var mounts = bridge.mounts(layout);
        require(mounts.size() == 8, seed, "Expected eight fortress sentry mounts");
        double centerX = (bounds.minX() + bounds.maxX()) * 0.5;
        double centerZ = (bounds.minZ() + bounds.maxZ()) * 0.5;
        int deckY = ArenaWorld.deckPosition(layout, (int) centerX, (int) centerZ).getY();
        for (var mount : mounts) {
            double mountX = mount.pos().getX() + 0.5;
            double behind = mountX - Math.signum(centerX - mountX);
            var lane = bridge.fireLane(layout, mount).save();
            require(CinderBridge.FireLane.contains(lane, mountX, centerX, deckY, centerZ), seed,
                    "Sentry cannot cover its own bridge deck at " + mount.pos());
            require(!CinderBridge.FireLane.contains(lane, mountX, behind, deckY, centerZ)
                    && !CinderBridge.FireLane.contains(lane, mountX, mountX, deckY, centerZ), seed,
                    "Sentry lane points sideways or toward the bank at " + mount.pos());
            require(!CinderBridge.FireLane.contains(lane, mountX, centerX, deckY, bounds.minZ() - 0.01)
                    && !CinderBridge.FireLane.contains(lane, mountX, centerX, deckY, bounds.maxZ()), seed,
                    "Sentry lane reaches outside the bridge width at " + mount.pos());
            require(!CinderBridge.FireLane.contains(lane, mountX, bounds.minX() - 0.01, deckY, centerZ)
                    && !CinderBridge.FireLane.contains(lane, mountX, bounds.maxX(), deckY, centerZ)
                    && !CinderBridge.FireLane.contains(lane, mountX, centerX, deckY - 0.01, centerZ), seed,
                    "Sentry lane extends beyond the bridge ends or under the deck at " + mount.pos());
        }
    }

    private static boolean onBridge(RaidLayout.Crossing bridge, RaidLayout.Point point) {
        int radius = bridge.kind().radius;
        return Math.abs(bridge.west().z() - point.z()) <= radius
                && point.x() >= bridge.west().x() - radius && point.x() <= bridge.east().x() + radius;
    }

    private static void check(RaidLayout.Layout layout, long seed) {
        var terrain = layout.terrain();
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        int water = 0;
        for (int z = 0; z < RaidLayout.EDGE; z++) {
            for (int x = 0; x < RaidLayout.EDGE; x++) {
                int y = terrain.ground(x, z);
                low = Math.min(low, y);
                high = Math.max(high, y);
                if (y < RaidTerrain.WATER) water++;
            }
        }
        require(low > RaidTerrain.BEDROCK && high < RaidTerrain.TOP - 8 && high - low > 42,
                seed, "Terrain lacks relief or exceeds its generation band");
        require(water > 9_000 && terrain.trees().size() > 950, seed, "Missing river or woodlands");

        var buildings = layout.buildings();
        for (int index = 0; index < buildings.size(); index++) {
            var building = buildings.get(index);
            var lot = building.bounds();
            for (var other : buildings.subList(0, index)) {
                require(!lot.expand(5).overlaps(other.bounds()), seed, "Overlapping building pads");
            }
            for (int z = lot.minZ(); z < lot.maxZ(); z++) {
                for (int x = lot.minX(); x < lot.maxX(); x++) {
                    require(terrain.walkingFloor(x, z) == building.y(), seed, "Building has no level foundation");
                }
            }
        }

        var crossings = layout.crossings();
        require(crossings.size() == 3 && crossings.stream().map(RaidLayout.Crossing::kind).distinct().count() == 3,
                seed, "Expected three different river crossings");
        var main = crossings.getFirst();
        int midX = (main.west().x() + main.east().x()) / 2;
        require(main.kind().highway() && terrain.bridge(midX, main.west().z() - 3)
                && terrain.bridge(midX, main.west().z() + 3), seed, "Missing wide highway deck");
        int highwayLength = layout.roads().stream().filter(road -> road.kind() == RaidLayout.RoadKind.HIGHWAY)
                .mapToInt(road -> road.points().size() - 1).sum();
        require(highwayLength >= 180, seed, "Highway should link several destinations on both banks");
        for (var road : layout.roads()) {
            for (int index = 1; index < road.points().size(); index++) {
                var a = road.points().get(index - 1);
                var b = road.points().get(index);
                require(a.distanceSquared(b) == 1 && terrain.road(a.x(), a.z()) && terrain.road(b.x(), b.z()),
                        seed, "Disconnected route");
                require(Math.abs(terrain.walkingFloor(a.x(), a.z()) - terrain.walkingFloor(b.x(), b.z())) <= 1,
                        seed, "An intended route requires climbing a cliff at " + a + " → " + b);
            }
        }

        var spawn = layout.spawn();
        var westExit = layout.exits().getFirst().door();
        require(spawn.distanceSquared(westExit) > 300 * 300, seed, "Safe extraction is too close to deployment");
        var reached = flood(terrain, spawn, unused -> true);
        for (var building : buildings) {
            require(contains(reached, building.door()), seed, "Unreachable building " + building.role());
        }
        var parcels = layout.parcels();
        require(parcels.size() >= 4, seed, "Missing main facilities");
        for (int index = 0; index < parcels.size(); index++) {
            var parcel = parcels.get(index);
            require(contains(reached, parcel.gate()), seed, "Unreachable facility " + parcel.kind());
            require(buildings.stream().noneMatch(building -> parcel.bounds().overlaps(building.bounds())),
                    seed, "Facility overlaps an existing building");
            for (var other : parcels.subList(0, index)) {
                require(!parcel.bounds().overlaps(other.bounds()), seed, "Overlapping facilities");
            }
        }
        require(contains(reached, layout.high().rear()), seed, "Unreachable rear entrance to the vault");
        var west = flood(terrain, spawn, point -> !terrain.bridge(point.x(), point.z()));
        require(contains(west, westExit), seed, "West extraction requires the bridge");
        checkTraderCamp(layout, west, seed);
        require(!contains(west, layout.high().door()), seed, "Road bypasses the river crossings");
        for (var crossing : crossings) {
            var single = flood(terrain, spawn, point -> !terrain.bridge(point.x(), point.z())
                    || Math.abs(point.z() - crossing.west().z()) <= crossing.kind().radius);
            require(contains(single, layout.high().door()), seed, "A river crossing cannot be used independently");
        }

        var beforePass = flood(terrain, spawn, point -> Math.abs(point.x() - terrain.ridge(point.z())) > 3);
        require(!contains(beforePass, layout.high().door()), seed, "Road bypasses the ridge");
        var toRear = flood(terrain, spawn, point -> !point.equals(layout.high().door()));
        require(contains(toRear, layout.high().rear()), seed, "Vault approaches must work independently");
    }

    private static void checkTraderCamp(RaidLayout.Layout layout, boolean[][] west, long seed) {
        var camp = layout.traderCamp();
        require(camp != null, seed, "Missing Cargo Yard trader camp");
        require(contains(west, camp.gate()) && contains(west, camp.trader()), seed, "Trader requires crossing a bridge");
        var terrain = layout.terrain();
        var lot = camp.bounds();
        for (int z = lot.minZ(); z < lot.maxZ(); z++) {
            for (int x = lot.minX(); x < lot.maxX(); x++) {
                require(x < terrain.river(z) && terrain.yard(x, z) && terrain.walkingFloor(x, z) == camp.y(),
                        seed, "Trader camp needs a dry, level site on the west bank");
            }
        }
        var branch = camp.approach();
        require(layout.roads().contains(branch), seed, "Trader camp needs a generated approach road");
        for (var point : branch.points()) {
            require(contains(west, point) && terrain.walkingFloor(point.x(), point.z()) == camp.y(),
                    seed, "Trader approach does not connect to the west road network");
        }
    }

    private static void checkDamagedServiceBridge(RaidLayout.Layout layout, long seed) {
        var terrain = layout.terrain();
        var crossing = layout.crossings().stream().filter(c -> c.kind() == RaidLayout.RoadKind.SERVICE_BRIDGE)
                .findFirst().orElseThrow();
        var gap = ServiceBridge.gap(crossing);
        var bounds = gap.bounds();
        var westEdges = new HashSet<Integer>();
        var eastEdges = new HashSet<Integer>();
        for (int z = bounds.minZ(); z < bounds.maxZ(); z++) {
            int west = gap.westEdge(z);
            int east = gap.eastEdge(z);
            westEdges.add(west);
            eastEdges.add(east);
            for (int x = west; x < east; x++) {
                require(terrain.bridge(x, z) && terrain.bridgeKind(x, z) == crossing.kind()
                                && terrain.ground(x, z) < RaidTerrain.WATER,
                        seed, "Service bridge gap must cut through the deck over water");
            }
        }
        require(westEdges.size() >= 3 && eastEdges.size() >= 3, seed, "Both bridge edges should be uneven");
        int clearFrom = java.util.Collections.max(westEdges);
        int clearUntil = java.util.Collections.min(eastEdges);
        require(clearUntil - clearFrom >= 8, seed, "The gap should be too wide to jump across");
        for (int x = clearFrom; x < clearUntil; x++) {
            require(!terrain.bridge(x, bounds.minZ() - 1) && !terrain.bridge(x, bounds.maxZ()), seed,
                    "Service bridge gap leaves a lane intact");
        }

        var station = ServiceBridge.station(crossing);
        var westApproach = flood(terrain, layout.spawn(), point -> point.x() < bounds.minX()
                || (!terrain.bridge(point.x(), point.z()) && point.x() < terrain.river(point.z())));
        require(station.x() < bounds.minX() && contains(westApproach, station), seed,
                "Repair station must be reachable from the deployment bank");
        var detour = flood(terrain, layout.spawn(), point -> !gap.contains(point.x(), point.z()));
        require(layout.exits().stream().allMatch(exit -> contains(detour, exit.door()))
                        && contains(detour, layout.high().door()), seed,
                "Both exits and the armory must remain reachable with the service bridge out");
    }

    private static boolean[][] flood(RaidTerrain terrain, RaidLayout.Point start, Predicate<RaidLayout.Point> allowed) {
        int edge = RaidLayout.EDGE;
        var visited = new boolean[edge][edge];
        var queue = new ArrayDeque<RaidLayout.Point>();
        visited[start.x()][start.z()] = true;
        queue.add(start);
        while (!queue.isEmpty()) {
            var point = queue.removeFirst();
            int floor = terrain.walkingFloor(point.x(), point.z());
            for (var facing : RaidLayout.Facing.values()) {
                var next = point.step(facing, 1);
                int x = next.x();
                int z = next.z();
                if (x < 0 || x >= edge || z < 0 || z >= edge || visited[x][z]) continue;
                if ((terrain.road(x, z) || terrain.yard(x, z)) && allowed.test(next)
                        && Math.abs(terrain.walkingFloor(x, z) - floor) <= 1) {
                    visited[x][z] = true;
                    queue.add(next);
                }
            }
        }
        return visited;
    }

    private static boolean contains(boolean[][] cells, RaidLayout.Point point) {
        return cells[point.x()][point.z()];
    }

    private static void require(boolean valid, long seed, String problem) {
        if (!valid) throw new AssertionError(problem + " (seed " + seed + ")");
    }
}

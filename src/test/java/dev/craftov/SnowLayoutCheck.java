package dev.craftov;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.craftov.SnowLayout.Module;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;

import static dev.craftov.SnowLayout.*;

public final class SnowLayoutCheck {
    public static void main(String[] args) throws Exception {
        JsonObject lootMarkers;
        try (var stream = SnowLayoutCheck.class.getResourceAsStream("/data/craftov/craftov/snow_layout.json");
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            lootMarkers = JsonParser.parseReader(reader).getAsJsonObject();
        }
        JsonObject archiveMarkers;
        try (var stream = SnowLayoutCheck.class.getResourceAsStream("/data/craftov/craftov/snow_archives.json");
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            archiveMarkers = JsonParser.parseReader(reader).getAsJsonObject();
        }
        var stationPositions = List.of(new HashSet<RaidLayout.Point>(), new HashSet<RaidLayout.Point>(),
                new HashSet<RaidLayout.Point>());
        var compositions = new HashSet<SnowLaboratory.Plan>();
        var circuits = new HashSet<List<RaidLayout.Point>>();
        var potCounts = new HashSet<Integer>();
        int[] eligibleSentryBuildings = new int[3];
        int[] selectedSentryBuildings = new int[3];
        for (long i = -3; i < 128; i++) {
            long seed = i < 0 ? new long[]{42, 20261205, -314159265}[(int) i + 3]
                    : (i % 2 == 0 ? i : -i) * 0x9E3779B97F4A7C15L;
            var layout = SnowLayout.generate(seed);
            var snow = layout.snow();
            var sites = new ArrayList<>(snow.outposts);
            snow.stations.forEach(station -> sites.add(station.headhouse()));
            sites.addAll(snow.service);
            sites.add(snow.deployment);
            sites.addAll(snow.extractions);
            require(sites.size() == 35 && sites.stream().map(Module::model).distinct().count() == 35,
                    seed, "Expected 35 distinct exterior modules and the laboratory shell");
            var connected = connectedRoads(snow, null);
            checkRings(snow, sites, seed, i < 0);
            checkWallSentries(snow.rings, seed);
            checkBuildingSentries(snow, sites, eligibleSentryBuildings, selectedSentryBuildings);
            for (int index = 0; index < sites.size(); index++) {
                var site = sites.get(index);
                var bounds = site.bounds();
                require(inBounds(bounds.minX(), bounds.minZ()) && inBounds(bounds.maxX() - 1, bounds.maxZ() - 1),
                        seed, "Site outside map " + site);
                require(!bounds.overlaps(snow.labBounds), seed, "Site intersects outer laboratory " + site);
                require(connected[site.door().z() * EDGE + site.door().x()], seed, "Road misses doorway " + site);
                for (var other : sites.subList(index + 1, sites.size())) {
                    require(!bounds.overlaps(other.bounds()), seed, "Site collision " + site + " with " + other);
                }
            }
            require(snow.crateCount() == 417, seed, "Incorrect original container quota");
            var outside = snow.outposts.stream().filter(module -> snow.region(module.door().x(), module.door().z()) == 0).toList();
            var supply = snow.outposts.stream().filter(module -> snow.region(module.door().x(), module.door().z()) == 1).toList();
            require(outside.size() == 14 && outside.stream().mapToInt(Module::crates).sum()
                    + snow.stations.getFirst().headhouse().crates() == 162, seed, "Incomplete outer supply routes");
            checkCrates(lootMarkers, archiveMarkers, List.of(outside, supply, snow.service), seed);
            require(snow.traps.size() >= 14 && snow.traps.size() <= 20, seed, "Incorrect number of traps");
            require(snow.works.size() == 12, seed, "Missing planned defense works");
            for (var work : snow.works) {
                require(snow.clear(work.center(), 3) && snow.region(work.center().x(), work.center().z()) == work.region(),
                        seed, "Defense work blocks a road or overlaps a landmark: " + work);
            }
            checkLaboratory(snow, connected, seed);
            require(snow.peak(snow.peaks.getFirst().center().x(), snow.peaks.getFirst().center().z()), seed, "Missing peak");
            require(snow.lake(232, 342), seed, "Missing lake");
            for (var spot : FishingSpots.plan(RaidDestination.SNOW, layout)) {
                var water = spot.water();
                for (int z = water.z() - 2; z <= water.z() + 2; z++) {
                    for (int x = water.x() - 2; x <= water.x() + 2; x++) {
                        require(snow.lake(x, z) && snow.waterfront(x, z) == 2 && snow.ground(x, z) == LAKE_HEIGHT,
                                seed, "Fishing area needs an open surface at lake height " + spot);
                    }
                }
            }
            checkWildlife(layout, seed);
            checkLandscape(snow, seed, i < 0);
            checkIceTrack(snow, seed);
            circuits.add(snow.iceTrack.tiles().stream().map(SnowIceTrack.Tile::cell).toList());
            potCounts.add(RaidLayoutCheck.checkPots(RaidDestination.SNOW, layout, seed));
            for (int index = 0; index < snow.stations.size(); index++) {
                var station = snow.stations.get(index);
                stationPositions.get(index).add(station.track());
                for (int d = -14; d <= 14; d++) {
                    var rail = station.track().step(station.travel(), d);
                    require(snow.railDistance(rail.x(), rail.z()) == 0, seed, "Platform misses railway " + station);
                }
            }
            require(snow.railDistance(snow.track.minX() - 2, snow.track.minZ() - 2) == 2,
                    seed, "Tunnel loses walking clearance at corner");
            if (i >= 0) compositions.add(snow.laboratory);
            if (i % 16 == 0) {
                var repeat = SnowLayout.generate(seed).snow();
                require(snow.laboratory.equals(repeat.laboratory) && snow.stations.equals(repeat.stations)
                        && snow.traps.equals(repeat.traps) && snow.outposts.equals(repeat.outposts)
                        && snow.features.equals(repeat.features)
                        && snow.iceTrack.equals(repeat.iceTrack)
                        && snow.rings.outer.equals(repeat.rings.outer) && snow.rings.inner.equals(repeat.rings.inner), seed, "Layout is not deterministic");
                require(SnowArena.sentryBuildings(snow).equals(SnowArena.sentryBuildings(repeat)),
                        seed, "Building sentry selection is not deterministic");
                require(snow.works.equals(repeat.works), seed, "Work placement is not deterministic");
            }
        }
        require(stationPositions.stream().allMatch(positions -> positions.size() >= 4), 0, "Station location never varied");
        require(compositions.size() == 128, 0, "Laboratory composition did not vary");
        require(circuits.size() >= 20, 0, "Ice tracks did not vary in shape");
        require(potCounts.size() > 10, 0, "Pot counts did not vary enough");
        var sentryRates = new double[]{0.30, 0.50, 0.70};
        for (int region = 0; region < sentryRates.length; region++) {
            double observed = (double) selectedSentryBuildings[region] / eligibleSentryBuildings[region];
            require(Math.abs(observed - sentryRates[region]) < 0.04, 0,
                    "Unexpected building sentry rate in region " + (region + 1) + ": " + observed);
        }
        System.out.println("Validated 131 Frostfield layouts, including " + circuits.size() + " modular ice track shapes.");
    }

    private static void checkIceTrack(SnowLayout snow, long seed) {
        var plan = snow.iceTrack;
        var tiles = plan.tiles();
        var course = tiles.subList(0, tiles.size() - 1);
        require(tiles.stream().map(SnowIceTrack.Tile::cell).distinct().count() == tiles.size(),
                seed, "Ice track modules overlap");
        require(tiles.getLast().piece() == SnowIceTrack.Piece.PADDOCK
                        && course.stream().filter(tile -> tile.piece() == SnowIceTrack.Piece.START).count() == 1
                        && course.stream().filter(tile -> tile.piece() == SnowIceTrack.Piece.BOOST).count() == 1,
                seed, "Ice track needs a paddock, one starting grid and one boost strip");
        for (int i = 0; i < course.size(); i++) {
            var tile = course.get(i);
            var next = course.get((i + 1) % course.size());
            var entry = RaidLayout.Facing.values()[(tile.rotation().ordinal() + 1) % 4];
            int bend = switch (tile.piece()) {
                case LEFT_BEND -> -1;
                case RIGHT_BEND -> 1;
                default -> 0;
            };
            var exit = RaidLayout.Facing.values()[Math.floorMod(entry.ordinal() + bend, 4)];
            require(tile.cell().step(exit, 1).equals(next.cell())
                            && (next.rotation().ordinal() + 1) % 4 == exit.ordinal(),
                    seed, "Ice track sockets fail to meet at " + tile);
        }
        for (var tile : tiles) {
            var bounds = tile.bounds(plan.corner());
            for (int z = bounds.minZ(); z < bounds.maxZ(); z++) {
                for (int x = bounds.minX(); x < bounds.maxX(); x++) {
                    require(snow.lake(x, z) && snow.ground(x, z) == LAKE_HEIGHT && snow.region(x, z) == 0
                                    && snow.waterfront(x, z) == 0 && !snow.lakeOpening(x, z),
                            seed, "Ice track crosses the lakeshore or open water");
                }
            }
        }
    }

    private static void checkLaboratory(SnowLayout snow, boolean[] connected, long seed) {
        for (int x : new int[]{snow.labBounds.minX(), snow.labBounds.maxX() - 1}) {
            require(connected[snow.lab.z() * EDGE + x], seed, "Road misses laboratory approach");
        }
        var floors = snow.laboratory.storeys();
        require(floors.stream().map(SnowLaboratory.Storey::floor).toList().equals(List.of(-11, 0, 11, 22)),
                seed, "Wrong laboratory floor heights");
        require(floors.getFirst().contains(60, SnowLaboratory.AXIS)
                        && !floors.get(1).contains(12, SnowLaboratory.AXIS)
                        && floors.get(2).contains(12, SnowLaboratory.AXIS),
                seed, "Basement, open courtyard or elevated link is missing");
        var spans = List.of(9, 19);
        int libraries = 0;
        boolean libraryFits = false;
        int diningHalls = 0;
        boolean diningFits = false;
        for (var floor : floors) {
            var rooms = floor.rooms();
            for (int i = 0; i < rooms.size(); i++) {
                var room = rooms.get(i);
                var box = room.bounds();
                require(spans.contains(box.maxX() - box.minX()) && spans.contains(box.maxZ() - box.minZ()),
                        seed, "Invalid laboratory module " + room);
                require(floor.contains(box.minX(), box.minZ()) && floor.contains(box.maxX() - 1, box.maxZ() - 1),
                        seed, "Laboratory room lies outside its floor");
                var access = room.door().step(room.facing(), 1);
                require((floor.contains(access.x(), access.z())
                                || floor.floor() == SnowLaboratory.ROOF && (SnowLaboratory.TERRACE.contains(access.x(), access.z())
                                    || SnowLaboratory.TERRACE.contains(access.x(), SnowLaboratory.DEPTH - 1 - access.z())))
                                && rooms.stream().noneMatch(other -> other.bounds().contains(access.x(), access.z())),
                        seed, "Room entrance does not open onto circulation " + room);
                var roomWithWalls = box.expand(1);
                require(rooms.subList(i + 1, rooms.size()).stream().noneMatch(other -> roomWithWalls.overlaps(other.bounds())),
                        seed, "Laboratory room or partition overlaps another room at " + box + " on floor " + floor.floor());
                boolean surface = floor.floor() == 0 || floor.floor() == SnowLaboratory.UPPER;
                boolean interiorCell = surface && floor.isInterior(room) && room.square(1);
                if (room.use() == SnowLaboratory.Use.SMALL_LIBRARY) {
                    require(interiorCell, seed, "Library must occupy an interior 1x1 on 1F or 2F");
                    libraries++;
                }
                if (interiorCell && (room.use() == SnowLaboratory.Use.EMPTY
                        || room.use() == SnowLaboratory.Use.SMALL_LIBRARY)) libraryFits = true;
                boolean basementSquare = floor.floor() == SnowLaboratory.BASEMENT && room.square(2);
                if (room.use() == SnowLaboratory.Use.DINING_HALL) {
                    require(basementSquare, seed, "Dining hall must occupy a 2x2 in the basement");
                    diningHalls++;
                }
                if (basementSquare && (room.use() == SnowLaboratory.Use.EMPTY
                        || room.use() == SnowLaboratory.Use.DINING_HALL)) diningFits = true;
                if (floor.floor() >= 0) {
                    require(rooms.stream().anyMatch(other -> other.bounds().equals(room.mirror().bounds())),
                            seed, "Surface laboratory rooms lost their mirrored footprint");
                }
            }
        }
        require(libraries == (libraryFits ? 1 : 0), seed, "Library selection skipped or reused an interior slot");
        require(diningHalls == (diningFits ? 1 : 0), seed, "Dining hall selection skipped or reused a basement slot");
    }

    private static void checkCrates(JsonObject markers, JsonObject archiveMarkers, List<List<Module>> areas, long seed) {
        var positions = new HashSet<BlockPos>();
        int[] expectedGeneral = {4, 3, 4};
        int[] expectedMaterial = {1, 6, 3};
        for (int area = 0; area < areas.size(); area++) {
            int general = 0;
            int material = 0;
            int archives = 0;
            for (var module : areas.get(area)) {
                var name = module.model().name().toLowerCase(Locale.ROOT);
                var model = markers.getAsJsonObject(name);
                var original = SnowArena.Catalog.points(model, "crates").subList(0, module.crates());
                var generalCrates = SnowArena.Catalog.points(model, "general_crates");
                var materialCrates = SnowArena.Catalog.points(model, "material_crates");
                var archiveCrates = archiveMarkers.has(name) ? SnowArena.Catalog.points(archiveMarkers, name) : List.<BlockPos>of();
                general += generalCrates.size();
                material += materialCrates.size();
                archives += archiveCrates.size();
                for (var group : List.of(original, generalCrates, materialCrates, archiveCrates)) {
                    for (var point : group) {
                        var world = SnowArena.world(module, point.getX(), point.getY(), point.getZ());
                        require(positions.add(world), seed, "Overlapping loot containers at " + world);
                    }
                }
            }
            require(general == expectedGeneral[area] && material == expectedMaterial[area],
                    seed, "Incorrect additional crate quota for area " + area);
            require(archives == 6, seed, "Incorrect archive candidate count for area " + area);
        }
    }

    private static void checkBuildingSentries(SnowLayout snow, List<Module> sites, int[] eligible, int[] selected) {
        var safe = new HashSet<>(snow.extractions);
        safe.add(snow.deployment);
        snow.stations.forEach(station -> safe.add(station.headhouse()));
        var buildings = new ArrayList<>(sites);
        for (var module : buildings) {
            if (safe.contains(module)) {
                require(!module.model().supportsSentries(), snow.seed, "Safe building permits sentries: " + module.model());
            } else {
                require(module.model().supportsSentries(), snow.seed, "Building missing sentries: " + module.model());
                eligible[snow.region(module.door().x(), module.door().z())]++;
            }
        }
        var rolled = SnowArena.sentryBuildings(snow);
        require(new HashSet<>(rolled).size() == rolled.size(), snow.seed, "Building selected more than once");
        for (var module : rolled) {
            require(!safe.contains(module), snow.seed, "Sentry selected at protected site " + module.model());
            selected[snow.region(module.door().x(), module.door().z())]++;
        }
    }

    private static void checkWallSentries(SnowRings rings, long seed) {
        var plan = SnowWallSentries.plan(rings);
        var wall = plan.posts().stream().filter(post -> post.tier() == CinderSentries.Tier.SNOW_WALL).toList();
        var gates = plan.posts().stream().filter(post -> post.tier() == CinderSentries.Tier.SNOW_GATE).toList();
        require(wall.size() >= 175 && wall.size() <= 190, seed, "Wrong ordinary sentry density: " + wall.size());
        require(plan.markers().size() >= 350 && plan.markers().size() <= 380, seed, "Wrong parapet post spacing");
        require(gates.size() == 8, seed, "Each inner gate needs two sentries");
        require(plan.posts().stream().map(SnowWallSentries.Post::anchor).distinct().count() == plan.posts().size(),
                seed, "Wall sentries share a mount");
        for (var post : plan.posts()) {
            var anchor = post.anchor();
            var lane = post.lane();
            require(rings.wallRing(anchor.x(), anchor.z()) == 2 && rings.wall(anchor.x(), anchor.z()) != SnowRings.PORTAL,
                    seed, "Sentry mount is not on the inner wall " + anchor);
            require(lane.contains(lane.x() + lane.nx() * 12, lane.z() + lane.nz() * 12)
                            && !lane.contains(lane.x() - lane.nx() * 2, lane.z() - lane.nz() * 2)
                            && !lane.contains(lane.x() + lane.nz() * (lane.halfWidth() + 1) + lane.nx() * 12,
                                    lane.z() - lane.nx() * (lane.halfWidth() + 1) + lane.nz() * 12),
                    seed, "Sentry acquired a target outside its lane " + anchor);
        }
        for (var gate : rings.gates.stream().filter(value -> value.ring() == 2).toList()) {
            var exterior = gate.approach(true);
            var interior = gate.approach(false);
            require(gates.stream().filter(post -> post.lane().contains(exterior.x() + 0.5, exterior.z() + 0.5)).count() == 1
                            && gates.stream().filter(post -> post.lane().contains(interior.x() + 0.5, interior.z() + 0.5)).count() == 1,
                    seed, "Gate sentry must cover each approach independently");
        }
    }

    private static void checkLandscape(SnowLayout snow, long seed, boolean checkAllRidgeColumns) {
        var researchTrees = new ArrayList<RaidLayout.Point>();
        var treesByRegion = List.of(new HashSet<FeatureKind>(), new HashSet<FeatureKind>());
        int iceSpikes = 0;
        int tallSpikes = 0;
        for (var feature : snow.features) {
            var center = feature.center();
            if (feature.kind() == FeatureKind.LAKE_ICE) {
                iceSpikes++;
                if (feature.height() >= 12) tallSpikes++;
                for (int z = center.z() - feature.radius(); z <= center.z() + feature.radius(); z++) {
                    for (int x = center.x() - feature.radius(); x <= center.x() + feature.radius(); x++) {
                        require(snow.lake(x, z) && snow.waterfront(x, z) == 0 && !snow.lakeOpening(x, z),
                                seed, "Lake ice spike overlaps a shore fixture or open water");
                    }
                }
            } else if (feature.tree()) {
                int region = snow.region(center.x(), center.z());
                require(snow.clear(center, 4) && snow.ridgeHeight(center.x(), center.z()) == 0,
                        seed, "Tree planted on a reserved surface");
                if (region == 2) {
                    require(researchTrees.stream().noneMatch(other -> other.distanceSquared(center) < 20 * 20),
                            seed, "Research trees are clustered");
                    researchTrees.add(center);
                } else {
                    treesByRegion.get(region).add(feature.kind());
                }
            }
        }
        require(iceSpikes >= 50 && tallSpikes >= 5, seed, "Incomplete lake ice spike field");
        require(!researchTrees.isEmpty(), seed, "Missing isolated research trees");
        require(treesByRegion.stream().allMatch(types -> types.size() == 3), seed, "Mixed woodland missing a tree type");
        if (!checkAllRidgeColumns) return;
        int[] ridgeArea = new int[3];
        for (int z = 0; z < EDGE; z++) {
            for (int x = 0; x < EDGE; x++) {
                if (snow.ridgeHeight(x, z) == 0) continue;
                ridgeArea[snow.region(x, z)]++;
                require(!snow.road(x, z) && !snow.pad(x, z) && snow.apron(x, z) == 0
                        && snow.wall(x, z) == 0 && !snow.lake(x, z), seed, "Rock ridge obstructs an existing surface");
            }
        }
        require(ridgeArea[0] > ridgeArea[1] && ridgeArea[1] > ridgeArea[2] && ridgeArea[2] > 0,
                seed, "Missing rock ridges or regional differences");
    }

    private static void checkWildlife(RaidLayout.Layout layout, long seed) {
        var groups = WildlifeLayout.plan(RaidDestination.SNOW, layout, seed);
        var snow = layout.snow();
        require(groups.stream().map(WildlifeLayout.Group::species).distinct().count() == 5, seed, "Frostfield species missing");
        long bears = groups.stream().filter(group -> group.species() == WildlifeLayout.Species.POLAR_BEAR).count();
        require(bears >= 1 && bears <= 2, seed, "Wrong number of bears: " + bears);
        for (var opening : snow.lakeOpenings) {
            require(snow.lake(opening.x(), opening.z()) && snow.lakeOpening(opening.x(), opening.z()), seed, "Dry lake opening");
            require(groups.stream().anyMatch(group -> group.species() == WildlifeLayout.Species.SALMON
                    && group.anchor().getX() == opening.x() && group.anchor().getZ() == opening.z()), seed, "Opening has no salmon");
        }
        for (var group : groups) {
            var pos = group.anchor();
            if (group.species().aquatic()) continue;
            require(!snow.lake(pos.getX(), pos.getZ()) && !snow.road(pos.getX(), pos.getZ())
                    && !snow.pad(pos.getX(), pos.getZ()) && !snow.peak(pos.getX(), pos.getZ()), seed,
                    "Land wildlife overlaps a landmark: " + group);
        }
    }

    private static void checkRings(SnowLayout snow, List<Module> sites, long seed, boolean checkClosures) {
        double inner = area(snow.rings.inner);
        double outer = area(snow.rings.outer);
        require(Math.abs(inner - 200_000) < 10_000 && Math.abs(outer - inner - 300_000) < 10_000
                && Math.abs(EDGE * EDGE - outer - 500_000) < 10_000, seed, "Region area off target");
        if (checkClosures) {
            double[] approved = switch ((int) seed) {
                case 42 -> new double[]{49.94, 30.55, 19.51};
                case 20261205 -> new double[]{49.83, 30.28, 19.88};
                default -> new double[]{49.96, 30.03, 20.01};
            };
            double[] actual = {100 - outer / 10_000, (outer - inner) / 10_000, inner / 10_000};
            for (int index = 0; index < approved.length; index++) {
                require(Math.abs(actual[index] - approved[index]) <= 0.005, seed, "Approved region boundary changed");
            }
        }
        require(snow.rings.gates.size() == 8, seed, "Missing ring gates");
        for (var gate : snow.rings.gates) {
            var center = gate.center();
            require(snow.wall(center.x(), center.z()) == SnowRings.PORTAL && snow.road(center.x(), center.z()),
                    seed, "Road misses gate " + gate);
            var tangent = gate.outward().dx == 0 ? RaidLayout.Facing.EAST : RaidLayout.Facing.SOUTH;
            for (int across = -gate.width() / 2; across <= gate.width() / 2; across++) {
                var threshold = center.step(tangent, across);
                require(snow.wall(threshold.x(), threshold.z()) == SnowRings.PORTAL
                        && snow.pad(threshold.x(), threshold.z()), seed, "Gate lacks clear paved width " + gate);
            }
            if (!checkClosures) continue;
            var reachable = connectedRoads(snow, gate);
            for (var site : sites) {
                require(reachable[site.door().z() * EDGE + site.door().x()], seed,
                        "Single gate closure strands " + site + " at " + gate);
            }
        }
        for (var station : snow.stations) {
            var door = station.headhouse().door();
            require(snow.region(door.x(), door.z()) == snow.stations.indexOf(station), seed, "Wrong station district");
        }
    }

    private static double area(List<RaidLayout.Point> polygon) {
        long sum = 0;
        for (int i = 0; i < polygon.size(); i++) {
            var a = polygon.get(i);
            var b = polygon.get((i + 1) % polygon.size());
            sum += (long) a.x() * b.z() - (long) b.x() * a.z();
        }
        return sum / 2.0;
    }

    private static boolean[] connectedRoads(SnowLayout snow, SnowRings.Gate closed) {
        var visited = new boolean[EDGE * EDGE];
        var pending = new ArrayDeque<Integer>();
        var door = snow.deployment.door();
        int start = door.z() * EDGE + door.x();
        visited[start] = true;
        pending.add(start);
        while (!pending.isEmpty()) {
            int point = pending.removeFirst();
            int x = point % EDGE;
            int z = point / EDGE;
            for (var direction : RaidLayout.Facing.values()) {
                int xx = x + direction.dx;
                int zz = z + direction.dz;
                if (!inBounds(xx, zz) || !snow.road(xx, zz)
                        || closed != null && closed.near(xx, zz, 3) && snow.wall(xx, zz) == SnowRings.PORTAL) continue;
                int next = zz * EDGE + xx;
                if (visited[next]) continue;
                visited[next] = true;
                pending.add(next);
            }
        }
        return visited;
    }

    private static void require(boolean pass, long seed, String description) {
        if (!pass) throw new AssertionError("Seed " + seed + ": " + description);
    }
}

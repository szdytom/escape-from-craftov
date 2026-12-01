package dev.craftov;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class RaidLayoutCheck {
    private static final int SEEDS = 128;

    public static void main(String[] args) throws Exception {
        var pool = loadFootprints();
        var starts = new HashSet<Boolean>();
        var passages = new HashSet<List<Integer>>();
        for (long index = 0; index < SEEDS; index++) {
            long seed = (index % 2 == 0 ? index : -index) * 0x9E3779B97F4A7C15L;
            var layout = RaidLayout.generate(seed, pool);
            check(layout, seed);
            starts.add(layout.start().door().z() < RaidLayout.EDGE / 2);
            passages.add(List.of(layout.bridgeZ(), layout.passZ()));
            if (index % 16 == 0) {
                var repeat = RaidLayout.generate(seed, pool);
                require(layout.roads().equals(repeat.roads()) && layout.buildings().equals(repeat.buildings())
                        && layout.terrain().trees().equals(repeat.terrain().trees()), seed, "Non-reproducible layout");
            }
        }
        require(starts.size() == 2 && passages.size() > SEEDS / 2, 0, "Too little variation in passages or spawn regions");
        System.out.printf("Validated %d 600×600 layouts, including road grades, independent crossings and safe extraction.%n", SEEDS);
    }

    static Map<RaidLayout.Role, List<RaidLayout.Footprint>> loadFootprints() throws Exception {
        var pool = new EnumMap<RaidLayout.Role, List<RaidLayout.Footprint>>(RaidLayout.Role.class);
        try (var stream = RaidLayoutCheck.class.getResourceAsStream("/data/craftov/craftov/settlement_layout.json");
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

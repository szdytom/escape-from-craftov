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

public final class RaidLayoutCheck {
    public static void main(String[] args) throws Exception {
        var pool = loadFootprints();
        var shapes = new HashSet<List<RaidLayout.Road>>();
        var frontages = new HashSet<RaidLayout.Facing>();
        for (long index = 0; index < 1_000; index++) {
            long seed = (index % 2 == 0 ? index : -index) * 0x9E3779B97F4A7C15L;
            var layout = RaidLayout.generate(seed, pool);
            require(layout.equals(RaidLayout.generate(seed, pool)), seed, "Non-deterministic layout");
            verify(layout, seed);
            shapes.add(layout.roads().stream().filter(road -> road.kind() != RaidLayout.RoadKind.DRIVE).toList());
            layout.buildings().forEach(building -> frontages.add(building.front()));
        }
        require(shapes.size() >= 950, 0, "Not enough distinct street layouts");
        require(frontages.size() == 4, 0, "Roadside pieces should face all four directions");
        System.out.printf("Validated 1,000 seeds and %d distinct street networks.%n", shapes.size());
    }

    private static Map<RaidLayout.Role, List<RaidLayout.Footprint>> loadFootprints() throws Exception {
        var pool = new EnumMap<RaidLayout.Role, List<RaidLayout.Footprint>>(RaidLayout.Role.class);
        try (var stream = RaidLayoutCheck.class.getResourceAsStream("/data/craftov/craftov/settlement_layout.json");
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            var modules = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("modules");
            for (var entry : modules) {
                var module = entry.getAsJsonObject();
                var role = RaidLayout.Role.valueOf(module.get("role").getAsString());
                var size = module.getAsJsonArray("size");
                pool.computeIfAbsent(role, ignored -> new ArrayList<>())
                        .add(new RaidLayout.Footprint(size.get(0).getAsInt(), size.get(2).getAsInt()));
            }
        }
        return pool;
    }

    private static void verify(RaidLayout.Layout layout, long seed) {
        var walk = new boolean[RaidLayout.EDGE][RaidLayout.EDGE];
        for (var road : layout.roads()) {
            var strip = road.ground();
            for (int x = strip.minX(); x < strip.maxX(); x++) {
                for (int z = strip.minZ(); z < strip.maxZ(); z++) {
                    require(layout.onLand(x - 1, z) && layout.onLand(x + 1, z)
                            && layout.onLand(x, z - 1) && layout.onLand(x, z + 1), seed, "Road crosses the boundary");
                    walk[x][z] = true;
                }
            }
        }

        var counts = new EnumMap<RaidLayout.Role, Integer>(RaidLayout.Role.class);
        var buildings = layout.buildings();
        for (int index = 0; index < buildings.size(); index++) {
            var building = buildings.get(index);
            var lot = building.bounds();
            for (var other : buildings.subList(0, index)) {
                require(!lot.overlaps(other.bounds()), seed, "Overlapping buildings");
            }
            for (int x = lot.minX(); x < lot.maxX(); x++) {
                for (int z = lot.minZ(); z < lot.maxZ(); z++) {
                    require(layout.onLand(x - 1, z) && layout.onLand(x + 1, z)
                            && layout.onLand(x, z - 1) && layout.onLand(x, z + 1), seed,
                            "Building crosses the boundary: " + building);
                    require(!walk[x][z], seed, "Building overlaps a road: " + building + " at " + x + "," + z);
                }
            }
            var door = building.door();
            checkEntrance(walk, door, building.front(), seed);
            walk[door.x()][door.z()] = true;
            counts.merge(building.role(), 1, Integer::sum);
        }
        for (var role : List.of(RaidLayout.Role.SERVICE, RaidLayout.Role.FREIGHT, RaidLayout.Role.BONDED)) {
            require(counts.getOrDefault(role, 0) >= (role == RaidLayout.Role.BONDED ? 2 : 3), seed, "Too few " + role + " buildings: " + counts);
        }

        var vault = layout.high();
        var rear = vault.at(vault.size().width() / 2, vault.size().depth() - 1);
        checkEntrance(walk, rear, vault.front().opposite(), seed);
        walk[rear.x()][rear.z()] = true;
        var reached = flood(walk, layout.start().door(), RaidLayout.EDGE, null);
        for (var building : buildings) {
            require(contains(reached, building.door()), seed, "Unreachable building: " + building);
        }
        require(contains(reached, rear), seed, "Unreachable rear door");
        require(contains(flood(walk, layout.start().door(), RaidLayout.BONDED_START, null),
                layout.exits().getFirst().door()), seed, "Safe extraction needs a high risk crossing");
        require(layout.exits().getLast().door().x() >= RaidLayout.BONDED_START, seed, "Missing high risk extraction");
        require(contains(flood(walk, layout.start().door(), RaidLayout.EDGE, vault.door()), rear)
                && contains(flood(walk, layout.start().door(), RaidLayout.EDGE, rear), vault.door()),
                seed, "Vault approaches should be reachable independently");
    }

    private static void checkEntrance(boolean[][] walk, RaidLayout.Point door, RaidLayout.Facing front, long seed) {
        var approach = door.step(front, 1);
        require(contains(walk, approach), seed, "Entrance has no connecting path: " + door);
    }

    private static boolean[][] flood(boolean[][] walk, RaidLayout.Point start, int limit, RaidLayout.Point excluded) {
        var reached = new boolean[RaidLayout.EDGE][RaidLayout.EDGE];
        var pending = new ArrayDeque<RaidLayout.Point>();
        pending.add(start);
        reached[start.x()][start.z()] = true;
        while (!pending.isEmpty()) {
            var point = pending.removeFirst();
            for (var facing : RaidLayout.Facing.values()) {
                var next = point.step(facing, 1);
                int x = next.x();
                int z = next.z();
                if (x >= 0 && x < limit && z >= 0 && z < RaidLayout.EDGE && walk[x][z] && !reached[x][z]
                        && !next.equals(excluded)) {
                    reached[x][z] = true;
                    pending.add(next);
                }
            }
        }
        return reached;
    }

    private static boolean contains(boolean[][] cells, RaidLayout.Point point) {
        return cells[point.x()][point.z()];
    }

    private static void require(boolean valid, long seed, String problem) {
        if (!valid) throw new AssertionError(problem + " (seed " + seed + ")");
    }
}

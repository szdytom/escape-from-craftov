package dev.craftov;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class RaidAmbushCheck {
    static void check() throws Exception {
        checkPatrolMix();
        checkSnowSquadPattern();
        checkAmbushGeometry();
        checkCinderAmbushSeeds();
        checkSnowAmbushSeeds();
        System.out.println("Validated M2/M3 mixed patrol squads and flank/rear ambush placement.");
    }

    private static void checkPatrolMix() throws Exception {
        var pool = RaidLayoutCheck.loadFootprints("cinder_layout");
        var allSizes = new HashSet<Integer>();
        for (int index = 0; index < 12; index++) {
            long seed = (index % 2 == 0 ? index : -index) * 0x9E3779B97F4A7C15L;
            var layout = CinderLayout.generate(seed, pool);
            var start = new BlockPos(layout.spawn().x(), layout.start().y() + 1, layout.spawn().z());
            var exits = new ArrayList<ArenaWorld.Exit>();
            var sites = new ArrayList<BlockPos>();
            for (var building : layout.buildings()) {
                var bounds = building.bounds();
                if (building.role() == RaidLayout.Role.EXIT) {
                    exits.add(new ArenaWorld.Exit(BlockPos.ZERO, BlockPos.ZERO,
                            new AABB(bounds.minX(), building.y(), bounds.minZ(), bounds.maxX(),
                                    building.y() + 5, bounds.maxZ())));
                } else if (building.role() != RaidLayout.Role.START) {
                    for (int x : new int[] {bounds.minX(), bounds.maxX() - 1}) {
                        for (int z : new int[] {bounds.minZ(), bounds.maxZ() - 1}) sites.add(new BlockPos(x, 0, z));
                    }
                }
            }
            int squadSize = index % 6 + 1;
            var original = RaidPatrols.plan(layout, start, exits, sites,
                    RaidPatrols.mercenaryDistricts(true, squadSize), new Random(seed), pos -> true);
            var regrouped = RaidPatrols.regroupMix(original);
            require(regrouped.size() == original.size(), seed, "Patrol regrouping must preserve the roster size");
            var before = new HashMap<BlockPos, RaidPatrols.Patrol>();
            for (var patrol : original) require(before.put(patrol.pos(), patrol) == null, seed, "Duplicate patrol position");
            var groups = new HashMap<Integer, List<RaidPatrols.Patrol>>();
            for (var patrol : regrouped) {
                var old = before.get(patrol.pos());
                require(old != null && old.route().equals(patrol.route()) && old.kind() == patrol.kind()
                        && old.road() == patrol.road(), seed, "Regrouping must keep patrol positions and routes");
                if (patrol.kind() != RaidPatrols.Kind.REGULAR) {
                    require(old.group() == patrol.group(), seed, "Mercenaries and archers must keep their groups");
                }
                groups.computeIfAbsent(patrol.group(), unused -> new ArrayList<>()).add(patrol);
            }
            var sizes = new HashSet<Integer>();
            for (var group : groups.values()) {
                int size = group.size();
                var kind = group.getFirst().kind();
                require(group.stream().allMatch(member -> member.kind() == kind), seed,
                        "Patrol group mixes different patrol kinds or collides with another group ID");
                require(size >= 1 && size <= 3, seed, "Mixed patrol squad has an invalid size: " + size);
                if (kind == RaidPatrols.Kind.REGULAR) {
                    sizes.add(size);
                    allSizes.add(size);
                    for (var member : group) {
                        if (group.size() == 1) continue;
                        int nearest = group.stream().filter(other -> other != member).mapToInt(other ->
                                RaidEncounters.horizontalDistanceSquared(member.pos(), other.pos()))
                                .min().orElse(Integer.MAX_VALUE);
                        require(nearest <= 128 * 128, seed, "Regrouped squad members are too far apart");
                    }
                } else if (kind == RaidPatrols.Kind.MERCENARY) {
                    require(size == RaidPatrols.MERCENARY_SIZE, seed, "Mercenary group ID collided or split");
                } else {
                    require(size == 1, seed, "Crossbow patrol group ID collided or merged");
                }
            }
            require(sizes.contains(1) && sizes.contains(2) && sizes.contains(3), seed,
                    "Cinder regular patrols should mix solo, duo and squad groups: " + sizes);
            int archers = (int) regrouped.stream().filter(patrol -> patrol.kind() == RaidPatrols.Kind.ARCHER).count();
            int originalArchers = (int) original.stream().filter(patrol -> patrol.kind() == RaidPatrols.Kind.ARCHER).count();
            require(archers == originalArchers && archers >= 9 && archers <= 12, seed,
                    "Cinder crossbow patrols must be preserved");
            int mercenaries = (int) regrouped.stream().filter(RaidPatrols.Patrol::mercenary).count();
            int originalMercenaries = (int) original.stream().filter(RaidPatrols.Patrol::mercenary).count();
            require(mercenaries == originalMercenaries && mercenaries % 3 == 0, seed,
                    "Mercenary squads must be preserved");
        }
        require(allSizes.equals(Set.of(1, 2, 3)), 0, "Expected solo, duo and squad patrols");
    }

    private static void checkSnowSquadPattern() {
        for (int region = 0; region < 3; region++) {
            var sizes = new HashSet<Integer>();
            int maximum = region == 0 ? 3 : 4;
            for (int index = 0; index < 18; index++) {
                int size = RaidPatrols.roadSquadSize(region, index, 20);
                require(size >= 1 && size <= maximum, 0, "Frostfield road squad size out of range");
                sizes.add(size);
            }
            require(sizes.contains(1) && sizes.contains(2) && sizes.contains(3),
                    0, "Frostfield road patrols should mix solo, duo and larger squads");
            if (region == 2) require(sizes.contains(4), 0, "Deep Frostfield road patrols should include larger squads");
            require(RaidPatrols.roadSquadSize(region, 0, 1) == 1, 0, "A solo remainder must stay solo");
        }
    }

    private static void checkAmbushGeometry() {
        var sites = List.of(
                new RaidAmbushes.Site(new RaidLayout.Rect(196, 196, 216, 211), RaidLayout.Facing.EAST, 64,
                        RaidLayout.Role.FREIGHT),
                new RaidAmbushes.Site(new RaidLayout.Rect(396, 196, 416, 211), RaidLayout.Facing.WEST, 64,
                        RaidLayout.Role.BONDED),
                new RaidAmbushes.Site(new RaidLayout.Rect(596, 396, 616, 411), RaidLayout.Facing.SOUTH, 64,
                        RaidLayout.Role.SERVICE));
        var spawn = new BlockPos(20, 65, 20);
        for (int squadSize = 1; squadSize <= 6; squadSize++) {
            var planned = RaidAmbushes.plan(sites, spawn, List.of(), List.of(), 800, squadSize,
                    new Random(1000 + squadSize), pos -> true,
                    (x, z, floor) -> new BlockPos(x, floor + 1, z), pos -> true);
            require(!planned.isEmpty(), 0, "Expected an ambush squad around the synthetic buildings");
            require(planned.size() <= RaidAmbushes.maxSquads(squadSize), 0, "Too many ambush squads");
            if (squadSize == 1) require(planned.size() <= 1, 0, "Solo raids must have at most one ambush squad");
            for (var squad : planned) {
                require(squad.hidden().size() == RaidAmbushes.members(squadSize), 0, "Wrong ambush squad size");
                for (int member = 0; member < squad.hidden().size(); member++) {
                    var hidden = squad.hidden().get(member);
                    var sortie = squad.sortie().get(member);
                    require(!squad.bounds().expand(6).contains(hidden.getX(), hidden.getZ()), 0,
                            "Ambush hidden post is too close to the building");
                    require(!squad.bounds().expand(4).contains(sortie.getX(), sortie.getZ()), 0,
                            "Ambush sortie post is inside the building perimeter");
                    double hiddenDistance = distanceToBounds(hidden, squad.bounds());
                    double sortieDistance = distanceToBounds(sortie, squad.bounds());
                    require(hiddenDistance >= RaidAmbushes.MIN_HIDDEN_DISTANCE
                                    && hiddenDistance <= RaidAmbushes.MAX_HIDDEN_DISTANCE, 0,
                            "Ambush post is not at the intended outer distance: " + hiddenDistance);
                    require(sortieDistance >= 5 && sortieDistance <= 20 && sortieDistance < hiddenDistance, 0,
                            "Sortie post should be closer to the building than the hidden post");
                    require(!RaidAmbushes.inSafeZone(hidden, spawn, List.of())
                                    && !RaidAmbushes.inSafeZone(sortie, spawn, List.of()), 0,
                            "Ambush positions must stay out of the deployment safe zone");
                    require(squad.triggerArea().contains(squad.bounds().minX(), squad.bounds().minZ())
                                    && squad.triggerArea().contains(squad.bounds().maxX() - 1, squad.bounds().maxZ() - 1),
                            0, "Trigger area must cover the building");
                    require(squad.area().contains(hidden.getX(), hidden.getZ())
                                    && squad.area().contains(sortie.getX(), sortie.getZ()), 0,
                            "Movement area must cover hidden and sortie posts");
                }
                var centerX = (squad.bounds().minX() + squad.bounds().maxX() - 1) * 0.5;
                var centerZ = (squad.bounds().minZ() + squad.bounds().maxZ() - 1) * 0.5;
                for (var hidden : squad.hidden()) {
                    var dx = hidden.getX() + 0.5 - centerX;
                    var dz = hidden.getZ() + 0.5 - centerZ;
                    var length = Math.hypot(dx, dz);
                    var facing = frontOf(squad);
                    require((dx * facing.dx + dz * facing.dz) / length <= 0.45, 0,
                            "Ambush post must be on the flank or rear of the building");
                }
            }
            var repeat = RaidAmbushes.plan(sites, spawn, List.of(), List.of(), 800, squadSize,
                    new Random(1000 + squadSize), pos -> true,
                    (x, z, floor) -> new BlockPos(x, floor + 1, z), pos -> true);
            require(planned.equals(repeat), 0, "Ambush placement must be deterministic for a seed");
        }
        var nearSpawn = List.of(new RaidAmbushes.Site(new RaidLayout.Rect(10, 10, 40, 30),
                RaidLayout.Facing.EAST, 64, RaidLayout.Role.SERVICE));
        var blocked = RaidAmbushes.plan(nearSpawn, spawn, List.of(), List.of(), 800, 2, new Random(7),
                pos -> true, (x, z, floor) -> new BlockPos(x, floor + 1, z), pos -> true);
        require(blocked.isEmpty(), 0, "Ambush squads must not be placed inside the safe zone");
        var exit = new ArenaWorld.Exit(BlockPos.ZERO, BlockPos.ZERO, new AABB(582, 64, 382, 618, 72, 416));
        var exitBlocked = RaidAmbushes.plan(sites.subList(2, 3), spawn, List.of(exit), List.of(), 800, 2,
                new Random(8), pos -> true, (x, z, floor) -> new BlockPos(x, floor + 1, z), pos -> true);
        require(exitBlocked.stream().flatMap(squad -> squad.hidden().stream())
                        .noneMatch(pos -> RaidAmbushes.inSafeZone(pos, spawn, List.of(exit))), 0,
                "Ambush squads must not enter the extraction safe zone");
        require(!RaidAmbushes.spawnAllowed(new BlockPos(200, 65, 200), List.of(new Vec3(208, 65, 200))), 0,
                "Ambush spawns must not appear in front of a nearby player");
        require(RaidAmbushes.spawnAllowed(new BlockPos(200, 65, 200), List.of(new Vec3(240, 65, 200))), 0,
                "Ambush spawns should be allowed when players are distant");
        var squad = plannedSquad(sites, spawn);
        require(RaidAmbushes.trigger(squad, new Vec3(squad.bounds().minX() - 12.5, 64, squad.bounds().minZ() + 2.5)), 0,
                "Approaching the building should trigger the ambush");
        require(!RaidAmbushes.trigger(squad, new Vec3(squad.bounds().minX() - 80.5, 64, squad.bounds().minZ() + 2.5)), 0,
                "Distant players should not trigger the ambush");
        require(!RaidAmbushes.trigger(squad, new Vec3(squad.bounds().minX() - 12.5, 90, squad.bounds().minZ() + 2.5)), 0,
                "Players on another level should not trigger the ambush");
        require(RaidEncounters.Duty.CINDER_AMBUSH.snow() == false
                        && RaidEncounters.Duty.SNOW_AMBUSH.snow() == true
                        && !RaidEncounters.Duty.SNOW_AMBUSH.laboratory()
                        && !RaidEncounters.Duty.SNOW_AMBUSH.elite(), 0,
                "Ambush duties must keep their map-specific behaviour flags");
    }

    private static RaidAmbushes.Squad plannedSquad(List<RaidAmbushes.Site> sites, BlockPos spawn) {
        return RaidAmbushes.plan(sites, spawn, List.of(), List.of(), 800, 2, new Random(1002),
                pos -> true, (x, z, floor) -> new BlockPos(x, floor + 1, z), pos -> true).getFirst();
    }

    private static RaidLayout.Facing frontOf(RaidAmbushes.Squad squad) {
        // Recover the front from the synthetic site list ordering by matching bounds.
        for (var front : RaidLayout.Facing.values()) {
            var test = new RaidLayout.Rect(squad.bounds().minX(), squad.bounds().minZ(),
                    squad.bounds().maxX(), squad.bounds().maxZ());
            if (test.equals(squad.bounds())) {
                if (squad.bounds().minX() == 196) return RaidLayout.Facing.EAST;
                if (squad.bounds().minX() == 396) return RaidLayout.Facing.WEST;
                if (squad.bounds().minX() == 596) return RaidLayout.Facing.SOUTH;
            }
        }
        throw new AssertionError("Unknown synthetic building");
    }

    private static void checkCinderAmbushSeeds() throws Exception {
        var pool = RaidLayoutCheck.loadFootprints("cinder_layout");
        int totalSquads = 0;
        for (int index = 0; index < 12; index++) {
            long seed = (index % 2 == 0 ? index : -index) * 0x9E3779B97F4A7C15L;
            var layout = CinderLayout.generate(seed, pool);
            var terrain = layout.terrain();
            var sites = new ArrayList<RaidAmbushes.Site>();
            for (var building : layout.buildings()) {
                if (building.role() != RaidLayout.Role.SERVICE && building.role() != RaidLayout.Role.FREIGHT
                        && building.role() != RaidLayout.Role.BONDED) continue;
                sites.add(new RaidAmbushes.Site(building.bounds(), building.front(), building.y(), building.role()));
            }
            var spawn = new BlockPos(layout.spawn().x(), layout.start().y() + 1, layout.spawn().z());
            var exits = new ArrayList<ArenaWorld.Exit>();
            for (var exit : layout.exits()) {
                var bounds = exit.bounds();
                exits.add(new ArenaWorld.Exit(BlockPos.ZERO, BlockPos.ZERO,
                        new AABB(bounds.minX(), exit.y(), bounds.minZ(), bounds.maxX(), exit.y() + 5, bounds.maxZ())));
            }
            int squadSize = index % 6 + 1;
            var planned = RaidAmbushes.plan(sites, spawn, exits, List.of(), RaidLayout.EDGE, squadSize,
                    new Random(seed ^ 0x41b17c3dL),
                    pos -> pos.getY() > RaidTerrain.WATER
                            && terrain.walkingFloor(pos.getX(), pos.getZ()) == pos.getY() - 1
                            && !terrain.bridge(pos.getX(), pos.getZ()),
                    (x, z, floor) -> new BlockPos(x, terrain.walkingFloor(x, z) + 1, z),
                    pos -> !terrain.bridge(pos.getX(), pos.getZ())
                            && terrain.walkingFloor(pos.getX(), pos.getZ()) > RaidTerrain.WATER);
            require(planned.size() <= RaidAmbushes.maxSquads(squadSize), seed, "Too many Cinder ambush squads");
            if (squadSize == 1) require(planned.size() <= 1, seed, "Solo Cinder raids need at most one ambush squad");
            for (var squad : planned) {
                require(squad.hidden().size() == RaidAmbushes.members(squadSize), seed, "Wrong Cinder ambush size");
                require(squad.bounds().overlaps(RaidLayout.Rect.between(
                        new RaidLayout.Point(squad.bounds().minX(), squad.bounds().minZ()),
                        new RaidLayout.Point(squad.bounds().maxX() - 1, squad.bounds().maxZ() - 1))), seed, "Bad bounds");
                for (var pos : squad.hidden()) {
                    require(!RaidAmbushes.inSafeZone(pos, spawn, exits), seed, "Cinder ambush entered a safe zone");
                    require(terrain.walkingFloor(pos.getX(), pos.getZ()) == pos.getY() - 1, seed,
                            "Cinder ambush post is not on the ground");
                }
                for (var pos : squad.sortie()) {
                    require(!RaidAmbushes.inSafeZone(pos, spawn, exits), seed, "Cinder sortie entered a safe zone");
                    require(terrain.walkingFloor(pos.getX(), pos.getZ()) == pos.getY() - 1, seed,
                            "Cinder sortie post is not on the ground");
                }
                totalSquads++;
            }
        }
        require(totalSquads > 0, 0, "Cinder layouts never produced an ambush squad");
    }

    private static void checkSnowAmbushSeeds() {
        int totalSquads = 0;
        for (int index = -2; index < 10; index++) {
            long seed = index < 0 ? new long[] {42, 20261205}[index + 2]
                    : (index % 2 == 0 ? index : -index) * 0x9E3779B97F4A7C15L;
            var snow = SnowLayout.generate(seed).snow();
            var sites = new ArrayList<RaidAmbushes.Site>();
            for (var group : List.of(snow.outposts, snow.service)) {
                for (var module : group) {
                    var region = snow.region(module.door().x(), module.door().z());
                    var role = switch (region) {
                        case 0 -> RaidLayout.Role.SERVICE;
                        case 1 -> RaidLayout.Role.FREIGHT;
                        default -> RaidLayout.Role.BONDED;
                    };
                    sites.add(new RaidAmbushes.Site(module.bounds(), module.front(), module.floor(), role));
                }
            }
            var spawn = new BlockPos(snow.deployment.door().x(), SnowLayout.FLOOR + 1, snow.deployment.door().z());
            var exits = new ArrayList<ArenaWorld.Exit>();
            for (var exit : snow.extractions) {
                var bounds = exit.bounds();
                exits.add(new ArenaWorld.Exit(BlockPos.ZERO, BlockPos.ZERO,
                        new AABB(bounds.minX(), SnowLayout.FLOOR, bounds.minZ(), bounds.maxX(),
                                SnowLayout.FLOOR + 5, bounds.maxZ())));
            }
            int squadSize = Math.floorMod(index, 6) + 1;
            var planned = RaidAmbushes.plan(sites, spawn, exits, List.of(), SnowLayout.EDGE, squadSize,
                    new Random(seed ^ 0x75c2b8e1L),
                    pos -> snow.ground(pos.getX(), pos.getZ()) == pos.getY() - 1,
                    (x, z, floor) -> new BlockPos(x, snow.ground(x, z) + 1, z),
                    pos -> !snow.labBounds.expand(20).contains(pos.getX(), pos.getZ())
                            && snow.wall(pos.getX(), pos.getZ()) == 0 && !snow.lake(pos.getX(), pos.getZ()));
            require(planned.size() <= RaidAmbushes.maxSquads(squadSize), seed, "Too many Frostfield ambush squads");
            if (squadSize == 1) require(planned.size() <= 1, seed, "Solo Frostfield raids need at most one ambush squad");
            for (var squad : planned) {
                require(squad.hidden().size() == RaidAmbushes.members(squadSize), seed, "Wrong Frostfield ambush size");
                for (var pos : squad.hidden()) {
                    require(!RaidAmbushes.inSafeZone(pos, spawn, exits), seed, "Frostfield ambush entered a safe zone");
                    require(snow.ground(pos.getX(), pos.getZ()) == pos.getY() - 1, seed,
                            "Frostfield ambush post is not on the ground");
                    require(!snow.labBounds.expand(20).contains(pos.getX(), pos.getZ()), seed,
                            "Frostfield ambush overlaps the laboratory");
                }
                for (var pos : squad.sortie()) {
                    require(!RaidAmbushes.inSafeZone(pos, spawn, exits), seed, "Frostfield sortie entered a safe zone");
                    require(snow.ground(pos.getX(), pos.getZ()) == pos.getY() - 1, seed,
                            "Frostfield sortie post is not on the ground");
                }
                totalSquads++;
            }
        }
        require(totalSquads > 0, 0, "Frostfield layouts never produced an ambush squad");
    }

    private static double distanceToBounds(BlockPos pos, RaidLayout.Rect bounds) {
        int dx = pos.getX() < bounds.minX() ? bounds.minX() - pos.getX()
                : pos.getX() >= bounds.maxX() ? pos.getX() - (bounds.maxX() - 1) : 0;
        int dz = pos.getZ() < bounds.minZ() ? bounds.minZ() - pos.getZ()
                : pos.getZ() >= bounds.maxZ() ? pos.getZ() - (bounds.maxZ() - 1) : 0;
        return Math.hypot(dx, dz);
    }

    private static void require(boolean condition, long seed, String message) {
        if (!condition) throw new AssertionError(message + " (seed " + seed + ")");
    }

    private RaidAmbushCheck() {}
}

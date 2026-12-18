package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;

import static dev.craftov.RaidEncounters.horizontalDistanceSquared;

final class RaidPatrols {
    static final int QUOTA = 58;
    static final int SITE_CLEARANCE = 24;
    static final int SPACING = 28;
    static final int WEST_SPACING = 40;
    static final int MERCENARY_SPACING = 100;
    static final int MERCENARY_SIZE = 3;
    static final int ARCHER_SPACING = 12;
    private static final int MAX_WEST_PATROLS = 14;
    private static final int MAX_COMPANIONS = QUOTA / 4;
    private static final int[] WAYPOINT_OFFSETS = {-12, -6, 0, 6, 12, 6, 0, -6};
    private static final int FIRST_PATROL_GROUP = RaidLayout.Role.values().length * RaidLayout.EDGE;

    enum Kind { REGULAR, MERCENARY, ARCHER }
    record Patrol(BlockPos pos, List<BlockPos> route, int group, Kind kind, RaidLayout.RoadKind road) {
        boolean mercenary() { return kind == Kind.MERCENARY; }
    }

    private record Candidate(BlockPos pos, List<BlockPos> route, RaidLayout.RoadKind kind) {
        boolean west() { return pos.getX() < RaidLayout.FREIGHT_START; }
    }

    static List<Patrol> plan(RaidLayout.Layout layout, BlockPos start, List<ArenaWorld.Exit> exits,
                             List<BlockPos> sites, List<RaidLayout.Role> mercenaryDistricts, Random random, Predicate<BlockPos> walkable) {
        var protectedLots = new ArrayList<RaidLayout.Rect>();
        layout.buildings().forEach(building -> protectedLots.add(building.bounds().expand(7)));
        layout.parcels().forEach(parcel -> protectedLots.add(parcel.bounds().expand(7)));
        var camp = layout.traderCamp();
        if (camp != null) {
            protectedLots.add(camp.bounds().expand(15));
            protectedLots.add(RaidLayout.Rect.between(camp.gate(), camp.roadConnection()).expand(4));
        }
        var candidates = new ArrayList<Candidate>();
        var terrain = layout.terrain();
        for (var road : layout.roads()) {
            if (road.kind().bridge() || road.kind() == RaidLayout.RoadKind.DRIVE) continue;
            var segment = new ArrayList<BlockPos>();
            for (var point : road.points()) {
                int x = point.x();
                int z = point.z();
                int floor = terrain.walkingFloor(x, z);
                var pos = new BlockPos(x, floor + 1, z);
                if (floor <= RaidTerrain.WATER || terrain.bridge(x, z) || !RaidEncounters.allowed(pos, start, exits)
                        || protectedLots.stream().anyMatch(lot -> lot.contains(x, z)) || !walkable.test(pos)) {
                    addCandidates(candidates, segment, road.kind());
                    segment = new ArrayList<>();
                    continue;
                }
                if (!segment.isEmpty() && (RaidLayout.district(x) != RaidLayout.district(segment.getLast().getX())
                        || Math.abs(pos.getY() - segment.getLast().getY()) > 1)) {
                    addCandidates(candidates, segment, road.kind());
                    segment = new ArrayList<>();
                }
                segment.add(pos);
            }
            addCandidates(candidates, segment, road.kind());
        }

        var patrols = new ArrayList<Patrol>();
        var companionPosts = new ArrayList<Patrol>();
        int[] clearance = new int[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            var pos = candidates.get(i).pos();
            clearance[i] = sites.stream().mapToInt(site -> horizontalDistanceSquared(pos, site)).min()
                    .orElse(RaidLayout.EDGE * RaidLayout.EDGE);
        }
        int[] archerClearance = layout.terrain().cinder() ? clearance.clone() : null;
        addMercenaries(layout, start, exits, sites, mercenaryDistricts, candidates, clearance, patrols);
        int west = 0;
        for (var patrol : patrols) {
            if (patrol.pos.getX() < RaidLayout.FREIGHT_START) west++;
            updateClearance(candidates, clearance, patrol.pos);
        }
        while (patrols.size() < QUOTA) {
            int best = -1;
            int bestScore = 0;
            for (int i = 0; i < candidates.size(); i++) {
                var candidate = candidates.get(i);
                if (clearance[i] < SITE_CLEARANCE * SITE_CLEARANCE || candidate.west() && west >= MAX_WEST_PATROLS) continue;
                // Prefer main routes when they cover a gap comparable to a gap on a side trail.
                int score = clearance[i] * (candidate.kind == RaidLayout.RoadKind.TRAIL ? 4 : 5);
                if (score > bestScore) {
                    best = i;
                    bestScore = score;
                }
            }
            if (best < 0) break;
            var chosen = candidates.get(best);
            if (chosen.west()) west++;
            var patrol = new Patrol(chosen.pos(), chosen.route(), FIRST_PATROL_GROUP + patrols.size(), Kind.REGULAR, chosen.kind);
            patrols.add(patrol);
            if (!chosen.west() && chosen.kind.radius > 0) {
                companionPosts.add(patrol);
            }
            updateClearance(candidates, clearance, chosen.pos);
        }
        // Fill remaining places in pairs on wider roads while keeping one gunner per group on narrow trails.
        int companions = 0;
        var occupied = new ArrayList<>(sites);
        patrols.stream().map(Patrol::pos).forEach(occupied::add);
        for (var patrol : companionPosts) {
            if (patrols.size() >= QUOTA || companions >= MAX_COMPANIONS) break;
            var alternate = patrol.route.stream()
                    .filter(pos -> horizontalDistanceSquared(pos, patrol.pos) >= 5 * 5)
                    .filter(pos -> occupied.stream().allMatch(other -> other.equals(patrol.pos)
                            || horizontalDistanceSquared(pos, other) >= SITE_CLEARANCE * SITE_CLEARANCE))
                    .min(Comparator.comparingDouble(pos -> pos.distSqr(patrol.pos))).orElse(null);
            if (alternate == null) continue;
            var route = patrol.route.stream().filter(pos -> pos.distSqr(alternate) <= 16 * 16).toList();
            if (route.stream().distinct().count() < 3) continue;
            patrols.add(new Patrol(alternate, route, patrol.group, Kind.REGULAR, patrol.road));
            occupied.add(alternate);
            companions++;
        }
        if (archerClearance != null) addArchers(layout, candidates, archerClearance, patrols, random);
        return List.copyOf(patrols);
    }

    private static void addArchers(RaidLayout.Layout layout, List<Candidate> candidates, int[] clearance,
                                   List<Patrol> patrols, Random random) {
        // Keep the original garrisons and patrol quota. Fit each additional archer into a gap
        // on its own bank, using actual distances to both members of any existing road pair.
        for (int i = 0; i < candidates.size(); i++) {
            var candidate = candidates.get(i);
            var district = RaidLayout.district(candidate.pos.getX());
            if (clearance[i] < SITE_CLEARANCE * SITE_CLEARANCE || candidate.route.stream()
                    .anyMatch(point -> bankAt(layout.terrain(), point) != district)) {
                clearance[i] = 0;
                continue;
            }
            for (var patrol : patrols) {
                clearance[i] = Math.min(clearance[i], horizontalDistanceSquared(candidate.pos, patrol.pos));
            }
        }
        for (var district : List.of(RaidLayout.Role.SERVICE, RaidLayout.Role.FREIGHT, RaidLayout.Role.BONDED)) {
            int quota = 3 + random.nextInt(2);
            for (int count = 0; count < quota; count++) {
                int best = -1;
                for (int i = 0; i < candidates.size(); i++) {
                    if (clearance[i] >= ARCHER_SPACING * ARCHER_SPACING && (best < 0 || clearance[i] > clearance[best])
                            && RaidLayout.district(candidates.get(i).pos.getX()) == district) best = i;
                }
                if (best < 0) {
                    Craftov.LOG.warn("Placed {} of {} Cinder crossbow patrols in {}", count, quota, district);
                    break;
                }
                var chosen = candidates.get(best);
                patrols.add(new Patrol(chosen.pos, chosen.route, FIRST_PATROL_GROUP + patrols.size(), Kind.ARCHER, chosen.kind));
                for (int i = 0; i < candidates.size(); i++) {
                    clearance[i] = Math.min(clearance[i], horizontalDistanceSquared(candidates.get(i).pos, chosen.pos));
                }
            }
        }
    }

    static boolean roadGroup(int group) {
        return group >= FIRST_PATROL_GROUP;
    }

    static int roadSquadSize(int region, int index, int remaining) {
        int[] pattern = switch (region) {
            case 0 -> new int[] {1, 2, 3, 1, 2};
            case 1 -> new int[] {1, 2, 3, 1, 2, 3};
            default -> new int[] {1, 2, 3, 2, 4, 1};
        };
        int maximum = region == 0 ? 3 : 4;
        int wanted = Math.min(maximum, pattern[Math.floorMod(index, pattern.length)]);
        return Math.max(1, Math.min(remaining, wanted));
    }

    static List<Patrol> regroupMix(List<Patrol> patrols) {
        var fixed = new ArrayList<Patrol>();
        var regular = new ArrayList<Patrol>();
        for (var patrol : patrols) {
            if (patrol.kind() == Kind.REGULAR) regular.add(patrol);
            else fixed.add(patrol);
        }
        regular.sort(Comparator.<Patrol>comparingInt(patrol -> RaidLayout.district(patrol.pos().getX()).ordinal())
                .thenComparingInt(patrol -> patrol.pos().getX())
                .thenComparingInt(patrol -> patrol.pos().getZ()));
        var remaining = new ArrayList<>(regular);
        var result = new ArrayList<>(fixed);
        int[] pattern = {1, 2, 3, 2, 1, 3};
        int group = FIRST_PATROL_GROUP + 10_000;
        int index = 0;
        while (!remaining.isEmpty()) {
            var anchor = remaining.removeFirst();
            int wanted = pattern[index++ % pattern.length];
            var members = new ArrayList<Patrol>();
            members.add(anchor);
            while (members.size() < wanted) {
                int best = -1;
                int bestDistance = Integer.MAX_VALUE;
                for (int i = 0; i < remaining.size(); i++) {
                    var candidate = remaining.get(i);
                    if (RaidLayout.district(candidate.pos().getX()) != RaidLayout.district(anchor.pos().getX())) continue;
                    int distance = members.stream().mapToInt(member ->
                            horizontalDistanceSquared(candidate.pos(), member.pos())).min().orElse(Integer.MAX_VALUE);
                    if (distance > 128 * 128) continue;
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = i;
                    }
                }
                if (best < 0) break;
                members.add(remaining.remove(best));
            }
            int squad = group++;
            for (var member : members) {
                result.add(new Patrol(member.pos(), member.route(), squad, member.kind(), member.road()));
            }
        }
        return List.copyOf(result);
    }

    private static RaidLayout.Role bankAt(RaidTerrain terrain, BlockPos pos) {
        if (pos.getX() < terrain.river(pos.getZ())) return RaidLayout.Role.SERVICE;
        return pos.getX() < terrain.ridge(pos.getZ()) ? RaidLayout.Role.FREIGHT : RaidLayout.Role.BONDED;
    }

    static List<RaidLayout.Role> mercenaryDistricts(boolean cinder, int squadSize) {
        var districts = new ArrayList<>(List.of(RaidLayout.Role.SERVICE, RaidLayout.Role.FREIGHT));
        if (cinder || squadSize >= 3) districts.add(RaidLayout.Role.BONDED);
        if (cinder && squadSize >= 2) districts.add(RaidLayout.Role.FREIGHT);
        if (cinder && squadSize >= 3) districts.add(RaidLayout.Role.BONDED);
        return districts;
    }

    private static void addMercenaries(RaidLayout.Layout layout, BlockPos start, List<ArenaWorld.Exit> exits,
                                      List<BlockPos> sites, List<RaidLayout.Role> districts, List<Candidate> candidates,
                                      int[] clearance, List<Patrol> patrols) {
        var anchors = new ArrayList<BlockPos>();
        for (var district : districts) {
            Candidate best = null;
            List<BlockPos> bestSpawns = List.of();
            int bestScore = 0;
            for (int i = 0; i < candidates.size(); i++) {
                var candidate = candidates.get(i);
                var anchor = candidate.pos;
                if (RaidLayout.district(anchor.getX()) != district || clearance[i] < 32 * 32) continue;
                int separation = anchors.stream().mapToInt(other -> horizontalDistanceSquared(anchor, other)).min()
                        .orElse(RaidLayout.EDGE * RaidLayout.EDGE);
                if (separation < MERCENARY_SPACING * MERCENARY_SPACING) continue;
                int score = Math.min(clearance[i], separation) * (candidate.kind.radius > 0 ? 5 : 4);
                if (score <= bestScore || !candidate.route.stream().allMatch(pos -> onMercenaryRoute(layout, pos, start, exits))) continue;
                var spawns = new ArrayList<>(List.of(anchor));
                for (var pos : candidate.route) {
                    int distance = horizontalDistanceSquared(pos, anchor);
                    if (distance < 4 * 4 || distance > 10 * 10
                            || spawns.stream().anyMatch(other -> horizontalDistanceSquared(pos, other) < 4 * 4)
                            || sites.stream().anyMatch(site -> horizontalDistanceSquared(pos, site) < SITE_CLEARANCE * SITE_CLEARANCE)) continue;
                    spawns.add(pos);
                    if (spawns.size() == MERCENARY_SIZE) break;
                }
                if (spawns.size() != MERCENARY_SIZE) continue;
                best = candidate;
                bestSpawns = spawns;
                bestScore = score;
            }
            if (best == null) continue;
            anchors.add(best.pos);
            int group = FIRST_PATROL_GROUP + patrols.size();
            var route = new ArrayList<>(best.route);
            Collections.rotate(route, -route.indexOf(best.pos));
            var sharedRoute = List.copyOf(route);
            for (var pos : bestSpawns) patrols.add(new Patrol(pos, sharedRoute, group, Kind.MERCENARY, best.kind));
        }
    }

    private static boolean onMercenaryRoute(RaidLayout.Layout layout, BlockPos pos, BlockPos start, List<ArenaWorld.Exit> exits) {
        if (horizontalDistanceSquared(pos, start) < 140 * 140) return false;
        if (exits.stream().anyMatch(exit -> exit.zone().inflate(28, 192, 28).contains(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))) return false;
        int x = pos.getX();
        int z = pos.getZ();
        var terrain = layout.terrain();
        if (Math.abs(x - terrain.river(z)) < 24 || Math.abs(x - terrain.ridge(z)) < 24) return false;
        var camp = layout.traderCamp();
        if (camp != null && camp.bounds().expand(28).contains(x, z)) return false;
        return switch (RaidLayout.district(x)) {
            case SERVICE -> x >= RaidLayout.FREIGHT_START / 2 && x < terrain.river(z);
            case FREIGHT -> x > terrain.river(z) && (!terrain.cinder() || x < terrain.ridge(z));
            case BONDED -> x > terrain.ridge(z);
            default -> false;
        };
    }

    private static void updateClearance(List<Candidate> candidates, int[] clearance, BlockPos pos) {
        for (int i = 0; i < candidates.size(); i++) {
            var candidate = candidates.get(i);
            int delta = horizontalDistanceSquared(pos, candidate.pos());
            int minimum = pos.getX() < RaidLayout.FREIGHT_START || candidate.west() ? WEST_SPACING : SPACING;
            clearance[i] = delta < minimum * minimum ? 0 : Math.min(clearance[i], delta);
        }
    }

    private static void addCandidates(List<Candidate> candidates, List<BlockPos> segment, RaidLayout.RoadKind kind) {
        for (int i = 6; i < segment.size() - 6; i += 3) {
            var pos = segment.get(i);
            var route = new ArrayList<BlockPos>();
            for (int offset : WAYPOINT_OFFSETS) {
                int index = i + offset;
                if (index < 0 || index >= segment.size()) continue;
                var waypoint = segment.get(index);
                if (pos.distSqr(waypoint) <= 16 * 16) route.add(waypoint);
            }
            if (route.stream().distinct().count() >= 3) candidates.add(new Candidate(pos, List.copyOf(route), kind));
        }
    }
}

package dev.craftov;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;

import static dev.craftov.RaidEncounters.horizontalDistanceSquared;

final class RaidPatrols {
    static final int QUOTA = 58;
    static final int SITE_CLEARANCE = 24;
    static final int SPACING = 28;
    static final int WEST_SPACING = 40;
    private static final int MAX_WEST_PATROLS = 14;
    private static final int MAX_COMPANIONS = QUOTA / 4;
    private static final int[] WAYPOINT_OFFSETS = {-12, -6, 0, 6, 12, 6, 0, -6};
    private static final int FIRST_PATROL_GROUP = RaidLayout.Role.values().length * RaidLayout.EDGE;

    record Patrol(BlockPos pos, List<BlockPos> route, int group) {}

    private record Candidate(BlockPos pos, List<BlockPos> route, RaidLayout.RoadKind kind) {
        boolean west() { return pos.getX() < RaidLayout.FREIGHT_START; }
    }

    static List<Patrol> plan(RaidLayout.Layout layout, BlockPos start, List<ArenaWorld.Exit> exits,
                             List<BlockPos> sites, Predicate<BlockPos> walkable) {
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
        int west = 0;
        int[] clearance = new int[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            var pos = candidates.get(i).pos();
            clearance[i] = sites.stream().mapToInt(site -> horizontalDistanceSquared(pos, site)).min()
                    .orElse(RaidLayout.EDGE * RaidLayout.EDGE);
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
            var patrol = new Patrol(chosen.pos(), chosen.route(), FIRST_PATROL_GROUP + patrols.size());
            patrols.add(patrol);
            if (!chosen.west() && chosen.kind.radius > 0) {
                companionPosts.add(patrol);
            }
            for (int i = 0; i < candidates.size(); i++) {
                var candidate = candidates.get(i);
                int delta = horizontalDistanceSquared(chosen.pos(), candidate.pos());
                int minimum = chosen.west() || candidate.west() ? WEST_SPACING : SPACING;
                clearance[i] = delta < minimum * minimum ? 0 : Math.min(clearance[i], delta);
            }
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
            patrols.add(new Patrol(alternate, route, patrol.group));
            occupied.add(alternate);
            companions++;
        }
        return List.copyOf(patrols);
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

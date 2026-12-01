package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

final class RaidEncounters {
    private static final int ROADSIDE_SITE_CLEARANCE = 24;
    private static final int ROADSIDE_SPACING = 32;
    private static final int SCAVENGER_ROADSIDE_SPACING = 48;

    record Post(RaidLayout.Building building, List<BlockPos> markers, List<BlockPos> route) {}
    private record Group(BlockPos anchor, List<BlockPos> positions, List<BlockPos> route, int floor, boolean roadside) {}
    enum Duty { REGULAR, BELL_SENTRY, BRIDGE_GUARD, FURNACE_WARDEN, WARDEN_ESCORT, BOMBER }

    record Encounter(RaidConfig.Enemy profile, YardGunner.Faction faction, BlockPos pos, List<BlockPos> route,
                     int minX, int maxX, int group, BlockPos deployment, Duty duty,
                     BlockPos objective, RaidLayout.Rect movementArea) {
        YardGunner create(ServerLevel level) {
            var enemy = EnemySupport.create(level);
            enemy.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextInt(360), 0);
            enemy.equip(this, true);
            return enemy;
        }
    }

    static List<Encounter> plan(ServerLevel level, RaidConfig config, RaidDestination destination, RaidLayout.Layout layout,
                                List<Post> posts, Map<RaidDevelopments.Parcel, List<BlockPos>> parcelPosts,
                                BlockPos deployment, List<ArenaWorld.Exit> exits,
                                int squadSize, Random random) {
        var result = new ArrayList<Encounter>();
        var roadsideCandidates = new ArrayList<Encounter>();
        var occupied = new ArrayList<BlockPos>();
        boolean cinder = destination == RaidDestination.CINDER;
        var special = cinder ? CinderEncounters.plan(level, config, layout, posts, deployment, exits, random)
                : List.<Encounter>of();
        result.addAll(special);
        special.stream().map(Encounter::pos).forEach(occupied::add);
        var lots = new ArrayList<>(layout.buildings().stream().map(RaidLayout.Building::bounds).toList());
        layout.parcels().stream().map(RaidDevelopments.Parcel::bounds).forEach(lots::add);
        if (layout.traderCamp() != null) lots.add(layout.traderCamp().bounds().expand(8));
        int extra = squadSize - 1;
        for (var role : List.of(RaidLayout.Role.SERVICE, RaidLayout.Role.FREIGHT, RaidLayout.Role.BONDED, RaidLayout.Role.HIGH)) {
            int quota = switch (role) {
                case SERVICE -> 20 + extra;
                case FREIGHT -> 28 + extra * 2;
                case BONDED -> 34 + extra;
                case HIGH -> 10;
                default -> throw new IllegalArgumentException("Cannot place enemies in " + role);
            };
            var groups = new ArrayList<Group>();
            for (Post post : posts) {
                if (post.building.role() != role) continue;
                var bounds = post.building.bounds();
                if (role == RaidLayout.Role.HIGH) {
                    var building = post.building;
                    boolean eastWest = building.front() == RaidLayout.Facing.EAST || building.front() == RaidLayout.Facing.WEST;
                    int middle = eastWest ? (bounds.minX() + bounds.maxX()) / 2 : (bounds.minZ() + bounds.maxZ()) / 2;
                    var halves = eastWest ? List.of(new RaidLayout.Rect(bounds.minX(), bounds.minZ(), middle, bounds.maxZ()),
                            new RaidLayout.Rect(middle, bounds.minZ(), bounds.maxX(), bounds.maxZ()))
                            : List.of(new RaidLayout.Rect(bounds.minX(), bounds.minZ(), bounds.maxX(), middle),
                            new RaidLayout.Rect(bounds.minX(), middle, bounds.maxX(), bounds.maxZ()));
                    for (var half : halves) buildingGroup(groups, level, post, half, layout.terrain(), random, deployment, exits);
                } else {
                    buildingGroup(groups, level, post, bounds, layout.terrain(), random, deployment, exits);
                }
            }
            if (role != RaidLayout.Role.HIGH) {
                for (var parcel : layout.parcels()) {
                    if (parcel.district() == role) addParcelGroup(groups, level, parcel, parcelPosts.get(parcel),
                            layout.terrain(), deployment, exits, random);
                }
                bridgeGroups(level, layout, role, groups, deployment, exits);
                streetGroups(level, layout, lots, role, role == RaidLayout.Role.SERVICE ? 5 : 7,
                        groups, deployment, exits, random);
            }
            Collections.shuffle(groups, random);
            int specialtyCount = 0;
            for (var encounter : special) {
                if (encounter.duty == Duty.BOMBER) continue;
                var district = encounter.duty == Duty.FURNACE_WARDEN || encounter.duty == Duty.WARDEN_ESCORT
                        ? RaidLayout.Role.HIGH : RaidLayout.district(encounter.pos.getX());
                if (district == role) specialtyCount++;
            }
            allocate(config, cinder, role, groups, quota - specialtyCount, occupied, deployment, result, roadsideCandidates);
        }
        // Select lone roadside enemies after allocating the district quotas so omitted enemies don't fill other sites.
        result.addAll(selectRoadsideEncounters(roadsideCandidates, result));
        return List.copyOf(result);
    }

    static List<Encounter> selectRoadsideEncounters(List<Encounter> candidates, List<Encounter> sites) {
        var selected = new ArrayList<Encounter>();
        var usedGroups = new HashSet<Integer>();
        for (var candidate : candidates) {
            if (usedGroups.contains(candidate.group)) continue;
            var pos = candidate.pos;
            if (sites.stream().anyMatch(site -> distance(site.pos, pos.getX(), pos.getZ())
                    < ROADSIDE_SITE_CLEARANCE * ROADSIDE_SITE_CLEARANCE)) continue;
            boolean scavenger = candidate.faction == YardGunner.Faction.SCAVENGERS;
            if (selected.stream().anyMatch(other -> {
                int spacing = scavenger || other.faction == YardGunner.Faction.SCAVENGERS
                        ? SCAVENGER_ROADSIDE_SPACING : ROADSIDE_SPACING;
                return distance(other.pos, pos.getX(), pos.getZ()) < spacing * spacing;
            })) continue;
            selected.add(candidate);
            usedGroups.add(candidate.group);
        }
        return selected;
    }

    private static void bridgeGroups(ServerLevel level, RaidLayout.Layout layout, RaidLayout.Role role,
                                     List<Group> groups, BlockPos start, List<ArenaWorld.Exit> exits) {
        for (var fortress : CinderBridge.in(layout)) {
            for (var post : fortress.posts()) {
                if (RaidLayout.district(post.x()) != role) continue;
                var anchor = ArenaWorld.deckPosition(layout, post.x(), post.z());
                if (!allowed(anchor, start, exits)) continue;
                var positions = new ArrayList<BlockPos>();
                var route = new ArrayList<BlockPos>();
                for (int dx : new int[] {0, -4, 4, -7, 7}) {
                    int x = post.x() + dx;
                    if (RaidLayout.district(x) != role) continue;
                    var center = ArenaWorld.deckPosition(layout, x, post.z());
                    if (allowed(center, start, exits) && isWalkable(level, center)) {
                        positions.add(center);
                        route.add(center);
                    }
                    for (int dz : new int[] {-4, 4}) {
                        var flank = ArenaWorld.deckPosition(layout, x, post.z() + dz);
                        if (allowed(flank, start, exits) && isWalkable(level, flank)) positions.add(flank);
                    }
                }
                if (!positions.isEmpty()) groups.add(new Group(anchor, positions, List.copyOf(route), anchor.getY(), false));
            }
        }
    }

    private static void buildingGroup(List<Group> groups, ServerLevel level, Post post, RaidLayout.Rect bounds,
                                      RaidTerrain terrain, Random random, BlockPos start, List<ArenaWorld.Exit> exits) {
        var positions = ground(level, bounds, terrain, start, exits);
        Collections.shuffle(positions, random);
        var candidates = new ArrayList<BlockPos>();
        for (BlockPos marker : post.markers) {
            if (bounds.contains(marker.getX(), marker.getZ()) && allowed(marker, start, exits)
                    && isWalkable(level, marker)) candidates.add(marker);
        }
        positions.removeAll(candidates);
        candidates.addAll(positions);
        if (candidates.isEmpty()) return;
        var route = post.route.stream().filter(point -> allowed(point, start, exits)).toList();
        groups.add(new Group(candidates.getFirst(), candidates, route, post.building.y() + 1, false));
    }

    private static void addParcelGroup(List<Group> groups, ServerLevel level, RaidDevelopments.Parcel parcel,
                                       List<BlockPos> posts, RaidTerrain terrain, BlockPos start,
                                       List<ArenaWorld.Exit> exits, Random random) {
        var positions = ground(level, parcel.bounds(), terrain, start, exits);
        if (positions.isEmpty()) return;
        Collections.shuffle(positions, random);
        var waypoints = new ArrayList<BlockPos>();
        for (BlockPos position : positions) {
            if (waypoints.stream().noneMatch(other -> other.distSqr(position) < 6 * 6)) waypoints.add(position);
            if (waypoints.size() >= 6) break;
        }
        for (BlockPos post : posts) {
            if (allowed(post, start, exits) && isWalkable(level, post)) positions.addFirst(post);
        }
        groups.add(new Group(positions.getFirst(), positions, List.copyOf(waypoints), parcel.y() + 1, false));
    }

    private static void streetGroups(ServerLevel level, RaidLayout.Layout layout, List<RaidLayout.Rect> lots,
                                     RaidLayout.Role role, int count, List<Group> groups, BlockPos start,
                                     List<ArenaWorld.Exit> exits, Random random) {
        var terrain = layout.terrain();
        var candidates = new ArrayList<BlockPos>();
        for (var road : layout.roads()) {
            if (road.kind().bridge() || road.kind() == RaidLayout.RoadKind.DRIVE) continue;
            for (int i = 7 + random.nextInt(8); i < road.points().size() - 6; i += 13) {
                var point = road.points().get(i);
                var anchor = new BlockPos(point.x(), terrain.walkingFloor(point.x(), point.z()) + 1, point.z());
                if (RaidLayout.district(point.x()) == role && allowed(anchor, start, exits)
                        && lots.stream().noneMatch(lot -> lot.expand(7).contains(point.x(), point.z()))) candidates.add(anchor);
            }
        }
        Collections.shuffle(candidates, random);
        for (int i = 0; i < count && !candidates.isEmpty(); i++) {
            boolean atRiver = i == 0 && role != RaidLayout.Role.BONDED;
            boolean atPass = (i == 0 && role == RaidLayout.Role.BONDED) || (i == 1 && role == RaidLayout.Role.FREIGHT);
            BlockPos anchor = candidates.stream().filter(candidate -> clearance(groups, candidate) > 25 * 25)
                    .max(Comparator.comparingDouble(candidate -> {
                        if (atRiver) return -distance(candidate, terrain.river(layout.bridgeZ()), layout.bridgeZ());
                        if (atPass) return -distance(candidate, terrain.ridge(layout.passZ()), layout.passZ());
                        return clearance(groups, candidate);
                    })).orElse(null);
            if (anchor == null) break;
            candidates.remove(anchor);
            var area = new RaidLayout.Rect(anchor.getX() - 6, anchor.getZ() - 6, anchor.getX() + 7, anchor.getZ() + 7);
            var positions = ground(level, area, terrain, start, exits);
            positions.removeIf(point -> RaidLayout.district(point.getX()) != role
                    || lots.stream().anyMatch(lot -> lot.contains(point.getX(), point.getZ())));
            if (positions.size() < 10) {
                i--;
                continue;
            }
            Collections.shuffle(positions, random);
            var route = new ArrayList<BlockPos>();
            for (BlockPos point : positions) {
                if (route.stream().noneMatch(old -> old.distSqr(point) < 4 * 4)) route.add(point);
                if (route.size() == 5) break;
            }
            groups.add(new Group(anchor, positions, List.copyOf(route), anchor.getY(), true));
        }
    }

    private static double clearance(List<Group> groups, BlockPos candidate) {
        return groups.stream().mapToDouble(group -> group.anchor.distSqr(candidate)).min()
                .orElse((double) RaidLayout.EDGE * RaidLayout.EDGE);
    }

    private static int distance(BlockPos point, int x, int z) {
        int dx = point.getX() - x;
        int dz = point.getZ() - z;
        return dx * dx + dz * dz;
    }

    private static List<BlockPos> ground(ServerLevel level, RaidLayout.Rect bounds, RaidTerrain terrain,
                                          BlockPos start, List<ArenaWorld.Exit> exits) {
        var positions = new ArrayList<BlockPos>();
        for (int x = Math.max(2, bounds.minX()); x < Math.min(ArenaWorld.EDGE - 2, bounds.maxX()); x++) {
            for (int z = Math.max(2, bounds.minZ()); z < Math.min(ArenaWorld.EDGE - 2, bounds.maxZ()); z++) {
                int y = terrain.walkingFloor(x, z);
                if (y <= RaidTerrain.WATER || terrain.bridge(x, z)) continue;
                var position = new BlockPos(x, y + 1, z);
                if (allowed(position, start, exits) && isWalkable(level, position)) positions.add(position);
            }
        }
        return positions;
    }

    static boolean allowed(BlockPos point, BlockPos start, List<ArenaWorld.Exit> exits) {
        if (distance(point, start.getX(), start.getZ()) < RaidLayout.START_BUFFER * RaidLayout.START_BUFFER) return false;
        var position = Vec3.atBottomCenterOf(point);
        return exits.stream().noneMatch(exit -> exit.zone().inflate(12, 4, 12).contains(position));
    }

    private static void allocate(RaidConfig config, boolean cinder, RaidLayout.Role role, List<Group> groups, int quota,
                                 List<BlockPos> occupied, BlockPos start, List<Encounter> result,
                                 List<Encounter> roadsideCandidates) {
        int minX = role == RaidLayout.Role.SERVICE ? 0
                : role == RaidLayout.Role.FREIGHT ? RaidLayout.FREIGHT_START : RaidLayout.BONDED_START;
        int maxX = role == RaidLayout.Role.SERVICE ? RaidLayout.FREIGHT_START
                : role == RaidLayout.Role.FREIGHT ? RaidLayout.BONDED_START : ArenaWorld.EDGE;
        var faction = faction(role);
        int[] next = new int[groups.size()];
        int placed = 0;
        boolean progress = true;
        for (int rank = 0; progress && placed < quota; rank++) {
            progress = false;
            for (int group = 0; group < groups.size() && placed < quota; group++) {
                var site = groups.get(group);
                while (next[group] < site.positions.size()) {
                    BlockPos pos = site.positions.get(next[group]++);
                    if (occupied.stream().anyMatch(other -> other.distSqr(pos) < 3 * 3)) continue;
                    boolean elevated = pos.getY() > site.floor + 2;
                    var kind = threat(role, elevated, rank, group);
                    var route = elevated ? Direction.Plane.HORIZONTAL.stream().map(direction -> pos.relative(direction, 2)).toList()
                            : site.route.stream().filter(point -> Math.abs(pos.getY() - point.getY()) <= 7).toList();
                    var waypoints = new ArrayList<>(route);
                    if (!waypoints.contains(pos)) waypoints.add(pos);
                    var profile = cinder && role == RaidLayout.Role.FREIGHT && kind != RaidConfig.Threat.LOOKOUT
                            ? config.cinderEnemies().get(RaidConfig.CinderEnemy.PATROL) : config.rules().enemies().get(kind);
                    var encounters = site.roadside ? roadsideCandidates : result;
                    encounters.add(new Encounter(profile, faction, pos, List.copyOf(waypoints), minX, maxX,
                            role.ordinal() * RaidLayout.EDGE + group, start, Duty.REGULAR, null, null));
                    occupied.add(pos);
                    placed++;
                    progress = true;
                    break;
                }
            }
        }
        if (placed < quota) Craftov.LOG.warn("Planned {} of {} requested {} enemies", placed, quota, role);
    }

    static YardGunner.Faction faction(RaidLayout.Role role) {
        return switch (role) {
            case SERVICE -> YardGunner.Faction.SCAVENGERS;
            case FREIGHT -> YardGunner.Faction.FREIGHT_CREW;
            case BONDED, HIGH -> YardGunner.Faction.SECURITY;
            default -> throw new IllegalArgumentException("Cannot place enemies in " + role);
        };
    }

    private static RaidConfig.Threat threat(RaidLayout.Role role, boolean elevated, int rank, int groupIndex) {
        return switch (role) {
            case SERVICE -> RaidConfig.Threat.LOOKOUT;
            case FREIGHT -> (rank + groupIndex) % 3 == 0 ? RaidConfig.Threat.LOOKOUT : RaidConfig.Threat.PATROL;
            case BONDED, HIGH -> elevated || rank == 1 && groupIndex % 3 == 0
                    ? RaidConfig.Threat.MARKSMAN : RaidConfig.Threat.WARDEN;
            default -> throw new IllegalArgumentException("Cannot place enemies in " + role);
        };
    }

    static boolean isWalkable(ServerLevel level, BlockPos pos) {
        return level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above())
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }
}

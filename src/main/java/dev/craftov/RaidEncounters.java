package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

final class RaidEncounters {
    record Post(RaidLayout.Building building, List<BlockPos> markers, List<BlockPos> route) {}
    private record Group(BlockPos anchor, List<BlockPos> positions, List<BlockPos> route) {}

    static void populate(ServerLevel level, RaidConfig.Rules rules, RaidLayout.Layout layout,
                         List<Post> posts, BlockPos deployment, List<ArenaWorld.Exit> exits, int squadSize,
                         Random random, Map<UUID, RaidConfig.Enemy> enemies) {
        var occupied = new ArrayList<BlockPos>();
        var lots = layout.buildings().stream().map(RaidLayout.Building::bounds).toList();
        int extra = squadSize - 1;
        for (RaidLayout.Role role : List.of(RaidLayout.Role.SERVICE, RaidLayout.Role.FREIGHT,
                RaidLayout.Role.BONDED, RaidLayout.Role.HIGH)) {
            int count = switch (role) {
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
                    // Two teams cover the vault's independently accessible approaches.
                    int middle = (bounds.minZ() + bounds.maxZ()) / 2;
                    for (var wing : List.of(new RaidLayout.Rect(bounds.minX(), bounds.minZ(), bounds.maxX(), middle),
                            new RaidLayout.Rect(bounds.minX(), middle, bounds.maxX(), bounds.maxZ()))) {
                        var positions = ground(level, wing, role, deployment, exits);
                        addBuildingGroup(groups, post, wing, positions, random, deployment, exits);
                    }
                } else {
                    var positions = ground(level, bounds, role, deployment, exits);
                    addBuildingGroup(groups, post, bounds, positions, random, deployment, exits);
                }
            }

            if (role != RaidLayout.Role.HIGH) {
                addStreetGroups(level, layout, lots, role, role == RaidLayout.Role.SERVICE ? 4 : 5, groups,
                        deployment, exits, random);
            }
            Collections.shuffle(groups, random);
            placeGroups(level, rules, role, groups, count, occupied, enemies);
        }
    }

    private static void addBuildingGroup(List<Group> groups, Post post, RaidLayout.Rect bounds,
                                         List<BlockPos> positions, Random random, BlockPos start,
                                         List<ArenaWorld.Exit> exits) {
        Collections.shuffle(positions, random);
        var candidates = new ArrayList<BlockPos>();
        for (BlockPos marker : post.markers) {
            if (within(bounds, marker) && allowed(marker, start, exits)) candidates.add(marker);
        }
        positions.removeAll(candidates);
        candidates.addAll(positions);
        if (candidates.isEmpty()) return;
        var route = post.route.stream().filter(point -> allowed(point, start, exits))
                .filter(point -> post.building.role() != RaidLayout.Role.HIGH || within(bounds, point)).toList();
        groups.add(new Group(candidates.getFirst(), candidates, route));
    }

    private static void addStreetGroups(ServerLevel level, RaidLayout.Layout layout, List<RaidLayout.Rect> lots,
                                        RaidLayout.Role role, int count, List<Group> groups, BlockPos start,
                                        List<ArenaWorld.Exit> exits, Random random) {
        var candidates = new ArrayList<BlockPos>();
        for (var road : layout.roads()) {
            if (road.kind() == RaidLayout.RoadKind.DRIVE) continue;
            int dx = Integer.compare(road.end().x(), road.start().x());
            int dz = Integer.compare(road.end().z(), road.start().z());
            int length = Math.abs(road.end().x() - road.start().x()) + Math.abs(road.end().z() - road.start().z());
            for (int step = 3 + random.nextInt(4); step < length - 2; step += 6) {
                for (int side : new int[]{-5, 5}) {
                    var anchor = new BlockPos(road.start().x() + dx * step - dz * side, ArenaWorld.Y + 1,
                            road.start().z() + dz * step + dx * side);
                    if (RaidLayout.district(anchor.getX()) == role && layout.onLand(anchor.getX(), anchor.getZ())
                            && allowed(anchor, start, exits) && lots.stream().noneMatch(lot -> within(lot, anchor))
                            && isWalkable(level, anchor)) candidates.add(anchor);
                }
            }
        }
        Collections.shuffle(candidates, random);
        for (int i = 0; i < count && !candidates.isEmpty(); i++) {
            BlockPos anchor = null;
            double best = -1;
            int border = switch (role) {
                case SERVICE -> i == 0 ? RaidLayout.FREIGHT_START : -1;
                case FREIGHT -> i == 0 ? RaidLayout.FREIGHT_START : i == 1 ? RaidLayout.BONDED_START : -1;
                case BONDED -> i == 0 ? RaidLayout.BONDED_START : -1;
                default -> -1;
            };
            // Opposing patrols approach each district crossing from the same avenue.
            boolean north = (start.getZ() >= ArenaWorld.EDGE / 2) == (border == RaidLayout.FREIGHT_START);
            int crossingZ = north ? 30 : 90;
            for (BlockPos candidate : candidates) {
                double clearance = groups.stream().mapToDouble(group -> group.anchor.distSqr(candidate))
                        .min().orElse((double) ArenaWorld.EDGE * ArenaWorld.EDGE);
                if (clearance < (border == -1 ? 121 : 64)) continue;
                double score = border == -1 ? clearance
                        : clearance * 0.02 + 500 - Math.abs(candidate.getX() - border) * 9
                        - Math.abs(candidate.getZ() - crossingZ) * 5;
                if (score > best) {
                    anchor = candidate;
                    best = score;
                }
            }
            if (anchor == null) break;
            candidates.remove(anchor);
            var area = new RaidLayout.Rect(anchor.getX() - 6, anchor.getZ() - 6,
                    anchor.getX() + 7, anchor.getZ() + 7);
            var positions = ground(level, area, role, start, exits);
            positions.removeIf(point -> lots.stream().anyMatch(lot -> within(lot, point)));
            if (positions.size() < 14) {
                i--;
                continue;
            }
            Collections.shuffle(positions, random);
            var waypoints = new ArrayList<BlockPos>();
            waypoints.add(anchor);
            for (BlockPos position : positions) {
                if (waypoints.stream().noneMatch(point -> point.distSqr(position) < 4 * 4)) waypoints.add(position);
                if (waypoints.size() == 5) break;
            }
            positions.remove(anchor);
            positions.addFirst(anchor);
            groups.add(new Group(anchor, positions, List.copyOf(waypoints)));
        }
    }

    private static List<BlockPos> ground(ServerLevel level, RaidLayout.Rect bounds, RaidLayout.Role role,
                                          BlockPos start, List<ArenaWorld.Exit> exits) {
        var positions = new ArrayList<BlockPos>();
        for (int x = Math.max(2, bounds.minX()); x < Math.min(ArenaWorld.EDGE - 2, bounds.maxX()); x++) {
            if (role != RaidLayout.Role.HIGH && RaidLayout.district(x) != role) continue;
            for (int z = Math.max(2, bounds.minZ()); z < Math.min(ArenaWorld.EDGE - 2, bounds.maxZ()); z++) {
                var position = new BlockPos(x, ArenaWorld.Y + 1, z);
                if (allowed(position, start, exits) && isWalkable(level, position)) positions.add(position);
            }
        }
        return positions;
    }

    private static boolean allowed(BlockPos point, BlockPos start, List<ArenaWorld.Exit> exits) {
        if (point.distSqr(start) < 15 * 15) return false;
        var position = Vec3.atBottomCenterOf(point);
        return exits.stream().noneMatch(exit -> exit.zone().inflate(7, 1, 7).contains(position));
    }

    private static boolean within(RaidLayout.Rect rect, BlockPos pos) {
        return pos.getX() >= rect.minX() && pos.getX() < rect.maxX()
                && pos.getZ() >= rect.minZ() && pos.getZ() < rect.maxZ();
    }

    private static void placeGroups(ServerLevel level, RaidConfig.Rules rules, RaidLayout.Role role, List<Group> groups,
                                    int quota, List<BlockPos> occupied, Map<UUID, RaidConfig.Enemy> enemies) {
        int minX = role == RaidLayout.Role.SERVICE ? 0
                : role == RaidLayout.Role.FREIGHT ? RaidLayout.FREIGHT_START : RaidLayout.BONDED_START;
        int maxX = role == RaidLayout.Role.SERVICE ? RaidLayout.FREIGHT_START
                : role == RaidLayout.Role.FREIGHT ? RaidLayout.BONDED_START : ArenaWorld.EDGE;
        var faction = switch (role) {
            case SERVICE -> YardGunner.Faction.SCAVENGERS;
            case FREIGHT -> YardGunner.Faction.FREIGHT_CREW;
            case BONDED, HIGH -> YardGunner.Faction.SECURITY;
            default -> throw new IllegalArgumentException("Cannot place enemies in " + role);
        };
        int[] nextCandidate = new int[groups.size()];
        int placed = 0;
        boolean progress = true;
        for (int rank = 0; progress && placed < quota; rank++) {
            progress = false;
            for (int group = 0; group < groups.size() && placed < quota; group++) {
                var site = groups.get(group);
                while (nextCandidate[group] < site.positions.size()) {
                    BlockPos pos = site.positions.get(nextCandidate[group]++);
                    if (occupied.stream().anyMatch(other -> other.distSqr(pos) < 3 * 3)) continue;
                    var kind = threat(role, pos, rank, group);
                    spawn(level, rules.enemies().get(kind), faction, pos, site.route, minX, maxX,
                            role.ordinal() * ArenaWorld.EDGE + group, enemies);
                    occupied.add(pos);
                    placed++;
                    progress = true;
                    break;
                }
            }
        }
        if (placed < quota) Craftov.LOG.warn("Placed {} of {} planned {} enemies", placed, quota, role);
    }

    private static RaidConfig.Threat threat(RaidLayout.Role role, BlockPos pos, int rank, int groupIndex) {
        return switch (role) {
            case SERVICE -> RaidConfig.Threat.LOOKOUT;
            case FREIGHT -> (rank + groupIndex) % 3 == 0 ? RaidConfig.Threat.LOOKOUT : RaidConfig.Threat.PATROL;
            case BONDED, HIGH -> pos.getY() > ArenaWorld.Y + 1 || rank == 1 && groupIndex % 3 == 0
                    ? RaidConfig.Threat.MARKSMAN : RaidConfig.Threat.WARDEN;
            default -> throw new IllegalArgumentException("Cannot place enemies in " + role);
        };
    }

    private static void spawn(ServerLevel level, RaidConfig.Enemy profile, YardGunner.Faction faction,
                              BlockPos pos, List<BlockPos> route, int minX, int maxX, int group,
                              Map<UUID, RaidConfig.Enemy> enemies) {
        var enemy = EnemySupport.create(level);
        enemy.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextInt(360), 0);
        var waypoints = new ArrayList<BlockPos>();
        if (pos.getY() > ArenaWorld.Y + 1) {
            // A raised lookout can pace the platform without abandoning it on each patrol.
            for (var direction : Direction.Plane.HORIZONTAL) {
                BlockPos point = pos.relative(direction, 2);
                if (point.getX() >= minX && point.getX() < maxX && isWalkable(level, point)) waypoints.add(point);
            }
        } else {
            for (BlockPos point : route) {
                if (point.getY() == pos.getY() && point.getX() >= minX && point.getX() < maxX && isWalkable(level, point)) {
                    waypoints.add(point);
                }
            }
        }
        if (!waypoints.contains(pos)) waypoints.add(pos);
        enemy.equip(profile, faction, pos, List.copyOf(waypoints), minX, maxX, group);
        if (!level.addFreshEntity(enemy)) throw new IllegalStateException("Could not spawn " + profile.name());
        enemies.put(enemy.getUUID(), profile);
    }

    private static boolean isWalkable(ServerLevel level, BlockPos pos) {
        return level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above())
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }
}

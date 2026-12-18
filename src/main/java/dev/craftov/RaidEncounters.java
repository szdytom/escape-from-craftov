package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

final class RaidEncounters {
    private static final RaidConfig.Enemy CINDER_ARCHER = new RaidConfig.Enemy(RaidConfig.Threat.MARKSMAN,
            "Cinder Crossbowman", 22, 1, List.of(new RaidConfig.Crossbow(1)), 1);
    record Post(RaidLayout.Building building, List<BlockPos> markers, List<BlockPos> route) {}
    record Garrison(RaidLayout.Rect bounds, int floor) {}
    record Ambush(RaidLayout.Rect triggerArea, List<BlockPos> sortie, RaidLayout.Rect area, int floor) {}

    private record Group(List<BlockPos> positions, List<BlockPos> route, int floor, Garrison garrison,
                         RaidLayout.Point entrance) {}
    enum Duty { REGULAR, BELL_SENTRY, BRIDGE_GUARD, BRIDGE_SENTRY, FURNACE_WARDEN, WARDEN_ESCORT, BOMBER, MERCENARY,
        CINDER_AMBUSH, SNOW_PATROL, SNOW_AMBUSH, SNOW_FACILITY, SNOW_INNER, SNOW_BREACHER, SNOW_OBSERVER, SNOW_COMMANDER,
        SNOW_STAIR, SNOW_FIREBALL, SNOW_LAB, SNOW_LAB_GUARD, SNOW_LAB_CLOSE, SNOW_LAB_SUPPORT, SNOW_LAB_HEAVY, SNOW_LAB_LEADER;

        boolean snow() { return ordinal() >= SNOW_PATROL.ordinal(); }
        boolean laboratory() { return this == SNOW_COMMANDER || ordinal() >= SNOW_LAB.ordinal(); }
        boolean elite() { return ordinal() >= SNOW_LAB_CLOSE.ordinal(); }

        int snowSkin() {
            return switch (this) {
                case SNOW_STAIR, SNOW_FIREBALL -> 0;
                case SNOW_AMBUSH -> 1;
                case SNOW_LAB, SNOW_LAB_GUARD, SNOW_LAB_SUPPORT, SNOW_LAB_HEAVY -> 2;
                case SNOW_LAB_CLOSE -> 3;
                case SNOW_LAB_LEADER -> 4;
                default -> snow() ? ordinal() - SNOW_PATROL.ordinal() : -1;
            };
        }

        float snowBulletResistance() {
            return switch (this) {
                case SNOW_LAB -> 0.10F;
                case SNOW_LAB_CLOSE, SNOW_LAB_LEADER -> 0.20F;
                case SNOW_LAB_SUPPORT, SNOW_LAB_HEAVY, SNOW_COMMANDER -> 0.25F;
                default -> 0;
            };
        }
    }

    record Encounter(RaidConfig.Enemy profile, YardGunner.Faction faction, BlockPos pos, List<BlockPos> route,
                     int minX, int maxX, int group, BlockPos deployment, Duty duty,
                     BlockPos objective, RaidLayout.Rect movementArea, CinderBridgeGarrison.Post fortressPost,
                     Garrison garrison, boolean armorySupport, Ambush ambush) {
        Encounter(RaidConfig.Enemy profile, YardGunner.Faction faction, BlockPos pos, List<BlockPos> route,
                  int minX, int maxX, int group, BlockPos deployment, Duty duty,
                  BlockPos objective, RaidLayout.Rect movementArea, CinderBridgeGarrison.Post fortressPost,
                  Garrison garrison, boolean armorySupport) {
            this(profile, faction, pos, route, minX, maxX, group, deployment, duty, objective, movementArea,
                    fortressPost, garrison, armorySupport, null);
        }

        Encounter(RaidConfig.Enemy profile, YardGunner.Faction faction, BlockPos pos, List<BlockPos> route,
                  int minX, int maxX, int group, BlockPos deployment, Duty duty,
                  BlockPos objective, RaidLayout.Rect movementArea, CinderBridgeGarrison.Post fortressPost,
                  Garrison garrison) {
            this(profile, faction, pos, route, minX, maxX, group, deployment, duty, objective, movementArea,
                    fortressPost, garrison, false, null);
        }

        Encounter(RaidConfig.Enemy profile, YardGunner.Faction faction, BlockPos pos, List<BlockPos> route,
                  int minX, int maxX, int group, BlockPos deployment, Duty duty,
                  BlockPos objective, RaidLayout.Rect movementArea, CinderBridgeGarrison.Post fortressPost) {
            this(profile, faction, pos, route, minX, maxX, group, deployment, duty, objective, movementArea,
                    fortressPost, null, false, null);
        }

        Encounter(RaidConfig.Enemy profile, YardGunner.Faction faction, BlockPos pos, List<BlockPos> route,
                  int minX, int maxX, int group, BlockPos deployment, Duty duty,
                  BlockPos objective, RaidLayout.Rect movementArea) {
            this(profile, faction, pos, route, minX, maxX, group, deployment, duty, objective, movementArea,
                    null, null, false, null);
        }

        YardGunner create(ServerLevel level) {
            var enemy = EnemySupport.create(level);
            enemy.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextInt(360), 0);
            enemy.equip(this, true);
            return enemy;
        }

        int valueLootRolls() {
            if (duty.snow() && !duty.elite() && duty != Duty.SNOW_COMMANDER && Math.floorMod(group + 3 * pos.getX() + pos.getZ() + pos.getY(), 4) != 0) return 0;
            return armorySupport || duty == Duty.FURNACE_WARDEN || duty == Duty.SNOW_COMMANDER ? 2 : 1;
        }
    }

    static List<Encounter> plan(ServerLevel level, RaidConfig config, RaidDestination destination, RaidLayout.Layout layout,
                                List<Post> posts, Map<RaidDevelopments.Parcel, List<BlockPos>> parcelPosts,
                                BlockPos deployment, List<ArenaWorld.Exit> exits,
                                int squadSize, Random random) {
        var result = new ArrayList<Encounter>();
        var occupied = new ArrayList<BlockPos>();
        var staffing = RaidStaffing.forSquad(squadSize);
        boolean cinder = destination == RaidDestination.CINDER;
        var special = cinder ? CinderEncounters.plan(level, config, layout, posts, deployment, exits, random)
                : List.<Encounter>of();
        result.addAll(special);
        special.stream().map(Encounter::pos).forEach(occupied::add);
        var sites = cinder ? staffing.cinderSites : staffing.yardSites;
        for (var role : List.of(RaidLayout.Role.SERVICE, RaidLayout.Role.FREIGHT, RaidLayout.Role.BONDED, RaidLayout.Role.HIGH)) {
            var groups = new ArrayList<Group>();
            int westBuildings = 0;
            for (Post post : posts) {
                if (post.building.role() != role) continue;
                var bounds = post.building.bounds();
                if (cinder && role == RaidLayout.Role.SERVICE) {
                    int group = role.ordinal() * RaidLayout.EDGE + RaidLayout.EDGE / 2 + westBuildings;
                    if (cinderWestBuilding(level, config, layout.terrain(), post, deployment, exits,
                            random, group, staffing.cinderWestGuards, occupied, result)) westBuildings++;
                    continue;
                }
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
            }
            Collections.shuffle(groups, random);
            if (!cinder && staffing == RaidStaffing.SOLO && role == RaidLayout.Role.SERVICE) {
                var westExit = westExit(exits);
                groups.sort(Comparator.comparing(group -> onWestApproach(group.entrance, deployment, westExit)));
            }
            int specialtyCount = 0;
            for (var encounter : special) {
                if (encounter.duty == Duty.BOMBER || encounter.duty == Duty.BRIDGE_SENTRY
                        || encounter.fortressPost != null) continue;
                var district = encounter.duty == Duty.FURNACE_WARDEN || encounter.duty == Duty.WARDEN_ESCORT
                        ? RaidLayout.Role.HIGH : RaidLayout.district(encounter.pos.getX());
                if (district == role) specialtyCount++;
            }
            int regularQuota = sites.forRole(role) - specialtyCount;
            if (westBuildings > 0) {
                // Buildings have their own roster. Keep the other sites' share of the old quota.
                regularQuota = Math.round((float) regularQuota * groups.size() / (westBuildings + groups.size()));
            }
            allocate(level, config, cinder, role, groups, regularQuota, occupied, deployment, result);
        }
        var mercenary = config.rules().loadouts().get(RaidConfig.Loadout.MERCENARY);
        var mercenaryDistricts = mercenary == null ? List.<RaidLayout.Role>of() : RaidPatrols.mercenaryDistricts(cinder, squadSize);
        var patrols = RaidPatrols.plan(layout, deployment, exits, result.stream().map(Encounter::pos).toList(), mercenaryDistricts, random,
                pos -> isWalkable(level, pos));
        if (cinder) patrols = RaidPatrols.regroupMix(patrols);
        long basePatrols = patrols.stream().filter(p -> p.kind() != RaidPatrols.Kind.ARCHER).count();
        if (basePatrols < RaidPatrols.QUOTA) {
            Craftov.LOG.warn("Planned {} of {} requested road patrol gunners", basePatrols, RaidPatrols.QUOTA);
        }
        var seenGroups = new HashSet<Integer>();
        var pairedGroups = new HashSet<Integer>();
        for (var patrol : patrols) {
            if (!patrol.mercenary() && !seenGroups.add(patrol.group())) pairedGroups.add(patrol.group());
        }
        seenGroups.clear();
        int mercenaryCount = 0;
        for (var patrol : patrols) {
            var role = RaidLayout.district(patrol.pos().getX());
            if (patrol.mercenary()) {
                result.add(new Encounter(mercenary, YardGunner.Faction.RAIDERS, patrol.pos(), patrol.route(),
                        minX(role), maxX(role), patrol.group(), deployment, Duty.MERCENARY, null, null));
                mercenaryCount++;
                continue;
            }
            if (patrol.kind() == RaidPatrols.Kind.ARCHER) {
                result.add(new Encounter(CINDER_ARCHER, faction(role), patrol.pos(), patrol.route(),
                        minX(role), maxX(role), patrol.group(), deployment, Duty.REGULAR, null, null));
                continue;
            }
            boolean paired = pairedGroups.contains(patrol.group());
            var kind = roadThreat(cinder, role, patrol.road(), paired, random);
            var enemy = profile(config, cinder, role, kind);
            boolean leader = paired && seenGroups.add(patrol.group());
            if (cinder && kind == RaidConfig.Threat.PATROL) {
                var road = config.rules().loadout(RaidConfig.Loadout.CINDER_ROAD, enemy);
                enemy = paired && !leader ? road.withStyle(RaidConfig.WeaponStyle.SEMI_RIFLE)
                        : config.rules().loadout(RaidConfig.Loadout.SMG_ROAD_PATROL, road);
            }
            if (leader || paired && !cinder) {
                var style = leader ? RaidConfig.WeaponStyle.SMG : RaidConfig.WeaponStyle.SHOTGUN;
                enemy = enemy.withStyle(style);
            }
            result.add(new Encounter(enemy, faction(role), patrol.pos(), patrol.route(),
                    minX(role), maxX(role), patrol.group(), deployment, Duty.REGULAR, null, null));
        }
        int squads = mercenaryCount / RaidPatrols.MERCENARY_SIZE;
        if (squads < mercenaryDistricts.size()) {
            Craftov.LOG.warn("Planned {} of {} requested mercenary squads", squads, mercenaryDistricts.size());
        }
        if (cinder) addAmbushes(level, config, layout, deployment, exits, squadSize, random, result);
        return List.copyOf(result);
    }

    private static void addAmbushes(ServerLevel level, RaidConfig config, RaidLayout.Layout layout,
                                    BlockPos deployment, List<ArenaWorld.Exit> exits, int squadSize, Random random,
                                    List<Encounter> result) {
        var sites = new ArrayList<RaidAmbushes.Site>();
        for (var building : layout.buildings()) {
            if (building.role() != RaidLayout.Role.SERVICE && building.role() != RaidLayout.Role.FREIGHT
                    && building.role() != RaidLayout.Role.BONDED) continue;
            sites.add(new RaidAmbushes.Site(building.bounds(), building.front(), building.y(), building.role()));
        }
        if (sites.isEmpty()) return;
        var terrain = layout.terrain();
        var occupied = result.stream().map(Encounter::pos).toList();
        var planned = RaidAmbushes.plan(sites, deployment, exits, occupied, ArenaWorld.EDGE, squadSize, random,
                pos -> pos.getY() > RaidTerrain.WATER
                        && terrain.walkingFloor(pos.getX(), pos.getZ()) == pos.getY() - 1
                        && isWalkable(level, pos),
                (x, z, floor) -> new BlockPos(x, terrain.walkingFloor(x, z) + 1, z),
                pos -> !terrain.bridge(pos.getX(), pos.getZ())
                        && terrain.walkingFloor(pos.getX(), pos.getZ()) > RaidTerrain.WATER);
        int squad = 0;
        for (var ambush : planned) {
            int group = RaidAmbushes.GROUP_BASE + squad++;
            for (int member = 0; member < ambush.hidden().size(); member++) {
                var pos = ambush.hidden().get(member);
                var kind = member == 0 ? RaidConfig.Threat.PATROL : RaidConfig.Threat.LOOKOUT;
                var profile = profile(config, true, ambush.role(), kind);
                result.add(new Encounter(profile, faction(ambush.role()), pos, List.of(pos),
                        ambush.area().minX(), ambush.area().maxX(), group, deployment, Duty.CINDER_AMBUSH,
                        null, ambush.area(), null, null, false,
                        new Ambush(ambush.triggerArea(), List.of(ambush.sortie().get(member)), ambush.area(), ambush.floor())));
            }
        }
    }

    private static RaidConfig.Threat roadThreat(boolean cinder, RaidLayout.Role role, RaidLayout.RoadKind road,
                                               boolean paired, Random random) {
        if (role == RaidLayout.Role.SERVICE) {
            return cinder && road != RaidLayout.RoadKind.TRAIL && road != RaidLayout.RoadKind.TRACK
                    && random.nextInt(3) != 0 ? RaidConfig.Threat.PATROL : RaidConfig.Threat.LOOKOUT;
        }
        return !paired && role == RaidLayout.Role.FREIGHT && random.nextInt(3) == 0
                ? RaidConfig.Threat.LOOKOUT : RaidConfig.Threat.PATROL;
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
        groups.add(new Group(candidates, route, post.building.y() + 1,
                new Garrison(post.building.bounds(), post.building.y()), post.building.door()));
    }

    private static boolean cinderWestBuilding(ServerLevel level, RaidConfig config, RaidTerrain terrain, Post post,
                                              BlockPos start, List<ArenaWorld.Exit> exits, Random random, int group, int count,
                                              List<BlockPos> occupied, List<Encounter> result) {
        var building = post.building;
        var bounds = building.bounds();
        var positions = ground(level, bounds.expand(4), terrain, start, exits);
        if (positions.isEmpty()) return false;
        Collections.shuffle(positions, random);
        var markedRoute = post.route.stream().filter(pos -> allowed(pos, start, exits) && isWalkable(level, pos)).toList();
        var candidates = Stream.concat(markedRoute.stream(), positions.stream()).distinct().toList();
        var inside = candidates.stream()
                .filter(pos -> bounds.contains(pos.getX(), pos.getZ()) && !level.canSeeSky(pos)).toList();
        var outside = candidates.stream()
                .filter(pos -> !bounds.contains(pos.getX(), pos.getZ()) || level.canSeeSky(pos)).toList();
        var pistol = profile(config, true, building.role(), RaidConfig.Threat.LOOKOUT);
        var patrol = profile(config, true, building.role(), RaidConfig.Threat.PATROL);
        var closeGuard = config.rules().loadout(RaidConfig.Loadout.CINDER_INDOOR, patrol);
        var roster = List.of(closeGuard, patrol, pistol, pistol);
        var preferred = List.of(inside, outside, candidates, candidates);
        var garrison = new Garrison(bounds, building.y());
        var defenders = new ArrayList<Encounter>(count);
        for (int slot = 0; slot < count; slot++) {
            var points = preferred.get(slot);
            var position = Stream.concat(points.stream(), candidates.stream())
                    .filter(pos -> occupied.stream().noneMatch(other -> other.distSqr(pos) < 3 * 3))
                    .filter(pos -> defenders.stream().noneMatch(other -> other.pos().distSqr(pos) < 3 * 3))
                    .findFirst().orElse(null);
            if (position == null) return false;
            var route = new ArrayList<>(markedRoute.stream().filter(points::contains).toList());
            if (!route.contains(position)) route.add(position);
            defenders.add(new Encounter(roster.get(slot), faction(building.role()), position, List.copyOf(route),
                    minX(building.role()), maxX(building.role()), group, start, Duty.REGULAR, null, null, null, garrison));
        }
        result.addAll(defenders);
        defenders.stream().map(Encounter::pos).forEach(occupied::add);
        return true;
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
        groups.add(new Group(positions, List.copyOf(waypoints), parcel.y() + 1, null, parcel.gate()));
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
        return allowed(point, start, exits, RaidLayout.START_BUFFER);
    }

    static boolean allowed(BlockPos point, BlockPos start, List<ArenaWorld.Exit> exits, int startBuffer) {
        if (horizontalDistanceSquared(point, start) < startBuffer * startBuffer) return false;
        var position = Vec3.atBottomCenterOf(point);
        return exits.stream().noneMatch(exit -> exit.zone().inflate(12, 4, 12).contains(position));
    }

    static int horizontalDistanceSquared(BlockPos a, BlockPos b) {
        int dx = a.getX() - b.getX();
        int dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    static Vec3 westExit(List<ArenaWorld.Exit> exits) {
        return exits.stream().min(Comparator.comparingDouble(exit -> exit.zone().minX)).orElseThrow().zone().getCenter();
    }

    static boolean onWestApproach(RaidLayout.Point entrance, BlockPos spawn, Vec3 exit) {
        var start = new Vec3(spawn.getX() + 0.5, 0, spawn.getZ() + 0.5);
        var path = new Vec3(exit.x, 0, exit.z).subtract(start);
        var offset = new Vec3(entrance.x(), 0, entrance.z()).subtract(start);
        double projection = Math.clamp(offset.dot(path) / path.lengthSqr(), 0, 1);
        return offset.distanceToSqr(path.scale(projection)) < 64 * 64;
    }

    private static void allocate(ServerLevel level, RaidConfig config, boolean cinder, RaidLayout.Role role,
                                 List<Group> groups, int quota, List<BlockPos> occupied, BlockPos start, List<Encounter> result) {
        var faction = faction(role);
        int[] next = new int[groups.size()];
        int placed = 0;
        boolean progress = true;
        var unassignedSupport = !cinder && role == RaidLayout.Role.HIGH
                ? config.rules().loadouts().get(RaidConfig.Loadout.YARD_SUPPORT) : null;
        for (int rank = 0; progress && placed < quota; rank++) {
            progress = false;
            for (int group = 0; group < groups.size() && placed < quota; group++) {
                var site = groups.get(group);
                while (next[group] < site.positions.size()) {
                    BlockPos pos = site.positions.get(next[group]++);
                    if (occupied.stream().anyMatch(other -> other.distSqr(pos) < 3 * 3)) continue;
                    boolean elevated = pos.getY() > site.floor + 2;
                    var kind = threat(role, elevated, rank, group);
                    var enemy = profile(config, cinder, role, kind);
                    if (rank == 0 && !elevated && site.garrison != null && !level.canSeeSky(pos)) {
                        if (role == RaidLayout.Role.SERVICE && group % 3 == 0) {
                            enemy = config.rules().loadout(RaidConfig.Loadout.INDOOR_SCAVENGER, enemy);
                        } else if (role == RaidLayout.Role.FREIGHT && kind == RaidConfig.Threat.PATROL) {
                            var loadout = cinder ? RaidConfig.Loadout.CINDER_INDOOR : RaidConfig.Loadout.YARD_INDOOR;
                            enemy = config.rules().loadout(loadout, enemy);
                        }
                    }
                    boolean armorySupport = unassignedSupport != null && kind == RaidConfig.Threat.WARDEN;
                    if (armorySupport) {
                        enemy = unassignedSupport;
                        unassignedSupport = null;
                    }
                    var route = elevated ? Direction.Plane.HORIZONTAL.stream().map(direction -> pos.relative(direction, 2)).toList()
                            : site.route.stream().filter(point -> Math.abs(pos.getY() - point.getY()) <= 7).toList();
                    var waypoints = new ArrayList<>(route);
                    if (!waypoints.contains(pos)) waypoints.add(pos);
                    result.add(new Encounter(enemy, faction, pos, List.copyOf(waypoints),
                            minX(role), maxX(role),
                            role.ordinal() * RaidLayout.EDGE + group, start, Duty.REGULAR, null, null, null, site.garrison,
                            armorySupport));
                    occupied.add(pos);
                    placed++;
                    progress = true;
                    break;
                }
            }
        }
        if (placed < quota) Craftov.LOG.warn("Planned {} of {} requested {} enemies", placed, quota, role);
    }

    private static int minX(RaidLayout.Role role) {
        return role == RaidLayout.Role.SERVICE ? 0
                : role == RaidLayout.Role.FREIGHT ? RaidLayout.FREIGHT_START : RaidLayout.BONDED_START;
    }

    private static int maxX(RaidLayout.Role role) {
        return role == RaidLayout.Role.SERVICE ? RaidLayout.FREIGHT_START
                : role == RaidLayout.Role.FREIGHT ? RaidLayout.BONDED_START : ArenaWorld.EDGE;
    }

    private static RaidConfig.Enemy profile(RaidConfig config, boolean cinder, RaidLayout.Role role, RaidConfig.Threat kind) {
        var common = config.rules().enemies().get(kind);
        if (!cinder) return common;
        return switch (kind) {
            case LOOKOUT -> config.rules().loadout(RaidConfig.Loadout.PISTOL_SENTRY, common);
            case PATROL -> config.rules().loadout(RaidConfig.Loadout.OUTDOOR_PATROL,
                    role == RaidLayout.Role.FREIGHT ? config.cinderEnemies().get(RaidConfig.CinderEnemy.PATROL) : common);
            case WARDEN -> config.rules().loadout(RaidConfig.Loadout.CINDER_WARDEN, common);
            case MARKSMAN -> config.rules().loadout(RaidConfig.Loadout.CINDER_MARKSMAN, common);
        };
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

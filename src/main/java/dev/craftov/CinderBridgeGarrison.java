package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.phys.Vec3;

import static dev.craftov.RaidEncounters.Duty;

final class CinderBridgeGarrison {
    private enum Role { LIGHT, RIFLE, CLOSE, HEAVY }

    private static final List<List<Role>> OUTER = List.of(List.of(Role.LIGHT), List.of(Role.HEAVY, Role.CLOSE), List.of(),
            List.of(Role.RIFLE, Role.LIGHT), List.of(Role.HEAVY, Role.LIGHT), List.of(Role.RIFLE));
    private static final List<List<Role>> INNER = List.of(List.of(Role.RIFLE, Role.LIGHT), List.of(Role.HEAVY, Role.CLOSE),
            List.of(Role.LIGHT), List.of(Role.HEAVY, Role.RIFLE, Role.CLOSE), List.of(Role.HEAVY, Role.LIGHT));

    record Post(CinderBridge bridge, int room, BlockPos westWatch, BlockPos eastWatch, boolean responder) {
        BlockPos watchToward(int otherRoom) { return otherRoom < room ? westWatch : eastWatch; }
    }

    static void place(ServerLevel level, RaidConfig config, RaidLayout.Layout layout, CinderBridge bridge,
                      BlockPos start, List<ArenaWorld.Exit> exits, Random random,
                      List<RaidEncounters.Encounter> encounters, boolean support, boolean alarm) {
        boolean deep = bridge.deep(layout);
        int z = bridge.crossing().west().z();
        var faction = deep ? YardGunner.Faction.SECURITY : YardGunner.Faction.FREIGHT_CREW;
        var rooms = new ArrayList<>(deep ? INNER : OUTER);
        var partitions = bridge.partitions();
        if (partitions.size() != rooms.size() + 1) {
            throw new IllegalStateException("Unexpected fortress room count at " + bridge.bounds());
        }
        Collections.shuffle(rooms.subList(1, rooms.size() - 1), random);
        if (random.nextBoolean()) Collections.reverse(rooms);
        rooms.addFirst(List.of(Role.LIGHT));
        rooms.addLast(List.of(Role.LIGHT));
        int alarmRoom = alarm ? (random.nextBoolean() ? 0 : rooms.size() - 1) : -1;
        for (int room = 0; room < rooms.size(); room++) {
            var roles = rooms.get(room);
            if (roles.isEmpty()) continue;
            var west = room == 0 ? null : partitions.get(room - 1);
            var east = room == partitions.size() ? null : partitions.get(room);
            int minX = west == null ? bridge.crossing().west().x() : west.x() + 1;
            int maxX = east == null ? bridge.crossing().east().x() + 1 : east.x();
            var area = new RaidLayout.Rect(minX, z - 6, maxX, z + 7);
            BlockPos bell = null;
            if (room == alarmRoom) {
                int x = room == 0 ? minX + 13 : maxX - 14;
                bell = ArenaWorld.deckPosition(layout, x, z + (random.nextBoolean() ? -5 : 5));
                if (!RaidEncounters.isWalkable(level, bell)) {
                    throw new IllegalStateException("Blocked fortress alarm bell at " + bell);
                }
            }

            var spots = new ArrayList<BlockPos>();
            int middle = (minX + maxX) / 2;
            for (int x = middle - 3; x <= middle + 3; x++) {
                for (int side : new int[] {-4, -3, 3, 4}) {
                    var pos = ArenaWorld.deckPosition(layout, x, z + side);
                    if (bell != null && (pos.distSqr(bell) < 16 || pos.distSqr(bell) > 196)) continue;
                    if (RaidEncounters.allowed(pos, start, exits) && RaidEncounters.isWalkable(level, pos)) spots.add(pos);
                }
            }
            Collections.shuffle(spots, random);
            int responder = roles.indexOf(Role.LIGHT);
            if (responder < 0) responder = roles.indexOf(Role.CLOSE);
            if (responder < 0) responder = 0;
            for (int slot = 0; slot < roles.size(); slot++) {
                var role = roles.get(slot);
                spots.removeIf(pos -> encounters.stream().anyMatch(enemy -> enemy.pos().distSqr(pos) < 9));
                if (spots.isEmpty()) throw new IllegalStateException("Missing fortress guard post in " + area);
                var spawn = spots.removeLast();
                var route = new ArrayList<BlockPos>();
                route.add(spawn);
                if (bell == null) {
                    for (int dx : new int[] {-3, 3}) {
                        var step = ArenaWorld.deckPosition(layout, spawn.getX() + dx, spawn.getZ());
                        if (area.contains(step.getX(), step.getZ()) && RaidEncounters.isWalkable(level, step)) route.add(step);
                    }
                }
                int lane = slot == 0 ? -1 : slot == 1 ? 1 : 0;
                var post = new Post(bridge, room, watch(layout, z, west, 1, lane), watch(layout, z, east, -1, lane),
                        bell == null && slot == responder);
                var duty = bell != null ? Duty.BELL_SENTRY : role == Role.HEAVY ? Duty.BRIDGE_GUARD : Duty.REGULAR;
                var profile = profile(config, role, support && roles.size() == 3, bell != null);
                int group = -1000 - z * 10 - room;
                encounters.add(new RaidEncounters.Encounter(profile, faction, spawn, List.copyOf(route),
                        0, ArenaWorld.EDGE, group, start, duty, bell, area, post));
            }
            if (bell != null) level.setBlock(bell, Blocks.BELL.defaultBlockState()
                    .setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR), Block.UPDATE_CLIENTS);
        }
    }

    private static RaidConfig.Enemy profile(RaidConfig config, Role role, boolean support, boolean bell) {
        if (bell) return config.cinderEnemies().get(RaidConfig.CinderEnemy.BELL_SENTRY);
        var rules = config.rules();
        var patrol = config.cinderEnemies().get(RaidConfig.CinderEnemy.PATROL);
        return switch (role) {
            case LIGHT -> rules.loadout(RaidConfig.Loadout.OUTDOOR_PATROL, patrol);
            case RIFLE -> rules.loadout(RaidConfig.Loadout.CINDER_ROAD, patrol).withStyle(RaidConfig.WeaponStyle.SEMI_RIFLE);
            case CLOSE -> rules.loadout(RaidConfig.Loadout.CINDER_INDOOR, patrol).withStyle(RaidConfig.WeaponStyle.SHOTGUN);
            case HEAVY -> {
                var guard = config.cinderEnemies().get(RaidConfig.CinderEnemy.BRIDGE_GUARD);
                yield support ? rules.loadout(RaidConfig.Loadout.CINDER_SUPPORT, guard) : guard;
            }
        };
    }

    private static BlockPos watch(RaidLayout.Layout layout, int z, CinderBridge.Partition wall, int side, int lane) {
        if (wall == null) return null;
        int offset = wall.opening() + lane;
        // The outermost lane can meet a tower buttress or wall furnishings.
        if (Math.abs(offset) > 5) offset = 3 * Integer.signum(offset);
        return ArenaWorld.deckPosition(layout, wall.x() + side, z + offset);
    }

    static void hearShot(RaidLayout.Layout layout, BlockPos source, Vec3 shot, List<YardGunner> listeners) {
        YardGunner responder = null;
        int contactRoom = -1;
        for (var guard : listeners) {
            var post = guard.fortressPost();
            if (post == null) continue;
            int room = roomAt(layout, post.bridge(), source);
            if (room < 0) continue;
            if (room == post.room()) guard.hearShot(shot);
            if (post.responder() && Math.abs(room - post.room()) == 1
                    && (responder == null || post.room() < responder.fortressPost().room())) {
                responder = guard;
                contactRoom = room;
            }
        }
        if (responder != null) responder.watchFortressDoor(contactRoom);
    }

    static Vec3 noiseDestination(RaidLayout.Layout layout, Post post, Vec3 point) {
        int room = roomAt(layout, post.bridge(), BlockPos.containing(point));
        if (room == post.room()) return point;
        if (room < 0 || !post.responder() || Math.abs(room - post.room()) != 1) return null;
        var watch = post.watchToward(room);
        return watch == null ? null : Vec3.atBottomCenterOf(watch);
    }

    private static int roomAt(RaidLayout.Layout layout, CinderBridge bridge, BlockPos pos) {
        int x = pos.getX();
        int z = pos.getZ();
        if (!bridge.bounds().contains(x, z)) return -1;
        int height = pos.getY() - layout.walkingFloor(x, z);
        if (height < 1 || height > 4) return -1;
        int room = 0;
        for (var partition : bridge.partitions()) {
            if (x < partition.x()) break;
            room++;
        }
        return room;
    }

    private CinderBridgeGarrison() {}
}

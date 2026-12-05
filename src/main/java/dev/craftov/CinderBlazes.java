package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.phys.Vec3;

import static dev.craftov.RaidLayout.*;

final class CinderBlazes {
    private static final String RAID_BLAZE = "craftov_raid_blaze";
    private static final int ACTIVATION_RANGE = 72;
    private static final int GROUP_SPACING = 88;

    record Group(BlockPos anchor, int size) {}

    private final RaidTerrain terrain;
    private final List<Group> pending;

    CinderBlazes(ServerLevel level, Layout layout, long seed) {
        terrain = layout.terrain();
        pending = new ArrayList<>(plan(layout, seed, pos -> RaidEncounters.isWalkable(level, pos)));
    }

    static List<Group> plan(Layout layout, long seed, Predicate<BlockPos> clear) {
        var random = new Random(seed ^ 0x4c6076ef13a9a8dbL);
        int count = random.nextInt(6, 9);
        int west = count == 6 ? 1 : 2;
        int middle = count - west - 3;
        var groups = new ArrayList<Group>(count);
        var candidates = new EnumMap<Role, List<BlockPos>>(Role.class);
        var reserved = new ArrayList<Rect>();
        reserved.add(layout.high().bounds().expand(48));
        layout.exits().forEach(exit -> reserved.add(exit.bounds().expand(48)));
        layout.crossings().forEach(bridge -> reserved.add(Rect.between(bridge.west(), bridge.east()).expand(42)));

        var roadside = new LinkedHashSet<Point>();
        for (var road : layout.roads()) {
            if (road.kind().bridge()) continue;
            for (int i = 0; i < road.points().size(); i += 12) {
                var point = road.points().get(i);
                for (var facing : Facing.values()) roadside.add(point.step(facing, 20));
            }
        }
        var terrain = layout.terrain();
        var start = layout.spawn();
        for (var point : roadside) {
            int x = point.x();
            int z = point.z();
            if (x < 12 || x >= EDGE - 12 || z < 12 || z >= EDGE - 12
                    || point.distanceSquared(start) < START_BUFFER * START_BUFFER
                    || reserved.stream().anyMatch(bounds -> bounds.contains(x, z))
                    || !dryGround(terrain, x, z)) continue;
            candidates.computeIfAbsent(district(x), unused -> new ArrayList<>())
                    .add(new BlockPos(x, terrain.ground(x, z) + 1, z));
        }

        var banks = List.of(Role.SERVICE, Role.FREIGHT, Role.BONDED);
        int[] quotas = {west, middle, 3};
        for (int bank = 0; bank < banks.size(); bank++) {
            var points = candidates.getOrDefault(banks.get(bank), new ArrayList<>());
            Collections.shuffle(points, random);
            var anchors = points.iterator();
            for (int group = 0; group < quotas[bank]; group++) {
                int size = random.nextInt(2, 5);
                while (anchors.hasNext()) {
                    var anchor = anchors.next();
                    if (groups.stream().anyMatch(other -> RaidEncounters.horizontalDistanceSquared(other.anchor(), anchor)
                            < GROUP_SPACING * GROUP_SPACING)) continue;
                    var candidate = new Group(anchor, size);
                    if (positions(terrain, candidate, clear).size() < size) continue;
                    groups.add(candidate);
                    break;
                }
            }
        }
        return List.copyOf(groups);
    }

    private static boolean dryGround(RaidTerrain terrain, int x, int z) {
        return terrain.ground(x, z) > RaidTerrain.WATER && !terrain.lava(x, z)
                && !terrain.road(x, z) && !terrain.yard(x, z);
    }

    private static List<BlockPos> positions(RaidTerrain terrain, Group group, Predicate<BlockPos> clear) {
        var positions = new ArrayList<BlockPos>(group.size());
        for (var offset : BlockPos.withinManhattan(group.anchor(), 5, 0, 5)) {
            int x = offset.getX();
            int z = offset.getZ();
            if (!dryGround(terrain, x, z)) continue;
            var pos = new BlockPos(x, terrain.ground(x, z) + 1, z);
            if (positions.stream().anyMatch(other -> RaidEncounters.horizontalDistanceSquared(other, pos) < 4)
                    || !clear.test(pos)) continue;
            positions.add(pos);
            if (positions.size() == group.size()) break;
        }
        return positions;
    }

    void activate(ServerLevel level, List<ServerPlayer> active) {
        var groups = pending.iterator();
        while (groups.hasNext()) {
            var group = groups.next();
            var center = Vec3.atBottomCenterOf(group.anchor());
            if (active.stream().noneMatch(player -> player.distanceToSqr(center) < ACTIVATION_RANGE * ACTIVATION_RANGE)
                    || !level.isPositionEntityTicking(group.anchor())) continue;
            var positions = positions(terrain, group, pos -> level.isPositionEntityTicking(pos)
                    && RaidEncounters.isWalkable(level, pos));
            if (positions.size() == group.size() && spawn(level, positions)) groups.remove();
        }
    }

    private static boolean spawn(ServerLevel level, List<BlockPos> positions) {
        var spawned = new ArrayList<Blaze>(positions.size());
        for (var pos : positions) {
            var blaze = EntityType.BLAZE.create(level);
            if (blaze != null) {
                blaze.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
                blaze.setPersistenceRequired();
                blaze.getPersistentData().putBoolean(RAID_BLAZE, true);
                if (level.noCollision(blaze) && level.addFreshEntity(blaze)) {
                    spawned.add(blaze);
                    continue;
                }
            }
            spawned.forEach(Entity::discard);
            return false;
        }
        return true;
    }

    static boolean isRaidBlaze(Entity entity) {
        return entity instanceof Blaze && entity.getPersistentData().getBoolean(RAID_BLAZE);
    }
}

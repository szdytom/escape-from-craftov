package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

final class RaidAmbushes {
    static final int MIN_SPAWN_DISTANCE = 28;
    static final int TRIGGER_MARGIN = 30;
    static final int MIN_HIDDEN_DISTANCE = 24;
    static final int MAX_HIDDEN_DISTANCE = 48;
    static final int SAFE_BUFFER = RaidLayout.START_BUFFER;
    static final int GROUP_BASE = 4_000_000;
    private static final double SIDE_REAR_DOT = 0.25;
    private static final int MEMBER_SPACING = 6;

    record Site(RaidLayout.Rect bounds, RaidLayout.Facing front, int floor, RaidLayout.Role role) {}
    record Squad(RaidLayout.Rect bounds, int floor, RaidLayout.Role role, BlockPos anchor,
                 List<BlockPos> hidden, List<BlockPos> sortie, RaidLayout.Rect triggerArea, RaidLayout.Rect area) {}

    @FunctionalInterface
    interface Surface {
        BlockPos at(int x, int z, int floor);
    }

    static int maxSquads(int squadSize) {
        return switch (squadSize) {
            case 1 -> 1;
            case 2 -> 2;
            case 3, 4 -> 3;
            case 5 -> 3;
            case 6 -> 4;
            default -> throw new IllegalArgumentException("Invalid raid squad size: " + squadSize);
        };
    }

    static int members(int squadSize) {
        return switch (squadSize) {
            case 1, 2 -> 2;
            case 3, 4, 5 -> 3;
            case 6 -> 4;
            default -> throw new IllegalArgumentException("Invalid raid squad size: " + squadSize);
        };
    }

    static List<Squad> plan(List<Site> sites, BlockPos spawn, List<ArenaWorld.Exit> exits,
                            List<BlockPos> occupied, int edge, int squadSize, Random random,
                            Predicate<BlockPos> walkable, Surface surface, Predicate<BlockPos> safeArea) {
        var shuffled = new ArrayList<>(sites);
        Collections.shuffle(shuffled, random);
        int limit = maxSquads(squadSize);
        int members = members(squadSize);
        var result = new ArrayList<Squad>();
        var used = new ArrayList<>(occupied);
        for (var site : shuffled) {
            if (result.size() >= limit) break;
            var forbidden = new ArrayList<RaidLayout.Rect>();
            for (var other : sites) forbidden.add(other.bounds().expand(4));
            var squad = build(site, forbidden, spawn, exits, used, edge, members, random, walkable, surface, safeArea);
            if (squad == null) continue;
            result.add(squad);
            used.addAll(squad.hidden());
            used.addAll(squad.sortie());
        }
        return List.copyOf(result);
    }

    private static Squad build(Site site, List<RaidLayout.Rect> forbiddenBuildings, BlockPos spawn,
                               List<ArenaWorld.Exit> exits, List<BlockPos> occupied, int edge, int members,
                               Random random, Predicate<BlockPos> walkable, Surface surface,
                               Predicate<BlockPos> safeArea) {
        var bounds = site.bounds();
        double centerX = (bounds.minX() + bounds.maxX() - 1) * 0.5;
        double centerZ = (bounds.minZ() + bounds.maxZ() - 1) * 0.5;
        double half = Math.max(bounds.maxX() - bounds.minX(), bounds.maxZ() - bounds.minZ()) * 0.5;
        double frontAngle = Math.atan2(site.front().dz, site.front().dx);
        var hidden = new ArrayList<BlockPos>();
        var sortie = new ArrayList<BlockPos>();
        for (int member = 0; member < members; member++) {
            BlockPos hiddenPos = null;
            double hiddenAngle = 0;
            for (int attempt = 0; attempt < 48; attempt++) {
                double relative = Math.PI * 0.5 + random.nextDouble() * Math.PI;
                double angle = frontAngle + relative;
                if (Math.cos(angle) * site.front().dx + Math.sin(angle) * site.front().dz > SIDE_REAR_DOT) continue;
                int distance = MIN_HIDDEN_DISTANCE + 8 + random.nextInt(MAX_HIDDEN_DISTANCE - MIN_HIDDEN_DISTANCE - 7);
                int x = (int) Math.round(centerX + Math.cos(angle) * (half + distance));
                int z = (int) Math.round(centerZ + Math.sin(angle) * (half + distance));
                if (x < 8 || z < 8 || x >= edge - 8 || z >= edge - 8) continue;
                var pos = surface.at(x, z, site.floor());
                if (!valid(pos, bounds.expand(6), forbiddenBuildings, spawn, exits, safeArea, walkable)) continue;
                double distanceToBounds = distanceToBounds(x, z, bounds);
                if (distanceToBounds < MIN_HIDDEN_DISTANCE || distanceToBounds > MAX_HIDDEN_DISTANCE) continue;
                if (occupied.stream().anyMatch(other -> RaidEncounters.horizontalDistanceSquared(pos, other)
                        < MEMBER_SPACING * MEMBER_SPACING)) continue;
                if (hidden.stream().anyMatch(other -> RaidEncounters.horizontalDistanceSquared(pos, other)
                        < MEMBER_SPACING * MEMBER_SPACING)) continue;
                hiddenPos = pos;
                hiddenAngle = Math.atan2(pos.getZ() + 0.5 - centerZ, pos.getX() + 0.5 - centerX);
                break;
            }
            if (hiddenPos == null) return null;
            BlockPos sortiePos = null;
            for (int attempt = 0; attempt < 36; attempt++) {
                double jitter = (random.nextDouble() - 0.5) * Math.toRadians(40);
                double angle = hiddenAngle + jitter;
                int distance = 7 + random.nextInt(9);
                int x = (int) Math.round(centerX + Math.cos(angle) * (half + distance));
                int z = (int) Math.round(centerZ + Math.sin(angle) * (half + distance));
                if (x < 8 || z < 8 || x >= edge - 8 || z >= edge - 8) continue;
                var pos = surface.at(x, z, site.floor());
                if (!valid(pos, bounds.expand(4), forbiddenBuildings, spawn, exits, safeArea, walkable)) continue;
                double distanceToBounds = distanceToBounds(x, z, bounds);
                if (distanceToBounds < 5 || distanceToBounds > 20) continue;
                if (hidden.stream().anyMatch(other -> RaidEncounters.horizontalDistanceSquared(pos, other) < 3 * 3)) continue;
                if (sortie.stream().anyMatch(other -> RaidEncounters.horizontalDistanceSquared(pos, other)
                        < MEMBER_SPACING * MEMBER_SPACING)) continue;
                if (occupied.stream().anyMatch(other -> RaidEncounters.horizontalDistanceSquared(pos, other) < 4 * 4)) continue;
                sortiePos = pos;
                break;
            }
            if (sortiePos == null) return null;
            hidden.add(hiddenPos);
            sortie.add(sortiePos);
        }
        var triggerArea = bounds.expand(TRIGGER_MARGIN);
        int minX = bounds.minX(), minZ = bounds.minZ(), maxX = bounds.maxX(), maxZ = bounds.maxZ();
        for (var pos : hidden) {
            minX = Math.min(minX, pos.getX()); minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX() + 1); maxZ = Math.max(maxZ, pos.getZ() + 1);
        }
        for (var pos : sortie) {
            minX = Math.min(minX, pos.getX()); minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX() + 1); maxZ = Math.max(maxZ, pos.getZ() + 1);
        }
        var area = new RaidLayout.Rect(minX - 10, minZ - 10, maxX + 10, maxZ + 10);
        return new Squad(bounds, site.floor(), site.role(), hidden.getFirst(), List.copyOf(hidden),
                List.copyOf(sortie), triggerArea, area);
    }

    private static boolean valid(BlockPos pos, RaidLayout.Rect forbidden, List<RaidLayout.Rect> buildings,
                                 BlockPos spawn, List<ArenaWorld.Exit> exits, Predicate<BlockPos> safeArea,
                                 Predicate<BlockPos> walkable) {
        if (forbidden.contains(pos.getX(), pos.getZ())) return false;
        if (buildings.stream().anyMatch(rect -> rect.contains(pos.getX(), pos.getZ()))) return false;
        if (!walkable.test(pos)) return false;
        if (!safe(pos, spawn, exits, safeArea)) return false;
        return true;
    }

    static boolean safe(BlockPos pos, BlockPos spawn, List<ArenaWorld.Exit> exits,
                        Predicate<BlockPos> safeArea) {
        if (RaidEncounters.horizontalDistanceSquared(pos, spawn) < SAFE_BUFFER * SAFE_BUFFER) return false;
        var center = Vec3.atBottomCenterOf(pos);
        for (var exit : exits) {
            if (exit.zone().inflate(32, 24, 32).contains(center)) return false;
        }
        return safeArea.test(pos);
    }

    static boolean inSafeZone(BlockPos pos, BlockPos spawn, List<ArenaWorld.Exit> exits) {
        return RaidEncounters.horizontalDistanceSquared(pos, spawn) < SAFE_BUFFER * SAFE_BUFFER
                || exits.stream().anyMatch(exit -> exit.zone().inflate(32, 24, 32).contains(Vec3.atBottomCenterOf(pos)));
    }

    private static double distanceToBounds(int x, int z, RaidLayout.Rect bounds) {
        int dx = x < bounds.minX() ? bounds.minX() - x : x >= bounds.maxX() ? x - (bounds.maxX() - 1) : 0;
        int dz = z < bounds.minZ() ? bounds.minZ() - z : z >= bounds.maxZ() ? z - (bounds.maxZ() - 1) : 0;
        return Math.hypot(dx, dz);
    }

    static boolean spawnAllowed(BlockPos pos, List<Vec3> players) {
        var center = Vec3.atBottomCenterOf(pos);
        double minimum = MIN_SPAWN_DISTANCE * MIN_SPAWN_DISTANCE;
        return players.stream().allMatch(player -> player.distanceToSqr(center) >= minimum);
    }

    static boolean trigger(RaidAmbushes.Squad ambush, Vec3 player) {
        return trigger(ambush.triggerArea(), ambush.floor(), player);
    }

    static boolean trigger(RaidLayout.Rect area, int floor, Vec3 player) {
        if (player == null) return false;
        if (!area.contains((int) Math.floor(player.x), (int) Math.floor(player.z))) return false;
        return Math.abs(player.y - floor) <= 16;
    }

    private RaidAmbushes() {}
}

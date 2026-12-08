package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

final class RaidTraps {
    private static final int MIN_SPACING = 24;

    static Set<BlockPos> place(ServerLevel level, RaidLayout.Layout layout, long seed,
                               List<RaidEncounters.Encounter> encounters) {
        var terrain = layout.terrain();
        var protectedAreas = new ArrayList<RaidLayout.Rect>();
        for (var building : layout.buildings()) {
            int margin = switch (building.role()) {
                case START -> 32;
                case EXIT -> 16;
                default -> 8;
            };
            protectedAreas.add(building.bounds().expand(margin));
        }
        for (var parcel : layout.parcels()) protectedAreas.add(parcel.bounds().expand(5));
        var camp = layout.traderCamp();
        if (camp != null) {
            protectedAreas.add(camp.bounds().expand(5));
            protectedAreas.add(RaidLayout.Rect.between(camp.gate(), camp.roadConnection()).expand(2));
        }

        var candidates = new EnumMap<RaidLayout.Role, List<BlockPos>>(RaidLayout.Role.class);
        var roadPoints = layout.roads().stream().filter(road -> !road.kind().bridge())
                .flatMap(road -> road.points().stream()).distinct().toList();
        for (var point : roadPoints) {
            int x = point.x();
            int z = point.z();
            int y = terrain.walkingFloor(x, z);
            if (x < 8 || x >= RaidLayout.EDGE - 8 || z < 8 || z >= RaidLayout.EDGE - 8
                    || y <= RaidTerrain.WATER || terrain.bridge(x, z)
                    || protectedAreas.stream().anyMatch(area -> area.contains(x, z))) continue;
            candidates.computeIfAbsent(RaidLayout.district(x), role -> new ArrayList<>()).add(new BlockPos(x, y, z));
        }

        var random = new Random(seed ^ 0xC7A970FL);
        var traps = new HashSet<BlockPos>();
        var patrolWaypoints = encounters.stream().flatMap(encounter -> encounter.route().stream()).distinct().toList();
        for (var district : candidates.values()) {
            Collections.shuffle(district, random);
            int remaining = 3 + random.nextInt(2);
            for (var tnt : district) {
                if (placeIfClear(level, tnt, false, traps, encounters, patrolWaypoints) && --remaining == 0) break;
            }
        }
        return Set.copyOf(traps);
    }

    static Set<BlockPos> placeSnow(ServerLevel level, SnowLayout layout, List<RaidEncounters.Encounter> encounters) {
        var protectedAreas = new ArrayList<RaidLayout.Rect>();
        protectedAreas.add(layout.deployment.bounds().expand(32));
        protectedAreas.add(layout.labBounds.expand(8));
        for (var exit : layout.extractions) protectedAreas.add(exit.bounds().expand(16));
        for (var module : layout.outposts) protectedAreas.add(module.bounds().expand(8));
        for (var module : layout.service) protectedAreas.add(module.bounds().expand(8));
        for (var station : layout.stations) protectedAreas.add(station.headhouse().bounds().expand(8));
        for (var pit : layout.traps) protectedAreas.add(RaidLayout.Rect.between(pit, pit).expand(5));
        for (var work : layout.works) protectedAreas.add(RaidLayout.Rect.between(work.center(), work.center()).expand(7));

        var random = new Random(layout.seed ^ 0xC7A970FL);
        int roadCount = random.nextInt(15, 26);
        int snowfieldCount = random.nextInt(20, 41);
        var traps = new HashSet<BlockPos>();
        var patrolWaypoints = encounters.stream().flatMap(encounter -> encounter.route().stream()).distinct().toList();
        placeSnowGroup(level, layout, random, roadCount, true, protectedAreas, traps, encounters, patrolWaypoints);
        placeSnowGroup(level, layout, random, snowfieldCount, false, protectedAreas, traps, encounters, patrolWaypoints);
        return Set.copyOf(traps);
    }

    private static void placeSnowGroup(ServerLevel level, SnowLayout layout, Random random, int remaining, boolean onRoad,
                                       List<RaidLayout.Rect> protectedAreas, Set<BlockPos> traps,
                                       List<RaidEncounters.Encounter> encounters, List<BlockPos> patrolWaypoints) {
        for (int attempts = 0; remaining > 0 && attempts < 10000; attempts++) {
            int x = random.nextInt(8, SnowLayout.EDGE - 8);
            int z = random.nextInt(8, SnowLayout.EDGE - 8);
            if (layout.road(x, z) != onRoad || layout.pad(x, z) || layout.apron(x, z) != 0 || layout.wall(x, z) != 0
                    || protectedAreas.stream().anyMatch(area -> area.contains(x, z))) continue;
            if (!onRoad && !layout.clear(new RaidLayout.Point(x, z), 1)) continue;

            var tnt = new BlockPos(x, layout.ground(x, z), z);
            if (!onRoad && !isSnowClearing(level, tnt)) continue;
            if (placeIfClear(level, tnt, !onRoad, traps, encounters, patrolWaypoints)) remaining--;
        }
        if (remaining > 0) Craftov.LOG.warn("Could not place {} {} TNT traps in Frostfield for seed {}",
                remaining, onRoad ? "road" : "snowfield", layout.seed);
    }

    private static boolean isSnowClearing(ServerLevel level, BlockPos ground) {
        if (!level.getBlockState(ground).is(Blocks.SNOW_BLOCK)) return false;
        // Keep the TNT sides buried and the surrounding snow open to foot traffic.
        for (var direction : Direction.Plane.HORIZONTAL) {
            var neighbor = ground.relative(direction);
            var surface = level.getBlockState(neighbor.above());
            if (!level.getBlockState(neighbor).is(Blocks.SNOW_BLOCK)
                    || !(surface.isAir() || surface.is(Blocks.SNOW))
                    || !level.isEmptyBlock(neighbor.above(2))) return false;
        }
        return true;
    }

    private static boolean placeIfClear(ServerLevel level, BlockPos tnt, boolean replaceSnow, Set<BlockPos> traps,
                                        List<RaidEncounters.Encounter> encounters, List<BlockPos> patrolWaypoints) {
        if (traps.stream().anyMatch(other -> other.distSqr(tnt) < MIN_SPACING * MIN_SPACING)
                || encounters.stream().anyMatch(encounter -> encounter.pos().distSqr(tnt) < 8 * 8)
                || patrolWaypoints.stream().anyMatch(point -> RaidEncounters.horizontalDistanceSquared(point, tnt) < 4 * 4)) {
            return false;
        }
        var plate = tnt.above();
        var surface = level.getBlockState(plate);
        if (!level.getBlockState(tnt).isCollisionShapeFullBlock(level, tnt)
                || !(surface.isAir() || replaceSnow && surface.is(Blocks.SNOW)) || !level.isEmptyBlock(plate.above())
                || level.hasNeighborSignal(tnt)) return false;

        // Replace the surface block so the plate is at walking height.
        level.setBlock(tnt, Blocks.TNT.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(plate, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(), Block.UPDATE_ALL);
        traps.add(tnt);
        return true;
    }
}

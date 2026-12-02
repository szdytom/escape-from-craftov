package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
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
                if (traps.stream().anyMatch(other -> other.distSqr(tnt) < MIN_SPACING * MIN_SPACING)
                        || encounters.stream().anyMatch(encounter -> encounter.pos().distSqr(tnt) < 8 * 8)
                        || patrolWaypoints.stream().anyMatch(point -> RaidEncounters.horizontalDistanceSquared(point, tnt) < 4 * 4)) continue;
                var plate = tnt.above();
                var ground = level.getBlockState(tnt);
                if (!ground.isCollisionShapeFullBlock(level, tnt)
                        || !level.isEmptyBlock(plate) || !level.isEmptyBlock(plate.above())
                        || level.hasNeighborSignal(tnt)) continue;
                // Replace the surface block so the plate is at walking height.
                level.setBlock(tnt, Blocks.TNT.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(plate, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(), Block.UPDATE_ALL);
                traps.add(tnt);
                if (--remaining == 0) break;
            }
        }
        return Set.copyOf(traps);
    }
}

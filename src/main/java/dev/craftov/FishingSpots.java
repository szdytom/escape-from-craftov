package dev.craftov;

import java.util.List;
import net.minecraft.core.BlockPos;

import static dev.craftov.Operations.*;
import static dev.craftov.RaidLayout.*;

final class FishingSpots {
    private static final int RADIUS = 12;

    record Spot(String objective, Point shore, Point water, int bank, boolean document) {
        boolean contains(BlockPos pos) {
            return water.distanceSquared(new Point(pos.getX(), pos.getZ())) <= RADIUS * RADIUS;
        }

        boolean reached(BlockPos bobber, BlockPos player) {
            return contains(bobber) && (bank == 0 || (player.getX() - water.x()) * bank > 0);
        }
    }

    static List<Spot> plan(RaidDestination destination, Layout layout) {
        return switch (destination) {
            case YARD -> {
                var foot = bridge(layout, RoadKind.FOOTBRIDGE);
                var service = bridge(layout, RoadKind.SERVICE_BRIDGE);
                int footZ = foot.west().z();
                int serviceZ = service.west().z();
                yield List.of(
                        river(FISH_FOOT, layout.terrain(), footZ - 26, -1, false),
                        river(FISH_SPOOL, layout.terrain(), footZ - 26, 1, true),
                        river(FISH_SERVICE, layout.terrain(), serviceZ + 26, -1, false),
                        river(FISH_TACKLE, layout.terrain(), serviceZ + 26, 1, true));
            }
            case CINDER -> {
                int z = layout.crossings().getFirst().west().z();
                yield List.of(river(FISH_LAVA_UP, layout.terrain(), z - 26, -1, false),
                        river(FISH_LAVA_DOWN, layout.terrain(), z + 26, -1, false));
            }
            case SNOW -> {
                var snow = layout.snow();
                var shed = outpost(snow, SnowLayout.Model.FISHING_SHED);
                var rescue = outpost(snow, SnowLayout.Model.LAKE_RESCUE);
                yield List.of(ice(FISH_SHED, snow.fishingShedHole, shed.at(9, 14)),
                        ice(FISH_RESCUE, snow.lakeRescueHole, rescue.at(17, -9)));
            }
        };
    }

    static boolean westRiver(RaidTerrain terrain, BlockPos bobber, BlockPos player) {
        int z = bobber.getZ();
        int river = terrain.river(z);
        return Math.abs(bobber.getX() - river) <= 36 && player.getX() < river;
    }

    private static Crossing bridge(Layout layout, RoadKind kind) {
        return layout.crossings().stream().filter(crossing -> crossing.kind() == kind).findFirst().orElseThrow();
    }

    private static SnowLayout.Module outpost(SnowLayout snow, SnowLayout.Model model) {
        return snow.outposts.stream().filter(module -> module.model() == model).findFirst().orElseThrow();
    }

    private static Spot river(String id, RaidTerrain terrain, int z, int bank, boolean document) {
        int x = terrain.river(z);
        while (terrain.ground(x, z) < RaidTerrain.WATER) x += bank;
        return new Spot(id, new Point(x + 2 * bank, z), new Point(x - 5 * bank, z), bank, document);
    }

    private static Spot ice(String id, Point hole, Point approach) {
        int dx = approach.x() - hole.x();
        int dz = approach.z() - hole.z();
        double distance = Math.hypot(dx, dz);
        var shore = distance < 1 ? new Point(hole.x() - 6, hole.z())
                : new Point(hole.x() + (int) Math.round(dx * 6 / distance),
                        hole.z() + (int) Math.round(dz * 6 / distance));
        return new Spot(id, shore, hole, 0, false);
    }

    private FishingSpots() {}
}

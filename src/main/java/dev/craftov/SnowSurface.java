package dev.craftov;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import static dev.craftov.ArenaSurface.set;
import static dev.craftov.SnowLayout.*;

final class SnowSurface {
    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState SNOW = Blocks.SNOW_BLOCK.defaultBlockState();
    private static final BlockState SNOW_LAYER = Blocks.SNOW.defaultBlockState();
    private static final BlockState WALL = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState FLOORING = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState WOOD = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
    private static final BlockState TUNNEL_RIB = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState TUNNEL_LIGHT = Blocks.SEA_LANTERN.defaultBlockState();
    private static final BlockState LEAVES = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    private static final BlockState BIRCH_LEAVES = Blocks.BIRCH_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    private final SnowLayout layout;
    private final Map<Long, List<SnowLayout.Feature>> features = new HashMap<>();
    private final Map<Long, List<RaidLayout.Point>> traps = new HashMap<>();

    SnowSurface(SnowLayout layout) {
        this.layout = layout;
        for (var feature : layout.features) {
            int radius = feature.radius();
            for (int z = (feature.center().z() - radius) >> 4; z <= (feature.center().z() + radius) >> 4; z++) {
                for (int x = (feature.center().x() - radius) >> 4; x <= (feature.center().x() + radius) >> 4; x++) {
                    features.computeIfAbsent(ChunkPos.asLong(x, z), unused -> new ArrayList<>()).add(feature);
                }
            }
        }
        for (var trap : layout.traps) {
            for (int z = (trap.z() - 2) >> 4; z <= (trap.z() + 2) >> 4; z++) {
                for (int x = (trap.x() - 2) >> 4; x <= (trap.x() + 4) >> 4; x++) {
                    traps.computeIfAbsent(ChunkPos.asLong(x, z), unused -> new ArrayList<>()).add(trap);
                }
            }
        }
    }

    void biomes(LevelChunkSection section, Registry<Biome> biomes, ChunkPos chunk, int bottom) {
        var plains = biomes.getHolderOrThrow(Biomes.SNOWY_PLAINS);
        var slopes = biomes.getHolderOrThrow(Biomes.SNOWY_SLOPES);
        section.fillBiomesFromNoise((qx, qy, qz, sampler) -> {
            int x = QuartPos.toBlock(qx) + 2;
            int z = QuartPos.toBlock(qz) + 2;
            return inBounds(x, z) && layout.peak(x, z) ? slopes : plains;
        }, Climate.empty(), QuartPos.fromBlock(chunk.getMinBlockX()), QuartPos.fromBlock(bottom),
                QuartPos.fromBlock(chunk.getMinBlockZ()));
    }

    void column(LevelChunk chunk, int x, int z) {
        int top = layout.ground(x, z);
        boolean lake = layout.lake(x, z);
        int waterfront = layout.waterfront(x, z);
        boolean opening = lake && (waterfront == 2 || layout.lakeOpening(x, z));
        boolean road = layout.road(x, z);
        boolean peak = layout.peak(x, z);
        double grain = layout.grain(x, z);
        int ridge = layout.ridgeHeight(x, z);
        boolean rockyFace = ridge > 0 && grain < 0.70
                && (ridge > layout.ridgeHeight(x - 1, z) || ridge > layout.ridgeHeight(x, z + 1));
        set(chunk, x, BOTTOM, z, Blocks.BEDROCK.defaultBlockState());
        for (int y = BOTTOM + 1; y < top; y++) {
            BlockState material = lake && y >= top - 7 && (opening || y <= top - 2) ? Blocks.WATER.defaultBlockState()
                    : lake && y == top - 1 ? Blocks.PACKED_ICE.defaultBlockState() : STONE;
            if (waterfront == 1 && y >= LAKE_HEIGHT) material = Blocks.STONE_BRICKS.defaultBlockState();
            set(chunk, x, y, z, material);
        }
        BlockState crust = lake ? (grain < 0.11 ? Blocks.BLUE_ICE.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState())
                : road ? roadSurface(x, z, grain)
                : layout.apron(x, z) != 0 ? (layout.apron(x, z) == 2 ? Blocks.STONE_BRICKS
                        : grain < 0.18 ? Blocks.ANDESITE : Blocks.GRAVEL).defaultBlockState()
                : layout.pad(x, z) ? padSurface(x, z, grain)
                : rockyFace || peak && grain < 0.25 ? Blocks.ANDESITE.defaultBlockState() : SNOW;
        if (waterfront == 1) crust = Blocks.POLISHED_ANDESITE.defaultBlockState();
        if (waterfront == 3) crust = Blocks.PACKED_ICE.defaultBlockState();
        set(chunk, x, top, z, opening ? Blocks.WATER.defaultBlockState() : crust);
        if (opening && (waterfront == 2 && x % 3 == 0 && z % 3 == 0
                || layout.lakeOpenings.contains(new RaidLayout.Point(x, z)))) {
            // A submerged light source keeps the small opening from freezing over during snowfall.
            set(chunk, x, top - 1, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.WATERLOGGED, true));
        }
        if (road && layout.mainRoad(x, z) && stripe(x, z)) set(chunk, x, top, z, Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState());
        if (waterfront == 0 && !road && !layout.pad(x, z) && layout.apron(x, z) == 0 && !opening
                && (!lake || grain < 0.07) && (!rockyFace || grain < 0.18)) {
            set(chunk, x, top + 1, z, SNOW_LAYER.setValue(SnowLayerBlock.LAYERS, lake ? 1 : 1 + (int) ((1 + Math.sin(0.105 * x + 0.06 * z)) * 1.45)));
        }

        var chunkKey = chunk.getPos().toLong();
        for (var feature : features.getOrDefault(chunkKey, List.of())) decorate(chunk, feature, x, z, top);
        for (var trap : traps.getOrDefault(chunkKey, List.of())) trap(chunk, trap, x, z, top);
        perimeter(chunk, x, z, top);
        tunnel(chunk, x, z);
    }

    private void perimeter(LevelChunk chunk, int x, int z, int ground) {
        int style = layout.wall(x, z);
        if (style == 0) return;
        int ring = layout.rings.wallRing(x, z);
        boolean opening = style == SnowRings.PORTAL;
        boolean pier = style == SnowRings.PIER || style == SnowRings.JAMB;
        int height = (ring == 1 ? 7 : 9) + (pier ? 1 : 0);
        int top = wallTop(layout, x, z) - height;
        for (int y = opening ? FLOOR + 5 : ground; y <= top + height; y++) {
            int course = y - top;
            BlockState block = course <= 2 || course == height || pier ? TUNNEL_RIB
                    : course == height - 2 ? (ring == 1 ? Blocks.GRAY_CONCRETE : Blocks.BLUE_TERRACOTTA).defaultBlockState()
                    : WALL;
            set(chunk, x, y, z, block);
        }
        set(chunk, x, top + height + 1, z, SNOW_LAYER);
    }

    static int wallTop(SnowLayout layout, int x, int z) {
        int style = layout.wall(x, z);
        boolean opening = style == SnowRings.PORTAL;
        boolean pier = style == SnowRings.PIER || style == SnowRings.JAMB;
        int top = opening ? FLOOR : Math.max(FLOOR, layout.ground(x, z));
        // Fill the face against uphill columns where a modular wall follows a mountain shoulder.
        for (var side : RaidLayout.Facing.values()) {
            int xx = x + side.dx;
            int zz = z + side.dz;
            if (!opening && style != SnowRings.JAMB && layout.wall(xx, zz) != 0) {
                top = Math.max(top, layout.ground(xx, zz) - 3);
            }
        }
        return top + (layout.rings.wallRing(x, z) == 1 ? 7 : 9) + (pier ? 1 : 0);
    }

    private BlockState roadSurface(int x, int z, double grain) {
        if (layout.mainRoad(x, z)) return (grain < 0.22 ? Blocks.SMOOTH_BASALT : Blocks.GRAY_CONCRETE).defaultBlockState();
        if (layout.region(x, z) == 0) return (grain < 0.4 ? Blocks.COARSE_DIRT : Blocks.GRAVEL).defaultBlockState();
        return (grain < 0.26 ? Blocks.ANDESITE : Blocks.GRAVEL).defaultBlockState();
    }

    private BlockState padSurface(int x, int z, double grain) {
        if (!layout.labBounds.contains(x, z)) return SNOW;
        int u = x - layout.lab.x() + 500;
        int v = z - layout.lab.z() + 500;
        boolean northApron = u >= 430 && u <= 535 && v >= 447 && v <= 481;
        boolean westDrive = u <= 470 && (Math.abs(v - 476) <= 4 || Math.abs(v - 500) <= 4
                || u >= 437 && u <= 445 && v >= 476 && v <= 500);
        boolean eastDrive = u >= 526 && (Math.abs(v - 476) <= 4 || Math.abs(v - 500) <= 4
                || u >= 551 && u <= 559 && v >= 476 && v <= 500);
        if (northApron || westDrive || eastDrive) {
            boolean line = northApron && v <= 452 && u >= 463 && u <= 526 && u % 10 == 0;
            return (line ? Blocks.LIGHT_GRAY_CONCRETE : grain < 0.19 ? Blocks.DEEPSLATE_TILES
                    : Blocks.POLISHED_DEEPSLATE).defaultBlockState();
        }
        return SNOW;
    }

    private boolean stripe(int x, int z) {
        return x > 4 && z > 4 && x < EDGE - 5 && z < EDGE - 5
                && (x % 10 < 3 && !layout.mainRoad(x, z + 4) && !layout.mainRoad(x, z - 4)
                && layout.mainRoad(x, z + 3) && layout.mainRoad(x, z - 3)
                || z % 10 < 3 && !layout.mainRoad(x + 4, z) && !layout.mainRoad(x - 4, z)
                && layout.mainRoad(x + 3, z) && layout.mainRoad(x - 3, z));
    }

    private void decorate(LevelChunk chunk, Feature feature, int x, int z, int top) {
        var p = feature.center();
        int dx = Math.abs(x - p.x());
        int dz = Math.abs(z - p.z());
        if (dx > feature.radius() || dz > feature.radius()) return;
        if (feature.tree()) {
            tree(chunk, feature, x, z, top, dx, dz);
            return;
        }

        boolean lake = feature.kind() == FeatureKind.LAKE_ICE;
        int height = feature.height() - (dx + dz) * 3;
        if (lake) {
            double distance = Math.sqrt(dx * dx + dz * dz);
            height = (int) Math.round(feature.height() * (1 - distance / (feature.radius() + 0.5)));
        }
        for (int h = 1; h <= height; h++) {
            boolean blue = lake ? h <= 2 && layout.grain(x, z) < 0.32 : h < 3;
            set(chunk, x, top + h, z, (blue ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState());
        }
    }

    private void tree(LevelChunk chunk, Feature feature, int x, int z, int top, int dx, int dz) {
        int base = layout.ground(feature.center().x(), feature.center().z());
        boolean spruce = feature.kind() == FeatureKind.SPRUCE;
        var log = spruce ? WOOD : Blocks.BIRCH_LOG.defaultBlockState();
        var leaves = spruce ? LEAVES : BIRCH_LEAVES;
        int crownBottom = spruce ? 3 : feature.height() - 3;
        int crownTop = feature.height() + (spruce ? 1 : 2);
        for (int h = Math.max(1, top - base + 1); h <= crownTop; h++) {
            if (h <= feature.height() && dx + dz == 0) {
                set(chunk, x, base + h, z, log);
                continue;
            }
            if (h < crownBottom) continue;
            int radius = Math.min(feature.radius(), (crownTop + 1 - h) / 2);
            if (spruce && h > 3 && h % 3 == 0) radius = Math.max(1, radius - 1);
            if (Math.max(dx, dz) <= radius && dx + dz <= radius + 1) {
                set(chunk, x, base + h, z, leaves);
                set(chunk, x, base + h + 1, z, SNOW_LAYER);
            }
        }
    }

    private void trap(LevelChunk chunk, RaidLayout.Point center, int x, int z, int top) {
        int dx = x - center.x();
        int dz = Math.abs(z - center.z());
        if (dx < -2 || dx > 4 || dz > 2) return;
        int lip = layout.ground(center.x(), center.z());
        if (dx <= 1 && dz <= 1) {
            set(chunk, x, lip - 2, z, STONE);
            set(chunk, x, lip - 1, z, Blocks.POWDER_SNOW.defaultBlockState());
            set(chunk, x, lip, z, Blocks.POWDER_SNOW.defaultBlockState());
            for (int y = lip + 1; y <= top + 1; y++) set(chunk, x, y, z, AIR);
        } else if (dx >= 2 && dz == 0) {
            int step = lip + dx - 4;
            set(chunk, x, step - 1, z, STONE);
            set(chunk, x, step, z, FLOORING);
            for (int y = step + 1; y <= Math.max(top + 1, lip + 2); y++) set(chunk, x, y, z, AIR);
        }
    }

    void checkTunnelLightAtEdges(ThreadedLevelLightEngine lights, ChunkPos chunk) {
        // A neighboring strip may have been processed before this tunnel section was open.
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            checkTunnelLight(lights, x, chunk.getMinBlockZ());
            checkTunnelLight(lights, x, chunk.getMaxBlockZ());
        }
        for (int z = chunk.getMinBlockZ() + 1; z < chunk.getMaxBlockZ(); z++) {
            checkTunnelLight(lights, chunk.getMinBlockX(), z);
            checkTunnelLight(lights, chunk.getMaxBlockX(), z);
        }
    }

    private void checkTunnelLight(ThreadedLevelLightEngine lights, int x, int z) {
        if (layout.railDistance(x, z) > 2) return;
        for (int y = RAIL; y <= RAIL + 3; y++) {
            lights.checkBlock(new BlockPos(x, y, z));
        }
    }

    private void tunnel(LevelChunk chunk, int x, int z) {
        int distance = layout.railDistance(x, z);
        if (distance > 3) return;
        int minX = layout.track.minX();
        int maxX = layout.track.maxX() - 1;
        int minZ = layout.track.minZ();
        int maxZ = layout.track.maxZ() - 1;
        // Fill the diagonal corners at rail grade as well, so both side paths remain continuous.
        boolean wall = distance == 3;
        int fromVertical = Math.min(Math.abs(x - minX), Math.abs(x - maxX));
        int fromHorizontal = Math.min(Math.abs(z - minZ), Math.abs(z - maxZ));
        int along = fromVertical < fromHorizontal ? z : x;
        boolean frame = along % 8 == 0;
        // Extend the ceiling strip over the outside walking lane at each bend.
        boolean lightStrip = distance == 0 || distance <= 2 && fromHorizontal == 0;
        set(chunk, x, RAIL - 1, z, FLOORING);
        for (int y = RAIL; y <= RAIL + 3; y++) set(chunk, x, y, z, wall ? (frame ? WOOD : WALL) : AIR);
        if (wall) set(chunk, x, RAIL, z, TUNNEL_RIB);
        set(chunk, x, RAIL + 4, z, lightStrip ? TUNNEL_LIGHT : frame ? TUNNEL_RIB : WALL);
        if (distance != 0) return;
        RailShape shape;
        if (x == minX && z == minZ) shape = RailShape.SOUTH_EAST;
        else if (x == maxX && z == minZ) shape = RailShape.SOUTH_WEST;
        else if (x == maxX && z == maxZ) shape = RailShape.NORTH_WEST;
        else if (x == minX && z == maxZ) shape = RailShape.NORTH_EAST;
        else shape = x == minX || x == maxX ? RailShape.NORTH_SOUTH : RailShape.EAST_WEST;
        if (shape != RailShape.NORTH_SOUTH && shape != RailShape.EAST_WEST) {
            set(chunk, x, RAIL, z, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape));
            return;
        }
        int stationDistance = layout.stations.stream().mapToInt(station -> Math.abs(station.track().x() - x)
                + Math.abs(station.track().z() - z)).min().orElseThrow();
        if (stationDistance == 5) {
            set(chunk, x, RAIL, z, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape));
            return;
        }
        boolean brake = stationDistance < 5;
        if (!brake) set(chunk, x, RAIL - 1, z, Blocks.REDSTONE_BLOCK.defaultBlockState());
        set(chunk, x, RAIL, z, Blocks.POWERED_RAIL.defaultBlockState().setValue(PoweredRailBlock.SHAPE, shape)
                .setValue(PoweredRailBlock.POWERED, !brake));
    }
}

package dev.craftov;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import static dev.craftov.ArenaSurface.inChunk;
import static dev.craftov.ArenaSurface.set;
import static dev.craftov.RaidTerrain.BEDROCK;
import static dev.craftov.RaidTerrain.EDGE;
import static dev.craftov.RaidTerrain.WATER;

final class CinderSurface {
    private static final ResourceKey<Biome> NETHER_WASTES = biome("nether_wastes");
    private static final ResourceKey<Biome> CRIMSON_FOREST = biome("crimson_forest");
    private static final ResourceKey<Biome> WARPED_FOREST = biome("warped_forest");
    private static final ResourceKey<Biome> BASALT_DELTAS = biome("basalt_deltas");
    private static final ResourceKey<Biome> SOUL_SAND_VALLEY = biome("soul_sand_valley");
    private static final BlockState LAVA = Blocks.LAVA.defaultBlockState();
    private static final BlockState ASH = Blocks.NETHERRACK.defaultBlockState();
    private static final BlockState RAIL = Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState()
            .setValue(WallBlock.EAST_WALL, WallSide.LOW).setValue(WallBlock.WEST_WALL, WallSide.LOW)
            .setValue(WallBlock.UP, false);
    static final BlockState FOOTBRIDGE_RAIL = Blocks.CRIMSON_FENCE.defaultBlockState()
            .setValue(FenceBlock.EAST, true).setValue(FenceBlock.WEST, true);

    private final RaidTerrain terrain;
    private final List<CinderBridge> fortresses;
    final CinderRoadLights roadLights;

    CinderSurface(RaidLayout.Layout layout) {
        terrain = layout.terrain();
        fortresses = CinderBridge.in(layout);
        roadLights = new CinderRoadLights(layout);
    }

    private static ResourceKey<Biome> biome(String name) {
        return ResourceKey.create(Registries.BIOME, Craftov.id("cinder/" + name));
    }

    void biomes(LevelChunkSection section, Registry<Biome> biomes, ChunkPos chunk, int bottom) {
        var wastes = biomes.getHolderOrThrow(NETHER_WASTES);
        var crimson = biomes.getHolderOrThrow(CRIMSON_FOREST);
        var warped = biomes.getHolderOrThrow(WARPED_FOREST);
        var basalt = biomes.getHolderOrThrow(BASALT_DELTAS);
        var soul = biomes.getHolderOrThrow(SOUL_SAND_VALLEY);
        section.fillBiomesFromNoise((qx, qy, qz, sampler) -> {
            int x = QuartPos.toBlock(qx) + 2;
            int z = QuartPos.toBlock(qz) + 2;
            if (x >= EDGE || z >= EDGE) return wastes;
            return switch (terrain.surface(x, z)) {
                case CRIMSON -> crimson;
                case WARPED -> warped;
                case BASALT -> basalt;
                case SOUL -> soul;
                default -> wastes;
            };
        }, Climate.empty(), QuartPos.fromBlock(chunk.getMinBlockX()), QuartPos.fromBlock(bottom),
                QuartPos.fromBlock(chunk.getMinBlockZ()));
    }

    void column(LevelChunk chunk, int x, int z, int ground) {
        int lamp = roadLights.lampFloor(x, z);
        int top = lamp == 0 ? ground : lamp;
        var surface = terrain.surface(x, z);
        double grain = terrain.scatter(89, x, z);
        Block crust = switch (surface) {
            case CRIMSON -> grain < 0.85 ? Blocks.CRIMSON_NYLIUM : Blocks.NETHERRACK;
            case WARPED -> grain < 0.85 ? Blocks.WARPED_NYLIUM : Blocks.NETHERRACK;
            case BASALT -> grain < 0.28 ? Blocks.BASALT : grain < 0.67 ? Blocks.BLACKSTONE : Blocks.SMOOTH_BASALT;
            case SOUL -> grain < 0.72 ? Blocks.SOUL_SOIL : Blocks.SOUL_SAND;
            case LAVA_SHORE, DECK -> grain < 0.18 ? Blocks.MAGMA_BLOCK : grain < 0.68 ? Blocks.BLACKSTONE : Blocks.BASALT;
            case TRACK -> grain < 0.40 ? Blocks.BLACKSTONE : Blocks.POLISHED_BLACKSTONE;
            case ROAD -> grain < 0.24 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS;
            case ASPHALT -> terrain.centerMarking(x, z) ? Blocks.GILDED_BLACKSTONE
                    : grain < 0.12 ? Blocks.CRACKED_NETHER_BRICKS : Blocks.NETHER_BRICKS;
            case YARD -> grain < 0.25 ? Blocks.POLISHED_BLACKSTONE : Blocks.BLACKSTONE;
            default -> grain < 0.14 ? Blocks.BLACKSTONE : grain < 0.21 ? Blocks.TUFF : Blocks.NETHERRACK;
        };
        set(chunk, x, BEDROCK, z, Blocks.BEDROCK.defaultBlockState());
        for (int y = BEDROCK + 1; y < top; y++) {
            set(chunk, x, y, z, y >= top - 3 && surface == RaidTerrain.Surface.BASALT
                    ? Blocks.BASALT.defaultBlockState() : ASH);
        }
        set(chunk, x, top, z, lamp == 0 ? crust.defaultBlockState() : CinderRoadLights.BULB);
        for (int y = top + 1; y <= WATER; y++) set(chunk, x, y, z, LAVA);

        if (surface == RaidTerrain.Surface.DECK) {
            bridge(chunk, x, z, top);
        } else if (lamp == 0 && top > WATER && !terrain.road(x, z) && !terrain.yard(x, z)) {
            decorate(chunk, x, top, z, surface, grain);
        }
    }

    private void bridge(LevelChunk chunk, int x, int z, int top) {
        int deck = terrain.walkingFloor(x, z);
        var kind = terrain.bridgeKind(x, z);
        if (kind == RaidLayout.RoadKind.FORTRESS_BRIDGE) {
            for (var fortress : fortresses) {
                if (fortress.bounds().contains(x, z)) {
                    fortress.paint(chunk, x, deck, z, top);
                    return;
                }
            }
        }
        boolean interior = terrain.bridge(x, z - 1) && terrain.bridge(x, z + 1);
        boolean through = terrain.bridge(x - 1, z) && terrain.bridge(x + 1, z);
        boolean foot = kind == RaidLayout.RoadKind.FOOTBRIDGE;
        int span = foot ? 11 : kind.highway() ? 17 : 14;
        int offset = x % span;
        var frame = (foot ? Blocks.CRIMSON_HYPHAE : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState();
        if (interior && (offset == 0 || offset == 1)) {
            for (int y = top + 1; y < deck; y++) set(chunk, x, y, z, frame);
        } else {
            int depth = Math.max(0, (foot ? 2 : 4) - Math.min(offset, span - offset));
            for (int y = Math.max(top + 1, deck - depth); y < deck; y++) set(chunk, x, y, z, frame);
        }
        Block slab = foot ? Blocks.CRIMSON_PLANKS : interior ? Blocks.NETHER_BRICKS : Blocks.RED_NETHER_BRICKS;
        set(chunk, x, deck, z, (terrain.centerMarking(x, z) ? Blocks.GILDED_BLACKSTONE : slab).defaultBlockState());
        if (!interior && through) {
            set(chunk, x, deck + 1, z, offset == 0 ? frame : foot ? FOOTBRIDGE_RAIL : RAIL);
        }
    }

    private void decorate(LevelChunk chunk, int x, int top, int z, RaidTerrain.Surface surface, double grain) {
        if (surface == RaidTerrain.Surface.BASALT && x >= 6 && z >= 6 && x < EDGE - 6 && z < EDGE - 6) {
            int cx = (x / 8) * 8 + 4;
            int cz = (z / 8) * 8 + 4;
            double cluster = terrain.scatter(101, cx, cz);
            int distance = Math.abs(x - cx) + Math.abs(z - cz);
            if (cluster < 0.23 && distance <= 2 && !terrain.road(cx, cz) && !terrain.yard(cx, cz)) {
                int height = 4 + (int) (cluster * 42 + grain * 3) - distance * 4;
                for (int dy = 1; dy <= height; dy++) set(chunk, x, top + dy, z, Blocks.BASALT.defaultBlockState());
                return;
            }
        }
        Block decoration = switch (surface) {
            case CRIMSON -> grain < 0.055 ? Blocks.CRIMSON_ROOTS : grain < 0.067 ? Blocks.CRIMSON_FUNGUS : Blocks.AIR;
            case WARPED -> grain < 0.046 ? Blocks.WARPED_ROOTS : grain < 0.065 ? Blocks.NETHER_SPROUTS
                    : grain < 0.075 ? Blocks.WARPED_FUNGUS : Blocks.AIR;
            case SOUL -> grain < 0.011 ? Blocks.BONE_BLOCK : grain > 0.989 ? Blocks.SOUL_FIRE : Blocks.AIR;
            case ASHFALL -> grain < 0.007 ? Blocks.BROWN_MUSHROOM : grain > 0.996 ? Blocks.BLACKSTONE : Blocks.AIR;
            case LAVA_SHORE -> grain > 0.995 ? Blocks.GLOWSTONE : Blocks.AIR;
            default -> Blocks.AIR;
        };
        if (decoration != Blocks.AIR) set(chunk, x, top + 1, z, decoration.defaultBlockState());
    }

    void fungus(LevelChunk chunk, RaidTerrain.Tree fungus) {
        int x = fungus.x();
        int z = fungus.z();
        int floor = terrain.ground(x, z);
        int height = fungus.height();
        boolean warped = fungus.pine();
        var stem = (warped ? Blocks.WARPED_STEM : Blocks.CRIMSON_STEM).defaultBlockState();
        var cap = (warped ? Blocks.WARPED_WART_BLOCK : Blocks.NETHER_WART_BLOCK).defaultBlockState();
        if (inChunk(chunk, x, z)) {
            for (int dy = 1; dy <= height; dy++) set(chunk, x, floor + dy, z, stem);
        }
        for (int dy = height - (warped ? 3 : 2); dy <= height + 1; dy++) {
            int radius = dy == height + 1 ? 1 : warped ? 2 : 3;
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    if (dx * dx + dz * dz > radius * radius + 1) continue;
                    int px = x + dx;
                    int pz = z + dz;
                    int y = floor + dy;
                    if (!inChunk(chunk, px, pz) || !chunk.getBlockState(new BlockPos(px, y, pz)).isAir()) continue;
                    double variation = terrain.scatter(120 + dy, px, pz);
                    if (variation < 0.09) continue;
                    set(chunk, px, y, pz, variation > 0.975 ? Blocks.SHROOMLIGHT.defaultBlockState() : cap);
                    if (!warped && dy == height - 2 && variation > 0.87 && variation <= 0.975
                            && chunk.getBlockState(new BlockPos(px, y - 1, pz)).isAir()) {
                        set(chunk, px, y - 1, pz, Blocks.WEEPING_VINES.defaultBlockState());
                    }
                }
            }
        }
    }
}

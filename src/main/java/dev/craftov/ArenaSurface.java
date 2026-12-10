package dev.craftov;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

final class ArenaSurface {
    private static final int LOW = RaidTerrain.BEDROCK;
    private static final int HIGH = RaidTerrain.TOP;
    private static final EnumSet<Heightmap.Types> HEIGHTMAPS = EnumSet.of(Heightmap.Types.WORLD_SURFACE,
            Heightmap.Types.OCEAN_FLOOR, Heightmap.Types.MOTION_BLOCKING, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES);
    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
    private static final BlockState OAK = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    private static final BlockState SPRUCE = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    private static final BlockState BRIDGE_RAIL = Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState()
            .setValue(WallBlock.EAST_WALL, WallSide.LOW).setValue(WallBlock.WEST_WALL, WallSide.LOW)
            .setValue(WallBlock.UP, false);
    private static final BlockState WOOD_BRIDGE_RAIL = Blocks.SPRUCE_FENCE.defaultBlockState()
            .setValue(FenceBlock.EAST, true).setValue(FenceBlock.WEST, true);

    private final RaidTerrain terrain;
    private final CinderSurface cinder;
    private final SnowSurface snow;
    private final ArenaCover cover;
    private final RaidRoadLights roadLights;
    private final Map<Long, List<RaidTerrain.Tree>> treesByChunk = new HashMap<>();

    ArenaSurface(RaidLayout.Layout layout, ArenaCover cover, CinderSurface cinder, RaidRoadLights roadLights) {
        terrain = layout.terrain();
        snow = layout.snow() == null ? null : new SnowSurface(layout.snow());
        this.cinder = cinder;
        this.cover = cover;
        this.roadLights = roadLights;
        if (snow != null) return;
        for (var tree : terrain.trees()) {
            for (int cz = (tree.z() - 3) >> 4; cz <= (tree.z() + 3) >> 4; cz++) {
                for (int cx = (tree.x() - 3) >> 4; cx <= (tree.x() + 3) >> 4; cx++) {
                    treesByChunk.computeIfAbsent(ChunkPos.asLong(cx, cz), unused -> new ArrayList<>()).add(tree);
                }
            }
        }
    }

    void paint(ServerLevel level, LevelChunk chunk) {
        // The arena owns these sections. Replace each palette before the chunk is exposed to players.
        int low = snow == null ? LOW : SnowLayout.BOTTOM;
        int high = snow == null ? HIGH : SnowLayout.TOP;
        int edge = snow == null ? RaidLayout.EDGE : SnowLayout.EDGE;
        var oldLights = new ArrayList<BlockPos>();
        var position = chunk.getPos();
        var pois = level.getPoiManager();
        // Bulk section replacement bypasses the ordinary block-change notifications for old workstations.
        var previousPois = pois.getInChunk(type -> true, position, PoiManager.Occupancy.ANY)
                .map(PoiRecord::getPos).filter(pos -> pos.getY() >= low && pos.getY() <= high).toList();
        previousPois.forEach(pois::remove);
        var sections = chunk.getSections();
        var previousTop = new int[256];
        for (int i = 0; i < previousTop.length; i++) {
            previousTop[i] = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, i % 16, i / 16);
        }
        for (BlockPos block : List.copyOf(chunk.getBlockEntitiesPos())) {
            if (block.getY() < low || block.getY() > high) continue;
            chunk.getBlockEntity(block);
            chunk.removeBlockEntity(block);
        }

        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        for (int bottom = low; bottom <= high; bottom += 16) {
            int index = chunk.getSectionIndex(bottom);
            var old = sections[index];
            if (old.getStates().maybeHas(state -> state.getLightEmission() > 0)) {
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            if (old.getBlockState(x, y, z).getLightEmission() > 0) {
                                oldLights.add(new BlockPos(position.getMinBlockX() + x, bottom + y, position.getMinBlockZ() + z));
                            }
                        }
                    }
                }
            }
            var fresh = new LevelChunkSection(biomes);
            if (snow != null) snow.biomes(fresh, biomes, position, bottom);
            else if (cinder != null) cinder.biomes(fresh, biomes, position, bottom);
            sections[index] = fresh;
        }

        for (int z = position.getMinBlockZ(); z < Math.min(edge, position.getMinBlockZ() + 16); z++) {
            for (int x = position.getMinBlockX(); x < Math.min(edge, position.getMinBlockX() + 16); x++) {
                int top = roadLights.ground(x, z, snow != null ? snow.ground(x, z) : terrain.ground(x, z));
                if (snow != null) snow.column(chunk, x, z, top);
                else if (cinder == null) column(chunk, x, z, top);
                else cinder.column(chunk, x, z, top);
            }
        }
        for (var tree : treesByChunk.getOrDefault(position.toLong(), List.of())) {
            if (cinder == null) tree(chunk, tree);
            else cinder.fungus(chunk, tree);
        }
        cover.paint(chunk);
        roadLights.paint(chunk);
        Heightmap.primeHeightmaps(chunk, HEIGHTMAPS);
        chunk.initializeLightSources();
        chunk.setUnsaved(true);

        var lights = level.getChunkSource().getLightEngine();
        for (int bottom = low; bottom <= high; bottom += 16) {
            var section = SectionPos.of(position, bottom >> 4);
            lights.updateSectionStatus(section, chunk.getSection(chunk.getSectionIndex(bottom)).hasOnlyAir());
        }
        if (cinder != null || snow != null) {
            oldLights.removeIf(block -> chunk.getBlockState(block).getLightEmission() != 0);
            oldLights.forEach(lights::checkBlock);
            lights.propagateLightSources(position);
            roadLights.checkLightAtEdges(lights, position);
            if (cinder != null) cinder.roadLights.checkLightAtEdges(lights, position);
            if (snow != null) snow.checkTunnelLightAtEdges(lights, position);
            return;
        }
        oldLights.forEach(lights::checkBlock);
        lights.propagateLightSources(position);
        roadLights.checkLightAtEdges(lights, position);
        var point = new BlockPos.MutableBlockPos();
        for (int i = 0; i < previousTop.length; i++) {
            int x = position.getMinBlockX() + i % 16;
            int z = position.getMinBlockZ() + i / 16;
            int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            if (previousTop[i] >= LOW) lights.checkBlock(point.set(x, previousTop[i] + 1, z));
            if (top >= LOW) lights.checkBlock(point.set(x, top + 1, z));
        }
    }

    private void column(LevelChunk chunk, int x, int z, int top) {
        var surface = terrain.surface(x, z);
        double grain = terrain.scatter(89, x, z);
        var topState = switch (surface) {
            case MEADOW -> grain < 0.06 ? Blocks.MOSS_BLOCK.defaultBlockState() : GRASS;
            case FOREST -> grain < 0.19 ? Blocks.PODZOL.defaultBlockState() : GRASS;
            case SCRUB -> grain < 0.49 ? Blocks.COARSE_DIRT.defaultBlockState() : GRASS;
            case ROCK -> grain < 0.19 ? Blocks.ANDESITE.defaultBlockState() : STONE;
            case GRAVEL -> grain < 0.60 ? Blocks.GRAVEL.defaultBlockState() : Blocks.ANDESITE.defaultBlockState();
            case SILT -> grain < 0.59 ? Blocks.SAND.defaultBlockState() : Blocks.CLAY.defaultBlockState();
            case TRACK -> grain < 0.68 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.ROOTED_DIRT.defaultBlockState();
            case ROAD -> grain < 0.23 ? Blocks.GRAVEL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
            case DECK -> top <= RaidTerrain.WATER + 2 ? Blocks.GRAVEL.defaultBlockState() : GRASS;
            case YARD -> grain < 0.45 ? Blocks.PACKED_MUD.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
            case ASPHALT -> terrain.centerMarking(x, z) ? Blocks.YELLOW_TERRACOTTA.defaultBlockState()
                    : grain < 0.84 ? Blocks.GRAY_CONCRETE.defaultBlockState() : Blocks.SMOOTH_BASALT.defaultBlockState();
            case HARDSTAND -> grain < 0.82 ? Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState()
                    : Blocks.POLISHED_ANDESITE.defaultBlockState();
            case ALLOTMENT -> Blocks.COARSE_DIRT.defaultBlockState();
            default -> throw new IllegalStateException("Unexpected cargo yard surface " + surface);
        };
        set(chunk, x, LOW, z, Blocks.BEDROCK.defaultBlockState());
        for (int y = LOW + 1; y < top; y++) {
            set(chunk, x, y, z, y >= top - 3 && topState != STONE ? DIRT : STONE);
        }
        set(chunk, x, top, z, topState);
        for (int y = top + 1; y <= RaidTerrain.WATER; y++) set(chunk, x, y, z, WATER);

        if (surface == RaidTerrain.Surface.DECK) {
            int deck = terrain.walkingFloor(x, z);
            var kind = terrain.bridgeKind(x, z);
            boolean middle = terrain.bridge(x, z - 1) && terrain.bridge(x, z + 1);
            boolean footbridge = kind == RaidLayout.RoadKind.FOOTBRIDGE;
            BlockState pier = (footbridge ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.STONE_BRICKS).defaultBlockState();
            if (x % (footbridge ? 7 : 12) < (middle ? 2 : 1)) {
                for (int y = top + 1; y < deck; y++) set(chunk, x, y, z, pier);
            }
            var paving = footbridge ? Blocks.SPRUCE_PLANKS
                    : !middle ? Blocks.SMOOTH_STONE : kind.highway() ? Blocks.GRAY_CONCRETE : Blocks.POLISHED_ANDESITE;
            set(chunk, x, deck, z, (terrain.centerMarking(x, z) ? Blocks.YELLOW_TERRACOTTA : paving).defaultBlockState());
            if (!middle && terrain.bridge(x - 1, z) && terrain.bridge(x + 1, z)) {
                set(chunk, x, deck + 1, z, footbridge ? WOOD_BRIDGE_RAIL : BRIDGE_RAIL);
            }
        } else if (surface == RaidTerrain.Surface.MEADOW || surface == RaidTerrain.Surface.FOREST) {
            if (grain < 0.055) set(chunk, x, top + 1, z, Blocks.SHORT_GRASS.defaultBlockState());
            else if (grain > 0.996) set(chunk, x, top + 1, z, Blocks.FERN.defaultBlockState());
        } else if (surface == RaidTerrain.Surface.SCRUB && grain < 0.04) {
            set(chunk, x, top + 1, z, Blocks.DEAD_BUSH.defaultBlockState());
        }
    }

    private void tree(LevelChunk chunk, RaidTerrain.Tree tree) {
        int top = terrain.ground(tree.x(), tree.z());
        var log = (tree.pine() ? Blocks.SPRUCE_LOG : Blocks.OAK_LOG).defaultBlockState();
        for (int dy = 1; dy <= tree.height(); dy++) {
            if (inChunk(chunk, tree.x(), tree.z())) set(chunk, tree.x(), top + dy, tree.z(), log);
        }
        int low = tree.pine() ? 3 : tree.height() - 2;
        for (int dy = low; dy <= tree.height() + 1; dy++) {
            int radius = tree.pine() ? (dy > tree.height() - 1 ? 1 : dy % 2 == 0 ? 2 : 3)
                    : dy >= tree.height() ? 2 : 3;
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    if (Math.abs(dx) + Math.abs(dz) >= radius * 2 || dx * dx + dz * dz > radius * radius + 1) continue;
                    int x = tree.x() + dx;
                    int z = tree.z() + dz;
                    int y = top + dy;
                    if (inChunk(chunk, x, z) && y <= HIGH
                            && chunk.getSection(chunk.getSectionIndex(y)).getBlockState(x & 15, y & 15, z & 15).isAir()) {
                        set(chunk, x, y, z, tree.pine() ? SPRUCE : OAK);
                    }
                }
            }
        }
    }

    static boolean inChunk(LevelChunk chunk, int x, int z) {
        return x >> 4 == chunk.getPos().x && z >> 4 == chunk.getPos().z;
    }

    static void set(LevelChunk chunk, int x, int y, int z, BlockState state) {
        chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x & 15, y & 15, z & 15, state, false);
    }
}

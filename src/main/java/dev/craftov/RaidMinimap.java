package dev.craftov;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.model.data.ModelData;

final class RaidMinimap {
    static final int SPAN = 104;
    // Cover the diagonal of the square while it turns, with room to scroll between samples.
    private static final int SIZE = 176;
    private static final int RECENTER_DISTANCE = 12;
    private static final int REFRESH_TICKS = 10;
    private static final int BACKGROUND = 0xFF172124;
    private static final int ROAD_TINT = 0xFFBCD6D9;
    private static final int BRIDGE_TINT = 0xFFE0BD86;
    private static final ResourceLocation TEXTURE = Craftov.id("raid_minimap");

    private record Surface(int color, int tintIndex) {}

    private final Map<BlockState, Surface> surfaces = new IdentityHashMap<>();
    private final Map<TextureAtlasSprite, Integer> textureColors = new IdentityHashMap<>();
    private final RandomSource random = RandomSource.create(0);
    private final int[] colors = new int[SIZE * SIZE];
    private final int[] heights = new int[SIZE * SIZE];
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private DynamicTexture texture;
    private ClientLevel level;
    private RaidMap map;
    private int minX;
    private int minZ;
    private int ticks;

    void tick(Minecraft client, RaidMap layout) {
        var player = client.player;
        int x = player.getBlockX();
        int z = player.getBlockZ();
        if (level == client.level && map == layout && ++ticks < REFRESH_TICKS
                && Math.abs(x - (minX + SIZE / 2)) < RECENTER_DISTANCE
                && Math.abs(z - (minZ + SIZE / 2)) < RECENTER_DISTANCE) return;

        level = client.level;
        map = layout;
        minX = x - SIZE / 2;
        minZ = z - SIZE / 2;
        ticks = 0;
        if (texture == null) {
            texture = new DynamicTexture(SIZE, SIZE, false);
            client.getTextureManager().register(TEXTURE, texture);
        }
        rebuild(client);
    }

    void draw(GuiGraphics graphics, double x, double z) {
        if (texture == null) return;
        graphics.pose().pushPose();
        graphics.pose().translate(minX - x, minZ - z, 0);
        graphics.blit(TEXTURE, 0, 0, 0F, 0F, SIZE, SIZE, SIZE, SIZE);
        graphics.pose().popPose();
    }

    void clear(Minecraft client) {
        if (texture != null) client.getTextureManager().release(TEXTURE);
        texture = null;
        level = null;
        map = null;
    }

    void refreshColors() {
        surfaces.clear();
        textureColors.clear();
        ticks = REFRESH_TICKS;
    }

    private void rebuild(Minecraft client) {
        Arrays.fill(colors, 0);
        int left = Math.max(minX, 0);
        int top = Math.max(minZ, 0);
        int right = Math.min(minX + SIZE, map.destination().edge);
        int bottom = Math.min(minZ + SIZE, map.destination().edge);
        for (int cz = top >> 4; (cz << 4) < bottom; cz++) {
            for (int cx = left >> 4; (cx << 4) < right; cx++) {
                var chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                int chunkLeft = cx << 4;
                int chunkTop = cz << 4;
                for (int z = Math.max(top, chunkTop); z < Math.min(bottom, chunkTop + 16); z++) {
                    for (int x = Math.max(left, chunkLeft); x < Math.min(right, chunkLeft + 16); x++) {
                        sample(client, chunk, x, z);
                    }
                }
            }
        }
        var image = texture.getPixels();
        for (int row = 0; row < SIZE; row++) {
            for (int col = 0; col < SIZE; col++) {
                int i = row * SIZE + col;
                int color = colors[i] == 0 ? BACKGROUND : shadedColor(col, row, i);
                image.setPixelRGBA(col, row, FastColor.ABGR32.fromArgb32(color));
            }
        }
        texture.upload();
    }

    private void sample(Minecraft client, LevelChunk chunk, int x, int z) {
        int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
        while (y >= RaidTerrain.BEDROCK) {
            var state = chunk.getBlockState(pos.set(x, y, z));
            var fluid = state.getFluidState();
            var mapColor = state.getMapColor(level, pos);
            int color;
            if (!fluid.isEmpty() && state.getRenderShape() == RenderShape.INVISIBLE) {
                var extension = IClientFluidTypeExtensions.of(fluid);
                var id = extension.getStillTexture(fluid, level, pos);
                int base = id == null ? 0 : spriteColor(client.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(id));
                color = base == 0 ? FastColor.ARGB32.opaque(mapColor.col)
                        : FastColor.ARGB32.multiply(base, FastColor.ARGB32.opaque(extension.getTintColor(fluid, level, pos)));
            } else if (mapColor != MapColor.NONE) {
                var surface = surfaces.computeIfAbsent(state, key -> surface(client, key));
                color = surface.color == 0 ? FastColor.ARGB32.opaque(mapColor.col) : surface.color;
                if (surface.tintIndex >= 0) {
                    int tint = client.getBlockColors().getColor(state, level, pos, surface.tintIndex);
                    color = FastColor.ARGB32.multiply(color, FastColor.ARGB32.opaque(tint));
                }
            } else {
                y--;
                continue;
            }
            int i = (z - minZ) * SIZE + x - minX;
            colors[i] = color;
            heights[i] = y;
            return;
        }
    }

    private Surface surface(Minecraft client, BlockState state) {
        var model = client.getBlockRenderer().getBlockModel(state);
        random.setSeed(0);
        var faces = model.getQuads(state, Direction.UP, random, ModelData.EMPTY, null);
        if (!faces.isEmpty()) return surface(faces.getFirst());
        random.setSeed(0);
        for (var face : model.getQuads(state, null, random, ModelData.EMPTY, null)) {
            if (face.getDirection() == Direction.UP) return surface(face);
        }
        return new Surface(0, -1);
    }

    private Surface surface(BakedQuad face) {
        return new Surface(spriteColor(face.getSprite()), face.getTintIndex());
    }

    private int spriteColor(TextureAtlasSprite sprite) {
        return textureColors.computeIfAbsent(sprite, RaidMinimap::averageFrame);
    }

    private static int averageFrame(TextureAtlasSprite sprite) {
        int width = sprite.contents().width();
        int height = sprite.contents().height();
        int red = 0, green = 0, blue = 0, weight = 0;
        for (int y = 0; y < height; y += Math.max(1, height / 16)) {
            for (int x = 0; x < width; x += Math.max(1, width / 16)) {
                int pixel = sprite.getPixelRGBA(0, x, y);
                int alpha = FastColor.ABGR32.alpha(pixel);
                weight += alpha;
                red += FastColor.ABGR32.red(pixel) * alpha;
                green += FastColor.ABGR32.green(pixel) * alpha;
                blue += FastColor.ABGR32.blue(pixel) * alpha;
            }
        }
        return weight == 0 ? 0 : FastColor.ARGB32.color(255, red / weight, green / weight, blue / weight);
    }

    private int shadedColor(int col, int row, int index) {
        int height = heights[index];
        int west = col > 0 && colors[index - 1] != 0 ? heights[index - 1] : height;
        int north = row > 0 && colors[index - SIZE] != 0 ? heights[index - SIZE] : height;
        float slope = Mth.clamp((height - west) * 0.035F + (height - north) * 0.065F, -0.26F, 0.20F);
        int color = slope < 0 ? FastColor.ARGB32.lerp(-slope, colors[index], 0xFF000000)
                : FastColor.ARGB32.lerp(slope, colors[index], 0xFFFFFFFF);
        int x = (minX + col) / RaidMap.BLOCKS_PER_PIXEL;
        int z = (minZ + row) / RaidMap.BLOCKS_PER_PIXEL;
        return switch (map.terrain()[z * map.size() + x]) {
            case RaidMap.TRAIL, RaidMap.ROAD, RaidMap.SNOW_ROAD -> FastColor.ARGB32.lerp(0.18F, color, ROAD_TINT);
            case RaidMap.BRIDGE, RaidMap.FORTRESS -> FastColor.ARGB32.lerp(0.24F, color, BRIDGE_TINT);
            default -> color;
        };
    }
}

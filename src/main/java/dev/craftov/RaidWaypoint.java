package dev.craftov;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

record RaidWaypoint(int x, int z) {
    static final int COLOR = 0xFFE3A5FF;
    private static final int OUTLINE = 0xFF2C1739;
    private static final RenderType BEAM_CORE = RenderType.beaconBeam(BeaconRenderer.BEAM_LOCATION, false);
    private static final RenderType BEAM_GLOW = RenderType.beaconBeam(BeaconRenderer.BEAM_LOCATION, true);

    void renderBeam(Minecraft client, RenderLevelStageEvent event) {
        var camera = event.getCamera().getPosition();
        var chunk = client.level.getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
        int y = chunk == null ? RaidTerrain.WATER : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15) + 1;
        int height = client.level.getMaxBuildHeight() + 32 - y;
        if (height <= 0) return;

        float distance = (float) Math.hypot(x + 0.5 - camera.x, z + 0.5 - camera.z);
        float radius = Mth.clamp(distance * 0.005F, 0.23F, 1.7F);
        var pose = event.getPoseStack();
        var buffers = client.renderBuffers().bufferSource();
        pose.pushPose();
        // AFTER_LEVEL runs after the world renderer has popped its camera transform.
        pose.mulPose(event.getModelViewMatrix());
        pose.translate(x - camera.x, y - camera.y, z - camera.z);
        BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION,
                event.getPartialTick().getGameTimeDeltaPartialTick(false), 1, client.level.getGameTime(),
                0, height, COLOR, radius, radius * 1.5F);
        pose.popPose();
        buffers.endBatch(BEAM_CORE);
        buffers.endBatch(BEAM_GLOW);
    }

    static void drawPin(GuiGraphics graphics, int x, int y) {
        for (int row = -4; row <= 4; row++) {
            int width = 4 - Math.abs(row);
            graphics.fill(x - width, y + row, x + width + 1, y + row + 1, OUTLINE);
            if (width > 0) graphics.fill(x - width + 1, y + row, x + width, y + row + 1, COLOR);
        }
        graphics.fill(x, y, x + 1, y + 1, OUTLINE);
    }

    static void drawArrow(GuiGraphics graphics, double x, double y, double dx, double dy) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.mulPose(Axis.ZP.rotation((float) Math.atan2(dx, -dy)));
        for (int row = 0; row < 5; row++) {
            graphics.fill(-row - 1, row - 4, row + 2, row - 3, OUTLINE);
            graphics.fill(-row, row - 4, row + 1, row - 3, COLOR);
        }
        graphics.fill(-2, 1, 3, 5, OUTLINE);
        graphics.fill(-1, 1, 2, 4, COLOR);
        pose.popPose();
    }
}

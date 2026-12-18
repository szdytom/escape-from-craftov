package dev.craftovsuppression;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = Suppression.ID, value = Dist.CLIENT)
final class IncomingFireHud {
    private static final int MAX_CUES = 12;
    private static final float MERGE_ANGLE = 24.0f;
    private static final int ARC_SEGMENTS = 20;
    private static final List<Indicator> INDICATORS = new ArrayList<>();
    private static LocalPlayer player;
    private static ClientLevel level;
    private static boolean confusionEnabled = true;
    private static int confusionAngle = DirectionConfusion.DEFAULT_ANGLE;
    private static int confusionRecovery = DirectionConfusion.DEFAULT_RECOVERY_TICKS;
    private static boolean confused;
    private static long nextSeed = 1L;

    @SubscribeEvent
    static void registerHud(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR,
                ResourceLocation.fromNamespaceAndPath(Suppression.ID, "direction_hint"), IncomingFireHud::render);
    }

    static void receive(IncomingFire.Cue cue) {
        if (!Float.isFinite(cue.yaw()) || !Float.isFinite(cue.strength()) || cue.strength() <= 0.0f) return;
        long now = Util.getMillis();
        if (!update(Minecraft.getInstance(), now)) return;

        for (Indicator indicator : INDICATORS) {
            if (!cue.hit() && indicator.hit && indicator.near(cue.yaw())) return;
        }
        INDICATORS.removeIf(indicator -> indicator.near(cue.yaw()));
        if (INDICATORS.size() >= MAX_CUES) INDICATORS.removeFirst();
        INDICATORS.add(new Indicator(cue.yaw(), Math.min(cue.strength(), 1.0f), cue.hit(), now, nextSeed++));
    }

    static void receiveState(IncomingFire.DirectionState state) {
        confusionEnabled = state.enabled();
        confusionAngle = state.angle();
        confusionRecovery = state.recovery();
        confused = state.enabled() && state.confused();
    }

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        INDICATORS.clear();
        player = null;
        level = null;
        confusionEnabled = true;
        confusionAngle = DirectionConfusion.DEFAULT_ANGLE;
        confusionRecovery = DirectionConfusion.DEFAULT_RECOVERY_TICKS;
        confused = false;
    }

    private static boolean update(Minecraft client, long now) {
        if (player != client.player || level != client.level) {
            INDICATORS.clear();
            player = client.player;
            level = client.level;
        }
        if (player == null || level == null || !player.isAlive() || player.isSpectator()) {
            INDICATORS.clear();
            return false;
        }
        INDICATORS.removeIf(indicator -> now - indicator.startedAt >= indicator.duration());
        return true;
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        var client = Minecraft.getInstance();
        long now = Util.getMillis();
        if (!update(client, now) || INDICATORS.isEmpty() || client.options.hideGui || client.screen != null) return;

        float cameraYaw = client.gameRenderer.getMainCamera().getYRot();
        float centerX = graphics.guiWidth() / 2.0f;
        float centerY = graphics.guiHeight() / 2.0f;
        float radius = Math.min(graphics.guiWidth(), graphics.guiHeight()) * 0.16f;
        var renderType = RenderType.gui();
        var buffer = graphics.bufferSource().getBuffer(renderType);
        Matrix4f pose = graphics.pose().last().pose();
        for (Indicator indicator : INDICATORS) {
            float progress = (now - indicator.startedAt) / (float) indicator.duration();
            float fade = 1.0f - Mth.clamp((progress - 0.18f) / 0.82f, 0.0f, 1.0f);
            float opacity = indicator.hit ? fade : fade * (0.47f + 0.32f * indicator.strength);
            float displayYaw = DirectionConfusion.displayedYaw(indicator.yaw,
                    confused && confusionEnabled, indicator.seed, now);
            float angle = Mth.wrapDegrees(displayYaw - cameraYaw) * Mth.DEG_TO_RAD;
            float halfAngle = (indicator.hit ? 21.0f : 16.0f) * Mth.DEG_TO_RAD;
            float width = Math.max(indicator.hit ? 2.8f : 1.7f, radius * (indicator.hit ? 0.062f : 0.043f));
            drawArc(buffer, pose, centerX, centerY, radius, angle, halfAngle, width + 1.6f,
                    0x23181B, opacity * 0.65f);
            drawArc(buffer, pose, centerX, centerY, radius, angle, halfAngle, width,
                    indicator.hit ? 0xFF463F : 0xF3F5F8, opacity);
        }
        graphics.bufferSource().endBatch(renderType);
    }

    private static void drawArc(VertexConsumer buffer, Matrix4f pose, float centerX, float centerY,
                                float radius, float angle, float halfAngle, float width, int rgb, float opacity) {
        int color = (int) (opacity * 255.0f) << 24 | rgb;
        for (int segment = 0; segment < ARC_SEGMENTS; segment++) {
            float left = 2.0f * segment / ARC_SEGMENTS - 1.0f;
            float right = 2.0f * (segment + 1) / ARC_SEGMENTS - 1.0f;
            float first = angle + left * halfAngle;
            float second = angle + right * halfAngle;
            float firstWidth = width * (0.55f - 0.44f * left * left);
            float secondWidth = width * (0.55f - 0.44f * right * right);
            vertex(buffer, pose, centerX, centerY, radius - firstWidth, first, color);
            vertex(buffer, pose, centerX, centerY, radius - secondWidth, second, color);
            vertex(buffer, pose, centerX, centerY, radius + secondWidth, second, color);
            vertex(buffer, pose, centerX, centerY, radius + firstWidth, first, color);
        }
    }

    private static void vertex(VertexConsumer buffer, Matrix4f pose, float centerX, float centerY,
                               float radius, float angle, int color) {
        buffer.addVertex(pose, centerX + Mth.sin(angle) * radius, centerY - Mth.cos(angle) * radius, 0).setColor(color);
    }

    private record Indicator(float yaw, float strength, boolean hit, long startedAt, long seed) {
        boolean near(float otherYaw) {
            return Math.abs(Mth.wrapDegrees(otherYaw - yaw)) < MERGE_ANGLE;
        }

        long duration() {
            return hit ? 1150 : 720;
        }
    }

    private IncomingFireHud() {}
}

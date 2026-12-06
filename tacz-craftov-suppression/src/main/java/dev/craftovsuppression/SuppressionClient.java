package dev.craftovsuppression;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import org.lwjgl.opengl.GL11;

@EventBusSubscriber(modid = Suppression.ID, value = Dist.CLIENT)
public final class SuppressionClient {
    private static final ResourceLocation EFFECT =
            ResourceLocation.fromNamespaceAndPath(Suppression.ID, "shaders/post/suppression.json");
    private static ClientLevel level;
    private static LocalPlayer player;
    private static long lastUpdate;
    private static float pressure;
    private static Intensity intensity = Intensity.DEFAULT;
    private static PostChain effect;
    private static boolean loadFailed;
    private static int width;
    private static int height;

    static void receive(float strength, int ruleValue) {
        if (ruleValue <= 0) {
            pressure = 0.0f;
            return;
        }
        // Apply elapsed time at the previous recovery rate before changing it.
        boolean active = updatePressure();
        intensity = Intensity.fromGameRule(ruleValue);
        if (!active || !Float.isFinite(strength) || strength <= 0.0f) return;
        pressure += (1.0f - pressure) * 0.55f * Math.min(strength, 1.0f);
    }

    record Intensity(float visualMultiplier, float recoveryMultiplier) {
        private static final Intensity DEFAULT = new Intensity(1.0f, 1.0f);

        static Intensity fromGameRule(int value) {
            int clamped = Mth.clamp(value, 0, Suppression.MAX_INTENSITY);
            if (clamped <= Suppression.DEFAULT_INTENSITY) {
                return new Intensity(clamped / (float) Suppression.DEFAULT_INTENSITY, 1.0f);
            }
            float aboveDefault = (clamped - Suppression.DEFAULT_INTENSITY)
                    / (float) (Suppression.MAX_INTENSITY - Suppression.DEFAULT_INTENSITY);
            return new Intensity(Mth.lerp(aboveDefault, 1.0f, 4.0f), Mth.lerp(aboveDefault, 1.0f, 1.7f));
        }
    }

    private static boolean updatePressure() {
        var client = Minecraft.getInstance();
        long now = Util.getMillis();
        if (client.player != player || client.level != level) {
            pressure = 0.0f;
            player = client.player;
            level = client.level;
            lastUpdate = now;
        }
        if (player == null || level == null || !player.isAlive() || player.isSpectator()
                || !SuppressionConfig.CLIENT.isLoaded()) {
            pressure = 0.0f;
            return false;
        }
        float recoveryMillis = SuppressionConfig.RECOVERY_MILLIS.get() * intensity.recoveryMultiplier();
        pressure = Math.max(0.0f, pressure - (now - lastUpdate) / recoveryMillis);
        lastUpdate = now;
        return true;
    }

    public static void render() {
        if (!updatePressure() || pressure <= 0.0f || loadFailed) return;
        float scaledPressure = pressure * intensity.visualMultiplier();
        float remaining = 1.0f - (float) player.getAttributeValue(Suppression.VISUAL_REDUCTION);
        float vignette = Math.min(1.0f, scaledPressure * SuppressionConfig.VIGNETTE.get().floatValue()) * remaining;
        float blur = scaledPressure * SuppressionConfig.BLUR.get().floatValue() * remaining;
        float colorShift = scaledPressure * SuppressionConfig.CHROMATIC_ABERRATION.get().floatValue() * remaining;
        if (vignette == 0.0f && blur == 0.0f && colorShift == 0.0f) return;

        var client = Minecraft.getInstance();
        var target = client.getMainRenderTarget();
        if (target.width <= 0 || target.height <= 0 || !prepareEffect(client, target)) return;
        effect.setUniform("Darken", vignette);
        effect.setUniform("BlurRadius", blur);
        effect.setUniform("ColorShift", colorShift);

        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int depthFunction = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        try {
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            effect.process(0.0f);
        } finally {
            RenderSystem.depthMask(depthMask);
            RenderSystem.depthFunc(depthFunction);
            if (depth) RenderSystem.enableDepthTest();
            if (blend) RenderSystem.enableBlend();
            target.bindWrite(true);
        }
    }

    private static boolean prepareEffect(Minecraft client, RenderTarget target) {
        if (effect == null) {
            try {
                effect = new PostChain(client.getTextureManager(), client.getResourceManager(), target, EFFECT);
            } catch (IOException exception) {
                loadFailed = true;
                Suppression.LOGGER.warn("Could not load the TaCZ Craftov Suppression shader", exception);
                return false;
            }
        }
        if (width != target.width || height != target.height) {
            width = target.width;
            height = target.height;
            effect.resize(width, height);
        }
        return true;
    }

    public static void releaseEffect() {
        if (effect != null) {
            effect.close();
            effect = null;
        }
        loadFailed = false;
        width = 0;
        height = 0;
    }

    @SubscribeEvent
    static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> releaseEffect());
    }

    @SubscribeEvent
    static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        pressure = 0.0f;
        intensity = Intensity.DEFAULT;
        player = null;
        level = null;
    }

    private SuppressionClient() {}
}

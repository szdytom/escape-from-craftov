package dev.craftovsuppression;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = Suppression.ID, value = Dist.CLIENT)
final class DirectionConfusionClient {
    private static boolean enabled = true;
    private static int angle = DirectionConfusion.DEFAULT_ANGLE;
    private static int recovery = DirectionConfusion.DEFAULT_RECOVERY_TICKS;
    private static boolean confused;
    private static float spatialStrength;
    private static long lastEnvelopeMillis;
    private static boolean envelopeReady;
    private static ClientLevel level;
    private static LocalPlayer player;

    static void receiveState(IncomingFire.DirectionState state) {
        enabled = state.enabled();
        angle = state.angle();
        recovery = state.recovery();
        confused = state.enabled() && state.confused();
    }

    static boolean confused() {
        return enabled && confused;
    }

    static float spatialStrength() {
        return spatialStrength;
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (client.level != level || client.player != player) {
            if (level != null || player != null) reset();
            level = client.level;
            player = client.player;
        }
        long now = Util.getMillis();
        if (!envelopeReady) {
            lastEnvelopeMillis = now;
            envelopeReady = true;
        }
        long elapsed = Math.max(0L, now - lastEnvelopeMillis);
        lastEnvelopeMillis = now;
        spatialStrength = SpatialAudioEnvelope.step(spatialStrength, confused(), elapsed);
    }

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
        level = null;
        player = null;
    }

    private static void reset() {
        enabled = true;
        angle = DirectionConfusion.DEFAULT_ANGLE;
        recovery = DirectionConfusion.DEFAULT_RECOVERY_TICKS;
        confused = false;
        spatialStrength = 0.0f;
        lastEnvelopeMillis = 0L;
        envelopeReady = false;
        SpatialAudioFocus.reset();
    }

    private DirectionConfusionClient() {}
}

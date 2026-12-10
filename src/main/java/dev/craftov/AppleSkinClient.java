package dev.craftov;

import dev.craftov.mixin.MobEffectInstanceAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import squeek.appleskin.ModConfig;
import squeek.appleskin.api.event.HUDOverlayEvent;
import squeek.appleskin.client.HUDOverlayHandler;

final class AppleSkinClient {
    private static int heartBarHeight;

    private AppleSkinClient() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(HUDOverlayEvent.HealthRestored.class, event -> event.setCanceled(true));
        NeoForge.EVENT_BUS.addListener(RenderGuiLayerEvent.Pre.class, AppleSkinClient::captureHeartBarHeight);
        NeoForge.EVENT_BUS.addListener(RenderGuiLayerEvent.Post.class, AppleSkinClient::renderPotionHealth);
    }

    private static void captureHeartBarHeight(RenderGuiLayerEvent.Pre event) {
        if (VanillaGuiLayers.PLAYER_HEALTH.equals(event.getName())) {
            heartBarHeight = Minecraft.getInstance().gui.leftHeight;
        }
    }

    private static void renderPotionHealth(RenderGuiLayerEvent.Post event) {
        if (!VanillaGuiLayers.PLAYER_HEALTH.equals(event.getName()) || !ModConfig.SHOW_FOOD_HEALTH_HUD_OVERLAY.get()) return;

        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || client.getCameraEntity() != player || !player.isAlive()) return;
        float health = player.getHealth();
        float maxHealth = player.getMaxHealth();
        if (health >= maxHealth) return;

        var stack = player.getMainHandItem();
        if (!stack.is(Items.POTION) && ModConfig.SHOW_FOOD_VALUES_OVERLAY_WHEN_OFFHAND.get()) {
            stack = player.getOffhandItem();
        }
        if (!stack.is(Items.POTION)) return;

        var potion = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        float predicted = Math.min(maxHealth, health + potionHealing(potion, player.getEffect(MobEffects.REGENERATION)));
        if (predicted <= health) return;

        var graphics = event.getGuiGraphics();
        float alpha = ModConfig.MAX_HUD_OVERLAY_FLASH_ALPHA.get().floatValue();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 1);
        HUDOverlayHandler.drawHealthOverlay(health, predicted, player, graphics,
                graphics.guiWidth() / 2 - 91, graphics.guiHeight() - heartBarHeight, alpha, client.gui.getGuiTicks());
        graphics.pose().popPose();
    }

    static float potionHealing(PotionContents potion, MobEffectInstance activeRegeneration) {
        float instantHealing = 0;
        MobEffectInstance regeneration = null;
        for (var effect : potion.getAllEffects()) {
            if (effect.getEffect().equals(MobEffects.HEAL)) {
                instantHealing += Math.max(0, 4 << effect.getAmplifier());
            } else if (effect.getEffect().equals(MobEffects.REGENERATION)
                    && (activeRegeneration == null || !activeRegeneration.isInfiniteDuration())) {
                if (regeneration == null) {
                    regeneration = new MobEffectInstance(activeRegeneration == null ? effect : activeRegeneration);
                }
                regeneration.update(effect);
            }
        }
        if (regeneration == null) return instantHealing;

        int alreadyScheduled = activeRegeneration == null ? 0 : regenerationTicks(activeRegeneration, 0);
        // A weaker effect can wait behind a stronger one. Both durations count down while it waits.
        int elapsed = 0;
        int scheduled = 0;
        for (var effect = regeneration; effect != null; effect = ((MobEffectInstanceAccessor) effect).craftov$getHiddenEffect()) {
            if (effect.isInfiniteDuration()) return Float.POSITIVE_INFINITY;
            if (effect.getDuration() <= elapsed) break;
            scheduled += regenerationTicks(effect, elapsed);
            elapsed = effect.getDuration();
        }
        return instantHealing + Math.max(0, scheduled - alreadyScheduled);
    }

    private static int regenerationTicks(MobEffectInstance effect, int elapsed) {
        int interval = Math.max(1, 50 >> effect.getAmplifier());
        return (effect.getDuration() - elapsed) / interval;
    }
}

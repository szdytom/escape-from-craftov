package dev.craftov;

import com.tacz.guns.api.item.IGun;
import dev.searchablecrates.LootBag;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
public final class RaidLootClient {
    private RaidLootClient() {}

    @SubscribeEvent
    static void registerHud(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.CROSSHAIR, Craftov.id("loot_interaction"), (graphics, delta) -> {
            var client = Minecraft.getInstance();
            if (client.options.hideGui || !canShowHint(client) || IGun.mainHandHoldGun(client.player)) return;
            if (!(client.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LootBag bag)
                    || !client.player.canInteractWithEntity(bag.getBoundingBox(), 0)) return;
            var hint = Component.translatable("hud.craftov.open_loot_bag", client.options.keyUse.getTranslatedKeyMessage());
            graphics.drawCenteredString(client.font, hint, graphics.guiWidth() / 2, graphics.guiHeight() / 2 + 14,
                    0xFFFFFF);
        });
    }

    private static boolean canShowHint(Minecraft client) {
        return client.player != null && client.gameMode != null && client.screen == null
                && client.getCameraEntity() == client.player && client.player.isAlive() && !client.player.isSpectator()
                && !RaidReviveClient.downed() && RaidDestination.isArena(client.player.level().dimension());
    }
}

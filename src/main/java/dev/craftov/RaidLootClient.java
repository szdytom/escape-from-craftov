package dev.craftov;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.input.InteractKey;
import dev.searchablecrates.LootBag;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
public final class RaidLootClient {
    private static boolean usedOnGround;

    private RaidLootClient() {}

    @SubscribeEvent
    static void resetUse(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (client.screen != null || !client.options.keyUse.isDown()) usedOnGround = false;
    }

    @SubscribeEvent
    static void useItem(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        var client = Minecraft.getInstance();
        if (!canPick(client) || IGun.mainHandHoldGun(client.player)
                && !InteractKey.sharesUseBinding(client.options.keyUse)) return;
        var item = groundTarget(client);
        if (item == null) return;
        if (!usedOnGround) {
            usedOnGround = true;
            client.gameMode.interact(client.player, item, InteractionHand.MAIN_HAND);
        }
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    public static boolean pickUpWithGun(boolean fromController) {
        var client = Minecraft.getInstance();
        if (!canPick(client) || !IGun.mainHandHoldGun(client.player)
                || !fromController && InteractKey.sharesUseBinding(client.options.keyUse)) return false;
        var item = groundTarget(client);
        if (item == null) return false;
        client.gameMode.interact(client.player, item, InteractionHand.MAIN_HAND);
        return true;
    }

    @SubscribeEvent
    static void registerHud(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.CROSSHAIR, Craftov.id("loot_interaction"), (graphics, delta) -> {
            var client = Minecraft.getInstance();
            if (client.options.hideGui || !canPick(client)) return;
            boolean holdingGun = IGun.mainHandHoldGun(client.player);
            Component hint;
            var item = groundTarget(client);
            if (item != null) {
                var key = holdingGun ? InteractKey.INTERACT_KEY : client.options.keyUse;
                var stack = item.getItem();
                hint = Component.translatable("hud.craftov.pick_up_loot", key.getTranslatedKeyMessage(),
                        stack.getHoverName(), stack.getCount());
            } else if (!holdingGun && client.hitResult instanceof EntityHitResult hit
                    && hit.getEntity() instanceof LootBag
                    && client.player.canInteractWithEntity(hit.getEntity().getBoundingBox(), 0)) {
                hint = Component.translatable("hud.craftov.open_loot_bag", client.options.keyUse.getTranslatedKeyMessage());
            } else {
                return;
            }
            graphics.drawCenteredString(client.font, hint, graphics.guiWidth() / 2, graphics.guiHeight() / 2 + 14,
                    0xFFFFFF);
        });
    }

    private static boolean canPick(Minecraft client) {
        return client.player != null && client.gameMode != null && client.screen == null
                && client.getCameraEntity() == client.player && client.player.isAlive() && !client.player.isSpectator()
                && !RaidReviveClient.downed() && RaidDestination.isArena(client.player.level().dimension());
    }

    private static ItemEntity groundTarget(Minecraft client) {
        // Give actual entity interactions, including teammate rescue, priority.
        if (client.hitResult instanceof EntityHitResult) return null;
        var player = client.player;
        Vec3 start = player.getEyePosition();
        double range = player.entityInteractionRange();
        if (client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK) {
            range = Math.min(range, start.distanceTo(client.hitResult.getLocation()));
        }
        Vec3 end = start.add(player.getViewVector(1).scale(range));
        var target = ProjectileUtil.getEntityHitResult(player.level(), player, start, end, new AABB(start, end).inflate(0.2),
                entity -> entity instanceof ItemEntity item && item.isAlive() && !item.hasPickUpDelay()
                        && player.canInteractWithEntity(item.getBoundingBox(), 0) && player.hasLineOfSight(item), 0.1F);
        return target == null ? null : (ItemEntity) target.getEntity();
    }
}

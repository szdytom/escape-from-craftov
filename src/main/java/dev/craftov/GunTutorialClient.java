package dev.craftov;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.client.input.AimKey;
import com.tacz.guns.client.input.ReloadKey;
import com.tacz.guns.client.input.ShootKey;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import dev.searchablecrates.SearchableCrates;
import java.util.Arrays;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
public final class GunTutorialClient {
    private static final SystemToast.SystemToastId GUN_HINT = new SystemToast.SystemToastId(8000L);
    private static boolean controlsShown;
    private static boolean reloadShown;
    private static boolean unloadShown;

    public static void processOptions(Options.FieldAccess fields) {
        controlsShown = fields.process("craftovGunControlsShown", controlsShown);
        reloadShown = fields.process("craftovGunReloadShown", reloadShown);
        unloadShown = fields.process("craftovGunUnloadShown", unloadShown);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (controlsShown && reloadShown && unloadShown) return;
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || !player.isAlive() || player.isSpectator() || client.isPaused()) return;

        boolean changed = false;
        if (!controlsShown && !ShootKey.SHOOT_KEY.isUnbound() && !AimKey.AIM_KEY.isUnbound()
                && player.getInventory().contains(stack -> stack.getItem() instanceof IGun)) {
            show(client, "gun_controls", ShootKey.SHOOT_KEY, AimKey.AIM_KEY);
            controlsShown = true;
            changed = true;
        }
        if (!reloadShown && !ReloadKey.RELOAD_KEY.isUnbound() && client.screen == null) {
            var held = player.getMainHandItem();
            if (held.getItem() instanceof IGun gun && !gun.useInventoryAmmo(held)
                    && gun.getCurrentAmmoCount(held) <= 0 && !gun.hasBulletInBarrel(held)) {
                show(client, "gun_reload", ReloadKey.RELOAD_KEY);
                reloadShown = true;
                changed = true;
            }
        }
        var menu = player.containerMenu;
        if (!unloadShown && !InventoryUnloadClient.UNLOAD_KEY.isUnbound()
                && client.screen instanceof AbstractContainerScreen<?> container
                && container.getMenu() == menu && SearchableCrates.isLootBagMenu(menu) && menu.getCarried().isEmpty()
                && NetworkRegistry.hasChannel(player.connection, InventoryUnload.TYPE.id())
                && hasUnloadableGun(menu, player)) {
            show(client, "gun_unload", InventoryUnloadClient.UNLOAD_KEY);
            unloadShown = true;
            changed = true;
        }
        if (changed) client.options.save();
    }

    private static boolean hasUnloadableGun(AbstractContainerMenu menu, Player player) {
        for (var slot : menu.slots) {
            if (slot.container == player.getInventory()) continue;
            var stack = slot.getItem();
            if (!(stack.getItem() instanceof AbstractGunItem gun) || !InventoryUnload.canUnloadFrom(menu, slot, player)) continue;
            var index = InventoryUnload.unloadIndex(stack, gun);
            if (index != null && (gun.getCurrentAmmoCount(stack) > 0
                    || index.getGunData().getBolt() != Bolt.OPEN_BOLT && gun.hasBulletInBarrel(stack))) return true;
        }
        return false;
    }

    private static void show(Minecraft client, String hint, KeyMapping... keys) {
        String prefix = "tutorial.craftov." + hint;
        var title = Component.translatable(prefix + ".title");
        var description = Component.translatable(prefix + ".description",
                Arrays.stream(keys).map(KeyMapping::getTranslatedKeyMessage).toArray());
        client.getToasts().addToast(SystemToast.multiline(client, GUN_HINT, title, description));
    }
}

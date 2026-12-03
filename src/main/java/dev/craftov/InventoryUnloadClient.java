package dev.craftov;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import top.theillusivec4.curios.client.gui.CuriosScreen;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
final class InventoryUnloadClient {
    private static final KeyMapping UNLOAD_KEY = new KeyMapping("key.craftov.inventory_unload",
            KeyConflictContext.GUI, KeyModifier.ALT, InputConstants.Type.KEYSYM, InputConstants.KEY_R,
            "key.categories.craftov");

    @SubscribeEvent
    public static void registerKey(RegisterKeyMappingsEvent event) {
        event.register(UNLOAD_KEY);
    }

    @SubscribeEvent
    public static void keyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (unload(event.getScreen(), InputConstants.getKey(event.getKeyCode(), event.getScanCode()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void mousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (unload(event.getScreen(), InputConstants.Type.MOUSE.getOrCreate(event.getButton()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        if (UNLOAD_KEY.isUnbound()) return;
        var slot = hoveredInventorySlot(Minecraft.getInstance().screen);
        var stack = event.getItemStack();
        if (slot == null || slot.getItem() != stack || !(stack.getItem() instanceof AbstractGunItem gun)
                || gun.useInventoryAmmo(stack)) return;
        var index = TimelessAPI.getCommonGunIndex(gun.getGunId(stack)).orElse(null);
        if (index != null && index.canUnloadAmmo()) {
            String label = slot.container == Minecraft.getInstance().player.getInventory()
                    ? "tooltip.craftov.inventory_unload" : "tooltip.craftov.container_unload";
            event.getToolTip().add(Component.translatable(label,
                    UNLOAD_KEY.getTranslatedKeyMessage()).withStyle(ChatFormatting.GRAY));
        }
    }

    private static boolean unload(Screen screen, InputConstants.Key key) {
        if (!UNLOAD_KEY.isActiveAndMatches(key) || !(screen instanceof AbstractContainerScreen<?> container)) {
            return false;
        }
        var slot = hoveredInventorySlot(container);
        if (slot == null) return false;
        var stack = slot.getItem();
        if (!(stack.getItem() instanceof AbstractGunItem gun)) return false;
        PacketDistributor.sendToServer(new InventoryUnload(container.getMenu().containerId,
                slot.index, gun.getGunId(stack)));
        return true;
    }

    private static Slot hoveredInventorySlot(Screen screen) {
        if (!(screen instanceof AbstractContainerScreen<?> container)) return null;
        // Both inventory screens hide their slots when the recipe book takes over a narrow window.
        if (container instanceof RecipeUpdateListener recipes && recipes.getRecipeBookComponent().isVisible()
                && (container instanceof CuriosScreen curios ? curios.widthTooNarrow : container.width < 379)) return null;
        var menu = container.getMenu();
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || !player.isAlive() || player.isSpectator() || player.containerMenu != menu
                || !menu.getCarried().isEmpty()
                || !NetworkRegistry.hasChannel(player.connection, InventoryUnload.TYPE.id())) return null;
        var slot = container.getSlotUnderMouse();
        return InventoryUnload.canUnloadFrom(menu, slot, player) ? slot : null;
    }
}

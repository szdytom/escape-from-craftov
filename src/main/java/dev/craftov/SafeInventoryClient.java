package dev.craftov;

import dev.craftov.mixin.ImageButtonAccessor;
import java.util.List;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import top.theillusivec4.curios.client.gui.CuriosScreen;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
final class SafeInventoryClient {
    private static final int PANEL_X = 97;
    private static final int PANEL_WIDTH = 75;
    private static final Component TITLE = Component.translatable("container.craftov.safe");

    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post event) {
        var screen = event.getScreen();
        if (!(screen instanceof InventoryScreen || screen instanceof CuriosScreen)) return;
        var book = ((RecipeUpdateListener) screen).getRecipeBookComponent();
        if (screen.getFocused() == book) screen.setFocused(null);
        for (var listener : List.copyOf(event.getListenersList())) {
            if (listener == book || listener instanceof ImageButton button
                    && ((ImageButtonAccessor) button).craftov$sprites() == RecipeBookComponent.RECIPE_BUTTON_SPRITES) {
                event.removeListener(listener);
            }
        }
    }

    @SubscribeEvent
    public static void background(ContainerScreenEvent.Render.Background event) {
        var screen = event.getContainerScreen();
        if (!hasSafePanel(screen)) return;
        var graphics = event.getGuiGraphics();
        var texture = AbstractContainerScreen.INVENTORY_LOCATION;
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        // Stretch the blank area below the crafting grid over the original slots and arrow.
        graphics.blit(texture, left + PANEL_X, top + 17, PANEL_WIDTH, 36, PANEL_X, 53, PANEL_WIDTH, 12, 256, 256);
        for (int index = InventoryMenu.CRAFT_SLOT_START; index < InventoryMenu.CRAFT_SLOT_END; index++) {
            var slot = screen.getMenu().getSlot(index);
            if (slot.isActive()) graphics.blit(texture, left + slot.x - 1, top + slot.y - 1, 7, 83, 18, 18);
        }
    }

    @SubscribeEvent
    public static void foreground(ContainerScreenEvent.Render.Foreground event) {
        var screen = event.getContainerScreen();
        if (!hasSafePanel(screen)) return;
        var graphics = event.getGuiGraphics();
        graphics.blit(AbstractContainerScreen.INVENTORY_LOCATION, PANEL_X, 6, PANEL_X, 53, PANEL_WIDTH, 11);
        graphics.drawString(screen.getMinecraft().font, TITLE, PANEL_X, 6, 0x404040, false);
    }

    private static boolean hasSafePanel(AbstractContainerScreen<?> screen) {
        return screen instanceof InventoryScreen || screen instanceof CuriosScreen;
    }
}

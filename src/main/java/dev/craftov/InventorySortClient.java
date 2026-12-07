package dev.craftov;

import fuzs.lockedinslots.config.WorldSlotsStorage;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import top.theillusivec4.curios.client.gui.CuriosScreen;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
final class InventorySortClient {
    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen || event.getScreen() instanceof CuriosScreen)) return;
        var screen = (AbstractContainerScreen<?>) event.getScreen();
        for (var order : InventorySort.Order.values()) {
            var button = new SortButton(screen, order);
            button.update(screen);
            event.addListener(button);
        }
    }

    @SubscribeEvent
    public static void updateButtons(ScreenEvent.Render.Pre event) {
        if (event.getScreen() instanceof AbstractContainerScreen<?> screen) {
            for (var child : screen.children()) {
                if (child instanceof SortButton button) button.update(screen);
            }
        }
    }

    private static boolean showButtons(AbstractContainerScreen<?> screen) {
        var player = Minecraft.getInstance().player;
        if (!CraftovClient.hasTradePrices() || player == null
                || !NetworkRegistry.hasChannel(player.connection, InventorySort.TYPE.id())) return false;
        boolean narrow = screen instanceof CuriosScreen curios ? curios.widthTooNarrow : screen.width < 379;
        return !narrow || !((RecipeUpdateListener) screen).getRecipeBookComponent().isVisible();
    }

    private static void requestSort(AbstractContainerScreen<?> screen, InventorySort.Order order) {
        var player = Minecraft.getInstance().player;
        if (player == null || !showButtons(screen) || !InventorySort.canSort(player, screen.getMenu())) return;

        var request = new InventorySort(screen.getMenu().containerId, order);
        int lockedSlots = lockedBackpackSlots();
        if (lockedSlots == 0) {
            PacketDistributor.sendToServer(request);
        } else if (NetworkRegistry.hasChannel(player.connection, InventorySort.WithLocks.TYPE.id())) {
            PacketDistributor.sendToServer(new InventorySort.WithLocks(request, lockedSlots));
        } else {
            player.displayClientMessage(Component.translatable("message.craftov.inventory_sort.locked_slots_unsupported"),
                    true);
        }
    }

    private static int lockedBackpackSlots() {
        if (!ModList.get().isLoaded("lockedinslots")) return 0;
        var lockedSlots = WorldSlotsStorage.getLockedSlots();
        int mask = 0;
        for (int slot = Inventory.getSelectionSize(); slot < Inventory.INVENTORY_SIZE; slot++) {
            if (lockedSlots.contains(slot)) mask |= InventorySort.backpackSlotBit(slot);
        }
        return mask;
    }

    private static final class SortButton extends Button {
        private static final int WIDTH = 14;
        private static final int HEIGHT = 16;
        private static final int GAP = 1;
        private static final int ROW_WIDTH = InventorySort.Order.values().length * (WIDTH + GAP) - GAP;
        private static final int RIGHT_INSET = 7;
        private final int column;

        SortButton(AbstractContainerScreen<?> screen, InventorySort.Order order) {
            super(0, 0, WIDTH, HEIGHT, Component.translatable(key(order) + ".label"),
                    button -> requestSort(screen, order), narration -> Component.translatable(key(order) + ".tooltip"));
            this.column = order.ordinal();
            setTooltip(Tooltip.create(Component.translatable(key(order) + ".tooltip")));
        }

        void update(AbstractContainerScreen<?> screen) {
            int right = screen.getGuiLeft() + screen.getXSize() - RIGHT_INSET;
            setPosition(right - ROW_WIDTH + column * (WIDTH + GAP), screen.getGuiTop() + 66);
            visible = showButtons(screen);
            active = visible && InventorySort.canSort(Minecraft.getInstance().player, screen.getMenu());
        }

        @Override
        public void renderString(GuiGraphics graphics, Font font, int color) {
            renderScrollingString(graphics, font, 1, color);
        }

        private static String key(InventorySort.Order order) {
            return "button.craftov.inventory_sort." + order.name().toLowerCase(Locale.ROOT);
        }
    }
}

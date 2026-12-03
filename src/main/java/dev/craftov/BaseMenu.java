package dev.craftov;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

final class BaseMenu extends AbstractContainerMenu {
    private static final int TOP = 54;

    private final ServerPlayer viewer;
    private final RaidServer game;
    private final BlockPos block;
    private MenuState displayed;
    private final SimpleContainer icons = new SimpleContainer(TOP);

    BaseMenu(int id, Inventory inventory, ServerPlayer viewer, RaidServer game, BlockPos block) {
        super(MenuType.GENERIC_9x6, id);
        this.viewer = viewer;
        this.game = game;
        this.block = block;
        for (int slot = 0; slot < TOP; slot++) {
            int x = 8 + (slot % 9) * 18;
            int y = 18 + (slot / 9) * 18;
            addSlot(new Slot(icons, slot, x, y) {
                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 140 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 198));
        }
        refresh();
    }

    private record MenuState(boolean running, boolean preparing, boolean ready, boolean cinderUnlocked,
                             boolean snowUnlocked, RaidDestination destination) {}

    private void refresh() {
        TeamData team = game.team();
        var state = new MenuState(game.running(), game.preparing(), game.isReady(viewer), team.cinderUnlocked,
                Operations.complete(team, Operations.FINAL), game.activeDestination());
        if (state.equals(displayed)) return;
        displayed = state;
        if (game.preparing()) {
            icons.setItem(20, ItemStack.EMPTY);
            icons.setItem(22, label(Items.CLOCK,
                    Component.translatable("deployment.craftov.preparing", game.activeDestination().title())));
            icons.setItem(24, ItemStack.EMPTY);
            icons.setItem(26, ItemStack.EMPTY);
        } else if (game.running()) {
            icons.setItem(20, ItemStack.EMPTY);
            icons.setItem(22, label(Items.SPYGLASS,
                    Component.translatable("deployment.craftov.observe", game.activeDestination().title())));
            icons.setItem(24, ItemStack.EMPTY);
            icons.setItem(26, ItemStack.EMPTY);
        } else {
            boolean ready = game.isReady(viewer);
            icons.setItem(20, label(ready ? Items.LIME_DYE : Items.GRAY_DYE,
                    Component.translatable(ready ? "deployment.craftov.ready" : "deployment.craftov.mark_ready"),
                    Component.translatable("deployment.craftov.squad"),
                    Component.translatable("deployment.craftov.field_kit")));
            icons.setItem(22, label(Items.COMPASS, RaidDestination.YARD.title(),
                    Component.translatable("deployment.craftov.launch_hint")));
            icons.setItem(24, team.cinderUnlocked
                    ? label(Items.NETHER_BRICKS, RaidDestination.CINDER.title(),
                            Component.translatable("deployment.craftov.launch_hint"))
                    : label(Craftov.CINDER_KEY.get(),
                            Component.translatable("deployment.craftov.locked", RaidDestination.CINDER.title()),
                            Component.translatable("deployment.craftov.cinder_hint")));
            icons.setItem(26, displayed.snowUnlocked
                    ? label(Items.PACKED_ICE, RaidDestination.SNOW.title(), Component.translatable("deployment.craftov.launch_hint"))
                    : label(Items.SNOW_BLOCK, Component.translatable("deployment.craftov.locked", RaidDestination.SNOW.title()),
                            Component.translatable("deployment.craftov.snow_hint")));
        }
    }

    private static ItemStack label(net.minecraft.world.item.Item item, Component title, Component... lines) {
        var stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, title.copy().withStyle(style -> style.withItalic(false)));
        decorate(stack, lines);
        return stack;
    }

    static void decorate(ItemStack stack, Component... lines) {
        stack.set(DataComponents.LORE, new ItemLore(java.util.Arrays.stream(lines)
                .<Component>map(line -> line.copy().withStyle(ChatFormatting.GRAY)).toList()));
        TradePrices.markMenuIcon(stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return player == viewer && game.validMenu(viewer, block);
    }

    @Override
    public void broadcastChanges() {
        if (stillValid(viewer)) refresh();
        super.broadcastChanges();
    }

    @Override
    public void clicked(int slot, int button, ClickType click, Player player) {
        if (!stillValid(player)) return;
        if (slot >= 0 && slot < TOP) {
            if (getCarried().isEmpty() && click == ClickType.PICKUP && button == 0) action(slot);
            return;
        }
        super.clicked(slot, button, click, player);
    }

    private void action(int slot) {
        if (game.running()) {
            if (slot == 22) game.observe(viewer);
        } else if (slot == 20) {
            game.toggleReady(viewer);
        } else if (slot == 22 || slot == 24 || slot == 26) {
            game.launch(viewer, switch (slot) {
                case 22 -> RaidDestination.YARD;
                case 24 -> RaidDestination.CINDER;
                default -> RaidDestination.SNOW;
            });
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}

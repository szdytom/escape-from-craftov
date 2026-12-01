package dev.craftov;

import java.util.List;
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
    private static final int FIRST_OFFER = 9;
    private static final int BACK = 45;
    private static final int NEXT = 53;

    private final ServerPlayer viewer;
    private final RaidServer game;
    private final RaidConfig.Station station;
    private final BlockPos block;
    private final int page;
    private MenuState displayed;
    private final SimpleContainer icons = new SimpleContainer(TOP);

    BaseMenu(int id, Inventory inventory, ServerPlayer viewer, RaidServer game,
             RaidConfig.Station station, BlockPos block, int page) {
        super(MenuType.GENERIC_9x6, id);
        this.viewer = viewer;
        this.game = game;
        this.station = station;
        this.block = block;
        this.page = page;
        for (int slot = 0; slot < TOP; slot++) {
            int x = 8 + (slot % 9) * 18;
            int y = 18 + (slot / 9) * 18;
            if (isStash() && slot < TeamData.PAGE_SIZE) {
                addSlot(new Slot(game.team().page(page), slot, x, y) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            } else {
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

    static Component title(RaidConfig.Station station) {
        return switch (station) {
            case STASH -> Component.literal("Old Warehouse (withdraw only)");
            case ARMORER -> Component.literal("Yard Armory");
            case QUARTERMASTER -> Component.literal("Quartermaster");
            case TASKS -> Component.literal("Team Contracts");
            case DEPARTURE -> Component.translatable("deployment.craftov.title");
        };
    }

    private record MenuState(long funds, int quest, int progress, int boughtChests, boolean running,
                             boolean preparing, boolean ready, boolean cinderUnlocked, RaidDestination destination) {}

    private void refresh() {
        TeamData team = game.team();
        var stateBeforeRefresh = new MenuState(team.funds, team.quest, team.progress, team.boughtChests,
                game.running(), game.preparing(), game.isReady(viewer), team.cinderUnlocked, game.activeDestination());
        if (stateBeforeRefresh.equals(displayed)) return;
        displayed = stateBeforeRefresh;
        if (isStash()) {
            icons.setItem(BACK, page > 0 ? label(Items.ARROW, "Previous page") : ItemStack.EMPTY);
            icons.setItem(NEXT, page + 1 < team.pageCount() ? label(Items.ARROW, "Next page") : ItemStack.EMPTY);
            icons.setItem(49, label(Items.BARREL, "Warehouse page " + (page + 1) + " / " + team.pageCount(),
                    "Move your old supplies to your own chests."));
        } else if (isVendor()) {
            icons.setItem(4, label(Items.GOLD_INGOT, "Team funds: " + team.funds,
                    "Left-click an offer to buy it into your inventory.",
                    "Right-click a carried item here to sell one."));
            refreshOffers();
        } else if (station == RaidConfig.Station.TASKS) {
            var quests = game.rules().quests();
            for (int index = 0; index < quests.size(); index++) {
                var quest = quests.get(index);
                String state = index < team.quest ? "Complete" : index == team.quest
                        ? "In progress: " + team.progress + " / " + quest.amount() : "Locked";
                icons.setItem(FIRST_OFFER + index, label(index < team.quest ? Items.WRITTEN_BOOK : Items.BOOK,
                        quest.name(), quest.description(), state, "Team reward: " + quest.reward()));
            }
        } else if (game.preparing()) {
            icons.setItem(20, ItemStack.EMPTY);
            icons.setItem(22, label(Items.CLOCK,
                    Component.translatable("deployment.craftov.preparing", game.activeDestination().title())));
            icons.setItem(24, ItemStack.EMPTY);
        } else if (game.running()) {
            icons.setItem(20, ItemStack.EMPTY);
            icons.setItem(22, label(Items.SPYGLASS,
                    Component.translatable("deployment.craftov.observe", game.activeDestination().title())));
            icons.setItem(24, ItemStack.EMPTY);
        } else {
            boolean ready = game.isReady(viewer);
            icons.setItem(20, label(ready ? Items.LIME_DYE : Items.GRAY_DYE,
                    Component.translatable(ready ? "deployment.craftov.ready" : "deployment.craftov.mark_ready"),
                    Component.translatable("deployment.craftov.squad")));
            icons.setItem(22, label(Items.COMPASS, RaidDestination.YARD.title(),
                    Component.translatable("deployment.craftov.launch_hint")));
            icons.setItem(24, team.cinderUnlocked
                    ? label(Items.NETHER_BRICKS, RaidDestination.CINDER.title(),
                            Component.translatable("deployment.craftov.launch_hint"))
                    : label(Craftov.CINDER_KEY.get(),
                            Component.translatable("deployment.craftov.locked", RaidDestination.CINDER.title()),
                            Component.translatable("deployment.craftov.cinder_hint")));
        }
    }

    private void refreshOffers() {
        List<RaidConfig.Trade> offers = game.rules().vendors().get(station);
        for (int index = 0; index < offers.size(); index++) {
            var offer = offers.get(index);
            var icon = offer.stack().create();
            var sale = game.prices().saleTooltip(icon.copyWithCount(1));
            icon.limitSize(icon.getMaxStackSize());
            var available = game.team().quest >= offer.unlock();
            decorate(icon, game.prices().buyTooltip(offer), sale,
                    Component.literal(available ? offer.isStorageChest() ? "Each team purchase raises the price."
                            : "Delivered to your inventory" : "Unlocks after contract " + offer.unlock()));
            icons.setItem(FIRST_OFFER + index, icon);
        }
    }

    private static ItemStack label(net.minecraft.world.item.Item item, String title, String... lines) {
        return label(item, Component.literal(title), java.util.Arrays.stream(lines)
                .map(Component::literal).toArray(Component[]::new));
    }

    private static ItemStack label(net.minecraft.world.item.Item item, Component title, Component... lines) {
        var stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, title.copy().withStyle(style -> style.withItalic(false)));
        decorate(stack, lines);
        return stack;
    }

    private static void decorate(ItemStack stack, Component... lines) {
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
        if (slot >= 0 && slot < TOP && (!isStash() || slot >= TeamData.PAGE_SIZE)) {
            if (click == ClickType.PICKUP && button == 0 && getCarried().isEmpty()) action(slot);
            return;
        }
        if (isVendor() && slot >= TOP && slot < slots.size() && button == 1
                && click == ClickType.PICKUP && getCarried().isEmpty()) {
            sell(slots.get(slot));
            return;
        }
        super.clicked(slot, button, click, player);
    }

    private void action(int slot) {
        if (isStash()) {
            if (slot == BACK && page > 0) game.menu(viewer, station, page - 1);
            if (slot == NEXT && page + 1 < game.team().pageCount()) game.menu(viewer, station, page + 1);
        } else if (isVendor()) {
            var offers = game.rules().vendors().get(station);
            int offerIndex = slot - FIRST_OFFER;
            if (offerIndex >= 0 && offerIndex < offers.size()) buy(offers.get(offerIndex));
        } else if (station == RaidConfig.Station.DEPARTURE) {
            if (game.running()) {
                if (slot == 22) game.observe(viewer);
            } else if (slot == 20) {
                game.toggleReady(viewer);
            } else if (slot == 22 || slot == 24) {
                game.launch(viewer, slot == 22 ? RaidDestination.YARD : RaidDestination.CINDER);
            }
        }
    }

    private void buy(RaidConfig.Trade offer) {
        TeamData team = game.team();
        if (team.quest < offer.unlock()) {
            RaidServer.message(viewer, "Complete more contracts to buy this.");
            return;
        }
        long price = game.prices().buyPrice(offer);
        if (team.funds < price) {
            RaidServer.message(viewer, "The team cannot afford this.");
            return;
        }
        ItemStack purchase = offer.stack().create();
        Inventory inventory = viewer.getInventory();
        if (!fits(inventory, purchase)) {
            RaidServer.message(viewer, "Make room in your inventory before buying this.");
            return;
        }
        inventory.add(purchase);
        team.funds -= price;
        if (offer.isStorageChest()) game.chestPurchased();
        team.setDirty();
        RaidServer.message(viewer, "Purchase added to your inventory.");
    }

    private static boolean fits(Inventory inventory, ItemStack purchase) {
        int remaining = purchase.getCount();
        for (ItemStack item : inventory.items) {
            if (item.isEmpty()) remaining -= inventory.getMaxStackSize(purchase);
            else if (ItemStack.isSameItemSameComponents(item, purchase)) {
                remaining -= Math.max(0, inventory.getMaxStackSize(item) - item.getCount());
            }
            if (remaining <= 0) return true;
        }
        return false;
    }

    private void sell(Slot slot) {
        var item = slot.getItem();
        if (item.isEmpty()) return;
        int price = game.prices().salePrice(item);
        if (price <= 0) {
            RaidServer.message(viewer, "The traders cannot buy this.");
            return;
        }
        slot.remove(1);
        slot.setChanged();
        game.team().credit(price);
        RaidServer.message(viewer, "Sold for " + price + ".");
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (!isStash() || index < 0 || index >= TeamData.PAGE_SIZE) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (!moveItemStackTo(stack, TOP, slots.size(), true)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }

    private boolean isStash() {
        return station == RaidConfig.Station.STASH;
    }

    private boolean isVendor() {
        return station == RaidConfig.Station.ARMORER || station == RaidConfig.Station.QUARTERMASTER;
    }
}

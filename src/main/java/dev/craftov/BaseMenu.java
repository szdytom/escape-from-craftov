package dev.craftov;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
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
        return Component.literal(switch (station) {
            case STASH -> "Old Warehouse (withdraw only)";
            case ARMORER -> "Yard Armory";
            case QUARTERMASTER -> "Quartermaster";
            case TASKS -> "Team Contracts";
            case DEPARTURE -> "Cargo Yard Deployment";
        });
    }

    private record MenuState(long funds, int quest, int progress, int boughtChests, boolean running, boolean preparing, boolean ready) {}

    private void refresh() {
        TeamData team = game.team();
        var stateBeforeRefresh = new MenuState(team.funds, team.quest, team.progress, team.boughtChests,
                game.running(), game.preparing(), game.isReady(viewer));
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
            List<RaidConfig.Trade> offers = game.rules().vendors().get(station);
            for (int index = 0; index < offers.size(); index++) {
                var offer = offers.get(index);
                var icon = offer.stack().create();
                int quantity = icon.getCount();
                icon.limitSize(icon.getMaxStackSize());
                String buy = "Buy: " + price(offer);
                if (icon.getCount() < quantity) buy += " for " + quantity;
                var available = team.quest >= offer.unlock();
                decorate(icon, icon.getHoverName(), buy,
                        available ? offer.isStorageChest() ? "Each team purchase raises the price."
                                : "Delivered to your inventory" : "Unlocks after contract " + offer.unlock());
                icons.setItem(FIRST_OFFER + index, icon);
            }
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
            icons.setItem(22, label(Items.CLOCK, "Preparing the cargo yard"));
            icons.setItem(24, ItemStack.EMPTY);
        } else if (game.running()) {
            icons.setItem(20, ItemStack.EMPTY);
            icons.setItem(22, label(Items.SPYGLASS, "Observe the running raid", "Fly freely inside the yard."));
            icons.setItem(24, ItemStack.EMPTY);
        } else {
            icons.setItem(20, label(game.isReady(viewer) ? Items.LIME_DYE : Items.GRAY_DYE,
                    game.isReady(viewer) ? "Ready" : "Mark ready", "Click to change your deployment status."));
            icons.setItem(22, ItemStack.EMPTY);
            icons.setItem(24, label(Items.COMPASS, "Deploy ready players",
                    "One to four players. Carry your supplies before deploying."));
        }
    }

    private static ItemStack label(net.minecraft.world.item.Item item, String title, String... lines) {
        var stack = new ItemStack(item);
        decorate(stack, Component.literal(title), lines);
        return stack;
    }

    private static void decorate(ItemStack stack, Component title, String... lines) {
        stack.set(DataComponents.CUSTOM_NAME, title.copy().withStyle(style -> style.withItalic(false)));
        stack.set(DataComponents.LORE, new ItemLore(java.util.Arrays.stream(lines)
                .<Component>map(line -> Component.literal(line).withStyle(ChatFormatting.GRAY)).toList()));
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
            if (game.running() && slot == 22) game.observe(viewer);
            if (!game.running() && slot == 20) game.toggleReady(viewer);
            if (!game.running() && slot == 24) game.launch(viewer);
        }
    }

    private void buy(RaidConfig.Trade offer) {
        TeamData team = game.team();
        if (team.quest < offer.unlock()) {
            RaidServer.message(viewer, "Complete more contracts to buy this.");
            return;
        }
        long price = price(offer);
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
        if (offer.isStorageChest() && team.boughtChests < Integer.MAX_VALUE) team.boughtChests++;
        team.setDirty();
        RaidServer.message(viewer, "Purchase added to your inventory.");
    }

    private long price(RaidConfig.Trade offer) {
        long increase = offer.isStorageChest() ? (long) game.rules().chestPriceStep() * game.team().boughtChests : 0;
        return offer.buy() + increase;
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
        int price = salePrice(item);
        if (price <= 0) {
            RaidServer.message(viewer, "The traders cannot buy this.");
            return;
        }
        slot.remove(1);
        slot.setChanged();
        game.team().funds += price;
        game.team().setDirty();
        RaidServer.message(viewer, "Sold for " + price + ".");
    }

    private int salePrice(ItemStack item) {
        for (var offers : game.rules().vendors().values()) {
            for (var offer : offers) {
                if (offer.sell() > 0 && offer.stack().matches(item)) return offer.sell();
            }
        }
        return game.rules().sell().getOrDefault(BuiltInRegistries.ITEM.getKey(item.getItem()), 0);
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

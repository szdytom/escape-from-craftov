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
    private static final int EXCHANGE = 6;
    private static final int ORNAMENT_DRAW = 7;

    private final ServerPlayer viewer;
    private final RaidServer game;
    private final RaidConfig.Station station;
    private final BlockPos block;
    private MenuState displayed;
    private final SimpleContainer icons = new SimpleContainer(TOP);

    BaseMenu(int id, Inventory inventory, ServerPlayer viewer, RaidServer game,
             RaidConfig.Station station, BlockPos block) {
        super(MenuType.GENERIC_9x6, id);
        this.viewer = viewer;
        this.game = game;
        this.station = station;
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

    static Component title(RaidConfig.Station station) {
        return switch (station) {
            case ARMORER -> Component.literal("Yard Armory");
            case QUARTERMASTER -> Component.literal("Quartermaster");
            case TASKS -> Component.translatable("quest.craftov.board");
            case DEPARTURE -> Component.translatable("deployment.craftov.title");
        };
    }

    private record MenuState(long funds, long magicPoints, int tier, int boughtChests, boolean running,
                             boolean preparing, boolean ready, boolean cinderUnlocked, boolean snowUnlocked,
                             boolean snowExtracted, RaidDestination destination) {}

    private void refresh() {
        TeamData team = game.team();
        var stateBeforeRefresh = new MenuState(team.funds, team.magicPoints, Operations.vendorTier(team), team.boughtChests,
                game.running(), game.preparing(), game.isReady(viewer), team.cinderUnlocked,
                Operations.complete(team, Operations.FINAL), team.snowExtracted, game.activeDestination());
        if (stateBeforeRefresh.equals(displayed)) return;
        displayed = stateBeforeRefresh;
        if (isVendor()) {
            icons.setItem(4, label(Items.GOLD_INGOT, "Team funds: " + team.funds,
                    "Left-click an offer to buy it into your inventory.",
                    "Right-click a carried item here to sell one."));
            refreshOffers();
            if (station == RaidConfig.Station.QUARTERMASTER) {
                icons.setItem(EXCHANGE, label(Items.IRON_NUGGET, Component.translatable("quest.craftov.currency"),
                        Component.translatable("quest.craftov.currency_controls"),
                        game.prices().buyTooltip(RaidConfig.CURRENCY_TRADE)));
                icons.setItem(ORNAMENT_DRAW, label(Items.AMETHYST_SHARD,
                        Component.translatable("ornament.craftov.draw"),
                        Component.translatable("ornament.craftov.balance", team.magicPoints),
                        Component.translatable("ornament.craftov.draw_cost", Ornaments.DRAW_COST),
                        Component.translatable("ornament.craftov.odds")));
            }
        } else if (game.preparing()) {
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

    private void refreshOffers() {
        List<RaidConfig.Trade> offers = game.rules().vendors().get(station);
        for (int index = 0; index < offers.size(); index++) {
            var offer = offers.get(index);
            var icon = offer.stack().create();
            var sale = game.prices().saleTooltip(icon.copyWithCount(1));
            icon.limitSize(icon.getMaxStackSize());
            Component availability = lockedReason(offer, displayed.tier, displayed.cinderUnlocked, displayed.snowExtracted);
            if (availability == null) {
                availability = Component.literal(offer.isStorageChest() ? "Each team purchase raises the price."
                        : "Delivered to your inventory");
            }
            decorate(icon, game.prices().buyTooltip(offer), sale, availability);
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
            if (getCarried().isEmpty()) {
                if (isVendor() && (click == ClickType.PICKUP || click == ClickType.QUICK_MOVE)) {
                    if (station == RaidConfig.Station.QUARTERMASTER && slot == EXCHANGE) {
                        buy(RaidConfig.CURRENCY_TRADE, click == ClickType.QUICK_MOVE ? 64 : button == 1 ? 16 : 1);
                    } else if (station == RaidConfig.Station.QUARTERMASTER && slot == ORNAMENT_DRAW
                            && click == ClickType.PICKUP && button == 0) {
                        drawOrnament();
                    } else if (click == ClickType.PICKUP && button == 0) {
                        var offers = game.rules().vendors().get(station);
                        int index = slot - FIRST_OFFER;
                        if (index >= 0 && index < offers.size()) buy(offers.get(index), 1);
                    }
                } else if (click == ClickType.PICKUP && button == 0) {
                    action(slot);
                }
            }
            return;
        }
        if (isVendor() && slot >= TOP && slot < slots.size() && button == 1
                && (click == ClickType.PICKUP || click == ClickType.QUICK_MOVE) && getCarried().isEmpty()) {
            Slot carried = slots.get(slot);
            if (click == ClickType.PICKUP || carried.getItem().is(Items.IRON_NUGGET)) {
                sell(carried, click == ClickType.QUICK_MOVE);
            }
            return;
        }
        super.clicked(slot, button, click, player);
    }

    private void action(int slot) {
        if (station == RaidConfig.Station.DEPARTURE) {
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
    }

    private static Component lockedReason(RaidConfig.Trade offer, int tier, boolean cinder, boolean snow) {
        int milestone = Math.min(offer.unlock(), Operations.VENDOR_MILESTONES.size());
        if (tier < milestone) {
            return Component.translatable("quest.craftov.vendor_locked",
                    QuestBook.title(Operations.VENDOR_MILESTONES.get(milestone - 1)));
        }
        return switch (offer.gate()) {
            case NONE -> null;
            case CINDER_UNLOCKED -> cinder ? null : Component.translatable("quest.craftov.vendor_cinder_locked");
            case SNOW_EXTRACTED -> snow ? null : Component.translatable("quest.craftov.vendor_snow_locked");
        };
    }

    private void buy(RaidConfig.Trade offer, int quantity) {
        TeamData team = game.team();
        Component locked = lockedReason(offer, Operations.vendorTier(team), team.cinderUnlocked, team.snowExtracted);
        if (locked != null) {
            viewer.sendSystemMessage(locked);
            return;
        }
        long price = game.prices().buyPrice(offer) * quantity;
        if (team.funds < price) {
            RaidServer.message(viewer, "The team cannot afford this.");
            return;
        }
        ItemStack purchase = offer.stack().create();
        if (offer.isCurrency()) purchase.setCount(quantity);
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

    static boolean fits(Inventory inventory, ItemStack purchase) {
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

    private void drawOrnament() {
        TeamData team = game.team();
        if (team.magicPoints < Ornaments.DRAW_COST) {
            viewer.sendSystemMessage(Component.translatable("ornament.craftov.insufficient"));
            return;
        }
        Inventory inventory = viewer.getInventory();
        if (inventory.getFreeSlot() < 0) {
            viewer.sendSystemMessage(Component.translatable("ornament.craftov.inventory_full"));
            return;
        }
        ItemStack reward = Ornaments.draw(viewer.getRandom());
        Component name = reward.getHoverName();
        if (!inventory.add(reward)) return;
        team.magicPoints -= Ornaments.DRAW_COST;
        team.setDirty();
        viewer.sendSystemMessage(Component.translatable("ornament.craftov.reward", name));
    }

    private void sell(Slot slot, boolean entireStack) {
        var item = slot.getItem();
        if (item.isEmpty() || FieldOperations.isDocument(item) || item.is(Craftov.CINDER_KEY.get())) return;
        int quantity = entireStack ? item.getCount() : 1;
        long price = (long) game.prices().salePrice(item) * quantity;
        slot.remove(quantity);
        slot.setChanged();
        if (price > 0) game.team().credit(price);
        RaidServer.message(viewer, price > 0 ? "Sold for " + price + "." : "Recycled.");
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    private boolean isVendor() {
        return station == RaidConfig.Station.ARMORER || station == RaidConfig.Station.QUARTERMASTER;
    }
}

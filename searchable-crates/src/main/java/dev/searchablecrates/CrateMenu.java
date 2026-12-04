package dev.searchablecrates;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

final class CrateMenu extends AbstractContainerMenu {
    private final LootCrate crate;
    private final int revision;
    private final DataSlot revealed;
    private final DataSlot searchable;
    private final DataSlot progress;

    CrateMenu(int id, Inventory inventory) {
        this(id, inventory, null);
    }

    CrateMenu(int id, Inventory inventory, LootCrate crate) {
        super(SearchableCrates.CRATE_MENU.get(), id);
        this.crate = crate;
        revision = crate == null ? 0 : crate.revision();
        revealed = searchData(LootCrate::revealed);
        searchable = searchData(LootCrate::searchable);
        progress = searchData(LootCrate::progress);
        var contents = crate == null ? new SimpleContainer(LootCrate.CAPACITY) : crate.items();
        for (int index = 0; index < LootCrate.CAPACITY; index++) {
            addSlot(new Slot(contents, index, 8 + index % 9 * 18, 18 + index / 9 * 18) {
                @Override
                public ItemStack getItem() {
                    return crate == null || accessible(getContainerSlot()) ? super.getItem() : ItemStack.EMPTY;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return accessible(getContainerSlot());
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return accessible(getContainerSlot());
                }
            });
        }
        for (int index = 0; index < 27; index++) {
            addSlot(new Slot(inventory, index + 9, 8 + index % 9 * 18, 84 + index / 9 * 18));
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 142));
        }
    }

    int revealed() {
        return revealed.get();
    }

    int searchable() {
        return searchable.get();
    }

    int progress() {
        return progress.get();
    }

    private DataSlot searchData(ToIntFunction<LootCrate> getter) {
        if (crate == null) return addDataSlot(DataSlot.standalone());
        return addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return getter.applyAsInt(crate);
            }

            @Override
            public void set(int value) {
                // The server reads search state directly from the crate.
            }
        });
    }

    private boolean accessible(int index) {
        return (index < revealed() || index >= searchable()) && (crate == null || crate.revision() == revision);
    }

    static void tick(ServerTickEvent.Post event) {
        var viewersByCrate = new HashMap<LootCrate, List<ServerPlayer>>();
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof CrateMenu menu && menu.stillValid(player)
                    && menu.revealed() < menu.searchable()) {
                viewersByCrate.computeIfAbsent(menu.crate, ignored -> new ArrayList<>()).add(player);
            }
        }
        viewersByCrate.forEach((crate, viewers) -> {
            double fastestTimeMultiplier = viewers.stream()
                    .mapToDouble(player -> player.getAttributeValue(SearchableCrates.SEARCH_TIME))
                    .min().orElseThrow();
            var rarity = crate.searchTick(fastestTimeMultiplier);
            if (rarity == null) return;
            for (var player : viewers) {
                var menu = player.containerMenu;
                menu.broadcastChanges();
                new CrateReveal(menu.containerId, rarity).sendTo(player);
            }
        });
    }

    @Override
    public boolean stillValid(Player player) {
        return crate == null || player instanceof ServerPlayer serverPlayer
                && crate.revision() == revision && crate.canOpen(serverPlayer);
    }

    @Override
    public void clicked(int slot, int button, ClickType click, Player player) {
        if (stillValid(player)) super.clicked(slot, button, click, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || !stillValid(player)) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack original = stack.copy();
        boolean moved = index < LootCrate.CAPACITY
                ? moveItemStackTo(stack, LootCrate.CAPACITY, slots.size(), true)
                : moveItemStackTo(stack, 0, LootCrate.CAPACITY, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}

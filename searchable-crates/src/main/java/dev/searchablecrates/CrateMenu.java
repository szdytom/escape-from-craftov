package dev.searchablecrates;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

final class CrateMenu extends AbstractContainerMenu {
    private final LootCrate crate;
    private final int revision;
    private final DataSlot revealed = addDataSlot(DataSlot.standalone());
    private final DataSlot searchable = addDataSlot(DataSlot.standalone());
    private final DataSlot progress = addDataSlot(DataSlot.standalone());
    private int ticks;

    CrateMenu(int id, Inventory inventory) {
        this(id, inventory, null);
    }

    CrateMenu(int id, Inventory inventory, LootCrate crate) {
        super(SearchableCrates.CRATE_MENU.get(), id);
        this.crate = crate;
        revision = crate == null ? 0 : crate.revision();
        var contents = crate == null ? new SimpleContainer(LootCrate.CAPACITY) : crate.items();
        if (crate != null) {
            // Keep slots that start outside the search area usable as players fill them.
            searchable.set(crate.lastOccupiedSlot() + 1);
            revealed.set(Math.min(searchable.get(), crate.revealed(inventory.player.getUUID())));
        }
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

    private boolean accessible(int index) {
        return (index < revealed() || index >= searchable()) && (crate == null || crate.revision() == revision);
    }

    void searchTick(ServerPlayer player) {
        if (!stillValid(player) || revealed() >= searchable()) return;
        int duration = Math.max(1, (int) Math.round(crate.searchTicks() * player.getAttributeValue(SearchableCrates.SEARCH_TIME)));
        if (++ticks >= duration) {
            revealed.set(revealed() + 1);
            crate.remember(player.getUUID(), revealed());
            ticks = 0;
        }
        progress.set(100 * ticks / duration);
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

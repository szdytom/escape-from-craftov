package dev.tradeui;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Inventory operations for shops that deliver goods to the player's main inventory. */
public final class TradeInventory {
    private TradeInventory() {}

    public static int capacity(Inventory inventory, ItemStack item) {
        int limit = inventory.getMaxStackSize(item);
        int capacity = 0;
        for (ItemStack current : inventory.items) {
            if (current.isEmpty()) capacity += limit;
            else if (ItemStack.isSameItemSameComponents(current, item)) {
                capacity += Math.max(0, limit - current.getCount());
            }
        }
        return capacity;
    }

    /** Insert the requested number of items across stacks, or leave the inventory intact. */
    public static boolean tryGive(Inventory inventory, ItemStack item, int count) {
        if (item.isEmpty() || count <= 0 || capacity(inventory, item) < count) return false;
        int limit = inventory.getMaxStackSize(item);
        for (ItemStack current : inventory.items) {
            if (count == 0) break;
            if (!current.isEmpty() && ItemStack.isSameItemSameComponents(current, item)) {
                int moved = Math.min(count, Math.max(0, limit - current.getCount()));
                current.grow(moved);
                count -= moved;
            }
        }
        for (int slot = 0; count > 0; slot++) {
            if (inventory.items.get(slot).isEmpty()) {
                int moved = Math.min(count, limit);
                inventory.items.set(slot, item.copyWithCount(moved));
                count -= moved;
            }
        }
        inventory.setChanged();
        return true;
    }
}

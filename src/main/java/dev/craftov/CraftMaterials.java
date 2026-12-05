package dev.craftov;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.Storage;
import com.refinedmods.refinedstorage.common.api.storage.PlayerActor;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

final class CraftMaterials {
    private final Inventory inventory;
    private final Actor actor;
    private final Storage warehouse;
    private final List<Supply> stock = new ArrayList<>();

    private record Supply(ItemResource resource, ItemStack stack, long amount) {}

    CraftMaterials(ServerPlayer player, Storage warehouse) {
        this(player.getInventory(), new PlayerActor(player), warehouse);
    }

    CraftMaterials(Inventory inventory, Actor actor, Storage warehouse) {
        this.inventory = inventory;
        this.actor = actor;
        this.warehouse = warehouse;
        if (warehouse == null) return;
        for (var entry : warehouse.getAll()) {
            if (entry.resource() instanceof ItemResource item) {
                stock.add(new Supply(item, item.toItemStack(), entry.amount()));
            }
        }
    }

    int inBackpack(RaidConfig.Stack input) {
        int count = 0;
        for (ItemStack stack : inventory.items) {
            if (!stack.isEmpty() && input.matches(stack)) count += stack.getCount();
        }
        return count;
    }

    int inWarehouse(RaidConfig.Stack input) {
        long count = 0;
        for (Supply entry : stock) {
            if (input.matches(entry.stack())) count += Math.min(Integer.MAX_VALUE, entry.amount());
        }
        return (int) Math.min(Integer.MAX_VALUE, count);
    }

    Plan plan(Manufacturing.Recipe recipe, int batches, int powder, boolean useWarehouse) {
        var plan = new Plan(useWarehouse);
        for (var input : recipe.inputs()) {
            if (!plan.reserve(input, input.count() * batches)) return null;
        }
        return plan.reserve(Manufacturing.FUEL, powder) ? plan : null;
    }

    final class Plan {
        private final int[] backpack = new int[inventory.items.size()];
        private final int[] remote;

        private Plan(boolean useWarehouse) {
            remote = new int[useWarehouse ? stock.size() : 0];
        }

        private boolean reserve(RaidConfig.Stack input, int remaining) {
            for (int i = 0; remaining > 0 && i < backpack.length; i++) {
                ItemStack stack = inventory.items.get(i);
                if (stack.isEmpty() || !input.matches(stack)) continue;
                int moved = Math.min(remaining, stack.getCount() - backpack[i]);
                backpack[i] += moved;
                remaining -= moved;
            }
            for (int i = 0; remaining > 0 && i < remote.length; i++) {
                var entry = stock.get(i);
                if (!input.matches(entry.stack())) continue;
                int moved = (int) Math.min(remaining, entry.amount() - remote[i]);
                remote[i] += moved;
                remaining -= moved;
            }
            return remaining == 0;
        }

        int capacityAfterPayment(ItemStack result) {
            int limit = inventory.getMaxStackSize(result);
            int count = 0;
            for (int i = 0; i < backpack.length; i++) {
                ItemStack stack = inventory.items.get(i);
                int keep = stack.getCount() - backpack[i];
                if (keep == 0) count += limit;
                else if (ItemStack.isSameItemSameComponents(stack, result)) count += Math.max(0, limit - keep);
            }
            return count;
        }

        boolean pay() {
            for (int i = 0; i < remote.length; i++) {
                if (remote[i] > 0 && warehouse.extract(stock.get(i).resource(), remote[i], Action.SIMULATE, actor) != remote[i]) {
                    return false;
                }
            }
            for (int i = 0; i < remote.length; i++) {
                if (remote[i] == 0) continue;
                long taken = warehouse.extract(stock.get(i).resource(), remote[i], Action.EXECUTE, actor);
                if (taken != remote[i]) {
                    restore(i, taken);
                    return false;
                }
            }
            for (int i = 0; i < backpack.length; i++) {
                if (backpack[i] != 0) inventory.items.get(i).shrink(backpack[i]);
            }
            inventory.setChanged();
            return true;
        }

        private void restore(int last, long taken) {
            for (int i = last; i >= 0; i--) {
                long amount = i == last ? taken : remote[i];
                if (amount == 0) continue;
                var supply = stock.get(i);
                long missing = amount - warehouse.insert(supply.resource(), amount, Action.EXECUTE, actor);
                // An external storage may reject reinsertion. Return those items directly to the player.
                while (missing > 0) {
                    int stackSize = (int) Math.min(missing, supply.stack().getMaxStackSize());
                    inventory.placeItemBackInInventory(supply.stack().copyWithCount(stackSize));
                    missing -= stackSize;
                }
            }
        }
    }
}

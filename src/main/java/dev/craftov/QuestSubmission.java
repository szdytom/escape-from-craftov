package dev.craftov;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.Storage;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

final class QuestSubmission {
    private QuestSubmission() {}

    record Result(int count, boolean blocked) {}

    static Result take(Inventory inventory, Storage warehouse, Actor actor, int limit,
                       Predicate<ItemStack> matches, Predicate<ItemStack> canSubmit) {
        int submitted = 0;
        boolean blocked = false;
        for (int slot = 0; slot < inventory.getContainerSize() && submitted < limit; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty() || !matches.test(stack)) continue;
            if (!canSubmit.test(stack)) {
                blocked = true;
                continue;
            }
            int count = Math.min(limit - submitted, stack.getCount());
            stack.shrink(count);
            submitted += count;
        }
        if (warehouse != null && submitted < limit) {
            for (var entry : warehouse.getAll()) {
                if (submitted >= limit) break;
                if (!(entry.resource() instanceof ItemResource item)) continue;
                ItemStack stack = item.toItemStack();
                if (!matches.test(stack)) continue;
                if (!canSubmit.test(stack)) {
                    blocked = true;
                    continue;
                }
                long count = Math.min(limit - submitted, entry.amount());
                submitted += (int) warehouse.extract(item, count, Action.EXECUTE, actor);
            }
        }
        return new Result(submitted, blocked);
    }
}

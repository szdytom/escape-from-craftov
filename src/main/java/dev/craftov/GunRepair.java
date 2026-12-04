package dev.craftov;

import com.tacz.guns.api.item.IGun;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

final class GunRepair {
    record Quote(int materials, int restored) {
        static final Quote EMPTY = new Quote(0, 0);
    }

    static Quote quote(GunDurability.Condition condition, int resalePrice, int materialValue, int available) {
        int missing = condition.maximum() - condition.remaining();
        if (missing == 0 || resalePrice <= 0 || materialValue <= 0 || available <= 0) return Quote.EMPTY;
        long fullRepairCost = 2L * resalePrice;
        long repairPerMaterial = (long) materialValue * condition.maximum();
        long needed = Math.ceilDiv(missing * fullRepairCost, repairPerMaterial);
        int materials = (int) Math.min(available, needed);
        int restored = materials == needed ? missing : (int) (materials * repairPerMaterial / fullRepairCost);
        return restored == 0 ? Quote.EMPTY : new Quote(materials, restored);
    }

    static void update(AnvilUpdateEvent event, TradePrices prices) {
        int materialValue = materialValue(event.getRight());
        if (materialValue == 0) return;
        var input = event.getLeft();
        var condition = GunDurability.condition(input, prices.gunDurability());
        if (condition == null || input.getCount() != 1) return;
        var quote = quote(condition, prices.baseSalePrice(input), materialValue, event.getRight().getCount());
        if (quote.materials == 0) {
            event.setCanceled(true);
            return;
        }
        var output = input.copy();
        GunDurability.set(output, new GunDurability.Condition(condition.maximum(), condition.remaining() + quote.restored));
        event.setOutput(output);
        event.setCost(0);
        event.setMaterialCost(quote.materials);
    }

    static boolean isResult(ItemStack input, ItemStack material, ItemStack output) {
        if (materialValue(material) == 0 || !ItemStack.isSameItem(input, output)
                || IGun.getIGunOrNull(input) == null) return false;
        var before = GunDurability.recorded(input);
        var after = GunDurability.recorded(output);
        return before != null && after != null && before.maximum() == after.maximum()
                && before.remaining() < after.remaining();
    }

    private static int materialValue(ItemStack material) {
        if (material.is(Items.IRON_NUGGET)) return RaidConfig.IRON_NUGGET_VALUE;
        if (material.is(Items.IRON_INGOT)) return 9 * RaidConfig.IRON_NUGGET_VALUE;
        if (material.is(Items.IRON_BLOCK)) return 81 * RaidConfig.IRON_NUGGET_VALUE;
        return 0;
    }

    private GunRepair() {}
}

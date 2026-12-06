package dev.craftov;

import com.tacz.guns.api.item.IGun;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

final class AnvilRepair {
    record Quote(int materials, int restored) {
        static final Quote EMPTY = new Quote(0, 0);
    }

    private static Quote quote(int maximum, int missing, long fullRepairCost, int materialValue, int available) {
        if (missing == 0 || fullRepairCost <= 0 || materialValue <= 0 || available <= 0) return Quote.EMPTY;
        long repairPerMaterial = (long) materialValue * maximum;
        long needed = Math.ceilDiv(missing * fullRepairCost, repairPerMaterial);
        int materials = (int) Math.min(available, needed);
        int restored = materials == needed ? missing : (int) (materials * repairPerMaterial / fullRepairCost);
        return restored == 0 ? Quote.EMPTY : new Quote(materials, restored);
    }

    static Quote quoteGun(GunDurability.Condition condition, int resalePrice, int materialValue, int available) {
        return quote(condition.maximum(), condition.maximum() - condition.remaining(),
                2L * resalePrice, materialValue, available);
    }

    static void update(AnvilUpdateEvent event, TradePrices prices) {
        var input = event.getLeft();
        var material = event.getRight();
        if (input.getCount() != 1) return;
        if (material.is(Items.IRON_INGOT) && isIronArmor(input) && input.isDamageableItem()) {
            repairArmor(event, prices);
        } else {
            repairGun(event, prices);
        }
    }

    private static void repairArmor(AnvilUpdateEvent event, TradePrices prices) {
        var input = event.getLeft();
        var material = event.getRight();
        var quote = quote(input.getMaxDamage(), input.getDamageValue(), prices.baseSalePrice(input),
                prices.baseSalePrice(material), material.getCount());
        if (quote.materials == 0) {
            event.setCanceled(true);
            return;
        }
        var output = input.copy();
        output.setDamageValue(input.getDamageValue() - quote.restored);
        String name = event.getName();
        if (name != null) {
            if (StringUtil.isBlank(name)) {
                output.remove(DataComponents.CUSTOM_NAME);
            } else if (!name.equals(input.getHoverName().getString())) {
                output.set(DataComponents.CUSTOM_NAME, Component.literal(name));
            }
        }
        setResult(event, output, quote);
    }

    private static void repairGun(AnvilUpdateEvent event, TradePrices prices) {
        int materialValue = gunMaterialValue(event.getRight());
        if (materialValue == 0) return;
        var input = event.getLeft();
        var condition = GunDurability.condition(input, prices.gunDurability());
        if (condition == null) return;
        var quote = quoteGun(condition, prices.baseSalePrice(input), materialValue, event.getRight().getCount());
        if (quote.materials == 0) {
            event.setCanceled(true);
            return;
        }
        var output = input.copy();
        GunDurability.set(output, new GunDurability.Condition(condition.maximum(), condition.remaining() + quote.restored));
        setResult(event, output, quote);
    }

    private static void setResult(AnvilUpdateEvent event, ItemStack output, Quote quote) {
        event.setOutput(output);
        event.setCost(0);
        event.setMaterialCost(quote.materials);
    }

    static boolean isResult(ItemStack input, ItemStack material, ItemStack output) {
        return isArmorResult(input, material, output) || isGunResult(input, material, output);
    }

    private static boolean isArmorResult(ItemStack input, ItemStack material, ItemStack output) {
        return material.is(Items.IRON_INGOT) && isIronArmor(input) && ItemStack.isSameItem(input, output)
                && input.getDamageValue() > output.getDamageValue();
    }

    static boolean isGunResult(ItemStack input, ItemStack material, ItemStack output) {
        if (gunMaterialValue(material) == 0 || !ItemStack.isSameItem(input, output)
                || IGun.getIGunOrNull(input) == null) return false;
        var before = GunDurability.recorded(input);
        var after = GunDurability.recorded(output);
        return before != null && after != null && before.maximum() == after.maximum()
                && before.remaining() < after.remaining();
    }

    private static boolean isIronArmor(ItemStack stack) {
        return stack.is(Items.IRON_HELMET) || stack.is(Items.IRON_CHESTPLATE)
                || stack.is(Items.IRON_LEGGINGS) || stack.is(Items.IRON_BOOTS);
    }

    private static int gunMaterialValue(ItemStack material) {
        if (material.is(Items.IRON_NUGGET)) return RaidConfig.IRON_NUGGET_VALUE;
        if (material.is(Items.IRON_INGOT)) return 9 * RaidConfig.IRON_NUGGET_VALUE;
        if (material.is(Items.IRON_BLOCK)) return 81 * RaidConfig.IRON_NUGGET_VALUE;
        return 0;
    }

    private AnvilRepair() {}
}

package dev.craftov;

import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

final class FishingEquipment {
    private static final String HEATPROOF = "craftov_heatproof_rod";

    record Stock(String id, String requirement, int price, ResourceKey<Enchantment> enchantment) {
        ItemStack create(RegistryAccess registries) {
            var rod = new ItemStack(Items.FISHING_ROD);
            if (enchantment == null) return heatproofRod(rod);
            enchant(rod, registries, enchantment);
            rod.set(DataComponents.CUSTOM_NAME, Component.translatable("item.craftov." + id));
            return rod;
        }
    }

    static final List<Stock> STOCK = List.of(
            new Stock("durable_fishing_rod", Operations.FISH_SPOOL, 3200, Enchantments.UNBREAKING),
            new Stock("lure_fishing_rod", Operations.FISH_TACKLE, 3200, Enchantments.LURE),
            new Stock("heatproof_fishing_rod", Operations.FISH_HEAT, 2400, null),
            new Stock("lucky_fishing_rod", Operations.FISH_LAVA_UP, 5200, Enchantments.LUCK_OF_THE_SEA));

    static boolean heatproof(ItemStack stack) {
        return stack.is(Items.FISHING_ROD)
                && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(HEATPROOF);
    }

    static boolean holdingHeatproofRod(Player player) {
        if (player == null) return false;
        var main = player.getMainHandItem();
        return heatproof(main.is(Items.FISHING_ROD) ? main : player.getOffhandItem());
    }

    private static ItemStack heatproofRod(ItemStack rod) {
        var output = rod.copy();
        CustomData.update(DataComponents.CUSTOM_DATA, output, tag -> tag.putBoolean(HEATPROOF, true));
        output.set(DataComponents.ITEM_NAME, Component.translatable("item.craftov.heatproof_fishing_rod"));
        output.update(DataComponents.LORE, ItemLore.EMPTY,
                lore -> lore.withLineAdded(Component.translatable("item.craftov.heatproof_fishing_rod.lore")));
        return output;
    }

    private static ResourceKey<Enchantment> bookEnchantment(ItemStack book) {
        if (book.is(Craftov.FISHING_LURE_BOOK.get())) return Enchantments.LURE;
        if (book.is(Craftov.FISHING_DURABILITY_BOOK.get())) return Enchantments.UNBREAKING;
        if (book.is(Craftov.FISHING_LUCK_BOOK.get())) return Enchantments.LUCK_OF_THE_SEA;
        return null;
    }

    private static boolean enchant(ItemStack rod, RegistryAccess registries, ResourceKey<Enchantment> key) {
        var enchantment = registries.registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
        if (EnchantmentHelper.getItemEnchantmentLevel(enchantment, rod) >= 1) return false;
        EnchantmentHelper.updateEnchantments(rod, enchantments -> enchantments.set(enchantment, 1));
        return true;
    }

    static void updateAnvil(AnvilUpdateEvent event) {
        var rod = event.getLeft();
        if (!rod.is(Items.FISHING_ROD)) return;
        var material = event.getRight();
        ItemStack output;
        if (material.is(Craftov.FISHING_HEAT_HOOK.get()) && !heatproof(rod)) {
            output = heatproofRod(rod);
        } else {
            var enchantment = bookEnchantment(material);
            if (enchantment == null) return;
            output = rod.copy();
            if (!enchant(output, event.getPlayer().registryAccess(), enchantment)) return;
        }
        event.setOutput(output);
        event.setCost(0);
        event.setMaterialCost(1);
    }

    static boolean isHeatUpgrade(ItemStack rod, ItemStack material, ItemStack output) {
        return rod.is(Items.FISHING_ROD) && material.is(Craftov.FISHING_HEAT_HOOK.get())
                && !heatproof(rod) && heatproof(output);
    }

    static boolean isUpgrade(ItemStack rod, ItemStack material, ItemStack output) {
        return isHeatUpgrade(rod, material, output)
                || rod.is(Items.FISHING_ROD) && output.is(Items.FISHING_ROD) && bookEnchantment(material) != null
                && !EnchantmentHelper.getEnchantmentsForCrafting(rod).equals(
                        EnchantmentHelper.getEnchantmentsForCrafting(output));
    }

    private FishingEquipment() {}
}

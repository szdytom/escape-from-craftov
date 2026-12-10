package dev.craftov;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

final class IronArmorRepairCheck {
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();

        var prices = prices(5_300);
        var armor = new ItemStack(Items.IRON_CHESTPLATE);
        armor.setDamageValue(120);
        armor.set(DataComponents.CUSTOM_NAME, Component.literal("Patrol armor"));
        armor.set(DataComponents.REPAIR_COST, 127);
        var full = repair(armor, Items.IRON_INGOT, 8, prices);
        require(full.getCost() == 0 && full.getMaterialCost() == 3 && !full.getOutput().isDamaged(),
                "Three ingots repair half the chestplate at its resale price without XP");
        var expected = armor.copy();
        expected.setDamageValue(0);
        require(ItemStack.matches(expected, full.getOutput()) && armor.getDamageValue() == 120,
                "Repair preserves other item components without changing the input preview");
        require(Craftov.isAnvilRepairResult(armor, full.getRight(), full.getOutput())
                && !AnvilRepair.isGunResult(armor, full.getRight(), full.getOutput()),
                "Armor qualifies for free pickup separately from the gun quest");

        var partial = repair(armor, Items.IRON_INGOT, 1, prices);
        require(partial.getMaterialCost() == 1 && partial.getOutput().getDamageValue() == 80,
                "One ingot pays for a partial repair rounded down to whole durability points");
        require(repair(armor, Items.IRON_INGOT, 8, prices(9_000)).getMaterialCost() == 5,
                "Repair follows the configured armor resale price even before the shop unlocks");
        require(repair(armor, Items.IRON_INGOT, 1, prices(300_000)).isCanceled(),
                "An insufficient payment cannot fall back to the vanilla repair rate");
        require(repair(expected, Items.IRON_INGOT, 8, prices).getOutput().isEmpty(),
                "Undamaged armor produces no repair output");
        require(repair(armor, Items.IRON_NUGGET, 8, prices).getOutput().isEmpty(), "Armor takes iron ingots");

        for (var item : List.of(Items.IRON_HELMET, Items.IRON_LEGGINGS, Items.IRON_BOOTS)) {
            var worn = new ItemStack(item);
            worn.setDamageValue(1);
            var result = repair(worn, Items.IRON_INGOT, 8, prices);
            require(!result.getOutput().isEmpty() && result.getMaterialCost() == 1 && result.getCost() == 0,
                    "Each iron armor slot supports repairs by the ingot");
        }
        var pickaxe = new ItemStack(Items.IRON_PICKAXE);
        pickaxe.setDamageValue(10);
        var tool = repair(pickaxe, Items.IRON_INGOT, 8, prices);
        require(tool.getOutput().isEmpty() && !tool.isCanceled(), "Iron tools still use the vanilla anvil recipe");
    }

    private static AnvilUpdateEvent repair(ItemStack armor, Item material, int count, TradePrices prices) {
        var event = new AnvilUpdateEvent(armor, new ItemStack(material, count), null, 40, null);
        AnvilRepair.update(event, prices);
        return event;
    }

    private static TradePrices prices(int chestplateResale) {
        var stack = new RaidConfig.Stack(RaidConfig.Kind.ITEM, BuiltInRegistries.ITEM.getKey(Items.IRON_CHESTPLATE), 1);
        var offer = new RaidConfig.Trade(stack, 20_500, chestplateResale, 0, RaidConfig.TradeGate.IRON_CHESTPLATE);
        var materials = Map.of(ResourceLocation.withDefaultNamespace("iron_helmet"), 3_100,
                ResourceLocation.withDefaultNamespace("iron_leggings"), 4_600,
                ResourceLocation.withDefaultNamespace("iron_boots"), 2_900);
        return new TradePrices(List.of(offer), materials, Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), 0,
                new TradePrices.Availability(0, false, false, Set.of()));
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}

package dev.craftov;

import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.fml.loading.LoadingModList;

final class InventorySortCheck {
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        totalValueByType();
        componentsAndStackLimits();
        potionTypes();
        highestRarityByType();
        lockedBackpackSlots();
    }

    private static void totalValueByType() {
        var inventory = new Inventory(null);
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            inventory.setItem(slot, new ItemStack(Items.TORCH, slot + 1));
        }
        inventory.selected = 4;
        var armor = new ItemStack(Items.IRON_BOOTS);
        var offhand = new ItemStack(Items.SHIELD);
        inventory.setItem(Inventory.INVENTORY_SIZE, armor);
        inventory.setItem(Inventory.SLOT_OFFHAND, offhand);
        inventory.setItem(9, new ItemStack(Items.IRON_INGOT, 50));
        inventory.setItem(12, new ItemStack(Items.DIAMOND, 10));
        inventory.setItem(16, new ItemStack(Items.IRON_INGOT, 50));
        inventory.setItem(35, new ItemStack(Items.IRON_INGOT, 30));

        ToLongFunction<ItemStack> value = stack -> (stack.is(Items.DIAMOND) ? 10L : 1L) * stack.getCount();
        require(InventorySort.sortBackpack(inventory, InventorySort.Order.VALUE, value, 0), "value sort changes inventory");
        require(ItemStack.matches(inventory.getItem(9), new ItemStack(Items.IRON_INGOT, 64))
                && ItemStack.matches(inventory.getItem(10), new ItemStack(Items.IRON_INGOT, 64))
                && ItemStack.matches(inventory.getItem(11), new ItemStack(Items.IRON_INGOT, 2))
                && ItemStack.matches(inventory.getItem(12), new ItemStack(Items.DIAMOND, 10)),
                "130 total value precedes 100 even though the highest iron stack is worth 64");
        for (int slot = 13; slot < Inventory.INVENTORY_SIZE; slot++) {
            require(inventory.getItem(slot).isEmpty(), "empty slots come last");
        }
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            require(ItemStack.matches(inventory.getItem(slot), new ItemStack(Items.TORCH, slot + 1)), "hotbar slot " + slot);
        }
        require(inventory.selected == 4 && inventory.getItem(Inventory.INVENTORY_SIZE) == armor
                && inventory.getItem(Inventory.SLOT_OFFHAND) == offhand, "equipment and hotbar selection are untouched");
        require(!InventorySort.sortBackpack(inventory, InventorySort.Order.VALUE, value, 0), "repeated sort is a no-op");
    }

    private static void componentsAndStackLimits() {
        var inventory = new Inventory(null);
        var named = new ItemStack(Items.APPLE, 3);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Marked"));
        named.set(DataComponents.MAX_STACK_SIZE, 4);
        var plain = new ItemStack(Items.APPLE, 2);
        plain.set(DataComponents.MAX_STACK_SIZE, 4);
        inventory.setItem(9, named);
        inventory.setItem(10, new ItemStack(Items.BREAD, 7));
        inventory.setItem(11, plain);
        inventory.setItem(12, named.copy());

        InventorySort.sortBackpack(inventory, InventorySort.Order.WEIGHT, ItemStack::getCount, 0);
        require(ItemStack.matches(inventory.getItem(9), named.copyWithCount(4))
                && ItemStack.matches(inventory.getItem(10), plain)
                && ItemStack.matches(inventory.getItem(11), named.copyWithCount(2))
                && inventory.getItem(12).is(Items.BREAD),
                "sum by type keeps component variants adjacent and merges only identical variants up to their limit");
        require(named.getCount() == 3 && plain.getCount() == 2, "input stacks are left intact during planning");

        var oversized = named.copyWithCount(6);
        inventory.setItem(22, oversized);
        InventorySort.sortBackpack(inventory, InventorySort.Order.WEIGHT, ItemStack::getCount, 0);
        require(ItemStack.matches(inventory.getItem(10), oversized), "existing oversized stack is preserved");
    }

    private static void potionTypes() {
        var inventory = new Inventory(null);
        var healing = PotionContents.createItemStack(Items.POTION, Potions.HEALING);
        var swiftness = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
        inventory.setItem(9, healing);
        inventory.setItem(10, swiftness);
        inventory.setItem(11, healing.copy());
        InventorySort.sortBackpack(inventory, InventorySort.Order.VALUE, stack ->
                stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.SWIFTNESS) ? 3 : 1, 0);
        require(ItemStack.matches(inventory.getItem(9), swiftness)
                && ItemStack.matches(inventory.getItem(10), healing)
                && ItemStack.matches(inventory.getItem(11), healing), "different potion effects form separate groups");
    }

    private static void highestRarityByType() {
        var inventory = new Inventory(null);
        var common = new ItemStack(Items.STICK);
        var epic = common.copy();
        epic.set(DataComponents.RARITY, Rarity.EPIC);
        var rare = new ItemStack(Items.GOLD_INGOT, 64);
        rare.set(DataComponents.RARITY, Rarity.RARE);
        var rareTie = new ItemStack(Items.GOLD_NUGGET);
        rareTie.set(DataComponents.RARITY, Rarity.RARE);
        inventory.setItem(9, rare);
        inventory.setItem(10, common);
        inventory.setItem(11, rareTie);
        inventory.setItem(12, epic);

        InventorySort.sortBackpack(inventory, InventorySort.Order.RARITY, stack -> stack.getRarity().ordinal(), 0);
        require(ItemStack.matches(inventory.getItem(9), common) && ItemStack.matches(inventory.getItem(10), epic)
                && ItemStack.matches(inventory.getItem(11), rare) && ItemStack.matches(inventory.getItem(12), rareTie),
                "rarity uses the highest rank in a group and breaks ties by original group order");
    }

    private static void lockedBackpackSlots() {
        var inventory = new Inventory(null);
        var lockedApples = new ItemStack(Items.APPLE, 40);
        var lockedBread = new ItemStack(Items.BREAD, 3);
        inventory.setItem(9, lockedApples);
        inventory.setItem(10, new ItemStack(Items.APPLE, 8));
        inventory.setItem(11, new ItemStack(Items.BREAD, 15));
        inventory.setItem(14, new ItemStack(Items.APPLE, 5));
        inventory.setItem(17, new ItemStack(Items.STICK, 12));
        inventory.setItem(35, lockedBread);
        int locks = InventorySort.backpackSlotBit(9) | InventorySort.backpackSlotBit(12)
                | InventorySort.backpackSlotBit(35);

        require(InventorySort.sortBackpack(inventory, InventorySort.Order.WEIGHT, ItemStack::getCount, locks),
                "sort moves and merges only unlocked stacks");
        require(inventory.getItem(9) == lockedApples && lockedApples.getCount() == 40
                && inventory.getItem(35) == lockedBread && lockedBread.getCount() == 3
                && inventory.getItem(12).isEmpty(), "occupied and empty locked slots are untouched");
        require(ItemStack.matches(inventory.getItem(10), new ItemStack(Items.BREAD, 15))
                && ItemStack.matches(inventory.getItem(11), new ItemStack(Items.APPLE, 13))
                && ItemStack.matches(inventory.getItem(13), new ItemStack(Items.STICK, 12)),
                "locked stacks are excluded from scores, and sorted stacks skip the locked empty slot");
        require(inventory.getItem(14).isEmpty() && inventory.getItem(17).isEmpty(), "moved items leave empty slots");
        require(!InventorySort.sortBackpack(inventory, InventorySort.Order.WEIGHT, ItemStack::getCount, locks),
                "repeated sort with locks is a no-op");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

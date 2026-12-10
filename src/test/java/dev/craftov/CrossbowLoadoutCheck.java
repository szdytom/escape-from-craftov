package dev.craftov;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantments;

final class CrossbowLoadoutCheck {
    static void check() {
        require(CrossbowLoadout.at(RaidDestination.YARD.dimension, 0) == null, "Yard outskirts");
        require(CrossbowLoadout.at(RaidDestination.SNOW.dimension, 600) == null, "Snow");
        var tiers = List.of(CrossbowLoadout.YARD_FREIGHT, CrossbowLoadout.YARD_BONDED, CrossbowLoadout.CINDER_OUTER,
                CrossbowLoadout.CINDER_MIDDLE, CrossbowLoadout.CINDER_DEEP);
        var registries = VanillaRegistries.createLookup();
        var prices = checkResalePrices();
        var enchantments = registries.lookupOrThrow(Registries.ENCHANTMENT);
        int[] spawnX = {RaidLayout.FREIGHT_START, RaidLayout.BONDED_START, 0, RaidLayout.FREIGHT_START, RaidLayout.BONDED_START};
        int[] expectedLevitation = {1, 2, 4, 9, 17};
        int previousTop = 0;
        for (int i = 0; i < tiers.size(); i++) {
            var tier = tiers.get(i);
            boolean cinder = i >= 2;
            require(CrossbowLoadout.at((cinder ? RaidDestination.CINDER : RaidDestination.YARD).dimension, spawnX[i])
                    == tier, "Wrong region mapping");
            var random = RandomSource.create(9338);
            var arrows = EnumSet.noneOf(CrossbowLoadout.ArrowKind.class);
            int levitation = 0;
            int strongHarming = 0;
            for (int percentile = 0; percentile < 100; percentile++) {
                var kind = tier.arrowForRoll(percentile);
                if (kind == CrossbowLoadout.ArrowKind.LEVITATION) levitation++;
                if (kind == CrossbowLoadout.ArrowKind.STRONG_HARMING) strongHarming++;
            }
            require(levitation == expectedLevitation[i] && strongHarming == levitation, "Wrong arrow weights in " + tier);
            int top = 0;
            for (int n = 0; n < 200_000; n++) {
                var roll = tier.roll(random);
                require(roll.multishot() == 0 || roll.piercing() == 0, "Incompatible enchantments");
                arrows.add(roll.arrow());
                if (roll.quickCharge() == 3 && roll.arrow() == CrossbowLoadout.ArrowKind.STRONG_HARMING) top++;
            }
            require(arrows.size() == CrossbowLoadout.ArrowKind.values().length && top > previousTop, "Missing ammo or top combination in " + tier);
            previousTop = top;
            for (int seed = 0; seed < 128; seed++) {
                var roll = tier.roll(RandomSource.create(seed));
                var bow = new ItemStack(Items.CROSSBOW);
                var ammo = tier.equip(bow, registries, RandomSource.create(seed));
                var ench = bow.getEnchantments();
                require(ench.getLevel(enchantments.getOrThrow(Enchantments.QUICK_CHARGE)) == roll.quickCharge()
                        && ench.getLevel(enchantments.getOrThrow(Enchantments.PIERCING)) == roll.piercing()
                        && ench.getLevel(enchantments.getOrThrow(Enchantments.MULTISHOT)) == roll.multishot()
                        && ench.getLevel(enchantments.getOrThrow(Enchantments.FLAME)) == (cinder ? 1 : 0), "Wrong bow");
                require(ItemStack.isSameItemSameComponents(ammo, roll.arrow().stack()), "Wrong ammo");
                var carried = NonNullList.withSize(8, ItemStack.EMPTY);
                carried.set(0, ammo.copyWithCount(7));
                carried.set(1, bow);
                var saved = ContainerHelper.saveAllItems(new CompoundTag(), carried, registries);
                carried.clear();
                ContainerHelper.loadAllItems(saved, carried, registries);
                require(ItemStack.isSameItemSameComponents(bow, carried.get(1)), "Enchanted bow changed on reload");
                var shot = carried.getFirst().copyWithCount(1);
                require(carried.getFirst().getCount() == 7 && ItemStack.isSameItemSameComponents(shot, ammo),
                        "Shot and recovered ammo disagree after reload");
                require(prices.salePrice(carried.getFirst()) == prices.salePrice(ammo), "Arrow price changed on reload");
                boolean lifts = roll.arrow() == CrossbowLoadout.ArrowKind.LEVITATION;
                require(CrossbowLoadout.canTargetWithArrow(shot, false), "Grounded or recovered target excluded");
                require(CrossbowLoadout.canTargetWithArrow(shot, true) == !lifts, "Wrong target during levitation");
                if (lifts) {
                    var effects = shot.get(DataComponents.POTION_CONTENTS).customEffects();
                    require(effects.size() == 1 && effects.getFirst().getEffect().is(MobEffects.LEVITATION)
                            && effects.getFirst().getDuration() == 160 && effects.getFirst().getAmplifier() == 1,
                            "Recovered arrow must apply Levitation II for eight seconds");
                }
                require(shot.has(DataComponents.POTION_CONTENTS) == (roll.arrow() != CrossbowLoadout.ArrowKind.NORMAL), "Potion data");
            }
            System.out.println(tier + " Quick Charge III + Harming II: " + top + "/200000");
        }
    }

    private static TradePrices checkResalePrices() {
        var path = "/data/craftov/craftov/district_rules.json";
        try (var stream = CrossbowLoadoutCheck.class.getResourceAsStream(path)) {
            require(stream != null, "Missing test resource " + path);
            var rules = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            var arrow = new RaidConfig.Stack(RaidConfig.Kind.ITEM, ResourceLocation.withDefaultNamespace("arrow"), 16);
            var prices = new TradePrices(List.of(new RaidConfig.Trade(arrow, 950, 20, 0)), Map.of(), Map.of(),
                    Map.of(), Map.of(), Map.of(), Map.of(ResourceLocation.withDefaultNamespace("poison"), 250),
                    RaidConfig.loadArrowSell(rules), 0, new TradePrices.Availability(0, false, false, Set.of()));
            var expected = Map.of(CrossbowLoadout.ArrowKind.NORMAL, 20, CrossbowLoadout.ArrowKind.POISON, 35,
                    CrossbowLoadout.ArrowKind.HARMING, 45, CrossbowLoadout.ArrowKind.LONG_POISON, 55,
                    CrossbowLoadout.ArrowKind.STRONG_POISON, 70, CrossbowLoadout.ArrowKind.STRONG_HARMING, 90,
                    CrossbowLoadout.ArrowKind.LEVITATION, 110);
            for (var kind : CrossbowLoadout.ArrowKind.values()) {
                require(prices.salePrice(kind.stack().copyWithCount(8)) == expected.get(kind), "Wrong resale price for " + kind);
            }
            var levitation = CrossbowLoadout.ArrowKind.LEVITATION.stack();
            levitation.remove(DataComponents.ITEM_NAME);
            require(prices.salePrice(levitation) == 110, "Levitation arrow price must follow the potion contents");
            require(prices.salePrice(new ItemStack(Items.TIPPED_ARROW)) == 1, "Empty tipped arrows must use fallback pricing");
            require(prices.salePrice(PotionContents.createItemStack(Items.POTION, Potions.POISON)) == 250,
                    "Poison arrows must not share potion prices");
            return prices;
        } catch (IOException e) {
            throw new AssertionError("Cannot read " + path, e);
        }
    }

    private static void require(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
}

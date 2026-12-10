package dev.craftov;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

enum CrossbowLoadout {
    // Quick Charge: none, I–III. Secondary: none, Multishot, Piercing I–IV. Ammo: ArrowKind order.
    YARD_FREIGHT(new int[]{78, 16, 5, 1}, new int[]{90, 4, 3, 1, 1, 1}, new int[]{71, 12, 10, 3, 2, 1, 1}),
    YARD_BONDED(new int[]{65, 23, 9, 3}, new int[]{82, 7, 5, 3, 2, 1}, new int[]{56, 16, 14, 6, 4, 2, 2}),
    CINDER_OUTER(new int[]{55, 27, 13, 5}, new int[]{74, 9, 7, 5, 3, 2}, new int[]{42, 17, 15, 10, 8, 4, 4}),
    CINDER_MIDDLE(new int[]{40, 30, 20, 10}, new int[]{65, 12, 7, 7, 5, 4}, new int[]{23, 17, 16, 13, 13, 9, 9}),
    CINDER_DEEP(new int[]{25, 30, 25, 20}, new int[]{52, 16, 8, 9, 8, 7}, new int[]{1, 16, 16, 15, 18, 17, 17});

    static final ResourceLocation LEVITATION_ARROW_ID = Craftov.id("levitation_arrow");
    private static final int LEVITATION_DURATION = 160;
    private static final int LEVITATION_AMPLIFIER = 1;

    enum ArrowKind {
        NORMAL(null), POISON(Potions.POISON), HARMING(Potions.HARMING), LONG_POISON(Potions.LONG_POISON),
        STRONG_POISON(Potions.STRONG_POISON), STRONG_HARMING(Potions.STRONG_HARMING), LEVITATION(null);

        private final Holder<Potion> potion;

        ArrowKind(Holder<Potion> potion) {
            this.potion = potion;
        }

        ItemStack stack() {
            if (this == LEVITATION) {
                var arrow = new ItemStack(Items.TIPPED_ARROW);
                var contents = PotionContents.EMPTY.withEffectAdded(
                        new MobEffectInstance(MobEffects.LEVITATION, LEVITATION_DURATION, LEVITATION_AMPLIFIER));
                arrow.set(DataComponents.POTION_CONTENTS, contents);
                arrow.set(DataComponents.ITEM_NAME, Component.translatable("item.craftov.levitation_arrow"));
                // Vanilla's item tooltip divides all durations by eight, but arrows apply custom effects in full.
                arrow.set(DataComponents.HIDE_ADDITIONAL_TOOLTIP, Unit.INSTANCE);
                var effect = Component.translatable("potion.withAmplifier", MobEffects.LEVITATION.value().getDisplayName(),
                        Component.translatable("potion.potency.1"));
                var duration = Component.translatable("potion.withDuration", effect, "00:08")
                        .withStyle(MobEffects.LEVITATION.value().getCategory().getTooltipFormatting());
                arrow.set(DataComponents.LORE, new ItemLore(List.of(duration)));
                return arrow;
            }
            return potion == null ? new ItemStack(Items.ARROW) : PotionContents.createItemStack(Items.TIPPED_ARROW, potion);
        }
    }

    static boolean isLevitationArrowContents(PotionContents contents) {
        var effects = contents.customEffects();
        if (contents.potion().isPresent() || effects.size() != 1) return false;
        var effect = effects.getFirst();
        return effect.getEffect().is(MobEffects.LEVITATION) && effect.getDuration() == LEVITATION_DURATION
                && effect.getAmplifier() == LEVITATION_AMPLIFIER;
    }

    static boolean canTargetWithArrow(ItemStack arrow, boolean targetLevitates) {
        if (!targetLevitates || !arrow.is(Items.TIPPED_ARROW)) return true;
        var contents = arrow.get(DataComponents.POTION_CONTENTS);
        return contents == null || contents.customEffects().stream()
                .noneMatch(effect -> effect.getEffect().is(MobEffects.LEVITATION));
    }

    private final int[] quickCharge;
    private final int[] secondary;
    private final int[] arrows;

    CrossbowLoadout(int[] quickCharge, int[] secondary, int[] arrows) {
        this.quickCharge = quickCharge;
        this.secondary = secondary;
        this.arrows = arrows;
    }

    static CrossbowLoadout at(ResourceKey<Level> dimension, int spawnX) {
        var district = RaidLayout.district(spawnX);
        if (dimension.equals(RaidDestination.CINDER.dimension)) {
            return switch (district) {
                case SERVICE -> CINDER_OUTER;
                case FREIGHT -> CINDER_MIDDLE;
                case BONDED -> CINDER_DEEP;
                default -> throw new IllegalStateException("Unexpected district " + district);
            };
        }
        if (dimension.equals(RaidDestination.YARD.dimension)) {
            if (district == RaidLayout.Role.FREIGHT) return YARD_FREIGHT;
            if (district == RaidLayout.Role.BONDED) return YARD_BONDED;
        }
        return null;
    }

    record Roll(int quickCharge, int multishot, int piercing, ArrowKind arrow) {}

    Roll roll(RandomSource random) {
        int quick = pick(quickCharge, random.nextInt(100));
        int other = pick(secondary, random.nextInt(100));
        return new Roll(quick, other == 1 ? 1 : 0, Math.max(0, other - 1), arrowForRoll(random.nextInt(100)));
    }

    ArrowKind arrowForRoll(int percentile) {
        return ArrowKind.values()[pick(arrows, percentile)];
    }

    ItemStack equip(ItemStack bow, HolderLookup.Provider registries, RandomSource random) {
        var roll = roll(random);
        var enchantments = registries.lookupOrThrow(Registries.ENCHANTMENT);
        enchant(bow, enchantments, Enchantments.QUICK_CHARGE, roll.quickCharge);
        enchant(bow, enchantments, Enchantments.MULTISHOT, roll.multishot);
        enchant(bow, enchantments, Enchantments.PIERCING, roll.piercing);
        if (this == CINDER_OUTER || this == CINDER_MIDDLE || this == CINDER_DEEP) {
            enchant(bow, enchantments, Enchantments.FLAME, 1);
        }
        return roll.arrow.stack();
    }

    private static void enchant(ItemStack bow, HolderLookup<Enchantment> enchantments, ResourceKey<Enchantment> key, int level) {
        if (level > 0) bow.enchant(enchantments.getOrThrow(key), level);
    }

    private static int pick(int[] weights, int roll) {
        for (int i = 0; i < weights.length; i++) {
            roll -= weights[i];
            if (roll < 0) return i;
        }
        throw new IllegalStateException("Incomplete crossbow loadout weights");
    }
}

package dev.craftovweight;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.InstantenousMobEffect;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class WeightContent {
    private static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(Registries.ATTRIBUTE, CraftovWeight.ID);
    private static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, CraftovWeight.ID);
    private static final DeferredRegister<Potion> POTIONS =
            DeferredRegister.create(Registries.POTION, CraftovWeight.ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, CraftovWeight.ID);

    public static final DeferredHolder<Attribute, Attribute> CARRY_CAPACITY = ATTRIBUTES.register("carry_capacity",
            () -> new RangedAttribute("attribute.name.craftov_weight.carry_capacity", 1, 0.05, 16).setSyncable(true));
    public static final DeferredHolder<Attribute, Attribute> CARRY_CAPACITY_BONUS = ATTRIBUTES.register(
            "carry_capacity_bonus", () -> new RangedAttribute("attribute.name.craftov_weight.carry_capacity_bonus",
                    0, 0, Integer.MAX_VALUE).setSyncable(true));
    public static final DeferredHolder<Attribute, Attribute> LOAD_EXERTION = ATTRIBUTES.register("load_exertion",
            () -> new RangedAttribute("attribute.name.craftov_weight.load_exertion", 1, 0, 16).setSyncable(true));
    static final DeferredHolder<AttachmentType<?>, AttachmentType<WeightHunger>> HUNGER =
            ATTACHMENTS.register("hunger", () -> AttachmentType.builder(WeightHunger::new).build());

    public static final DeferredHolder<MobEffect, MobEffect> LOAD_BOOST = EFFECTS.register("load_boost",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x65AD96) { }
                    .addAttributeModifier(CARRY_CAPACITY, CraftovWeight.id("load_boost"), 0.5,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    private static final DeferredHolder<MobEffect, MobEffect> HUNGER_COST = EFFECTS.register("hunger_cost",
            () -> new InstantenousMobEffect(MobEffectCategory.HARMFUL, 0xC58C55) {
                @Override
                public boolean applyEffectTick(LivingEntity entity, int amplifier) {
                    if (entity instanceof ServerPlayer player && WeightMovement.appliesTo(player)
                            && !CraftovWeight.isHungerExempt(player)) {
                        var food = player.getFoodData();
                        int remaining = Math.max(0, food.getFoodLevel() - 2);
                        food.setFoodLevel(remaining);
                        food.setSaturation(Math.min(food.getSaturationLevel(), remaining));
                    }
                    return true;
                }
            });

    private static final DeferredHolder<Potion, Potion> LOAD_POTION = POTIONS.register("load_boost",
            () -> potion("load_boost", 180, 0));
    private static final DeferredHolder<Potion, Potion> LONG_LOAD_POTION = POTIONS.register("long_load_boost",
            () -> potion("long_load_boost", 480, 0));
    private static final DeferredHolder<Potion, Potion> STRONG_LOAD_POTION = POTIONS.register("strong_load_boost",
            () -> potion("strong_load_boost", 90, 1));

    static void register(IEventBus modBus) {
        ATTRIBUTES.register(modBus);
        EFFECTS.register(modBus);
        POTIONS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(WeightContent::playerAttributes);
        NeoForge.EVENT_BUS.addListener(WeightContent::brewing);
    }

    private static Potion potion(String name, int seconds, int amplifier) {
        return new Potion(name, new MobEffectInstance(LOAD_BOOST, seconds * 20, amplifier),
                new MobEffectInstance(HUNGER_COST, 1));
    }

    private static void playerAttributes(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, CARRY_CAPACITY);
        event.add(EntityType.PLAYER, CARRY_CAPACITY_BONUS);
        event.add(EntityType.PLAYER, LOAD_EXERTION);
    }

    private static void brewing(RegisterBrewingRecipesEvent event) {
        var brewing = event.getBuilder();
        brewing.addMix(Potions.AWKWARD, Items.FEATHER, LOAD_POTION);
        brewing.addMix(LOAD_POTION, Items.REDSTONE, LONG_LOAD_POTION);
        brewing.addMix(LOAD_POTION, Items.GLOWSTONE_DUST, STRONG_LOAD_POTION);
    }
}

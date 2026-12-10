package dev.craftov;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.serialization.Codec;
import dev.craftov.mixin.MobEffectInstanceAccessor;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;
import dev.craftovweight.WeightContent;
import dev.searchablecrates.SearchableCrates;

public final class Ornaments {
    static final String SLOT = "craftov_ornament";
    static final int SLOTS = 2;
    static final int DRAW_COST = 10;
    static final int TIER_I_CHANCE = 50;
    static final int TIER_II_CHANCE = 35;
    static final int TIER_III_CHANCE = 100 - TIER_I_CHANCE - TIER_II_CHANCE;
    private static final ResourceLocation SUPPRESSION_REDUCTION =
            ResourceLocation.fromNamespaceAndPath("tacz_craftov_suppression", "visual_reduction");

    enum Effect {
        CAPACITY("capacity", 4, 8, 12),
        SPEED("speed", 5, 10, 15),
        HEALTH("health", 1, 3, 5),
        SEARCH("search", 15, 30, 45),
        EXERTION("exertion", 15, 25, 35),
        HEAT("heat", 20, 30, 50),
        FALL("fall", 1, 2, 3),
        DAMAGE("damage", 5, 8, 12),
        SPREAD("spread", 8, 16, 24, 3, 5, 8),
        STEALTH("stealth", 8, 16, 24),
        AIM("aim", 4, 8, 12),
        HEADSHOT("headshot", 6, 10, 14),
        RANGE("range", 5, 10, 15),
        FOOD("food", 10, 20, 30),
        RECOVERY("recovery", 18, 14, 10),
        ARMOR("armor", 1, 2, 3),
        BLAST("blast", 20, 30, 50),
        GUN_CARE("gun_care", 15, 25, 35),
        RELOAD("reload", 10, 20, 35),
        EXECUTION("execution", 15, 30, 40),
        EXPERIENCE("experience", 15, 25, 35),
        POISON("poison", 30, 50, 70),
        BULLET_SPEED("bullet_speed", 10, 20, 30),
        QUICK_MEDICINE("quick_medicine", 25, 50, 75),
        SUPPRESSION("suppression", 25, 45, 65);

        final String id;
        private final int[] values;
        private final int[] aimedValues;

        Effect(String id, int first, int second, int third, int... aimed) {
            this.id = id;
            values = new int[] {first, second, third};
            aimedValues = aimed.length == 0 ? null : aimed;
        }

        int value(int tier) {
            return values[tier - 1];
        }

        // Values that only apply while aiming, such as the aimed share of the spread ornament.
        int aimedValue(int tier) {
            return aimedValues == null ? value(tier) : aimedValues[tier - 1];
        }
    }

    private static final Effect[] EFFECTS = Effect.values();
    private static final Map<Effect, DeferredHolder<Item, OrnamentItem>> ITEMS = new EnumMap<>(Effect.class);
    private static final ThreadLocal<RestoringEquipment> RESTORING_EQUIPMENT = new ThreadLocal<>();

    private record RestoringEquipment(Player player, IDynamicStackHandler stacks) {}

    private static final class TierComponent {
        private static final DeferredRegister.DataComponents REGISTER =
                DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Craftov.ID);
        private static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> TYPE =
                REGISTER.registerComponentType("ornament_tier",
                        builder -> builder.persistent(Codec.intRange(1, 3)).networkSynchronized(ByteBufCodecs.VAR_INT));
    }

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        TierComponent.REGISTER.register(bus);
        for (Effect effect : EFFECTS) {
            ITEMS.put(effect, items.register("ornament_" + effect.id, () -> new OrnamentItem(effect)));
        }
    }

    static ItemStack draw(RandomSource random) {
        var effect = EFFECTS[random.nextInt(EFFECTS.length)];
        var stack = new ItemStack(ITEMS.get(effect).get());
        stack.set(TierComponent.TYPE.get(), tierForRoll(random.nextInt(100)));
        return stack;
    }

    static int tierForRoll(int roll) {
        return roll < TIER_I_CHANCE ? 1 : roll < TIER_I_CHANCE + TIER_II_CHANCE ? 2 : 3;
    }

    static int salePrice(ItemStack stack) {
        if (!(stack.getItem() instanceof OrnamentItem)) return -1;
        return switch (tier(stack)) {
            case 1 -> 300;
            case 2 -> 800;
            default -> 2_000;
        };
    }

    static boolean isOrnament(ItemStack stack) {
        return stack.getItem() instanceof OrnamentItem;
    }

    static int tier(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(TierComponent.TYPE.get(), 1), 1, 3);
    }

    static ResourceLocation rarityVariant(ItemStack stack) {
        if (!(stack.getItem() instanceof OrnamentItem)) return null;
        return switch (tier(stack)) {
            case 1 -> Craftov.id("ornament_tier_1");
            case 2 -> Craftov.id("ornament_tier_2");
            default -> Craftov.id("ornament_tier_3");
        };
    }

    static int value(LivingEntity wearer, Effect effect) {
        int tier = ornamentTier(wearer, effect);
        return tier == 0 ? 0 : effect.value(tier);
    }

    static int aimedValue(LivingEntity wearer, Effect effect) {
        int tier = ornamentTier(wearer, effect);
        return tier == 0 ? 0 : effect.aimedValue(tier);
    }

    private static int ornamentTier(LivingEntity wearer, Effect effect) {
        var equipment = equipment(wearer);
        if (equipment == null) return 0;
        int strongest = 0;
        for (int slot = 0; slot < Math.min(SLOTS, equipment.getSlots()); slot++) {
            var stack = equipment.getStackInSlot(slot);
            if (stack.getItem() instanceof OrnamentItem item && item.effect == effect) {
                strongest = Math.max(strongest, tier(stack));
            }
        }
        return strongest;
    }

    static double reloadTimeMultiplier(LivingEntity shooter) {
        return 1 - value(shooter, Effect.RELOAD) / 100.0;
    }

    public static float bulletSpeedMultiplier(LivingEntity shooter) {
        return shooter instanceof Player ? 1 + value(shooter, Effect.BULLET_SPEED) / 100F : 1;
    }

    static int shortenedDuration(int duration, int reduction) {
        return (int) Math.max(1, Math.round((long) duration * (100 - reduction) / 100.0));
    }

    static boolean belowExecutionThreshold(float health, float maximum, int threshold) {
        return health > 0 && health * 100 < maximum * threshold;
    }

    public static MobEffectInstance reducePoison(LivingEntity target, MobEffectInstance effect) {
        if (!(target instanceof ServerPlayer) || !effect.is(MobEffects.POISON)) return effect;
        int reduction = value(target, Effect.POISON);
        return reduction > 0 ? shortenPoison(effect, reduction) : effect;
    }

    private static MobEffectInstance shortenPoison(MobEffectInstance effect, int reduction) {
        var hidden = ((MobEffectInstanceAccessor) effect).craftov$getHiddenEffect();
        var copy = new MobEffectInstance(effect.getEffect(), effect.mapDuration(ticks -> shortenedDuration(ticks, reduction)),
                effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon(),
                hidden == null ? null : shortenPoison(hidden, reduction));
        copy.getCures().clear();
        copy.getCures().addAll(effect.getCures());
        return copy;
    }

    static List<ItemStack> equipped(Player player) {
        var equipment = equipment(player);
        if (equipment == null) return List.of();
        List<ItemStack> result = new ArrayList<>(equipment.getSlots());
        for (int slot = 0; slot < equipment.getSlots(); slot++) {
            var stack = equipment.getStackInSlot(slot);
            if (!stack.isEmpty()) result.add(stack);
        }
        return result;
    }

    static IDynamicStackHandler equipment(LivingEntity wearer) {
        return CuriosApi.getCuriosInventory(wearer)
                .flatMap(handler -> handler.getStacksHandler(SLOT))
                .map(ICurioStacksHandler::getStacks)
                .orElse(null);
    }

    public static boolean validateSavedEquipment(LivingEntity wearer, String slot, IDynamicStackHandler stacks,
                                                 BooleanSupplier validate) {
        if (!SLOT.equals(slot) || !(wearer instanceof Player player)) return validate.getAsBoolean();
        // Curios publishes the new handler only after validating its saved stacks.
        var previous = RESTORING_EQUIPMENT.get();
        RESTORING_EQUIPMENT.set(new RestoringEquipment(player, stacks));
        try {
            return validate.getAsBoolean();
        } finally {
            if (previous == null) RESTORING_EQUIPMENT.remove();
            else RESTORING_EQUIPMENT.set(previous);
        }
    }

    static boolean canEquip(SlotContext context, Predicate<ItemStack> sameKind) {
        int index = context.index();
        if (!SLOT.equals(context.identifier()) || context.cosmetic() || index < 0 || index >= SLOTS
                || !(context.entity() instanceof Player player)) return false;
        var restoring = RESTORING_EQUIPMENT.get();
        IDynamicStackHandler stacks;
        if (restoring != null && restoring.player() == player) {
            stacks = restoring.stacks();
        } else {
            if (player.isSpectator()) return false;
            stacks = equipment(player);
        }
        if (stacks == null || index >= stacks.getSlots()) return false;
        for (int slot = 0; slot < Math.min(SLOTS, stacks.getSlots()); slot++) {
            if (slot != index && sameKind.test(stacks.getStackInSlot(slot))) return false;
        }
        return true;
    }

    static void restore(ServerPlayer player, int slot, ItemStack stack) {
        var equipment = equipment(player);
        if (equipment != null && slot < SLOTS && slot < equipment.getSlots() && equipment.getStackInSlot(slot).isEmpty()) {
            equipment.setStackInSlot(slot, stack);
        } else {
            player.getInventory().placeItemBackInInventory(stack);
        }
    }

    static int roundedNutrition(int nutrition, int percent, RandomSource random) {
        long bonus = (long) nutrition * percent;
        int remainder = (int) (bonus % 100);
        return (int) (bonus / 100) + (remainder > 0 && random.nextInt(100) < remainder ? 1 : 0);
    }

    private static final class OrnamentItem extends Item implements ICurioItem {
        private final Effect effect;

        OrnamentItem(Effect effect) {
            super(new Properties().stacksTo(1));
            this.effect = effect;
        }

        @Override
        public Component getName(ItemStack stack) {
            return Component.translatable(getDescriptionId()).append(" ").append(switch (tier(stack)) {
                case 1 -> "I";
                case 2 -> "II";
                default -> "III";
            });
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            int tier = tier(stack);
            MutableComponent text = Component.translatable(getDescriptionId() + ".effect", effect.value(tier));
            if (effect.aimedValues != null) {
                text = Component.translatable(getDescriptionId() + ".effect", effect.value(tier), effect.aimedValue(tier));
            }
            tooltip.add(text.withStyle(ChatFormatting.GRAY));
        }

        @Override
        public boolean canEquip(SlotContext context, ItemStack stack) {
            return Ornaments.canEquip(context, other -> other.getItem() instanceof OrnamentItem item && item.effect == effect);
        }

        @Override
        public boolean canUnequip(SlotContext context, ItemStack stack) {
            return context.entity() instanceof Player;
        }

        @Override
        public Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(
                SlotContext context, ResourceLocation id, ItemStack stack) {
            var result = HashMultimap.<Holder<Attribute>, AttributeModifier>create();
            if (!SLOT.equals(context.identifier()) || context.cosmetic() || context.index() >= SLOTS) return result;

            Holder<Attribute> attribute = switch (effect) {
                case CAPACITY -> WeightContent.CARRY_CAPACITY;
                case SPEED -> Attributes.MOVEMENT_SPEED;
                case HEALTH -> Attributes.MAX_HEALTH;
                case SEARCH -> SearchableCrates.SEARCH_TIME;
                case EXERTION -> WeightContent.LOAD_EXERTION;
                case FALL -> Attributes.SAFE_FALL_DISTANCE;
                case ARMOR -> Attributes.ARMOR;
                case SUPPRESSION -> BuiltInRegistries.ATTRIBUTE.getHolder(SUPPRESSION_REDUCTION).orElse(null);
                default -> null;
            };
            if (attribute == null) return result;

            int value = effect.value(tier(stack));
            double amount = switch (effect) {
                case CAPACITY, SPEED, SUPPRESSION -> value / 100.0;
                case SEARCH, EXERTION -> -value / 100.0;
                case HEALTH -> value * 2;
                default -> value;
            };
            var operation = switch (effect) {
                case CAPACITY, SPEED, SEARCH, EXERTION -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
                default -> AttributeModifier.Operation.ADD_VALUE;
            };
            result.put(attribute, new AttributeModifier(id, amount, operation));
            return result;
        }
    }
}

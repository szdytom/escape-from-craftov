package dev.craftov;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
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

final class Ornaments {
    static final String SLOT = "craftov_ornament";
    static final int SLOTS = 2;
    static final int DRAW_COST = 10;

    enum Effect {
        CAPACITY("capacity", 4, 8, 12),
        SPEED("speed", 2, 4, 6),
        HEALTH("health", 1, 2, 3),
        SEARCH("search", 15, 30, 45),
        EXERTION("exertion", 15, 25, 35),
        HEAT("heat", 10, 20, 30),
        FALL("fall", 1, 2, 3),
        DAMAGE("damage", 5, 8, 12),
        SPREAD("spread", 8, 16, 24),
        STEALTH("stealth", 8, 16, 24),
        AIM("aim", 4, 8, 12),
        HEADSHOT("headshot", 6, 10, 14),
        RANGE("range", 5, 10, 15),
        FOOD("food", 10, 20, 30),
        RECOVERY("recovery", 18, 14, 10),
        ARMOR("armor", 1, 2, 3),
        BLAST("blast", 8, 16, 24);

        final String id;
        private final int[] values;

        Effect(String id, int first, int second, int third) {
            this.id = id;
            values = new int[] {first, second, third};
        }

        int value(int tier) {
            return values[tier - 1];
        }
    }

    private static final Effect[] EFFECTS = Effect.values();
    private static final Map<Effect, DeferredHolder<Item, OrnamentItem>> ITEMS = new EnumMap<>(Effect.class);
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
        return roll < 75 ? 1 : roll < 95 ? 2 : 3;
    }

    static int salePrice(ItemStack stack) {
        if (!(stack.getItem() instanceof OrnamentItem)) return -1;
        return switch (tier(stack)) {
            case 1 -> 300;
            case 2 -> 800;
            default -> 2_000;
        };
    }

    private static int tier(ItemStack stack) {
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
        var equipment = equipment(wearer);
        if (equipment == null) return 0;
        int value = 0;
        int strongestTier = 0;
        for (int slot = 0; slot < Math.min(SLOTS, equipment.getSlots()); slot++) {
            var stack = equipment.getStackInSlot(slot);
            if (stack.getItem() instanceof OrnamentItem item && item.effect == effect && tier(stack) > strongestTier) {
                strongestTier = tier(stack);
                value = effect.value(strongestTier);
            }
        }
        return value;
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
            int value = effect.value(tier(stack));
            Object display = effect == Effect.HEALTH ? switch (value) {
                case 1 -> "0.5";
                case 2 -> "1";
                default -> "1.5";
            } : value;
            tooltip.add(Component.translatable(getDescriptionId() + ".effect", display).withStyle(ChatFormatting.GRAY));
        }

        @Override
        public boolean canEquip(SlotContext context, ItemStack stack) {
            if (!validSlot(context) || !(context.entity() instanceof Player player) || player.isSpectator()) return false;
            var equipment = equipment(player);
            if (equipment == null || context.index() >= equipment.getSlots()) return false;
            if (RaidDestination.isArena(player.level().dimension())
                    && !equipment.getStackInSlot(context.index()).isEmpty()) return false;
            for (int slot = 0; slot < Math.min(SLOTS, equipment.getSlots()); slot++) {
                if (slot != context.index() && equipment.getStackInSlot(slot).getItem() instanceof OrnamentItem other
                        && other.effect == effect) return false;
            }
            return true;
        }

        @Override
        public boolean canUnequip(SlotContext context, ItemStack stack) {
            return context.entity() instanceof Player player && !RaidDestination.isArena(player.level().dimension());
        }

        private static boolean validSlot(SlotContext context) {
            return SLOT.equals(context.identifier()) && !context.cosmetic()
                    && context.index() >= 0 && context.index() < SLOTS;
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
                default -> null;
            };
            if (attribute == null) return result;

            int value = effect.value(tier(stack));
            double amount = switch (effect) {
                case CAPACITY, SPEED -> value / 100.0;
                case SEARCH, EXERTION -> -value / 100.0;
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

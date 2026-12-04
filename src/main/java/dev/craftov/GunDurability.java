package dev.craftov;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class GunDurability {
    static final int MAXIMUM_LIMIT = 1_000_000;
    static final int HIP_SPREAD_PENALTY = 25;
    static final int AIM_SPREAD_PENALTY = 10;
    private static final Map<ResourceLocation, Integer> DEFAULT_OVERRIDES = Map.of(
            ResourceLocation.parse("tacz:ak47"), 2_500, ResourceLocation.parse("tacz:m4a1"), 3_000);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Craftov.ID);
    private static final Supplier<DataComponentType<Condition>> CONDITION =
            COMPONENTS.registerComponentType("gun_durability", builder ->
                    builder.persistent(Condition.CODEC).networkSynchronized(StreamCodec.composite(
                            ByteBufCodecs.VAR_INT, Condition::maximum,
                            ByteBufCodecs.VAR_INT, Condition::remaining, Condition::new)));

    record Condition(int maximum, int remaining) {
        private static final Codec<Condition> CODEC = RecordCodecBuilder.<Condition>create(instance -> instance.group(
                Codec.intRange(2, MAXIMUM_LIMIT).fieldOf("maximum").forGetter(Condition::maximum),
                Codec.intRange(1, MAXIMUM_LIMIT).fieldOf("remaining").forGetter(Condition::remaining)
        ).apply(instance, Condition::new)).validate(condition -> condition.remaining <= condition.maximum
                ? DataResult.success(condition) : DataResult.error(() -> "Gun durability exceeds its maximum"));

        boolean worn() {
            return 2 * remaining < maximum;
        }

        boolean blocked() {
            return remaining <= 1;
        }

        int resalePrice(int fullPrice) {
            if (fullPrice <= 0) return 0;
            return Math.max(1, (int) ((long) fullPrice * (maximum + 4L * remaining) / (5L * maximum)));
        }

        int minimumSalvage() {
            return Math.ceilDiv(maximum, 5);
        }
    }

    static void register(IEventBus bus) {
        COMPONENTS.register(bus);
    }

    static Condition recorded(ItemStack stack) {
        return stack.get(CONDITION.get());
    }

    static Condition condition(ItemStack stack, Map<ResourceLocation, Integer> overrides) {
        var gun = IGun.getIGunOrNull(stack);
        if (gun == null) return null;
        var saved = recorded(stack);
        if (saved != null) return saved;
        var id = gun.getGunId(stack);
        var index = TimelessAPI.getCommonGunIndex(id);
        if (index.isEmpty()) return null;
        Integer maximum = overrides.get(id);
        if (maximum == null) maximum = DEFAULT_OVERRIDES.get(id);
        if (maximum == null) maximum = defaultMaximum(index.get().getType(), index.get().getGunData());
        return new Condition(maximum, maximum);
    }

    private static int defaultMaximum(String type, GunData data) {
        var modes = data.getFireModeSet();
        boolean automatic = modes.contains(FireMode.AUTO);
        boolean rapid = automatic || modes.contains(FireMode.BURST);
        return switch (type) {
            case "pistol" -> rapid ? 1_500 : 1_000;
            case "smg" -> smgMaximum(modes.stream().mapToInt(data::getRoundsPerMinute).max().orElse(0));
            case "shotgun" -> automatic ? 450 : 300;
            case "sniper" -> 500;
            case "rifle" -> rapid ? 2_750 : 2_000;
            case "mg" -> 5_000;
            case "rpg" -> 100;
            default -> 2_000;
        };
    }

    private static int smgMaximum(int rpm) {
        if (rpm < 750) return 3_000;
        return rpm < 900 ? 4_000 : 5_000;
    }

    static void set(ItemStack stack, Condition condition) {
        stack.set(CONDITION.get(), condition);
    }

    static void salvage(ItemStack stack, Map<ResourceLocation, Integer> overrides, RandomSource random) {
        var condition = condition(stack, overrides);
        if (condition == null) return;
        int remaining = random.nextIntBetweenInclusive(condition.minimumSalvage(), condition.maximum());
        set(stack, new Condition(condition.maximum(), remaining));
    }

    static boolean worn(ItemStack stack) {
        var condition = recorded(stack);
        return condition != null && condition.worn();
    }

    static boolean blocked(ItemStack stack) {
        var condition = recorded(stack);
        return condition != null && condition.blocked();
    }

    static Component repairWarning() {
        return Component.translatable("message.craftov.gun_needs_repair");
    }

    private GunDurability() {}
}

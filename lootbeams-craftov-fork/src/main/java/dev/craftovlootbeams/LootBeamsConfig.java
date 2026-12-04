package dev.craftovlootbeams;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.ModConfigSpec;

final class LootBeamsConfig {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.BooleanValue BEAM;
    static final ModConfigSpec.BooleanValue GLOW;
    static final ModConfigSpec.BooleanValue LABEL;
    static final ModConfigSpec.BooleanValue SOUND;
    static final ModConfigSpec.IntValue RANGE;
    static final ModConfigSpec.IntValue LABEL_RANGE;
    static final ModConfigSpec.DoubleValue HEIGHT;
    static final ModConfigSpec.DoubleValue WIDTH;
    private static final ModConfigSpec.EnumValue<Rarity> MINIMUM_RARITY;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> INCLUDE;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> EXCLUDE;

    static {
        var builder = new ModConfigSpec.Builder();
        BEAM = builder.comment("Draw a colored beam above eligible drops.").define("beam", true);
        GLOW = builder.comment("Draw a soft glow beneath eligible drops.").define("groundGlow", true);
        LABEL = builder.comment("Show the name, stack size and rarity when looking at a nearby drop.")
                .define("label", true);
        SOUND = builder.comment("Play a sound the first time a nearby, eligible drop is noticed.")
                .define("sound", false);
        RANGE = builder.comment("Maximum beam and glow distance in blocks.").defineInRange("range", 24, 1, 64);
        LABEL_RANGE = builder.comment("Maximum label distance in blocks.").defineInRange("labelRange", 7, 1, 16);
        HEIGHT = builder.comment("Beam height in blocks.").defineInRange("height", 1.4, 0.25, 8.0);
        WIDTH = builder.comment("Beam width in blocks.").defineInRange("width", 0.22, 0.05, 1.0);
        MINIMUM_RARITY = builder.comment("Minimum vanilla rarity for effects. NeoForge rarities above it also qualify.")
                .defineEnum("minimumRarity", Rarity.RARE, Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC);
        INCLUDE = builder.comment("Item IDs or #tags to show even below the minimum rarity.")
                .defineListAllowEmpty("include", List.of(), () -> "minecraft:diamond", LootBeamsConfig::isSelector);
        EXCLUDE = builder.comment("Item IDs or #tags to always hide. Takes priority over include.")
                .defineListAllowEmpty("exclude", List.of(), () -> "minecraft:stick", LootBeamsConfig::isSelector);
        SPEC = builder.build();
    }

    private LootBeamsConfig() {}

    static boolean shows(ItemStack stack, Rarity rarity) {
        return !matches(stack, EXCLUDE.get())
                && (rarity.ordinal() >= MINIMUM_RARITY.get().ordinal() || matches(stack, INCLUDE.get()));
    }

    private static boolean isSelector(Object value) {
        if (!(value instanceof String selector)) return false;
        String id = selector.startsWith("#") ? selector.substring(1) : selector;
        return !id.isEmpty() && ResourceLocation.tryParse(id) != null;
    }

    private static boolean matches(ItemStack stack, List<? extends String> selectors) {
        for (String selector : selectors) {
            if (selector.startsWith("#")) {
                if (stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(selector.substring(1))))) return true;
            } else if (BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ResourceLocation.parse(selector))) {
                return true;
            }
        }
        return false;
    }
}

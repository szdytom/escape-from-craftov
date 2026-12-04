package dev.tradeui;

import dev.tradeui.TradeShop.Offer;
import java.util.Arrays;
import java.util.IllegalFormatException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;

public final class TradeSearch {
    private static final List<Function<ItemStack, ResourceLocation>> VARIANT_IDS = new CopyOnWriteArrayList<>();
    private static Language activeLanguage;
    private static Language english;

    private TradeSearch() {}

    /** Registers a client-side lookup for an item variant. Return null for other stacks. */
    public static void registerVariantId(Function<ItemStack, ResourceLocation> lookup) {
        VARIANT_IDS.add(Objects.requireNonNull(lookup));
    }

    static Language englishLanguage(ResourceManager resources) {
        Language current = Language.getInstance();
        if (activeLanguage != current) {
            english = ClientLanguage.loadFrom(resources, List.of(Language.DEFAULT), false);
            activeLanguage = current;
        }
        return english;
    }

    static boolean matches(Offer offer, String term, Language english) {
        ItemStack stack = offer.icon();
        return contains(offer.name().getString(), term)
                || BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().contains(term)
                || stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).potion()
                        .flatMap(Holder::unwrapKey).map(ResourceKey::location)
                        .filter(id -> id.toString().contains(term)).isPresent()
                || VARIANT_IDS.stream().map(lookup -> lookup.apply(stack)).filter(Objects::nonNull)
                        .anyMatch(id -> id.toString().contains(term))
                || contains(englishName(offer.name(), english), term)
                || contains(englishName(stack.getHoverName(), english), term);
    }

    private static boolean contains(String text, String term) {
        return text.toLowerCase(Locale.ROOT).contains(term);
    }

    private static String englishName(Component name, Language english) {
        StringBuilder text = new StringBuilder();
        if (name.getContents() instanceof TranslatableContents translation) {
            String template = english.getOrDefault(translation.getKey(), "");
            if (template.indexOf('%') >= 0) {
                Object[] args = Arrays.stream(translation.getArgs())
                        .map(arg -> arg instanceof Component component ? englishName(component, english) : arg)
                        .toArray();
                try {
                    template = String.format(Locale.ROOT, template, args);
                } catch (IllegalFormatException ignored) {
                    // Minecraft displays the original text when a translation cannot be formatted.
                }
            }
            text.append(template);
        } else {
            text.append(name.plainCopy().getString());
        }
        for (Component sibling : name.getSiblings()) text.append(englishName(sibling, english));
        return text.toString();
    }
}

package dev.craftovrarity;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

final class RarityRules {
    static final RarityRules EMPTY = new RarityRules(List.of());
    private static final FileToIdConverter FILES = FileToIdConverter.json("rarity_overrides");
    private static final Codec<Integer> PRIORITY = Codec.DOUBLE.comapFlatMap(value ->
            value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE && value == Math.rint(value)
                    ? DataResult.success(value.intValue()) : DataResult.error(() -> "Expected an integer priority: " + value),
            Integer::doubleValue);

    record Target(ResourceLocation id, boolean tag) {
        private static final Codec<Target> CODEC = Codec.STRING.comapFlatMap(value -> {
            boolean tag = value.startsWith("#");
            ResourceLocation id = ResourceLocation.tryParse(tag ? value.substring(1) : value);
            return id == null || id.getPath().isEmpty() ? DataResult.error(() -> "Invalid rarity target: " + value)
                    : DataResult.success(new Target(id, tag));
        }, target -> (target.tag ? "#" : "") + target.id);
    }

    record Definition(List<Target> targets, Optional<ResourceLocation> selector, Rarity rarity, int priority) {
        private static final Codec<Definition> CODEC = RecordCodecBuilder.<Definition>create(instance -> instance.group(
                Target.CODEC.listOf().fieldOf("targets").forGetter(Definition::targets),
                ResourceLocation.CODEC.optionalFieldOf("selector").forGetter(Definition::selector),
                Rarity.CODEC.fieldOf("rarity").forGetter(Definition::rarity),
                PRIORITY.optionalFieldOf("priority", 0).forGetter(Definition::priority)
        ).apply(instance, Definition::new)).validate(definition -> {
            if (definition.targets.isEmpty()) return DataResult.error(() -> "Rarity rule requires at least one target");
            if (definition.selector.isPresent() && definition.targets.stream().anyMatch(Target::tag)) {
                return DataResult.error(() -> "Tags can only match item IDs, not variant selectors");
            }
            return DataResult.success(definition);
        });
    }

    private static final Codec<List<Definition>> FILE_CODEC = Definition.CODEC.listOf().fieldOf("rules").codec();
    static final Codec<RarityRules> SYNC_CODEC = FILE_CODEC.xmap(RarityRules::new, rules -> rules.definitions);

    private record Source(ResourceLocation id, Resource resource, int packOrder) {}
    private record Match(Rarity rarity, int order) {}
    private record Tagged(TagKey<Item> tag, Match match) {}
    private record Variants(ResourceLocation selector, Map<ResourceLocation, Match> matches) {}

    private final List<Definition> definitions;
    private final Map<ResourceLocation, Match> items = new HashMap<>();
    private final List<Tagged> tags = new ArrayList<>();
    private final List<Variants> variants;

    private RarityRules(List<Definition> definitions) {
        this.definitions = List.copyOf(definitions);
        Map<ResourceLocation, Map<ResourceLocation, Match>> bySelector = new HashMap<>();
        for (int order = 0; order < definitions.size(); order++) {
            Definition definition = definitions.get(order);
            Match match = new Match(definition.rarity, order);
            Map<ResourceLocation, Match> byId = definition.selector
                    .map(selector -> bySelector.computeIfAbsent(selector, key -> new HashMap<>())).orElse(items);
            for (Target target : definition.targets) {
                if (target.tag) tags.add(new Tagged(TagKey.create(Registries.ITEM, target.id), match));
                else byId.put(target.id, match);
            }
        }
        variants = bySelector.entrySet().stream().map(entry -> new Variants(entry.getKey(), entry.getValue())).toList();
    }

    static RarityRules load(ResourceManager manager) {
        Map<String, Integer> packs = new HashMap<>();
        manager.listPacks().forEachOrdered(pack -> packs.put(pack.packId(), packs.size()));
        var sources = FILES.listMatchingResources(manager).entrySet().stream()
                .map(entry -> new Source(FILES.fileToId(entry.getKey()), entry.getValue(),
                        packs.getOrDefault(entry.getValue().sourcePackId(), -1)))
                .sorted(Comparator.comparingInt(Source::packOrder).thenComparing(source -> source.id.toString()))
                .toList();
        List<Definition> definitions = new ArrayList<>();
        for (Source source : sources) {
            try (var reader = source.resource.openAsReader()) {
                definitions.addAll(FILE_CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow());
            } catch (IOException | RuntimeException error) {
                throw new IllegalArgumentException("Invalid rarity rules " + source.id + " in "
                        + source.resource.sourcePackId() + ": " + error.getMessage(), error);
            }
        }
        // Stable sort keeps pack, file and declaration order as tie breakers.
        definitions.sort(Comparator.comparingInt(Definition::priority));
        return definitions.isEmpty() ? EMPTY : new RarityRules(definitions);
    }

    Rarity resolve(ItemStack stack, Rarity base, Map<ResourceLocation, Function<ItemStack, ResourceLocation>> selectors) {
        if (definitions.isEmpty() || stack.isEmpty()) return base;
        Match best = items.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        for (int i = tags.size() - 1; i >= 0; i--) {
            Tagged candidate = tags.get(i);
            if (best != null && candidate.match.order <= best.order) break;
            if (stack.is(candidate.tag)) {
                best = candidate.match;
                break;
            }
        }
        for (Variants variants : variants) {
            var selector = selectors.get(variants.selector);
            if (selector == null) continue;
            Match candidate = variants.matches.get(selector.apply(stack));
            if (candidate != null && (best == null || candidate.order > best.order)) best = candidate;
        }
        return best == null ? base : best.rarity;
    }
}

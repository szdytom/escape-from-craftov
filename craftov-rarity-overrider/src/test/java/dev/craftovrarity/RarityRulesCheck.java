package dev.craftovrarity;

import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.neoforged.fml.loading.LoadingModList;

final class RarityRulesCheck {
    public static void main(String[] args) throws IOException {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        var swords = TagKey.create(Registries.ITEM, ResourceLocation.parse("test:swords"));
        BuiltInRegistries.ITEM.bindTags(Map.of(swords, List.of(Items.WOODEN_SWORD.builtInRegistryHolder(),
                Items.STONE_SWORD.builtInRegistryHolder(), Items.DIAMOND_SWORD.builtInRegistryHolder())));

        Path temp = Files.createTempDirectory("craftov-rarity-rules");
        Path lower = temp.resolve("lower");
        Path higher = temp.resolve("higher");
        try {
            write(lower, "z", """
                    {"rules": [
                      {"targets": ["#test:swords"], "rarity": "uncommon", "priority": 1},
                      {"targets": ["minecraft:diamond_sword"], "rarity": "epic", "priority": 10},
                      {"targets": ["minecraft:apple"], "rarity": "epic"}
                    ]}
                    """);
            write(lower, "replaced", """
                    {"rules": [{"targets": ["minecraft:bread"], "rarity": "epic", "priority": 99}]}
                    """);
            write(higher, "replaced", """
                    {"rules": [{"targets": ["#test:swords"], "rarity": "rare", "priority": 1}]}
                    """);
            write(higher, "a", """
                    {"rules": [{"targets": ["minecraft:apple"], "rarity": "uncommon"}]}
                    """);
            write(higher, "b", """
                    {"rules": [
                      {"targets": ["minecraft:apple"], "rarity": "epic"},
                      {"targets": ["minecraft:apple"], "rarity": "rare"},
                      {"targets": ["minecraft:wooden_sword"], "rarity": "common"},
                      {"selector": "test:variant", "targets": ["test:wood"], "rarity": "epic", "priority": 2}
                    ]}
                    """);

            try (var manager = manager(lower, higher)) {
                var rules = RarityRules.load(manager);
                checkCascade(rules);
                var codec = ByteBufCodecs.fromCodec(RarityRules.SYNC_CODEC);
                var buf = Unpooled.buffer();
                try {
                    codec.encode(buf, rules);
                    checkCascade(codec.decode(buf));
                } finally {
                    buf.release();
                }
            }

            write(higher, "invalid", """
                    {"rules": [{"targets": ["minecraft:apple"], "rarity": "rare", "priority": 1.5}]}
                    """);
            try (var manager = manager(lower, higher)) {
                try {
                    RarityRules.load(manager);
                    throw new AssertionError("Fractional priority must fail to load");
                } catch (IllegalArgumentException error) {
                    require(error.getMessage().contains("test:invalid in higher"), "Invalid rule should identify its source");
                }
            }
        } finally {
            try (var paths = Files.walk(temp)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
        System.out.println("Validated rarity priorities, pack shadowing, tags, variants and sync encoding.");
    }

    private static void checkCascade(RarityRules rules) {
        require(rules.resolve(new ItemStack(Items.DIAMOND_SWORD), Rarity.COMMON, Map.of()) == Rarity.EPIC,
                "Higher explicit priority beats pack order");
        require(rules.resolve(new ItemStack(Items.STONE_SWORD), Rarity.COMMON, Map.of()) == Rarity.RARE,
                "Higher pack wins a priority tie between tags");
        require(rules.resolve(new ItemStack(Items.WOODEN_SWORD), Rarity.COMMON, Map.of()) == Rarity.RARE,
                "Tag can beat a lower-priority item ID");
        require(rules.resolve(new ItemStack(Items.APPLE), Rarity.COMMON, Map.of()) == Rarity.RARE,
                "Higher pack, later file, then later declaration break priority ties");
        require(rules.resolve(new ItemStack(Items.BREAD), Rarity.COMMON, Map.of()) == Rarity.COMMON,
                "Higher pack shadows the whole file and unmatched items retain base rarity");
        Map<ResourceLocation, Function<ItemStack, ResourceLocation>> selectors = Map.of(
                ResourceLocation.parse("test:variant"), stack -> stack.is(Items.WOODEN_SWORD)
                        ? ResourceLocation.parse("test:wood") : null);
        require(rules.resolve(new ItemStack(Items.WOODEN_SWORD), Rarity.COMMON, selectors) == Rarity.EPIC,
                "A registered variant participates in the same cascade");
    }

    private static MultiPackResourceManager manager(Path lower, Path higher) {
        return new MultiPackResourceManager(PackType.SERVER_DATA, List.of(pack("lower", lower), pack("higher", higher)));
    }

    private static PathPackResources pack(String id, Path path) {
        return new PathPackResources(new PackLocationInfo(id, Component.literal(id), PackSource.DEFAULT, Optional.empty()), path);
    }

    private static void write(Path root, String file, String json) throws IOException {
        Path directory = root.resolve("data/test/rarity_overrides");
        Files.createDirectories(directory);
        Files.writeString(directory.resolve(file + ".json"), json);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

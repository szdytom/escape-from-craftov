package dev.craftov;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedEntry;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.item.ItemStack;

record NpcValueLoot(Map<Tier, Map<RaidDestination, WeightedRandomList<WeightedEntry.Wrapper<Entry>>>> pools,
                    Map<Tier, Map<RaidDestination, WeightedRandomList<WeightedEntry.Wrapper<Entry>>>> potPools,
                    Quality quality, boolean npcEnabled) {
    enum Tier { MISC, SUPPLIES, QUALITY, RARE, JACKPOT }
    enum Profile { LOOKOUT, PATROL, WARDEN, MARKSMAN, MERCENARY, FURNACE_WARDEN, BOMBER }

    private static final Tier[] TIERS = Tier.values();

    record Quality(Map<RaidDestination, List<Double>> regionBases, Map<Profile, Double> npcFactors,
                   double npcWidth, double mercenaryCenter, double potWidth,
                   double plainPotFactor, double decoratedPotFactor) {
        static Quality load(JsonObject json) {
            var bases = new EnumMap<RaidDestination, List<Double>>(RaidDestination.class);
            for (var destination : RaidDestination.values()) {
                var values = json.getAsJsonObject("region_bases").getAsJsonArray(destination.name());
                if (values == null || values.size() != 3) {
                    throw new IllegalArgumentException("Expected three value loot region bases for " + destination);
                }
                var regions = new ArrayList<Double>();
                for (var value : values) {
                    double base = value.getAsDouble();
                    if (!Double.isFinite(base)) throw new IllegalArgumentException("Invalid value loot region base: " + value);
                    regions.add(base);
                }
                bases.put(destination, List.copyOf(regions));
            }
            var factors = new EnumMap<Profile, Double>(Profile.class);
            for (var profile : Profile.values()) {
                if (profile != Profile.MERCENARY) {
                    factors.put(profile, positive(json.getAsJsonObject("npc_factors"), profile.name()));
                }
            }
            double mercenaryCenter = json.get("mercenary_center").getAsDouble();
            if (!Double.isFinite(mercenaryCenter)) throw new IllegalArgumentException("Invalid mercenary loot center");
            return new Quality(Map.copyOf(bases), Map.copyOf(factors), positive(json, "npc_width"), mercenaryCenter,
                    positive(json, "pot_width"), positive(json, "plain_pot_factor"), positive(json, "decorated_pot_factor"));
        }

        private static double positive(JsonObject json, String key) {
            double value = json.get(key).getAsDouble();
            if (!Double.isFinite(value) || value <= 0) throw new IllegalArgumentException("Invalid value loot " + key);
            return value;
        }

        double npcCenter(Profile profile, RaidDestination destination, int region) {
            return profile == Profile.MERCENARY ? mercenaryCenter
                    : regionBases.get(destination).get(region) * npcFactors.get(profile);
        }

        double potCenter(RaidDestination destination, int region, boolean decorated) {
            return regionBases.get(destination).get(region) * (decorated ? decoratedPotFactor : plainPotFactor);
        }
    }

    record Entry(RaidConfig.Stack stack, int max, boolean npcOnly) {
        ItemStack roll(RandomSource random) {
            return stack.create().copyWithCount(random.nextIntBetweenInclusive(stack.count(), max));
        }
    }

    static NpcValueLoot load(JsonObject json, boolean npcEnabled) throws IOException {
        var pools = new EnumMap<Tier, Map<RaidDestination, WeightedRandomList<WeightedEntry.Wrapper<Entry>>>>(Tier.class);
        var potPools = new EnumMap<Tier, Map<RaidDestination, WeightedRandomList<WeightedEntry.Wrapper<Entry>>>>(Tier.class);
        for (var tier : TIERS) {
            var entries = new EnumMap<RaidDestination, List<WeightedEntry.Wrapper<Entry>>>(RaidDestination.class);
            for (var destination : RaidDestination.values()) entries.put(destination, new ArrayList<>());
            for (var value : json.getAsJsonObject("pools").getAsJsonArray(tier.name().toLowerCase(Locale.ROOT))) {
                var entry = value.getAsJsonObject();
                var stack = RaidConfig.stack(entry);
                if (stack.kind() == RaidConfig.Kind.ITEM && stack.id().equals(RaidConfig.CHEST)) {
                    stack = new RaidConfig.Stack(RaidConfig.Kind.ITEM, StorageDisk.SMALL, 1);
                }
                int max = entry.has("max") ? entry.get("max").getAsInt() : stack.count();
                int weight = entry.has("weight") ? entry.get("weight").getAsInt() : 1;
                boolean npcOnly = entry.has("npc_only") && entry.get("npc_only").getAsBoolean();
                if (stack.kind() == RaidConfig.Kind.AMMO || stack.kind() == RaidConfig.Kind.GUN
                        || max < stack.count() || max > 64 || weight <= 0
                        || stack.kind() == RaidConfig.Kind.ATTACHMENT && max != 1) {
                    throw new IllegalArgumentException("Invalid NPC value loot: " + entry);
                }
                var reward = WeightedEntry.wrap(new Entry(stack, max, npcOnly), weight);
                for (var destination : destinations(entry)) entries.get(destination).add(reward);
            }
            var tierPools = new EnumMap<RaidDestination, WeightedRandomList<WeightedEntry.Wrapper<Entry>>>(RaidDestination.class);
            var tierPotPools = new EnumMap<RaidDestination, WeightedRandomList<WeightedEntry.Wrapper<Entry>>>(RaidDestination.class);
            entries.forEach((destination, rewards) -> {
                var potRewards = rewards.stream().filter(reward -> !reward.data().npcOnly()).toList();
                if (potRewards.isEmpty()) {
                    throw new IllegalArgumentException("Empty shared value loot tier: " + tier + " for " + destination);
                }
                tierPools.put(destination, WeightedRandomList.create(rewards));
                tierPotPools.put(destination, WeightedRandomList.create(potRewards));
            });
            pools.put(tier, Map.copyOf(tierPools));
            potPools.put(tier, Map.copyOf(tierPotPools));
        }
        var settings = json.getAsJsonObject("quality");
        if (settings == null) {
            // Standalone gameplay packs may still supply the old pool data without quality settings.
            try (var input = NpcValueLoot.class.getResourceAsStream("/data/craftov/craftov/npc_value_loot.json")) {
                if (input == null) throw new IOException("Missing bundled NPC value loot");
                settings = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonObject("quality");
            }
        }
        return new NpcValueLoot(Map.copyOf(pools), Map.copyOf(potPools), Quality.load(settings), npcEnabled);
    }

    private static EnumSet<RaidDestination> destinations(JsonObject entry) {
        var names = entry.getAsJsonArray("destinations");
        if (names == null) return EnumSet.allOf(RaidDestination.class);
        if (names.isEmpty()) throw new IllegalArgumentException("Empty NPC value loot destinations: " + entry);
        var destinations = EnumSet.noneOf(RaidDestination.class);
        for (var name : names) destinations.add(RaidDestination.valueOf(name.getAsString()));
        return destinations;
    }

    ItemStack roll(Profile profile, RaidDestination destination, int region, RandomSource random) {
        if (!npcEnabled) return ItemStack.EMPTY;
        var tier = rollTier(quality.npcCenter(profile, destination, region), quality.npcWidth(), random);
        return pools.get(tier).get(destination).getRandom(random).orElseThrow().data().roll(random);
    }

    ItemStack rollPot(RaidDestination destination, int region, boolean decorated, RandomSource random) {
        var tier = rollTier(quality.potCenter(destination, region, decorated), quality.potWidth(), random);
        return potPools.get(tier).get(destination).getRandom(random).orElseThrow().data().roll(random);
    }

    static Tier rollTier(double center, double width, RandomSource random) {
        int nearest = (int) Math.round(Math.clamp(center, 1.0, TIERS.length));
        var cumulative = new double[TIERS.length];
        double total = 0;
        for (int i = 0; i < TIERS.length; i++) {
            int point = i + 1;
            // Normalize relative to the closest tier so at least one weight stays representable.
            double excess = point == nearest ? 0 : (point - nearest) * ((point - center) + (nearest - center));
            total += Math.exp(-0.5 * (excess / width / width));
            cumulative[i] = total;
        }
        double roll = random.nextDouble() * total;
        for (int i = 0; i < cumulative.length - 1; i++) {
            if (roll < cumulative[i]) return TIERS[i];
        }
        return TIERS[TIERS.length - 1];
    }

    static Profile profile(RaidEncounters.Duty duty, RaidConfig.Threat threat, RaidConfig.Weapon weapon) {
        return switch (duty) {
            case SNOW_COMMANDER -> Profile.LOOKOUT;
            case MERCENARY -> Profile.MERCENARY;
            case FURNACE_WARDEN -> Profile.FURNACE_WARDEN;
            case BOMBER -> Profile.BOMBER;
            default -> {
                if (weapon != null && weapon.style() == RaidConfig.WeaponStyle.SUPPORT) yield Profile.MARKSMAN;
                yield switch (threat) {
                    case LOOKOUT -> Profile.LOOKOUT;
                    case PATROL -> Profile.PATROL;
                    case WARDEN -> Profile.WARDEN;
                    case MARKSMAN -> Profile.MARKSMAN;
                };
            }
        };
    }
}

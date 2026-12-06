package dev.craftov;

import com.google.gson.JsonObject;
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
                    Map<Profile, WeightedRandomList<WeightedEntry.Wrapper<Tier>>> profiles) {
    enum Tier { MISC, SUPPLIES, QUALITY, RARE, JACKPOT }
    enum Profile { LOOKOUT, PATROL, WARDEN, MARKSMAN, MERCENARY, FURNACE_WARDEN, BOMBER }

    record Entry(RaidConfig.Stack stack, int max, boolean npcOnly) {
        ItemStack roll(RandomSource random) {
            return stack.create().copyWithCount(random.nextIntBetweenInclusive(stack.count(), max));
        }
    }

    static NpcValueLoot load(JsonObject json) {
        if (json == null) return new NpcValueLoot(Map.of(), Map.of(), Map.of());
        var pools = new EnumMap<Tier, Map<RaidDestination, WeightedRandomList<WeightedEntry.Wrapper<Entry>>>>(Tier.class);
        var potPools = new EnumMap<Tier, Map<RaidDestination, WeightedRandomList<WeightedEntry.Wrapper<Entry>>>>(Tier.class);
        for (var tier : Tier.values()) {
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
        var profiles = new EnumMap<Profile, WeightedRandomList<WeightedEntry.Wrapper<Tier>>>(Profile.class);
        for (var profile : Profile.values()) {
            var weights = json.getAsJsonObject("profiles").getAsJsonArray(profile.name());
            if (weights.size() != Tier.values().length) {
                throw new IllegalArgumentException("Invalid NPC value loot weights for " + profile);
            }
            var tiers = new ArrayList<WeightedEntry.Wrapper<Tier>>();
            for (var tier : Tier.values()) {
                int weight = weights.get(tier.ordinal()).getAsInt();
                if (weight <= 0) throw new IllegalArgumentException("Invalid NPC value loot weight for " + profile + ": " + tier);
                tiers.add(WeightedEntry.wrap(tier, weight));
            }
            profiles.put(profile, WeightedRandomList.create(tiers));
        }
        return new NpcValueLoot(Map.copyOf(pools), Map.copyOf(potPools), Map.copyOf(profiles));
    }

    private static EnumSet<RaidDestination> destinations(JsonObject entry) {
        var names = entry.getAsJsonArray("destinations");
        if (names == null) return EnumSet.allOf(RaidDestination.class);
        if (names.isEmpty()) throw new IllegalArgumentException("Empty NPC value loot destinations: " + entry);
        var destinations = EnumSet.noneOf(RaidDestination.class);
        for (var name : names) destinations.add(RaidDestination.valueOf(name.getAsString()));
        return destinations;
    }

    ItemStack roll(Profile profile, RaidDestination destination, RandomSource random) {
        var tiers = profiles.get(profile);
        if (tiers == null) return ItemStack.EMPTY;
        var tier = tiers.getRandom(random).orElseThrow().data();
        return pools.get(tier).get(destination).getRandom(random).orElseThrow().data().roll(random);
    }

    ItemStack rollPot(Tier tier, RaidDestination destination, RandomSource random) {
        return potPools.get(tier).get(destination).getRandom(random).orElseThrow().data().roll(random);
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

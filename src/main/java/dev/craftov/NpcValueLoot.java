package dev.craftov;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedEntry;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.item.ItemStack;

record NpcValueLoot(Map<Tier, WeightedRandomList<WeightedEntry.Wrapper<Entry>>> pools,
                    Map<Profile, WeightedRandomList<WeightedEntry.Wrapper<Tier>>> profiles) {
    enum Tier { MISC, SUPPLIES, QUALITY, RARE, JACKPOT }
    enum Profile { LOOKOUT, PATROL, WARDEN, MARKSMAN, MERCENARY, FURNACE_WARDEN, BOMBER }

    record Entry(RaidConfig.Stack stack, int max) {
        ItemStack roll(RandomSource random) {
            return stack.create().copyWithCount(random.nextIntBetweenInclusive(stack.count(), max));
        }
    }

    static NpcValueLoot load(JsonObject json) {
        if (json == null) return new NpcValueLoot(Map.of(), Map.of());
        var pools = new EnumMap<Tier, WeightedRandomList<WeightedEntry.Wrapper<Entry>>>(Tier.class);
        for (var tier : Tier.values()) {
            var entries = new ArrayList<WeightedEntry.Wrapper<Entry>>();
            for (var value : json.getAsJsonObject("pools").getAsJsonArray(tier.name().toLowerCase(Locale.ROOT))) {
                var entry = value.getAsJsonObject();
                var stack = RaidConfig.stack(entry);
                int max = entry.has("max") ? entry.get("max").getAsInt() : stack.count();
                int weight = entry.has("weight") ? entry.get("weight").getAsInt() : 1;
                if (stack.kind() == RaidConfig.Kind.AMMO || stack.kind() == RaidConfig.Kind.GUN
                        || max < stack.count() || max > 64 || weight <= 0
                        || stack.kind() == RaidConfig.Kind.ATTACHMENT && max != 1) {
                    throw new IllegalArgumentException("Invalid NPC value loot: " + entry);
                }
                entries.add(WeightedEntry.wrap(new Entry(stack, max), weight));
            }
            if (entries.isEmpty()) throw new IllegalArgumentException("Empty NPC value loot tier: " + tier);
            pools.put(tier, WeightedRandomList.create(entries));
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
        return new NpcValueLoot(Map.copyOf(pools), Map.copyOf(profiles));
    }

    ItemStack roll(Profile profile, RandomSource random) {
        var tiers = profiles.get(profile);
        if (tiers == null) return ItemStack.EMPTY;
        var tier = tiers.getRandom(random).orElseThrow().data();
        return pools.get(tier).getRandom(random).orElseThrow().data().roll(random);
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

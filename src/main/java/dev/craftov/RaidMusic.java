package dev.craftov;

import dev.searchablecrates.LootCrate;
import dev.searchablecrates.SearchableCrates;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class RaidMusic {
    private static final List<Integer> CORE_REGIONS = List.of(1, 1, 1);
    private static final List<Integer> DISC_REGIONS = List.of(25, 35, 40);
    private static final Set<Item> C418 = Set.of(
            Items.MUSIC_DISC_13, Items.MUSIC_DISC_CAT, Items.MUSIC_DISC_BLOCKS, Items.MUSIC_DISC_CHIRP,
            Items.MUSIC_DISC_FAR, Items.MUSIC_DISC_MALL, Items.MUSIC_DISC_MELLOHI, Items.MUSIC_DISC_STAL,
            Items.MUSIC_DISC_STRAD, Items.MUSIC_DISC_WARD, Items.MUSIC_DISC_11, Items.MUSIC_DISC_WAIT);
    private static final Map<RaidDestination, List<Disc>> BOX_DISCS = Map.of(
            RaidDestination.YARD, List.of(new Disc(Items.MUSIC_DISC_CAT, 60),
                    new Disc(Items.MUSIC_DISC_BLOCKS, 30), new Disc(Items.MUSIC_DISC_WAIT, 10)),
            RaidDestination.CINDER, List.of(new Disc(Items.MUSIC_DISC_STAL, 45),
                    new Disc(Items.MUSIC_DISC_WARD, 25), new Disc(Items.MUSIC_DISC_OTHERSIDE, 20),
                    new Disc(Items.MUSIC_DISC_PIGSTEP, 10)),
            RaidDestination.SNOW, List.of(new Disc(Items.MUSIC_DISC_FAR, 60),
                    new Disc(Items.MUSIC_DISC_PRECIPICE, 30), new Disc(Items.MUSIC_DISC_CREATOR, 10)));

    private record Disc(Item item, int weight) {}

    private RaidMusic() {}

    static void stock(ServerLevel level, RaidDestination destination, RaidLayout.Layout layout, long seed,
                      Collection<BlockPos> positions) {
        var random = new Random(seed ^ 0x4f4da037fe6d2135L);
        boolean heavyCore = rollsHeavyCore(random.nextInt(100));
        int discs = discCount(random.nextInt(100));
        if (!heavyCore && discs == 0) return;

        var coreCrates = regionalCrates();
        var discCrates = regionalCrates();
        // Both the ordered module lists and Snowfield's coordinate set use the same stable order.
        for (var pos : positions.stream().distinct().sorted(Comparator.comparingLong(BlockPos::asLong)).toList()) {
            if (!(level.getBlockEntity(pos) instanceof LootCrate crate) || !crate.hasRoomForLoot()) continue;
            var state = crate.getBlockState();
            if (state.is(SearchableCrates.LOOT_BARREL.get())) continue;
            int region = RaidLayout.region(destination, layout, pos.getX(), pos.getZ());
            coreCrates.get(region).add(crate);
            if (state.is(SearchableCrates.ARCHIVE_CRATE.get()) || state.is(SearchableCrates.LOOT_CRATE.get())
                    || state.is(SearchableCrates.MATERIAL_CRATE.get())) {
                discCrates.get(region).add(crate);
            }
        }

        if (heavyCore) {
            var crate = choose(coreCrates, CORE_REGIONS, random);
            if (crate != null) {
                crate.appendLoot(new ItemStack(Craftov.HEAVY_CORE.get()));
                if (!crate.hasRoomForLoot()) discCrates.forEach(region -> region.remove(crate));
            }
        }
        for (int count = 0; count < discs; count++) {
            var crate = choose(discCrates, DISC_REGIONS, random);
            if (crate == null) break;
            crate.appendLoot(new ItemStack(disc(destination, random.nextInt(100))));
        }
    }

    private static List<List<LootCrate>> regionalCrates() {
        return List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    }

    private static LootCrate choose(List<List<LootCrate>> crates, List<Integer> weights, Random random) {
        int total = 0;
        for (int i = 0; i < crates.size(); i++) {
            if (!crates.get(i).isEmpty()) total += weights.get(i);
        }
        if (total == 0) return null;
        int roll = random.nextInt(total);
        for (int i = 0; i < crates.size(); i++) {
            var region = crates.get(i);
            if (region.isEmpty()) continue;
            roll -= weights.get(i);
            if (roll < 0) return region.remove(random.nextInt(region.size()));
        }
        throw new IllegalStateException("Could not choose a region for music loot");
    }

    static boolean rollsHeavyCore(int roll) {
        return roll < 15;
    }

    static int discCount(int roll) {
        if (roll < 30) return 0;
        return roll < 85 ? 1 : 2;
    }

    static Item disc(RaidDestination destination, int roll) {
        for (var disc : BOX_DISCS.get(destination)) {
            roll -= disc.weight();
            if (roll < 0) return disc.item();
        }
        throw new IllegalArgumentException("Invalid music disc roll");
    }

    static boolean isC418(Item item) {
        return C418.contains(item);
    }

    static void addSourceTooltip(ItemStack stack, List<Component> tooltip) {
        if (!stack.has(DataComponents.JUKEBOX_PLAYABLE)) return;
        var item = stack.getItem();
        for (var destination : RaidDestination.values()) {
            if (BOX_DISCS.get(destination).stream().anyMatch(disc -> disc.item() == item)) {
                tooltip.add(Component.translatable("tooltip.craftov.disc_crate_source", destination.title())
                        .withStyle(ChatFormatting.GRAY));
                break;
            }
        }
        if (isC418(item)) {
            tooltip.add(Component.translatable("tooltip.craftov.disc_shared_source")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}

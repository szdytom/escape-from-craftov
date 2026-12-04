package dev.craftov;

import dev.searchablecrates.LootCrate;
import dev.searchablecrates.SearchableCrates;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.loot.LootTable;

final class YardArchives {
    private static final ResourceKey<LootTable> TABLE = ResourceKey.create(Registries.LOOT_TABLE, Craftov.id("yard/archive_crate"));

    record Candidate(BlockPos pos, RaidLayout.Role role, Rotation rotation) {}
    enum Disk { NONE, SMALL, LARGE, NATIVE }
    record Placement(Candidate candidate, Disk disk) {}

    static List<Placement> roll(List<Candidate> candidates, Random random) {
        var countByRole = new EnumMap<RaidLayout.Role, Integer>(RaidLayout.Role.class);
        for (var candidate : candidates) countByRole.merge(candidate.role(), 1, Integer::sum);
        int candidatesPerLayer = countByRole.getOrDefault(RaidLayout.Role.SERVICE, 0);
        if (countByRole.size() != 3 || candidatesPerLayer * 3 != candidates.size()
                || candidatesPerLayer < 7 || countByRole.values().stream().anyMatch(count -> count != candidatesPerLayer)) {
            throw new IllegalStateException("Archives require equal candidate counts across the three Cargo Yard layers");
        }
        var shuffled = new ArrayList<>(candidates);
        Collections.shuffle(shuffled, random);
        int count = random.nextInt(15, 21);
        var result = new ArrayList<Placement>(count);
        var epicEligible = new ArrayList<Integer>();
        for (var candidate : shuffled.subList(0, count)) {
            Disk disk = rollSlotDisk(candidate.role(), random.nextInt(350));
            if (disk == Disk.NONE && candidate.role() != RaidLayout.Role.SERVICE) epicEligible.add(result.size());
            result.add(new Placement(candidate, disk));
        }
        if (random.nextInt(100) < 8 && !epicEligible.isEmpty()) {
            int slot = epicEligible.get(random.nextInt(epicEligible.size()));
            result.set(slot, new Placement(result.get(slot).candidate(), Disk.NATIVE));
        }
        return List.copyOf(result);
    }

    static Disk rollSlotDisk(RaidLayout.Role role, int roll) {
        return switch (role) {
            case SERVICE -> roll < 48 ? Disk.SMALL : roll < 54 ? Disk.LARGE : Disk.NONE;
            case FREIGHT -> roll < 72 ? Disk.SMALL : roll < 96 ? Disk.LARGE : Disk.NONE;
            case BONDED -> roll < 30 ? Disk.SMALL : roll < 75 ? Disk.LARGE : Disk.NONE;
            default -> throw new IllegalArgumentException("Invalid archives layer " + role);
        };
    }

    static void place(ServerLevel level, List<Candidate> candidates, long seed) {
        var random = new Random(seed ^ 0x4152434849564553L);
        for (var placement : roll(candidates, random)) {
            var candidate = placement.candidate();
            var pos = candidate.pos();
            if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above()) || level.isEmptyBlock(pos.below())) {
                throw new IllegalStateException("Obstructed Cargo Yard archives position at " + pos);
            }
            var state = SearchableCrates.ARCHIVE_CRATE.get().defaultBlockState().rotate(candidate.rotation());
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            if (!(level.getBlockEntity(pos) instanceof LootCrate crate)) {
                throw new IllegalStateException("Missing archives crate at " + pos);
            }
            var loot = new ArrayList<>(ArenaWorld.rollCrateLoot(level, TABLE, pos, random.nextLong()));
            switch (placement.disk()) {
                case SMALL -> loot.add(new ItemStack(Craftov.SMALL_STORAGE_DISK.get()));
                case LARGE -> loot.add(new ItemStack(Craftov.LARGE_STORAGE_DISK.get()));
                case NATIVE -> loot.add(new ItemStack(BuiltInRegistries.ITEM.get(StorageDisk.NATIVE)));
                case NONE -> { }
            }
            Collections.shuffle(loot, random);
            crate.setLoot(loot, null);
        }
    }
}

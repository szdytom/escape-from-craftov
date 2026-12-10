package dev.craftov;

import dev.searchablecrates.LootCrate;
import dev.searchablecrates.SearchableCrates;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

final class RaidArchives {
    private static final int CINDER_EXPECTED_CRATES = 15;
    private static final int SNOW_CRATES = 15;
    private static final ResourceKey<LootTable> YARD_TABLE = ResourceKey.create(Registries.LOOT_TABLE,
            Craftov.id("yard/archive_crate"));
    private static final ResourceKey<LootTable> CINDER_TABLE = ResourceKey.create(Registries.LOOT_TABLE,
            Craftov.id("cinder/archive_crate"));
    private static final ResourceKey<LootTable> SNOW_TABLE = ResourceKey.create(Registries.LOOT_TABLE,
            Craftov.id("snow/archive_crate"));

    record Candidate(BlockPos pos, RaidLayout.Role role, Rotation rotation) {}
    enum Disk { NONE, SMALL, LARGE, NATIVE }
    record Placement(Candidate candidate, Disk disk) {}
    record RecipePlacement(int slot, Manufacturing.Recipe recipe) {}
    record CrateRoll(List<Placement> placements, int attachmentLimit) {
        CrateRoll(List<Placement> placements) {
            this(placements, 2);
        }
    }

    static List<Placement> rollYard(List<Candidate> candidates, Random random) {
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

    static List<Placement> rollCinder(List<Candidate> candidates, Random random) {
        if (candidates.isEmpty()) return List.of();
        double chance = (double) CINDER_EXPECTED_CRATES / candidates.size();
        var placements = new ArrayList<Placement>();
        for (var candidate : candidates) {
            if (random.nextDouble() < chance) placements.add(new Placement(candidate, Disk.NONE));
        }
        return List.copyOf(placements);
    }

    static CrateRoll rollCinder(List<Candidate> candidates, Random random, boolean needsArchive) {
        var placements = rollCinder(candidates, random);
        if (needsArchive && placements.isEmpty() && !candidates.isEmpty()) {
            var candidate = candidates.get(random.nextInt(candidates.size()));
            return new CrateRoll(List.of(new Placement(candidate, Disk.NONE)), 1);
        }
        return new CrateRoll(placements);
    }

    static List<Placement> rollSnow(List<Candidate> candidates, Random random) {
        var shuffled = new ArrayList<>(candidates);
        Collections.shuffle(shuffled, random);
        return shuffled.stream().limit(SNOW_CRATES).map(candidate -> new Placement(candidate, Disk.NONE)).toList();
    }

    static List<Placement> stockCinderDisks(List<Placement> placements, Random random) {
        if (placements.isEmpty()) return placements;
        int count = Math.min(random.nextInt(1, 4), placements.size());
        var disks = new ArrayList<Disk>(count);
        for (int i = 0; i < count; i++) disks.add(rollCinderDisk(random.nextInt(100)));

        var slots = new ArrayList<Integer>(placements.size());
        for (int i = 0; i < placements.size(); i++) slots.add(i);
        Collections.shuffle(slots, random);
        var stocked = new ArrayList<>(placements);
        for (int i = 0; i < count; i++) {
            int slot = slots.get(i);
            stocked.set(slot, new Placement(placements.get(slot).candidate(), disks.get(i)));
        }
        return List.copyOf(stocked);
    }

    static Disk rollCinderDisk(int roll) {
        return roll < 49 ? Disk.SMALL : roll < 99 ? Disk.LARGE : Disk.NATIVE;
    }

    static Disk rollSlotDisk(RaidLayout.Role role, int roll) {
        return switch (role) {
            case SERVICE -> roll < 48 ? Disk.SMALL : roll < 54 ? Disk.LARGE : Disk.NONE;
            case FREIGHT -> roll < 72 ? Disk.SMALL : roll < 96 ? Disk.LARGE : Disk.NONE;
            case BONDED -> roll < 30 ? Disk.SMALL : roll < 75 ? Disk.LARGE : Disk.NONE;
            default -> throw new IllegalArgumentException("Invalid archives layer " + role);
        };
    }

    static RecipePlacement rollRecipe(RaidDestination destination, int crateCount,
                                      List<Manufacturing.Recipe> recipes, Random random) {
        int chance = switch (destination) {
            case YARD -> 15;
            case CINDER -> 50;
            case SNOW -> 70;
        };
        if (crateCount == 0 || recipes.isEmpty() || random.nextInt(100) >= chance) return null;
        return pickRecipe(crateCount, recipes, random);
    }

    private static RecipePlacement pickRecipe(int crateCount, List<Manufacturing.Recipe> recipes, Random random) {
        if (crateCount == 0 || recipes.isEmpty()) return null;
        int slot = random.nextInt(crateCount);
        var recipe = recipes.get(recipes.size() == 1 ? 0 : random.nextInt(recipes.size()));
        return new RecipePlacement(slot, recipe);
    }

    static Map<Integer, List<Manufacturing.Recipe>> pickAttachmentRecipes(
            int crateCount, int limit, List<Manufacturing.Recipe> recipes, Random random) {
        int count = Math.min(limit, recipes.size());
        if (crateCount == 0 || count == 0) return Map.of();
        var remaining = new ArrayList<>(recipes);
        var byCrate = new HashMap<Integer, List<Manufacturing.Recipe>>();
        for (int i = 0; i < count; i++) {
            var placement = pickRecipe(crateCount, remaining, random);
            remaining.remove(placement.recipe());
            byCrate.computeIfAbsent(placement.slot(), slot -> new ArrayList<>()).add(placement.recipe());
        }
        return byCrate;
    }

    static List<BlockPos> place(ServerLevel level, RaidDestination destination, List<Candidate> candidates, long seed,
                                List<Manufacturing.Recipe> archiveRecipes) {
        var random = new Random(seed ^ 0x4152434849564553L);
        var recipeRandom = new Random(seed ^ 0x2614cbcc5a8d4a79L);
        var attachmentRandom = new Random(seed ^ 0x17be5847cf0b44b7L);
        var attachmentRecipes = archiveRecipes.stream()
                .filter(recipe -> recipe.source() == Manufacturing.Source.ATTACHMENT_ARCHIVES).toList();
        var roll = switch (destination) {
            case YARD -> new CrateRoll(rollYard(candidates, random));
            case CINDER -> rollCinder(candidates, random, !attachmentRecipes.isEmpty());
            case SNOW -> new CrateRoll(rollSnow(candidates, random));
        };
        var placements = destination == RaidDestination.CINDER
                ? stockCinderDisks(roll.placements(), new Random(seed ^ 0x6c1922c454ae69b9L))
                : roll.placements();
        var table = switch (destination) {
            case YARD -> YARD_TABLE;
            case CINDER -> CINDER_TABLE;
            case SNOW -> SNOW_TABLE;
        };
        var ordinaryRecipes = archiveRecipes.stream()
                .filter(recipe -> recipe.source() == Manufacturing.Source.ARCHIVES).toList();
        var recipe = rollRecipe(destination, placements.size(), ordinaryRecipes, recipeRandom);
        var attachments = pickAttachmentRecipes(placements.size(), roll.attachmentLimit(), attachmentRecipes, attachmentRandom);
        for (int index = 0; index < placements.size(); index++) {
            var placement = placements.get(index);
            var candidate = placement.candidate();
            var pos = candidate.pos();
            if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above()) || level.isEmptyBlock(pos.below())) {
                throw new IllegalStateException("Obstructed archives position at " + pos + " in " + destination);
            }
            if (destination != RaidDestination.YARD && !hasRoof(level, pos)) {
                throw new IllegalStateException("Uncovered archives position at " + pos + " in " + destination);
            }
            var state = SearchableCrates.ARCHIVE_CRATE.get().defaultBlockState().rotate(candidate.rotation());
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            if (!(level.getBlockEntity(pos) instanceof LootCrate crate)) {
                throw new IllegalStateException("Missing archives crate at " + pos);
            }
            var loot = new ArrayList<>(ArenaWorld.rollCrateLoot(level, table, pos, random.nextLong()));
            switch (placement.disk()) {
                case SMALL -> loot.add(new ItemStack(Craftov.SMALL_STORAGE_DISK.get()));
                case LARGE -> loot.add(new ItemStack(Craftov.LARGE_STORAGE_DISK.get()));
                case NATIVE -> loot.add(new ItemStack(BuiltInRegistries.ITEM.get(StorageDisk.NATIVE)));
                case NONE -> { }
            }
            Collections.shuffle(loot, random);
            boolean ordinaryBook = recipe != null && index == recipe.slot();
            var attachmentBooks = attachments.getOrDefault(index, List.of());
            int bookCount = (ordinaryBook ? 1 : 0) + attachmentBooks.size();
            int ordinaryLootLimit = LootCrate.CAPACITY - bookCount;
            if (bookCount > 0 && loot.size() > ordinaryLootLimit) {
                loot.subList(ordinaryLootLimit, loot.size()).clear();
            }
            if (ordinaryBook) loot.add(recipeRandom.nextInt(loot.size() + 1), recipe.recipe().book());
            for (var attachment : attachmentBooks) {
                loot.add(attachmentRandom.nextInt(loot.size() + 1), attachment.book());
            }
            crate.setLoot(loot, null);
        }
        return placements.stream().map(placement -> placement.candidate().pos()).toList();
    }

    static boolean hasRoof(ServerLevel level, BlockPos pos) {
        // Arena terrain can be painted before the skylight column reflects the bridge roof.
        for (int height = 2; height <= 10; height++) {
            if (level.getBlockState(pos.above(height)).blocksMotion()) return true;
        }
        return false;
    }
}

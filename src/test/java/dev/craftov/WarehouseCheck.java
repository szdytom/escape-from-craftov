package dev.craftov;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.grid.view.ItemGridResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.fml.loading.LoadingModList;

public final class WarehouseCheck {
    private static final List<RaidLayout.Role> LAYERS = List.of(
            RaidLayout.Role.SERVICE, RaidLayout.Role.FREIGHT, RaidLayout.Role.BONDED);

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        diskCapacity();
        catalog();
        migrationPacking();
        archiveBalance();
        cinderArchiveBalance();
        cinderArchiveDisks();
        snowArchiveBalance();
        archiveRecipeRolls();
        attachmentArchiveRecipes();
        System.out.println("Validated the warehouse catalog, slot accounting, migration capacity, archive layouts and recipe rolls.");
    }

    private static void catalog() {
        var bread = new ItemStack(Items.BREAD);
        var iron = new ItemStack(Items.IRON_HELMET);
        var leather = new ItemStack(Items.LEATHER_HELMET);
        check(WarehouseCatalog.category(bread) == WarehouseCatalog.Category.FOOD, "Food tab");
        check(WarehouseCatalog.category(new ItemStack(Items.POTION)) == WarehouseCatalog.Category.MEDICINE, "Medicine tab");
        check(WarehouseCatalog.category(new ItemStack(Items.SPLASH_POTION)) == WarehouseCatalog.Category.MEDICINE,
                "Splash potions are medicine");
        check(WarehouseCatalog.category(new ItemStack(Items.TIPPED_ARROW)) == WarehouseCatalog.Category.AMMO,
                "A tipped arrow is ammunition");
        check(WarehouseCatalog.category(iron) == WarehouseCatalog.Category.ARMOR, "Armor tab");
        check(WarehouseCatalog.Category.AMMO.orders().getFirst() == WarehouseCatalog.Order.USABLE,
                "Ammo defaults to usable sorting");
        check(WarehouseCatalog.Category.ORNAMENTS.orders().equals(List.of(WarehouseCatalog.Order.KIND,
                WarehouseCatalog.Order.TIER, WarehouseCatalog.Order.QUANTITY)), "Ornaments use their own sort modes");

        iron.setDamageValue(iron.getMaxDamage() / 2);
        leather.setDamageValue(leather.getMaxDamage() / 4);
        var ironEntry = gridEntry(iron, "Iron Helmet");
        var leatherEntry = gridEntry(leather, "Leather Cap");
        var breadEntry = gridEntry(bread, "Bread");
        for (boolean descending : List.of(false, true)) {
            var comparator = WarehouseCatalog.comparator(WarehouseCatalog.Order.DURABILITY, descending, null, null,
                    new WarehouseCatalog.UsableAmmo(Set.of(), Set.of()));
            check((comparator.compare(leatherEntry, ironEntry) < 0) == descending, "Sort by remaining durability fraction");
            check(comparator.compare(ironEntry, breadEntry) < 0, "Missing durability sorts last in both directions");
        }
    }

    private static ItemGridResource gridEntry(ItemStack stack, String name) {
        return new ItemGridResource(ItemResource.ofItemStack(stack), stack, name, name, attribute -> Set.of());
    }

    private static void diskCapacity() {
        var disk = StackDiskStorage.TYPE.create(27L, () -> {});
        var paper = new ItemResource(Items.PAPER);
        var ink = new ItemResource(Items.INK_SAC);
        long paperCapacity = 27 * 64;
        check(disk.insert(paper, paperCapacity - 1, Action.EXECUTE, Actor.EMPTY) == paperCapacity - 1, "Fill all 27 slots");
        check(disk.getStored() == 27, "Partial stacks count as one slot");
        check(disk.insert(ink, 1, Action.SIMULATE, Actor.EMPTY) == 0, "Full disk rejects a new item");
        check(disk.insert(paper, 64, Action.SIMULATE, Actor.EMPTY) == 1, "Full disk can top off an existing stack");
        check(disk.getAll().iterator().next().amount() == paperCapacity - 1, "Simulation leaves items untouched");
        check(disk.insert(paper, 64, Action.EXECUTE, Actor.EMPTY) == 1, "Top off a partial stack");
        check(disk.extract(paper, 64, Action.EXECUTE, Actor.EMPTY) == 64 && disk.getStored() == 26, "Free a slot");
        check(disk.insert(ink, 2, Action.EXECUTE, Actor.EMPTY) == 2 && disk.getStored() == 27, "Reuse freed slot");
    }

    private static void migrationPacking() {
        check(WarehouseMigration.diskCount(0, 0, true) == 2, "New warehouses start with two disks");
        check(WarehouseMigration.diskCount(0, 0, false) == 0, "An upgraded warehouse with no chests gains no disks");
        check(WarehouseMigration.diskCount(2, 0, false) == 1, "An empty double chest still counts as one disk");
        check(WarehouseMigration.diskCount(3, 1, false) == 2, "Odd chest counts round up regardless of contents");
        check(WarehouseMigration.diskCount(1, 0, true) == 1, "A pre-terminal save converts its existing chest count");
        check(WarehouseMigration.diskCount(2, 55, true) == 2, "Additional legacy items get sufficient disk space");
        var sword = new ItemStack(Items.IRON_SWORD);
        var undamaged = ItemResource.ofItemStack(sword);
        sword.set(DataComponents.DAMAGE, 3);
        var damaged = ItemResource.ofItemStack(sword);
        var paper = new ItemResource(Items.PAPER);
        var groups = new LinkedHashMap<ItemResource, Long>();
        groups.put(paper, 54L * 64 + 3);
        groups.put(undamaged, 54L);
        groups.put(damaged, 1L);
        check(WarehouseMigration.countSlots(groups) == 110, "Actual stack limits determine migration capacity");
        var disks = WarehouseMigration.split(groups, 3);
        check(disks.get(0).size() == 1 && disks.get(0).getFirst().amount() == 54L * 64, "First disk holds 54 full stacks");
        check(disks.get(1).size() == 2 && disks.get(1).getFirst().amount() == 3
                && disks.get(1).getLast().amount() == 53, "Partial stack and nonstackable items split at the capacity");
        check(disks.get(2).size() == 2 && disks.get(2).getLast().resource().equals(damaged), "Keep exact item components");
    }

    private static void archiveBalance() {
        var candidates = new ArrayList<RaidArchives.Candidate>(30);
        var capacities = List.of(27, 54, 54);
        for (int index = 0; index < LAYERS.size(); index++) {
            var layer = LAYERS.get(index);
            int total = 0;
            for (int roll = 0; roll < 350; roll++) total += slotCapacity(RaidArchives.rollSlotDisk(layer, roll));
            check(total == capacities.get(index) * 60, "Layer slot expectation " + layer);
            for (int point = 0; point < 10; point++) {
                candidates.add(new RaidArchives.Candidate(new BlockPos(index, 0, point), layer, Rotation.NONE));
            }
        }
        var totals = new HashSet<Integer>();
        var allocations = new HashSet<Integer>();
        int epics = 0;
        for (int seed = 0; seed < 10_000; seed++) {
            var placements = RaidArchives.rollYard(candidates, new Random(seed));
            check(placements.size() >= 15 && placements.size() <= 20, "Archives count limit");
            totals.add(placements.size());
            check(placements.stream().map(RaidArchives.Placement::candidate).distinct().count() == placements.size(),
                    "Archive positions must be unique");
            var byLayer = new EnumMap<RaidLayout.Role, Integer>(RaidLayout.Role.class);
            int epicCount = 0;
            for (var placement : placements) {
                byLayer.merge(placement.candidate().role(), 1, Integer::sum);
                if (placement.disk() == RaidArchives.Disk.NATIVE) {
                    check(placement.candidate().role() != RaidLayout.Role.SERVICE, "No 1K disk in the outskirts");
                    epicCount++;
                }
            }
            check(epicCount <= 1, "Whole map 1K cap");
            epics += epicCount;
            allocations.add(byLayer.getOrDefault(RaidLayout.Role.SERVICE, 0));
        }
        check(totals.size() == 6 && allocations.size() > 6, "Total and layer allocation both vary");
        check(epics >= 700 && epics <= 900, "Whole map 1K rate");
    }

    private static void cinderArchiveBalance() {
        var candidates = new ArrayList<RaidArchives.Candidate>();
        for (int index = 0; index < 42; index++) {
            candidates.add(new RaidArchives.Candidate(new BlockPos(index, 0, 0), RaidLayout.Role.SERVICE, Rotation.NONE));
        }
        var random = new Random(172);
        var totals = new HashSet<Integer>();
        int sum = 0;
        for (int raid = 0; raid < 10_000; raid++) {
            var placements = RaidArchives.rollCinder(candidates, random);
            check(placements.stream().map(RaidArchives.Placement::candidate).distinct().count() == placements.size(),
                    "At most one Cinder archive per candidate");
            totals.add(placements.size());
            sum += placements.size();
        }
        check(Math.abs(sum - 150_000) < 1_000, "Cinder raids average 15 archives");
        check(totals.size() >= 20, "Cinder archive count varies across raids");
    }

    private static void cinderArchiveDisks() {
        var sizes = new EnumMap<RaidArchives.Disk, Integer>(RaidArchives.Disk.class);
        for (int roll = 0; roll < 100; roll++) sizes.merge(RaidArchives.rollCinderDisk(roll), 1, Integer::sum);
        check(sizes.equals(Map.of(RaidArchives.Disk.SMALL, 49, RaidArchives.Disk.LARGE, 50, RaidArchives.Disk.NATIVE, 1)),
                "Cinder disks use the 49/50/1 size split");

        var slots = new ArrayList<RaidArchives.Placement>();
        for (int index = 0; index < 15; index++) {
            var candidate = new RaidArchives.Candidate(new BlockPos(index, 0, 0), RaidLayout.Role.SERVICE, Rotation.NONE);
            slots.add(new RaidArchives.Placement(candidate, RaidArchives.Disk.NONE));
        }
        var random = new Random(460522);
        int[] totals = new int[4];
        for (int raid = 0; raid < 3_000; raid++) {
            var stocked = RaidArchives.stockCinderDisks(slots, random);
            int count = 0;
            for (int i = 0; i < slots.size(); i++) {
                check(stocked.get(i).candidate().equals(slots.get(i).candidate()), "Disk placement preserves the archive order");
                if (stocked.get(i).disk() != RaidArchives.Disk.NONE) count++;
            }
            check(count >= 1 && count <= 3, "Cinder stocks 1–3 distinct archive crates");
            totals[count]++;
        }
        for (int count = 1; count <= 3; count++) {
            check(Math.abs(totals[count] - 1_000) < 100, "Cinder disk quantities are equally likely");
        }
        check(RaidArchives.stockCinderDisks(slots.subList(0, 1), random).getFirst().disk() != RaidArchives.Disk.NONE,
                "Cinder can stock a lone archive without duplicating its disk");
    }

    private static void snowArchiveBalance() {
        var candidates = new ArrayList<RaidArchives.Candidate>();
        for (int index = 0; index < 24; index++) {
            candidates.add(new RaidArchives.Candidate(new BlockPos(index, 0, 0), RaidLayout.Role.SERVICE, Rotation.NONE));
        }
        var first = RaidArchives.rollSnow(candidates, new Random(42));
        check(first.size() == 15 && first.stream().map(RaidArchives.Placement::candidate).distinct().count() == 15,
                "Snow stocks 15 distinct archives per raid");
        check(!new HashSet<>(first).equals(new HashSet<>(RaidArchives.rollSnow(candidates, new Random(43)))),
                "Snow archive positions vary by raid seed");
    }

    private static void archiveRecipeRolls() {
        var basic = recipe("potion_swiftness", Manufacturing.Source.ALLOTMENTS, null);
        var iron = recipe("iron_ammo_box", Manufacturing.Source.ARCHIVES, null);
        var extended = recipe("potion_long_swiftness", Manufacturing.Source.ARCHIVES, basic.id());
        var strong = recipe("potion_strong_swiftness", Manufacturing.Source.ARCHIVES, basic.id());
        var recipes = List.of(basic, iron, extended, strong);
        var team = new TeamData();
        check(ManufacturingLoot.archiveRecipes(recipes, team).equals(List.of(iron)), "Only the iron ammo box starts eligible");
        team.learnedRecipes.add(basic.id());
        var pool = ManufacturingLoot.archiveRecipes(recipes, team);
        check(pool.equals(List.of(iron, extended, strong)), "Both Swiftness upgrades join the pool after registration");

        var random = new Random(498201);
        for (var destination : RaidDestination.values()) {
            int[] slots = new int[switch (destination) {
                case YARD -> 17;
                case CINDER -> 20;
                case SNOW -> 15;
            }];
            var hits = new LinkedHashMap<Manufacturing.Recipe, Integer>();
            for (int i = 0; i < 100_000; i++) {
                var placement = RaidArchives.rollRecipe(destination, slots.length, pool, random);
                if (placement == null) continue;
                slots[placement.slot()]++;
                hits.merge(placement.recipe(), 1, Integer::sum);
            }
            int expected = switch (destination) {
                case YARD -> 15_000;
                case CINDER -> 50_000;
                case SNOW -> 70_000;
            };
            int total = 0;
            for (int count : slots) {
                check(Math.abs(count - expected / slots.length) < 150, "Uniform archive recipe allocation in " + destination);
                total += count;
            }
            check(Math.abs(total - expected) < 600, "Per-raid archive recipe rate in " + destination);
            for (var recipe : pool) {
                check(Math.abs(hits.getOrDefault(recipe, 0) - total / pool.size()) < 300,
                        "Equal archive recipe weights in " + destination + " for " + recipe.id());
            }
        }
        check(RaidArchives.rollRecipe(RaidDestination.SNOW, 0, pool, random) == null,
                "Recipe roll requires an eligible archive");
        team.learnedRecipes.add(iron.id());
        check(ManufacturingLoot.archiveRecipes(recipes, team).equals(List.of(extended, strong)), "Learned iron ammo box leaves the pool");
        team.learnedRecipes.add(extended.id());
        check(ManufacturingLoot.archiveRecipes(recipes, team).equals(List.of(strong)), "Learned Swiftness upgrade leaves the pool");
        team.learnedRecipes.add(strong.id());
        check(RaidArchives.rollRecipe(RaidDestination.SNOW, 15, ManufacturingLoot.archiveRecipes(recipes, team), random) == null,
                "No book spawns after every archive recipe has been learned");
    }

    private static Manufacturing.Recipe recipe(String id, Manufacturing.Source source, String requiresRecipe) {
        var output = new RaidConfig.Stack(RaidConfig.Kind.ITEM, ResourceLocation.withDefaultNamespace("paper"), 1);
        return new Manufacturing.Recipe(id, Manufacturing.Station.WORKBENCH, output, List.of(), source,
                null, requiresRecipe, 0, 0, false, null, 0);
    }

    private static void attachmentArchiveRecipes() {
        var output = new RaidConfig.Stack(RaidConfig.Kind.ITEM, ResourceLocation.withDefaultNamespace("paper"), 1);
        var recipes = List.of(Operations.CINDER, Manufacturing.WARDEN_CACHE_OPENED, Operations.FINAL).stream()
                .map(requirement -> new Manufacturing.Recipe(requirement, Manufacturing.Station.GUNSMITH, output, List.of(),
                        Manufacturing.Source.ATTACHMENT_ARCHIVES, requirement, null, 0, 0, false, null, 400)).toList();
        var team = new TeamData();
        check(ManufacturingLoot.archiveRecipes(recipes, team).isEmpty() && recipes.stream().noneMatch(recipe -> recipe.visible(team)),
                "Attachment recipes are hidden and cannot drop before their milestones");
        team.cinderUnlocked = true;
        check(ManufacturingLoot.archiveRecipes(recipes, team).equals(recipes.subList(0, 1))
                        && recipes.getFirst().visible(team) && !recipes.get(1).visible(team),
                "Opening Cinder reveals only the first set of attachment recipes");
        check(team.recordWardenCacheOpened() && !team.recordWardenCacheOpened(), "Record the first cache opening once");
        var reloaded = TeamData.load(team.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        check(ManufacturingLoot.archiveRecipes(recipes, reloaded).equals(recipes.subList(0, 2)) && recipes.get(1).visible(reloaded),
                "Cache opening reveals the second set of recipes and survives reloading");
        var finalOrder = Operations.order(Operations.FINAL);
        var objective = finalOrder.objectives().getFirst();
        reloaded.objective(null, objective.id(), objective.target());
        var all = ManufacturingLoot.archiveRecipes(recipes, reloaded);
        check(all.equals(recipes) && recipes.getLast().visible(reloaded), "Opening Frostfield reveals the third set");
        var rolls = new Random(149);
        var seen = new HashSet<RaidArchives.RecipePlacement>();
        for (int i = 0; i < 200; i++) {
            var byCrate = RaidArchives.pickAttachmentRecipes(3, 2, all, rolls);
            var selected = byCrate.values().stream().flatMap(List::stream).toList();
            check(selected.size() == 2 && !selected.getFirst().equals(selected.getLast()),
                    "Each raid selects two distinct attachment recipes when available");
            byCrate.forEach((slot, books) -> books.forEach(book -> seen.add(new RaidArchives.RecipePlacement(slot, book))));
        }
        check(seen.size() == 9, "Every eligible attachment can appear in every archive crate");
        check(RaidArchives.pickAttachmentRecipes(3, 2, all.subList(0, 1), rolls).containsValue(List.of(all.getFirst())),
                "A single remaining attachment recipe is placed once");
        reloaded.learnedRecipes.addAll(recipes.stream().map(Manufacturing.Recipe::id).toList());
        check(RaidArchives.pickAttachmentRecipes(3, 2, ManufacturingLoot.archiveRecipes(recipes, reloaded), rolls).isEmpty(),
                "Registered attachments leave the drop pool");

        var old = new TeamData();
        old.objective(null, Operations.CINDER_SUPPLY_ORDER, 1);
        var oldSave = old.save(new CompoundTag(), RegistryAccess.EMPTY);
        oldSave.remove("wardenCacheOpened");
        check(recipes.get(1).available(TeamData.load(oldSave, RegistryAccess.EMPTY)),
                "An old side room supply order counts as evidence of opening the cache");
        var candidates = java.util.stream.IntStream.range(0, 30)
                .mapToObj(x -> new RaidArchives.Candidate(new BlockPos(x, 64, 0), RaidLayout.Role.FREIGHT, Rotation.NONE)).toList();
        var noHits = new Random(42) {
            @Override public double nextDouble() { return 0.99; }
        };
        var fallback = RaidArchives.rollCinder(candidates, noHits, true);
        check(RaidArchives.rollCinder(candidates, noHits, false).placements().isEmpty()
                        && fallback.placements().size() == 1
                        && RaidArchives.pickAttachmentRecipes(fallback.placements().size(), fallback.attachmentLimit(), all, rolls)
                                .getOrDefault(0, List.of()).size() == 1,
                "Cinder adds one archive with one attachment recipe when no crates roll");
        var natural = RaidArchives.rollCinder(candidates.subList(0, 1), noHits, true);
        check(natural.placements().size() == 1
                        && RaidArchives.pickAttachmentRecipes(natural.placements().size(), natural.attachmentLimit(), all, rolls)
                                .getOrDefault(0, List.of()).size() == 2,
                "One naturally rolled Cinder archive can hold both attachment recipes");
    }

    private static int slotCapacity(RaidArchives.Disk disk) {
        return switch (disk) {
            case SMALL -> 27;
            case LARGE -> 54;
            default -> 0;
        };
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

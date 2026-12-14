package dev.craftov;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import dev.tradeui.TradeShop;
import earth.terrarium.heracles.common.utils.ModUtils.QuestStatus;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.fml.loading.LoadingModList;

public final class QuestProgressionCheck {
    public static void main(String[] args) throws IOException {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        int states = checkReachableStates();
        checkWarehouseSubmission();
        checkFishingQuests();
        checkCinderSideQuests();
        checkFireballRewardAndTutorial();
        checkFrostfieldMainline();
        checkFrostfieldMigration();
        checkFrostfieldSideQuests();
        checkSentryQuests();
        checkAmmoReplicationBranch();
        checkOldSave();
        checkOrnamentTutorial();
        checkTrapTutorial();
        checkCrossbowTntTutorial();
        checkShopUnlocksAndMigration();
        checkAttachmentOfferMigration();
        checkMobilityTraining();
        checkShootingTraining();
        checkSpreadAndDefenseTraining();
        checkBulletResistance();
        checkValueLootQuality();
        checkChorusFruitDrops();
        checkPotLoot();
        checkMusicLoot();
        checkJukeboxRefund();
        checkHoneyDrops();
        checkFoodPotions();
        checkFoodCrateRolls();
        checkAdvancedLoadTraining();
        checkLoadTrainingCostMigration();
        checkSafeTraining();
        System.out.printf("Validated side jobs across %d reachable states, optional branches, "
                        + "shop unlocks, legacy progress, and personal training.%n",
                states);
    }

    private static void checkWarehouseSubmission() {
        var inventory = new Inventory(null);
        var warehouse = StackDiskStorage.TYPE.create(27L, () -> {});
        var paper = Operations.objective("warehouse_paper");
        var paperResource = new ItemResource(Items.PAPER);
        inventory.offhand.set(0, new ItemStack(Items.PAPER, 2));
        warehouse.insert(paperResource, 4, Action.EXECUTE, Actor.EMPTY);
        var mixed = QuestSubmission.take(inventory, warehouse, Actor.EMPTY, paper.target(), paper.cost(), stack -> true);
        require(mixed.count() == 3 && inventory.offhand.getFirst().isEmpty()
                        && warehouse.extract(paperResource, 4, Action.SIMULATE, Actor.EMPTY) == 3,
                "Use the player's existing inventory slots first and take only the remaining cost from the warehouse");

        var potion = Operations.objective("med_potions");
        var healingStack = new ItemStack(Items.POTION);
        healingStack.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.HEALING));
        var healing = ItemResource.ofItemStack(healingStack);
        var otherPotion = new ItemResource(Items.POTION);
        warehouse.insert(otherPotion, 1, Action.EXECUTE, Actor.EMPTY);
        warehouse.insert(healing, 1, Action.EXECUTE, Actor.EMPTY);
        var blocked = QuestSubmission.take(inventory, warehouse, Actor.EMPTY, potion.target(), potion.cost(), stack -> false);
        require(blocked.count() == 0 && blocked.blocked(), "Report a matching warehouse item that cannot be submitted");
        var partial = QuestSubmission.take(inventory, warehouse, Actor.EMPTY, potion.target(), potion.cost(), stack -> true);
        require(partial.count() == 1 && warehouse.extract(healing, 1, Action.SIMULATE, Actor.EMPTY) == 0
                        && warehouse.extract(otherPotion, 1, Action.SIMULATE, Actor.EMPTY) == 1,
                "Submit partial progress from the warehouse alone and preserve nonmatching component variants");

        inventory.items.set(0, new ItemStack(Items.PAPER));
        var offline = QuestSubmission.take(inventory, null, Actor.EMPTY, paper.target(), paper.cost(), stack -> true);
        require(offline.count() == 1 && inventory.items.getFirst().isEmpty(),
                "Submit carried items when the warehouse is offline");
    }

    private static int checkReachableStates() {
        var orders = Operations.orders().stream().filter(order -> !order.personal() && !order.sideBranch()
                && !order.group().equals(Operations.FISHING)).toList();
        var queue = new ArrayDeque<Long>();
        var visited = new HashSet<Long>();
        queue.add(0L);
        visited.add(0L);
        while (!queue.isEmpty()) {
            long state = queue.remove();
            var team = new TeamData();
            for (int i = 0; i < orders.size(); i++) {
                if ((state & (1L << i)) != 0) finish(team, orders.get(i));
            }
            int activeYardSides = 0;
            int activeCinderSides = 0;
            for (int i = 0; i < orders.size(); i++) {
                var order = orders.get(i);
                long bit = 1L << i;
                if ((state & bit) != 0 || !Operations.ready(team, order, null)) continue;
                if (order.group().equals(Operations.SIDE_YARD)) activeYardSides++;
                if (order.group().equals(Operations.SIDE_CINDER)) activeCinderSides++;
                long next = state | bit;
                if (visited.add(next)) queue.add(next);
            }
            require(activeYardSides <= 2 && activeCinderSides <= 2,
                    "More than two active main side jobs in the Yard or Cinder for state " + state);
        }
        require(visited.contains((1L << orders.size()) - 1), "Some shared quests cannot be completed");
        return visited.size();
    }

    private static void checkFishingQuests() throws IOException {
        var team = new TeamData();
        var group = Operations.FISHING;
        require(activeSideIds(team, group, true).isEmpty(), "Fishing starts locked");
        finishWithPrerequisites(team, Operations.order(Operations.LINE_PLAN));
        require(activeSideIds(team, group, true).equals(Set.of(Operations.FISH_TRIAL)), "Line plan must open the first cast");
        finish(team, Operations.order(Operations.FISH_TRIAL));
        require(activeSideIds(team, group, true).equals(Set.of(Operations.FISH_FOOT, Operations.FISH_SERVICE)),
                "The first cast must open both fishing routes");
        finishWithPrerequisites(team, Operations.order(Operations.FISH_SPOOL));
        require(activeSideIds(team, group, true).equals(Set.of(Operations.FISH_SERVICE)),
                "One early route cannot open the heatproof upgrade");
        finishWithPrerequisites(team, Operations.order(Operations.FISH_TACKLE));
        require(activeSideIds(team, group, true).isEmpty(), "Heatproof upgrade must wait for Cinder Reach");
        finishWithPrerequisites(team, Operations.order(Operations.CINDER));
        require(activeSideIds(team, group, true).equals(Set.of(Operations.FISH_HEAT)), "Both routes must join at the hook");
        finish(team, Operations.order(Operations.FISH_HEAT));
        require(activeSideIds(team, group, true).equals(Set.of(Operations.FISH_LAVA_UP, Operations.FISH_LAVA_DOWN)),
                "Heatproof upgrade must open both lava spots");
        var regeneration = offer("quartermaster", "minecraft:regeneration");
        finish(team, Operations.order(Operations.FISH_LAVA_UP));
        require(activeSideIds(team, group, true).equals(Set.of(Operations.FISH_LAVA_DOWN))
                && !TradePrices.Availability.from(team).unlocked(regeneration), "The ice hunt and shop must stay gated");
        finishWithPrerequisites(team, Operations.order(Operations.FINAL));
        require(activeSideIds(team, group, true).equals(Set.of(Operations.FISH_SHED, Operations.FISH_LAVA_DOWN)),
                "One ice task must open independently of the other route");
        finish(team, Operations.order(Operations.FISH_LAVA_DOWN));
        require(activeSideIds(team, group, true).equals(Set.of(Operations.FISH_SHED, Operations.FISH_RESCUE))
                && TradePrices.Availability.from(team).unlocked(regeneration), "Both ice tasks and the shop must open");
        require(Operations.orders().stream().filter(order -> order.group().equals(group)).count() == 10,
                "Expected ten fishing jobs");
    }

    private static void checkCinderSideQuests() {
        var team = new TeamData();
        require(activeSideIds(team, Operations.SIDE_CINDER, true).isEmpty(), "Cinder jobs opened before deployment");
        team.cinderUnlocked = true;
        require(activeSideIds(team, Operations.SIDE_CINDER, true).equals(Set.of("hot_return", "kiln_supplies",
                        Operations.SENTRY_SALVAGE, Operations.SENTRY_BLAST, Operations.DANCE_WITH_FIRE)),
                "The Cinder roots and standalone jobs must open on deployment access alone");
        var dance = Operations.order(Operations.DANCE_WITH_FIRE);
        var blazeRods = dance.objectives().getFirst();
        require(dance.sideBranch() && dance.dependencies().isEmpty() && dance.funds() == 2000
                        && dance.objectives().size() == 1 && blazeRods.target() == 2 && blazeRods.submits()
                        && blazeRods.cost().test(new ItemStack(Items.BLAZE_ROD))
                        && !blazeRods.cost().test(new ItemStack(Items.BLAZE_POWDER)),
                "Dance with Fire must be optional and award 2000 funds for two blaze rods");
        var upper = List.of("hot_return", "dock_manifest", "display_samples", "citadel_supplier");
        var lower = List.of("kiln_supplies", "river_watch", "slow_clock", "catalyst_manual");
        for (var route : List.of(upper, lower)) {
            var singleRoute = new TeamData();
            singleRoute.cinderUnlocked = true;
            for (String id : route) {
                var order = Operations.order(id);
                require(Operations.ready(singleRoute, order, null), "Cinder routes cannot depend on each other: " + id);
                finish(singleRoute, order);
            }
        }
        require(Operations.orderFor("dock_log").id().equals("dock_manifest")
                        && Operations.orderFor("belfry_clock").id().equals("slow_clock"),
                "The dock and belfry must retain separate objective progress");
    }

    private static void checkAmmoReplicationBranch() throws IOException {
        var team = new TeamData();
        var ammo = Operations.order(Operations.AMMO_REPLICATION);
        var firearm = Operations.order(Operations.DESERT_EAGLE_REPLICATION);
        require(ammo.side() && ammo.sideBranch() && ammo.dependencies().equals(List.of("hot_return")),
                "Ammunition Replication must branch from the cold-weather supply delivery");
        require(firearm.side() && firearm.sideBranch() && firearm.dependencies().equals(List.of(ammo.id()))
                        && Operations.orders().stream().noneMatch(order -> order.dependencies().contains(firearm.id())),
                "Firearm Replication must be the end of the optional branch");
        var ammoTask = ammo.objectives().getFirst();
        var weaponTask = firearm.objectives().getFirst();
        require(ammoTask.submits() && ammoTask.target() == 60 && !weaponTask.submits() && weaponTask.target() == 2,
                "Replication must require 60 rounds and two extracted weapons");

        var ammoOffer = offer("quartermaster", "tacz:50ae");
        var weaponOffer = offer("armorer", "tacz:deagle");
        require(!Operations.ready(team, ammo, null) && !TradePrices.Availability.from(team).unlocked(ammoOffer)
                        && !TradePrices.Availability.from(team).unlocked(weaponOffer),
                "Replication and its offers must start locked");
        team.cinderUnlocked = true;
        finishWithPrerequisites(team, Operations.order("hot_return"));
        require(activeSideIds(team, Operations.SIDE_CINDER, true).equals(Set.of("dock_manifest", "kiln_supplies", ammo.id(),
                        Operations.SENTRY_SALVAGE, Operations.SENTRY_BLAST, Operations.DANCE_WITH_FIRE)),
                "The optional branch must open alongside both backbone jobs");
        team.objective(null, ammoTask.id(), 59);
        require(!Operations.ready(team, firearm, null) && !TradePrices.Availability.from(team).unlocked(ammoOffer),
                "Ammunition Replication must wait for all 60 rounds");
        finish(team, ammo);
        require(Operations.ready(team, firearm, null) && TradePrices.Availability.from(team).unlocked(ammoOffer)
                        && !TradePrices.Availability.from(team).unlocked(weaponOffer),
                "Completing Ammunition Replication must only unlock the ammo and the next job");
        team.objective(null, weaponTask.id(), 1);
        require(Operations.pendingSharedObjectives(team).contains(weaponTask.id())
                        && !TradePrices.Availability.from(team).unlocked(weaponOffer),
                "A single recovery must not unlock the gun");
        finish(team, firearm);
        var reloaded = TeamData.load(team.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        require(TradePrices.Availability.from(reloaded).unlocked(ammoOffer)
                        && TradePrices.Availability.from(reloaded).unlocked(weaponOffer)
                        && activeSideIds(reloaded, Operations.SIDE_CINDER, true).equals(Set.of("dock_manifest", "kiln_supplies",
                                Operations.SENTRY_SALVAGE, Operations.SENTRY_BLAST, Operations.DANCE_WITH_FIRE)),
                "Both unlocks must persist and the two backbone jobs must still be playable");
    }

    private static void checkFireballRewardAndTutorial() throws IOException {
        var dance = Operations.order(Operations.DANCE_WITH_FIRE);
        var tutorial = Operations.order(Operations.CROSSBOW_FIREBALL);
        var shot = tutorial.objectives().getFirst();
        var team = new TeamData();
        team.cinderUnlocked = true;
        require(tutorial.sideBranch() && tutorial.group().equals(Operations.SIDE_CINDER)
                        && tutorial.dependencies().equals(List.of(dance.id())) && !Operations.ready(team, tutorial, null)
                        && !shot.submits() && shot.target() == 1,
                "The fireball tutorial must require one launch after Dance with Fire");
        finish(team, dance);
        require(Operations.pendingSharedObjectives(team).contains(shot.id()),
                "Completing Dance with Fire must open the fireball tutorial");

        var recipe = readResource("craftov/manufacturing.json").getAsJsonArray("recipes").asList().stream()
                .map(element -> element.getAsJsonObject())
                .filter(entry -> entry.get("id").getAsString().equals(Manufacturing.FIREBALL)).findFirst().orElseThrow();
        var output = recipe.getAsJsonObject("output");
        var ingredients = RaidConfig.stacks(recipe, "inputs");
        require(recipe.get("source").getAsString().equals("REWARD") && recipe.get("requires").getAsString().equals(dance.id())
                        && recipe.get("station").getAsString().equals("WORKBENCH")
                        && output.get("kind").getAsString().equals("ITEM")
                        && output.get("id").getAsString().equals(Craftov.FIREBALL.getId().toString())
                        && output.get("count").getAsInt() == 5 && ingredients.size() == 3
                        && ingredients.stream().allMatch(stack -> stack.kind() == RaidConfig.Kind.ITEM && stack.count() == 1)
                        && ingredients.stream().map(stack -> stack.id().toString()).collect(Collectors.toSet())
                                .equals(Set.of("minecraft:paper", "minecraft:gunpowder", "minecraft:blaze_powder")),
                "Dance with Fire must reward the workbench recipe for five fireballs");
    }

    private static RaidConfig.Trade offer(String station, String id) throws IOException {
        var vendors = readResource("craftov/district_rules.json").getAsJsonObject("vendors");
        var offers = vendors.getAsJsonArray(station).asList().stream().map(entry -> entry.getAsJsonObject())
                .filter(entry -> entry.getAsJsonObject("stack").get("id").getAsString().equals(id)).toList();
        require(offers.size() == 1, "Expected exactly one shop offer for " + id);
        return trade(offers.getFirst());
    }

    private static RaidConfig.Trade trade(JsonObject offer) {
        var item = offer.getAsJsonObject("stack");
        var stack = new RaidConfig.Stack(RaidConfig.Kind.valueOf(item.get("kind").getAsString()),
                net.minecraft.resources.ResourceLocation.parse(item.get("id").getAsString()), item.get("count").getAsInt());
        return new RaidConfig.Trade(stack, offer.get("buy").getAsInt(), offer.get("sell").getAsInt(),
                offer.get("unlock").getAsInt(), offer.has("gate") ? RaidConfig.TradeGate.parse(offer.get("gate").getAsString())
                        : RaidConfig.TradeGate.NONE);
    }

    private static void finishWithPrerequisites(TeamData team, Operations.Order order) {
        for (String id : order.dependencies()) finishWithPrerequisites(team, Operations.order(id));
        if (!Operations.complete(team, order, null)) finish(team, order);
    }

    private static void checkOldSave() {
        var team = new TeamData();
        require(Operations.pendingSharedObjectives(team).equals(Set.of("yard_extract")), "Unexpected opening objectives");
        for (String id : Set.of(Operations.OPEN, "line_plan", Operations.WEST, "rail_survey", Operations.BONDED,
                Operations.CINDER, "first_manifest", "mismatched_seal", "lost_property", "loading_test",
                "knocking_east", "catalyst_manual")) {
            finish(team, Operations.order(id));
        }
        require(activeSideIds(team, Operations.SIDE_YARD, false).equals(Set.of(Operations.DRAW_ORNAMENT)),
                "Old completion skipped a prerequisite");
        finish(team, Operations.order(Operations.DRAW_ORNAMENT));
        var pending = Operations.pendingSharedObjectives(team);
        require(pending.containsAll(Set.of("bridge_road", "bridge_service", "bridge_foot"))
                        && !pending.contains("rail_delivery") && !pending.contains("east_breach")
                        && !pending.contains("empty_truck"), "Unexpected deployment objectives");
        var statuses = QuestBook.statuses(team, null);
        require(statuses.get("craftov_knocking_east") == QuestStatus.COMPLETED_CLAIMED
                        && statuses.get("craftov_empty_truck") == QuestStatus.LOCKED,
                "Legacy history and new availability should be tracked separately");

        for (String id : Set.of("wobbly_stool", "warehouse_labels", "bridge_plates", "overdue_parcel")) {
            finish(team, Operations.order(id));
        }
        require(activeSideIds(team, Operations.SIDE_YARD, false).equals(Set.of("brew_manual", "old_guns")),
                "First join did not reopen both branches");
        require(!pending.contains("learn_healing") && Operations.pendingSharedObjectives(team).contains("learn_healing"),
                "A deployment must keep the objectives selected when it was prepared");
    }

    private static Set<String> activeSideIds(TeamData team, String group, boolean includeBranches) {
        return Operations.orders().stream().filter(order -> order.group().equals(group) && (includeBranches || !order.sideBranch()))
                .filter(order -> Operations.ready(team, order, null) && !Operations.complete(team, order, null))
                .map(Operations.Order::id).collect(Collectors.toSet());
    }

    private static void checkOrnamentTutorial() throws IOException {
        var tutorial = Operations.order(Operations.DRAW_ORNAMENT);
        var stool = Operations.order("wobbly_stool");
        var bridges = Operations.order("bridge_plates");
        var loadBoost = offer("quartermaster", "craftov_weight:load_boost");
        var bottle = offer("quartermaster", "minecraft:experience_bottle");
        require(bottle.stack().matches(new ItemStack(Items.EXPERIENCE_BOTTLE))
                        && bottle.stack().count() == 1 && bottle.buy() == 6_000 && bottle.sell() == 900,
                "The base shop must price each Bottle o' Enchanting at 6,000 to buy and 900 to sell");
        require(bottle.gate() == loadBoost.gate() && bottle.gate() == RaidConfig.TradeGate.parse("LOAD_BOOST"),
                "Legacy Load Boost offers must share the ornament tutorial gate with experience bottles");
        var team = new TeamData();
        require(!Operations.ready(team, tutorial, null), "The tutorial must wait for the first extraction");
        finish(team, Operations.order(Operations.OPEN));
        require(activeSideIds(team, Operations.SIDE_YARD, false).equals(Set.of(tutorial.id()))
                        && !TradePrices.Availability.from(team).unlocked(loadBoost)
                        && !TradePrices.Availability.from(team).unlocked(bottle),
                "An ornament draw must be the first side job and gate Load Boost and experience bottles");
        finish(team, tutorial);
        require(Operations.ready(team, stool, null) && !Operations.ready(team, bridges, null)
                        && TradePrices.Availability.from(team).unlocked(loadBoost)
                        && TradePrices.Availability.from(team).unlocked(bottle),
                "The tutorial must unlock both items and leave the bridge repair prerequisite in place");
        require(TradePrices.Availability.from(TeamData.load(team.save(new CompoundTag(), RegistryAccess.EMPTY),
                        RegistryAccess.EMPTY)).unlocked(bottle),
                "An existing tutorial completion must unlock experience bottles immediately on load");
        finishWithPrerequisites(team, Operations.order(Operations.WEST));
        require(Operations.ready(team, bridges, null), "Bridge registration must open once both prerequisites are complete");

        for (var downstream : List.of(stool, bridges)) {
            var old = new TeamData();
            finishWithPrerequisites(old, Operations.order(Operations.WEST));
            var first = downstream.objectives().getFirst();
            old.objective(null, first.id(), first.target());
            var partial = TeamData.load(old.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
            require(!Operations.complete(partial, tutorial, null)
                            && !TradePrices.Availability.from(partial).unlocked(loadBoost)
                            && !TradePrices.Availability.from(partial).unlocked(bottle),
                    "Partial legacy progress must leave the tutorial and both items locked");
            finish(old, downstream);
            old.creditRaidExperience(7);
            var migrated = TeamData.load(old.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
            var reloaded = TeamData.load(migrated.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
            require(migrated.isDirty() && Operations.complete(reloaded, tutorial, null)
                            && TradePrices.Availability.from(reloaded).unlocked(loadBoost)
                            && TradePrices.Availability.from(reloaded).unlocked(bottle) && reloaded.raidExperience == 7,
                    "Either completed legacy follow-up must unlock both items and preserve the experience balance");
        }
    }

    private static void checkTrapTutorial() {
        var tutorial = Operations.order("disarm_traps");
        var terminal = Operations.order("warehouse_labels");
        var team = new TeamData();
        finishWithPrerequisites(team, Operations.order("wobbly_stool"));
        require(tutorial.sideBranch() && tutorial.group().equals(Operations.SIDE_YARD)
                        && tutorial.dependencies().equals(List.of(terminal.id())) && !Operations.ready(team, tutorial, null),
                "The trap tutorial must wait for the storage terminal and paper quest");
        require(Operations.orders().stream().noneMatch(order -> order.dependencies().contains(tutorial.id())),
                "The trap tutorial must be the end of its optional branch");
        var openTerminal = terminal.objectives().getFirst();
        team.objective(null, openTerminal.id(), openTerminal.target());
        require(!Operations.ready(team, tutorial, null), "Opening the terminal alone must not unlock the trap tutorial");
        finish(team, terminal);
        var previousSave = TeamData.load(team.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        require(Operations.ready(previousSave, tutorial, null) && tutorial.objectives().size() == 1,
                "Finishing the terminal quest must unlock the trap tutorial in existing saves");
        var plates = tutorial.objectives().getFirst();
        require(plates.submits() && plates.target() == 2 && plates.cost().test(new ItemStack(Items.HEAVY_WEIGHTED_PRESSURE_PLATE))
                        && !plates.cost().test(new ItemStack(Items.LIGHT_WEIGHTED_PRESSURE_PLATE))
                        && !plates.cost().test(new ItemStack(Items.TNT)), "Require only heavy weighted pressure plates");
        previousSave.objective(null, plates.id(), 1);
        require(!Operations.complete(previousSave, tutorial, null), "One pressure plate must leave the tutorial in progress");
        finish(previousSave, tutorial);
        require(Operations.complete(previousSave, tutorial, null), "Two pressure plates must complete the tutorial");
    }

    private static void checkCrossbowTntTutorial() {
        var tutorial = Operations.order(Operations.CROSSBOW_TNT);
        var repair = Operations.order(Operations.REPAIR_GUN);
        var sandOffer = RaidConfig.SAND_TRADE;
        var sand = new ItemStack(Items.SAND);
        var team = new TeamData();
        finishWithPrerequisites(team, Operations.order("old_guns"));
        require(tutorial.sideBranch() && tutorial.group().equals(Operations.SIDE_YARD)
                        && tutorial.dependencies().equals(List.of(repair.id()))
                        && !Operations.ready(team, tutorial, null), "The TNT tutorial must follow the repair side branch");
        finish(team, repair);
        var previousSave = TeamData.load(team.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        require(Operations.ready(previousSave, tutorial, null) && !Operations.complete(previousSave, tutorial, null)
                        && tutorial.objectives().size() == 1 && tutorial.objectives().getFirst().target() == 1
                        && !tutorial.objectives().getFirst().submits(), "An existing repair must unlock one TNT shot");
        require(!TradePrices.Availability.from(previousSave).unlocked(sandOffer),
                "An old save with only the repair tutorial complete must keep sand locked");
        finish(previousSave, tutorial);
        require(TradePrices.Availability.from(previousSave).unlocked(sandOffer), "The TNT tutorial must unlock sand");
        var reloaded = TeamData.load(previousSave.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        require(Operations.complete(reloaded, tutorial, null), "The TNT tutorial must persist after completion");
        var availability = TradePrices.Availability.from(reloaded);
        for (int resale : List.of(100, 175, Integer.MAX_VALUE)) {
            var prices = new TradePrices(List.of(sandOffer), Map.of(sandOffer.stack().id(), resale),
                    Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), 0, availability);
            require(sandOffer.stack().count() == 1 && prices.offerFor(sand) == sandOffer
                            && prices.salePrice(sand) == resale && prices.buyPrice(sandOffer) == 2L * resale,
                    "Completed legacy saves must offer single sand items at twice their configured resale value");
        }
    }

    private static void checkFrostfieldMainline() {
        var team = new TeamData();
        finishWithPrerequisites(team, Operations.order(Operations.ARMORY));
        finishWithPrerequisites(team, Operations.order("cinder_survey"));
        require(!Operations.ready(team, Operations.order(Operations.FINAL), null), "The fortress requires dispatch");
        var dispatch = Operations.order(Operations.CINDER_DISPATCH);
        team.objective(null, dispatch.objectives().getFirst().id(), 1);
        require(!Operations.ready(team, Operations.order(Operations.FINAL), null), "The dispatch record must be extracted");
        finish(team, dispatch);
        require(Operations.ready(team, Operations.order(Operations.FINAL), null), "Dispatch unlocks the fortress");
        finish(team, Operations.order(Operations.FINAL));
        require(Operations.ready(team, Operations.order(Operations.METRO_REPAIR), null)
                        && !Operations.ready(team, Operations.order(Operations.SNOW_SUPPLY), null),
                "Frostfield begins with the research station repair");
        finish(team, Operations.order(Operations.METRO_REPAIR));
        require(Operations.ready(team, Operations.order(Operations.SNOW_SUPPLY), null)
                        && !Operations.ready(team, Operations.order(Operations.SNOW_SAMPLES), null),
                "The repair opens the supply run");
        finish(team, Operations.order(Operations.SNOW_SUPPLY));
        require(Operations.ready(team, Operations.order(Operations.SNOW_SAMPLES), null),
                "The supply run opens the core sampling assignment");
    }

    private static void checkFrostfieldMigration() {
        var legacy = new TeamData();
        finishWithPrerequisites(legacy, Operations.order(Operations.SNOW_SAMPLES));
        finishWithPrerequisites(legacy, Operations.order(Operations.SENTRY_BYPASS));
        finish(legacy, Operations.order(Operations.SNOW_RESCUE_LOG));
        legacy.objective(null, Operations.SNOW_WEATHER_READING, 1);
        legacy.objective(null, Operations.SENTRY_ENTHUSIAST, 17);
        finishWithPrerequisites(legacy, Operations.order(Operations.FISH_SHED));
        legacy.snowExtracted = true;
        legacy.funds = 42_000;
        legacy.learnedRecipes.add(RaidRewards.BYPASS_RECIPE);
        var player = UUID.randomUUID();
        legacy.objective(player, RaidRewards.SNOW_CLAIM, 1);
        legacy.objective(player, "carry_4_iron", 20);
        var tag = legacy.save(new CompoundTag(), RegistryAccess.EMPTY);
        tag.remove("snowResearchMetroProgress");
        tag.putBoolean("snowMetroProgress", true);
        var migrated = TeamData.load(tag, RegistryAccess.EMPTY);
        var snowQuests = List.of(Operations.METRO_REPAIR, Operations.SNOW_SUPPLY, Operations.SNOW_SAMPLES,
                Operations.SNOW_METRO_RIDE, Operations.SNOW_RESCUE_LOG, Operations.SNOW_RADIO_CHECK,
                Operations.SENTRY_BYPASS, Operations.SENTRY_ENTHUSIAST);
        require(migrated.isDirty() && snowQuests.stream().map(Operations::order).flatMap(order -> order.objectives().stream())
                        .allMatch(objective -> migrated.objective(null, objective.id()) == 0)
                        && Operations.ready(migrated, Operations.order(Operations.METRO_REPAIR), null)
                        && activeSideIds(migrated, Operations.SIDE_SNOW, true).equals(Set.of(Operations.SNOW_METRO_RIDE)),
                "The upgrade must clear complete and partial Frostfield quests and reopen their starting jobs");
        require(Operations.complete(migrated, Operations.FINAL) && Operations.complete(migrated, Operations.FISH_SHED)
                        && migrated.snowExtracted && migrated.funds == 42_000
                        && migrated.learnedRecipes.contains(RaidRewards.BYPASS_RECIPE)
                        && migrated.objective(player, RaidRewards.SNOW_CLAIM) == 1
                        && migrated.objective(player, "carry_4_iron") == 20,
                "The migration must preserve map access, first extraction, fishing, funds, recipes, vouchers and training");
        finish(migrated, Operations.order(Operations.METRO_REPAIR));
        finishWithPrerequisites(migrated, Operations.order(Operations.SNOW_RESCUE_LOG));
        var reloaded = TeamData.load(migrated.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        require(Operations.complete(reloaded, Operations.METRO_REPAIR)
                        && Operations.complete(reloaded, Operations.SNOW_RESCUE_LOG),
                "New research station and side quest progress must survive a subsequent load");
    }

    private static void checkFrostfieldSideQuests() {
        var team = new TeamData();
        var metroRide = Operations.order(Operations.SNOW_METRO_RIDE);
        var rescueLog = Operations.order(Operations.SNOW_RESCUE_LOG);
        var radioCheck = Operations.order(Operations.SNOW_RADIO_CHECK);
        var player = UUID.randomUUID();
        require(QuestBook.statuses(team, player).get(metroRide.questId()) == QuestStatus.LOCKED
                        && !Operations.pendingSharedObjectives(team).contains(metroRide.id()),
                "The minecart job must stay hidden until Frostfield opens");
        finishWithPrerequisites(team, Operations.order(Operations.FINAL));
        require(QuestBook.statuses(team, player).get(metroRide.questId()) == QuestStatus.IN_PROGRESS
                        && activeSideIds(team, Operations.SIDE_SNOW, true).equals(Set.of(metroRide.id()))
                        && Operations.pendingSharedObjectives(team).containsAll(Set.of(Operations.METRO_REPAIR, metroRide.id())),
                "The first Frostfield raid must offer the minecart job alongside the metro repair");
        finish(team, metroRide);
        var readings = Set.of(Operations.SNOW_WEATHER_READING, Operations.SNOW_RADIO_CHECK);
        require(activeSideIds(team, Operations.SIDE_SNOW, true).equals(Set.of(rescueLog.id(), radioCheck.id()))
                        && Operations.pendingSharedObjectives(team).containsAll(readings),
                "The ride must open both perimeter quests without requiring the metro repair");
        finishWithPrerequisites(team, Operations.order(Operations.SNOW_SUPPLY));
        require(activeSideIds(team, Operations.SIDE_SNOW, true)
                        .equals(Set.of(rescueLog.id(), radioCheck.id(), Operations.SENTRY_BYPASS)),
                "The sentry bypass must open independently of both perimeter quests");
        team.objective(null, Operations.SNOW_WEATHER_READING, 1);
        var reloaded = TeamData.load(team.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        var pending = Operations.pendingSharedObjectives(reloaded);
        require(pending.contains(Operations.SNOW_RADIO_CHECK) && !pending.contains(Operations.SNOW_WEATHER_READING)
                        && !Operations.complete(reloaded, radioCheck, null),
                "A settled inspection site must stay recorded while the other site is pending");
    }

    private static void checkSentryQuests() {
        var team = new TeamData();
        var salvage = Operations.order(Operations.SENTRY_SALVAGE);
        var blast = Operations.order(Operations.SENTRY_BLAST);
        var bypass = Operations.order(Operations.SENTRY_BYPASS);
        var enthusiast = Operations.order(Operations.SENTRY_ENTHUSIAST);
        require(salvage.funds() == 6_000 && salvage.objectives().getFirst().target() == 3
                        && salvage.objectives().getFirst().cost().test(new ItemStack(Items.CLOCK)),
                "The Cinder salvage job must pay for three ordinary clocks");
        require(blast.funds() == 4_000 && blast.objectives().getFirst().destinations().equals(Set.of(RaidDestination.values())),
                "The blast exercise must be payable for a sentry on any map");
        require(!Operations.ready(team, bypass, null), "The bypass exercise must wait for Frostfield supplies");
        finishWithPrerequisites(team, Operations.order(Operations.SNOW_SUPPLY));
        require(!Operations.ready(team, bypass, null), "The bypass exercise must wait for the first metro ride");
        finish(team, Operations.order(Operations.SNOW_METRO_RIDE));
        require(Operations.ready(team, bypass, null) && bypass.funds() == 4_000
                        && !Operations.ready(team, enthusiast, null), "The bypass exercise must open before the collection branch");
        finish(team, bypass);
        require(Operations.ready(team, enthusiast, null) && enthusiast.sideBranch()
                        && Operations.orders().stream().noneMatch(order -> order.dependencies().contains(enthusiast.id())),
                "The collection must be an optional side branch with no dependents");
        var clocks = enthusiast.objectives().getFirst();
        var souvenir = enthusiast.supplies().getFirst();
        require(clocks.target() == 128 && clocks.cost().test(new ItemStack(Items.CLOCK))
                        && enthusiast.funds() == 230_400 && souvenir.id().equals(Operations.STATUE) && souvenir.count() == 1,
                "The collection must reward exactly one TaCZ statue and the full value of 128 clocks");
        team.objective(null, clocks.id(), 120);
        var reloaded = TeamData.load(team.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        require(Operations.progress(reloaded, enthusiast, clocks, null) == 120
                        && !Operations.complete(reloaded, enthusiast, null), "Partial clock turn-ins must survive reloads");
    }

    private static void checkShopUnlocksAndMigration() throws IOException {
        var vendors = readResource("craftov/district_rules.json").getAsJsonObject("vendors");
        int configuredOffers = vendors.entrySet().stream().mapToInt(entry -> entry.getValue().getAsJsonArray().size()).sum();
        long bookOffers = readResource("craftov/manufacturing.json").getAsJsonArray("recipes").asList().stream()
                .map(element -> element.getAsJsonObject()).filter(recipe -> recipe.has("base_price")
                        && recipe.get("base_price").getAsInt() > 0).count();
        BaseShop.validateCapacity(configuredOffers, bookOffers);
        BaseShop.validateCapacity(100, bookOffers);
        try {
            BaseShop.validateCapacity(TradeShop.MAX_OFFERS, bookOffers);
            throw new AssertionError("Configured offers must leave room for the other base shop listings");
        } catch (IllegalArgumentException expected) {
            require(expected.getMessage().contains("Trade UI limit"), "Shop capacity error must identify the limit");
        }
        var gated = vendors.entrySet().stream().flatMap(entry -> entry.getValue().getAsJsonArray().asList().stream())
                .map(entry -> trade(entry.getAsJsonObject())).filter(offer -> offer.gate().quest != null).toList();
        var frostfield = gated.stream().filter(offer -> offer.gate() == RaidConfig.TradeGate.SNOW_SUPPLY).toList();
        require(frostfield.size() == 3 && gated.size() == 32
                        && gated.stream().map(offer -> offer.gate().quest).distinct().count() == 28,
                "Frostfield supplies must unlock three offers and all quest-gated offers must be accounted for");
        var leather = offer("armorer", "minecraft:leather");
        require(leather.gate() == RaidConfig.TradeGate.LEATHER && leather.buy() == 780 && leather.sell() == 260
                        && leather.gate().quest.equals("wobbly_stool"),
                "The leather shelf must sell at 780 behind the yard leather job");
        var longLoad = offer("quartermaster", "craftov_weight:long_load_boost");
        var repair = Operations.order(Operations.REPAIR_GUN);
        require(repair.sideBranch() && repair.dependencies().equals(List.of("old_guns"))
                        && repair.objectives().size() == 1 && !repair.objectives().getFirst().submits()
                        && longLoad.gate().quest.equals(repair.id()), "The anvil repair must be an optional gun salvage tutorial");
        var fresh = new TeamData();
        for (String id : Operations.VENDOR_MILESTONES) finish(fresh, Operations.order(id));
        var freshReloaded = TeamData.load(fresh.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        require(gated.stream().noneMatch(TradePrices.Availability.from(freshReloaded)::unlocked),
                "Mainline completions in a new save must never grant moved offers");
        finishWithPrerequisites(freshReloaded, Operations.order("old_guns"));
        require(Operations.ready(freshReloaded, repair, null) && !TradePrices.Availability.from(freshReloaded).unlocked(longLoad),
                "Handing in weapons must open the repair tutorial without unlocking its potion");
        finish(freshReloaded, repair);
        require(TradePrices.Availability.from(freshReloaded).unlocked(longLoad)
                        && TradePrices.Availability.from(freshReloaded).unlocked(leather),
                "Repair must unlock the potion and the yard leather job must unlock the shelf");
        for (var entry : gated.stream().collect(Collectors.groupingBy(offer -> offer.gate().quest)).entrySet()) {
            var quest = entry.getKey();
            var team = new TeamData();
            finish(team, Operations.order(quest));
            require(gated.stream().filter(TradePrices.Availability.from(team)::unlocked).toList().equals(entry.getValue()),
                    "Completing a supply quest must unlock its configured offers for " + quest);
        }

        var old = new TeamData();
        finish(old, Operations.order(Operations.WEST));
        finish(old, Operations.order(Operations.BONDED));
        old.cinderUnlocked = true;
        old.objective(null, "belfry_clock", 1);
        old.objective(null, "display_amethyst", 2);
        old.objective(null, "display_quartz", 4);
        old.objective(null, "display_iron", 6);
        var legacyNbt = old.save(new CompoundTag(), RegistryAccess.EMPTY);
        legacyNbt.remove("legacyVendorTier");
        var migrated = TeamData.load(legacyNbt, RegistryAccess.EMPTY);
        require(migrated.isDirty() && migrated.legacyVendorTier() == 2 && migrated.cinderUnlocked
                        && Operations.complete(migrated, Operations.CINDER) && Operations.complete(migrated, "slow_clock")
                        && !Operations.complete(migrated, "dock_manifest") && Operations.complete(migrated, "display_samples")
                        && !Operations.complete(migrated, repair.id()),
                "Legacy progress must carry over independently without completing the repair tutorial");
        for (var offer : gated) {
            require(TradePrices.Availability.from(migrated).unlocked(offer)
                            == (offer.gate().legacyTier > 0 && offer.gate().legacyTier <= 2),
                    "Migration must keep precisely the old shelf access for " + offer.stack().id());
        }
        finish(migrated, Operations.order(Operations.ARMORY));
        var reloaded = TeamData.load(migrated.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        require(reloaded.legacyVendorTier() == 2 && TradePrices.Availability.from(reloaded).unlocked(longLoad)
                        && !TradePrices.Availability.from(reloaded).unlocked(offer("quartermaster", "tacz:556x45")),
                "Legacy shelf access must be a snapshot taken once");
        for (String downstream : List.of("warehouse_labels", "bridge_plates")) {
            var legacy = new TeamData();
            finish(legacy, Operations.order(downstream));
            var legacyReloaded = TeamData.load(legacy.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
            require(Operations.complete(legacyReloaded, "wobbly_stool")
                            && TradePrices.Availability.from(legacyReloaded).unlocked(leather),
                    "Legacy saves past the leather job must keep the new shelf without redoing it");
        }
    }

    private static void checkAttachmentOfferMigration() throws IOException {
        var ta31 = offer("armorer", "tacz:scope_acog_ta31");
        var shotgunMag = offer("armorer", "tacz:shotgun_extended_mag_1");
        var lightMag = offer("armorer", "tacz:light_extended_mag_2");
        var knight = offer("armorer", "tacz:muzzle_silencer_knight_qd");
        require(ta31.gate() == RaidConfig.TradeGate.KILN_SUPPLIES
                        && shotgunMag.gate() == RaidConfig.TradeGate.SENTRY_SALVAGE
                        && lightMag.gate() == RaidConfig.TradeGate.SENTRY_SALVAGE
                        && knight.gate() == RaidConfig.TradeGate.SENTRY_BYPASS,
                "Each attachment must be assigned to its own supply quest");

        var team = new TeamData();
        finishWithPrerequisites(team, Operations.order(Operations.SNOW_SUPPLY));
        team.funds = 12_345;
        team.objective(null, "kiln_quartz", 3);
        team.objective(null, "kiln_glowstone", 2);
        team.objective(null, "sentry_bypass_trial", 1);
        for (int clocks : List.of(0, 2, 3)) {
            team.objective(null, "sentry_salvage", clocks);
            var saved = team.save(new CompoundTag(), RegistryAccess.EMPTY);
            var legacy = saved.copy();
            legacy.remove("legacyVendorTier");
            for (var tag : List.of(saved, legacy)) {
                var reloaded = TeamData.load(tag, RegistryAccess.EMPTY);
                var stock = TradePrices.Availability.from(reloaded);
                require(stock.unlocked(ta31) && stock.unlocked(knight)
                                && stock.unlocked(shotgunMag) == (clocks == 3) && stock.unlocked(lightMag) == (clocks == 3),
                        "Saved quest progress must open exactly the earned attachment offers");
                require(reloaded.objective(null, "sentry_salvage") == clocks && reloaded.funds == team.funds,
                        "Opening earned attachment offers must preserve prior payments and clock turn-ins");
            }
        }
    }

    private static void checkMobilityTraining() {
        var team = new TeamData();
        var player = UUID.randomUUID();
        var teammate = UUID.randomUUID();
        for (String id : List.of(Operations.OPEN, "line_plan", Operations.WEST, "rail_survey", Operations.BONDED)) {
            finish(team, Operations.order(id));
        }
        for (String id : List.of(Operations.FIRST_PERSONAL, "mobility_1", "mobility_2")) {
            finish(team, Operations.order(id), player);
        }

        var third = Operations.order("mobility_3");
        require(!Operations.ready(team, third, player), "Mobility III must wait for Cinder Reach");
        finishWithPrerequisites(team, Operations.order(Operations.CINDER));
        require(Operations.ready(team, third, player), "Mobility III must open before Frostfield");
        require(!Operations.ready(team, third, teammate), "Mobility II must be completed personally");
        checkTrainingIronCost("mobility_3_iron", 24);
        var fruit = Operations.objective("mobility_3_food");
        require(fruit.target() == 3 && fruit.cost().test(new ItemStack(Items.CHORUS_FRUIT))
                        && !fruit.cost().test(new ItemStack(Items.POPPED_CHORUS_FRUIT)),
                "Mobility III must take three edible chorus fruit");
        team.objective(player, "mobility_3_iron", 24);
        team.objective(player, "mobility_3_material", 12);
        team.objective(player, fruit.id(), 2);
        require(Operations.trainingLevel(team, player, "mobility") == 2, "Mobility III must require all three fruit");
        team.objective(player, fruit.id(), 3);
        require(Operations.trainingLevel(team, player, "mobility") == 3, "Mobility III must add a personal level");
        require(Operations.trainingLevel(team, teammate, "mobility") == 0, "Mobility must remain personal");
    }

    private static void checkShootingTraining() {
        var team = new TeamData();
        var player = UUID.randomUUID();
        var teammate = UUID.randomUUID();
        require(Operations.shootingTrainingBonusPercent(team, player) == 0, "Untrained players must receive no bonus");
        finish(team, Operations.order("shooting_1"), player);
        require(Operations.shootingTrainingBonusPercent(team, player) == 8, "Marksmanship I must grant +8%");
        finish(team, Operations.order("shooting_2"), player);
        var reloaded = TeamData.load(team.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        require(Operations.shootingTrainingBonusPercent(reloaded, player) == 20, "Marksmanship II must grant +20% total");
        require(Operations.shootingTrainingBonusPercent(reloaded, teammate) == 0, "Marksmanship must remain personal");
    }

    private static void checkSpreadAndDefenseTraining() {
        var team = new TeamData();
        var player = UUID.randomUUID();
        var teammate = UUID.randomUUID();
        finish(team, Operations.order(Operations.OPEN));
        for (String training : List.of("spread", "defense")) {
            require(!Operations.ready(team, Operations.order(training + "_1"), player),
                    training + " I must wait for a personal extraction");
        }
        finish(team, Operations.order(Operations.FIRST_PERSONAL), player);
        for (String training : List.of("spread", "defense")) {
            var first = Operations.order(training + "_1");
            require(Operations.ready(team, first, player), training + " I must open after a personal extraction");
            finish(team, first, player);
            require(!Operations.ready(team, Operations.order(training + "_2"), player),
                    training + " II must wait for Bonded Inspection");
        }
        for (String id : List.of("line_plan", Operations.WEST, "rail_survey", Operations.BONDED)) {
            finish(team, Operations.order(id));
        }
        for (String training : List.of("spread", "defense")) {
            var second = Operations.order(training + "_2");
            require(Operations.ready(team, second, player) && !Operations.ready(team, second, teammate),
                    training + " II must open after Bonded Inspection and a personal tier I");
        }
        checkTrainingIronCost("spread_2_iron", 14);
        checkTrainingIronCost("defense_2_iron", 24);
        var honey = Operations.objective("defense_2_food");
        require(honey.target() == 2 && honey.cost().test(new ItemStack(Items.HONEY_BOTTLE))
                        && !honey.cost().test(new ItemStack(Items.GLASS_BOTTLE)),
                "Defense II must require two filled honey bottles");
        team.objective(player, "defense_2_iron", 24);
        team.objective(player, honey.id(), 1);
        require(Operations.trainingLevel(team, player, "defense") == 1, "Defense II must wait for both bottles");
        team.objective(player, honey.id(), 2);
        finish(team, Operations.order("spread_2"), player);
        var reloaded = TeamData.load(team.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        for (String training : List.of("spread", "defense")) {
            require(Operations.trainingLevel(reloaded, player, training) == 2
                            && Operations.trainingLevel(reloaded, teammate, training) == 0,
                    training + " II must persist for the player who completed it");
        }
        require(Math.abs(OrnamentGuns.spreadMultiplier(false, 0, 0, 0.06F, false) - 0.94F) < 0.000001F
                        && Math.abs(OrnamentGuns.spreadMultiplier(true, 0, 0, 0.06F, false) - 0.97F) < 0.000001F,
                "Spread I must reduce hip-fire spread by 6% and aimed spread by 3%");
        require(Math.abs(OrnamentGuns.spreadMultiplier(false, 24, 8, 0.12F, true) - 0.836F) < 0.000001F
                        && Math.abs(OrnamentGuns.spreadMultiplier(true, 24, 8, 0.12F, true) - 0.95128F) < 0.000001F,
                "Spread II must stack multiplicatively with wear and use its own aimed reduction");
    }

    private static void checkBulletResistance() throws IOException {
        var rules = readResource("craftov/district_rules.json");
        require(rules.getAsJsonObject("bullet_resistance").size() == RaidDestination.values().length,
                "The gameplay pack must configure each raid destination");
        var defaults = RaidConfig.loadBulletResistance(rules);
        require(defaults.equals(RaidConfig.loadBulletResistance(new JsonObject())),
                "The gameplay pack and omitted field must have the same defaults");
        checkBulletResistance(defaults, RaidDestination.YARD, 0.60, 0.64, 0.68);
        checkBulletResistance(defaults, RaidDestination.CINDER, 0.50, 0.55, 0.60);
        checkBulletResistance(defaults, RaidDestination.SNOW, 0.40, 0.46, 0.52);

        var custom = RaidConfig.loadBulletResistance(JsonParser.parseString("""
                {"bullet_resistance": {"YARD": 0, "CINDER": 0.25, "SNOW": 1}}
                """).getAsJsonObject());
        checkBulletResistance(custom, RaidDestination.YARD, 0, 0.10, 0.20);
        checkBulletResistance(custom, RaidDestination.CINDER, 0.25, 0.325, 0.40);
        checkBulletResistance(custom, RaidDestination.SNOW, 1, 1, 1);

        var partial = RaidConfig.loadBulletResistance(JsonParser.parseString("""
                {"bullet_resistance": {"SNOW": 0.30}}
                """).getAsJsonObject());
        require(partial.equals(Map.of(RaidDestination.YARD, 0.60, RaidDestination.CINDER, 0.50, RaidDestination.SNOW, 0.30)),
                "An override must leave unspecified maps at their own defaults");
        var legacy = RaidConfig.loadBulletResistance(JsonParser.parseString("""
                {"bullet_resistance": 0.35}
                """).getAsJsonObject());
        require(legacy.equals(Map.of(RaidDestination.YARD, 0.35, RaidDestination.CINDER, 0.35, RaidDestination.SNOW, 0.35)),
                "A legacy scalar must apply to every destination");
    }

    private static void checkBulletResistance(Map<RaidDestination, Double> base, RaidDestination destination,
                                              double... expected) {
        for (int defenseLevel = 0; defenseLevel < expected.length; defenseLevel++) {
            double actual = Operations.bulletResistanceAfterTraining(base.get(destination), defenseLevel);
            require(Math.abs(actual - expected[defenseLevel]) < 0.000001,
                    destination + " defense level " + defenseLevel + " must grant " + expected[defenseLevel]
                            + " bullet resistance, got " + actual);
        }
    }

    private static void checkHoneyDrops() throws IOException {
        var yard = readResource("loot_table/food_crate.json").getAsJsonArray("pools").get(0).getAsJsonObject();
        require(yard.getAsJsonArray("entries").asList().stream().noneMatch(entry ->
                entry.getAsJsonObject().get("name").getAsString().equals("minecraft:honey_bottle")),
                "The Cargo Yard food loot must not include honey");
        var late = readResource("loot_table/late_food_crate.json").getAsJsonArray("pools").get(0).getAsJsonObject();
        var entries = late.getAsJsonArray("entries").asList().stream().map(entry -> entry.getAsJsonObject())
                .filter(entry -> entry.get("name").getAsString().equals("minecraft:honey_bottle")).toList();
        require(late.get("rolls").getAsInt() == 1 && entries.size() == 1 && entries.getFirst().get("weight").getAsInt() == 6,
                "Late food crates must roll once with a single weight-six honey entry");
        var quantity = entries.getFirst().getAsJsonArray("functions").get(0).getAsJsonObject().getAsJsonObject("count");
        require(quantity.get("min").getAsInt() == 2 && quantity.get("max").getAsInt() == 2,
                "Honey drops must always contain two bottles");
        var prices = readResource("craftov/district_rules.json").getAsJsonObject("sell");
        require(prices.get("minecraft:honey_bottle").getAsInt() == 600, "Honey must sell for 600 per bottle");
    }

    private static void checkFoodPotions() throws IOException {
        var expected = Set.of("minecraft:healing", "minecraft:strong_healing", "minecraft:regeneration",
                "minecraft:long_regeneration", "minecraft:strong_regeneration");
        for (var path : List.of("loot_table/food_crate.json", "loot_table/late_food_crate.json")) {
            var pool = readResource(path).getAsJsonArray("pools").get(0).getAsJsonObject();
            require(pool.get("rolls").getAsInt() == 1, "Food crate tables must expose one roll per draw: " + path);
            var potions = pool.getAsJsonArray("entries").asList().stream().map(entry -> entry.getAsJsonObject())
                    .filter(entry -> entry.get("name").getAsString().equals("minecraft:potion")).toList();
            var ids = potions.stream().map(entry -> entry.getAsJsonArray("functions").get(0).getAsJsonObject()
                            .getAsJsonObject("components").getAsJsonObject("minecraft:potion_contents")
                            .get("potion").getAsString())
                    .collect(Collectors.toSet());
            require(potions.size() == expected.size() && ids.equals(expected)
                            && potions.stream().allMatch(entry -> entry.get("weight").getAsInt() == 1),
                    "Food crates must contain five weight-one healing and regeneration potions: " + path);
        }
    }

    private static void checkFoodCrateRolls() {
        for (int squad = 1; squad <= 6; squad++) {
            require(ArenaWorld.foodCrateRolls(squad) == squad + 1,
                    "Food crates must roll once per player plus one: " + squad);
        }
        require(ArenaWorld.foodCrateRolls(0) == 2 && ArenaWorld.foodCrateRolls(99) == 7,
                "Food crate rolls must stay within the two-to-seven range");
    }

    private static JsonObject readResource(String path) throws IOException {
        try (var stream = QuestProgressionCheck.class.getResourceAsStream("/data/craftov/" + path);
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static NpcValueLoot vanillaValueLoot(JsonObject config) throws IOException {
        // Substitute vanilla items for rewards whose mods are unavailable in this check.
        for (var tier : config.getAsJsonObject("pools").asMap().values()) {
            for (var value : tier.getAsJsonArray()) {
                var entry = value.getAsJsonObject();
                if (entry.get("id").getAsString().startsWith("minecraft:")) continue;
                entry.addProperty("kind", "ITEM");
                entry.addProperty("id", "minecraft:paper");
            }
        }
        return NpcValueLoot.load(config, true);
    }

    private static void checkValueLootQuality() throws IOException {
        var config = readResource("craftov/npc_value_loot.json");
        var quality = vanillaValueLoot(config).quality();
        var patrol = NpcValueLoot.Profile.PATROL;
        var lookout = NpcValueLoot.Profile.LOOKOUT;
        var mercenary = NpcValueLoot.Profile.MERCENARY;
        require(quality.npcCenter(patrol, RaidDestination.YARD, 1) < quality.npcCenter(patrol, RaidDestination.CINDER, 0)
                        && quality.npcCenter(patrol, RaidDestination.CINDER, 0) < quality.npcCenter(patrol, RaidDestination.YARD, 2)
                        && quality.npcCenter(patrol, RaidDestination.CINDER, 1) < quality.npcCenter(patrol, RaidDestination.SNOW, 0)
                        && quality.npcCenter(patrol, RaidDestination.SNOW, 0) < quality.npcCenter(patrol, RaidDestination.CINDER, 2),
                "Later maps must overlap the deep regions of earlier maps");
        require(quality.npcCenter(patrol, RaidDestination.CINDER, 1) == 2.10
                        && Math.abs(quality.npcCenter(lookout, RaidDestination.CINDER, 1) - 2.10 * 0.73) < 1e-9
                        && quality.potCenter(RaidDestination.CINDER, 1, true) == 2.10
                        && Math.abs(quality.potCenter(RaidDestination.CINDER, 1, false) - 2.10 * 0.20) < 1e-9
                        && quality.potWidth() > quality.npcWidth(),
                "NPCs and pots must use the same region bases with their own factors and widths");
        require(quality.npcCenter(mercenary, RaidDestination.YARD, 0) == 2.45
                        && quality.npcCenter(mercenary, RaidDestination.CINDER, 2) == 2.45,
                "Mercenary value loot must have a fixed center");

        var random = RandomSource.create(173095);
        int jackpots = 0;
        for (int draw = 0; draw < 20_000; draw++) {
            if (NpcValueLoot.rollTier(2.45, quality.npcWidth(), random) == NpcValueLoot.Tier.JACKPOT) jackpots++;
        }
        require(jackpots >= 760 && jackpots <= 940, "Unexpected Gaussian jackpot rate for mercenaries: " + jackpots);

        config.remove("quality");
        var legacy = NpcValueLoot.load(config, false);
        require(legacy.quality().equals(quality) && legacy.roll(patrol, RaidDestination.YARD, 0, random).isEmpty()
                        && !RaidPots.roll(legacy, RaidDestination.YARD, 0, true, random).isEmpty(),
                "Legacy packs without tuning or NPC rewards must still load the bundled quality settings for pots");

        var profile = new RaidConfig.Enemy(RaidConfig.Threat.WARDEN, "Test gunner", 26, 2,
                List.of(new RaidConfig.Crossbow(1)), 1);
        for (var duty : RaidEncounters.Duty.values()) {
            var encounter = new RaidEncounters.Encounter(profile, YardGunner.Faction.SECURITY,
                    BlockPos.ZERO, List.of(), 0, 0, 0, BlockPos.ZERO, duty, null, null);
            int expected = duty == RaidEncounters.Duty.FURNACE_WARDEN || duty == RaidEncounters.Duty.SNOW_COMMANDER ? 2 : 1;
            require(encounter.valueLootRolls() == expected, "Unexpected number of value loot draws for " + duty);
        }
        var support = new RaidEncounters.Encounter(profile, YardGunner.Faction.SECURITY, BlockPos.ZERO,
                List.of(), 0, 0, 0, BlockPos.ZERO, RaidEncounters.Duty.REGULAR, null, null, null, null, true);
        require(support.valueLootRolls() == 2, "The designated armory support gunner must draw twice");
    }

    private static void checkChorusFruitDrops() throws IOException {
        var loot = vanillaValueLoot(readResource("craftov/district_rules.json").getAsJsonObject("npc_value_loot"));
        for (var destination : RaidDestination.values()) {
            boolean hasFruit = destination != RaidDestination.YARD;
            var rare = loot.pools().get(NpcValueLoot.Tier.RARE).get(destination).unwrap();
            var fruit = rare.stream().filter(entry -> entry.data().stack().id().getPath().equals("chorus_fruit")).toList();
            require(fruit.size() == (hasFruit ? 1 : 0), "Unexpected rare chorus fruit entry for " + destination);
            if (hasFruit) {
                var carrot = rare.stream().filter(entry -> entry.data().stack().id().getPath().equals("golden_carrot"))
                        .findFirst().orElseThrow();
                require(fruit.getFirst().weight().equals(carrot.weight()), "Chorus fruit and golden carrot must be equally rare");
            }
            var random = RandomSource.create(53172);
            int fruitDrops = 0;
            for (int draw = 0; draw < 512; draw++) {
                var stack = loot.roll(NpcValueLoot.Profile.FURNACE_WARDEN, destination, 2, random);
                if (stack.is(Items.CHORUS_FRUIT)) {
                    require(stack.getCount() == 2, "A chorus fruit reward must contain two fruit");
                    fruitDrops++;
                }
            }
            require((fruitDrops > 0) == hasFruit, "Unexpected NPC chorus fruit availability for " + destination);
        }
    }

    private static void checkPotLoot() throws IOException {
        var config = readResource("craftov/npc_value_loot.json");
        var rules = readResource("craftov/district_rules.json");
        require(config.equals(rules.getAsJsonObject("npc_value_loot")),
                "Default pot and NPC pools differ");
        var loot = vanillaValueLoot(config);
        var bottle = new ItemStack(Items.EXPERIENCE_BOTTLE);
        var random = RandomSource.create(720851);
        var potionPrices = rules.getAsJsonObject("potion_sell");
        require(potionPrices.get("minecraft:night_vision").getAsInt() == 750
                        && potionPrices.get("minecraft:long_night_vision").getAsInt() == 850,
                "Night vision must have separate resale prices for the two durations");
        for (var destination : RaidDestination.values()) {
            var supplies = loot.pools().get(NpcValueLoot.Tier.SUPPLIES).get(destination).unwrap();
            var potSupplies = loot.potPools().get(NpcValueLoot.Tier.SUPPLIES).get(destination).unwrap();
            var bottles = supplies.stream().filter(reward -> reward.data().stack().matches(bottle)).toList();
            require(bottles.size() == 1 && bottles.getFirst().weight().asInt() == 1
                            && bottles.getFirst().data().stack().count() == 1 && bottles.getFirst().data().max() == 1
                            && !potSupplies.contains(bottles.getFirst()),
                    "Only NPCs can roll one bottle of enchanting in the supplies tier: " + destination);
            var quality = loot.pools().get(NpcValueLoot.Tier.QUALITY).get(destination).unwrap();
            var potQuality = loot.potPools().get(NpcValueLoot.Tier.QUALITY).get(destination).unwrap();
            var npcOnly = quality.stream().filter(reward -> reward.data().npcOnly()
                    && reward.data().stack().kind() == RaidConfig.Kind.ITEM).toList();
            require(quality.size() == 22 && npcOnly.size() == 1 && npcOnly.getFirst().data().max() == 1
                    && npcOnly.getFirst().weight().equals(quality.getFirst().weight())
                    && potQuality.size() == 20 && !potQuality.contains(npcOnly.getFirst()),
                    "Only NPC kills can roll one empty ammo box in the quality tier: " + destination);
            for (var tier : List.of(NpcValueLoot.Tier.SUPPLIES, NpcValueLoot.Tier.QUALITY)) {
                var potion = tier == NpcValueLoot.Tier.SUPPLIES ? Potions.NIGHT_VISION : Potions.LONG_NIGHT_VISION;
                var stack = PotionContents.createItemStack(Items.POTION, potion);
                var potRewards = loot.potPools().get(tier).get(destination).unwrap();
                var rewards = loot.pools().get(tier).get(destination).unwrap().stream()
                        .filter(reward -> reward.data().stack().matches(stack)).toList();
                require(rewards.size() == 1 && rewards.getFirst().weight().asInt() == 1
                                && rewards.getFirst().data().stack().count() == 2 && rewards.getFirst().data().max() == 2
                                && !potRewards.contains(rewards.getFirst()),
                        "Only NPC kills can roll two night vision potions in " + tier + " for " + destination);
            }
        }
        var items = new HashSet<>();
        int empty = 0;
        for (int i = 0; i < 10_000; i++) {
            if (RaidPots.roll(loot, RaidDestination.YARD, 0, false, random).isEmpty()) empty++;
            var decorated = RaidPots.roll(loot, RaidDestination.YARD, 0, true, random);
            require(!decorated.isEmpty(), "An ornate pot was empty");
            items.add(BuiltInRegistries.ITEM.getKey(decorated.getItem()));
        }
        require(empty >= 3800 && empty <= 4200, "Incorrect empty-pot rate: " + empty);
        require(items.size() >= 40, "Too little variety in ornate pots: " + items.size());
    }

    private static void checkMusicLoot() throws IOException {
        var rules = readResource("craftov/district_rules.json");
        var loot = vanillaValueLoot(rules.getAsJsonObject("npc_value_loot"));
        var prices = rules.getAsJsonObject("sell");
        require(prices.get("craftov:heavy_core").getAsInt() == 243_000, "Incorrect heavy core price");
        require(prices.get("minecraft:jukebox").getAsInt() == 243_000, "Incorrect legacy jukebox price");
        var expectedCrates = Map.of(
                RaidDestination.YARD, Map.of(Items.MUSIC_DISC_CAT, 60, Items.MUSIC_DISC_BLOCKS, 30,
                        Items.MUSIC_DISC_WAIT, 10),
                RaidDestination.CINDER, Map.of(Items.MUSIC_DISC_STAL, 45, Items.MUSIC_DISC_WARD, 25,
                        Items.MUSIC_DISC_OTHERSIDE, 20, Items.MUSIC_DISC_PIGSTEP, 10),
                RaidDestination.SNOW, Map.of(Items.MUSIC_DISC_FAR, 60, Items.MUSIC_DISC_PRECIPICE, 30,
                        Items.MUSIC_DISC_CREATOR, 10));
        int heavyCoreRolls = 0;
        int[] discCounts = new int[3];
        for (int roll = 0; roll < 100; roll++) {
            if (RaidMusic.rollsHeavyCore(roll)) heavyCoreRolls++;
            discCounts[RaidMusic.discCount(roll)]++;
        }
        require(heavyCoreRolls == 15, "Incorrect per-raid heavy core rolls");
        require(discCounts[0] == 30 && discCounts[1] == 55 && discCounts[2] == 15,
                "Incorrect per-raid disc rolls");
        for (var destination : RaidDestination.values()) {
            var counts = new HashMap<Item, Integer>();
            for (int roll = 0; roll < 100; roll++) counts.merge(RaidMusic.disc(destination, roll), 1, Integer::sum);
            require(counts.equals(expectedCrates.get(destination)), "Incorrect crate discs in " + destination);
            for (var item : counts.keySet()) {
                require(prices.get(BuiltInRegistries.ITEM.getKey(item).toString()).getAsInt() > 0, "Unpriced crate disc");
            }
            var npc = loot.pools().get(NpcValueLoot.Tier.JACKPOT).get(destination).unwrap();
            var pots = loot.potPools().get(NpcValueLoot.Tier.JACKPOT).get(destination).unwrap();
            require(npc.equals(pots) && npc.stream().mapToInt(entry -> entry.weight().asInt()).sum() == 196,
                    "Incorrect shared jackpot weights in " + destination);
            var discs = npc.stream().filter(entry -> entry.data().stack().id().getPath().startsWith("music_disc_")).toList();
            require(discs.size() == 12 && discs.stream().map(entry -> entry.data().stack().id()).distinct().count() == 12
                    && discs.stream().allMatch(entry -> entry.weight().asInt() == 8
                            && entry.data().stack().count() == 1 && entry.data().max() == 1
                            && RaidMusic.isC418(BuiltInRegistries.ITEM.get(entry.data().stack().id()))
                            && prices.get(entry.data().stack().id().toString()).getAsInt() > 0),
                    "Incorrect shared disc entries in " + destination);
        }
    }

    private static void checkJukeboxRefund() {
        var original = new TeamData();
        original.initializeFunds(8_100);
        var before = original.save(new CompoundTag(), RegistryAccess.EMPTY);
        var legacy = TeamData.load(before, RegistryAccess.EMPTY);
        require(legacy.jukeboxesToRemove() == null, "Old bases must be scanned for jukeboxes");
        var positions = List.of(new BlockPos(-8, 181, 6), new BlockPos(-13, 177, 9));
        legacy.refundJukeboxes(positions);
        var pending = TeamData.load(legacy.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        pending.refundJukeboxes(positions);
        require(pending.funds == 494_100 && positions.equals(pending.jukeboxesToRemove()),
                "Pending jukebox removals must resume with the original refund");
        pending.finishJukeboxRemoval();
        var done = TeamData.load(pending.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        done.refundJukeboxes(positions);
        require(done.funds == 494_100 && done.jukeboxesToRemove().isEmpty(),
                "Completed jukebox removals must not issue another refund");
        legacy = TeamData.load(before, RegistryAccess.EMPTY);
        legacy.refundJukeboxes(List.of());
        require(legacy.funds == 8_100 && legacy.jukeboxesToRemove().isEmpty(),
                "An empty base must not receive a jukebox refund");
    }

    private static void checkAdvancedLoadTraining() {
        var team = new TeamData();
        var player = UUID.randomUUID();
        var teammate = UUID.randomUUID();
        for (String id : List.of(Operations.OPEN, "line_plan", Operations.WEST, "rail_survey", Operations.BONDED)) {
            finish(team, Operations.order(id));
        }
        for (String id : List.of(Operations.FIRST_PERSONAL, "carry_1", "carry_2")) {
            finish(team, Operations.order(id), player);
        }
        var third = Operations.order("carry_3");
        var fourth = Operations.order("carry_4");
        require(Operations.carryTrainingBonusGrams(team, player) == 12_500, "Load II must retain its original bonus");
        require(!Operations.ready(team, third, player), "Load III must wait for Cinder Reach");
        finishWithPrerequisites(team, Operations.order(Operations.CINDER));
        require(Operations.ready(team, third, player), "Load III must open after Cinder Reach unlocks");
        require(!Operations.ready(team, third, teammate), "Load II must be completed personally");
        var porkchops = Operations.objective("carry_3_food");
        require(porkchops.target() == 3 && porkchops.cost().test(new ItemStack(Items.COOKED_PORKCHOP))
                && !porkchops.cost().test(new ItemStack(Items.COOKED_BEEF)), "Load III must require three cooked porkchops");
        finish(team, third, player);
        require(Operations.carryTrainingBonusGrams(team, player) == 25_000, "Load III must grant 25 kg total");
        require(!Operations.ready(team, fourth, player), "Load IV must wait for Frostfield");
        for (String id : List.of("first_manifest", Operations.ARMORY, "cinder_survey", Operations.CINDER_DISPATCH,
                Operations.FINAL)) {
            finish(team, Operations.order(id));
        }
        require(Operations.ready(team, fourth, player), "Load IV must open after Frostfield unlocks");
        var stew = Operations.objective("carry_4_food");
        require(stew.target() == 3 && stew.cost().test(new ItemStack(Items.RABBIT_STEW))
                && !stew.cost().test(new ItemStack(Items.GOLDEN_CARROT)), "Load IV must require three bowls of rabbit stew");
        finish(team, fourth, player);
        require(Operations.carryTrainingBonusGrams(team, player) == 45_000, "Load IV must grant 45 kg total");
        require(Operations.carryTrainingBonusGrams(team, teammate) == 0, "Load training must remain personal");
    }

    private static void checkLoadTrainingCostMigration() {
        var team = new TeamData();
        var trained = UUID.randomUUID();
        var inProgress = UUID.randomUUID();
        var second = Operations.order("carry_2");
        var third = Operations.order("carry_3");
        var fourth = Operations.order("carry_4");
        checkTrainingIronCost("mobility_2_iron", 11);
        checkTrainingIronCost("shooting_2_iron", 14);
        checkTrainingIronCost("fitness_2_iron", 11);
        checkTrainingIronCost("carry_2_iron", 14);
        checkTrainingIronCost("carry_3_iron", 27);
        checkTrainingIronCost("carry_4_iron", 40);

        finish(team, second, trained);
        finish(team, third, trained);
        finish(team, fourth, trained);
        team.objective(trained, "carry_2_iron", 94);
        team.objective(trained, "carry_2_material", 4);
        team.objective(trained, "carry_3_iron", 120);
        team.objective(trained, "carry_4_iron", 150);
        team.objective(inProgress, "carry_2_iron", 52);
        team.objective(inProgress, "carry_2_material", 2);
        team.objective(inProgress, "carry_3_iron", 120);
        team.objective(inProgress, "carry_3_material", 2);
        team.objective(inProgress, "carry_3_food", 2);
        var oldSave = team.save(new CompoundTag(), RegistryAccess.EMPTY);
        oldSave.remove("trainingIronItemsUpdated");

        var migrated = TeamData.load(oldSave, RegistryAccess.EMPTY);
        require(Operations.complete(migrated, second, trained) && Operations.complete(migrated, third, trained)
                        && Operations.complete(migrated, fourth, trained),
                "Migrated players must keep completed load tiers");
        require(migrated.objective(inProgress, "carry_2_iron") == 8, "Load II must combine old nugget and ingot progress");
        require(migrated.objective(inProgress, "carry_3_iron") == 14, "Load III must round up submitted iron");

        migrated.objective(inProgress, "carry_3_food", 3);
        var reloaded = TeamData.load(migrated.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        require(!Operations.complete(reloaded, third, inProgress) && reloaded.objective(inProgress, "carry_3_iron") == 14,
                "Reloading must keep the converted progress");

        var repricedSave = team.save(new CompoundTag(), RegistryAccess.EMPTY);
        repricedSave.remove("trainingIronItemsUpdated");
        repricedSave.putBoolean("advancedLoadTrainingCostsUpdated", true);
        var repriced = TeamData.load(repricedSave, RegistryAccess.EMPTY);
        require(repriced.objective(trained, "carry_3_iron") == 14 && repriced.objective(trained, "carry_4_iron") == 17,
                "Repriced saves must use their higher original thresholds for completion");
    }

    private static void checkTrainingIronCost(String id, int count) {
        var objective = Operations.objective(id);
        require(objective.target() == count && objective.cost().test(new ItemStack(Items.IRON_INGOT))
                        && !objective.cost().test(new ItemStack(Items.IRON_NUGGET))
                        && !objective.cost().test(new ItemStack(Items.IRON_BLOCK)),
                id + " must require exactly " + count + " iron ingots");
    }

    private static void checkSafeTraining() {
        var team = new TeamData();
        var player = UUID.randomUUID();
        var teammate = UUID.randomUUID();
        var first = Operations.order("safe_1");
        var second = Operations.order("safe_2");
        var third = Operations.order("safe_3");
        var iron = Operations.objective("safe_1_iron");
        require(iron.target() == 15 && iron.cost().test(new ItemStack(Items.IRON_NUGGET)),
                "Safe Upgrade I must require 15 iron nuggets");
        checkTrainingIronCost("safe_2_iron", 9);
        checkTrainingIronCost("safe_3_iron", 23);
        require(SafeInventory.capacity(Operations.trainingLevel(team, player, Operations.SAFE_TRAINING)) == 1,
                "Untrained players must start with one safe slot");

        finish(team, Operations.order(Operations.OPEN));
        require(!Operations.ready(team, first, player), "Safe Upgrade I must wait for personal extraction");
        finish(team, Operations.order(Operations.FIRST_PERSONAL), player);
        require(Operations.ready(team, first, player), "Safe Upgrade I must open after personal extraction");
        int level = 0;
        for (var order : List.of(first, second, third)) {
            var disk = Operations.objective(order.id() + "_material");
            var expectedDisk = order == third ? StorageDisk.LARGE : StorageDisk.SMALL;
            require(disk.target() == 1 && disk.iconId().equals(expectedDisk)
                            && !disk.cost().test(new ItemStack(Items.CHEST)),
                    order.id() + " must require one " + expectedDisk);
            for (var objective : order.objectives()) {
                if (objective != disk) team.objective(player, objective.id(), objective.target());
            }
            require(Operations.trainingLevel(team, player, Operations.SAFE_TRAINING) == level,
                    order.id() + " must wait for the disk");
            team.objective(player, disk.id(), 1);
            level++;
            require(SafeInventory.capacity(Operations.trainingLevel(team, player, Operations.SAFE_TRAINING)) == 1 + level,
                    order.id() + " must unlock one safe slot");
            if (order == first) {
                require(!Operations.ready(team, second, player), "Safe Upgrade II must wait for Bonded Inspection");
                for (String id : List.of("line_plan", Operations.WEST, "rail_survey", Operations.BONDED)) {
                    finish(team, Operations.order(id));
                }
                require(Operations.ready(team, second, player), "Bonded Inspection must open Safe Upgrade II");
            } else if (order == second) {
                require(!Operations.ready(team, third, player), "Safe Upgrade III must wait for Cinder Reach");
                finishWithPrerequisites(team, Operations.order(Operations.CINDER));
                require(Operations.ready(team, third, player), "Cinder Reach must open Safe Upgrade III");
            }
        }
        var reloaded = TeamData.load(team.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        require(Operations.trainingLevel(reloaded, player, Operations.SAFE_TRAINING) == 3
                        && Operations.trainingLevel(reloaded, teammate, Operations.SAFE_TRAINING) == 0,
                "Safe Upgrade levels must persist per player");
    }

    private static void finish(TeamData team, Operations.Order order) {
        finish(team, order, null);
    }

    private static void finish(TeamData team, Operations.Order order, UUID player) {
        for (var objective : order.objectives()) team.objective(player, objective.id(), objective.target());
        if (order.id().equals(Operations.CINDER)) team.cinderUnlocked = true;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

package dev.craftov;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;

public final class CraftCheck {
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        orders();
        materials();
        armory();
        brewingRecipeUnlock();
        System.out.println("Validated shared crafting queues, material reservations and armory migration.");
    }

    private static void orders() {
        var base = new TeamData();
        var owner = UUID.randomUUID();
        var workbench = Manufacturing.Station.WORKBENCH;
        var brewing = Manufacturing.Station.BREWING;
        var first = job(owner, 2);
        var second = job(owner, 4);
        base.baseCrafts.add(brewing, first);
        base.baseCrafts.add(brewing, second);
        base.baseCrafts.add(workbench, job(owner, 2));
        var nextBlock = new CraftQueue();
        nextBlock.add(workbench, job(owner, 3));

        check(base.baseCrafts.tick() && nextBlock.tick(), "Tick independent queues");
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var reloaded = TeamData.load(base.save(new CompoundTag(), registries), registries).baseCrafts;
        check(reloaded.orders(brewing).getFirst().id().equals(first.id()), "Reload keeps the first order and its owner");
        check(reloaded.orders(brewing).getFirst().ticksLeft() == 1 && reloaded.orders(brewing).get(1).ticksLeft() == 4,
                "Only the first brewing order should tick");
        check(reloaded.orders(workbench).getFirst().ticksLeft() == 1 && nextBlock.orders(workbench).getFirst().ticksLeft() == 2,
                "Other base stations and other field blocks tick independently");
        reloaded.tick();
        reloaded.claim(brewing, reloaded.orders(brewing).getFirst(), 1);
        check(reloaded.orders(brewing).getFirst().count() == 2, "A partial claim leaves the rest available");
        reloaded.tick();
        check(reloaded.orders(brewing).get(1).ticksLeft() == 3, "Completed orders do not block the queue");
    }

    private static CraftQueue.Order job(UUID owner, int ticks) {
        return new CraftQueue.Order(UUID.randomUUID(), owner, "Crafter", new ItemStack(Items.IRON_INGOT),
                Component.translatable("item.minecraft.iron_ingot"), 3, 1, ticks);
    }

    private static void materials() {
        var warehouse = StackDiskStorage.TYPE.create(27L, () -> {});
        var ore = new ItemResource(Items.IRON_NUGGET);
        var fuel = new ItemResource(Items.BLAZE_POWDER);
        warehouse.insert(ore, 7, Action.EXECUTE, Actor.EMPTY);
        warehouse.insert(fuel, 1, Action.EXECUTE, Actor.EMPTY);
        var anInventory = new Inventory(null);
        anInventory.items.set(0, new ItemStack(Items.IRON_NUGGET, 2));
        var anotherInventory = new Inventory(null);
        anotherInventory.items.set(0, new ItemStack(Items.IRON_NUGGET, 2));
        var recipe = new Manufacturing.Recipe("test", Manufacturing.Station.BREWING,
                new RaidConfig.Stack(RaidConfig.Kind.ITEM, ResourceLocation.withDefaultNamespace("iron_ingot"), 1),
                List.of(new RaidConfig.Stack(RaidConfig.Kind.ITEM, ResourceLocation.withDefaultNamespace("iron_nugget"), 9)),
                Manufacturing.Source.BASIC, null, null, 0, 0, false, null, 20);
        int powder = CraftQueue.powderRequired(5, 2);
        check(powder == 1 && 2 + powder * Manufacturing.FUEL_BATCHES - 5 == 17, "Charge five batches from two remaining");
        check(CraftQueue.powderRequired(21, 0) == 2, "Orders can load multiple powders");
        var left = new CraftMaterials(anInventory, Actor.EMPTY, warehouse);
        var right = new CraftMaterials(anotherInventory, Actor.EMPTY, warehouse);
        check(left.plan(recipe, 1, 1, false) == null, "Backpack-only option cannot reserve warehouse items");
        var first = left.plan(recipe, 1, 1, true);
        var second = right.plan(recipe, 1, 1, true);
        check(first != null && second != null, "Both previews can see the same stock");
        var remoteInput = new CraftView.Input(new ItemStack(Items.IRON_NUGGET), Component.literal("Iron Nugget"),
                9, left.inBackpack(recipe.inputs().getFirst()), left.inWarehouse(recipe.inputs().getFirst()), false);
        var powderInput = new CraftView.Input(new ItemStack(Items.BLAZE_POWDER), Component.literal("Blaze Powder"),
                1, 0, 1, true);
        var entry = new CraftView.Entry(recipe.id(), recipe.station(), recipe.output().create(), Component.literal("Iron Ingot"),
                1, 20, List.of(remoteInput), true, true, false, Component.empty());
        var view = new CraftView(true, true, 2, powderInput, Component.empty(), false, Component.empty(),
                List.of(entry), List.of());
        var quote = entry.quote(view, 1, true);
        check(quote.enough() && quote.costs().getFirst().backpack() == 2 && quote.costs().getFirst().warehouse() == 7,
                "The preview shows exactly what the plan will deduct");
        check(first.pay() && anInventory.items.getFirst().isEmpty(), "Pay with backpack first and warehouse second");
        check(!second.pay() && anotherInventory.items.getFirst().getCount() == 2,
                "Reject concurrent stale stock before touching the second player's inventory");
        check(warehouse.getAll().isEmpty(), "The first order paid for ingredients and fuel exactly once");
    }

    private static void armory() {
        var team = new TeamData();
        check(ArenaWorld.ArmoryPrize.forTeam(team) == ArenaWorld.ArmoryPrize.NONE, "Inspection gates the progression loot");
        team.objective(null, "inspection_record", 1);
        check(ArenaWorld.ArmoryPrize.forTeam(team) == ArenaWorld.ArmoryPrize.GUNSMITH, "First stage places the workbench");
        team.gunsmithInstalled = true;
        team.migrateManufacturing();
        check(Operations.complete(team, Operations.GUNSMITH)
                && ArenaWorld.ArmoryPrize.forTeam(team) == ArenaWorld.ArmoryPrize.KEY, "An old installed bench advances to the key");

        var unlocked = new TeamData();
        unlocked.cinderUnlocked = true;
        unlocked.migrateManufacturing();
        check(unlocked.gunsmithInstalled && Operations.complete(unlocked, Operations.GUNSMITH)
                && Operations.complete(unlocked, Operations.CINDER), "Old M2 progress completes both quest objectives");
        check(ArenaWorld.ArmoryPrize.forTeam(unlocked) == ArenaWorld.ArmoryPrize.NONE, "M2 unlock ends progression drops");
    }

    private static void brewingRecipeUnlock() {
        var team = new TeamData();
        check(!Manufacturing.available(team, Manufacturing.BREWING_INSTALLED),
                "Night vision recipe stock must wait for base brewing installation");
        team.brewingInstalled = true;
        var loaded = TeamData.load(team.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
        check(Manufacturing.available(loaded, Manufacturing.BREWING_INSTALLED),
                "Installed brewing must unlock the recipe in future raids, including after reloading");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

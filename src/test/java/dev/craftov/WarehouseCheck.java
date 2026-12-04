package dev.craftov;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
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
        migrationPacking();
        archiveBalance();
        System.out.println("Validated slot accounting, minimum migration capacity and Cargo Yard archives.");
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
        var candidates = new ArrayList<YardArchives.Candidate>(30);
        var capacities = List.of(27, 54, 54);
        for (int index = 0; index < LAYERS.size(); index++) {
            var layer = LAYERS.get(index);
            int total = 0;
            for (int roll = 0; roll < 350; roll++) total += slotCapacity(YardArchives.rollSlotDisk(layer, roll));
            check(total == capacities.get(index) * 60, "Layer slot expectation " + layer);
            for (int point = 0; point < 10; point++) {
                candidates.add(new YardArchives.Candidate(new BlockPos(index, 0, point), layer, Rotation.NONE));
            }
        }
        var totals = new HashSet<Integer>();
        var allocations = new HashSet<Integer>();
        int epics = 0;
        for (int seed = 0; seed < 10_000; seed++) {
            var placements = YardArchives.roll(candidates, new Random(seed));
            check(placements.size() >= 15 && placements.size() <= 20, "Archives count limit");
            totals.add(placements.size());
            check(placements.stream().map(YardArchives.Placement::candidate).distinct().count() == placements.size(),
                    "Archive positions must be unique");
            var byLayer = new EnumMap<RaidLayout.Role, Integer>(RaidLayout.Role.class);
            int epicCount = 0;
            for (var placement : placements) {
                byLayer.merge(placement.candidate().role(), 1, Integer::sum);
                if (placement.disk() == YardArchives.Disk.NATIVE) {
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

    private static int slotCapacity(YardArchives.Disk disk) {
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

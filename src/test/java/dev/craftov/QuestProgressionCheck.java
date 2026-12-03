package dev.craftov;

import earth.terrarium.heracles.common.utils.ModUtils.QuestStatus;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;

public final class QuestProgressionCheck {
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        int states = checkReachableStates();
        checkOldSave();
        checkAdvancedLoadTraining();
        System.out.printf("Validated the two-side-job limit across %d reachable states and out-of-order legacy progress.%n",
                states);
    }

    private static int checkReachableStates() {
        var orders = Operations.orders().stream().filter(order -> !order.personal()).toList();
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
            int activeSides = 0;
            for (int i = 0; i < orders.size(); i++) {
                var order = orders.get(i);
                long bit = 1L << i;
                if ((state & bit) != 0 || !Operations.ready(team, order, null)) continue;
                if (order.side()) activeSides++;
                long next = state | bit;
                if (visited.add(next)) queue.add(next);
            }
            require(activeSides <= 2, "More than two active side jobs for state " + state);
        }
        require(visited.contains((1L << orders.size()) - 1), "Some shared quests cannot be completed");
        return visited.size();
    }

    private static void checkOldSave() {
        var team = new TeamData();
        require(Operations.pendingSharedObjectives(team).equals(Set.of("yard_extract")), "Unexpected opening objectives");
        for (String id : Set.of(Operations.OPEN, "line_plan", Operations.WEST, "rail_survey", Operations.BONDED,
                Operations.CINDER, "first_manifest", "mismatched_seal", "lost_property", "loading_test",
                "knocking_east", "catalyst_manual")) {
            finish(team, Operations.order(id));
        }
        require(activeSideIds(team).equals(Set.of("wobbly_stool", "bridge_plates")), "Old completion skipped a prerequisite");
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
        require(activeSideIds(team).equals(Set.of("brew_manual", "old_guns")), "First join did not reopen both branches");
        require(!pending.contains("learn_healing") && Operations.pendingSharedObjectives(team).contains("learn_healing"),
                "A deployment must keep the objectives selected when it was prepared");
    }

    private static Set<String> activeSideIds(TeamData team) {
        return Operations.orders().stream().filter(Operations.Order::side)
                .filter(order -> Operations.ready(team, order, null) && !Operations.complete(team, order, null))
                .map(Operations.Order::id).collect(Collectors.toSet());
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
        finish(team, Operations.order(Operations.CINDER));
        require(Operations.ready(team, third, player), "Load III must open after Cinder Reach unlocks");
        require(!Operations.ready(team, third, teammate), "Load II must be completed personally");
        var porkchops = Operations.objective("carry_3_food");
        require(porkchops.target() == 3 && porkchops.cost().test(new ItemStack(Items.COOKED_PORKCHOP))
                && !porkchops.cost().test(new ItemStack(Items.COOKED_BEEF)), "Load III must require three cooked porkchops");
        finish(team, third, player);
        require(Operations.carryTrainingBonusGrams(team, player) == 25_000, "Load III must grant 25 kg total");
        require(!Operations.ready(team, fourth, player), "Load IV must wait for Frostfield");
        for (String id : List.of("first_manifest", Operations.ARMORY, "cinder_survey", Operations.FINAL)) {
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

    private static void finish(TeamData team, Operations.Order order) {
        finish(team, order, null);
    }

    private static void finish(TeamData team, Operations.Order order, UUID player) {
        for (var objective : order.objectives()) team.objective(player, objective.id(), objective.target());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

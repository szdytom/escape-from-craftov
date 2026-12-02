package dev.craftov;

import earth.terrarium.heracles.common.utils.ModUtils.QuestStatus;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;

public final class QuestProgressionCheck {
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        int states = checkReachableStates();
        checkOldSave();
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

    private static void finish(TeamData team, Operations.Order order) {
        for (var objective : order.objectives()) team.objective(null, objective.id(), objective.target());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

package dev.craftov;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

record DeploymentView(List<Member> members, int squadLimit, boolean cinderUnlocked, boolean snowUnlocked,
                      boolean snowAvailable, RaidDestination activeMap, int progress, List<Task> tasks) {
    record Member(UUID id, String name, boolean ready) {
        private static void write(FriendlyByteBuf buf, Member member) {
            buf.writeUUID(member.id);
            buf.writeUtf(member.name);
            buf.writeBoolean(member.ready);
        }

        private static Member read(FriendlyByteBuf buf) {
            return new Member(buf.readUUID(), buf.readUtf(), buf.readBoolean());
        }
    }

    record Goal(String label, int current, int target) {
        private static void write(FriendlyByteBuf buf, Goal goal) {
            buf.writeUtf(goal.label);
            buf.writeVarInt(goal.current);
            buf.writeVarInt(goal.target);
        }

        private static Goal read(FriendlyByteBuf buf) {
            return new Goal(buf.readUtf(), buf.readVarInt(), buf.readVarInt());
        }
    }

    record Task(RaidDestination map, String title, List<Goal> goals) {
        private static void write(FriendlyByteBuf buf, Task task) {
            buf.writeEnum(task.map);
            buf.writeUtf(task.title);
            buf.writeCollection(task.goals, Goal::write);
        }

        private static Task read(FriendlyByteBuf buf) {
            return new Task(buf.readEnum(RaidDestination.class), buf.readUtf(), buf.readList(Goal::read));
        }
    }

    static List<Task> tasks(TeamData team, Manufacturing manufacturing, UUID player) {
        var tasks = new ArrayList<Task>();
        var recipes = manufacturing.recipes();
        for (var order : Operations.orders()) {
            if (!Operations.ready(team, order, player) || Operations.complete(team, order, player)) continue;
            for (var map : RaidDestination.values()) {
                var goals = new ArrayList<Goal>();
                for (var objective : order.objectives()) {
                    Set<RaidDestination> maps = objective.destinations();
                    boolean attached = maps.contains(map) || maps.isEmpty() && recipes.stream()
                            .anyMatch(recipe -> objective.id().equals(recipe.objective()) && recipe.source().destination == map);
                    if (attached) {
                        goals.add(new Goal("objective.craftov." + objective.id(),
                                Operations.progress(team, order, objective, player), objective.target()));
                    }
                }
                if (goals.stream().anyMatch(goal -> goal.current < goal.target)) {
                    tasks.add(new Task(map, "quest.craftov." + order.id(), List.copyOf(goals)));
                }
            }
        }
        if (Operations.complete(team, Operations.FINAL) && !team.snowExtracted) {
            tasks.add(new Task(RaidDestination.SNOW, "deployment.craftov.snow_first_extract",
                    List.of(new Goal("quest.craftov.snow_supply_unlocked", 0, 1))));
        }
        return List.copyOf(tasks);
    }

    long readyCount() {
        return members.stream().filter(Member::ready).count();
    }

    boolean validSquadSize() {
        return !members.isEmpty() && members.size() <= squadLimit;
    }

    boolean allReady() {
        return validSquadSize() && readyCount() == members.size();
    }

    boolean preparing() {
        return activeMap != null && progress >= 0;
    }

    Component unavailable(RaidDestination map) {
        return unavailable(map, cinderUnlocked, snowUnlocked, snowAvailable);
    }

    static Component unavailable(RaidDestination map, boolean cinderUnlocked, boolean snowUnlocked, boolean snowAvailable) {
        return switch (map) {
            case YARD -> null;
            case CINDER -> cinderUnlocked ? null : text("cinder_hint");
            case SNOW -> !snowUnlocked ? text("snow_hint") : snowAvailable ? null : text("snow_missing");
        };
    }

    static Component text(String key, Object... args) {
        return Component.translatable("deployment.craftov." + key, args);
    }

    void write(FriendlyByteBuf buf) {
        buf.writeCollection(members, Member::write);
        buf.writeVarInt(squadLimit);
        buf.writeBoolean(cinderUnlocked);
        buf.writeBoolean(snowUnlocked);
        buf.writeBoolean(snowAvailable);
        buf.writeNullable(activeMap, FriendlyByteBuf::writeEnum);
        buf.writeVarInt(progress);
        buf.writeCollection(tasks, Task::write);
    }

    static DeploymentView read(FriendlyByteBuf buf) {
        return new DeploymentView(buf.readList(Member::read), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(),
                buf.readBoolean(), buf.readNullable(input -> input.readEnum(RaidDestination.class)), buf.readVarInt(),
                buf.readList(Task::read));
    }
}

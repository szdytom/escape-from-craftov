package dev.craftov;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import earth.terrarium.heracles.api.quests.GroupDisplay;
import earth.terrarium.heracles.api.quests.Quest;
import earth.terrarium.heracles.api.quests.QuestDisplay;
import earth.terrarium.heracles.api.quests.QuestSettings;
import earth.terrarium.heracles.api.quests.defaults.ItemQuestIcon;
import earth.terrarium.heracles.api.tasks.QuestTask;
import earth.terrarium.heracles.api.tasks.QuestTaskType;
import earth.terrarium.heracles.api.tasks.QuestTasks;
import earth.terrarium.heracles.api.tasks.storage.defaults.IntegerTaskStorage;
import earth.terrarium.heracles.common.handlers.pinned.PinnedQuestHandler;
import earth.terrarium.heracles.common.handlers.progress.QuestProgressHandler;
import earth.terrarium.heracles.common.handlers.progress.QuestsProgress;
import earth.terrarium.heracles.common.handlers.quests.QuestHandler;
import earth.terrarium.heracles.common.utils.ModUtils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.joml.Vector2i;

public final class QuestBook {
    private static final String PREFIX = "quest.craftov.";
    private static final int ODYSSEY_VIEW_PADDING = 100;

    private QuestBook() {}

    static void registerTypes() {
        QuestTasks.register(Task.TYPE);
    }

    static void registerPayloads(RegisterPayloadHandlersEvent event, RaidServer game) {
        event.registrar("1").playToServer(Submit.TYPE, Submit.CODEC, (submission, context) -> {
            if (context.player() instanceof ServerPlayer player) game.submitObjective(player, submission.id, submission.choice);
        }).playToClient(Update.TYPE, Update.CODEC, (update, context) -> QuestBookClient.update(update));
    }

    static void install() {
        boolean wasEmpty = QuestHandler.quests().isEmpty();
        for (String group : Operations.GROUPS) {
            var groupOrders = Operations.orders().stream().filter(order -> order.group().equals(group)).toList();
            int maxX = groupOrders.stream().mapToInt(Operations.Order::x).max().orElse(0);
            int maxY = groupOrders.stream().mapToInt(Operations.Order::y).max().orElse(0);
            for (var order : groupOrders) QuestHandler.quests().put(order.questId(), create(order, maxX, maxY));
        }
        var groups = QuestHandler.groups();
        var order = QuestHandler.groupsOrder();
        if (wasEmpty) {
            groups.remove("Main");
            order.remove("Main");
        }
        prioritizeGroups(groups);
        prioritizeGroups(order);
    }

    private static void prioritizeGroups(List<String> groups) {
        groups.removeAll(Operations.GROUPS);
        groups.addAll(0, Operations.GROUPS);
    }

    private static Quest create(Operations.Order order, int maxX, int maxY) {
        // Odyssey offsets the initial view by half its padded bounds.
        var position = new Vector2i(order.x() - maxX - ODYSSEY_VIEW_PADDING,
                order.y() - maxY - ODYSSEY_VIEW_PADDING);
        var display = QuestDisplay.createDefault(new GroupDisplay(order.group(), position));
        display.setTitle(title(order.id()));
        display.setIcon(new ItemQuestIcon(order.icon()));
        Component funds = order.funds() > 0
                ? Component.translatable("quest.craftov.shared_reward", order.funds()) : CommonComponents.EMPTY;
        display.setSubtitle(Component.translatable(PREFIX + order.id() + ".reward", funds));
        Map<String, QuestTask<?, ?, ?>> tasks = new LinkedHashMap<>();
        for (Operations.Objective objective : order.objectives()) {
            tasks.put(objective.id(), new Task(objective.id(), objective.target(), objective.icon(), objective.submits()));
        }
        QuestSettings settings = QuestSettings.createDefault();
        settings.setIndividualProgress(order.personal());
        Set<String> dependencies = order.dependencies().stream().map(Operations.Order::questId).collect(Collectors.toSet());
        return new Quest(display, settings, dependencies, tasks, new LinkedHashMap<>());
    }

    static Component title(String id) {
        return Component.translatable(PREFIX + id);
    }

    static Component objective(String id) {
        return Component.translatable("objective.craftov." + id);
    }

    public static boolean isSideQuest(String questId) {
        var order = Operations.byQuestId(questId);
        return order != null && order.side();
    }

    public static List<String> overview(String questId, QuestDisplay display) {
        var order = Operations.byQuestId(questId);
        if (order == null) return display.description();
        var lines = new ArrayList<String>();
        lines.add("# " + Component.translatable(PREFIX + "overview.objectives").getString());
        for (Operations.Objective task : order.objectives()) {
            lines.add("- " + objective(task.id()).getString());
        }
        if (!order.id().equals(Operations.CINDER) && order.objectives().stream().anyMatch(Operations.Objective::submits)) {
            lines.add(Component.translatable(PREFIX + "overview.at_base").getString());
        }
        lines.add("# " + Component.translatable(PREFIX + "overview.rewards").getString());
        lines.add(display.subtitle().getString());
        return lines;
    }

    public static Quest definition(String questId) {
        var order = Operations.byQuestId(questId);
        return order == null ? null : create(order, 0, 0);
    }

    static Map<String, ModUtils.QuestStatus> statuses(TeamData team, UUID player) {
        var statuses = new LinkedHashMap<String, ModUtils.QuestStatus>();
        for (var order : Operations.orders()) {
            var status = Operations.complete(team, order, player) ? ModUtils.QuestStatus.COMPLETED_CLAIMED
                    : Operations.ready(team, order, player) ? ModUtils.QuestStatus.IN_PROGRESS
                    : ModUtils.QuestStatus.LOCKED;
            statuses.put(order.questId(), status);
        }
        return statuses;
    }

    static void open(TeamData team, ServerPlayer player) {
        sync(team, player, false);
        ModUtils.openGroup(player, Operations.MAIN);
    }

    static void sync(TeamData team, ServerPlayer player, boolean notify) {
        var progresses = QuestProgressHandler.getProgress(player.server, player.getUUID());
        List<String> updates = new ArrayList<>();
        List<String> completed = new ArrayList<>();
        for (Operations.Order order : Operations.orders()) {
            String id = order.questId();
            Quest quest = QuestHandler.get(id);
            if (quest == null) continue;
            var progress = progresses.getProgress(id);
            boolean wasComplete = progress.isComplete();
            boolean changed = false;
            for (var entry : quest.tasks().values()) {
                if (!(entry instanceof Task task)) continue;
                var objective = Operations.objective(task.id);
                if (objective == null) continue;
                int value = Operations.progress(team, order, objective, player.getUUID());
                var state = progress.getTask(task);
                if (state.progress().getAsInt() != value || state.isComplete() != (value >= task.target())) {
                    state.setProgress(IntTag.valueOf(value));
                    state.setComplete(value >= task.target());
                    changed = true;
                }
            }
            progress.setComplete(Operations.complete(team, order, player.getUUID()));
            progresses.progress().put(id, progress);
            if (changed || wasComplete != progress.isComplete()) updates.add(id);
            if (notify && !wasComplete && progress.isComplete()) completed.add(id);
        }
        progresses.completableQuests().updateCompleteQuests(progresses);
        if (!notify || updates.isEmpty()) return;
        var taskData = new CompoundTag();
        for (String id : updates) taskData.put(id, progresses.getProgress(id).save());
        var statuses = new CompoundTag();
        statuses(team, player.getUUID()).forEach((id, status) -> statuses.putString(id, status.name()));
        PacketDistributor.sendToPlayer(player, new Update(taskData, statuses));
        PinnedQuestHandler.syncIfChanged(player, updates);
        for (String id : completed) {
            QuestsProgress.sendOutQuestComplete(earth.terrarium.heracles.api.quests.QuestEntry.of(id, QuestHandler.get(id)), player);
        }
    }

    record Update(CompoundTag tasks, CompoundTag statuses) implements CustomPacketPayload {
        static final Type<Update> TYPE = new Type<>(Craftov.id("objective_update"));
        static final StreamCodec<FriendlyByteBuf, Update> CODEC = StreamCodec.composite(
                ByteBufCodecs.COMPOUND_TAG, Update::tasks, ByteBufCodecs.COMPOUND_TAG, Update::statuses, Update::new);

        @Override
        public Type<Update> type() { return TYPE; }
    }

    record Task(String id, int target, Item icon, boolean submits) implements QuestTask<Integer, NumericTag, Task> {
        static final QuestTaskType<Task> TYPE = new QuestTaskType<>() {
            @Override
            public ResourceLocation id() { return Craftov.id("objective"); }

            @Override
            public MapCodec<Task> codec(String id) {
                return RecordCodecBuilder.mapCodec(instance -> instance.group(
                        RecordCodecBuilder.point(id),
                        Codec.intRange(1, 10000).fieldOf("target").forGetter(Task::target),
                        BuiltInRegistries.ITEM.byNameCodec().fieldOf("icon").forGetter(Task::icon),
                        Codec.BOOL.fieldOf("submits").forGetter(Task::submits)
                ).apply(instance, Task::new));
            }
        };

        boolean choice() { return id.equals("stock_choice"); }

        @Override
        public NumericTag test(QuestTaskType<?> type, NumericTag progress, Integer value) {
            return IntTag.valueOf(value);
        }

        @Override
        public float getProgress(NumericTag progress) { return (float) progress.getAsInt() / target; }
        @Override
        public IntegerTaskStorage storage() { return IntegerTaskStorage.INSTANCE; }
        @Override
        public QuestTaskType<Task> type() { return TYPE; }
    }

    record Submit(String id, int choice) implements CustomPacketPayload {
        static final Type<Submit> TYPE = new Type<>(Craftov.id("submit_objective"));
        static final StreamCodec<FriendlyByteBuf, Submit> CODEC = StreamCodec.ofMember(
                (message, buffer) -> {
                    buffer.writeUtf(message.id, 64);
                    buffer.writeVarInt(message.choice);
                },
                buffer -> new Submit(buffer.readUtf(64), buffer.readVarInt())
        );

        @Override
        public Type<Submit> type() { return TYPE; }
    }
}

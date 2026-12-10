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
import earth.terrarium.heracles.common.utils.ItemValue;
import earth.terrarium.heracles.common.utils.ModUtils;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.function.ToIntFunction;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.joml.Vector2i;

public final class QuestBook {
    private static final String PREFIX = "quest.craftov.";
    private static final int ODYSSEY_VIEW_PADDING = 100;
    private static final String RECIPE_PREFIX = "craftov_recipe/";
    private static final String REGISTERED = "recipe_registered";

    private QuestBook() {}

    static void registerTypes() {
        QuestTasks.register(Task.TYPE);
    }

    static void registerPayloads(RegisterPayloadHandlersEvent event, RaidServer game) {
        event.registrar("1").playToServer(Submit.TYPE, Submit.CODEC, (submission, context) -> {
            if (context.player() instanceof ServerPlayer player) game.submitObjective(player, submission.id, submission.choice);
        }).playToClient(Update.TYPE, Update.CODEC, (update, context) -> QuestBookClient.update(update));
    }

    static void install(Manufacturing manufacturing, TeamData team) {
        boolean wasEmpty = QuestHandler.quests().isEmpty();
        for (String group : Operations.GROUPS) {
            var groupOrders = Operations.orders().stream().filter(order -> order.group().equals(group)).toList();
            int maxX = groupOrders.stream().mapToInt(Operations.Order::x).max().orElse(0);
            int maxY = groupOrders.stream().mapToInt(Operations.Order::y).max().orElse(0);
            for (var order : groupOrders) QuestHandler.quests().put(order.questId(), create(order, maxX, maxY));
        }
        installRecipeQuests(manufacturing, team);
        var groups = QuestHandler.groups();
        var order = QuestHandler.groupsOrder();
        if (wasEmpty) {
            groups.remove("Main");
            order.remove("Main");
        }
        prioritizeGroups(groups);
        prioritizeGroups(order);
    }

    static boolean refreshRecipeQuests(Manufacturing manufacturing, TeamData team) {
        boolean changed = manufacturing.recipes().stream().anyMatch(recipe -> recipe.tracked() && recipe.visible(team)
                && !QuestHandler.quests().containsKey(RECIPE_PREFIX + recipe.id()));
        if (changed) installRecipeQuests(manufacturing, team);
        return changed;
    }

    private static void installRecipeQuests(Manufacturing manufacturing, TeamData team) {
        QuestHandler.quests().keySet().removeIf(QuestBook::isRecipeQuest);
        var grouped = new EnumMap<Manufacturing.Station, List<Manufacturing.Recipe>>(Manufacturing.Station.class);
        for (var recipe : manufacturing.recipes()) {
            if (recipe.tracked() && recipe.visible(team)) {
                grouped.computeIfAbsent(recipe.station(), ignored -> new ArrayList<>()).add(recipe);
            }
        }
        int rows = grouped.values().stream().mapToInt(list -> Math.ceilDiv(list.size(), 6)).sum();
        int row = 0;
        for (var recipes : grouped.values()) {
            for (int i = 0; i < recipes.size(); i++) {
                var recipe = recipes.get(i);
                boolean archiveAttachment = recipe.source() == Manufacturing.Source.ATTACHMENT_ARCHIVES;
                var quest = recipeQuest((i % 6 - 5) * 48 - ODYSSEY_VIEW_PADDING,
                        (row + i / 6 - rows + 1) * 48 - ODYSSEY_VIEW_PADDING,
                        archiveAttachment ? Manufacturing.FIND_RECIPE_IN_ARCHIVES : REGISTERED);
                var display = quest.display();
                display.setTitle(recipe.output().displayName());
                display.setIcon(new ItemQuestIcon(new ItemValue(recipe.outputStack().copyWithCount(1))));
                if (archiveAttachment) {
                    display.setSubtitle(CommonComponents.EMPTY);
                    display.setDescription(List.of(Component.Serializer.toJson(recipe.source().hint(), RegistryAccess.EMPTY)));
                    QuestHandler.quests().put(RECIPE_PREFIX + recipe.id(), quest);
                    continue;
                }
                display.setSubtitle(recipe.station().title());
                var description = new ArrayList<String>();
                description.add(Component.Serializer.toJson(recipe.source().hint(), RegistryAccess.EMPTY));
                if (recipe.basePrice() > 0 && recipe.source() == Manufacturing.Source.BASE) {
                    description.add(Component.Serializer.toJson(Component.translatable(
                            "craftov.craft.base_book", recipe.basePrice()), RegistryAccess.EMPTY));
                }
                if (recipe.fieldPrice() > 0) {
                    var priceHint = recipe.source() == Manufacturing.Source.FIELD_TRADER
                            ? "craftov.craft.guaranteed_field_book" : "craftov.craft.field_book";
                    description.add(Component.Serializer.toJson(Component.translatable(
                            priceHint, recipe.fieldPrice()), RegistryAccess.EMPTY));
                }
                if (recipe.random()) {
                    description.add(Component.Serializer.toJson(Component.translatable(
                            "craftov.craft.random_book"), RegistryAccess.EMPTY));
                }
                if (recipe.requires() != null) {
                    description.add(Component.Serializer.toJson(Component.translatable(
                            "craftov.craft.source_requirement", title(recipe.requires())), RegistryAccess.EMPTY));
                }
                if (recipe.requiresRecipe() != null) {
                    description.add(Component.Serializer.toJson(manufacturing.recipeRequirement(recipe), RegistryAccess.EMPTY));
                }
                display.setDescription(description);
                QuestHandler.quests().put(RECIPE_PREFIX + recipe.id(), quest);
            }
            row += Math.ceilDiv(recipes.size(), 6);
        }
    }

    private static Quest recipeQuest(int x, int y, String objective) {
        var display = QuestDisplay.createDefault(new GroupDisplay(Operations.RECIPES, new Vector2i(x, y)));
        display.setIcon(new ItemQuestIcon(Items.KNOWLEDGE_BOOK));
        var task = new Task(objective, 1, Items.KNOWLEDGE_BOOK, false);
        return new Quest(display, QuestSettings.createDefault(), Set.of(), Map.of(task.id(), task), Map.of());
    }

    static boolean isRecipeQuest(String id) {
        return id.startsWith(RECIPE_PREFIX);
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

    public static MutableComponent groupTitle(String group) {
        return switch (group) {
            case Operations.MAIN -> Component.translatable(PREFIX + "group.main");
            case Operations.SIDE_YARD -> Component.translatable(PREFIX + "group.side_yard");
            case Operations.SIDE_CINDER -> Component.translatable(PREFIX + "group.side_cinder");
            case Operations.SIDE_SNOW -> Component.translatable(PREFIX + "group.side_snow");
            case Operations.FISHING -> Component.translatable(PREFIX + "group.fishing");
            case Operations.RECIPES -> Component.translatable(PREFIX + "group.recipes");
            case Operations.TRAINING -> Component.translatable(PREFIX + "group.training");
            default -> Component.literal(group);
        };
    }

    static Component objective(String id) {
        return Component.translatable("objective.craftov." + id);
    }

    public static boolean isMainQuest(String questId) {
        var order = Operations.byQuestId(questId);
        return order != null && order.group().equals(Operations.MAIN);
    }

    public static boolean isSideQuest(String questId) {
        var order = Operations.byQuestId(questId);
        return order != null && order.side();
    }

    public static boolean isSideBranch(String questId) {
        var order = Operations.byQuestId(questId);
        return order != null && order.sideBranch();
    }

    public static List<String> overview(String questId, QuestDisplay display) {
        if (isRecipeQuest(questId)) {
            return display.description().stream().map(line -> {
                var source = Component.Serializer.fromJson(line, RegistryAccess.EMPTY);
                return source == null ? "" : source.getString();
            }).toList();
        }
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
        String reward = display.subtitle().getString();
        if (!reward.isBlank()) {
            lines.add("# " + Component.translatable(PREFIX + "overview.rewards").getString());
            lines.add(reward);
        }
        return lines;
    }

    public static Quest definition(String questId) {
        if (isRecipeQuest(questId)) return recipeQuest(0, 0, REGISTERED);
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
        for (String id : QuestHandler.quests().keySet()) {
            if (isRecipeQuest(id)) statuses.put(id, recipeLearned(team, id)
                    ? ModUtils.QuestStatus.COMPLETED_CLAIMED : ModUtils.QuestStatus.IN_PROGRESS);
        }
        return statuses;
    }

    static void open(TeamData team, ServerPlayer player) {
        sync(team, player, false);
        ModUtils.openGroup(player, Operations.MAIN);
    }

    static void sync(TeamData team, ServerPlayer player, boolean notify) {
        sync(team, player, notify, false);
    }

    static void sync(TeamData team, ServerPlayer player, boolean notify, boolean definitionsChanged) {
        var progresses = QuestProgressHandler.getProgress(player.server, player.getUUID());
        List<String> updates = new ArrayList<>();
        List<String> completed = new ArrayList<>();
        for (Operations.Order order : Operations.orders()) {
            String id = order.questId();
            boolean complete = Operations.complete(team, order, player.getUUID());
            var quest = QuestHandler.get(id);
            if (quest == null) continue;
            boolean wasComplete = progresses.getProgress(id).isComplete();
            if (syncQuest(progresses, id, quest, complete, task ->
                    Operations.progress(team, order, Operations.objective(task.id()), player.getUUID()))) {
                updates.add(id);
            }
            if (notify && !wasComplete && complete) completed.add(id);
        }
        QuestHandler.quests().forEach((id, quest) -> {
            if (!isRecipeQuest(id)) return;
            boolean complete = recipeLearned(team, id);
            if (syncQuest(progresses, id, quest, complete, task -> complete ? 1 : 0)) updates.add(id);
        });
        progresses.completableQuests().updateCompleteQuests(progresses);
        if (!notify || updates.isEmpty() && !definitionsChanged) return;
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

    private static boolean recipeLearned(TeamData team, String id) {
        return team.learnedRecipes.contains(id.substring(RECIPE_PREFIX.length()));
    }

    private static boolean syncQuest(QuestsProgress progresses, String id, Quest quest, boolean complete,
                                     ToIntFunction<Task> valueFor) {
        var progress = progresses.getProgress(id);
        boolean changed = complete != progress.isComplete();
        for (var entry : quest.tasks().values()) {
            if (!(entry instanceof Task task)) continue;
            int value = valueFor.applyAsInt(task);
            var state = progress.getTask(task);
            if (state.progress().getAsInt() != value || state.isComplete() != (value >= task.target())) {
                state.setProgress(IntTag.valueOf(value));
                state.setComplete(value >= task.target());
                changed = true;
            }
        }
        progress.setComplete(complete);
        progresses.progress().put(id, progress);
        return changed;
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

package dev.craftov;

import com.teamresourceful.resourcefullib.client.scissor.ScissorBoxStack;
import earth.terrarium.heracles.Heracles;
import earth.terrarium.heracles.api.client.DisplayWidget;
import earth.terrarium.heracles.api.client.WidgetUtils;
import earth.terrarium.heracles.api.client.theme.QuestScreenTheme;
import earth.terrarium.heracles.api.tasks.client.QuestTaskWidgets;
import earth.terrarium.heracles.client.handlers.ClientQuests;
import earth.terrarium.heracles.client.ui.quest.AbstractQuestScreen;
import earth.terrarium.heracles.client.ui.quests.AbstractQuestsScreen;
import earth.terrarium.heracles.common.handlers.progress.QuestProgress;
import earth.terrarium.heracles.common.handlers.progress.TaskProgress;
import earth.terrarium.heracles.common.menus.quests.QuestsContent;
import earth.terrarium.heracles.common.utils.ModUtils;
import java.util.HashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NumericTag;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
final class QuestBookClient {
    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            // The published NeoForge 2.0.3 build does not set a client registry supplier.
            Heracles.setRegistryAccess(() -> {
                var client = Minecraft.getInstance();
                var connection = client.getConnection();
                if (connection != null) return connection.registryAccess();
                return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
            });
            QuestTaskWidgets.register(QuestBook.Task.TYPE,
                    (quest, task, progress, status) -> new Widget(task, progress, status));
        });
    }

    static void update(QuestBook.Update update) {
        var progress = new HashMap<String, QuestProgress>();
        for (String id : update.tasks().getAllKeys()) {
            ClientQuests.getQuest(id).ifPresent(quest ->
                    progress.put(id, new QuestProgress(quest, update.tasks().getCompound(id))));
        }
        ClientQuests.mergeProgress(progress);
        var statuses = new HashMap<String, ModUtils.QuestStatus>();
        for (String id : update.statuses().getAllKeys()) {
            statuses.put(id, ModUtils.QuestStatus.valueOf(update.statuses().getString(id)));
        }
        ClientQuests.syncGroup(new QuestsContent("", statuses, false));
        var client = Minecraft.getInstance();
        if (client.screen instanceof AbstractQuestsScreen tree) {
            tree.content.quests().putAll(statuses);
            tree.init(client, tree.width, tree.height);
        } else if (client.screen instanceof AbstractQuestScreen detail) {
            detail.content().quests().putAll(statuses);
            detail.updateProgress();
        }
    }

    @SubscribeEvent
    static void openTree(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof AbstractQuestsScreen tree)) return;
        for (var order : Operations.orders()) {
            String id = order.questId();
            ClientQuests.getStatus(id).ifPresent(status -> tree.content.quests().replace(id, status));
        }
    }

    private record Widget(QuestBook.Task task, TaskProgress<NumericTag> progress,
                          ModUtils.QuestStatus status) implements DisplayWidget {
        private static final Component SUBMIT = Component.translatable("quest.craftov.submit");

        @Override
        public void render(GuiGraphics graphics, ScissorBoxStack scissor, int x, int y, int width,
                           int mouseX, int mouseY, boolean hovered, float tick) {
            var font = Minecraft.getInstance().font;
            graphics.renderItem(task.icon().getDefaultInstance(), x + 9, y + 8);
            var lines = font.split(QuestBook.objective(task.id()), Math.max(50, width - 43));
            for (int i = 0; i < lines.size(); i++) {
                graphics.drawString(font, lines.get(i), x + 33, y + 6 + i * font.lineHeight,
                        QuestScreenTheme.getTaskTitle(), false);
            }
            int bottom = y + getHeight(width);
            WidgetUtils.drawProgressBar(graphics, x + 33, bottom - 8, x + width - 5, bottom - 5, task, progress);
            var count = Component.literal(progress.progress().getAsInt() + " / " + task.target());
            graphics.drawString(font, count, x + 33, bottom - 20, QuestScreenTheme.getTaskDescription(), false);
            if (active()) {
                int right = width - 8;
                if (task.choice()) {
                    button(graphics, x, bottom, right, mouseX, mouseY, Component.literal("SRO"));
                    button(graphics, x, bottom, right - 34, mouseX, mouseY, Component.literal("RMR"));
                } else {
                    button(graphics, x, bottom, right, mouseX, mouseY, SUBMIT);
                }
            }
        }

        private static void button(GuiGraphics graphics, int x, int bottom, int right, int mouseX, int mouseY,
                                   Component text) {
            var font = Minecraft.getInstance().font;
            int left = x + right - font.width(text);
            boolean hovered = mouseX >= left && mouseX <= x + right && mouseY >= bottom - 21 && mouseY <= bottom - 11;
            graphics.drawString(font, text, left, bottom - 20, hovered ? 0xFFFFD68A : 0xFFF2B558, false);
        }

        private boolean active() {
            return status == ModUtils.QuestStatus.IN_PROGRESS && !progress.isComplete()
                    && (task.submits() || task.choice());
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button, int width) {
            if (button != 0 || !active() || mouseY < getHeight(width) - 21 || mouseY > getHeight(width) - 11) return false;
            int right = width - 8;
            int choice = 0;
            if (task.choice()) {
                if (over(mouseX, right, Component.literal("SRO"))) choice = 2;
                else if (over(mouseX, right - 34, Component.literal("RMR"))) choice = 1;
                else return false;
            } else if (!over(mouseX, right, SUBMIT)) {
                return false;
            }
            PacketDistributor.sendToServer(new QuestBook.Submit(task.id(), choice));
            return true;
        }

        private static boolean over(double x, int right, Component text) {
            return x >= right - Minecraft.getInstance().font.width(text) && x <= right;
        }

        @Override
        public int getHeight(int width) {
            var font = Minecraft.getInstance().font;
            return Math.max(40, 29 + font.wordWrapHeight(QuestBook.objective(task.id()).getString(), Math.max(50, width - 43)));
        }
    }
}

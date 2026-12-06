package dev.craftov;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import static dev.craftov.DeploymentView.text;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
final class DeploymentScreen extends AbstractContainerScreen<DeploymentMenu> {
    private static final int FRAME = 0xff192830;
    private static final int ROW = 0xff253943;
    private static final int HOVER = 0xff354d57;
    private static final int PAPER = 0xffe4dac6;
    private static final int INK = 0xff25404a;
    private static final int MUTE = 0xffb4c3c7;
    private static final int TEAL = 0xff70c7b7;
    private static final int RULE = 0xffaba99b;
    private static final int AMBER = 0xffecc78c;
    private static final int ERROR = 0xffffae99;

    private static final int GAP = 7;
    private static final int TOP = 29;
    private static final int MAP_STEP = 47;
    private static final int HERO_HEIGHT = 88;
    private static final int TASK_TOP = 122;
    private static final int TASK_LIST = 140;
    private static final int TASK_HEIGHT = 14;
    private static final int TASK_ROWS = 3;
    private static final int MEMBER_TOP = 29;
    private static final int MEMBER_HEIGHT = 27;
    private static final int MEMBER_ROWS = 4;
    private static final int BOTTOM = 191;
    private static final int ACTION_WIDTH = 112;

    private final EnumMap<RaidDestination, MapButton> maps = new EnumMap<>(RaidDestination.class);
    private final EnumSet<RaidDestination> previews = EnumSet.noneOf(RaidDestination.class);
    private final ItemStack mapIcon = new ItemStack(Items.MAP);
    private RaidDestination selected;
    private RaidDestination shown;
    private DeploymentView view;
    private List<DeploymentView.Task> tasks = List.of();
    private int taskOffset;
    private int memberOffset;

    private int mapWidth;
    private int detailX;
    private int detailWidth;
    private int squadX;
    private int squadWidth;
    private PanelButton tasksBack;
    private PanelButton tasksNext;
    private PanelButton membersBack;
    private PanelButton membersNext;
    private PanelButton ready;
    private PanelButton depart;

    private DeploymentScreen(DeploymentMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 224;
    }

    @SubscribeEvent
    static void register(RegisterMenuScreensEvent event) {
        event.register(DeploymentMenu.TYPE.get(), DeploymentScreen::new);
    }

    @Override
    protected void init() {
        imageWidth = Math.min(364, width - 12);
        super.init();
        mapWidth = imageWidth >= 340 ? 87 : 76;
        squadWidth = imageWidth >= 340 ? 96 : 85;
        detailX = GAP * 2 + mapWidth;
        squadX = imageWidth - GAP - squadWidth;
        detailWidth = squadX - GAP - detailX;

        maps.clear();
        previews.clear();
        for (var map : RaidDestination.values()) {
            var button = new MapButton(map);
            maps.put(map, addRenderableWidget(button));
            if (minecraft.getResourceManager().getResource(texture(map)).isPresent()) previews.add(map);
        }
        tasksBack = button(squadX - GAP - 31, TASK_TOP + 3, 12, 12, Component.literal("‹"), false,
                () -> taskOffset = page(taskOffset, -TASK_ROWS, tasks.size(), TASK_ROWS));
        tasksNext = button(squadX - GAP - 17, TASK_TOP + 3, 12, 12, Component.literal("›"), false,
                () -> taskOffset = page(taskOffset, TASK_ROWS, tasks.size(), TASK_ROWS));
        membersBack = button(squadX + squadWidth - 29, 137, 13, 13, Component.literal("‹"), false,
                () -> memberOffset = page(memberOffset, -MEMBER_ROWS, view.members().size(), MEMBER_ROWS));
        membersNext = button(squadX + squadWidth - 13, 137, 13, 13, Component.literal("›"), false,
                () -> memberOffset = page(memberOffset, MEMBER_ROWS, view.members().size(), MEMBER_ROWS));
        ready = button(squadX, 154, squadWidth, 20, text("mark_ready"), false, () ->
                menu.send(ownReady() ? DeploymentMenu.Action.UNREADY : DeploymentMenu.Action.READY, null));
        depart = button(imageWidth - GAP - ACTION_WIDTH, BOTTOM + 5, ACTION_WIDTH, 23, text("depart"), true, () -> {
            if (view == null) return;
            if (view.activeMap() != null) menu.send(DeploymentMenu.Action.OBSERVE, null);
            else if (selected != null) menu.send(DeploymentMenu.Action.LAUNCH, selected);
        });
        tasksBack.setTooltip(Tooltip.create(text("previous_tasks")));
        tasksNext.setTooltip(Tooltip.create(text("next_tasks")));
        membersBack.setTooltip(Tooltip.create(text("previous_members")));
        membersNext.setTooltip(Tooltip.create(text("next_members")));
        view = null;
        update();
    }

    private PanelButton button(int x, int y, int w, int h, Component label, boolean primary, Runnable action) {
        return addRenderableWidget(new PanelButton(leftPos + x, topPos + y, w, h, label, primary, action));
    }

    private void select(RaidDestination map) {
        if (selected == map) return;
        selected = map;
        taskOffset = 0;
        menu.clearProblem();
        update();
    }

    private void update() {
        var incoming = menu.view();
        var map = selected != null ? selected : incoming != null && incoming.activeMap() != null
                ? incoming.activeMap() : RaidDestination.YARD;
        if (view != incoming || shown != map) {
            shown = map;
            view = incoming;
            tasks = view == null ? List.of() : view.tasks().stream().filter(task -> task.map() == map).toList();
            taskOffset = page(taskOffset, 0, tasks.size(), TASK_ROWS);
            memberOffset = page(memberOffset, 0, view == null ? 0 : view.members().size(), MEMBER_ROWS);
            for (var entry : maps.entrySet()) {
                var reason = view == null ? null : view.unavailable(entry.getKey());
                entry.getValue().setTooltip(reason == null ? null : Tooltip.create(reason));
                entry.getValue().setMessage(reason == null ? entry.getKey().title()
                        : text("locked", entry.getKey().title()));
            }
        }
        int players = view == null ? 0 : view.members().size();
        for (var button : maps.values()) button.active = view != null;
        tasksBack.visible = tasksNext.visible = tasks.size() > TASK_ROWS;
        tasksBack.active = taskOffset > 0;
        tasksNext.active = taskOffset + TASK_ROWS < tasks.size();
        membersBack.visible = membersNext.visible = players > MEMBER_ROWS;
        membersBack.active = memberOffset > 0;
        membersNext.active = memberOffset + MEMBER_ROWS < players;
        boolean idle = view != null && view.activeMap() == null;
        ready.visible = idle;
        ready.active = idle && !menu.awaiting();
        ready.setMessage(text(ownReady() ? "unmark_ready" : "mark_ready"));
        depart.active = view != null && !menu.awaiting() && (idle
                ? selected != null && view.unavailable(selected) == null && view.allReady()
                : !view.preparing());
        depart.setMessage(view == null || idle ? text("depart")
                : view.preparing() ? text("progress_button", view.progress()) : text("observe_button"));
    }

    private boolean ownReady() {
        return view != null && view.members().stream()
                .anyMatch(member -> member.id().equals(minecraft.player.getUUID()) && member.ready());
    }

    private static int page(int offset, int delta, int size, int visibleRows) {
        int lastPage = Math.max(0, (size - 1) / visibleRows * visibleRows);
        return Math.clamp(offset + delta, 0, lastPage);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        update();
        super.render(graphics, mouseX, mouseY, partialTick);
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        if (x >= detailX && x < detailX + detailWidth && y >= TASK_LIST && y < TASK_LIST + TASK_ROWS * TASK_HEIGHT) {
            int index = taskOffset + (y - TASK_LIST) / TASK_HEIGHT;
            if (index < tasks.size()) renderTaskTooltip(graphics, mouseX, mouseY, tasks.get(index));
        } else if (view != null && x >= squadX && x < squadX + squadWidth
                && y >= MEMBER_TOP && y < MEMBER_TOP + MEMBER_ROWS * MEMBER_HEIGHT) {
            int index = memberOffset + (y - MEMBER_TOP) / MEMBER_HEIGHT;
            if (index < view.members().size()) {
                var member = view.members().get(index);
                if (font.width(member.name()) > squadWidth - 29) {
                    graphics.renderTooltip(font, Component.literal(member.name()), mouseX, mouseY);
                }
            }
        } else if (x >= GAP && x < imageWidth - GAP * 2 - ACTION_WIDTH && y >= BOTTOM && y < imageHeight
                && font.split(status(), imageWidth - GAP * 3 - ACTION_WIDTH).size() > 2) {
            graphics.renderTooltip(font, font.split(status(), Math.min(240, width - 20)), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float tick, int mouseX, int mouseY) {
        fill(graphics, 0, 0, imageWidth, imageHeight, FRAME);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, HOVER);
        fill(graphics, GAP, 8, GAP + 2, 18, TEAL);
        label(graphics, title, GAP + 7, 9, imageWidth - 24, PAPER);
        fill(graphics, GAP, 23, imageWidth - GAP, 24, HOVER);
        renderHero(graphics);
        renderTasks(graphics, mouseX - leftPos, mouseY - topPos);
        renderSquad(graphics);
        fill(graphics, GAP, BOTTOM, imageWidth - GAP, BOTTOM + 1, HOVER);
        var status = status();
        wrapped(graphics, status, GAP, BOTTOM + 7, imageWidth - GAP * 3 - ACTION_WIDTH, 2,
                menu.problem() != null ? ERROR : MUTE);
        if (view != null && view.preparing()) {
            int end = GAP + (imageWidth - GAP * 3 - ACTION_WIDTH) * view.progress() / 100;
            fill(graphics, GAP, imageHeight - 5, end, imageHeight - 4, TEAL);
        }
    }

    private void renderHero(GuiGraphics graphics) {
        int tint = switch (shown) {
            case YARD -> 0xff273d38;
            case CINDER -> 0xff49302c;
            case SNOW -> 0xff344859;
        };
        fill(graphics, detailX, TOP, detailX + detailWidth, TOP + HERO_HEIGHT, tint);
        boolean hasPreview = previews.contains(shown);
        if (hasPreview) {
            int pictureWidth = Math.min(detailWidth - 2, 70 * 768 / 400);
            int pictureHeight = pictureWidth * 400 / 768;
            int x = leftPos + detailX + (detailWidth - pictureWidth) / 2;
            int y = topPos + TOP + (69 - pictureHeight) / 2;
            graphics.blit(texture(shown), x, y, pictureWidth, pictureHeight, 0f, 0f, 768, 400, 768, 400);
        } else {
            graphics.renderItem(mapIcon, leftPos + detailX + (detailWidth - 16) / 2, topPos + TOP + 21);
            var missing = text("preview_unavailable");
            label(graphics, missing, detailX + Math.max(4, (detailWidth - font.width(missing)) / 2), TOP + 43,
                    detailWidth - 8, MUTE);
        }
        fill(graphics, detailX, TOP + 70, detailX + detailWidth, TOP + HERO_HEIGHT, ROW);
        label(graphics, shown.title(), detailX + 6, TOP + 75, detailWidth - 12, PAPER);
        graphics.renderOutline(leftPos + detailX, topPos + TOP, detailWidth, HERO_HEIGHT, HOVER);
    }

    private void renderTasks(GuiGraphics graphics, int mouseX, int mouseY) {
        fill(graphics, detailX, TASK_TOP, detailX + detailWidth, BOTTOM - 4, PAPER);
        label(graphics, text("active_tasks"), detailX + 6, TASK_TOP + 5,
                detailWidth - 12 - (tasks.size() > TASK_ROWS ? 29 : 0), INK);
        fill(graphics, detailX + 5, TASK_LIST - 2, detailX + detailWidth - 5, TASK_LIST - 1, RULE);
        if (tasks.isEmpty()) {
            wrapped(graphics, text(view == null ? "loading" : "no_active_tasks"),
                    detailX + 6, TASK_LIST + 4, detailWidth - 12, 3, INK);
        }
        for (int index = taskOffset; index < Math.min(tasks.size(), taskOffset + TASK_ROWS); index++) {
            var task = tasks.get(index);
            int y = TASK_LIST + (index - taskOffset) * TASK_HEIGHT;
            if (mouseX >= detailX && mouseX < detailX + detailWidth && mouseY >= y && mouseY < y + TASK_HEIGHT) {
                fill(graphics, detailX + 3, y, detailX + detailWidth - 3, y + TASK_HEIGHT, 0xffd3c9b5);
            }
            int current = task.goals().stream().mapToInt(goal -> Math.min(goal.current(), goal.target())).sum();
            int target = task.goals().stream().mapToInt(DeploymentView.Goal::target).sum();
            String count = current + "/" + target;
            int countWidth = font.width(count);
            label(graphics, Component.translatable(task.title()), detailX + 6, y + 3, detailWidth - 16 - countWidth, INK);
            label(graphics, Component.literal(count), detailX + detailWidth - 6 - countWidth, y + 3, countWidth, INK);
        }
    }

    private void renderTaskTooltip(GuiGraphics graphics, int mouseX, int mouseY, DeploymentView.Task task) {
        var lines = new ArrayList<FormattedCharSequence>();
        int limit = Math.min(240, width - 20);
        lines.addAll(font.split(Component.translatable(task.title()).withColor(TEAL), limit));
        for (var goal : task.goals()) {
            lines.addAll(font.split(text("goal_progress", Math.min(goal.current(), goal.target()), goal.target(),
                    Component.translatable(goal.label())), limit));
        }
        graphics.renderTooltip(font, lines, mouseX, mouseY);
    }

    private void renderSquad(GuiGraphics graphics) {
        var heading = view == null ? text("squad_heading") : text("squad_counts", view.readyCount(), view.members().size());
        label(graphics, heading, squadX, 9, squadWidth, view != null && view.allReady() ? TEAL : PAPER);
        if (view == null) return;
        for (int index = memberOffset; index < Math.min(view.members().size(), memberOffset + MEMBER_ROWS); index++) {
            var member = view.members().get(index);
            int y = MEMBER_TOP + (index - memberOffset) * MEMBER_HEIGHT;
            fill(graphics, squadX, y, squadX + squadWidth, y + 24, ROW);
            int color = member.ready() ? TEAL : AMBER;
            fill(graphics, squadX, y, squadX + 2, y + 24, color);
            var playerInfo = minecraft.player.connection.getPlayerInfo(member.id());
            var skin = playerInfo == null ? DefaultPlayerSkin.get(member.id()) : playerInfo.getSkin();
            PlayerFaceRenderer.draw(graphics, skin, leftPos + squadX + 5, topPos + y + 4, 16);
            label(graphics, Component.literal(member.name()), squadX + 25, y + 3, squadWidth - 29, PAPER);
            label(graphics, text(member.ready() ? "ready" : "not_ready"), squadX + 25, y + 13, squadWidth - 29, color);
        }
    }

    private Component status() {
        if (menu.awaiting()) return text("sending");
        if (menu.problem() != null) return menu.problem();
        if (view == null) return text("loading");
        if (view.preparing()) return text("preparing_stay", view.activeMap().title());
        if (view.activeMap() != null) return text("raid_active", view.activeMap().title());
        if (selected == null) return text("choose_map");
        var reason = view.unavailable(selected);
        if (reason != null) return reason;
        if (!view.validSquadSize()) return text("squad_size", view.squadLimit());
        if (!view.allReady()) return text("squad");
        return text("depart_to", selected.title());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0 || view == null) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        double x = mouseX - leftPos;
        double y = mouseY - topPos;
        int direction = scrollY > 0 ? -1 : 1;
        if (x >= detailX && x < detailX + detailWidth && y >= TASK_TOP && y < BOTTOM) {
            taskOffset = page(taskOffset, direction * TASK_ROWS, tasks.size(), TASK_ROWS);
            return true;
        }
        if (x >= squadX && x < squadX + squadWidth && y >= MEMBER_TOP && y < 152) {
            memberOffset = page(memberOffset, direction * MEMBER_ROWS, view.members().size(), MEMBER_ROWS);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    private static ResourceLocation texture(RaidDestination map) {
        return Craftov.id("textures/gui/deployment/" + map.dimension.location().getPath() + ".png");
    }

    private void fill(GuiGraphics graphics, int x, int y, int right, int bottom, int color) {
        graphics.fill(leftPos + x, topPos + y, leftPos + right, topPos + bottom, color);
    }

    private void label(GuiGraphics graphics, Component value, int x, int y, int maxWidth, int color) {
        graphics.drawString(font, shortened(value, maxWidth), leftPos + x, topPos + y, color, false);
    }

    private String shortened(Component value, int maxWidth) {
        if (font.width(value) <= maxWidth) return value.getString();
        return font.plainSubstrByWidth(value.getString(), Math.max(0, maxWidth - font.width("…"))) + "…";
    }

    private void wrapped(GuiGraphics graphics, Component value, int x, int y, int maxWidth, int maxLines, int color) {
        var lines = font.split(value, maxWidth);
        for (int i = 0; i < Math.min(lines.size(), maxLines); i++) {
            graphics.drawString(font, lines.get(i), leftPos + x, topPos + y + i * 10, color, false);
        }
    }

    private final class MapButton extends Button {
        private final RaidDestination map;

        private MapButton(RaidDestination map) {
            super(leftPos + GAP, topPos + TOP + map.ordinal() * MAP_STEP, mapWidth, MAP_STEP - 4,
                    map.title(), ignored -> select(map), DEFAULT_NARRATION);
            this.map = map;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
            int x = getX() - leftPos;
            int y = getY() - topPos;
            boolean picked = map == selected;
            boolean locked = view != null && view.unavailable(map) != null;
            fill(graphics, x, y, x + getWidth(), y + getHeight(), picked || isHoveredOrFocused() ? HOVER : ROW);
            if (picked) fill(graphics, x, y, x + 2, y + getHeight(), TEAL);
            if (isFocused()) graphics.renderOutline(getX(), getY(), getWidth(), getHeight(), TEAL);
            label(graphics, Component.literal("M" + (map.ordinal() + 1)), x + 7, y + 6, 20, picked ? TEAL : MUTE);
            if (locked) {
                var badge = text("map_locked");
                label(graphics, badge, x + getWidth() - font.width(badge) - 5, y + 6, getWidth() - 25, AMBER);
            }
            wrapped(graphics, map.title(), x + 7, y + 20, getWidth() - 13, 2, PAPER);
        }
    }

    private final class PanelButton extends Button {
        private final boolean primary;

        private PanelButton(int x, int y, int w, int h, Component label, boolean primary, Runnable action) {
            super(x, y, w, h, label, ignored -> action.run(), DEFAULT_NARRATION);
            this.primary = primary;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
            boolean highlight = active && isHoveredOrFocused();
            int color = active && primary ? (highlight ? 0xff94ded1 : TEAL) : highlight ? HOVER : ROW;
            graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), color);
            graphics.renderOutline(getX(), getY(), getWidth(), getHeight(), highlight ? TEAL : HOVER);
            String label = shortened(getMessage(), getWidth() - 4);
            graphics.drawString(font, label, getX() + (getWidth() - font.width(label)) / 2,
                    getY() + (getHeight() - 8) / 2, active ? (primary ? FRAME : PAPER) : MUTE, false);
        }
    }
}

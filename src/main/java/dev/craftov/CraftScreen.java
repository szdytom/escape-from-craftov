package dev.craftov;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
final class CraftScreen extends AbstractContainerScreen<CraftMenu> {
    private static final int FRAME = 0xff192830;
    private static final int ROW = 0xff253943;
    private static final int SELECTED = 0xff354d57;
    private static final int PAPER = 0xffe4dac6;
    private static final int INK = 0xff25404a;
    private static final int MUTE = 0xffb4c3c7;
    private static final int TEAL = 0xff70c7b7;
    private static final int RULE = 0xffaba99b;
    private static final int SHORT = 0xffa22f28;
    private static final int ERROR = 0xffffae99;

    private static final int LEFT = 10;
    private static final int LIST_WIDTH = 132;
    private static final int DETAIL = 148;
    private static final int RIGHT = 298;
    private static final int LIST_TOP = 88;
    private static final int ROW_HEIGHT = 20;
    private static final int ROWS = 5;
    private static final int MATERIAL_TOP = 108;
    private static final int MATERIAL_HEIGHT = 13;
    private static final int MATERIAL_ROWS = 5;
    private static final List<Manufacturing.Station> STATIONS = List.of(
            Manufacturing.Station.WORKBENCH, Manufacturing.Station.BREWING, Manufacturing.Station.GUNSMITH);

    private CraftView view;
    private List<CraftView.Entry> recipes = List.of();
    private List<CraftView.Job> jobs = List.of();
    private String recipeId;
    private UUID orderId;
    private boolean queue;
    private boolean showLocked;
    private boolean useWarehouse = true;
    private boolean awaiting;
    private int response;
    private int filter;
    private int listOffset;
    private int materialOffset;
    private String query = "";
    private String count = "1";

    private Button craftTab;
    private Button queueTab;
    private Button station;
    private Button locked;
    private Button remote;
    private Button previous;
    private Button next;
    private Button minus;
    private Button plus;
    private Button max;
    private Button submit;
    private Button install;
    private EditBox search;
    private EditBox quantity;

    private CraftScreen(CraftMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 308;
        imageHeight = 232;
    }

    @SubscribeEvent
    static void register(RegisterMenuScreensEvent event) {
        event.register(CraftMenu.TYPE.get(), CraftScreen::new);
    }

    @Override
    protected void init() {
        super.init();
        craftTab = button(10, 22, 63, tr("craft"), () -> switchTab(false));
        queueTab = button(76, 22, 63, tr("queue"), () -> switchTab(true));
        remote = button(148, 22, 150, tr("remote"), () -> {
            useWarehouse = !useWarehouse;
            clampMaterialOffset();
        });
        search = addRenderableWidget(new EditBox(font, leftPos + LEFT, topPos + 44, LIST_WIDTH, 18, tr("search")));
        search.setHint(tr("search"));
        search.setMaxLength(64);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            listOffset = 0;
            applyFilter();
        });
        station = button(LEFT, 66, 60, tr("all"), this::nextStation);
        locked = button(72, 66, 70, tr("learned"), () -> {
            showLocked = !showLocked;
            listOffset = 0;
            applyFilter();
        });
        previous = button(106, 193, 17, Component.literal("‹"), () -> scroll(-ROWS));
        next = button(125, 193, 17, Component.literal("›"), () -> scroll(ROWS));
        install = button(10, 193, 94, tr("install_brewing"), () -> {
            awaiting = true;
            menu.install();
        });
        minus = button(153, 66, 19, Component.literal("−"), () -> changeCount(-1));
        quantity = addRenderableWidget(new EditBox(font, leftPos + 174, topPos + 66, 26, 18, tr("batches")));
        quantity.setMaxLength(2);
        quantity.setFilter(value -> value.chars().allMatch(c -> c >= '0' && c <= '9'));
        quantity.setValue(count);
        quantity.setResponder(value -> {
            count = value;
            clampMaterialOffset();
        });
        plus = button(202, 66, 19, Component.literal("+"), () -> changeCount(1));
        max = button(223, 66, 70, tr("maximum"), () -> {
            var entry = selectedRecipe();
            if (entry != null) setCount(Math.max(1, entry.max(view, remoteEnabled())));
        });
        submit = button(153, 193, 140, tr("make"), this::submit);
    }

    private Button button(int x, int y, int size, Component label, Runnable action) {
        return addRenderableWidget(Button.builder(label, ignored -> action.run())
                .bounds(leftPos + x, topPos + y, size, 18).build());
    }

    private void switchTab(boolean showQueue) {
        queue = showQueue;
        listOffset = 0;
        setFocused(null);
        applyFilter();
    }

    private void nextStation() {
        filter = (filter + 1) % (view.base() ? STATIONS.size() + 1 : 2);
        listOffset = 0;
        applyFilter();
    }

    private void applyFilter() {
        if (view == null) return;
        var selectedStation = filter == 0 ? null : STATIONS.get(filter - 1);
        String term = query.strip().toLowerCase(Locale.ROOT);
        recipes = view.recipes().stream().filter(entry -> selectedStation == null || selectedStation == entry.station())
                .filter(entry -> showLocked || entry.learned())
                .filter(entry -> term.isEmpty() || entry.id().contains(term)
                        || entry.name().getString().toLowerCase(Locale.ROOT).contains(term)).toList();
        jobs = view.jobs().stream().filter(job -> selectedStation == null || selectedStation == job.station()).toList();
        if (recipes.stream().noneMatch(entry -> entry.id().equals(recipeId))) {
            selectRecipe(recipes.isEmpty() ? null : recipes.getFirst());
        }
        if (jobs.stream().noneMatch(job -> job.id().equals(orderId))) {
            orderId = jobs.isEmpty() ? null : jobs.getFirst().id();
        }
        scroll(0);
    }

    private void update() {
        if (view != menu.view()) {
            view = menu.view();
            applyFilter();
            clampMaterialOffset();
        }
        if (response != menu.response()) {
            response = menu.response();
            awaiting = false;
        }
    }

    private CraftView.Entry selectedRecipe() {
        return view == null ? null : view.recipe(recipeId);
    }

    private CraftView.Job selectedJob() {
        for (var job : jobs) if (job.id().equals(orderId)) return job;
        return null;
    }

    private void refreshWidgets() {
        var recipe = selectedRecipe();
        var job = selectedJob();
        boolean ready = view != null;
        boolean enabled = ready && !awaiting;
        craftTab.active = enabled && queue;
        queueTab.active = enabled && !queue;
        remote.visible = ready && view.base() && !queue;
        remote.active = enabled && view.warehouse();
        remote.setMessage(tr(!ready || !view.warehouse() ? "remote_offline" : useWarehouse ? "remote" : "backpack_only"));
        search.visible = !queue;
        station.active = enabled && view.base();
        station.setMessage(filter == 0 ? tr("all") : tr(STATIONS.get(filter - 1).key() + "_short"));
        locked.visible = !queue;
        locked.active = enabled;
        locked.setMessage(tr(showLocked ? "all_recipes" : "learned"));
        previous.active = enabled && listOffset > 0;
        next.active = enabled && listOffset + ROWS < (queue ? jobs.size() : recipes.size());
        install.visible = ready && !queue && view.canInstall();
        install.active = enabled;
        quantity.visible = !queue && recipe != null;
        quantity.setEditable(!awaiting);
        for (Button control : List.of(minus, plus, max)) {
            control.visible = quantity.visible;
            control.active = enabled && recipe != null && recipe.learned() && recipe.installed() && !recipe.full();
        }
        submit.visible = queue ? job != null && job.mine() && job.seconds() == 0 : recipe != null;
        submit.active = enabled && (queue ? submit.visible : canCraft(recipe));
        submit.setMessage(tr(queue ? "claim" : recipe != null && recipe.ticks() > 0 ? "enqueue" : "make"));
    }

    private boolean remoteEnabled() { return useWarehouse && view != null && view.base() && view.warehouse(); }

    private int batches() {
        return count.isEmpty() ? 0 : Integer.parseInt(count);
    }

    private void setCount(int value) {
        quantity.setValue(Integer.toString(value));
    }

    private void changeCount(int delta) {
        setCount(Math.clamp(batches() + delta, 1, CraftView.MAX_BATCHES));
    }

    private boolean canCraft(CraftView.Entry entry) {
        int batches = batches();
        return entry != null && entry.learned() && entry.installed() && !entry.full()
                && batches >= 1 && batches <= CraftView.MAX_BATCHES && entry.quote(view, batches, remoteEnabled()).enough();
    }

    private void submit() {
        if (queue) {
            var job = selectedJob();
            if (job == null || !job.mine() || job.seconds() > 0) return;
            awaiting = true;
            menu.claim(job.id());
        } else {
            var entry = selectedRecipe();
            if (!canCraft(entry)) return;
            awaiting = true;
            menu.craft(entry.id(), batches(), remoteEnabled(), entry.quote(view, batches(), remoteEnabled()));
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
        update();
        refreshWidgets();
        super.render(graphics, mouseX, mouseY, tick);
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        var material = materialTooltip(x, y);
        if (!material.isEmpty()) {
            graphics.renderComponentTooltip(font, material, mouseX, mouseY);
        } else {
            ItemStack hovered = hoveredOutput(x, y);
            if (!hovered.isEmpty()) graphics.renderTooltip(font, hovered, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float tick, int mouseX, int mouseY) {
        fill(graphics, 0, 0, imageWidth, imageHeight, FRAME);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, SELECTED);
        fill(graphics, queue ? 76 : 10, 41, queue ? 139 : 73, 42, TEAL);
        fill(graphics, DETAIL, 45, RIGHT, 212, PAPER);
        text(graphics, title, LEFT, 8, 130, PAPER);
        if (view == null) {
            text(graphics, tr("loading"), LEFT, 90, LIST_WIDTH, MUTE);
            return;
        }
        if (queue) renderQueue(graphics, mouseX - leftPos, mouseY - topPos);
        else renderRecipes(graphics, mouseX - leftPos, mouseY - topPos);
        fill(graphics, LEFT, 215, RIGHT, 216, SELECTED);
        var status = awaiting ? tr("working") : menu.message();
        if (status.getString().isEmpty() && queue && !view.base()) status = tr("field_queue");
        text(graphics, status, LEFT, 220, RIGHT - LEFT, menu.error() && !awaiting ? ERROR : MUTE);
    }

    private void renderRecipes(GuiGraphics graphics, int mouseX, int mouseY) {
        int index = highlightedRow(mouseX, mouseY);
        if (recipes.isEmpty()) text(graphics, tr("no_recipes"), LEFT, LIST_TOP + 4, LIST_WIDTH, MUTE);
        for (int i = listOffset; i < Math.min(listOffset + ROWS, recipes.size()); i++) {
            var entry = recipes.get(i);
            renderRow(graphics, i, index, entry.id().equals(recipeId), entry.icon(), entry.name(),
                    tr("per_batch", entry.perBatch()), entry.learned() ? PAPER : MUTE);
        }

        var entry = selectedRecipe();
        if (entry == null) {
            var hint = filter == 2 ? view.brewingHint() : filter == 3 ? view.gunsmithHint() : tr("choose");
            lines(graphics, hint.getString().isEmpty() ? tr("no_recipes") : hint, 155, 53, 136, 5, INK);
            return;
        }
        icon(graphics, entry.icon(), 154, 48);
        text(graphics, entry.name(), 174, 50, 117, INK);
        text(graphics, tr("batches"), 174, 58, 55, INK);
        int batches = Math.clamp(batches(), 0, CraftView.MAX_BATCHES);
        text(graphics, tr("output", entry.perBatch() * batches), 154, 88, 70, INK);
        right(graphics, time(entry.ticks() * batches), 293, 88, 69, INK);
        fill(graphics, 153, 99, 293, 100, RULE);
        text(graphics, tr("materials"), 154, 100, 54, INK);
        right(graphics, tr("needed"), 234, 100, 29, INK);
        right(graphics, tr("bag"), 262, 100, 27, INK);
        if (view.base()) right(graphics, tr("warehouse"), 293, 100, 30, INK);

        var quote = entry.quote(view, batches, remoteEnabled());
        int last = Math.min(materialOffset + MATERIAL_ROWS, quote.costs().size());
        for (int i = materialOffset; i < last; i++) {
            var input = i < entry.inputs().size() ? entry.inputs().get(i) : view.powder();
            var cost = quote.costs().get(i);
            int y = MATERIAL_TOP + (i - materialOffset) * MATERIAL_HEIGHT;
            smallIcon(graphics, input.icon(), 154, y + 2);
            var name = i < entry.inputs().size() ? input.name() : tr("fuel_powder");
            text(graphics, name, 166, y + 4, 43, INK);
            right(graphics, Component.literal(Integer.toString(cost.required())), 234, y + 4, 24,
                    cost.missing() > 0 ? SHORT : INK);
            right(graphics, Component.literal(Integer.toString(cost.backpack())), 262, y + 4, 26, INK);
            if (view.base()) right(graphics, Component.literal(Integer.toString(cost.warehouse())), 293, y + 4, 28, INK);
        }

        Component hint = entry.hint();
        if (entry.station() == Manufacturing.Station.BREWING && hint.getString().isEmpty()) {
            hint = tr("fuel", view.fuel(), view.fuel() + quote.powder() * Manufacturing.FUEL_BATCHES - batches);
            if (!quote.enough()) hint = tr("fuel_available", view.fuel());
        }
        if (!entry.installed() && entry.learned()) {
            hint = entry.station() == Manufacturing.Station.BREWING ? view.brewingHint() : view.gunsmithHint();
        }
        if (quote.costs().size() > MATERIAL_ROWS && last < quote.costs().size()) {
            hint = tr("more_materials");
        } else if (!quote.enough() && hint.getString().isEmpty()) {
            hint = tr("missing");
        }
        lines(graphics, hint, 154, 175, 139, 2, !quote.enough() ? SHORT : INK);
        if (mouseX >= 154 && mouseX < RIGHT && mouseY >= 175 && mouseY < 193
                && font.split(hint, 139).size() > 2) {
            graphics.renderComponentTooltip(font, List.of(hint), mouseX + leftPos, mouseY + topPos);
        }
    }

    private void renderQueue(GuiGraphics graphics, int mouseX, int mouseY) {
        int index = highlightedRow(mouseX, mouseY);
        text(graphics, tr("station_queue"), LEFT, 49, LIST_WIDTH, PAPER);
        if (jobs.isEmpty()) text(graphics, tr("no_orders"), LEFT, LIST_TOP + 4, LIST_WIDTH, MUTE);
        for (int i = listOffset; i < Math.min(listOffset + ROWS, jobs.size()); i++) {
            var job = jobs.get(i);
            renderRow(graphics, i, index, job.id().equals(orderId), job.icon(), job.name(), jobState(job), PAPER);
        }
        var job = selectedJob();
        if (job == null) {
            lines(graphics, tr("queue_empty_detail"), 155, 53, 136, 3, INK);
            return;
        }
        icon(graphics, job.icon(), 154, 50);
        lines(graphics, job.name(), 176, 50, 116, 2, INK);
        text(graphics, job.station().title(), 154, 78, 139, INK);
        fill(graphics, 154, 91, 292, 92, RULE);
        text(graphics, tr("order_owner", job.owner()), 154, 100, 139, INK);
        text(graphics, tr("order_batches", job.batches()), 154, 116, 139, INK);
        text(graphics, tr("output", job.count()), 154, 132, 139, INK);
        text(graphics, jobState(job), 154, 151, 139, INK);
    }

    private Component jobState(CraftView.Job job) {
        if (job.seconds() == 0) return tr("ready");
        return job.running() ? tr("running", duration(job.seconds())) : tr("waiting");
    }

    private Component time(int ticks) {
        return ticks == 0 ? tr("instant") : duration(Math.ceilDiv(ticks, 20));
    }

    private Component duration(int seconds) {
        return seconds < 60 ? tr("seconds", seconds) : tr("minutes", seconds / 60, seconds % 60);
    }

    private void renderRow(GuiGraphics graphics, int index, int hovered, boolean selected, ItemStack stack,
                           Component primary, Component secondary, int color) {
        int y = LIST_TOP + (index - listOffset) * ROW_HEIGHT;
        fill(graphics, LEFT, y, LEFT + LIST_WIDTH, y + ROW_HEIGHT - 1, selected || index == hovered ? SELECTED : ROW);
        if (selected) fill(graphics, LEFT, y, LEFT + 2, y + ROW_HEIGHT - 1, TEAL);
        icon(graphics, stack, LEFT + 4, y + 1);
        text(graphics, primary, LEFT + 24, y + 1, LIST_WIDTH - 28, color);
        text(graphics, secondary, LEFT + 24, y + 10, LIST_WIDTH - 28, MUTE);
    }

    private int highlightedRow(int x, int y) {
        int row = Math.floorDiv(y - LIST_TOP, ROW_HEIGHT);
        return x >= LEFT && x < LEFT + LIST_WIDTH && row >= 0 && row < ROWS ? listOffset + row : -1;
    }

    private ItemStack hoveredOutput(int x, int y) {
        int row = highlightedRow(x, y);
        if (row >= 0 && x < LEFT + 23) {
            if (queue && row < jobs.size()) return jobs.get(row).icon();
            if (!queue && row < recipes.size()) return recipes.get(row).icon();
        }
        return ItemStack.EMPTY;
    }

    private List<Component> materialTooltip(int x, int y) {
        var recipe = selectedRecipe();
        int row = Math.floorDiv(y - MATERIAL_TOP, MATERIAL_HEIGHT);
        if (queue || recipe == null || x < 154 || x >= RIGHT || row < 0 || row >= MATERIAL_ROWS) return List.of();

        var quote = recipe.quote(view, batches(), remoteEnabled());
        int index = materialOffset + row;
        if (index >= quote.costs().size()) return List.of();
        var cost = quote.costs().get(index);
        Component name = index < recipe.inputs().size() ? recipe.inputs().get(index).name() : tr("fuel_powder");
        var lines = new ArrayList<Component>();
        lines.add(name);
        lines.add(tr("material_needed", cost.required()));
        lines.add(tr("material_backpack", cost.backpack()));
        if (view.base()) lines.add(tr("material_warehouse", cost.warehouse()));
        if (cost.missing() > 0) lines.add(tr("material_short", cost.missing()));
        return lines;
    }

    private void selectRecipe(CraftView.Entry entry) {
        String id = entry == null ? null : entry.id();
        if (Objects.equals(recipeId, id)) return;
        recipeId = id;
        materialOffset = 0;
        setCount(1);
    }

    private void clampMaterialOffset() {
        var recipe = selectedRecipe();
        if (recipe == null) return;
        int size = recipe.quote(view, batches(), remoteEnabled()).costs().size();
        materialOffset = Math.min(materialOffset, Math.max(0, size - MATERIAL_ROWS));
    }

    private void scroll(int amount) {
        int size = queue ? jobs.size() : recipes.size();
        listOffset = Math.clamp(listOffset + amount, 0, Math.max(0, size - ROWS));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        update();
        int row = highlightedRow((int) Math.floor(mouseX - leftPos), (int) Math.floor(mouseY - topPos));
        if (!awaiting && button == 0 && row >= 0) {
            if (queue && row < jobs.size()) {
                orderId = jobs.get(row).id();
                setFocused(null);
                return true;
            }
            if (!queue && row < recipes.size()) {
                selectRecipe(recipes.get(row));
                setFocused(null);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (vertical == 0) return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
        int direction = vertical > 0 ? -1 : 1;
        if (highlightedRow((int) (mouseX - leftPos), (int) (mouseY - topPos)) >= 0) {
            scroll(direction);
            return true;
        }
        var recipe = selectedRecipe();
        if (!queue && recipe != null && mouseX >= leftPos + DETAIL && mouseX < leftPos + RIGHT
                && mouseY >= topPos + MATERIAL_TOP && mouseY < topPos + MATERIAL_TOP + MATERIAL_ROWS * MATERIAL_HEIGHT) {
            int size = recipe.quote(view, batches(), remoteEnabled()).costs().size();
            materialOffset = Math.clamp(materialOffset + direction, 0, Math.max(0, size - MATERIAL_ROWS));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (getFocused() instanceof EditBox box && key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_TAB) {
            return box.keyPressed(key, scan, modifiers);
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    private void fill(GuiGraphics graphics, int x, int y, int right, int bottom, int color) {
        graphics.fill(leftPos + x, topPos + y, leftPos + right, topPos + bottom, color);
    }

    private void text(GuiGraphics graphics, Component component, int x, int y, int width, int color) {
        graphics.drawString(font, font.plainSubstrByWidth(component.getString(), width), leftPos + x, topPos + y, color, false);
    }

    private void right(GuiGraphics graphics, Component component, int x, int y, int width, int color) {
        var label = font.plainSubstrByWidth(component.getString(), width);
        graphics.drawString(font, label, leftPos + x - font.width(label), topPos + y, color, false);
    }

    private void lines(GuiGraphics graphics, Component text, int x, int y, int width, int maxLines, int color) {
        var lines = font.split(text, width);
        for (int i = 0; i < Math.min(maxLines, lines.size()); i++) {
            graphics.drawString(font, lines.get(i), leftPos + x, topPos + y + i * font.lineHeight, color, false);
        }
    }

    private void icon(GuiGraphics graphics, ItemStack stack, int x, int y) {
        graphics.renderItem(stack, leftPos + x, topPos + y);
    }

    private void smallIcon(GuiGraphics graphics, ItemStack stack, int x, int y) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(leftPos + x, topPos + y, 0);
        pose.scale(.65f, .65f, 1);
        graphics.renderItem(stack, 0, 0);
        pose.popPose();
    }

    private static Component tr(String key, Object... args) {
        return CraftMenu.text(key, args);
    }
}

package dev.craftov;

import com.refinedmods.refinedstorage.api.resource.repository.SortingDirection;
import com.refinedmods.refinedstorage.common.api.grid.view.GridResource;
import com.refinedmods.refinedstorage.common.grid.GridContainerMenu;
import com.refinedmods.refinedstorage.common.grid.screen.GridScreen;
import com.refinedmods.refinedstorage.common.grid.view.ItemGridResource;
import com.refinedmods.refinedstorage.common.support.widget.AbstractSideButtonWidget;
import dev.craftov.WarehouseCatalog.Category;
import dev.craftov.WarehouseCatalog.Order;
import dev.craftov.WarehouseCatalog.UsableAmmo;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.player.Inventory;

final class WarehouseScreen extends GridScreen<GridContainerMenu> {
    private static final int RAIL_WIDTH = 78;
    private static final int TAB_HEIGHT = 12;
    private static final int SORT_HEIGHT = 15;
    private static final int RIM = 0xff1c272d;
    private static final int PANEL = 0xff29383e;
    private static final int HOVER = 0xff3a5056;
    private static final int SELECTED = 0xff365652;
    private static final int ACCENT = 0xff8ed2c6;
    private static final int INK = 0xffe8f0ed;
    private static final int MUTED = 0xffbbc9cc;

    private final Inventory inventory;
    private final EnumMap<Category, Sort> sorts = new EnumMap<>(Category.class);
    private Category category = Category.ALL;
    private UsableAmmo ammo = new UsableAmmo(Set.of(), Set.of());
    private TradePrices prices;
    private Rect2i rail;
    private RailButton sortButton;
    private RailButton directionButton;
    private GridHover renderedHover;
    private boolean dispatchingPointer;
    private GridResource pointerResource;

    private record Sort(Order order, boolean descending) {}
    private record GridHover(GridResource item, Rect2i bounds) {}

    private WarehouseScreen(GridContainerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.inventory = inventory;
        ((WarehouseGridView) menu).craftov$filterWarehouse(item -> item instanceof ItemGridResource resource
                && (category == Category.ALL || WarehouseCatalog.category(resource.getItemStack()) == category));
    }

    static WarehouseScreen forBaseTerminal(Screen screen) {
        if (screen instanceof GridScreen<?> grid && !(screen instanceof WarehouseScreen)
                && grid.getMenu() instanceof GridContainerMenu menu
                && grid.getTitle().getContents() instanceof TranslatableContents title
                && Craftov.WAREHOUSE_TITLE.equals(title.getKey()) && Minecraft.getInstance().player != null) {
            return new WarehouseScreen(menu, Minecraft.getInstance().player.getInventory(), grid.getTitle());
        }
        return null;
    }

    @Override
    protected void init() {
        super.init();
        renderedHover = null;
        int railWidth = Math.min(RAIL_WIDTH, leftPos - 6);
        int railHeight = SORT_HEIGHT + 6 + Category.values().length * TAB_HEIGHT;
        rail = new Rect2i(leftPos - railWidth - 3, Math.min(topPos, height - railHeight - 2), railWidth, railHeight);
        int x = rail.getX() + 2;
        int y = rail.getY() + 2;
        int buttonWidth = railWidth - 4;
        int directionWidth = 13;
        sortButton = addRenderableWidget(new RailButton(x, y, buttonWidth - directionWidth - 1, SORT_HEIGHT,
                Component.empty(), this::cycleOrder, null));
        directionButton = addRenderableWidget(new RailButton(x + buttonWidth - directionWidth, y,
                directionWidth, SORT_HEIGHT, Component.empty(), this::reverseOrder, null));
        y += SORT_HEIGHT + 3;
        for (var tab : Category.values()) {
            var label = tr("category", tab);
            var button = addRenderableWidget(new RailButton(x, y, buttonWidth, TAB_HEIGHT, label,
                    () -> select(tab), tab));
            if (font.width(label) > buttonWidth - 8) button.setTooltip(Tooltip.create(label));
            y += TAB_HEIGHT;
        }
        refreshOrder();
    }

    @Override
    public void addSideButton(AbstractSideButtonWidget button) {
        // The warehouse puts its controls on the category rail. The native search box stays in the header.
    }

    @Override
    public List<Rect2i> getExclusionZones() {
        var zones = new ArrayList<>(super.getExclusionZones());
        if (rail != null) zones.add(rail);
        return zones;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTick, mouseX, mouseY);
        graphics.fill(rail.getX(), rail.getY(), rail.getX() + rail.getWidth(), rail.getY() + rail.getHeight(), RIM);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        return !rail.contains((int) mouseX, (int) mouseY) && super.hasClickedOutside(mouseX, mouseY, left, top, button);
    }

    private void select(Category tab) {
        if (tab == category) return;
        category = tab;
        refreshOrder();
    }

    private Sort sort() {
        return sorts.computeIfAbsent(category, tab -> {
            var order = tab.orders().getFirst();
            return new Sort(order, order.descending);
        });
    }

    private void cycleOrder() {
        var options = category.orders();
        var order = options.get((options.indexOf(sort().order()) + 1) % options.size());
        sorts.put(category, new Sort(order, order.descending));
        refreshOrder();
    }

    private void reverseOrder() {
        var sort = sort();
        if (sort.order() == Order.USABLE) return;
        sorts.put(category, new Sort(sort.order(), !sort.descending()));
        refreshOrder();
    }

    private void refreshOrder() {
        var sort = sort();
        var label = tr("order", sort.order());
        sortButton.setMessage(label);
        sortButton.setTooltip(Tooltip.create(Component.translatable("screen.craftov.warehouse.sort", label)));
        directionButton.setMessage(Component.literal(sort.order() == Order.USABLE ? "–" : sort.descending() ? "↓" : "↑"));
        directionButton.active = sort.order() != Order.USABLE;
        directionButton.setTooltip(!directionButton.active ? null : Tooltip.create(Component.translatable(sort.descending()
                ? "screen.craftov.warehouse.descending" : "screen.craftov.warehouse.ascending")));
        prices = CraftovClient.tradePrices();
        if (sort.order() == Order.USABLE) ammo = UsableAmmo.from(inventory.items);
        var repository = menu.getRepository();
        repository.setSort(WarehouseCatalog.comparator(sort.order(), sort.descending(), repository, prices, ammo),
                SortingDirection.ASCENDING);
        repository.sort();
        renderedHover = null;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        var order = sort().order();
        if ((order == Order.PRICE || order == Order.DURABILITY) && prices != CraftovClient.tradePrices()
                || order == Order.USABLE && !ammo.equals(UsableAmmo.from(inventory.items))) {
            refreshOrder();
        }
    }

    @Override
    protected void renderRows(GuiGraphics graphics, int x, int y, int offset, int rows, int mouseX, int mouseY) {
        super.renderRows(graphics, x, y, offset, rows, mouseX, mouseY);
        var item = super.getCurrentGridResource();
        renderedHover = null;
        if (item == null) return;
        int startX = x + 7;
        int startY = y + offset;
        int scroll = getScrollbarOffset();
        int cellX = startX + Math.floorDiv(mouseX - startX, ROW_SIZE) * ROW_SIZE;
        int cellY = startY + Math.floorDiv(mouseY - startY + scroll, ROW_SIZE) * ROW_SIZE - scroll;
        int cellTop = Math.max(cellY, startY);
        int cellBottom = Math.min(cellY + ROW_SIZE, startY + rows * ROW_SIZE);
        renderedHover = new GridHover(item, new Rect2i(cellX, cellTop, ROW_SIZE, cellBottom - cellTop));
    }

    @Override
    public GridResource getCurrentGridResource() {
        return dispatchingPointer ? pointerResource : super.getCurrentGridResource();
    }

    private void beginPointer(double x, double y) {
        dispatchingPointer = true;
        // Quantity updates can move a row between render and input. The Grid sends the displayed item's key.
        pointerResource = renderedHover != null && renderedHover.bounds().contains((int) x, (int) y)
                ? renderedHover.item() : null;
    }

    private void endPointer() {
        pointerResource = null;
        dispatchingPointer = false;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        beginPointer(x, y);
        try {
            return super.mouseClicked(x, y, button);
        } finally {
            endPointer();
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (rail.contains((int) x, (int) y)) return true;
        beginPointer(x, y);
        try {
            return super.mouseScrolled(x, y, horizontal, vertical);
        } finally {
            endPointer();
        }
    }

    private static Component tr(String group, Enum<?> value) {
        return Component.translatable("screen.craftov.warehouse." + group + "." + value.name().toLowerCase(Locale.ROOT));
    }

    private final class RailButton extends Button {
        private final Category tab;

        RailButton(int x, int y, int width, int height, Component label, Runnable action, Category tab) {
            super(x, y, width, height, label, button -> action.run(), DEFAULT_NARRATION);
            this.tab = tab;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            boolean selected = tab == category;
            graphics.fill(x, y, x + width, y + height, selected ? SELECTED : isHoveredOrFocused() ? HOVER : PANEL);
            if (selected || isFocused()) graphics.fill(x, y, x + 2, y + height, ACCENT);
            int textWidth = width - (this == directionButton ? 0 : 8);
            String text = font.plainSubstrByWidth(getMessage().getString(), textWidth);
            int textX = this == directionButton ? x + (width - font.width(text)) / 2 : x + 5;
            graphics.drawString(font, text, textX, y + (height - font.lineHeight + 1) / 2,
                    selected ? ACCENT : active ? INK : MUTED, false);
        }
    }
}

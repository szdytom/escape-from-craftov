package dev.tradeui;

import dev.tradeui.TradeShop.Offer;
import dev.tradeui.TradeShop.Sale;
import dev.tradeui.TradeShop.Selection;
import dev.tradeui.TradeShop.View;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = TradeUi.ID, value = Dist.CLIENT)
final class TradeScreen extends AbstractContainerScreen<TradeMenu> {
    private static final int PAPER = 0xffe4dac6;
    private static final int INK = 0xff25404a;
    private static final int FRAME = 0xff192830;
    private static final int ROW = 0xff253943;
    private static final int HOVER = 0xff354d57;
    private static final int MUTE = 0xffb4c3c7;
    private static final int GOLD = 0xffedc781;
    private static final int TEAL = 0xff70c7b7;
    private static final int ERROR = 0xffffae99;

    private static final int LIST_X = 10;
    private static final int LIST_WIDTH = 163;
    private static final int LIST_Y = 64;
    private static final int ROW_HEIGHT = 22;
    private static final int VISIBLE_ROWS = 6;
    private static final int CATEGORY_RIGHT = 161;
    private static final int CATEGORY_ROW_HEIGHT = 14;
    private static final int MAX_VISIBLE_CATEGORIES = 9;
    private static final int RECEIPT_X = 180;
    private static final int RECEIPT_WIDTH = 118;
    private static final int GRID_Y = 68;
    private static final int CELL = 18;

    private View displayed;
    private int revision;
    private int response;
    private ResourceLocation chosenOffer;
    private Component category;
    private boolean categoriesOpen;
    private boolean selling;
    private boolean awaiting;
    private int offset;
    private int categoryOffset;
    private int focusedSale = -1;
    private final Map<Integer, Selection> selections = new LinkedHashMap<>();
    private List<Component> categories = List.of();
    private List<Offer> visible = List.of();
    private Component status = Component.empty();
    private boolean statusError;
    private String query = "";
    private String requested = "1";

    private Button buyTab;
    private Button saleTab;
    private Button filter;
    private Button previous;
    private Button next;
    private Button decrement;
    private Button increment;
    private Button maximum;
    private Button confirm;
    private Button clear;
    private EditBox search;
    private EditBox quantity;
    private NumberFormat numbers;

    TradeScreen(TradeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 308;
        imageHeight = 221;
    }

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(TradeUi.MENU.get(), TradeScreen::new);
    }

    @Override
    protected void init() {
        super.init();
        numbers = NumberFormat.getIntegerInstance(Locale.forLanguageTag(minecraft.options.languageCode.replace('_', '-')));
        buyTab = button(10, 24, 65, tr("buy"), () -> tab(false));
        saleTab = button(77, 24, 65, tr("sell"), () -> tab(true));
        search = addRenderableWidget(new EditBox(font, leftPos + 148, topPos + 25, 149, 18, tr("search")));
        search.setHint(tr("search"));
        search.setMaxLength(80);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            offset = 0;
            filterOffers();
        });
        filter = button(10, 45, 109, tr("all"), () -> {
            categoriesOpen = !categoriesOpen;
            categoryOffset = 0;
        });
        previous = button(133, 45, 19, Component.literal("‹"), () -> scroll(-VISIBLE_ROWS));
        next = button(154, 45, 19, Component.literal("›"), () -> scroll(VISIBLE_ROWS));

        decrement = button(185, 135, 19, Component.literal("−"), () -> adjust(-1));
        quantity = addRenderableWidget(new EditBox(font, leftPos + 207, topPos + 136, 28, 18, tr("quantity")));
        quantity.setMaxLength(3);
        quantity.setFilter(value -> value.chars().allMatch(character -> character >= '0' && character <= '9'));
        quantity.setValue(requested);
        quantity.setResponder(value -> {
            requested = value;
            var selection = selectedSale();
            if (selling && selection != null && validCount(selection.sale().stack().getCount())) {
                selections.put(focusedSale, new Selection(selection.sale(), rawCount()));
            }
        });
        increment = button(238, 135, 19, Component.literal("+"), () -> adjust(1));
        maximum = button(260, 135, 33, tr("max"), this::setMaximum);
        confirm = button(185, 172, 108, tr("confirm_buy"), this::submit);
        clear = button(10, 174, 101, tr("clear"), () -> {
            selections.clear();
            focusedSale = -1;
        });
    }

    private Button button(int x, int y, int width, Component label, Runnable action) {
        return addRenderableWidget(Button.builder(label, ignored -> action.run())
                .bounds(leftPos + x, topPos + y, width, 18).build());
    }

    private void tab(boolean sell) {
        selling = sell;
        categoriesOpen = false;
        setFocused(null);
        setQuantity(sell && selectedSale() != null ? selectedSale().count() : 1);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        synchronize();
        refreshWidgets();
        super.render(graphics, mouseX, mouseY, partialTick);
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        if (categoriesOpen) {
            renderCategories(graphics, x, y);
        } else if (displayed != null) {
            if (selling) {
                int slot = slotAt(x, y);
                var sale = slot < 0 ? null : displayed.sale(slot);
                if (sale != null) renderStackTooltip(graphics, sale.stack(), sale, mouseX, mouseY);
            } else {
                var offer = offerAt(x, y);
                if (offer != null) renderStackTooltip(graphics, offer.icon(), null, mouseX, mouseY);
            }
        }
    }

    private void synchronize() {
        if (menu.view() != displayed) {
            Offer previouslySelected = selectedOffer();
            displayed = menu.view();
            revision = menu.revision();
            if (previouslySelected != null) {
                Offer current = selectedOffer();
                if (current == null || !previouslySelected.matches(current)) {
                    chosenOffer = null;
                    status = tr("quote_changed");
                    statusError = true;
                }
            }
            if (displayed != null) {
                int selected = selections.size();
                selections.entrySet().removeIf(entry -> {
                    var current = displayed.sale(entry.getKey());
                    return current == null || !entry.getValue().sale().matches(current);
                });
                if (selections.size() != selected) {
                    status = tr("selection_changed");
                    statusError = true;
                }
                if (selectedSale() == null) focusedSale = -1;
                categories = displayed.offers().stream().map(Offer::category).distinct().toList();
                if (category != null && !categories.contains(category)) category = null;
                categoryOffset = Math.min(categoryOffset, maxCategoryOffset());
                filterOffers();
                if (displayed.saleAccount() == null) selling = false;
            }
        }
        if (response != menu.response()) {
            response = menu.response();
            awaiting = false;
            status = menu.result().message();
            statusError = !menu.result().success();
            if (!statusError && selling) {
                selections.clear();
                focusedSale = -1;
            }
        }
    }

    private void refreshWidgets() {
        Offer offer = selectedOffer();
        boolean hasSale = selectedSale() != null;
        boolean hasQuantity = selling ? hasSale : offer != null;
        buyTab.active = !selling ? false : !awaiting;
        saleTab.active = !selling && !awaiting && displayed != null && displayed.saleAccount() != null;
        search.visible = filter.visible = previous.visible = next.visible = !selling;
        filter.active = !awaiting && !categories.isEmpty();
        filter.setMessage(category == null ? tr("all") : category);
        previous.active = !awaiting && offset > 0;
        next.active = !awaiting && offset + VISIBLE_ROWS < visible.size();
        for (Button control : List.of(decrement, increment, maximum)) {
            control.visible = hasQuantity;
            control.active = !awaiting && (selling || buyLimit(offer) > 0);
        }
        quantity.visible = hasQuantity;
        quantity.setEditable(!awaiting);
        clear.visible = selling;
        clear.active = !awaiting && !selections.isEmpty();
        confirm.setMessage(tr(selling ? "confirm_sell" : "confirm_buy"));
        confirm.active = !awaiting && !categoriesOpen && (selling ? canSell() : validCount(buyLimit(offer)));
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float tick, int mouseX, int mouseY) {
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        fill(graphics, 0, 0, imageWidth, imageHeight, FRAME);
        border(graphics, 0, 0, imageWidth, imageHeight, HOVER);
        fill(graphics, 10, 43, 75, 44, selling ? HOVER : TEAL);
        fill(graphics, 77, 43, 142, 44, selling ? TEAL : HOVER);
        fill(graphics, RECEIPT_X, 47, 298, 193, PAPER);
        fill(graphics, 10, 196, 298, 197, HOVER);
        text(graphics, title, 10, 9, 132, PAPER);
        if (displayed == null) {
            text(graphics, tr("loading"), 10, 66, LIST_WIDTH, MUTE);
            return;
        }
        var account = selling ? displayed.account(displayed.saleAccount()) : buyAccount();
        if (account != null) right(graphics, accountText(account), 297, 9, 150, GOLD);
        if (selling) renderSales(graphics, x, y);
        else renderOffers(graphics, x, y);
        renderReceipt(graphics, account);
        var notice = awaiting ? tr("processing") : status;
        lines(graphics, notice, 10, 201, 287, 2, statusError && !awaiting ? ERROR : MUTE);
    }

    private void renderOffers(GuiGraphics graphics, int mouseX, int mouseY) {
        if (visible.isEmpty()) text(graphics, tr("no_offers"), LIST_X, LIST_Y + 6, LIST_WIDTH, MUTE);
        var hovered = offerAt(mouseX, mouseY);
        for (int index = offset; index < Math.min(offset + VISIBLE_ROWS, visible.size()); index++) {
            var offer = visible.get(index);
            int y = LIST_Y + (index - offset) * ROW_HEIGHT;
            boolean selected = offer.id().equals(chosenOffer);
            fill(graphics, LIST_X, y, LIST_X + LIST_WIDTH, y + ROW_HEIGHT - 1, selected || offer == hovered ? HOVER : ROW);
            if (selected) fill(graphics, LIST_X, y, LIST_X + 2, y + ROW_HEIGHT - 1, TEAL);
            icon(graphics, offer.icon(), LIST_X + 4, y + 2);
            text(graphics, offer.name(), LIST_X + 24, y + 2, LIST_WIDTH - 28, PAPER);
            text(graphics, tr("per_bundle", number(offer.itemsPerBundle())), LIST_X + 24, y + 12, 72, MUTE);
            right(graphics, Component.literal(number(offer.price())), LIST_X + LIST_WIDTH - 4, y + 12, 66, GOLD);
        }
    }

    private void renderSales(GuiGraphics graphics, int mouseX, int mouseY) {
        text(graphics, tr("inventory"), 10, 54, LIST_WIDTH, PAPER);
        int hovered = slotAt(mouseX, mouseY);
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 9; col++) {
                int slot = slotIndex(row, col);
                int x = LIST_X + col * CELL;
                int y = GRID_Y + row * CELL + (row == 3 ? 3 : 0);
                var sale = displayed.sale(slot);
                boolean marked = selections.containsKey(slot);
                fill(graphics, x, y, x + 17, y + 17, hovered == slot || marked ? HOVER : ROW);
                if (sale != null) {
                    var item = marked ? sale.stack().copyWithCount(selections.get(slot).count()) : sale.stack();
                    icon(graphics, item, x, y);
                    if (sale.pricePerItem() < 0) fill(graphics, x, y, x + 17, y + 17, 0x900f1b22);
                }
                if (marked) border(graphics, x, y, x + 17, y + 17, slot == focusedSale ? GOLD : TEAL);
            }
        }
        lines(graphics, tr("selection_hint"), 10, 150, LIST_WIDTH, 2, MUTE);
    }

    private void renderReceipt(GuiGraphics graphics, TradeShop.Account account) {
        int x = RECEIPT_X + 6;
        text(graphics, tr(selling ? "sale_order" : "purchase_order"), x, 54, RECEIPT_WIDTH - 12, INK);
        fill(graphics, x, 66, 292, 67, 0xffadaca0);
        if (selling) {
            int items = selections.values().stream().mapToInt(Selection::count).sum();
            long proceeds = selections.values().stream().mapToLong(Selection::total).sum();
            text(graphics, tr("selected", selections.size(), number(items)), x, 74, RECEIPT_WIDTH - 12, INK);
            var selection = selectedSale();
            if (selection != null) {
                icon(graphics, selection.sale().stack().copyWithCount(selection.count()), x, 91);
                lines(graphics, plain(selection.sale().stack().getHoverName()), x + 20, 90, 84, 2, INK);
                Component line = validCount(selection.sale().stack().getCount())
                        ? tr("each", number(selection.sale().pricePerItem())) : tr("invalid_quantity");
                text(graphics, line, x, 115, RECEIPT_WIDTH - 12, INK);
            }
            total(graphics, tr("income"), proceeds, x);
        } else {
            Offer offer = selectedOffer();
            if (offer == null) {
                lines(graphics, tr("choose"), x, 75, RECEIPT_WIDTH - 12, 3, INK);
                return;
            }
            icon(graphics, offer.icon(), x, 72);
            lines(graphics, plain(offer.name()), x + 21, 71, 86, 2, INK);
            int bundles = count(offer.maxBundles());
            text(graphics, tr("item_count", number((long) offer.itemsPerBundle() * bundles)), x, 97, RECEIPT_WIDTH - 12, INK);
            Component detail = offer.details();
            if (!validCount(offer.maxBundles())) detail = tr("invalid_quantity");
            else if (account.balance() < offer.price() * bundles) detail = tr("insufficient");
            lines(graphics, detail, x, 110, RECEIPT_WIDTH - 12, 2, INK);
            total(graphics, tr("total"), offer.price() * bundles, x);
        }
    }

    private void total(GuiGraphics graphics, Component title, long amount, int x) {
        String formatted = number(amount);
        int amountWidth = font.width(formatted);
        if (amountWidth > 68) {
            text(graphics, title, x, 154, 105, INK);
            right(graphics, Component.literal(formatted), 292, 162, 106, INK);
        } else {
            text(graphics, title, x, 158, 104 - amountWidth, INK);
            right(graphics, Component.literal(formatted), 292, 158, 72, INK);
        }
    }

    private void renderCategories(GuiGraphics graphics, int mouseX, int mouseY) {
        int visibleCategories = visibleCategoryRows();
        int bottom = LIST_Y + CATEGORY_ROW_HEIGHT * visibleCategories + 2;
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        fill(graphics, LIST_X, LIST_Y, CATEGORY_RIGHT, bottom, FRAME);
        border(graphics, LIST_X, LIST_Y, CATEGORY_RIGHT, bottom, HOVER);
        for (int row = 0; row < visibleCategories; row++) {
            int index = categoryOffset + row;
            var label = index == 0 ? tr("all") : categories.get(index - 1);
            int y = LIST_Y + 1 + row * CATEGORY_ROW_HEIGHT;
            if (mouseX >= LIST_X && mouseX < CATEGORY_RIGHT && mouseY >= y && mouseY < y + CATEGORY_ROW_HEIGHT) {
                fill(graphics, LIST_X + 1, y, CATEGORY_RIGHT - 1, y + CATEGORY_ROW_HEIGHT, HOVER);
            }
            text(graphics, label, LIST_X + 6, y + 3, 140, PAPER);
        }
        graphics.pose().popPose();
    }

    private int visibleCategoryRows() {
        return Math.min(MAX_VISIBLE_CATEGORIES, categories.size() + 1);
    }

    private int maxCategoryOffset() {
        return categories.size() + 1 - visibleCategoryRows();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        synchronize();
        int x = (int) Math.floor(mouseX - leftPos);
        int y = (int) Math.floor(mouseY - topPos);
        if (categoriesOpen && button == 0) {
            int row = Math.floorDiv(y - LIST_Y - 1, CATEGORY_ROW_HEIGHT);
            if (x >= LIST_X && x < CATEGORY_RIGHT && row >= 0 && row < visibleCategoryRows()) {
                int index = categoryOffset + row;
                category = index == 0 ? null : categories.get(index - 1);
                offset = 0;
                filterOffers();
            }
            categoriesOpen = false;
            return true;
        }
        if (!awaiting && displayed != null && (button == 0 || button == 1)) {
            if (selling) {
                int slot = slotAt(x, y);
                if (slot >= 0) {
                    selectSale(slot, button == 1);
                    return true;
                }
            } else if (button == 0) {
                var offer = offerAt(x, y);
                if (offer != null) {
                    chosenOffer = offer.id();
                    setFocused(null);
                    setQuantity(1);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (vertical != 0 && categoriesOpen) {
            categoryOffset = Math.clamp(categoryOffset + (vertical > 0 ? -1 : 1), 0, maxCategoryOffset());
            return true;
        }
        if (!selling && vertical != 0 && mouseX >= leftPos + LIST_X && mouseX < leftPos + LIST_X + LIST_WIDTH
                && mouseY >= topPos + LIST_Y && mouseY < topPos + 196) {
            scroll(vertical > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (getFocused() instanceof EditBox edit && key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_TAB) {
            return edit.keyPressed(key, scan, modifiers);
        }
        if (categoriesOpen && key == GLFW.GLFW_KEY_ESCAPE) {
            categoriesOpen = false;
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private void selectSale(int slot, boolean one) {
        var sale = displayed.sale(slot);
        if (sale == null || sale.pricePerItem() < 0) return;
        setFocused(null);
        if (!one && focusedSale == slot && selections.containsKey(slot)) {
            selections.remove(slot);
            focusedSale = -1;
            return;
        }
        var existing = selections.get(slot);
        int count = one ? 1 : existing == null ? sale.stack().getCount() : existing.count();
        focusedSale = slot;
        selections.put(slot, new Selection(sale, count));
        setQuantity(count);
    }

    private void filterOffers() {
        if (displayed == null) return;
        String term = query.strip().toLowerCase(Locale.ROOT);
        var english = term.isEmpty() ? null : TradeSearch.englishLanguage(minecraft.getResourceManager());
        visible = displayed.offers().stream()
                .filter(offer -> category == null || category.equals(offer.category()))
                .filter(offer -> term.isEmpty() || TradeSearch.matches(offer, term, english))
                .toList();
        if (visible.stream().noneMatch(offer -> offer.id().equals(chosenOffer))) chosenOffer = null;
        scroll(0);
    }

    private void scroll(int rows) {
        offset = Math.clamp(offset + rows, 0, Math.max(0, visible.size() - VISIBLE_ROWS));
    }

    private Offer offerAt(int x, int y) {
        if (x < LIST_X || x >= LIST_X + LIST_WIDTH || y < LIST_Y || y >= LIST_Y + VISIBLE_ROWS * ROW_HEIGHT) {
            return null;
        }
        int index = offset + (y - LIST_Y) / ROW_HEIGHT;
        return index < visible.size() ? visible.get(index) : null;
    }

    private static int slotAt(int x, int y) {
        int column = (x - LIST_X) / CELL;
        if (x < LIST_X || column >= 9 || y < GRID_Y) return -1;
        int dy = y - GRID_Y;
        if (dy < 3 * CELL) return slotIndex(dy / CELL, column);
        if (dy >= 3 * CELL + 3 && dy < 4 * CELL + 3) return column;
        return -1;
    }

    private static int slotIndex(int row, int col) {
        return row == 3 ? col : 9 + row * 9 + col;
    }

    private Offer selectedOffer() {
        return displayed == null || chosenOffer == null ? null : displayed.offer(chosenOffer);
    }

    private Selection selectedSale() {
        return selections.get(focusedSale);
    }

    private TradeShop.Account buyAccount() {
        var offer = selectedOffer();
        return offer == null ? displayed.accounts().stream().findFirst().orElse(null) : displayed.account(offer.account());
    }

    private int buyLimit(Offer offer) {
        if (offer == null) return 0;
        return offer.price() == 0 ? offer.maxBundles()
                : (int) Math.min(offer.maxBundles(), displayed.account(offer.account()).balance() / offer.price());
    }

    private int rawCount() {
        return requested.isEmpty() ? 0 : Integer.parseInt(requested);
    }

    private boolean validCount(int maximum) {
        int count = rawCount();
        return count > 0 && count <= maximum;
    }

    private int count(int maximum) {
        return Math.clamp(rawCount(), 1, Math.max(1, maximum));
    }

    private boolean canSell() {
        var selection = selectedSale();
        return !selections.isEmpty() && (selection == null || validCount(selection.sale().stack().getCount()));
    }

    private void setQuantity(int count) {
        requested = Integer.toString(count);
        quantity.setValue(requested);
    }

    private int quantityLimit() {
        return selling ? selectedSale().sale().stack().getCount() : buyLimit(selectedOffer());
    }

    private void adjust(int delta) {
        int maximum = quantityLimit();
        setQuantity(Math.clamp(count(maximum) + delta, 1, Math.max(1, maximum)));
    }

    private void setMaximum() {
        setQuantity(Math.max(1, quantityLimit()));
    }

    private void submit() {
        if (awaiting || displayed == null) return;
        if (selling) {
            if (!canSell()) return;
            var quantities = new LinkedHashMap<Integer, Integer>();
            selections.forEach((slot, selection) -> quantities.put(slot, selection.count()));
            PacketDistributor.sendToServer(new TradeWire.Sell(menu.containerId, menu.session(), revision, quantities));
        } else {
            var offer = selectedOffer();
            int limit = buyLimit(offer);
            if (!validCount(limit)) return;
            PacketDistributor.sendToServer(new TradeWire.Buy(menu.containerId, menu.session(), revision, offer.id(), rawCount()));
        }
        awaiting = true;
    }

    private void renderStackTooltip(GuiGraphics graphics, ItemStack stack, Sale sale, int x, int y) {
        var tooltip = new ArrayList<>(getTooltipFromContainerItem(stack));
        if (sale != null) {
            tooltip.add(sale.pricePerItem() < 0 ? tr("protected")
                    : tr("resale", number(sale.pricePerItem()), number(sale.pricePerItem() * stack.getCount())));
        }
        graphics.renderTooltip(font, tooltip, stack.getTooltipImage(), stack, x, y);
    }

    private Component accountText(TradeShop.Account account) {
        return account.name().copy().append("  ").append(number(account.balance()));
    }

    private String number(long amount) {
        return numbers.format(amount);
    }

    private static Component plain(Component component) {
        return Component.literal(ChatFormatting.stripFormatting(component.getString()));
    }

    private void icon(GuiGraphics graphics, ItemStack stack, int x, int y) {
        graphics.renderItem(stack, leftPos + x, topPos + y);
        graphics.renderItemDecorations(font, stack, leftPos + x, topPos + y);
    }

    private void fill(GuiGraphics graphics, int x1, int y1, int x2, int y2, int color) {
        graphics.fill(leftPos + x1, topPos + y1, leftPos + x2, topPos + y2, color);
    }

    private void border(GuiGraphics graphics, int x1, int y1, int x2, int y2, int color) {
        graphics.renderOutline(leftPos + x1, topPos + y1, x2 - x1, y2 - y1, color);
    }

    private void text(GuiGraphics graphics, Component message, int x, int y, int width, int color) {
        graphics.drawString(font, font.plainSubstrByWidth(message.getString(), width), leftPos + x, topPos + y, color, false);
    }

    private void right(GuiGraphics graphics, Component message, int x, int y, int width, int color) {
        String line = font.plainSubstrByWidth(message.getString(), width);
        graphics.drawString(font, line, leftPos + x - font.width(line), topPos + y, color, false);
    }

    private void lines(GuiGraphics graphics, Component message, int x, int y, int width, int maxLines, int color) {
        var lines = font.split(message, width);
        for (int line = 0; line < Math.min(maxLines, lines.size()); line++) {
            graphics.drawString(font, lines.get(line), leftPos + x, topPos + y + 9 * line, color, false);
        }
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("trade_ui." + key, args);
    }
}

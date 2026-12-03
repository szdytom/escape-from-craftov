package dev.tradeui;

import dev.tradeui.TradeShop.Result;
import dev.tradeui.TradeShop.Selection;
import dev.tradeui.TradeShop.View;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

final class TradeMenu extends AbstractContainerMenu {
    private final ServerPlayer viewer;
    private final TradeShop shop;
    private final Predicate<ServerPlayer> access;
    private UUID session;
    private View view;
    private int revision;
    private int response;
    private int refreshTicks;
    private Result result;

    TradeMenu(int id, Inventory inventory) {
        this(id, inventory, null, null, null);
    }

    TradeMenu(int id, ServerPlayer viewer, TradeShop shop, Predicate<ServerPlayer> access) {
        this(id, viewer.getInventory(), viewer, shop, access);
    }

    private TradeMenu(int id, Inventory inventory, ServerPlayer viewer, TradeShop shop, Predicate<ServerPlayer> access) {
        super(TradeUi.MENU.get(), id);
        this.viewer = viewer;
        this.shop = shop;
        this.access = access;
        if (viewer != null) session = UUID.randomUUID();
        // Mirror the real inventory for vanilla's slot synchronization and menu-close handoff.
        for (int slot = 0; slot < TradeShop.INVENTORY_SIZE; slot++) {
            addSlot(new Slot(inventory, slot, 0, 0) {
                @Override public boolean isActive() { return false; }
            });
        }
    }

    View view() { return view; }
    UUID session() { return session; }
    int revision() { return revision; }
    int response() { return response; }
    Result result() { return result; }

    void opened() {
        send(shop.view(viewer), null);
    }

    @Override
    public boolean stillValid(Player player) {
        return viewer == null || player == viewer && player.isAlive() && !player.isSpectator() && access.test(viewer);
    }

    @Override
    public void clicked(int slot, int button, ClickType click, Player player) {}

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer == null || view == null || !stillValid(viewer) || ++refreshTicks < 5) return;
        refreshTicks = 0;
        var current = shop.view(viewer);
        if (!current.matches(view)) send(current, null);
    }

    void receive(TradeWire.Update message) {
        if (viewer != null || session != null && !session.equals(message.session())) return;
        session = message.session();
        view = message.view();
        revision = message.revision();
        if (message.result() != null) {
            response++;
            result = message.result();
        }
    }

    void buy(TradeWire.Buy request) {
        if (!validSession(request.session())) return;
        var fresh = shop.view(viewer);
        var offer = fresh.offer(request.offer());
        var previous = view.offer(request.offer());
        if (request.revision() != revision || offer == null || previous == null || !offer.matches(previous)
                || request.bundles() <= 0 || request.bundles() > offer.maxBundles()) {
            send(fresh, changed());
            return;
        }
        var result = shop.buy(viewer, offer, request.bundles());
        send(shop.view(viewer), result);
    }

    void sell(TradeWire.Sell request) {
        if (!validSession(request.session())) return;
        var fresh = shop.view(viewer);
        if (request.revision() != revision || request.quantities().isEmpty() || fresh.saleAccount() == null
                || !Objects.equals(fresh.saleAccount(), view.saleAccount())) {
            send(fresh, changed());
            return;
        }
        var selections = new ArrayList<Selection>();
        for (var line : request.quantities().entrySet()) {
            int slot = line.getKey();
            int count = line.getValue();
            var sale = fresh.sale(slot);
            var previous = view.sale(slot);
            if (sale == null || previous == null || !sale.matches(previous) || sale.pricePerItem() < 0
                    || count <= 0 || count > sale.stack().getCount()
                    || !ItemStack.matches(sale.stack(), viewer.getInventory().items.get(slot))) {
                send(fresh, changed());
                return;
            }
            selections.add(new Selection(sale, count));
        }
        var result = shop.sell(viewer, List.copyOf(selections));
        send(shop.view(viewer), result);
    }

    private boolean validSession(UUID token) {
        return viewer != null && view != null && session.equals(token) && stillValid(viewer);
    }

    private void send(View current, Result result) {
        view = current;
        revision++;
        PacketDistributor.sendToPlayer(viewer, new TradeWire.Update(containerId, session, revision, current, result));
    }

    private static Result changed() {
        return Result.rejected(Component.translatable("trade_ui.changed"));
    }
}

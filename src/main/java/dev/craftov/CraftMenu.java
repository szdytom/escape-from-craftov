package dev.craftov;

import dev.tradeui.TradeInventory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class CraftMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Craftov.ID);
    static final DeferredHolder<MenuType<?>, MenuType<CraftMenu>> TYPE = MENUS.register("craft", () -> new MenuType<>(CraftMenu::new, FeatureFlags.DEFAULT_FLAGS));
    private static final List<Manufacturing.Station> BASE_STATIONS = List.of(
            Manufacturing.Station.WORKBENCH, Manufacturing.Station.BREWING, Manufacturing.Station.GUNSMITH);
    private static final List<Manufacturing.Station> FIELD_STATIONS = List.of(Manufacturing.Station.WORKBENCH);

    private final ServerPlayer viewer;
    private final RaidServer game;
    private final BlockPos pos;
    private final boolean base;
    private final CraftQueue queue;
    private UUID session;
    private CompoundTag snapshot;
    private CraftView view;
    private int refreshTicks;
    private int serial;
    private int response;
    private Component message = Component.empty();
    private boolean error;

    private CraftMenu(int id, Inventory inventory) {
        this(id, inventory, null, null, null, false);
    }

    private CraftMenu(int id, Inventory inventory, ServerPlayer viewer, RaidServer game, BlockPos pos, boolean base) {
        super(TYPE.get(), id);
        this.viewer = viewer;
        this.game = game;
        this.pos = pos;
        this.base = base;
        queue = viewer == null ? null : game.craftQueue(pos, base);
        if (viewer != null) session = UUID.randomUUID();
        for (int slot = 0; slot < inventory.items.size(); slot++) {
            addSlot(new Slot(inventory, slot, 0, 0) {
                @Override public boolean isActive() { return false; }
            });
        }
    }

    static void register(IEventBus bus) {
        MENUS.register(bus);
        bus.addListener(CraftWire::register);
    }

    static void open(ServerPlayer player, RaidServer game, BlockPos pos, boolean base) {
        if (!game.canCraftAt(player, pos, base)) return;
        var menuId = player.openMenu(new SimpleMenuProvider((id, inventory, viewer) ->
                new CraftMenu(id, inventory, player, game, pos.immutable(), base), text(base ? "title" : "field_title")));
        if (menuId.isPresent() && player.containerMenu instanceof CraftMenu menu) menu.send(null, false);
    }

    @Override
    public boolean stillValid(Player player) {
        return viewer == null || player == viewer && game.canCraftAt(viewer, pos, base);
    }

    @Override public void clicked(int slot, int button, ClickType click, Player player) {}
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer != null && snapshot != null && stillValid(viewer) && ++refreshTicks >= 10) {
            refreshTicks = 0;
            send(null, false);
        }
    }

    CraftView view() { return view; }
    int response() { return response; }
    Component message() { return message; }
    boolean error() { return error; }

    void receive(CraftWire.Update update, HolderLookup.Provider registries) {
        if (viewer != null || session != null && !session.equals(update.session())) return;
        session = update.session();
        view = CraftView.load(update.snapshot(), registries);
        if (update.result() != null) {
            response++;
            message = update.result();
            error = update.error();
        }
    }

    void craft(String recipe, int batches, boolean remote, CraftView.Quote quote) {
        PacketDistributor.sendToServer(new CraftWire.Request(containerId, session, ++serial, CraftWire.Action.CRAFT,
                recipe, batches, remote, quote.powder(), quote.remoteCounts(), null));
    }

    void claim(UUID id) {
        PacketDistributor.sendToServer(new CraftWire.Request(containerId, session, ++serial, CraftWire.Action.CLAIM,
                null, 0, false, 0, null, id));
    }

    void install() {
        PacketDistributor.sendToServer(new CraftWire.Request(containerId, session, ++serial, CraftWire.Action.INSTALL,
                null, 0, false, 0, null, null));
    }

    void request(ServerPlayer player, CraftWire.Request request) {
        if (!stillValid(player) || session == null || !session.equals(request.session()) || request.serial() <= serial) return;
        serial = request.serial();
        switch (request.action()) {
            case CRAFT -> craft(request);
            case CLAIM -> claimOrder(request.order());
            case INSTALL -> {
                if (!base || !game.manufacturing().installBrewing(viewer, game.team())) reject("changed");
                else send(text("brewing_installed"), false);
            }
        }
    }

    private void craft(CraftWire.Request request) {
        if (request.batches() < 1 || request.batches() > CraftView.MAX_BATCHES) {
            reject("changed");
            return;
        }
        var recipe = game.manufacturing().recipe(request.recipe());
        var team = game.team();
        if (recipe == null || !stations().contains(recipe.station()) || !recipe.learned(team)
                || !recipe.station().installed(team)) {
            reject("changed");
            return;
        }
        var output = craftOutput(recipe);
        if (output.isEmpty()) {
            reject("changed");
            return;
        }
        var warehouse = base && request.remote() ? game.warehouseStorage() : null;
        var stock = new CraftMaterials(viewer, warehouse);
        var batches = request.batches();
        var timed = recipe.ticks() > 0;
        if (timed && !queue.hasRoom(recipe.station(), viewer.getUUID())) {
            reject("queue_full");
            return;
        }
        var planView = new CraftView(base, warehouse != null, team.brewingFuel, input(stock, Manufacturing.FUEL),
                Component.empty(), false, Component.empty(), List.of(), List.of());
        var quote = entry(stock, recipe, output).quote(planView, batches, warehouse != null);
        if (!quote.enough() || request.powder() != quote.powder()
                || !Arrays.equals(request.warehouse(), quote.remoteCounts())) {
            reject("changed");
            return;
        }
        var plan = stock.plan(recipe, batches, quote.powder(), warehouse != null);
        if (plan == null) {
            reject("changed");
            return;
        }
        int count = Math.multiplyExact(recipe.output().count(), batches);
        if (!timed && plan.capacityAfterPayment(output) < count) {
            reject("inventory_full");
            return;
        }
        if (!plan.pay()) {
            reject("changed");
            return;
        }
        if (recipe.station() == Manufacturing.Station.BREWING) {
            team.brewingFuel += quote.powder() * Manufacturing.FUEL_BATCHES - batches;
            team.setDirty();
        }
        if (timed) {
            queue.add(recipe.station(), new CraftQueue.Order(UUID.randomUUID(), viewer.getUUID(),
                    viewer.getGameProfile().getName(), output.copyWithCount(1), recipe.output().displayName(),
                    count, batches, recipe.ticks() * batches));
            if (base) team.setDirty();
            send(text("queued", count, recipe.output().displayName()), false);
        } else {
            if (!TradeInventory.tryGive(viewer.getInventory(), output, count)) {
                throw new IllegalStateException("Craft output capacity changed during payment");
            }
            send(text("crafted", count, recipe.output().displayName()), false);
        }
    }

    private void claimOrder(UUID id) {
        for (var station : stations()) {
            for (var order : queue.orders(station)) {
                if (!order.id().equals(id) || !order.owner().equals(viewer.getUUID()) || order.ticksLeft() != 0) continue;
                int count = Math.min(order.count(), TradeInventory.capacity(viewer.getInventory(), order.result()));
                if (!TradeInventory.tryGive(viewer.getInventory(), order.result(), count)) {
                    reject("inventory_full");
                    return;
                }
                queue.claim(station, order, count);
                if (base) game.team().setDirty();
                send(text("claimed", count, order.name()), false);
                return;
            }
        }
        reject("changed");
    }

    private List<Manufacturing.Station> stations() {
        return base ? BASE_STATIONS : FIELD_STATIONS;
    }

    private ItemStack craftOutput(Manufacturing.Recipe recipe) {
        var output = recipe.outputStack();
        // Unpacked gems should merge with the stacks generated as loot.
        if (output.is(Items.EMERALD) || output.is(Items.DIAMOND)) game.rules().applyLootStackLimit(output);
        return output;
    }

    private CraftView snapshot() {
        var team = game.team();
        var warehouse = base ? game.warehouseStorage() : null;
        var stock = new CraftMaterials(viewer, warehouse);
        var entries = new ArrayList<CraftView.Entry>();
        for (var recipe : game.manufacturing().recipes()) {
            if (!stations().contains(recipe.station()) || !recipe.visible(team)) continue;
            var output = craftOutput(recipe);
            if (!output.isEmpty()) entries.add(entry(stock, recipe, output));
        }
        var jobs = new ArrayList<CraftView.Job>();
        for (var station : stations()) {
            boolean busy = false;
            for (var order : queue.orders(station)) {
                boolean running = !busy && order.ticksLeft() > 0;
                busy |= order.ticksLeft() > 0;
                jobs.add(new CraftView.Job(order.id(), station, order.result(), order.name(),
                        order.playerName(), order.count(), order.batches(), Math.ceilDiv(order.ticksLeft(), 20),
                        running, order.owner().equals(viewer.getUUID())));
            }
        }
        boolean west = Operations.complete(team, Operations.WEST);
        boolean canInstall = base && !team.brewingInstalled && west
                && viewer.getInventory().items.stream().anyMatch(stack -> stack.is(Items.BREWING_STAND));
        Component brewing = Component.empty();
        if (base && !team.brewingInstalled) {
            brewing = west ? text("bring_brewing") : text("requires_quest", QuestBook.title(Operations.WEST));
        }
        Component gunsmith = base && !team.gunsmithInstalled ? text("bring_gunsmith") : Component.empty();
        return new CraftView(base, warehouse != null, team.brewingFuel, input(stock, Manufacturing.FUEL),
                brewing, canInstall, gunsmith, entries, jobs);
    }

    private CraftView.Entry entry(CraftMaterials stock, Manufacturing.Recipe recipe, ItemStack output) {
        var team = game.team();
        boolean learned = recipe.learned(team);
        boolean installed = recipe.station().installed(team);
        boolean full = recipe.ticks() > 0 && !queue.hasRoom(recipe.station(), viewer.getUUID());
        Component hint = Component.empty();
        if (!learned) {
            if (recipe.requiresRecipe() != null && !team.learnedRecipes.contains(recipe.requiresRecipe())) {
                hint = game.manufacturing().recipeRequirement(recipe);
            } else if (!recipe.available(team)) hint = recipe.id().equals(Operations.FISH_HEAT)
                    ? text("fishing_heat_hook_locked") : text("requires_quest", QuestBook.title(recipe.requires()));
            else hint = recipe.source().hint();
        } else if (!installed) {
            hint = text("station_locked", recipe.station().title());
        } else if (full) {
            hint = text("queue_full");
        }
        return new CraftView.Entry(recipe.id(), recipe.station(), output.copyWithCount(1), recipe.output().displayName(),
                recipe.output().count(), recipe.ticks(), recipe.inputs().stream().map(input -> input(stock, input)).toList(),
                learned, installed, full, hint);
    }

    private static CraftView.Input input(CraftMaterials stock, RaidConfig.Stack material) {
        return new CraftView.Input(material.create().copyWithCount(1), material.displayName(), material.count(),
                stock.inBackpack(material), stock.inWarehouse(material), material.kind() == Manufacturing.FUEL.kind()
                && material.id().equals(Manufacturing.FUEL.id()));
    }

    private void reject(String key) {
        send(text(key), true);
    }

    private void send(Component result, boolean failed) {
        var current = snapshot().save(viewer.registryAccess());
        if (result == null && current.equals(snapshot)) return;
        snapshot = current;
        PacketDistributor.sendToPlayer(viewer, new CraftWire.Update(containerId, session, snapshot, result, failed));
    }

    static Component text(String key, Object... args) {
        return Component.translatable("craftov.craft." + key, args);
    }
}

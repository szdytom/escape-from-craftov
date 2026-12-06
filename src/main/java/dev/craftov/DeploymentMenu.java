package dev.craftov;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class DeploymentMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Craftov.ID);
    static final DeferredHolder<MenuType<?>, MenuType<DeploymentMenu>> TYPE =
            MENUS.register("deployment", () -> new MenuType<>(DeploymentMenu::new, FeatureFlags.DEFAULT_FLAGS));

    private final ServerPlayer viewer;
    private final RaidServer game;
    private final BlockPos pos;
    private UUID session;
    private DeploymentView view;
    private int refreshTicks;
    private int serial;
    private int acknowledged;
    private Component problem;

    private DeploymentMenu(int id, Inventory inventory) {
        this(id, null, null, null);
    }

    private DeploymentMenu(int id, ServerPlayer viewer, RaidServer game, BlockPos pos) {
        super(TYPE.get(), id);
        this.viewer = viewer;
        this.game = game;
        this.pos = pos;
        if (viewer != null) session = UUID.randomUUID();
    }

    static void register(IEventBus bus) {
        MENUS.register(bus);
        bus.addListener(DeploymentMenu::registerPayloads);
    }

    static void open(ServerPlayer player, RaidServer game, BlockPos pos) {
        if (!game.validMenu(player, pos)) return;
        var id = player.openMenu(new SimpleMenuProvider((menuId, inventory, viewer) ->
                new DeploymentMenu(menuId, player, game, pos.immutable()), DeploymentView.text("title")));
        if (id.isPresent() && player.containerMenu instanceof DeploymentMenu menu) menu.refresh(true, null);
    }

    @Override
    public boolean stillValid(Player player) {
        return viewer == null || player == viewer && game.validMenu(viewer, pos);
    }

    @Override public void clicked(int slot, int button, ClickType click, Player player) {}
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer != null && stillValid(viewer) && ++refreshTicks >= 5) {
            refreshTicks = 0;
            refresh(false, null);
        }
    }

    DeploymentView view() { return view; }
    Component problem() { return problem; }
    void clearProblem() { problem = null; }
    boolean awaiting() { return serial != acknowledged; }

    enum Action { READY, UNREADY, LAUNCH, OBSERVE }

    void send(Action action, RaidDestination map) {
        if (session == null || awaiting()) return;
        problem = null;
        PacketDistributor.sendToServer(new Request(containerId, session, ++serial, action, map));
    }

    private void request(ServerPlayer player, Request request) {
        if (!stillValid(player) || !session.equals(request.session) || request.serial <= serial) return;
        serial = request.serial;
        Component rejection = switch (request.action) {
            case READY, UNREADY -> game.setDeploymentReady(viewer, request.action == Action.READY);
            case LAUNCH -> game.launch(request.map);
            case OBSERVE -> game.observe(viewer);
        };
        if (viewer.containerMenu == this) refresh(true, rejection);
    }

    private void refresh(boolean force, Component rejection) {
        var snapshot = game.deploymentView(viewer);
        if (!force && snapshot.equals(view)) return;
        view = snapshot;
        PacketDistributor.sendToPlayer(viewer, new Update(containerId, session, serial, view, rejection));
    }

    private void receive(Update update) {
        if (viewer != null || session != null && !session.equals(update.session) || update.serial < acknowledged) return;
        session = update.session;
        view = update.view;
        if (update.serial > acknowledged) problem = update.problem;
        acknowledged = update.serial;
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Update.TYPE, Update.CODEC, (message, context) -> {
            if (context.player().containerMenu instanceof DeploymentMenu menu && menu.containerId == message.menu) {
                menu.receive(message);
            }
        }).playToServer(Request.TYPE, Request.CODEC, (message, context) -> {
            if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof DeploymentMenu menu
                    && menu.containerId == message.menu) menu.request(player, message);
        });
    }

    private record Request(int menu, UUID session, int serial, Action action, RaidDestination map) implements CustomPacketPayload {
        private static final Type<Request> TYPE = new Type<>(Craftov.id("deployment_request"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.ofMember(Request::write, Request::read);

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(menu);
            buf.writeUUID(session);
            buf.writeVarInt(serial);
            buf.writeEnum(action);
            if (action == Action.LAUNCH) buf.writeEnum(map);
        }

        private static Request read(RegistryFriendlyByteBuf buf) {
            int menu = buf.readVarInt();
            UUID session = buf.readUUID();
            int serial = buf.readVarInt();
            var action = buf.readEnum(Action.class);
            return new Request(menu, session, serial, action, action == Action.LAUNCH ? buf.readEnum(RaidDestination.class) : null);
        }

        @Override public Type<Request> type() { return TYPE; }
    }

    private record Update(int menu, UUID session, int serial, DeploymentView view, Component problem) implements CustomPacketPayload {
        private static final Type<Update> TYPE = new Type<>(Craftov.id("deployment_update"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Update> CODEC = StreamCodec.ofMember(Update::write, Update::read);

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(menu);
            buf.writeUUID(session);
            buf.writeVarInt(serial);
            view.write(buf);
            FriendlyByteBuf.writeNullable(buf, problem, ComponentSerialization.STREAM_CODEC::encode);
        }

        private static Update read(RegistryFriendlyByteBuf buf) {
            return new Update(buf.readVarInt(), buf.readUUID(), buf.readVarInt(), DeploymentView.read(buf),
                    FriendlyByteBuf.readNullable(buf, ComponentSerialization.STREAM_CODEC::decode));
        }

        @Override public Type<Update> type() { return TYPE; }
    }
}

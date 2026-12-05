package dev.craftov;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class CraftWire {
    private CraftWire() {}

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Update.TYPE, Update.CODEC, (message, context) -> {
            if (context.player().containerMenu instanceof CraftMenu menu && menu.containerId == message.menu()) {
                menu.receive(message, context.player().registryAccess());
            }
        }).playToServer(Request.TYPE, Request.CODEC, (message, context) -> {
            if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof CraftMenu menu
                    && menu.containerId == message.menu()) menu.request(player, message);
        });
    }

    record Update(int menu, UUID session, CompoundTag snapshot, Component result, boolean error)
            implements CustomPacketPayload {
        static final Type<Update> TYPE = new Type<>(Craftov.id("craft_update"));
        static final StreamCodec<RegistryFriendlyByteBuf, Update> CODEC = StreamCodec.ofMember(Update::write, Update::read);

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(menu);
            buf.writeUUID(session);
            buf.writeNbt(snapshot);
            buf.writeBoolean(result != null);
            if (result != null) {
                ComponentSerialization.STREAM_CODEC.encode(buf, result);
                buf.writeBoolean(error);
            }
        }

        private static Update read(RegistryFriendlyByteBuf buf) {
            int menu = buf.readVarInt();
            UUID session = buf.readUUID();
            CompoundTag state = buf.readNbt();
            if (!buf.readBoolean()) return new Update(menu, session, state, null, false);
            return new Update(menu, session, state, ComponentSerialization.STREAM_CODEC.decode(buf), buf.readBoolean());
        }

        @Override public Type<Update> type() { return TYPE; }
    }

    enum Action { CRAFT, CLAIM, INSTALL }

    record Request(int menu, UUID session, int serial, Action action, String recipe, int batches, boolean remote,
                   int powder, int[] warehouse, UUID order) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(Craftov.id("craft_request"));
        static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.ofMember(Request::write, Request::read);

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(menu);
            buf.writeUUID(session);
            buf.writeVarInt(serial);
            buf.writeEnum(action);
            switch (action) {
                case CRAFT -> {
                    buf.writeUtf(recipe, 64);
                    buf.writeVarInt(batches);
                    buf.writeBoolean(remote);
                    buf.writeVarInt(powder);
                    buf.writeVarIntArray(warehouse);
                }
                case CLAIM -> buf.writeUUID(order);
                case INSTALL -> { }
            }
        }

        private static Request read(RegistryFriendlyByteBuf buf) {
            int menu = buf.readVarInt();
            UUID session = buf.readUUID();
            int serial = buf.readVarInt();
            var action = buf.readEnum(Action.class);
            return switch (action) {
                case CRAFT -> new Request(menu, session, serial, action, buf.readUtf(64), buf.readVarInt(),
                        buf.readBoolean(), buf.readVarInt(), buf.readVarIntArray(65), null);
                case CLAIM -> new Request(menu, session, serial, action, null, 0, false, 0, null, buf.readUUID());
                case INSTALL -> new Request(menu, session, serial, action, null, 0, false, 0, null, null);
            };
        }

        @Override public Type<Request> type() { return TYPE; }
    }
}

package dev.craftov;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.payload.ClientboundCustomSetTimePayload;

public final class RaidDaylight {
    private static final long TICKS_PER_DAY = 24_000;

    private RaidDaylight() {}

    private record ClientCycle() implements CustomPacketPayload {
        private static final Type<ClientCycle> TYPE = new Type<>(Craftov.id("raid_daylight_cycle"));

        @Override
        public Type<ClientCycle> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        // The negotiated channel marks clients without the old night-skipping mixin.
        event.registrar("1").optional().playToClient(ClientCycle.TYPE, StreamCodec.unit(new ClientCycle()),
                (message, context) -> {});
    }

    static void advanceToMorning(ServerLevel overworld) {
        // The raid dimensions share the overworld clock.
        long currentDay = Math.floorDiv(overworld.getDayTime(), TICKS_PER_DAY);
        overworld.setDayTime((currentDay + 1) * TICKS_PER_DAY);
    }

    private static boolean needsServerTime(ServerPlayer player) {
        return RaidDestination.isArena(player.level().dimension()) && !player.connection.hasChannel(ClientCycle.TYPE);
    }

    static void syncLegacyClient(ServerPlayer player) {
        if (needsServerTime(player)) {
            var level = player.serverLevel();
            player.connection.send(new ClientboundSetTimePacket(level.getGameTime(), level.getDayTime(), false));
        }
    }

    public static Packet<?> forClient(Packet<?> packet, ServerPlayer player) {
        // Keep local ticking disabled on legacy clients, including when Minecraft syncs time on arrival.
        if (packet instanceof ClientboundCustomPayloadPacket custom
                && custom.payload() instanceof ClientboundCustomSetTimePayload time
                && time.gameRule() && needsServerTime(player)) {
            return new ClientboundCustomPayloadPacket(new ClientboundCustomSetTimePayload(time.gameTime(),
                    time.dayTime(), false, time.dayTimeFraction(), time.dayTimePerTick()));
        }
        if (packet instanceof ClientboundSetTimePacket time && time.getDayTime() >= 0 && needsServerTime(player)) {
            return new ClientboundSetTimePacket(time.getGameTime(), time.getDayTime(), false);
        }
        return packet;
    }
}

package dev.craftov;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Replaces the raid-wide map waypoint; a null point clears it. */
record RaidWaypointRequest(RaidLayout.Point point) implements CustomPacketPayload {
    static final Type<RaidWaypointRequest> TYPE = new Type<>(Craftov.id("raid_waypoint"));
    static final StreamCodec<FriendlyByteBuf, RaidWaypointRequest> CODEC =
            StreamCodec.ofMember(RaidWaypointRequest::write, RaidWaypointRequest::read);

    static void register(RegisterPayloadHandlersEvent event, RaidServer game) {
        event.registrar("1").optional().playToServer(TYPE, CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player) game.setWaypoint(player, request.point());
        });
    }

    @Override
    public Type<RaidWaypointRequest> type() {
        return TYPE;
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeNullable(point, (out, value) -> {
            out.writeVarInt(value.x());
            out.writeVarInt(value.z());
        });
    }

    private static RaidWaypointRequest read(FriendlyByteBuf buffer) {
        return new RaidWaypointRequest(buffer.readNullable(
                in -> new RaidLayout.Point(in.readVarInt(), in.readVarInt())));
    }
}

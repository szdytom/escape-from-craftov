package dev.craftov;

import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

record RaidMapPlayers(List<Marker> markers, Rescue rescue, int totemTicks, RaidLayout.Point waypoint)
        implements CustomPacketPayload {
    static final Type<RaidMapPlayers> TYPE = new Type<>(Craftov.id("raid_map_players_v7"));
    static final StreamCodec<FriendlyByteBuf, RaidMapPlayers> CODEC =
            StreamCodec.of((buffer, players) -> players.write(buffer, true), buffer -> read(buffer, true));
    static final int NO_TOTEM = -1;
    static final int MAX_PLAYERS = 32;

    record Marker(UUID player, String name, double x, double y, double z, boolean dead, boolean downed, int downedTicks) {}

    record Rescue(UUID target, int remainingTicks, int durationTicks) {}

    record Legacy(RaidMapPlayers players) implements CustomPacketPayload {
        static final Type<Legacy> TYPE = new Type<>(Craftov.id("raid_map_players_v6"));
        static final StreamCodec<FriendlyByteBuf, Legacy> CODEC = StreamCodec.of(
                (buffer, legacy) -> legacy.players.write(buffer, false), buffer -> new Legacy(read(buffer, false)));

        @Override
        public Type<Legacy> type() {
            return TYPE;
        }
    }

    @Override
    public Type<RaidMapPlayers> type() {
        return TYPE;
    }

    void sendTo(ServerPlayer player) {
        if (player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, this);
        else if (player.connection.hasChannel(Legacy.TYPE)) PacketDistributor.sendToPlayer(player, new Legacy(this));
    }

    private void write(FriendlyByteBuf buffer, boolean hasHeight) {
        buffer.writeVarInt(markers.size());
        for (var marker : markers) {
            buffer.writeUUID(marker.player);
            buffer.writeUtf(marker.name, 64);
            buffer.writeDouble(marker.x);
            if (hasHeight) buffer.writeDouble(marker.y);
            buffer.writeDouble(marker.z);
            buffer.writeBoolean(marker.dead);
            buffer.writeBoolean(marker.downed);
            buffer.writeVarInt(marker.downedTicks);
        }
        buffer.writeNullable(rescue, (out, progress) -> {
            out.writeUUID(progress.target);
            out.writeVarInt(progress.remainingTicks);
            out.writeVarInt(progress.durationTicks);
        });
        buffer.writeByte(totemTicks);
        buffer.writeNullable(waypoint, (out, point) -> {
            out.writeVarInt(point.x());
            out.writeVarInt(point.z());
        });
    }

    private static RaidMapPlayers read(FriendlyByteBuf buffer, boolean hasHeight) {
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_PLAYERS) throw new DecoderException("Invalid Craftov map player count");
        var markers = new ArrayList<Marker>(count);
        for (int index = 0; index < count; index++) {
            markers.add(new Marker(buffer.readUUID(), buffer.readUtf(64), buffer.readDouble(),
                    hasHeight ? buffer.readDouble() : Double.NaN, buffer.readDouble(),
                    buffer.readBoolean(), buffer.readBoolean(), buffer.readVarInt()));
        }
        Rescue rescue = buffer.readNullable(in -> new Rescue(in.readUUID(), in.readVarInt(), in.readVarInt()));
        int totemTicks = buffer.readByte();
        RaidLayout.Point waypoint = buffer.readNullable(in -> new RaidLayout.Point(in.readVarInt(), in.readVarInt()));
        return new RaidMapPlayers(List.copyOf(markers), rescue, totemTicks, waypoint);
    }
}

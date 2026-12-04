package dev.searchablecrates;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record CrateReveal(int containerId, Rarity rarity) implements CustomPacketPayload {
    private static final Type<CrateReveal> TYPE = new Type<>(SearchableCrates.id("crate_reveal"));
    private static final StreamCodec<FriendlyByteBuf, CrateReveal> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CrateReveal::containerId,
            Rarity.STREAM_CODEC, CrateReveal::rarity,
            CrateReveal::new);

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC, (reveal, context) -> CrateScreen.playReveal(reveal));
    }

    @Override
    public Type<CrateReveal> type() {
        return TYPE;
    }

    void sendTo(ServerPlayer player) {
        if (player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, this);
    }
}

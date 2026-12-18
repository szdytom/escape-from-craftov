package dev.craftov;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Required handshake marker. Increment only when older clients must be excluded. */
record CraftovProtocol() implements CustomPacketPayload {
    private static final String VERSION = "1";
    private static final Type<CraftovProtocol> TYPE = new Type<>(Craftov.id("protocol"));

    static void register(RegisterPayloadHandlersEvent event) {
        // NeoForge checks the channel during negotiation. No packet needs to be sent.
        event.registrar(VERSION).configurationToClient(TYPE, StreamCodec.unit(new CraftovProtocol()),
                (message, context) -> {});
    }

    @Override
    public Type<CraftovProtocol> type() {
        return TYPE;
    }
}

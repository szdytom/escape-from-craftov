package dev.craftovsuppression;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Required handshake marker. Increment only when older clients must be excluded. */
record SuppressionProtocol() implements CustomPacketPayload {
    private static final String VERSION = "1";
    private static final Type<SuppressionProtocol> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Suppression.ID, "protocol"));

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(VERSION).configurationToClient(TYPE, StreamCodec.unit(new SuppressionProtocol()),
                (message, context) -> {});
    }

    @Override
    public Type<SuppressionProtocol> type() {
        return TYPE;
    }
}

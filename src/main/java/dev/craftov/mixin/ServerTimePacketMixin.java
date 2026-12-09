package dev.craftov.mixin;

import dev.craftov.RaidDaylight;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ServerCommonPacketListenerImpl.class)
abstract class ServerTimePacketMixin {
    @ModifyVariable(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",
            at = @At("HEAD"), argsOnly = true)
    private Packet<?> craftov$useServerTimeForLegacyClient(Packet<?> packet) {
        if ((Object) this instanceof ServerGamePacketListenerImpl connection) {
            return RaidDaylight.forClient(packet, connection.player);
        }
        return packet;
    }
}

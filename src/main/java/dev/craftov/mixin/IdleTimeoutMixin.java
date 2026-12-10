package dev.craftov.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.craftov.Craftov;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class IdleTimeoutMixin {
    @Shadow public ServerPlayer player;

    @WrapWithCondition(method = "tick", slice = @Slice(from = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/server/MinecraftServer;getPlayerIdleTimeout()I")), at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;disconnect(Lnet/minecraft/network/chat/Component;)V"),
            allow = 1)
    private boolean craftov$disconnectIdlePlayerAtBase(ServerGamePacketListenerImpl connection, Component reason) {
        return Craftov.isAtBase(player);
    }

    @WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;checkMovementStatistics(DDD)V"), allow = 1)
    private void craftov$recordWalkingAtBase(ServerPlayer player, double dx, double dy, double dz,
                                            Operation<Void> original) {
        original.call(player, dx, dy, dz);
        if ((dx != 0 || dz != 0) && Craftov.isAtBase(player)) player.resetLastActionTime();
    }
}

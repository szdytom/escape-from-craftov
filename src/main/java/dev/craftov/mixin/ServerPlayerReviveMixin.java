package dev.craftov.mixin;

import dev.craftov.Craftov;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerReviveMixin {
    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
    private void craftov$preventDownedDrop(boolean wholeStack, CallbackInfoReturnable<Boolean> result) {
        var player = (ServerPlayer) (Object) this;
        if (Craftov.isDowned(player)) {
            player.containerMenu.sendAllDataToRemote();
            result.setReturnValue(false);
        }
    }
}

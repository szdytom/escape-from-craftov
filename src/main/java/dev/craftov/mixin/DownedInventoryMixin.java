package dev.craftov.mixin;

import dev.craftov.Craftov;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class DownedInventoryMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = {"handleContainerClick", "handlePlaceRecipe"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V", shift = At.Shift.AFTER),
            cancellable = true, require = 2)
    private void craftov$preventDownedInventoryChange(CallbackInfo callback) {
        if (Craftov.isDowned(player)) {
            player.containerMenu.sendAllDataToRemote();
            callback.cancel();
        }
    }
}

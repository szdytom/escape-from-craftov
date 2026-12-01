package dev.craftovweight.mixin;

import dev.craftovweight.WeightHunger;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    @Inject(method = "checkMovementStatistics", at = @At("TAIL"))
    private void craftovWeight$exhaustion(double x, double y, double z, CallbackInfo callback) {
        WeightHunger.onMove((ServerPlayer) (Object) this, x, y, z);
    }
}

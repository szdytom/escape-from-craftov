package dev.craftov.mixin;

import com.tacz.guns.client.input.InteractKey;
import dev.craftov.RaidLootClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = InteractKey.class, remap = false)
abstract class TaczInteractKeyMixin {
    @Inject(method = "onInteractPress(Z)Z", at = @At("HEAD"), cancellable = true)
    private static void craftov$pickUpGroundItem(boolean fromController, CallbackInfoReturnable<Boolean> callback) {
        if (RaidLootClient.pickUpWithGun(fromController)) callback.setReturnValue(true);
    }
}

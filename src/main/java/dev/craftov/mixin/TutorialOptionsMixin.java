package dev.craftov.mixin;

import dev.craftov.GunTutorialClient;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Options.class)
abstract class TutorialOptionsMixin {
    @Inject(method = "processOptionsForge", at = @At("TAIL"))
    private void craftov$processTutorialOptions(Options.FieldAccess fields, CallbackInfo callback) {
        GunTutorialClient.processOptions(fields);
    }
}

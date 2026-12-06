package dev.craftov.mixin;

import com.tacz.guns.api.client.animation.ObjectAnimationRunner;
import dev.craftov.TaczReloadAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ObjectAnimationRunner.class, remap = false)
abstract class TaczAnimationRunnerMixin implements TaczReloadAnimation {
    @Unique private double craftov$reloadTimeMultiplier = 1.0;

    @Override
    public void craftov$setReloadTimeMultiplier(double multiplier) {
        craftov$reloadTimeMultiplier = multiplier;
    }

    @ModifyVariable(method = "updateProgress", at = @At("HEAD"), argsOnly = true)
    private long craftov$scaleReloadFrame(long elapsed) {
        return craftov$reloadTimeMultiplier == 1.0 ? elapsed : Math.round(elapsed / craftov$reloadTimeMultiplier);
    }
}

package dev.craftov.mixin;

import com.tacz.guns.entity.shooter.ShooterDataHolder;
import dev.craftov.TaczReloadTiming;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = ShooterDataHolder.class, remap = false)
abstract class TaczShooterDataMixin implements TaczReloadTiming {
    @Unique private double craftov$reloadTimeMultiplier = 1.0;

    @Override
    public double craftov$reloadTimeMultiplier() {
        return craftov$reloadTimeMultiplier;
    }

    @Override
    public void craftov$setReloadTimeMultiplier(double multiplier) {
        craftov$reloadTimeMultiplier = multiplier;
    }
}

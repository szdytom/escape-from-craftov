package dev.craftov.mixin;

import com.tacz.guns.api.entity.ReloadState;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.item.ModernKineticGunItem;
import dev.craftov.NpcSuppressionShot;
import dev.craftov.Ornaments;
import dev.craftov.TaczReloadTiming;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ModernKineticGunItem.class, remap = false)
abstract class TaczKineticGunMixin {
    @ModifyVariable(method = "doBulletSpread", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float craftov$adjustBulletSpeed(float speed, ShooterDataHolder data, ItemStack stack, LivingEntity shooter,
                                            Projectile bullet, int shotIndex, float initialSpeed, float inaccuracy,
                                            float pitch, float yaw) {
        return speed * Ornaments.bulletSpeedMultiplier(shooter);
    }

    @ModifyVariable(method = "doBulletSpread", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private float craftov$adjustNpcSpread(float spread, ShooterDataHolder data, ItemStack stack, LivingEntity shooter,
                                          Projectile bullet, int shotIndex, float speed, float inaccuracy,
                                          float pitch, float yaw) {
        return shooter instanceof NpcSuppressionShot shot ? shot.adjustNpcShotSpread(spread) : spread;
    }

    @Inject(method = "tickReload", at = @At("RETURN"))
    private void craftov$scaleReloadCountdown(ShooterDataHolder data, ItemStack stack, LivingEntity shooter,
                                              CallbackInfoReturnable<ReloadState> result) {
        ReloadState state = result.getReturnValue();
        double multiplier = TaczReloadTiming.multiplier(data);
        if (multiplier != 1.0 && state.getCountDown() > 0) {
            state.setCountDown(Math.round(state.getCountDown() * multiplier));
        }
    }
}

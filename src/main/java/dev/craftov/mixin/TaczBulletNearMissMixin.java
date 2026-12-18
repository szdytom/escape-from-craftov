package dev.craftov.mixin;

import com.tacz.guns.entity.EntityKineticBullet;
import dev.craftov.GunnerAlarms;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityKineticBullet.class, remap = false)
abstract class TaczBulletNearMissMixin {
    @Inject(method = "onBulletTick", at = @At("HEAD"))
    private void craftov$notifyNearMiss(CallbackInfo callback) {
        var bullet = (EntityKineticBullet) (Object) this;
        if (bullet.level().isClientSide) return;
        var from = bullet.position();
        var to = from.add(bullet.getDeltaMovement());
        GunnerAlarms.bulletPassed(bullet, from, to);
    }
}

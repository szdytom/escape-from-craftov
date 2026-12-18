package dev.craftov.mixin;

import com.entropy.tacz_turrets.turret.TurretEntity;
import dev.craftov.CombatSight;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class SentryVisionMixin {
    @Inject(method = "hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void craftov$unifiedSentrySight(Entity target, CallbackInfoReturnable<Boolean> callback) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self instanceof TurretEntity && target instanceof LivingEntity living
                && living.level() == self.level()) {
            callback.setReturnValue(CombatSight.hasSightTo(self.level(), self.getEyePosition(), living, self));
        }
    }
}

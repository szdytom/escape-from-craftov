package dev.craftov.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tacz.guns.entity.EntityKineticBullet;
import dev.craftov.BulletExecutionHit;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.entity.PartEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityKineticBullet.class, remap = false)
abstract class TaczBulletHitMixin implements BulletExecutionHit {
    @Unique private float craftov$healthBeforeHit = Float.NaN;

    // TaCZ applies two damage sources per bullet. Both must use the same pre-hit health.
    @WrapOperation(method = "tacAttackEntity", at = @At(value = "INVOKE", ordinal = 0, remap = true,
            target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean craftov$recordHitHealth(Entity hitPart, DamageSource source, float damage, Operation<Boolean> original) {
        Entity target = hitPart instanceof PartEntity<?> part ? part.getParent() : hitPart;
        craftov$healthBeforeHit = target instanceof LivingEntity living ? living.getHealth() : Float.NaN;
        return original.call(hitPart, source, damage);
    }

    @Inject(method = "tacAttackEntity", at = @At("RETURN"))
    private void craftov$clearHitHealth(CallbackInfo callback) {
        craftov$healthBeforeHit = Float.NaN;
    }

    @Override
    public float craftov$healthBeforeHit(float currentHealth) {
        return Float.isNaN(craftov$healthBeforeHit) ? currentHealth : craftov$healthBeforeHit;
    }

    @Override
    public void craftov$consumeExecution() {
        craftov$healthBeforeHit = Float.POSITIVE_INFINITY;
    }
}

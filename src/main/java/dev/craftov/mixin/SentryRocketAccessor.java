package dev.craftov.mixin;

import com.tacz.guns.entity.EntityKineticBullet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = EntityKineticBullet.class, remap = false)
public interface SentryRocketAccessor {
    @Accessor("explosion")
    boolean craftov$isExplosive();

    @Accessor("explosionDamage")
    void craftov$setExplosionDamage(float damage);

    @Accessor("explosionDestroyBlock")
    void craftov$setExplosionDestroyBlock(boolean destroy);
}

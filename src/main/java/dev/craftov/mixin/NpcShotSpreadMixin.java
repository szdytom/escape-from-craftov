package dev.craftov.mixin;

import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.item.ModernKineticGunItem;
import dev.craftov.NpcSuppressionShot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ModernKineticGunItem.class, remap = false)
abstract class NpcShotSpreadMixin {
    @ModifyVariable(method = "doBulletSpread", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private float craftov$adjustNpcSpread(float spread, ShooterDataHolder data, ItemStack stack, LivingEntity shooter,
                                          Projectile bullet, int shotIndex, float speed, float inaccuracy,
                                          float pitch, float yaw) {
        return shooter instanceof NpcSuppressionShot shot ? shot.adjustNpcShotSpread(spread) : spread;
    }
}

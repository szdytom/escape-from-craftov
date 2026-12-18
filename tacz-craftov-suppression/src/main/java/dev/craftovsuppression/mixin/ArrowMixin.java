package dev.craftovsuppression.mixin;

import dev.craftovsuppression.Suppression;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AbstractArrow.class)
abstract class ArrowMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult craftovSuppression$sampleArrowNearMiss(Level level, ClipContext context) {
        BlockHitResult result = level.clip(context);
        if (level instanceof ServerLevel) {
            Vec3 end = result.getType() == HitResult.Type.MISS ? context.getTo() : result.getLocation();
            Suppression.sampleArrow((AbstractArrow) (Object) this, context.getFrom(), end);
        }
        return result;
    }
}

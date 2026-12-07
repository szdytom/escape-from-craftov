package dev.searchablecrates.mixin;

import dev.searchablecrates.LootBag;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;",
            at = @At("RETURN"), cancellable = true)
    private void searchableCrates$pickLootBag(Entity camera, double blockRange, double entityRange, float partialTick,
                                               CallbackInfoReturnable<HitResult> cir) {
        if (camera.isSpectator() || !(cir.getReturnValue() instanceof BlockHitResult blockHit)) return;
        var eye = camera.getEyePosition(partialTick);
        if (!blockHit.getLocation().closerThan(eye, entityRange)) return;
        var level = camera.level();
        var pos = blockHit.getBlockPos();
        var context = CollisionContext.of(camera);
        if (!level.getBlockState(pos).getCollisionShape(level, pos, context).isEmpty()) return;

        // The vanilla outline ray can stop at grass or vines that the bag occupies.
        var reach = camera.getViewVector(partialTick).scale(entityRange);
        var end = level.clip(new ClipContext(eye, eye.add(reach), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, context)).getLocation();
        var hit = ProjectileUtil.getEntityHitResult(camera, eye, end,
                camera.getBoundingBox().expandTowards(reach).inflate(1),
                entity -> !entity.isSpectator() && entity.isPickable(), eye.distanceToSqr(end));
        if (hit != null && hit.getEntity() instanceof LootBag && hit.getLocation().closerThan(eye, entityRange)) {
            cir.setReturnValue(hit);
        }
    }
}

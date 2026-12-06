package dev.craftov.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tacz.guns.api.client.animation.AnimationController;
import com.tacz.guns.api.client.animation.ObjectAnimation;
import com.tacz.guns.api.client.animation.statemachine.AnimationStateContext;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.client.animation.statemachine.GunAnimationStateContext;
import dev.craftov.TaczReloadAnimation;
import dev.craftov.TaczReloadTiming;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AnimationStateContext.class, remap = false)
abstract class TaczAnimationContextMixin {
    @WrapOperation(method = "runAnimation", at = @At(value = "INVOKE", target =
            "Lcom/tacz/guns/api/client/animation/AnimationController;runAnimation(ILjava/lang/String;Lcom/tacz/guns/api/client/animation/ObjectAnimation$PlayType;F)V"))
    private void craftov$scaleReloadAnimation(AnimationController controller, int track, String name,
                                               ObjectAnimation.PlayType playType, float blendTime, Operation<Void> original) {
        double multiplier = 1.0;
        if ((Object) this instanceof GunAnimationStateContext && name.startsWith("reload_")
                && Minecraft.getInstance().getCameraEntity() instanceof Player player) {
            multiplier = TaczReloadTiming.multiplier(IGunOperator.fromLivingEntity(player).getDataHolder());
        }
        original.call(controller, track, name, playType, (float) (blendTime * multiplier));
        if (multiplier == 1.0 || !controller.containPrototype(name)) return;
        var runner = controller.getAnimation(track);
        if (runner == null) return;
        if (runner.getTransitionTo() != null) runner = runner.getTransitionTo();
        ((TaczReloadAnimation) runner).craftov$setReloadTimeMultiplier(multiplier);
    }
}

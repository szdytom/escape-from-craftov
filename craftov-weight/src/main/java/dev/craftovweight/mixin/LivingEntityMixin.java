package dev.craftovweight.mixin;

import dev.craftovweight.WeightMovement;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Inject(method = "setSprinting", at = @At("HEAD"), cancellable = true)
    private void inventoryWeight$preventSprint(boolean sprinting, CallbackInfo callback) {
        if (sprinting && (Object) this instanceof Player player && !WeightMovement.canSprint(player)) callback.cancel();
    }

    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void inventoryWeight$preventJump(CallbackInfo callback) {
        if ((Object) this instanceof Player player && !WeightMovement.canJump(player)) callback.cancel();
    }
}

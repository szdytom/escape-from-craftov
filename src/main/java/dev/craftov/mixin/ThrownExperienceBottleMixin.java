package dev.craftov.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.craftov.Craftov;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.ThrownExperienceBottle;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ThrownExperienceBottle.class)
abstract class ThrownExperienceBottleMixin {
    @WrapOperation(method = "onHit", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"))
    private void craftov$dropRaidExperience(ServerLevel level, Vec3 position, int amount, Operation<Void> original) {
        if (!Craftov.dropBottledExperience(level, position)) original.call(level, position, amount);
    }
}

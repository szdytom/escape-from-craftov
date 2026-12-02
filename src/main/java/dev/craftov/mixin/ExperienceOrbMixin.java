package dev.craftov.mixin;

import dev.craftov.RaidExperience;
import net.minecraft.world.entity.ExperienceOrb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ExperienceOrb.class)
abstract class ExperienceOrbMixin {
    @Inject(method = "canMerge(Lnet/minecraft/world/entity/ExperienceOrb;II)Z", at = @At("HEAD"), cancellable = true)
    private static void craftov$keepRaidOrbSeparate(ExperienceOrb candidate, int group, int value,
                                                   CallbackInfoReturnable<Boolean> callback) {
        if (RaidExperience.isRaidOrb(candidate)) callback.setReturnValue(false);
    }

    @Inject(method = "canMerge(Lnet/minecraft/world/entity/ExperienceOrb;)Z", at = @At("HEAD"), cancellable = true)
    private void craftov$keepRaidOrbFromAbsorbing(ExperienceOrb candidate, CallbackInfoReturnable<Boolean> callback) {
        if (RaidExperience.isRaidOrb((ExperienceOrb) (Object) this)) callback.setReturnValue(false);
    }
}

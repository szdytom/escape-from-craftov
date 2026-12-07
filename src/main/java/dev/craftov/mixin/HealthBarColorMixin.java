package dev.craftov.mixin;

import dev.craftov.CraftovHealthBars;
import fuzs.healthbars.config.ClientConfig;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "fuzs.healthbars.client.helper.HealthBarHelper", remap = false)
abstract class HealthBarColorMixin {
    @Inject(method = "getBarColor", at = @At("RETURN"), cancellable = true)
    private static void craftov$color(LivingEntity target, ClientConfig.BarColors colors,
                                      CallbackInfoReturnable<BossBarColor> callback) {
        var original = callback.getReturnValue();
        var color = CraftovHealthBars.color(target, original);
        if (color != original) callback.setReturnValue(color);
    }
}

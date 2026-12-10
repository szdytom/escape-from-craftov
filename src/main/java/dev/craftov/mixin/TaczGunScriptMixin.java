package dev.craftov.mixin;

import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import dev.craftov.BaseRange;
import dev.craftov.TaczReloadTiming;
import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ModernKineticGunScriptAPI.class, remap = false)
abstract class TaczGunScriptMixin {
    @Shadow private ShooterDataHolder dataHolder;
    @Shadow private LivingEntity shooter;

    @Inject(method = "reduceAmmoOnce", at = @At("HEAD"), cancellable = true)
    private void craftov$usePracticeRound(CallbackInfoReturnable<Boolean> result) {
        if (BaseRange.practicing(shooter)) result.setReturnValue(true);
    }

    @ModifyArg(method = "shootOnce", index = 0, at = @At(value = "INVOKE", target =
            "Lcom/tacz/guns/util/CycleTaskHelper;addCycleTask(Ljava/util/function/BooleanSupplier;JI)V"))
    private BooleanSupplier craftov$keepBurstInItsMode(BooleanSupplier fire) {
        if (!(shooter instanceof net.minecraft.server.level.ServerPlayer player)) return fire;
        boolean practice = BaseRange.practicing(player);
        return () -> practice == BaseRange.practicing(player) && fire.getAsBoolean();
    }

    // Default and Lua-scripted reloads both read this clock. Adjustments arrive in script time.
    @Inject(method = "getReloadTime", at = @At("RETURN"), cancellable = true)
    private void craftov$scaleReloadElapsed(CallbackInfoReturnable<Long> result) {
        double multiplier = TaczReloadTiming.multiplier(dataHolder);
        if (multiplier != 1.0) result.setReturnValue(Math.round(result.getReturnValueJ() / multiplier));
    }

    @ModifyVariable(method = "adjustReloadTime", at = @At("HEAD"), argsOnly = true)
    private long craftov$scaleReloadAdjustment(long adjustment) {
        double multiplier = TaczReloadTiming.multiplier(dataHolder);
        return multiplier == 1.0 ? adjustment : Math.round(adjustment * multiplier);
    }
}

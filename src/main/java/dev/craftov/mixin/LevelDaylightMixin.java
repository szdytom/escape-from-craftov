package dev.craftov.mixin;

import dev.craftov.RaidDaylight;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class LevelDaylightMixin implements LevelAccessor {
    @Override
    public long dayTime() {
        return ((Level) (Object) this).getDayTime();
    }

    @Inject(method = "getDayTime", at = @At("RETURN"), cancellable = true)
    private void craftov$useRaidDaylight(CallbackInfoReturnable<Long> callback) {
        if ((Object) this instanceof ServerLevel level) {
            long worldTime = callback.getReturnValueJ();
            long raidTime = RaidDaylight.serverTime(level, worldTime);
            if (worldTime != raidTime) callback.setReturnValue(raidTime);
        }
    }
}

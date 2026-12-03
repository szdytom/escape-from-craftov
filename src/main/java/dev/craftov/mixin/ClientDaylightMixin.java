package dev.craftov.mixin;

import dev.craftov.RaidDaylight;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ClientLevel.class)
abstract class ClientDaylightMixin {
    @ModifyArg(method = "tickTime", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;setDayTime(J)V"))
    private long craftov$skipRaidNight(long nextTime) {
        return RaidDaylight.clientTime((ClientLevel) (Object) this, nextTime);
    }
}

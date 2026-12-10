package dev.craftov.mixin;

import net.minecraft.server.dedicated.DedicatedServerProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(DedicatedServerProperties.class)
abstract class DedicatedServerPropertiesMixin {
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/dedicated/DedicatedServerProperties;getMutable(Ljava/lang/String;I)Lnet/minecraft/server/dedicated/Settings$MutableValue;"),
            index = 1, allow = 1)
    private int craftov$defaultIdleTimeoutMinutes(int originalDefault) {
        return 15;
    }
}

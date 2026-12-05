package dev.craftov.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import top.theillusivec4.curios.client.KeyRegistry;

@Mixin(value = KeyRegistry.class, remap = false)
abstract class CuriosKeyMappingMixin {
    @ModifyArg(method = "<clinit>", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/KeyMapping;<init>(Ljava/lang/String;ILjava/lang/String;)V"), index = 1)
    private static int craftov$openCuriosDefault(int key) {
        return InputConstants.UNKNOWN.getValue();
    }
}

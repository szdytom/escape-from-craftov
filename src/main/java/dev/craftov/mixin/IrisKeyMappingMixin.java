package dev.craftov.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.Iris", remap = false)
abstract class IrisKeyMappingMixin {
    @ModifyArg(method = "onEarlyInitialize", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/KeyMapping;<init>(Ljava/lang/String;Lcom/mojang/blaze3d/platform/InputConstants$Type;ILjava/lang/String;)V"),
            index = 2, require = 0)
    private int craftov$irisKeyDefault(String name, InputConstants.Type type, int key, String category) {
        return switch (name) {
            case "iris.keybind.reload" -> InputConstants.UNKNOWN.getValue();
            case "iris.keybind.shaderPackSelection" -> InputConstants.KEY_I;
            default -> key;
        };
    }
}

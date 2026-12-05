package dev.craftovsuppression.mixin;

import dev.craftovsuppression.SuppressionClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;getMainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
    private void craftovSuppression$beforeHud(DeltaTracker delta, boolean renderLevel, CallbackInfo ci) {
        SuppressionClient.render();
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void craftovSuppression$close(CallbackInfo ci) {
        SuppressionClient.releaseEffect();
    }
}

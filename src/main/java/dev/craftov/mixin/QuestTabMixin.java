package dev.craftov.mixin;

import earth.terrarium.heracles.client.ui.QuestTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = QuestTab.class, remap = false)
abstract class QuestTabMixin {
    @Inject(method = "canEdit", at = @At("HEAD"), cancellable = true)
    private static void craftov$disableEditing(CallbackInfoReturnable<Boolean> result) {
        result.setReturnValue(false);
    }
}

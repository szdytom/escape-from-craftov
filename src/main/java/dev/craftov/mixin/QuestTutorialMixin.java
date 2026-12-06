package dev.craftov.mixin;

import earth.terrarium.heracles.client.handlers.QuestTutorial;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = QuestTutorial.class, remap = false)
abstract class QuestTutorialMixin {
    @Shadow private static String tutorialText;
    @Unique private static String craftov$defaultTutorial;

    @Inject(method = "<clinit>", at = @At("RETURN"))
    private static void craftov$rememberDefaultTutorial(CallbackInfo callback) {
        craftov$defaultTutorial = tutorialText;
    }

    @Inject(method = "tutorialText", at = @At("RETURN"), cancellable = true)
    private static void craftov$localizeDefaultTutorial(CallbackInfoReturnable<String> result) {
        if (craftov$defaultTutorial.equals(result.getReturnValue())) {
            result.setReturnValue(Component.translatableWithFallback("quest.craftov.tutorial",
                    craftov$defaultTutorial).getString());
        }
    }
}

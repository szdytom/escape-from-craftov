package dev.craftov.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.tutorial.Tutorial;
import net.minecraft.client.tutorial.TutorialSteps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Tutorial.class)
abstract class TutorialMixin {
    @Shadow public abstract Minecraft getMinecraft();
    @Shadow public abstract void setStep(TutorialSteps step);

    @Inject(method = "start", at = @At("HEAD"))
    private void craftov$skipSavedSurvivalTutorial(CallbackInfo callback) {
        TutorialSteps saved = getMinecraft().options.tutorialStep;
        TutorialSteps step = craftov$skipSurvivalTutorial(saved);
        if (step != saved) {
            setStep(step);
        }
    }

    @ModifyVariable(method = "setStep", at = @At("HEAD"), argsOnly = true)
    private TutorialSteps craftov$skipSurvivalTutorial(TutorialSteps step) {
        return step == TutorialSteps.MOVEMENT ? step : TutorialSteps.NONE;
    }
}

package dev.craftovsuppression.mixin;

import dev.craftovsuppression.SpatialAudioFocus;
import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
    @Shadow @Final private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;

    @Redirect(method = "play", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/sounds/SoundInstance;getX()D"))
    private double craftovSuppression$playX(SoundInstance sound) {
        return SpatialAudioFocus.x(sound);
    }

    @Redirect(method = "play", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/sounds/SoundInstance;getY()D"))
    private double craftovSuppression$playY(SoundInstance sound) {
        return SpatialAudioFocus.y(sound);
    }

    @Redirect(method = "play", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/sounds/SoundInstance;getZ()D"))
    private double craftovSuppression$playZ(SoundInstance sound) {
        return SpatialAudioFocus.z(sound);
    }

    @Redirect(method = "tickNonPaused", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/sounds/TickableSoundInstance;getX()D"))
    private double craftovSuppression$tickX(TickableSoundInstance sound) {
        return SpatialAudioFocus.x(sound);
    }

    @Redirect(method = "tickNonPaused", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/sounds/TickableSoundInstance;getY()D"))
    private double craftovSuppression$tickY(TickableSoundInstance sound) {
        return SpatialAudioFocus.y(sound);
    }

    @Redirect(method = "tickNonPaused", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/sounds/TickableSoundInstance;getZ()D"))
    private double craftovSuppression$tickZ(TickableSoundInstance sound) {
        return SpatialAudioFocus.z(sound);
    }

    @Inject(method = "tickNonPaused", at = @At("RETURN"))
    private void craftovSuppression$updateStaticSounds(CallbackInfo ci) {
        SpatialAudioFocus.updateStatic(this.instanceToChannel);
    }
}

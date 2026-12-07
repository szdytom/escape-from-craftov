package dev.craftov.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.tacz.guns.client.event.RenderCrosshairEvent;
import dev.craftov.RaidSquadHud;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RenderCrosshairEvent.class, remap = false)
abstract class TaczCrosshairMixin {
    @WrapWithCondition(method = "renderCrosshair", at = @At(value = "INVOKE", remap = true, target =
            "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"))
    private static boolean renderGunCrosshair(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                                              float u, float v, int width, int height, int textureWidth, int textureHeight) {
        return !RaidSquadHud.replacesCrosshair();
    }
}

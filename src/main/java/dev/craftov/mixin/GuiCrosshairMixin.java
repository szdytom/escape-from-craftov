package dev.craftov.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.craftov.RaidSquadHud;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
abstract class GuiCrosshairMixin {
    @WrapWithCondition(method = "renderCrosshair", at = @At(value = "INVOKE", ordinal = 0, target =
            "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"))
    private boolean renderVanillaCrosshair(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height) {
        return !RaidSquadHud.replacesCrosshair();
    }
}

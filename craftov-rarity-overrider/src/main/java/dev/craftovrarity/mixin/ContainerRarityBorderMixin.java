package dev.craftovrarity.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Style;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
abstract class ContainerRarityBorderMixin {
    @Inject(method = "renderSlotContents", at = @At("HEAD"), remap = false)
    private void craftovRarity$drawBorder(GuiGraphics graphics, ItemStack stack, Slot slot,
                                          String countString, CallbackInfo callback) {
        if (stack.isEmpty()) return;
        Rarity rarity = stack.getRarity();
        if (rarity == Rarity.COMMON) return;
        var color = rarity.getStyleModifier().apply(Style.EMPTY).getColor();
        if (color != null) {
            graphics.renderOutline(slot.x - 1, slot.y - 1, 18, 18, 0xff000000 | color.getValue());
        }
    }
}

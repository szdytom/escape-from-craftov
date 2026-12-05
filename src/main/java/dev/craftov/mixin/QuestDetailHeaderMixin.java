package dev.craftov.mixin;

import earth.terrarium.heracles.client.ui.quest.AbstractQuestScreen;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LayoutSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(value = AbstractQuestScreen.class, remap = false)
abstract class QuestDetailHeaderMixin {
    // Heracles adds the edit button here without checking QuestTab.canEdit().
    @Redirect(method = "initContent", slice = @Slice(
            from = @At(value = "FIELD", target = "Learth/terrarium/heracles/client/ui/UIConstants;EDIT:"
                    + "Learth/terrarium/heracles/client/components/widgets/WidgetSprites;"),
            to = @At(value = "FIELD", target = "Learth/terrarium/heracles/client/ui/UIConstants;CLOSE:"
                    + "Learth/terrarium/heracles/client/components/widgets/WidgetSprites;")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/layouts/GridLayout;addChild("
                    + "Lnet/minecraft/client/gui/layouts/LayoutElement;IILnet/minecraft/client/gui/layouts/LayoutSettings;)"
                    + "Lnet/minecraft/client/gui/layouts/LayoutElement;"))
    private LayoutElement craftov$skipEditButton(GridLayout layout, LayoutElement button, int row, int column,
                                                 LayoutSettings settings) {
        return button;
    }
}

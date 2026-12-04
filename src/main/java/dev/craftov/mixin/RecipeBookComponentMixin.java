package dev.craftov.mixin;

import dev.craftov.SafeInventory;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.world.inventory.RecipeBookMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RecipeBookComponent.class)
abstract class RecipeBookComponentMixin {
    @Shadow protected RecipeBookMenu<?, ?> menu;

    @Inject(method = "isVisibleAccordingToBookData", at = @At("HEAD"), cancellable = true)
    private void craftov$hideBackpackRecipeBook(CallbackInfoReturnable<Boolean> result) {
        if (SafeInventory.replacesCrafting(menu)) result.setReturnValue(false);
    }
}

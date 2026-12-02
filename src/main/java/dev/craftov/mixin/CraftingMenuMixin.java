package dev.craftov.mixin;

import dev.craftov.Craftov;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(CraftingMenu.class)
abstract class CraftingMenuMixin {
    @Redirect(method = "slotChangedCraftingGrid", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/inventory/ResultContainer;setRecipeUsed(Lnet/minecraft/world/level/Level;"
                    + "Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/crafting/RecipeHolder;)Z"))
    private static boolean craftov$checkCraftingRecipe(ResultContainer result, Level level, ServerPlayer player,
                                                       RecipeHolder<?> recipe) {
        if (player.isCreative() && Craftov.managesManufacturing(level.getServer())) {
            result.setRecipeUsed(recipe);
            return true;
        }
        return Craftov.allowsPlayerCrafting(player, recipe.id()) && result.setRecipeUsed(level, player, recipe);
    }
}

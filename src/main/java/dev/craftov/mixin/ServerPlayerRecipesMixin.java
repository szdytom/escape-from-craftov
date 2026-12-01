package dev.craftov.mixin;

import dev.craftov.Craftov;
import java.util.Collection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerRecipesMixin {
    @ModifyVariable(method = "awardRecipes", at = @At("HEAD"), argsOnly = true)
    private Collection<RecipeHolder<?>> craftov$filterRecipeAwards(Collection<RecipeHolder<?>> recipes) {
        var level = ((ServerPlayer) (Object) this).serverLevel();
        if (!Craftov.managesManufacturing(level.getServer())) return recipes;
        return recipes.stream().filter(recipe -> !(recipe.value() instanceof CraftingRecipe)
                || Craftov.allowsVanillaCrafting(level, recipe.id())).toList();
    }
}

package dev.craftovrarity.mixin;

import dev.craftovrarity.RarityOverrider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemStack.class)
abstract class ItemStackRarityMixin {
    @ModifyVariable(method = "getRarity", at = @At("STORE"), ordinal = 0)
    private Rarity craftovRarity$baseRarity(Rarity rarity) {
        return RarityOverrider.resolve((ItemStack) (Object) this, rarity);
    }
}

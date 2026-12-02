package dev.craftov.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(PotionItem.class)
abstract class PotionItemMixin {
    @Redirect(method = "finishUsingItem", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean craftov$returnBottle(Inventory inventory, ItemStack bottle) {
        boolean added = inventory.add(bottle);
        if (!added && !inventory.player.level().isClientSide()) inventory.player.drop(bottle, false);
        return added;
    }
}

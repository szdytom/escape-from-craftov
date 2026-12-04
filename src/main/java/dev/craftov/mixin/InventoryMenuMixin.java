package dev.craftov.mixin;

import dev.craftov.SafeInventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(InventoryMenu.class)
abstract class InventoryMenuMixin {
    @Shadow @Final private Player owner;
    @Unique private SafeInventory craftov$safe;

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", ordinal = 0, target =
            "Lnet/minecraft/world/inventory/InventoryMenu;addSlot(Lnet/minecraft/world/inventory/Slot;)Lnet/minecraft/world/inventory/Slot;"))
    private Slot craftov$hideCraftingResult(Slot original) {
        craftov$safe = new SafeInventory(owner);
        return craftov$safe.hiddenResult();
    }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", ordinal = 1, target =
            "Lnet/minecraft/world/inventory/InventoryMenu;addSlot(Lnet/minecraft/world/inventory/Slot;)Lnet/minecraft/world/inventory/Slot;"))
    private Slot craftov$replaceCraftingSlot(Slot original) {
        return craftov$safe.slot(original.getSlotIndex());
    }
}

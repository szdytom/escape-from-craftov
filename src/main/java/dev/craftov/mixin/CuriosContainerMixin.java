package dev.craftov.mixin;

import dev.craftov.SafeInventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import top.theillusivec4.curios.common.inventory.container.CuriosContainer;

@Mixin(CuriosContainer.class)
abstract class CuriosContainerMixin {
    @Shadow @Final public Player player;
    @Unique private SafeInventory craftov$safe;

    @ModifyArg(method = "setPage", at = @At(value = "INVOKE", ordinal = 0, target =
            "Ltop/theillusivec4/curios/common/inventory/container/CuriosContainer;addSlot(Lnet/minecraft/world/inventory/Slot;)Lnet/minecraft/world/inventory/Slot;"))
    private Slot craftov$hideCraftingResult(Slot original) {
        craftov$safe = new SafeInventory(player);
        return craftov$safe.hiddenResult();
    }

    @ModifyArg(method = "setPage", at = @At(value = "INVOKE", ordinal = 1, target =
            "Ltop/theillusivec4/curios/common/inventory/container/CuriosContainer;addSlot(Lnet/minecraft/world/inventory/Slot;)Lnet/minecraft/world/inventory/Slot;"))
    private Slot craftov$replaceCraftingSlot(Slot original) {
        return craftov$safe.slot(original.getSlotIndex());
    }
}

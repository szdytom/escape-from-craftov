package dev.craftov.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.craftov.Ornaments;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import top.theillusivec4.curios.api.type.ISlotType;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;
import top.theillusivec4.curios.common.capability.CurioInventory;

@Mixin(value = CurioInventory.class, remap = false)
abstract class CurioInventoryMixin {
    @WrapOperation(method = "lambda$init$0", at = @At(value = "INVOKE", ordinal = 0, target =
            "Ltop/theillusivec4/curios/api/type/inventory/IDynamicStackHandler;isItemValid(ILnet/minecraft/world/item/ItemStack;)Z"))
    private boolean craftov$validateSavedCurio(IDynamicStackHandler stacks, int index, ItemStack stack,
                                              Operation<Boolean> original,
                                              @Local(argsOnly = true) ICuriosItemHandler inventory,
                                              @Local(argsOnly = true) ISlotType slot) {
        return Ornaments.validateSavedEquipment(inventory.getWearer(), slot.getIdentifier(), stacks,
                () -> original.call(stacks, index, stack));
    }
}

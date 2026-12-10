package dev.craftov.mixin;

import com.refinedmods.refinedstorage.common.grid.GridBlockEntity;
import dev.craftov.Craftov;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GridBlockEntity.class)
abstract class WarehouseGridNameMixin {
    @Inject(method = "getName", at = @At("HEAD"), cancellable = true, remap = false)
    private void craftov$nameWarehouse(CallbackInfoReturnable<Component> callback) {
        var grid = (GridBlockEntity) (Object) this;
        if (Craftov.isWarehouseTerminal(grid.getLevel(), grid.getBlockPos())) {
            callback.setReturnValue(Component.translatable(Craftov.WAREHOUSE_TITLE));
        }
    }
}

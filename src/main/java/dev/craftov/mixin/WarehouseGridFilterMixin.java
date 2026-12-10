package dev.craftov.mixin;

import com.refinedmods.refinedstorage.api.resource.repository.ResourceRepositoryFilter;
import com.refinedmods.refinedstorage.common.api.grid.view.GridResource;
import com.refinedmods.refinedstorage.common.grid.AbstractGridContainerMenu;
import dev.craftov.WarehouseGridView;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AbstractGridContainerMenu.class, remap = false)
abstract class WarehouseGridFilterMixin implements WarehouseGridView {
    @Unique private Predicate<GridResource> craftov$warehouseFilter;

    @Override
    public void craftov$filterWarehouse(Predicate<GridResource> filter) {
        craftov$warehouseFilter = filter;
    }

    @Inject(method = "createBaseFilter", at = @At("RETURN"), cancellable = true)
    private void craftov$filterByCategory(CallbackInfoReturnable<ResourceRepositoryFilter<GridResource>> callback) {
        var nativeFilter = callback.getReturnValue();
        // The search box combines this predicate with its query. Keep the category live when either changes.
        callback.setReturnValue((repository, item) -> craftov$warehouseFilter == null
                ? nativeFilter.test(repository, item) : craftov$warehouseFilter.test(item));
    }
}

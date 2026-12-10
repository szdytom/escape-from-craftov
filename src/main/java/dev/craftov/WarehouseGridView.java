package dev.craftov;

import com.refinedmods.refinedstorage.common.api.grid.view.GridResource;
import java.util.function.Predicate;

public interface WarehouseGridView {
    void craftov$filterWarehouse(Predicate<GridResource> filter);
}

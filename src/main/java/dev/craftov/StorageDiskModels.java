package dev.craftov;

import com.refinedmods.refinedstorage.common.api.RefinedStorageClientApi;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
final class StorageDiskModels {
    @SubscribeEvent
    public static void register(ModelEvent.RegisterGeometryLoaders event) {
        var model = ResourceLocation.fromNamespaceAndPath("refinedstorage", "block/disk/disk");
        var client = RefinedStorageClientApi.INSTANCE;
        client.registerDiskModel(Craftov.SMALL_STORAGE_DISK.get(), model);
        client.registerDiskModel(Craftov.LARGE_STORAGE_DISK.get(), model);
    }
}

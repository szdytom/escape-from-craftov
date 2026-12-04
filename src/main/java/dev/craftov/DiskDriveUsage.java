package dev.craftov;

import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.storage.StorageContainerItem;
import com.refinedmods.refinedstorage.common.api.storage.StorageInfo;
import com.refinedmods.refinedstorage.common.storage.diskdrive.DiskDriveContainerMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

public record DiskDriveUsage(long slotsUsed, long slotCapacity, long itemsUsed, long itemCapacity, double progress) {
    public static DiskDriveUsage read(DiskDriveContainerMenu menu) {
        var repository = RefinedStorageApi.INSTANCE.getClientStorageRepository();
        long slotsUsed = 0;
        long slotCapacity = 0;
        long itemsUsed = 0;
        long itemCapacity = 0;
        int disks = 0;
        double diskUtilization = 0;
        for (int index = 0; index < BaseStorage.DISKS_PER_DRIVE; index++) {
            var stack = menu.getSlot(index).getItem();
            if (!(stack.getItem() instanceof StorageContainerItem disk)) continue;
            var info = disk.getInfo(repository, stack).orElse(StorageInfo.UNKNOWN);
            long capacity;
            if (disk instanceof StorageDisk slotDisk) {
                capacity = slotDisk.capacity();
                slotCapacity += capacity;
                slotsUsed += info.stored();
            } else {
                capacity = BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(StorageDisk.NATIVE)
                        ? 1024 : info.capacity();
                itemCapacity += capacity;
                itemsUsed += info.stored();
            }
            if (capacity > 0) {
                disks++;
                diskUtilization += Math.min(1, (double) info.stored() / capacity);
            }
        }
        double progress = 0;
        if (slotCapacity > 0) {
            progress = itemCapacity > 0 ? diskUtilization / disks : Math.min(1, (double) slotsUsed / slotCapacity);
        }
        return new DiskDriveUsage(slotsUsed, slotCapacity, itemsUsed, itemCapacity, progress);
    }

    public List<Component> tooltip() {
        var lines = new ArrayList<Component>(2);
        lines.add(Component.translatable("tooltip.craftov.storage_disk_slots", slotsUsed, slotCapacity));
        if (itemCapacity > 0) {
            lines.add(Component.translatable("tooltip.craftov.storage_disk_items", itemsUsed, itemCapacity));
        }
        return lines;
    }
}

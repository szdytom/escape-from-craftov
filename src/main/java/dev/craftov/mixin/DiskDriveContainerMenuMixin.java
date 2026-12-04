package dev.craftov.mixin;

import com.refinedmods.refinedstorage.common.storage.diskdrive.DiskDriveContainerMenu;
import dev.craftov.DiskDriveUsage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DiskDriveContainerMenu.class, remap = false)
abstract class DiskDriveContainerMenuMixin {
    @Inject(method = "getProgress", at = @At("HEAD"), cancellable = true)
    private void craftov$diskProgress(CallbackInfoReturnable<Double> callback) {
        var usage = DiskDriveUsage.read((DiskDriveContainerMenu) (Object) this);
        if (usage.slotCapacity() > 0) callback.setReturnValue(usage.progress());
    }
}

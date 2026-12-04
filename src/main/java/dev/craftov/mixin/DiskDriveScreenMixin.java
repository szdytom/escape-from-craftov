package dev.craftov.mixin;

import com.refinedmods.refinedstorage.common.storage.AbstractProgressStorageScreen;
import com.refinedmods.refinedstorage.common.storage.diskdrive.DiskDriveContainerMenu;
import dev.craftov.DiskDriveUsage;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AbstractProgressStorageScreen.class, remap = false)
abstract class DiskDriveScreenMixin {
    @Inject(method = "createProgressTooltip", at = @At("HEAD"), cancellable = true)
    private void craftov$diskTooltip(CallbackInfoReturnable<List<Component>> callback) {
        var screen = (AbstractProgressStorageScreen<?>) (Object) this;
        if (!(screen.getMenu() instanceof DiskDriveContainerMenu menu)) return;
        var usage = DiskDriveUsage.read(menu);
        if (usage.slotCapacity() > 0) callback.setReturnValue(usage.tooltip());
    }
}

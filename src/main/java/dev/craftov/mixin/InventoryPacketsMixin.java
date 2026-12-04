package dev.craftov.mixin;

import dev.craftov.Craftov;
import dev.craftov.SafeInventory;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class InventoryPacketsMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = {"handleContainerClick", "handlePlaceRecipe"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V", shift = At.Shift.AFTER),
            cancellable = true, require = 2)
    private void craftov$preventDownedInventoryChange(CallbackInfo callback) {
        if (Craftov.isDowned(player)) {
            player.containerMenu.sendAllDataToRemote();
            callback.cancel();
        }
    }

    @Inject(method = "handlePlaceRecipe", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V", shift = At.Shift.AFTER),
            cancellable = true)
    private void craftov$disableBackpackRecipePlacement(CallbackInfo callback) {
        if (SafeInventory.replacesCrafting(player.containerMenu)) callback.cancel();
    }

    @Inject(method = "handleSetCreativeModeSlot", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/inventory/InventoryMenu;getSlot(I)Lnet/minecraft/world/inventory/Slot;"),
            cancellable = true)
    private void craftov$protectSafeFromCreativeInventoryClear(ServerboundSetCreativeModeSlotPacket packet,
                                                               CallbackInfo callback) {
        if (packet.slotNum() >= InventoryMenu.CRAFT_SLOT_START && packet.slotNum() < InventoryMenu.CRAFT_SLOT_END) {
            callback.cancel();
        }
    }
}

package dev.craftov.mixin;

import com.tacz.guns.inventory.GunSmithTableMenu;
import dev.craftov.Craftov;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GunSmithTableMenu.class, remap = false)
abstract class GunSmithTableMixin {
    @Inject(method = "doCraft", at = @At("HEAD"), cancellable = true)
    private void craftov$requireManagedRecipes(ResourceLocation id, Player player, CallbackInfo callback) {
        if (player instanceof ServerPlayer serverPlayer && !player.isCreative()
                && Craftov.managesManufacturing(serverPlayer.getServer())) {
            callback.cancel();
            Craftov.showManagedGunsmith(serverPlayer);
        }
    }
}

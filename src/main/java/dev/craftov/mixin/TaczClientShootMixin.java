package dev.craftov.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.client.gameplay.LocalPlayerShoot;
import dev.craftov.BaseRange;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LocalPlayerShoot.class, remap = false)
abstract class TaczClientShootMixin {
    @Shadow @Final private LocalPlayer player;

    @ModifyExpressionValue(method = "preCheck", at = @At(value = "INVOKE", target =
            "Lcom/tacz/guns/api/item/IGun;hasBulletInBarrel(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean craftov$practiceChamber(boolean loaded) { return loaded || BaseRange.practicing(player); }

    @ModifyExpressionValue(method = "preCheck", at = @At(value = "INVOKE", target =
            "Lcom/tacz/guns/api/item/IGun;hasInventoryAmmo(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Z)Z"))
    private boolean craftov$practiceInventory(boolean loaded) { return loaded || BaseRange.practicing(player); }

    @ModifyExpressionValue(method = "preCheck", at = @At(value = "INVOKE", target =
            "Lcom/tacz/guns/api/item/IGun;getCurrentAmmoCount(Lnet/minecraft/world/item/ItemStack;)I"))
    private int craftov$practiceMagazine(int ammo) { return ammo == 0 && BaseRange.practicing(player) ? 1 : ammo; }

    @ModifyExpressionValue(method = "doShoot", at = @At(value = "INVOKE", target =
            "Lcom/tacz/guns/api/entity/IGunOperator;consumesAmmoOrNot()Z"))
    private boolean craftov$practiceBurst(boolean consume) { return consume && !BaseRange.practicing(player); }
}

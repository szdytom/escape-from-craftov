package dev.craftov.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.entity.shooter.LivingEntityShoot;
import dev.craftov.BaseRange;
import dev.craftov.Craftov;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LivingEntityShoot.class, remap = false)
abstract class TaczServerShootMixin {
    @Shadow @Final private LivingEntity shooter;

    private static final String SHOOT = "shoot(Ljava/util/function/Supplier;Ljava/util/function/Supplier;JFZ)Lcom/tacz/guns/api/entity/ShootResult;";

    // TaCZ can move a real round into a closed bolt before posting GunShootEvent.
    @Inject(method = SHOOT, at = @At("HEAD"), cancellable = true)
    private void craftov$checkPermission(Supplier<Float> pitch, Supplier<Float> yaw, long time, float charge,
                                         boolean charged, CallbackInfoReturnable<ShootResult> result) {
        if (shooter instanceof ServerPlayer player && !Craftov.canStartGunShot(player, player.getMainHandItem())) {
            result.setReturnValue(ShootResult.FORGE_EVENT_CANCEL);
        }
    }

    @ModifyExpressionValue(method = SHOOT, at = @At(value = "INVOKE", target =
            "Lcom/tacz/guns/api/item/IGun;hasBulletInBarrel(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean craftov$practiceChamber(boolean loaded) { return loaded || BaseRange.practicing(shooter); }

    @ModifyExpressionValue(method = SHOOT, at = @At(value = "INVOKE", target =
            "Lcom/tacz/guns/api/item/IGun;hasInventoryAmmo(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Z)Z"))
    private boolean craftov$practiceInventory(boolean loaded) { return loaded || BaseRange.practicing(shooter); }

    @ModifyExpressionValue(method = SHOOT, at = @At(value = "INVOKE", target =
            "Lcom/tacz/guns/api/item/IGun;getCurrentAmmoCount(Lnet/minecraft/world/item/ItemStack;)I"))
    private int craftov$practiceMagazine(int ammo) { return ammo == 0 && BaseRange.practicing(shooter) ? 1 : ammo; }
}

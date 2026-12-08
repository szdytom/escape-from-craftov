package dev.craftov.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.craftov.Craftov;
import java.util.ArrayList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VehicleEntity.class)
abstract class VehicleEntityMixin {
    @WrapOperation(method = "destroy(Lnet/minecraft/world/damagesource/DamageSource;)V", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/vehicle/VehicleEntity;destroy(Lnet/minecraft/world/item/Item;)V"))
    private void craftov$recoverMetroCart(VehicleEntity vehicle, Item item, Operation<Void> original,
                                          @Local(argsOnly = true) DamageSource source) {
        if (!(vehicle instanceof Minecart cart) || !source.is(DamageTypes.CACTUS)
                || !Craftov.onSnowMetroTrack(cart.level(), cart.blockPosition()) || cart.captureDrops() != null) {
            original.call(vehicle, item);
            return;
        }

        // Prevent the vanilla drop's random horizontal motion from bouncing it into the cactus.
        var drops = new ArrayList<ItemEntity>(1);
        cart.captureDrops(drops);
        try {
            original.call(vehicle, item);
        } finally {
            cart.captureDrops(null);
        }
        for (var drop : drops) {
            drop.setDeltaMovement(Vec3.ZERO);
            drop.setNoPickUpDelay();
            cart.level().addFreshEntity(drop);
        }
    }
}

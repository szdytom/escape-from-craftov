package dev.craftov.mixin;

import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.util.GunAmmoUnloadHelper;
import dev.craftov.ContainerAmmoReturn;
import dev.craftov.Craftov;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GunAmmoUnloadHelper.class, remap = false)
abstract class GunAmmoUnloadMixin {
    @Inject(method = "unloadAmmo", at = @At("HEAD"), cancellable = true)
    private static void craftov$preventDownedUnload(LivingEntity shooter, ItemStack stack, AbstractGunItem gun,
                                                   CommonGunIndex index, boolean unloadChamber, int amount,
                                                   CallbackInfoReturnable<Integer> result) {
        if (shooter instanceof ServerPlayer player && Craftov.isDowned(player)) result.setReturnValue(0);
    }

    @Redirect(method = "unloadAmmo", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/LivingEntity;getCapability(Lnet/neoforged/neoforge/capabilities/EntityCapability;)Ljava/lang/Object;"))
    private static Object craftov$unloadIntoContainerBoxes(LivingEntity shooter, EntityCapability<?, Void> capability) {
        var boxes = ContainerAmmoReturn.boxesFor(shooter);
        return boxes == null ? shooter.getCapability(capability) : boxes;
    }

    @Redirect(method = "unloadAmmo", at = @At(value = "INVOKE", target =
            "Lnet/neoforged/neoforge/items/ItemHandlerHelper;giveItemToPlayer(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V"))
    private static void craftov$unloadIntoContainerSlots(Player player, ItemStack ammo) {
        if (!ContainerAmmoReturn.returnToContainer(player, ammo)) ItemHandlerHelper.giveItemToPlayer(player, ammo);
    }
}

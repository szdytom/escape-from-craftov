package dev.craftov.mixin;

import dev.craftov.Craftov;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "getProjectile", at = @At("HEAD"), cancellable = true)
    private void craftov$selectOffhandTnt(ItemStack weapon, CallbackInfoReturnable<ItemStack> result) {
        var player = (Player) (Object) this;
        if (!weapon.is(Items.CROSSBOW) || weapon != player.getMainHandItem()) return;
        ItemStack offhand = player.getOffhandItem();
        if (offhand.is(Items.TNT) && Craftov.canLoadCrossbowTnt(player)) {
            result.setReturnValue(CommonHooks.getProjectile(player, weapon, offhand));
        }
    }

    @Inject(method = "causeFoodExhaustion", at = @At("HEAD"), cancellable = true)
    private void craftov$skipBaseExhaustion(float amount, CallbackInfo callback) {
        if ((Object) this instanceof ServerPlayer player && Craftov.isAtBase(player)) callback.cancel();
    }

    @Inject(method = "blockActionRestricted", at = @At("HEAD"), cancellable = true)
    private void craftov$allowRaidMining(Level level, BlockPos pos, GameType mode,
                                        CallbackInfoReturnable<Boolean> result) {
        var player = (Player) (Object) this;
        if (mode == GameType.ADVENTURE && level == player.level() && Craftov.canMineInRaid(player, pos)) {
            result.setReturnValue(false);
        }
    }
}

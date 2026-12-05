package dev.craftov.mixin;

import com.entropy.tacz_turrets.turret.TurretEntity;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import dev.craftov.Craftov;
import dev.craftov.NpcSuppressionShot;
import dev.craftov.SentryFire;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.tslat.smartbrainlib.util.BrainUtils;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TurretEntity.class, remap = false)
abstract class SentryFireMixin implements NpcSuppressionShot {
    @Shadow private ResourceLocation loadout;
    @Shadow @Final private IGunOperator gunOperator;

    @Unique private SentryFire craftov$sentryFire;
    @Unique private boolean craftov$ballisticShot;

    @Inject(method = "isValidTarget", at = @At("HEAD"), cancellable = true)
    private void craftov$excludeDownedPlayers(LivingEntity target, CallbackInfoReturnable<Boolean> callback) {
        if (craftov$isDownedTarget(target)) callback.setReturnValue(false);
    }

    @Inject(method = "reloadSpeed", at = @At("RETURN"), cancellable = true)
    private void craftov$shortenVectorReload(CallbackInfoReturnable<Double> callback) {
        var turret = (TurretEntity) (Object) this;
        if (turret.isSentry() && SentryFire.isBridgeVector(loadout)) {
            // TaCZ Turrets multiplies reload elapsed time by this value. The faster
            // reload keeps Vector ahead of the UZI through its 5-damage range band.
            callback.setReturnValue(callback.getReturnValueD() * 1.8);
        }
    }

    @Inject(method = "shoot", at = @At("HEAD"), cancellable = true)
    private void craftov$fireAtRaidPlayer(CallbackInfoReturnable<ShootResult> callback) {
        var turret = (TurretEntity) (Object) this;
        var target = BrainUtils.getTargetOfEntity(turret);
        if (craftov$isDownedTarget(target == null ? turret.getTarget() : target)) {
            callback.setReturnValue(ShootResult.UNKNOWN_FAIL);
            return;
        }
        if (!turret.isSentry() || !SentryFire.isBridgeLoadout(loadout)
                || !(target instanceof Player player)) return;
        if (craftov$sentryFire == null) craftov$sentryFire = new SentryFire(turret.getRandom().nextDouble());
        craftov$ballisticShot = true;
        try {
            callback.setReturnValue(craftov$sentryFire.shoot(turret, gunOperator, player));
        } finally {
            craftov$ballisticShot = false;
        }
    }

    @Unique
    private static boolean craftov$isDownedTarget(LivingEntity target) {
        return target instanceof ServerPlayer player && Craftov.isDowned(player);
    }

    @Override
    public float adjustNpcShotSpread(float spread) {
        return craftov$ballisticShot ? 0 : spread;
    }
}

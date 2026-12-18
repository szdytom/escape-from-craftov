package dev.craftov.mixin;

import com.entropy.tacz_turrets.turret.TurretEntity;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import dev.craftov.CinderSentries;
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
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TurretEntity.class, remap = false)
abstract class SentryFireMixin implements NpcSuppressionShot {
    @Shadow private ResourceLocation loadout;
    @Shadow @Final private IGunOperator gunOperator;
    @Shadow private int lockOnTicks;

    @Unique private SentryFire craftov$sentryFire;
    @Unique private boolean craftov$ballisticShot;

    @ModifyVariable(method = "syncAttributes", at = @At("STORE"), ordinal = 1)
    private double craftov$syncSnowHealth(double defaultHealth) {
        return CinderSentries.snowHealth((TurretEntity) (Object) this, defaultHealth);
    }

    @Inject(method = "isValidTarget", at = @At("HEAD"), cancellable = true)
    private void craftov$restrictTarget(LivingEntity target, CallbackInfoReturnable<Boolean> callback) {
        var turret = (TurretEntity) (Object) this;
        if (Craftov.isSentryDisabled(turret) || craftov$isDownedTarget(target) || !CinderSentries.permitsTarget(turret, target)
                || craftov$outsideBridgeLane(turret, target)
                || (CinderSentries.rocket(turret) && CinderSentries.rockets(turret) == 0)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "canDamage", at = @At("HEAD"), cancellable = true)
    private void craftov$restrictDamage(LivingEntity target, CallbackInfoReturnable<Boolean> callback) {
        var turret = (TurretEntity) (Object) this;
        if (craftov$outsideBridgeLane(turret, target) || (CinderSentries.isBuildingSentry(turret)
                && (craftov$isDownedTarget(target) || !CinderSentries.permitsTarget(turret, target)))) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "reloadSpeed", at = @At("RETURN"), cancellable = true)
    private void craftov$shortenVectorReload(CallbackInfoReturnable<Double> callback) {
        var turret = (TurretEntity) (Object) this;
        if (turret.isSentry() && SentryFire.isBridgeVector(loadout)) {
            // TaCZ Turrets multiplies reload elapsed time by this value. The faster
            // reload keeps Vector ahead of the UZI through its 5-damage range band.
            callback.setReturnValue(callback.getReturnValueD() * 1.8);
        } else if (CinderSentries.isBuildingSentry(turret)) {
            callback.setReturnValue(callback.getReturnValueD() * CinderSentries.reloadSpeed(turret));
        }
    }

    @ModifyConstant(method = "tickLockOn", constant = @Constant(intValue = 20, ordinal = 1))
    private int craftov$shortenSnowLock(int original) {
        var turret = (TurretEntity) (Object) this;
        return SentryFire.lockOnTicks(CinderSentries.isBuildingSentry(turret), SentryFire.isBridgeLoadout(loadout),
                CinderSentries.snow(turret), CinderSentries.stair(turret), CinderSentries.rocket(turret), original);
    }

    @Inject(method = "customServerAiStep", at = @At("TAIL"))
    private void craftov$trackSentryTarget(CallbackInfo callback) {
        var turret = (TurretEntity) (Object) this;
        if (craftov$sentryFire == null && turret.isSentry()
                && (CinderSentries.isBuildingSentry(turret) || SentryFire.isBridgeLoadout(loadout))) {
            craftov$sentryFire = new SentryFire();
        }
        if (craftov$sentryFire == null) return;
        boolean locked = lockOnTicks <= 0;
        craftov$sentryFire.track(turret, BrainUtils.getTargetOfEntity(turret), locked);
        craftov$sentryFire.tickSuppression(turret, gunOperator, locked);
    }

    @Inject(method = "shoot", at = @At("HEAD"), cancellable = true)
    private void craftov$fireAtRaidPlayer(CallbackInfoReturnable<ShootResult> callback) {
        var turret = (TurretEntity) (Object) this;
        if (Craftov.isSentryDisabled(turret)) {
            if (craftov$sentryFire != null) craftov$sentryFire.clearTargeting();
            callback.setReturnValue(ShootResult.COOL_DOWN);
            return;
        }
        var target = BrainUtils.getTargetOfEntity(turret);
        if (craftov$isDownedTarget(target == null ? turret.getTarget() : target)) {
            if (craftov$sentryFire != null) craftov$sentryFire.cancelRocketWarning();
            callback.setReturnValue(ShootResult.UNKNOWN_FAIL);
            return;
        }
        boolean building = CinderSentries.isBuildingSentry(turret);
        if (craftov$outsideBridgeLane(turret, target) || (building && !CinderSentries.permitsTarget(turret, target))) {
            if (craftov$sentryFire != null) craftov$sentryFire.cancelRocketWarning();
            callback.setReturnValue(ShootResult.UNKNOWN_FAIL);
            return;
        }
        if (!(target instanceof Player player) || !turret.isSentry()
                || (!building && !SentryFire.isBridgeLoadout(loadout))) return;
        if (craftov$sentryFire == null) craftov$sentryFire = new SentryFire();
        craftov$ballisticShot = true;
        try {
            callback.setReturnValue(craftov$sentryFire.shoot(turret, gunOperator, player));
        } finally {
            craftov$ballisticShot = false;
        }
    }

    @Unique
    private boolean craftov$outsideBridgeLane(TurretEntity turret, LivingEntity target) {
        return turret.isSentry() && SentryFire.isBridgeLoadout(loadout) && !SentryFire.permitsBridgeTarget(turret, target);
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

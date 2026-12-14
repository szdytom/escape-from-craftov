package dev.craftov;

import com.entropy.tacz_turrets.turret.TurretEntity;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.util.AttachmentDataUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.tslat.smartbrainlib.util.BrainUtils;

public final class SentryFire {
    private static final ResourceLocation UZI = ResourceLocation.fromNamespaceAndPath("tacz", "uzi");
    private static final ResourceLocation BRIDGE_UZI = Craftov.id("bridge_uzi");
    private static final ResourceLocation BRIDGE_VECTOR = Craftov.id("bridge_vector");
    private static final String BRIDGE_LANE = "craftov_bridge_sentry_lane";
    private final WarningShots<Player> warningShots = new WarningShots<>();
    private int nextDecisionTick;
    private UUID rocketTarget;
    private int rocketWarningUntil;
    private int lastRocketAim;

    public static boolean isBridgeLoadout(ResourceLocation loadout) {
        return BRIDGE_UZI.equals(loadout) || isBridgeVector(loadout);
    }

    public static boolean isBridgeVector(ResourceLocation loadout) {
        return BRIDGE_VECTOR.equals(loadout);
    }

    static void configureBridge(TurretEntity turret, CinderBridge.FireLane lane) {
        turret.getPersistentData().put(BRIDGE_LANE, lane.save());
    }

    public static boolean permitsBridgeTarget(TurretEntity turret, LivingEntity target) {
        return target != null && CinderBridge.FireLane.contains(turret.getPersistentData().getCompound(BRIDGE_LANE),
                turret.getX(), target.getX(), target.getY(), target.getZ());
    }

    public void track(TurretEntity turret, LivingEntity target) {
        if (Craftov.isSentryDisabled(turret)) {
            clearTargeting();
            return;
        }
        long now = turret.level().getGameTime();
        warningShots.forgetExpired(now, contact -> WarningShots.contactEnded(contact, turret.level()));
        if (CinderSentries.stair(turret) && target instanceof Player player && turret.isValidTarget(player)
                && turret.getSensing().hasLineOfSight(player)) Craftov.snowStairPhase();
        if (target instanceof Player player && warningShots.tracking(player)
                && turret.isValidTarget(player) && turret.getSensing().hasLineOfSight(player)) {
            warningShots.observe(player, now);
        }
    }

    static boolean keepsFireSlot(TurretEntity turret, LivingEntity target) {
        return turret.isAlive() && !Craftov.isSentryDisabled(turret) && turret.isEnabled()
                && BrainUtils.getTargetOfEntity(turret) == target && turret.isValidTarget(target)
                && turret.getSensing().hasLineOfSight(target);
    }

    public ShootResult shoot(TurretEntity turret, IGunOperator operator, Player target) {
        int stairPhase = CinderSentries.stair(turret) ? Craftov.snowStairPhase() : -1;
        if (stairPhase >= 0 && (stairPhase < 6 || stairPhase >= 34)) return ShootResult.COOL_DOWN;
        boolean snow = CinderSentries.snow(turret);
        var slots = snow && target instanceof ServerPlayer player ? Craftov.fireSlots(player) : null;
        var stack = turret.getGunStack();
        var gun = IGun.getIGunOrNull(stack);
        if (gun == null) return ShootResult.NOT_GUN;
        var gunId = gun.getGunId(stack);
        var index = TimelessAPI.getCommonGunIndex(gunId).orElse(null);
        if (index == null) return ShootResult.ID_NOT_EXIST;
        if (turret.usesMagazine() && !turret.gunHasAmmo()) {
            rocketTarget = null;
            return ShootResult.NO_AMMO;
        }
        if (turret.tickCount < nextDecisionTick) return ShootResult.COOL_DOWN;

        var aim = SuppressionAim.forGun(operator, index);
        if (aim.speed() <= 0) return ShootResult.UNKNOWN_FAIL;
        // TaCZ spawns the bullet halfway between the current and previous eye positions.
        var muzzle = turret.getEyePosition().lerp(new Vec3(turret.xOld, turret.yOld + turret.getEyeHeight(), turret.zOld), 0.5);
        var inherited = turret.getDeltaMovement();
        if (turret.onGround()) inherited = inherited.multiply(1, 0, 1);
        var movement = target.getKnownMovement();
        if (movement.lengthSqr() > 0.55 * 0.55) movement = movement.normalize().scale(0.55);

        var torso = target.getBoundingBox().getCenter();
        var lane = turret.getPersistentData().get(BRIDGE_LANE) instanceof CompoundTag bridgeLane ? bridgeLane : null;
        var path = new ShotPath(turret, target, aim, muzzle, inherited, movement, lane);
        if (CinderSentries.rocket(turret)) return fireRocket(turret, operator, target, path.direction(torso, 0, 0));
        double distance = muzzle.distanceTo(torso);
        var data = index.getGunData();
        long interval = data.getShootInterval(turret, gun.getFireMode(stack), stack);
        var tier = CinderSentries.tier(turret);
        // Building turrets budget a tick for the AI to see TaCZ's synced cooldown expire.
        int shotTicks = 1 + (int) (tier == null ? interval / 50 : Math.ceilDiv(interval, 50));
        double reloadTicksPerRound = 0;
        double directShare;
        if (tier == null) {
            var uzi = TimelessAPI.getCommonGunIndex(UZI).orElse(null);
            if (uzi == null) return ShootResult.ID_NOT_EXIST;
            double uziDamage = SentryDamageBudget.damageAt(uzi.getBulletData(), distance);
            directShare = SentryDamageBudget.directShare(distance, uziDamage);
            if (turret.usesMagazine()) reloadTicksPerRound = UZI.equals(gunId) ? 3 : 2;
        } else {
            if (turret.usesMagazine()) {
                int magazine = Math.max(1, AttachmentDataUtils.getAmmoCountWithAttachment(stack, data));
                int reloadTicks = 2 + (int) Math.ceil(20 * data.getReloadData().getCooldown().getEmptyTime()
                        / turret.reloadSpeed());
                reloadTicksPerRound = Math.max(0, reloadTicks - shotTicks) / (double) magazine;
            }
            double damage = SentryDamageBudget.damageAt(index.getBulletData(), distance);
            directShare = SentryDamageBudget.buildingDirectShare(tier, distance, damage, shotTicks + reloadTicksPerRound);
        }

        if (snow) {
            double farShare = Math.min(directShare, CinderSentries.stair(turret) ? 0.16 : 0.30);
            directShare = GunnerFire.snowDirectShare(distance, farShare, 0.50);
        }
        directShare = GunnerFire.scaledDirectShare(directShare, Craftov.directFireScale());
        var engagement = warningShots.forShot(target, turret.level().getGameTime(), turret.getRandom()::nextDouble, snow);
        double share = engagement.directShare(directShare);
        boolean direct = engagement.wantsDirect(share);
        if (direct && slots != null && !slots.available(turret, turret.level().getGameTime(),
                source -> Craftov.keepsFireSlot(source, target))) direct = false;
        Vec3 direction = direct ? path.direction(torso, 0, 0) : null;
        if (direction == null) {
            if (slots != null) direct = false;
            direction = path.suppressionDirection();
        }
        if (direction == null) {
            // Budget the skipped round's share of reload time, even though no ammo was spent.
            nextDecisionTick = turret.tickCount + shotTicks + (int) Math.ceil(reloadTicksPerRound);
            engagement.skipped(share, direct);
            return ShootResult.UNKNOWN_FAIL;
        }

        if (slots != null && !slots.claim(turret, turret.level().getGameTime(),
                source -> Craftov.keepsFireSlot(source, target), !direct)) return ShootResult.COOL_DOWN;
        float pitch = (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
        float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90;
        ShootResult result = operator.shoot(() -> pitch, () -> yaw);
        if (result == ShootResult.SUCCESS) engagement.fired(share, direct);
        return result;
    }

    public void clearTargeting() {
        warningShots.clear();
        cancelRocketWarning();
    }

    public void cancelRocketWarning() {
        rocketTarget = null;
    }

    private ShootResult fireRocket(TurretEntity turret, IGunOperator operator, Player target, Vec3 direction) {
        if (direction == null || CinderSentries.rockets(turret) == 0) {
            cancelRocketWarning();
            return ShootResult.UNKNOWN_FAIL;
        }
        int now = turret.tickCount;
        boolean newWarning = !target.getUUID().equals(rocketTarget) || now - lastRocketAim > 12;
        lastRocketAim = now;
        if (newWarning) {
            rocketTarget = target.getUUID();
            rocketWarningUntil = now + 24;
            if (target instanceof ServerPlayer player) {
                player.displayClientMessage(Component.translatable("message.craftov.rocket_sentry_warning"), true);
            }
            if (turret.level() instanceof ServerLevel level) {
                level.playSound(null, turret.blockPosition(), SoundEvents.TNT_PRIMED, SoundSource.HOSTILE, 1.5F, 0.8F);
                level.sendParticles(ParticleTypes.FLAME, turret.getX(), turret.getEyeY(), turret.getZ(),
                        14, 0.25, 0.2, 0.25, 0.025);
            }
        }
        if (now < rocketWarningUntil) return ShootResult.COOL_DOWN;
        if (target instanceof ServerPlayer player) {
            var slots = Craftov.fireSlots(player);
            if (slots != null && !slots.claim(turret, turret.level().getGameTime(),
                    source -> Craftov.keepsFireSlot(source, target))) return ShootResult.COOL_DOWN;
        }
        float pitch = (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
        float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90;
        var result = operator.shoot(() -> pitch, () -> yaw);
        if (result == ShootResult.SUCCESS) {
            CinderSentries.spendRocket(turret);
            cancelRocketWarning();
            nextDecisionTick = now + 60;
        }
        return result;
    }

    private record ShotPath(TurretEntity turret, Player target, SuppressionAim aim, Vec3 muzzle,
                            Vec3 inherited, Vec3 movement, CompoundTag bridgeLane) {
        Vec3 suppressionDirection() {
            var eye = target.getEyePosition();
            double radius = Math.max(0.95, SuppressionAim.nearMissRadius());
            double offset = radius * (0.55 + 0.20 * turret.getRandom().nextDouble());
            int firstSide = turret.getRandom().nextInt(3);
            for (int n = 0; n < 3; n++) {
                var direction = direction(eye, offset, (firstSide + n) % 3 - 1);
                if (direction != null) return direction;
            }
            return null;
        }

        Vec3 direction(Vec3 point, double offset, int side) {
            var anticipated = point.add(movement.scale(muzzle.distanceTo(point) / aim.speed()));
            var guess = aim.trajectory(muzzle, SuppressionAim.passingPoint(muzzle, anticipated, offset, side), inherited);
            if (guess == null) return null;
            anticipated = point.add(movement.scale(guess.travelTicks()));
            var pass = SuppressionAim.passingPoint(muzzle, anticipated, offset, side);
            if (bridgeLane != null && !CinderBridge.FireLane.contains(bridgeLane, turret.getX(), pass.x, pass.y, pass.z)) {
                return null;
            }
            boolean suppressing = offset > 0;
            if (suppressing && !clearBlocks(anticipated, pass)) return null;
            var trajectory = aim.trajectory(muzzle, pass, inherited);
            return trajectory != null && clearPath(trajectory, suppressing) ? trajectory.direction() : null;
        }

        private boolean clearPath(SuppressionAim.Trajectory trajectory, boolean suppressing) {
            var velocity = aim.initialVelocity(trajectory, inherited);
            var start = muzzle;
            var bounds = target.getBoundingBox().inflate(0.14);
            double travel = trajectory.travelTicks() + (suppressing ? 0.08 : 0);
            for (int step = 0; step < travel; step++) {
                double fraction = Math.min(1, travel - step);
                var end = start.add(velocity.scale(fraction));
                if (!clearBlocks(start, end)) return false;
                if (suppressing) {
                    if (SuppressionAim.crosses(bounds, start.subtract(movement.scale(step)),
                            end.subtract(movement.scale(step + fraction)))) return false;
                    for (var player : turret.level().players()) {
                        if (player != target && player.isAlive() && !player.isSpectator()
                                && SuppressionAim.crosses(player.getBoundingBox().inflate(0.14), start, end)) return false;
                    }
                }
                start = end;
                velocity = aim.nextVelocity(velocity);
            }
            return true;
        }

        private boolean clearBlocks(Vec3 from, Vec3 to) {
            return turret.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, turret))
                    .getType() == HitResult.Type.MISS;
        }
    }
}

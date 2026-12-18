package dev.craftov;

import com.entropy.tacz_turrets.turret.TurretEntity;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.util.AttachmentDataUtils;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.tslat.smartbrainlib.util.BrainUtils;

public final class SentryFire {
    private static final ResourceLocation UZI = ResourceLocation.fromNamespaceAndPath("tacz", "uzi");
    private static final ResourceLocation BRIDGE_UZI = Craftov.id("bridge_uzi");
    private static final ResourceLocation BRIDGE_VECTOR = Craftov.id("bridge_vector");
    private static final String BRIDGE_LANE = "craftov_bridge_sentry_lane";
    private static final int LOST_SIGHT_TICKS = 30;
    private final WarningShots<Player> warningShots = new WarningShots<>();
    private final SentryMemory<Player> memory = new SentryMemory<>(LOST_SIGHT_TICKS);
    private int nextDecisionTick;
    private UUID rocketTarget;
    private int rocketWarningUntil;
    private int lastRocketAim;
    private boolean targetVisible;
    private boolean suppressionArmed;
    private int visibleTicks;

    public static boolean isBridgeLoadout(ResourceLocation loadout) {
        return BRIDGE_UZI.equals(loadout) || isBridgeVector(loadout);
    }

    public static boolean isBridgeVector(ResourceLocation loadout) {
        return BRIDGE_VECTOR.equals(loadout);
    }

    public static int lockOnTicks(boolean building, boolean bridge, boolean snow, boolean stair,
                                  boolean rocket, int original) {
        if (stair) return 6;
        if (rocket) return original;
        if (building || bridge) return 4;
        return original;
    }

    static void configureBridge(TurretEntity turret, CinderBridge.FireLane lane) {
        turret.getPersistentData().put(BRIDGE_LANE, lane.save());
    }

    public static boolean permitsBridgeTarget(TurretEntity turret, LivingEntity target) {
        return target != null && CinderBridge.FireLane.contains(turret.getPersistentData().getCompound(BRIDGE_LANE),
                turret.getX(), target.getX(), target.getY(), target.getZ());
    }

    public void track(TurretEntity turret, LivingEntity target, boolean locked) {
        if (Craftov.isSentryDisabled(turret)) {
            clearTargeting();
            return;
        }
        long now = turret.level().getGameTime();
        warningShots.forgetExpired(now, contact -> WarningShots.contactEnded(contact, turret.level()));
        Player player = target instanceof Player p ? p : null;
        if (player != null && turret.isValidTarget(player)) {
            Vec3 from = turret.getEyePosition();
            if (CombatSight.hasSightTo(turret.level(), from, player, turret)) {
                if (CinderSentries.stair(turret)) Craftov.snowStairPhase();
                if (!memory.matches(player)) {
                    suppressionArmed = false;
                    visibleTicks = 0;
                }
                visibleTicks++;
                Vec3 aim = CombatSight.aimPoint(player, from, turret.level(), turret);
                memory.seen(player, player.position(), aim, now);
                if (locked && visibleTicks >= 2) suppressionArmed = true;
                targetVisible = true;
                warningShots.observe(player, now);
                return;
            }
        }
        targetVisible = false;
        visibleTicks = 0;
        if (memory.active(now)) {
            Player remembered = memory.target();
            if (remembered != null && remembered.isAlive()
                    && permitsKnownPosition(turret, memory.position(), memory.aim())) {
                warningShots.observe(remembered, now);
                return;
            }
            memory.clear();
            suppressionArmed = false;
        }
    }

    public void tickSuppression(TurretEntity turret, IGunOperator operator, boolean locked) {
        if (targetVisible || !suppressionArmed || !locked) return;
        if (!turret.isAlive() || !turret.isEnabled() || Craftov.isSentryDisabled(turret)) {
            memory.clear();
            suppressionArmed = false;
            return;
        }
        long now = turret.level().getGameTime();
        if (!memory.active(now)) {
            memory.clear();
            suppressionArmed = false;
            return;
        }
        Player target = memory.target();
        if (target == null || !target.isAlive() || target.isSpectator()
                || !permitsKnownPosition(turret, memory.position(), memory.aim())) {
            memory.clear();
            suppressionArmed = false;
            return;
        }
        if (CinderSentries.rocket(turret)) return;
        shootAt(turret, operator, target, memory.aim(), false, true);
    }

    private boolean permitsKnownPosition(TurretEntity turret, Vec3 position, Vec3 aim) {
        if (position == null || !CinderSentries.permitsPosition(turret, position.x, position.y, position.z)) {
            return false;
        }
        if (turret.getPersistentData().get(BRIDGE_LANE) instanceof CompoundTag lane) {
            if (!CinderBridge.FireLane.contains(lane, turret.getX(), position.x, position.y, position.z)) return false;
            if (aim != null && !CinderBridge.FireLane.contains(lane, turret.getX(), aim.x, aim.y, aim.z)) return false;
        }
        return true;
    }

    static boolean keepsFireSlot(TurretEntity turret, LivingEntity target) {
        return turret.isAlive() && !Craftov.isSentryDisabled(turret) && turret.isEnabled()
                && BrainUtils.getTargetOfEntity(turret) == target && turret.isValidTarget(target)
                && CombatSight.hasSightTo(turret.level(), turret.getEyePosition(), target, turret);
    }

    private boolean keepsSuppressionSlot(Mob source, Player target) {
        if (!(source instanceof TurretEntity turret) || !turret.isAlive() || !turret.isEnabled()
                || Craftov.isSentryDisabled(turret)) return false;
        return memory.matches(target) && memory.active(turret.level().getGameTime());
    }

    public ShootResult shoot(TurretEntity turret, IGunOperator operator, Player target) {
        return shootAt(turret, operator, target, null, true, false);
    }

    private ShootResult shootAt(TurretEntity turret, IGunOperator operator, Player target,
                                Vec3 knownAim, boolean liveTarget, boolean lostSight) {
        int stairPhase = CinderSentries.stair(turret) ? Craftov.snowStairPhase() : -1;
        if (stairPhase >= 0 && (stairPhase < 6 || stairPhase >= 34)) return ShootResult.COOL_DOWN;
        boolean snow = CinderSentries.snow(turret);
        var slots = target instanceof ServerPlayer player ? Craftov.sentryFireSlots(player) : null;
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
        var movement = liveTarget ? target.getKnownMovement() : Vec3.ZERO;
        if (liveTarget && movement.lengthSqr() > 0.55 * 0.55) movement = movement.normalize().scale(0.55);

        var aimPoint = knownAim != null ? knownAim
                : CombatSight.aimPoint(target, muzzle, turret.level(), turret);
        var lane = turret.getPersistentData().get(BRIDGE_LANE) instanceof CompoundTag bridgeLane ? bridgeLane : null;
        if (CinderSentries.rocket(turret)) {
            Vec3 rocketAim = trajectoryDirection(turret, aim, muzzle, inherited, aimPoint, 0, movement, lane);
            return fireRocket(turret, operator, target, rocketAim);
        }
        double distance = muzzle.distanceTo(aimPoint);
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
        // Sentries use their direct share immediately; there is no forced suppression-only opening.
        var engagement = warningShots.forShot(target, turret.level().getGameTime(), turret.getRandom()::nextDouble, true);
        double share = engagement.directShare(directShare);
        boolean direct = !lostSight && engagement.wantsDirect(share);
        if (direct && slots != null && !slots.available(turret, turret.level().getGameTime(),
                source -> Craftov.keepsFireSlot(source, target))) direct = false;
        Vec3 direction = direct
                ? trajectoryDirection(turret, aim, muzzle, inherited, aimPoint, 0, movement, lane) : null;
        if (direction == null && direct) direct = false;
        if (!direct) {
            // 2B: random offset around the selected aim point. A real bullet may hit cover/walls on
            // this line, which is valid suppression fire; there is no safe-grazing solve.
            for (int attempt = 0; attempt < 3 && direction == null; attempt++) {
                direction = trajectoryDirection(turret, aim, muzzle, inherited, aimPoint, 0.95, movement, lane);
            }
        }
        if (direction == null) {
            // Budget the skipped round's share of reload time, even though no ammo was spent.
            nextDecisionTick = turret.tickCount + shotTicks + (int) Math.ceil(reloadTicksPerRound);
            engagement.skipped(share, direct);
            return ShootResult.UNKNOWN_FAIL;
        }

        if (slots != null && !slots.claim(turret, turret.level().getGameTime(),
                lostSight ? source -> keepsSuppressionSlot(source, target)
                        : source -> Craftov.keepsFireSlot(source, target), !direct)) return ShootResult.COOL_DOWN;
        float pitch = (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
        float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90;
        ShootResult result = operator.shoot(() -> pitch, () -> yaw);
        if (result == ShootResult.SUCCESS) engagement.fired(share, direct);
        return result;
    }

    private Vec3 trajectoryDirection(TurretEntity turret, SuppressionAim aim, Vec3 muzzle, Vec3 inherited,
                                     Vec3 point, double offsetRadius, Vec3 movement, CompoundTag bridgeLane) {
        Vec3 targetPoint = point;
        if (offsetRadius > 0) {
            Vec3 toward = point.subtract(muzzle);
            Vec3 lateral = new Vec3(-toward.z, 0, toward.x);
            if (lateral.lengthSqr() < 1.0e-7) lateral = new Vec3(1, 0, 0);
            lateral = lateral.normalize();
            Vec3 up = toward.normalize().cross(lateral);
            if (up.lengthSqr() < 1.0e-7) up = new Vec3(0, 1, 0);
            up = up.normalize();
            double angle = turret.getRandom().nextDouble() * Math.PI * 2;
            double radius = offsetRadius * (0.70 + 0.30 * turret.getRandom().nextDouble());
            targetPoint = point.add(lateral.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
        }
        if (bridgeLane != null && !CinderBridge.FireLane.contains(bridgeLane, turret.getX(),
                targetPoint.x, targetPoint.y, targetPoint.z)) return null;
        var anticipated = targetPoint.add(movement.scale(muzzle.distanceTo(targetPoint) / aim.speed()));
        var trajectory = aim.trajectory(muzzle, anticipated, inherited);
        if (trajectory == null) return null;
        anticipated = targetPoint.add(movement.scale(trajectory.travelTicks()));
        trajectory = aim.trajectory(muzzle, anticipated, inherited);
        if (trajectory == null) return null;
        // Offset shots are allowed to terminate on cover/walls (the real kinetic bullet collides there).
        if (offsetRadius <= 0 && !clearTrajectory(turret, aim, trajectory, muzzle, inherited)) return null;
        return trajectory.direction();
    }

    private boolean clearTrajectory(TurretEntity turret, SuppressionAim aim, SuppressionAim.Trajectory trajectory,
                                    Vec3 muzzle, Vec3 inherited) {
        var velocity = aim.initialVelocity(trajectory, inherited);
        var start = muzzle;
        double travel = trajectory.travelTicks() + 0.08;
        for (int step = 0; step < Math.ceil(travel); step++) {
            double fraction = Math.min(1, travel - step);
            var end = start.add(velocity.scale(fraction));
            if (!CombatSight.clearBulletPath(turret.level(), start, end, turret)) return false;
            start = end;
            velocity = aim.nextVelocity(velocity);
        }
        return true;
    }

    public void clearTargeting() {
        warningShots.clear();
        memory.clear();
        targetVisible = false;
        suppressionArmed = false;
        visibleTicks = 0;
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
            var slots = Craftov.sentryFireSlots(player);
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
}

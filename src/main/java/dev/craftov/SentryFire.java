package dev.craftov;

import com.entropy.tacz_turrets.turret.TurretEntity;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.util.AttachmentDataUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class SentryFire {
    private static final ResourceLocation UZI = ResourceLocation.fromNamespaceAndPath("tacz", "uzi");
    private static final ResourceLocation BRIDGE_UZI = Craftov.id("bridge_uzi");
    private static final ResourceLocation BRIDGE_VECTOR = Craftov.id("bridge_vector");
    private double directCredit;
    private int nextDecisionTick;

    public SentryFire(double initialCredit) {
        directCredit = initialCredit;
    }

    public static boolean isBridgeLoadout(ResourceLocation loadout) {
        return BRIDGE_UZI.equals(loadout) || isBridgeVector(loadout);
    }

    public static boolean isBridgeVector(ResourceLocation loadout) {
        return BRIDGE_VECTOR.equals(loadout);
    }

    public ShootResult shoot(TurretEntity turret, IGunOperator operator, Player target) {
        var stack = turret.getGunStack();
        var gun = IGun.getIGunOrNull(stack);
        if (gun == null) return ShootResult.NOT_GUN;
        var gunId = gun.getGunId(stack);
        var index = TimelessAPI.getCommonGunIndex(gunId).orElse(null);
        if (index == null) return ShootResult.ID_NOT_EXIST;
        if (turret.usesMagazine() && !turret.gunHasAmmo()) return ShootResult.NO_AMMO;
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

        double credit = directCredit + directShare;
        boolean direct = credit >= 1;
        var path = new ShotPath(turret, target, aim, muzzle, inherited, movement);
        Vec3 direction = direct ? path.direction(torso, 0, 0) : null;
        if (direction == null) direction = path.suppressionDirection();
        double remainingCredit = direct ? credit - 1 : credit;
        if (direction == null) {
            // Spend the blocked slot so a narrow opening cannot stall later direct shots.
            // No round was spent, so budget the skipped round's share of reload time here.
            nextDecisionTick = turret.tickCount + shotTicks + (int) Math.ceil(reloadTicksPerRound);
            directCredit = remainingCredit;
            return ShootResult.UNKNOWN_FAIL;
        }

        float pitch = (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
        float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90;
        ShootResult result = operator.shoot(() -> pitch, () -> yaw);
        if (result == ShootResult.SUCCESS) directCredit = remainingCredit;
        return result;
    }

    private record ShotPath(TurretEntity turret, Player target, SuppressionAim aim, Vec3 muzzle,
                            Vec3 inherited, Vec3 movement) {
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

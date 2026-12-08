package dev.craftov;

import com.tacz.guns.entity.EntityKineticBullet;
import dev.craftov.mixin.SentryRocketAccessor;
import java.util.UUID;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class RaidExplosives {
    static final String LAUNCHED_TNT = "craftov_launched_tnt";
    private static final String LAUNCHED_FIREBALL = "craftov_launched_fireball";
    private static final String SNOW_FIREBALL = "craftov_snow_fireball";
    private static final String BOMBER_EXPLOSIVE = "craftov_bomber_explosive";
    private static final String SENTRY_ROCKET = "craftov_sentry_rocket";
    static final float SENTRY_ROCKET_DAMAGE = 14.0F;
    private static final double GRAVITY = 0.04;
    private static final double DRAG = 0.98;

    record Arc(Vec3 velocity, int fuse) {}

    static boolean launchTnt(LivingEntity shooter, Vec3 velocity, int fuse) {
        var level = shooter.level();
        var start = launchPosition(shooter);
        var tnt = new PrimedTnt(level, start.x, start.y, start.z, shooter);
        tnt.setFuse(fuse);
        tnt.setDeltaMovement(velocity);
        tnt.getPersistentData().putBoolean(LAUNCHED_TNT, true);
        if (shooter instanceof YardGunner gunner && gunner.isBomber()) markBomberExplosive(tnt, gunner);
        if (!level.addFreshEntity(tnt)) return false;
        level.playSound(null, shooter.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1, 0.75F);
        level.playSound(null, start.x, start.y, start.z, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1, 1);
        return true;
    }

    static boolean launchFireball(LivingEntity shooter) {
        var level = shooter.level();
        var fireball = new LargeFireball(level, shooter, shooter.getLookAngle(), 2);
        fireball.setPos(shooter.getX(), shooter.getEyeY() - 0.15, shooter.getZ());
        fireball.getPersistentData().putBoolean(LAUNCHED_FIREBALL, true);
        if (!level.addFreshEntity(fireball)) return false;
        level.playSound(null, shooter.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1, 0.75F);
        return true;
    }

    static boolean launchSnowFireball(LivingEntity shooter, Vec3 target) {
        var level = shooter.level();
        var muzzle = shooter.getEyePosition().add(0, -0.15, 0);
        var direction = target.subtract(muzzle).normalize();
        var fireball = new LargeFireball(level, shooter, direction, 1);
        fireball.setPos(muzzle.x, muzzle.y, muzzle.z);
        fireball.setDeltaMovement(direction.scale(0.65));
        fireball.getPersistentData().putBoolean(LAUNCHED_FIREBALL, true);
        fireball.getPersistentData().putBoolean(SNOW_FIREBALL, true);
        if (!level.addFreshEntity(fireball)) return false;
        level.playSound(null, shooter.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 1, 0.75F);
        return true;
    }

    static boolean isSnowFireball(Entity entity) {
        return entity instanceof LargeFireball && entity.getPersistentData().getBoolean(SNOW_FIREBALL);
    }

    static boolean isLaunchedFireball(Entity entity) {
        return entity instanceof LargeFireball && entity.getPersistentData().getBoolean(LAUNCHED_FIREBALL);
    }

    static void markBomberExplosive(Entity explosive, YardGunner bomber) {
        explosive.getPersistentData().putUUID(BOMBER_EXPLOSIVE, bomber.getUUID());
    }

    static UUID bomberOwner(Entity explosive) {
        return explosive != null && explosive.getPersistentData().hasUUID(BOMBER_EXPLOSIVE)
                ? explosive.getPersistentData().getUUID(BOMBER_EXPLOSIVE) : null;
    }

    static boolean isExplosive(EntityKineticBullet bullet) {
        return ((SentryRocketAccessor) bullet).craftov$isExplosive();
    }

    static void configureSentryRocket(EntityKineticBullet bullet) {
        bullet.getPersistentData().putBoolean(SENTRY_ROCKET, true);
        bullet.setShotDamageMultiplier(0);
        var explosion = (SentryRocketAccessor) bullet;
        explosion.craftov$setExplosionDamage(SENTRY_ROCKET_DAMAGE);
        explosion.craftov$setExplosionDestroyBlock(false);
    }

    static boolean isSentryRocket(Entity entity) {
        return entity != null && entity.getPersistentData().getBoolean(SENTRY_ROCKET);
    }

    static Arc lob(LivingEntity shooter, Vec3 target) {
        Vec3 start = launchPosition(shooter);
        Vec3 offset = target.add(0, 0.6, 0).subtract(start);
        double range = offset.horizontalDistance();
        if (range < 7 || range > 20 || Math.abs(offset.y) > 5 || !ArenaWorld.inside(target)) return null;
        // Primed TNT applies gravity before moving and drag after moving.
        for (int ticks : new int[] {24, 30, 36}) {
            double travel = (1 - Math.pow(DRAG, ticks)) / (1 - DRAG);
            double fall = GRAVITY * (ticks - DRAG * travel) / (1 - DRAG);
            Vec3 velocity = offset.add(0, fall, 0).scale(1 / travel);
            if (clearArc(shooter, start, velocity, ticks)) return new Arc(velocity, ticks);
        }
        return null;
    }

    private static boolean clearArc(LivingEntity shooter, Vec3 point, Vec3 velocity, int ticks) {
        var box = new AABB(-0.49, 0, -0.49, 0.49, 0.98, 0.49);
        for (int i = 0; i < ticks; i++) {
            velocity = velocity.add(0, -GRAVITY, 0);
            // Check the whole swept box so an edge can block a trajectory even when its center clears.
            if (shooter.level().getBlockCollisions(shooter, box.move(point).expandTowards(velocity))
                    .iterator().hasNext()) return false;
            point = point.add(velocity);
            velocity = velocity.scale(DRAG);
        }
        return true;
    }

    private static Vec3 launchPosition(LivingEntity shooter) {
        return new Vec3(shooter.getX(), shooter.getEyeY() - 0.45, shooter.getZ());
    }
}

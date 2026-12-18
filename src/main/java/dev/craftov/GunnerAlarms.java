package dev.craftov;

import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Bridges a passing bullet to nearby hostile gunners without per-bullet global scans. */
public final class GunnerAlarms {
    private GunnerAlarms() {}

    public static void bulletPassed(EntityKineticBullet bullet, Vec3 from, Vec3 to) {
        if (!(bullet.level() instanceof ServerLevel level) || bullet.isRemoved()) return;
        if (from.distanceToSqr(to) < 1.0e-6) return;
        Entity owner = bullet.getOwner();
        if (owner == null || owner == bullet) return;
        var sweep = new AABB(from, to).inflate(GunnerThreat.NEAR_MISS_RADIUS);
        var gunners = level.getEntitiesOfClass(YardGunner.class, sweep,
                gunner -> gunner.isAlive() && !gunner.isRemoved());
        if (gunners.isEmpty()) return;

        // The bullet may stop on a wall before reaching the full segment. Clip only when a gunner is close.
        var clipped = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, bullet));
        Vec3 end = clipped.getType() == HitResult.Type.MISS ? to : clipped.getLocation();
        if (from.distanceToSqr(end) < 1.0e-6) return;
        sweep = new AABB(from, end).inflate(GunnerThreat.NEAR_MISS_RADIUS);
        for (YardGunner gunner : gunners) {
            if (!sweep.intersects(gunner.getBoundingBox())) continue;
            if (!gunner.hostileToShooter(owner)) continue;
            if (!GunnerThreat.isNearMiss(from, end, gunner.getBoundingBox(), GunnerThreat.NEAR_MISS_RADIUS)) continue;
            gunner.gunnerNearMiss(owner.position(), owner instanceof YardGunner, owner);
        }
    }
}

package dev.craftovsuppression;

import javax.annotation.Nullable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class NearMiss {
    @Nullable
    static Vec3 passingPoint(Vec3 start, Vec3 end, Vec3 eye, AABB hitbox, double radius) {
        Vec3 travel = end.subtract(start);
        double lengthSquared = travel.lengthSqr();
        if (lengthSquared == 0.0) return null;

        // The bullet must cross the plane at eye level perpendicular to its path.
        // This also excludes bullets that start nearby and travel away, such as the player's muzzle.
        double fraction = eye.subtract(start).dot(travel) / lengthSquared;
        if (fraction <= 0.0 || fraction > 1.0) return null;

        Vec3 nearest = start.add(travel.scale(fraction));
        if (eye.distanceToSqr(nearest) >= radius * radius) return null;
        if (hitbox.contains(start) || hitbox.contains(end) || hitbox.clip(start, end).isPresent()) return null;
        return nearest;
    }

    private NearMiss() {}
}

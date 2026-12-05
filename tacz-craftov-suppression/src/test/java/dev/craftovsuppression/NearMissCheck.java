package dev.craftovsuppression;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class NearMissCheck {
    private static final Vec3 EYE = new Vec3(0, 1.62, 0);
    private static final AABB HITBOX = new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3);
    private static final double RADIUS = 1.5;

    public static void main(String[] args) {
        Vec3 point = pass(-8, 8, 0.7);
        require(point != null && point.distanceToSqr(new Vec3(0, EYE.y, 0.7)) < 1.0e-10,
                "A fast bullet that crosses the entire near-miss area in one tick must trigger");
        require(pass(-8, 0, 0.7) != null && pass(0, 8, 0.7) == null,
                "A pass on the shared boundary must belong to exactly one segment");
        require(pass(-8, -0.2, 0.7) == null,
                "A segment stopped before it passes the player must not trigger");
        require(pass(0.4, 8, 0.7) == null,
                "A nearby bullet traveling away from the player must not trigger");
        require(pass(-8, 8, 0.2) == null, "A direct hit must not count as a near miss");
        require(pass(-8, 8, 1.5) == null, "A pass at the configured radius must have zero strength");
        require(pass(0.5, 0.5, 0.7) == null, "A stationary projectile must not trigger");
        require(NearMiss.passingPoint(new Vec3(-8, 1.9, 0), new Vec3(8, 1.9, 0), EYE, HITBOX, RADIUS) != null,
                "A bullet just above the player must trigger");
    }

    private static Vec3 pass(double startX, double endX, double z) {
        return NearMiss.passingPoint(new Vec3(startX, EYE.y, z), new Vec3(endX, EYE.y, z), EYE, HITBOX, RADIUS);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

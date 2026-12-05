package dev.craftov;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

record BridgeSuppressionAim(double speed, double gravity, double drag) {
    static double directShotChance(double distance) {
        return Mth.clampedLerp(0.60, 0.20, (distance - 15) / (55 - 15));
    }

    static Vec3 passingPoint(Vec3 muzzle, Vec3 eye, double offset) {
        Vec3 toward = eye.subtract(muzzle);
        return eye.add(new Vec3(-toward.z, 0, toward.x).normalize().scale(offset));
    }

    Vec3 direction(Vec3 muzzle, Vec3 passingPoint, Vec3 inheritedMotion) {
        var trajectory = new SuppressionAim(speed, gravity, drag).trajectory(muzzle, passingPoint, inheritedMotion);
        return trajectory == null ? passingPoint.subtract(muzzle) : trajectory.direction();
    }
}

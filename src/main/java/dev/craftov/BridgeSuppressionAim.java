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
        Vec3 offset = passingPoint.subtract(muzzle);
        double travel = 0;
        double velocity = 1;
        double fallSpeed = 0;
        Vec3 corrected = offset;
        // TaCZ moves the bullet first, then applies drag and gravity. Find the first tick
        // when the bullet can reach the passing point and refine the aim within that tick.
        for (int tick = 0; tick < 20; tick++) {
            double nextTravel = travel + velocity;
            Vec3 next = corrected.add(0, fallSpeed, 0).subtract(inheritedMotion.scale(velocity));
            if (next.lengthSqr() <= speed * speed * nextTravel * nextTravel) {
                double low = 0;
                double high = 1;
                for (int step = 0; step < 8; step++) {
                    double fraction = (low + high) / 2;
                    double reach = speed * (travel + velocity * fraction);
                    if (corrected.lerp(next, fraction).lengthSqr() > reach * reach) low = fraction;
                    else high = fraction;
                }
                return corrected.lerp(next, high);
            }
            corrected = next;
            travel = nextTravel;
            velocity *= drag;
            fallSpeed = fallSpeed * drag + gravity;
        }
        return offset;
    }
}

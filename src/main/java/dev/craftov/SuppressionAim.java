package dev.craftov;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

record SuppressionAim(double speed, double gravity, double drag) {
    record Trajectory(Vec3 direction, double travelTicks) {}

    static Vec3 passingPoint(Vec3 muzzle, Vec3 eye, double offset, int side) {
        Vec3 toward = eye.subtract(muzzle);
        Vec3 lateral = new Vec3(-toward.z, 0, toward.x).normalize();
        if (lateral == Vec3.ZERO) lateral = new Vec3(1, 0, 0);
        Vec3 axis = side == 0 ? toward.normalize().cross(lateral).scale(-1) : lateral.scale(side);
        return eye.add(axis.scale(offset));
    }

    Trajectory trajectory(Vec3 muzzle, Vec3 passingPoint, Vec3 inheritedMotion) {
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
                return new Trajectory(corrected.lerp(next, high), tick + high);
            }
            corrected = next;
            travel = nextTravel;
            velocity *= drag;
            fallSpeed = fallSpeed * drag + gravity;
        }
        return null;
    }

    Vec3 initialVelocity(Trajectory trajectory, Vec3 inheritedMotion) {
        return trajectory.direction.normalize().scale(speed).add(inheritedMotion);
    }

    Vec3 nextVelocity(Vec3 velocity) {
        return velocity.scale(drag).add(0, -gravity, 0);
    }

    static boolean crosses(AABB bounds, Vec3 from, Vec3 to) {
        return bounds.contains(from) || bounds.contains(to) || bounds.clip(from, to).isPresent();
    }
}

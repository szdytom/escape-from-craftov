package dev.craftov;

import java.util.Locale;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Replays vanilla arrow flight independently of the solver. Distances are horizontal blocks. */
public final class CrossbowAimCheck {
    private static final Vec3 MUZZLE = new Vec3(0, 1.95 * 0.85 - 0.1, 0);
    private static final int SAMPLES = 100_000;

    public static void main(String[] args) {
        checkAim();
        System.out.println("distance,height,target_lateral_blocks_per_tick,hits,shots");
        for (int distance : new int[]{20, 28, 32, 36, 40, 44, 48, 50, 52, 56, 60, 72}) {
            for (int height : new int[]{-12, -4, 0, 4, 12}) simulate(distance, height, 0);
        }
        for (int height : new int[]{-24, 0, 24}) simulate(60, height, 0.22);
    }

    static void checkAim() {
        for (int distance : new int[]{2, 28, 50, 60, 72}) {
            for (double height : new double[]{-24.25, -5.5, 0, 7.25, 24.25}) {
                var target = MUZZLE.add(distance * 0.6, height, -distance * 0.8);
                for (Vec3 movement : new Vec3[]{Vec3.ZERO, new Vec3(0.17, 0.04, 0.11)}) {
                    var shot = CrossbowAim.solve(MUZZLE, target, movement);
                    if (shot == null) throw new AssertionError("Unexpected unreachable target " + target);
                    var velocity = shot.direction().scale(3.15F);
                    var p = MUZZLE;
                    for (int tick = 0; tick < shot.ticks(); tick++) {
                        p = p.add(velocity.scale(Math.min(1, shot.ticks() - tick)));
                        velocity = velocity.scale(0.99F).subtract(0, 0.05, 0);
                    }
                    if (p.distanceTo(target.add(movement.scale(shot.ticks()))) > 0.08) {
                        throw new AssertionError("Missed target " + target + " velocity " + movement + " at " + p);
                    }
                }
            }
        }
        if (CrossbowAim.solve(MUZZLE, MUZZLE.add(500, 0, 0), Vec3.ZERO) != null) {
            throw new AssertionError("Unreachable arrow trajectory");
        }
    }

    private static void simulate(int distance, int height, double lateralSpeed) {
        var movement = new Vec3(0, 0, lateralSpeed);
        // Standing player's center + 0.27, as selected by CombatGoal with a clear sightline.
        var shot = CrossbowAim.solve(MUZZLE, new Vec3(distance, height + 1.17, 0), movement);
        var direction = shot.direction().normalize();
        var box = new AABB(distance - 0.3, height, -0.3, distance + 0.3, height + 1.8, 0.3).inflate(0.3F);
        // Level ground on the lower side; a half-block-wide ledge in front of the higher endpoint.
        double floor = Math.min(0, height);
        var ledge = height > 0 ? new AABB(distance - 0.5, floor - 1, -1000, 1000, height, 1000)
                : new AABB(-1000, floor - 1, -1000, 0.5, 0, 1000);
        var random = RandomSource.create(20261206L + 101L * distance + height);
        int hits = 0;
        for (int i = 0; i < SAMPLES; i++) {
            double noise = 0.0172275 * CrossbowAim.INACCURACY;
            var velocity = direction.add(random.triangle(0, noise), random.triangle(0, noise),
                    random.triangle(0, noise)).scale(CrossbowAim.SPEED);
            if (hit(velocity, box, ledge, floor, lateralSpeed)) hits++;
        }
        System.out.printf(Locale.ROOT, "%d,%d,%.2f,%d,%d%n", distance, height, lateralSpeed, hits, SAMPLES);
    }

    private static boolean hit(Vec3 velocity, AABB box, AABB ledge, double floor, double lateralSpeed) {
        double x = MUZZLE.x, y = MUZZLE.y, z = MUZZLE.z;
        double vx = velocity.x, vy = velocity.y, vz = velocity.z;
        for (int tick = 0; x <= box.maxX && y >= floor; tick++) {
            double endX = x + vx, endY = y + vy, endZ = z + vz;
            if (endX >= box.minX || (x <= ledge.maxX && endX >= ledge.minX && endY <= ledge.maxY)) {
                var start = new Vec3(x, y, z);
                var end = new Vec3(endX, endY, endZ);
                if (endY < floor) end = start.lerp(end, (floor - y) / vy);
                var block = ledge.clip(start, end);
                if (block.isPresent()) end = block.get();
                double fraction = (end.x - x) / vx;
                // Put the endpoints in the translating player's frame for swept hitbox collision.
                if (box.clip(start.subtract(0, 0, lateralSpeed * tick),
                        end.subtract(0, 0, lateralSpeed * (tick + fraction))).isPresent()) return true;
                if (block.isPresent()) return false;
            }
            x = endX;
            y = endY;
            z = endZ;
            vx *= 0.99F;
            vy = vy * 0.99F - 0.05;
            vz *= 0.99F;
        }
        return false;
    }
}

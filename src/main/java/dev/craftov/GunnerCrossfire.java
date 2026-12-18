package dev.craftov;

import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Pure crossfire geometry: pick diverse firing angles and flank sides. */
final class GunnerCrossfire {
    private GunnerCrossfire() {}

    static double angleDegrees(Vec3 target, Vec3 point) {
        double dx = point.x - target.x;
        double dz = point.z - target.z;
        if (dx * dx + dz * dz < 1.0e-8) return 0;
        return Math.toDegrees(Math.atan2(dz, dx));
    }

    static double angularSeparation(Vec3 target, Vec3 first, Vec3 second) {
        double difference = Math.abs(angleDegrees(target, first) - angleDegrees(target, second)) % 360.0;
        return difference > 180.0 ? 360.0 - difference : difference;
    }

    static boolean crowded(Vec3 candidate, Vec3 target, List<Vec3> allies, double minAngle, double minSpacing) {
        for (Vec3 ally : allies) {
            double dx = candidate.x - ally.x;
            double dz = candidate.z - ally.z;
            if (dx * dx + dz * dz < minSpacing * minSpacing) return true;
            if (angularSeparation(target, candidate, ally) < minAngle) return true;
        }
        return false;
    }

    static double separationScore(Vec3 candidate, Vec3 target, List<Vec3> allies) {
        if (allies.isEmpty()) return 180.0;
        double minAngle = 180.0;
        double minDistance = Double.POSITIVE_INFINITY;
        for (Vec3 ally : allies) {
            minAngle = Math.min(minAngle, angularSeparation(target, candidate, ally));
            double dx = candidate.x - ally.x;
            double dz = candidate.z - ally.z;
            minDistance = Math.min(minDistance, Math.sqrt(dx * dx + dz * dz));
        }
        return Math.min(minAngle, 60.0) + Math.min(minDistance, 3.0) * 8.0;
    }

    static int pick(List<Vec3> candidates, Vec3 target, List<Vec3> allies, double minAngle, double minSpacing) {
        int best = -1;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int index = 0; index < candidates.size(); index++) {
            Vec3 candidate = candidates.get(index);
            double score = separationScore(candidate, target, allies);
            if (crowded(candidate, target, allies, minAngle, minSpacing)) score -= 90.0;
            if (score > bestScore) {
                bestScore = score;
                best = index;
            }
        }
        return best;
    }

    static int chooseSide(Vec3 self, Vec3 target, List<Vec3> allies, int fallback) {
        double base = angleDegrees(target, self);
        int positive = 0;
        int negative = 0;
        for (Vec3 ally : allies) {
            double delta = angleDegrees(target, ally) - base;
            while (delta > 180.0) delta -= 360.0;
            while (delta < -180.0) delta += 360.0;
            if (Math.abs(delta) >= 90.0) continue;
            if (delta >= 0) positive++;
            else negative++;
        }
        if (positive == negative) return fallback == 0 ? 1 : (fallback < 0 ? -1 : 1);
        // Move away from the ally that currently shares our side of the target.
        return positive > negative ? -1 : 1;
    }

    static Vec3 orbitPoint(Vec3 self, Vec3 target, int side, double degrees, double minRange, double maxRange) {
        double dx = self.x - target.x;
        double dz = self.z - target.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        distance = Math.max(minRange, Math.min(maxRange, distance < 1.0e-6 ? minRange : distance));
        double angle = Math.atan2(dz, dx) + Math.toRadians(degrees) * (side < 0 ? -1 : 1);
        return new Vec3(target.x + Math.cos(angle) * distance, self.y, target.z + Math.sin(angle) * distance);
    }

    static Vec3 rotateAround(Vec3 point, Vec3 target, double degrees) {
        double dx = point.x - target.x;
        double dz = point.z - target.z;
        double radians = Math.toRadians(degrees);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        return new Vec3(target.x + dx * cos - dz * sin, point.y, target.z + dx * sin + dz * cos);
    }
}

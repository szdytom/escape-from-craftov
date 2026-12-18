package dev.craftov;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Immediate alerts and near-miss geometry for a single gunner. */
final class GunnerThreat {
    static final double NEAR_MISS_RADIUS = 1.6;
    private static final int HIT_URGENT_TICKS = 30;
    private static final int NEAR_MISS_URGENT_TICKS = 20;
    private static final int CASUALTY_URGENT_TICKS = 40;

    private Vec3 source;
    private boolean rival;
    private int sourceUntil;
    private int urgentUntil;

    void hit(Vec3 point, boolean rival, int tick) {
        record(point, rival, tick, tick + 100, tick + HIT_URGENT_TICKS);
    }

    void nearMiss(Vec3 point, boolean rival, int tick) {
        record(point, rival, tick, tick + 80, tick + NEAR_MISS_URGENT_TICKS);
    }

    void casualty(Vec3 point, boolean rival, int tick) {
        record(point, rival, tick, tick + 120, tick + CASUALTY_URGENT_TICKS);
    }

    void receivedAlarm(Vec3 point, boolean rival, int tick) {
        record(point, rival, tick, tick + 80, Math.min(urgentUntil, tick));
    }

    private void record(Vec3 point, boolean rival, int tick, int sourceUntil, int urgentUntil) {
        if (point == null) return;
        this.source = point;
        this.rival = rival;
        this.sourceUntil = Math.max(this.sourceUntil, sourceUntil);
        this.urgentUntil = Math.max(this.urgentUntil, urgentUntil);
    }

    boolean active(int tick) {
        return source != null && tick < sourceUntil;
    }

    boolean urgent(int tick) {
        return source != null && tick < urgentUntil;
    }

    Vec3 source(int tick) {
        return active(tick) ? source : null;
    }

    boolean rival() {
        return rival;
    }

    void clear() {
        source = null;
        rival = false;
        sourceUntil = 0;
        urgentUntil = 0;
    }

    static boolean isNearMiss(Vec3 from, Vec3 to, AABB body, double radius) {
        if (body.clip(from, to).isPresent()) return false;
        return segmentDistanceSqr(from, to, body) <= radius * radius;
    }

    static double segmentDistanceSqr(Vec3 from, Vec3 to, AABB box) {
        double lo = 0;
        double hi = 1;
        for (int iteration = 0; iteration < 24; iteration++) {
            double first = lo + (hi - lo) / 3;
            double second = hi - (hi - lo) / 3;
            if (pointDistanceSqr(from.lerp(to, first), box)
                    <= pointDistanceSqr(from.lerp(to, second), box)) {
                hi = second;
            } else {
                lo = first;
            }
        }
        return pointDistanceSqr(from.lerp(to, (lo + hi) * 0.5), box);
    }

    private static double pointDistanceSqr(Vec3 point, AABB box) {
        double dx = Math.max(Math.max(box.minX - point.x, 0), point.x - box.maxX);
        double dy = Math.max(Math.max(box.minY - point.y, 0), point.y - box.maxY);
        double dz = Math.max(Math.max(box.minZ - point.z, 0), point.z - box.maxZ);
        return dx * dx + dy * dy + dz * dz;
    }
}

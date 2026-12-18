package dev.craftovsuppression;

import java.util.Map;
import java.util.UUID;

final class DirectionConfusion {
    static final int DEFAULT_ANGLE = 45;
    static final int MAX_ANGLE = 180;
    static final int DEFAULT_RECOVERY_TICKS = 60;
    static final int MAX_RECOVERY_TICKS = 1200;
    static final int SOURCE_MEMORY_TICKS = 60;
    static final long JUMP_INTERVAL_MILLIS = 90L;
    static final float MIN_DISPLAY_OFFSET = 45.0f;
    private static final long GOLDEN = 0x9E3779B97F4A7C15L;

    interface Source {
        float yaw();

        long lastTick();
    }

    static float angularGap(float first, float second) {
        float difference = wrapDegrees(first - second);
        return difference < 0.0f ? -difference : difference;
    }

    static float wrapDegrees(float degrees) {
        if (!Float.isFinite(degrees)) return 0.0f;
        float wrapped = degrees % 360.0f;
        if (wrapped >= 180.0f) wrapped -= 360.0f;
        if (wrapped < -180.0f) wrapped += 360.0f;
        return wrapped;
    }

    static boolean hasConflict(Map<UUID, ? extends Source> sources, long now, int angle) {
        return hasConflict(sources, now, SOURCE_MEMORY_TICKS, angle);
    }

    static boolean hasConflict(Map<UUID, ? extends Source> sources, long now, int memoryTicks, int angle) {
        if (sources.size() < 2) return false;
        int threshold = Math.max(0, Math.min(MAX_ANGLE, angle));
        int memory = Math.max(1, memoryTicks);
        for (var first : sources.entrySet()) {
            var left = first.getValue();
            if (!live(left, now, memory)) continue;
            for (var second : sources.entrySet()) {
                if (first.getKey().equals(second.getKey())) continue;
                var right = second.getValue();
                if (!live(right, now, memory)) continue;
                if (angularGap(left.yaw(), right.yaw()) >= threshold) return true;
            }
        }
        return false;
    }

    private static boolean live(Source source, long now, int memory) {
        long age = now - source.lastTick();
        return age >= 0 && age < memory;
    }

    static boolean isConfused(boolean enabled, boolean conflictNow, long lastConflictTick, long now, int recoveryTicks) {
        if (!enabled) return false;
        if (conflictNow) return true;
        int recovery = Math.max(0, Math.min(MAX_RECOVERY_TICKS, recoveryTicks));
        if (lastConflictTick < 0 || now < lastConflictTick) return false;
        return now - lastConflictTick < recovery;
    }

    static float displayedYaw(float trueYaw, boolean confused, long seed, long millis) {
        if (!confused || !Float.isFinite(trueYaw)) return trueYaw;
        long bucket = Math.floorDiv(millis, JUMP_INTERVAL_MILLIS);
        long random = mix(seed * GOLDEN + bucket * 0xD1B54A32D192ED03L + 0x94D049BB133111EBL);
        float unit = (random >>> 40) * (1.0f / (1 << 24));
        float magnitude = MIN_DISPLAY_OFFSET + unit * (180.0f - MIN_DISPLAY_OFFSET);
        float offset = ((random >>> 24) & 1L) != 0L ? -magnitude : magnitude;
        float display = (trueYaw + offset) % 360.0f;
        return display < 0.0f ? display + 360.0f : display;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private DirectionConfusion() {}
}

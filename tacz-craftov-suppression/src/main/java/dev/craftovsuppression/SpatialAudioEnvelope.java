package dev.craftovsuppression;

final class SpatialAudioEnvelope {
    static final long FADE_IN_MILLIS = 150L;
    static final long RECOVERY_MILLIS = 600L;

    static float step(float current, boolean active, long elapsedMillis) {
        float from = Math.max(0.0f, Math.min(1.0f, Float.isFinite(current) ? current : 0.0f));
        float target = active ? 1.0f : 0.0f;
        if (from == target) return target;
        if (elapsedMillis <= 0L) return from;
        long duration = active ? FADE_IN_MILLIS : RECOVERY_MILLIS;
        float delta = Math.abs(target - from);
        float amount = (float) elapsedMillis / duration;
        if (amount >= delta) return target;
        return from + (target > from ? amount : -amount);
    }

    private SpatialAudioEnvelope() {}
}

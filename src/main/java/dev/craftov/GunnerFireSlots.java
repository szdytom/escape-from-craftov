package dev.craftov;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

final class GunnerFireSlots<T> {
    private static final int LIMIT = 2;
    private static final int MAX_LIMIT = 4;
    private static final int HOLD_TICKS = 20;
    private record Claim(long tick, boolean suppressionOnly) {}

    private final Map<T, Claim> lastClaim = new HashMap<>(LIMIT + 1);
    private final boolean extraSuppression;
    private final int limit;

    GunnerFireSlots() {
        this(false, LIMIT);
    }

    GunnerFireSlots(boolean extraSuppression) {
        this(extraSuppression, LIMIT);
    }

    GunnerFireSlots(boolean extraSuppression, int limit) {
        this.extraSuppression = extraSuppression;
        this.limit = Math.clamp(limit, 1, MAX_LIMIT);
    }

    static int focusLimit(int players) {
        // Solo and duo keep the original two-gunner cap. Larger squads allow a
        // modest fourth source late on without removing focus-fire protection.
        return Math.min(MAX_LIMIT, LIMIT + Math.max(0, players - 1) / 2);
    }

    boolean available(T gunner, long tick, Predicate<T> canContinue) {
        return available(gunner, tick, canContinue, false);
    }

    boolean available(T gunner, long tick, Predicate<T> canContinue, boolean suppression) {
        // Keep this tick's claims even if a shot immediately causes a reload or a target change.
        lastClaim.entrySet().removeIf(entry -> entry.getValue().tick + HOLD_TICKS <= tick
                || (entry.getValue().tick < tick && !canContinue.test(entry.getKey())));
        var claim = lastClaim.get(gunner);
        if (claim != null && (!claim.suppressionOnly || suppression)) return true;
        return primaryCount() < limit || extraSuppression && suppression && lastClaim.values().stream().noneMatch(Claim::suppressionOnly);
    }

    boolean claim(T gunner, long tick, Predicate<T> canContinue) {
        return claim(gunner, tick, canContinue, false);
    }

    boolean claim(T gunner, long tick, Predicate<T> canContinue, boolean suppression) {
        if (!available(gunner, tick, canContinue, suppression)) return false;
        var current = lastClaim.get(gunner);
        boolean extra = (current == null || current.suppressionOnly) && primaryCount() >= limit;
        lastClaim.put(gunner, new Claim(tick, extra));
        return true;
    }

    private long primaryCount() {
        return lastClaim.values().stream().filter(claim -> !claim.suppressionOnly).count();
    }
}

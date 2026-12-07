package dev.craftov;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

final class GunnerFireSlots<T> {
    private static final int LIMIT = 2;
    private static final int HOLD_TICKS = 20;
    private final Map<T, Long> lastClaim = new HashMap<>(LIMIT);

    boolean available(T gunner, long tick, Predicate<T> canContinue) {
        // Keep this tick's claims even if a shot immediately causes a reload or a target change.
        lastClaim.entrySet().removeIf(entry -> entry.getValue() + HOLD_TICKS <= tick
                || (entry.getValue() < tick && !canContinue.test(entry.getKey())));
        return lastClaim.containsKey(gunner) || lastClaim.size() < LIMIT;
    }

    boolean claim(T gunner, long tick, Predicate<T> canContinue) {
        if (!available(gunner, tick, canContinue)) return false;
        lastClaim.put(gunner, tick);
        return true;
    }
}

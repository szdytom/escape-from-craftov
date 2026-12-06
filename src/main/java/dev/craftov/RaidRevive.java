package dev.craftov;

import java.util.UUID;

final class RaidRevive {
    static final double RANGE = 3;
    static final float REVIVED_HEALTH = 4;
    static final int TOTEM_DURATION_TICKS = 30;
    private static final int MAX_PENALTY_STEPS = 3;

    private final int expiresAt;
    private final int durationTicks;
    private UUID rescuer;
    private int completesAt;
    private int totemCompletesAt;

    RaidRevive(int now, int previousDowns) {
        int penaltySteps = Math.min(previousDowns, MAX_PENALTY_STEPS);
        expiresAt = now + (90 - 15 * penaltySteps) * 20;
        durationTicks = 90 + 30 * penaltySteps;
    }

    int downedTicks(int now) {
        return Math.max(0, expiresAt - now);
    }

    boolean shouldEliminate(int now) {
        return rescuer == null && !usingTotem() && downedTicks(now) == 0;
    }

    UUID rescuer() {
        return rescuer;
    }

    int durationTicks() {
        return durationTicks;
    }

    boolean start(UUID player, int now) {
        if (rescuer != null || downedTicks(now) == 0) return false;
        rescuer = player;
        completesAt = now + durationTicks;
        return true;
    }

    void interrupt() {
        rescuer = null;
    }

    int rescueTicks(int now) {
        return rescuer == null ? 0 : Math.max(0, completesAt - now);
    }

    boolean canComplete(int now) {
        return rescuer != null && rescueTicks(now) == 0;
    }

    boolean usingTotem() {
        return totemCompletesAt != 0;
    }

    boolean setTotemHeld(boolean held, int now) {
        if (held == usingTotem() || (held && downedTicks(now) == 0)) return false;
        totemCompletesAt = held ? now + TOTEM_DURATION_TICKS : 0;
        return true;
    }

    int totemTicks(int now) {
        return usingTotem() ? Math.max(0, totemCompletesAt - now) : 0;
    }

    boolean canCompleteTotem(int now) {
        return usingTotem() && totemTicks(now) == 0;
    }
}

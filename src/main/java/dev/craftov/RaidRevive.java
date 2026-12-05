package dev.craftov;

import java.util.UUID;

final class RaidRevive {
    static final int DOWNED_TICKS = 90 * 20;
    static final int RESCUE_TICKS = 90;
    static final double RANGE = 3;
    static final float REVIVED_HEALTH = 4;

    private final int expiresAt;
    private UUID rescuer;
    private int completesAt;

    RaidRevive(int now) {
        expiresAt = now + DOWNED_TICKS;
    }

    int downedTicks(int now) {
        return Math.max(0, expiresAt - now);
    }

    boolean shouldEliminate(int now) {
        return rescuer == null && downedTicks(now) == 0;
    }

    UUID rescuer() {
        return rescuer;
    }

    boolean start(UUID player, int now) {
        if (rescuer != null || downedTicks(now) == 0) return false;
        rescuer = player;
        completesAt = now + RESCUE_TICKS;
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
}

package dev.craftov;

import net.minecraft.world.phys.Vec3;

final class GunnerReaction<T> {
    private static final int ALERT_QUIET_TICKS = 40;
    private static final int CONFIRM_TICKS = 8;
    private static final int REACQUIRE_TICKS = 16;
    private static final int REACQUIRE_DISTANCE_SQR = 5 * 5;
    private static final int COMBAT_READY_TICKS = 200;

    private int alert;
    private int decayAfter;
    private T subject;
    private Vec3 lastPosition;
    private int lastSeen;
    private int confirmAt;
    private boolean confirmed;
    private int aimAt;
    private int readyUntil;

    int alertAt(int tick) {
        return Math.max(0, alert - Math.max(0, tick - decayAfter) / 2);
    }

    void raiseAlert(int minimum, int tick) {
        alert = Math.max(minimum, alertAt(tick));
        decayAfter = tick + ALERT_QUIET_TICKS;
    }

    void fired(int tick) {
        raiseAlert(Math.min(100, Math.max(65, alertAt(tick) + 12)), tick);
        readyUntil = Math.max(readyUntil, tick + COMBAT_READY_TICKS);
    }

    T subject(int tick) {
        return tick - lastSeen <= REACQUIRE_TICKS ? subject : null;
    }

    void forgetExpiredSight(int tick) {
        if (subject != null && tick - lastSeen > REACQUIRE_TICKS) {
            subject = null;
            lastPosition = null;
            confirmed = false;
            resetAim();
        }
    }

    boolean hasLock(T target, Vec3 position, int tick) {
        return confirmed && canResume(target, position, tick);
    }

    private boolean canResume(T target, Vec3 position, int tick) {
        int elapsed = tick - lastSeen;
        return target == subject && lastPosition != null && elapsed <= REACQUIRE_TICKS
                && (elapsed <= 1 || position.distanceToSqr(lastPosition) <= REACQUIRE_DISTANCE_SQR);
    }

    private boolean combatReady(int tick) {
        return tick < readyUntil;
    }

    boolean observe(T target, Vec3 position, int tick, double speed) {
        if (!canResume(target, position, tick)) {
            boolean prepared = combatReady(tick);
            subject = target;
            if (prepared) {
                // A gunner already shouldered for this fight does not repeat the
                // confirmation or warmup when the target changes or moves to a new spot.
                confirmed = true;
                confirmAt = tick;
                aimAt = tick;
            } else {
                confirmed = false;
                confirmAt = tick + delay(CONFIRM_TICKS, speed, tick);
                resetAim();
            }
        } else if (tick - lastSeen > 1) {
            int hiddenTicks = tick - lastSeen - 1;
            if (!confirmed) confirmAt += hiddenTicks;
            // Pause a partial aim during brief occlusion, but keep a completed aim ready.
            if (aimAt > lastSeen) aimAt += hiddenTicks;
        }
        lastSeen = tick;
        lastPosition = position;
        confirmed |= tick >= confirmAt;
        if (confirmed && aimAt != 0 && tick >= aimAt) markReady(tick);
        return confirmed;
    }

    boolean aim(T target, int tick, int warmup, double speed) {
        if (target != subject || !confirmed) return false;
        if (aimAt == 0) {
            if (tick - lastSeen > 1) return false;
            aimAt = tick + delay(warmup, speed, tick);
        }
        if (tick < aimAt) return false;
        markReady(tick);
        return true;
    }

    boolean canFireAtLastKnown(T target, int tick) {
        return target == subject && confirmed && lastPosition != null && aimAt != 0
                && tick >= aimAt && tick - lastSeen <= REACQUIRE_TICKS;
    }

    Vec3 lastPosition(T target, int tick) {
        return target == subject && lastPosition != null && tick - lastSeen <= REACQUIRE_TICKS
                ? lastPosition : null;
    }

    void resetAim() {
        aimAt = 0;
    }

    private void markReady(int tick) {
        readyUntil = Math.max(readyUntil, tick + COMBAT_READY_TICKS);
    }

    private int delay(int baseTicks, double speed, int tick) {
        double alertFactor = 1 - 0.25 * alertAt(tick) / 100;
        return Math.max(1, (int) Math.round(baseTicks * alertFactor / speed));
    }
}

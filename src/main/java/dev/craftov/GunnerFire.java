package dev.craftov;

import net.minecraft.util.Mth;

final class GunnerFire {
    private static final int SWEEP_PERCENT = 35;
    private static final int TICK_MILLIS = 50;
    private static final int MIN_RELOAD_TICKS = 12;
    private static final int READY_TICKS = 3;
    private static final double BASE_DIRECT_SHARE = 0.40;
    static final double MAX_DIRECT_SHARE = 0.80;
    private static final int DIRECT_WINDOW_MILLIS = 1000;
    private static final int SNOW_CLOSE_DISTANCE = 6;
    private static final int SNOW_FAR_DISTANCE = 24;

    enum Style {
        SWEEP, BURSTS;

        static Style choose(int roll) {
            return roll < SWEEP_PERCENT ? SWEEP : BURSTS;
        }
    }

    enum Burst {
        NONE(0, 0), COMPACT(6, 350), RIFLE(5, 400), SUPPORT(9, 450);

        private final int rounds;
        private final int pauseMillis;

        Burst(int rounds, int pauseMillis) {
            this.rounds = rounds;
            this.pauseMillis = pauseMillis;
        }

        long duration(int shots, long interval) {
            return shots * interval + (rounds == 0 ? 0 : shots / rounds * extraPause(interval));
        }

        private long extraPause(long interval) {
            return Math.max(0, pauseMillis - interval);
        }
    }

    record MagazinePlan(int reloadTicks, double directShare, int directLimit) {}

    private long nextShot;
    private int shotsInBurst;
    private final long[] directShots;
    private int nextDirectIndex;
    private int directShotCount;

    GunnerFire() {
        this(false);
    }

    GunnerFire(boolean snow) {
        directShots = new long[DIRECT_WINDOW_MILLIS / TICK_MILLIS];
    }

    boolean ready(long now) {
        return now >= nextShot;
    }

    long shotTime(long now) {
        // Keep sub-tick timing without catching up on missed shots after a stall.
        return Math.max(nextShot, now - (TICK_MILLIS - 1));
    }

    boolean hasDirectSlot(long time, int limit) {
        if (limit == 0 || directShotCount < limit) return true;
        int oldest = Math.floorMod(nextDirectIndex - limit, directShots.length);
        return time - directShots[oldest] >= DIRECT_WINDOW_MILLIS;
    }

    void fired(long time, long interval, Burst burst, boolean direct) {
        if (direct) {
            directShots[nextDirectIndex] = time;
            nextDirectIndex = (nextDirectIndex + 1) % directShots.length;
            directShotCount = Math.min(directShotCount + 1, directShots.length);
        }
        nextShot = time + interval;
        if (burst.rounds != 0 && ++shotsInBurst == burst.rounds) {
            nextShot += burst.extraPause(interval);
            shotsInBurst = 0;
        }
    }

    void interruptBurst() {
        shotsInBurst = 0;
    }

    void retry(long now) {
        nextShot = now + 1;
    }

    static double snowDirectShare(double distance, double farShare, double closeShare) {
        double progress = (distance - SNOW_CLOSE_DISTANCE) / (SNOW_FAR_DISTANCE - SNOW_CLOSE_DISTANCE);
        return Mth.clampedLerp(closeShare, farShare, progress);
    }

    static int snowDirectLimit(long interval, int legacyBurst, double share) {
        return directLimitFor(interval, legacyBurst, share);
    }

    static int directLimitFor(long interval, int legacyBurst, double share) {
        return Math.min(DIRECT_WINDOW_MILLIS / TICK_MILLIS, directLimit(interval, legacyBurst, share));
    }

    static double scaledDirectShare(double share, double scale) {
        return Math.min(MAX_DIRECT_SHARE, Math.max(0, share * scale));
    }

    private static int directLimit(long interval, int legacyBurst, double share) {
        return Math.max(legacyBurst, (int) Math.ceil(DIRECT_WINDOW_MILLIS * share / interval));
    }

    static MagazinePlan magazinePlan(int magazine, long interval, Burst burst, long legacyInterval,
                                     int legacyShotTicks, int legacyBurst, int legacyReloadTicks,
                                     double legacyDamageRatio) {
        long legacyGap = Math.max(legacyInterval, legacyShotTicks * TICK_MILLIS);
        // The old tail added a uniform 12–17 tick pause on top of the normal shot interval.
        long legacyPause = Math.max(legacyInterval, legacyShotTicks * TICK_MILLIS + 725);
        long legacyCycle = magazine * legacyGap + magazine / legacyBurst * (legacyPause - legacyGap)
                + (legacyReloadTicks + READY_TICKS) * TICK_MILLIS;
        long firingTime = burst.duration(magazine, interval);
        double directCycle = legacyCycle / legacyDamageRatio;
        int maximumReload = (int) Math.floor((directCycle * BASE_DIRECT_SHARE - firingTime) / TICK_MILLIS)
                - READY_TICKS;
        int reload = Math.clamp(maximumReload, MIN_RELOAD_TICKS, legacyReloadTicks);
        long cycle = firingTime + (reload + READY_TICKS) * TICK_MILLIS;
        double share = Math.min(BASE_DIRECT_SHARE, cycle / directCycle);
        return new MagazinePlan(reload, share, directLimit(interval, legacyBurst, share));
    }
}

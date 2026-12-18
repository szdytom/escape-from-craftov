package dev.craftov;

import net.minecraft.world.entity.EntityDimensions;

/** Prone posture decision, quota and synchronized hitbox/eye dimensions. */
final class GunnerPosture {
    static final float PRONE_WIDTH = 0.6F;
    static final float PRONE_HEIGHT = 0.72F;
    static final float PRONE_EYE = 0.42F;
    private static final int RECOVER_CHECK_TICKS = 240;
    private static final int STAND_COOLDOWN = 40;

    record Situation(boolean allowed, boolean hasContact, boolean sniper, boolean lowCover,
                     double targetDistanceSqr, boolean moving, boolean hurtRecently, boolean canStand,
                     int nearbyAllies, int nearbyProne, boolean onGround, boolean reloading, int tick) {}

    private boolean prone;
    private int proneSince;
    private int nextProneAt;
    private boolean standRequested;

    boolean prone() {
        return prone;
    }

    void sync(boolean actual) {
        if (prone != actual) {
            prone = actual;
            if (actual) proneSince = 0;
            standRequested = false;
        }
    }

    void requestStand() {
        standRequested = true;
    }

    boolean standRequested() {
        return standRequested;
    }

    static int proneQuota(int nearbyAllies) {
        return Math.max(1, (Math.max(0, nearbyAllies) + 2) / 4);
    }

    static EntityDimensions dimensions(boolean prone) {
        return prone ? EntityDimensions.scalable(PRONE_WIDTH, PRONE_HEIGHT).withEyeHeight(PRONE_EYE)
                : EntityDimensions.scalable(0.6F, 1.95F).withEyeHeight(1.95F * 0.85F);
    }

    boolean update(Situation situation) {
        if (!prone) {
            standRequested = false;
            if (situation.tick() < nextProneAt || !situation.onGround() || situation.hurtRecently()
                    || !situation.allowed() || !situation.hasContact() || situation.moving()
                    || situation.nearbyProne() >= proneQuota(situation.nearbyAllies())) return false;
            double minimumRange = situation.sniper() && !situation.lowCover() ? 14.0 : 9.0;
            if (situation.targetDistanceSqr() < minimumRange * minimumRange) return false;
            if (!situation.sniper() && !situation.lowCover()) return false;
            prone = true;
            proneSince = situation.tick();
            standRequested = false;
            return true;
        }

        boolean stillSuitable = situation.allowed() && situation.hasContact() && situation.onGround()
                && !situation.hurtRecently() && (situation.sniper() || situation.lowCover())
                && situation.targetDistanceSqr() >= 7.0 * 7.0;
        boolean moveWanted = situation.moving() && situation.tick() - proneSince >= 8;
        boolean timedOut = situation.tick() - proneSince >= RECOVER_CHECK_TICKS;
        boolean shouldStand = standRequested || !stillSuitable || moveWanted || timedOut;
        if (shouldStand && situation.canStand()) {
            prone = false;
            standRequested = false;
            nextProneAt = situation.tick() + STAND_COOLDOWN;
        }
        return prone;
    }
}

package dev.craftov;

import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

final class WarningShots<T> {
    private static final int RESET_TICKS = 40;
    private static final int ROUNDS_BEFORE_FULL_SHARE = 4;

    private final Map<T, Engagement> engagements = new HashMap<>();

    static boolean contactEnded(LivingEntity target, Level level) {
        return target.level() != level || !target.isAlive() || target.isSpectator()
                || target instanceof ServerPlayer player && Craftov.isDowned(player);
    }

    void forgetExpired(long tick, Predicate<? super T> ended) {
        engagements.entrySet().removeIf(entry -> entry.getValue().expired(tick) || ended.test(entry.getKey()));
    }

    boolean tracking(T target) {
        return engagements.containsKey(target);
    }

    void observe(T target, long tick) {
        var engagement = engagements.get(target);
        if (engagement != null && !engagement.expired(tick)) engagement.lastSeen = tick;
    }

    Engagement forShot(T target, long tick, DoubleSupplier initialCredit) {
        return forShot(target, tick, initialCredit, false);
    }

    Engagement forShot(T target, long tick, DoubleSupplier initialCredit, boolean immediateDirectShare) {
        var engagement = engagements.get(target);
        if (engagement == null || engagement.expired(tick)) {
            engagement = new Engagement(initialCredit.getAsDouble(), immediateDirectShare);
            engagements.put(target, engagement);
        }
        engagement.lastSeen = tick;
        return engagement;
    }

    void clear() {
        engagements.clear();
    }

    static final class Engagement {
        private double directCredit;
        private long lastSeen;
        private int rounds;

        private Engagement(double initialCredit, boolean immediateDirectShare) {
            directCredit = initialCredit;
            rounds = immediateDirectShare ? ROUNDS_BEFORE_FULL_SHARE : 0;
        }

        private boolean expired(long tick) {
            return tick - lastSeen >= RESET_TICKS;
        }

        double directShare(double normalShare) {
            return normalShare * ((double) rounds / ROUNDS_BEFORE_FULL_SHARE);
        }

        boolean wantsDirect(double share) {
            return share > 0 && directCredit + share >= 1;
        }

        void fired(double share, boolean direct) {
            spendCredit(share, direct);
            rounds = Math.min(rounds + 1, ROUNDS_BEFORE_FULL_SHARE);
        }

        void skipped(double share, boolean direct) {
            // Sentries budget blocked slots at full share. The opening only advances on fired rounds.
            if (rounds == ROUNDS_BEFORE_FULL_SHARE) spendCredit(share, direct);
        }

        private void spendCredit(double share, boolean direct) {
            directCredit = direct ? directCredit + share - 1 : Math.min(directCredit + share, 1);
        }
    }
}

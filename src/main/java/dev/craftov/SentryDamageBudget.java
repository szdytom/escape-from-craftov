package dev.craftov;

import com.tacz.guns.resource.pojo.data.gun.BulletData;
import net.minecraft.util.Mth;

final class SentryDamageBudget {
    private static final double DIRECT_SHARE_MULTIPLIER = 2.0 / 3.0;
    // At 20 TPS, the default bridge UZI fires 20 rounds with 3 ticks between shots
    // and 60 ticks from the last shot to the first shot of the next magazine.
    private static final double UZI_ROUNDS_PER_SECOND = 20.0 * 20 / (19 * 3 + 60);

    static double directShare(double distance, double uziDamage) {
        double baseDps = Mth.clampedLerp(18, 5, (distance - 12) / (70 - 12));
        return scaledDirectShare(baseDps, UZI_ROUNDS_PER_SECOND * uziDamage);
    }

    static double buildingDirectShare(CinderSentries.Tier tier, double distance, double damage,
                                      double ticksPerRound) {
        double baseDps = Mth.clampedLerp(tier.nearDps, tier.farDps, (distance - 8) / (tier.range - 8));
        return scaledDirectShare(baseDps, 20 * damage / ticksPerRound);
    }

    private static double scaledDirectShare(double baseDps, double allDirectDps) {
        // Apply the reduction after capping the original share at one.
        return allDirectDps > 0 ? Math.min(1, baseDps / allDirectDps) * DIRECT_SHARE_MULTIPLIER : 0;
    }

    static double damageAt(BulletData bullet, double distance) {
        var extra = bullet.getExtraDamage();
        if (extra == null || extra.getDamageAdjust() == null || extra.getDamageAdjust().isEmpty()) {
            return bullet.getDamageAmount();
        }
        for (var band : extra.getDamageAdjust()) {
            if (distance < band.getDistance()) return band.getDamage();
        }
        return 0;
    }

    private SentryDamageBudget() {}
}

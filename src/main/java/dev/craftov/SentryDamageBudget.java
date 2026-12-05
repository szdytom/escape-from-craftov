package dev.craftov;

import com.tacz.guns.resource.pojo.data.gun.BulletData;
import net.minecraft.util.Mth;

final class SentryDamageBudget {
    // At 20 TPS, the default bridge UZI fires 20 rounds with 3 ticks between shots
    // and 60 ticks from the last shot to the first shot of the next magazine.
    private static final double UZI_ROUNDS_PER_SECOND = 20.0 * 20 / (19 * 3 + 60);

    static double targetDps(double distance) {
        return Mth.clampedLerp(18, 5, (distance - 12) / (70 - 12));
    }

    static double directShare(double distance, double uziDamage) {
        return uziDamage > 0 ? Math.min(1, targetDps(distance) / (UZI_ROUNDS_PER_SECOND * uziDamage)) : 0;
    }

    static double buildingDirectShare(CinderSentries.Tier tier, double distance, double damage,
                                      double ticksPerRound) {
        if (damage <= 0) return 0;
        double targetDps = Mth.clampedLerp(tier.nearDps, tier.farDps, (distance - 8) / (tier.range - 8));
        return Math.min(1, targetDps * ticksPerRound / (20 * damage));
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

package dev.craftov;

import net.minecraft.util.RandomSource;

final class OrnamentCheck {
    public static void main(String[] args) {
        int[] tiers = new int[4];
        for (int roll = 0; roll < 100; roll++) tiers[Ornaments.tierForRoll(roll)]++;
        require(tiers[1] == 75 && tiers[2] == 20 && tiers[3] == 5, "Tier odds must be 75/20/5");
        require(Ornaments.Effect.values().length == 17, "All 17 ornament effects must be in the pool");
        require(Ornaments.Effect.DAMAGE.value(1) == 5 && Ornaments.Effect.DAMAGE.value(2) == 8
                        && Ornaments.Effect.DAMAGE.value(3) == 12, "Bullet Damage tiers must grant +5%, +8%, and +12%");
        require(Ornaments.Effect.HEADSHOT.value(1) == 6 && Ornaments.Effect.HEADSHOT.value(2) == 10
                        && Ornaments.Effect.HEADSHOT.value(3) == 14, "Headshot Damage tiers must grant +6%, +10%, and +14%");

        RandomSource random = RandomSource.create(712L);
        int extra = 0;
        for (int roll = 0; roll < 10_000; roll++) {
            int gain = Ornaments.roundedNutrition(3, 20, random);
            require(gain == 0 || gain == 1, "A 0.6 bonus must award at most one food point");
            extra += gain;
        }
        require(extra > 5_850 && extra < 6_150, "A 0.6 bonus must award one point approximately 60% of the time");
        require(Ornaments.roundedNutrition(10, 20, random) == 2, "Whole bonuses must always be awarded");

        require(RaidExperience.amount(RaidEncounters.Duty.REGULAR, RaidConfig.Threat.PATROL) == 1,
                "An ordinary patrol must drop one experience");
        require(RaidExperience.amount(RaidEncounters.Duty.REGULAR, RaidConfig.Threat.MARKSMAN) == 2,
                "A marksman must drop two experience");
        require(RaidExperience.amount(RaidEncounters.Duty.BOMBER, RaidConfig.Threat.PATROL) == 2,
                "A bomber must drop two experience");
        require(RaidExperience.amount(RaidEncounters.Duty.FURNACE_WARDEN, RaidConfig.Threat.WARDEN) == 5,
                "The Furnace Warden must drop five experience");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

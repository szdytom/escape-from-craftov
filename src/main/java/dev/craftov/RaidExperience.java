package dev.craftov;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;

public final class RaidExperience {
    static final int BOTTLE_POINTS = 5;
    private static final String RAID_ORB = "craftov_raid_experience";

    static int amount(RaidEncounters.Duty duty, RaidConfig.Threat threat) {
        return switch (duty) {
            case FURNACE_WARDEN -> 5;
            case SNOW_COMMANDER -> 10;
            case SNOW_LAB_HEAVY, SNOW_LAB_SUPPORT -> 5;
            case SNOW_LAB_CLOSE, SNOW_LAB_LEADER -> 4;
            case SNOW_BREACHER, SNOW_OBSERVER -> 4;
            case BELL_SENTRY, BRIDGE_GUARD, WARDEN_ESCORT, BOMBER, MERCENARY -> 2;
            case REGULAR, BRIDGE_SENTRY, CINDER_AMBUSH, SNOW_PATROL, SNOW_AMBUSH, SNOW_FACILITY, SNOW_INNER, SNOW_STAIR,
                    SNOW_FIREBALL, SNOW_LAB, SNOW_LAB_GUARD -> switch (threat) {
                case LOOKOUT, PATROL -> 1;
                case WARDEN, MARKSMAN -> 2;
            };
        };
    }

    static int withBonus(int amount, int chance, RandomSource random) {
        return chance > 0 && random.nextInt(100) < chance ? amount * 2 : amount;
    }

    static void drop(ServerLevel level, Vec3 position, int amount, ServerPlayer killer) {
        int chance = Ornaments.value(killer, Ornaments.Effect.EXPERIENCE);
        int value = withBonus(amount, chance, killer.getRandom());
        dropOrb(level, position.add(0, 0.25, 0), value);
    }

    static void dropOrb(ServerLevel level, Vec3 position, int value) {
        var orb = new ExperienceOrb(level, position.x, position.y, position.z, value);
        orb.getPersistentData().putBoolean(RAID_ORB, true);
        level.addFreshEntity(orb);
    }

    public static boolean isRaidOrb(ExperienceOrb orb) {
        return orb.getPersistentData().getBoolean(RAID_ORB);
    }

    private RaidExperience() {}
}

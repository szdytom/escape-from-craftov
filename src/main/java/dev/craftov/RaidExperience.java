package dev.craftov;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;

public final class RaidExperience {
    private static final String RAID_ORB = "craftov_raid_experience";

    static int amount(RaidEncounters.Duty duty, RaidConfig.Threat threat) {
        return switch (duty) {
            case FURNACE_WARDEN -> 5;
            case SNOW_COMMANDER -> 7;
            case SNOW_BREACHER, SNOW_OBSERVER -> 4;
            case BELL_SENTRY, BRIDGE_GUARD, WARDEN_ESCORT, BOMBER, MERCENARY -> 2;
            case REGULAR, BRIDGE_SENTRY, SNOW_PATROL, SNOW_FACILITY, SNOW_INNER -> switch (threat) {
                case LOOKOUT, PATROL -> 1;
                case WARDEN, MARKSMAN -> 2;
            };
        };
    }

    static void drop(ServerLevel level, Vec3 position, int amount) {
        var orb = new ExperienceOrb(level, position.x, position.y + 0.25, position.z, amount);
        orb.getPersistentData().putBoolean(RAID_ORB, true);
        level.addFreshEntity(orb);
    }

    public static boolean isRaidOrb(ExperienceOrb orb) {
        return orb.getPersistentData().getBoolean(RAID_ORB);
    }

    private RaidExperience() {}
}

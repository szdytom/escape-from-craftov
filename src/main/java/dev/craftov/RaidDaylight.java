package dev.craftov;

import net.minecraft.world.level.Level;

public final class RaidDaylight {
    private static final long TICKS_PER_DAY = 24_000;
    private static final long SUNSET = 12_000;

    private RaidDaylight() {}

    public static long serverTime(Level level, long worldTime) {
        if (!RaidDestination.isArena(level.dimension())) return worldTime;
        // Arena dimensions share the overworld clock. Use each 12,000 source ticks as a full arena day.
        return Math.floorDiv(worldTime, SUNSET) * TICKS_PER_DAY + Math.floorMod(worldTime, SUNSET);
    }

    public static long clientTime(Level level, long nextTime) {
        long timeOfDay = Math.floorMod(nextTime, TICKS_PER_DAY);
        if (!RaidDestination.isArena(level.dimension()) || timeOfDay < SUNSET) return nextTime;
        return nextTime + TICKS_PER_DAY - timeOfDay;
    }
}

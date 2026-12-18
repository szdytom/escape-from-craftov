package dev.craftovsuppression;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

public final class DirectionConfusionCheck {
    public static void main(String[] args) {
        testAngles();
        testDistinctSources();
        testRecovery();
        testDisplayedYaw();
        SpatialAudioFocusCheck.main(args);
    }

    private static void testAngles() {
        require(DirectionConfusion.angularGap(0.0f, 45.0f) == 45.0f, "Expected 45 degree gap");
        require(DirectionConfusion.angularGap(350.0f, 10.0f) == 20.0f, "Expected wrapped 20 degree gap");
        require(DirectionConfusion.angularGap(-170.0f, 170.0f) == 20.0f, "Expected wrapped 20 degree gap across 180");
        require(Math.abs(DirectionConfusion.angularGap(10.0f, 200.0f) - 170.0f) < 1.0e-4f,
                "Expected circular 170 degree gap");
    }

    private static void testDistinctSources() {
        UUID first = new UUID(0L, 1L);
        UUID second = new UUID(0L, 2L);
        var sources = new HashMap<UUID, Sample>();
        sources.put(first, new Sample(0.0f, 100L));
        sources.put(second, new Sample(45.0f, 100L));
        require(DirectionConfusion.hasConflict(sources, 100L, 45), "45 degree separation must conflict");
        require(!DirectionConfusion.hasConflict(sources, 100L, 46), "Angle below threshold must not conflict");

        sources.put(second, new Sample(-45.0f, 100L));
        require(DirectionConfusion.hasConflict(sources, 100L, 45), "Wrapped 45 degree separation must conflict");
        sources.put(second, new Sample(44.5f, 100L));
        require(!DirectionConfusion.hasConflict(sources, 100L, 45), "44.5 degrees must not conflict");

        // Updating one attacker (for example multishot arrows) never creates a second source.
        sources.clear();
        sources.put(first, new Sample(0.0f, 100L));
        sources.put(first, new Sample(180.0f, 100L));
        require(!DirectionConfusion.hasConflict(sources, 100L, 0), "One distinct attacker must never conflict");

        sources.put(first, new Sample(0.0f, 100L));
        sources.put(second, new Sample(10.0f, 100L));
        require(!DirectionConfusion.hasConflict(sources, 100L, 45), "Two close attackers must not conflict");
        sources.put(new UUID(0L, 3L), new Sample(60.0f, 100L));
        require(DirectionConfusion.hasConflict(sources, 100L, 45), "Any pair at or above threshold must conflict");
    }

    private static void testRecovery() {
        UUID first = new UUID(0L, 1L);
        UUID second = new UUID(0L, 2L);
        var sources = new HashMap<UUID, Sample>();
        sources.put(first, new Sample(0.0f, 100L));
        sources.put(second, new Sample(180.0f, 100L));
        require(DirectionConfusion.hasConflict(sources, 100L, 60, 45), "Fresh sources must conflict");
        require(DirectionConfusion.hasConflict(sources, 159L, 60, 45), "Sources remain active before memory expiry");
        require(!DirectionConfusion.hasConflict(sources, 160L, 60, 45), "Sources expire at the memory boundary");

        require(DirectionConfusion.isConfused(true, true, -1L, 100L, 60), "Active conflict must confuse");
        require(DirectionConfusion.isConfused(true, false, 100L, 159L, 60), "Confusion must last through recovery");
        require(!DirectionConfusion.isConfused(true, false, 100L, 160L, 60), "Confusion must end at recovery boundary");
        require(!DirectionConfusion.isConfused(false, true, 100L, 100L, 60), "Disabled confusion must never activate");
        require(!DirectionConfusion.isConfused(true, false, 100L, 100L, 0), "Zero recovery must clear immediately");
        require(!DirectionConfusion.isConfused(true, false, -1L, 100L, 60), "No conflict history must stay accurate");
    }

    private static void testDisplayedYaw() {
        for (long seed = 0L; seed < 24L; seed++) {
            var directions = new HashSet<Integer>();
            for (long time = 0L; time < 2_400L; time += 90L) {
                float trueYaw = (seed * 37.0f) % 360.0f;
                float shown = DirectionConfusion.displayedYaw(trueYaw, true, seed, time);
                require(Float.isFinite(shown), "Displayed yaw must be finite");
                require(DirectionConfusion.angularGap(shown, trueYaw) >= DirectionConfusion.MIN_DISPLAY_OFFSET - 1.0e-4f,
                        "Confused direction must not point at the true direction");
                directions.add(Math.round(shown * 10.0f));
                require(DirectionConfusion.displayedYaw(trueYaw, false, seed, time) == trueYaw,
                        "Accurate direction must be unchanged when not confused");
            }
            require(directions.size() > 1, "Confused direction must visibly jump over time");
        }
        float first = DirectionConfusion.displayedYaw(30.0f, true, 1L, 500L);
        require(first == DirectionConfusion.displayedYaw(30.0f, true, 1L, 500L),
                "Direction jump must be deterministic per seed and time");
        require(first != DirectionConfusion.displayedYaw(30.0f, true, 2L, 500L),
                "Different indicators must scatter independently");
    }

    private record Sample(float yaw, long lastTick) implements DirectionConfusion.Source {}

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

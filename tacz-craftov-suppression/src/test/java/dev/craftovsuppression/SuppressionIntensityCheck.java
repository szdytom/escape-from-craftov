package dev.craftovsuppression;

import dev.craftovsuppression.SuppressionClient.Intensity;

public final class SuppressionIntensityCheck {
    public static void main(String[] args) {
        for (int value = 0; value <= Suppression.DEFAULT_INTENSITY; value++) {
            var legacy = new Intensity(value / (float) Suppression.DEFAULT_INTENSITY, 1.0f);
            require(Intensity.fromGameRule(value).equals(legacy), "Legacy multipliers changed at " + value);
        }

        var previous = Intensity.fromGameRule(Suppression.DEFAULT_INTENSITY);
        for (int value = Suppression.DEFAULT_INTENSITY + 1; value <= Suppression.MAX_INTENSITY; value++) {
            var current = Intensity.fromGameRule(value);
            require(current.visualMultiplier() > previous.visualMultiplier(), "Visual strength must increase at " + value);
            require(current.recoveryMultiplier() > previous.recoveryMultiplier(), "Recovery time must increase at " + value);
            previous = current;
        }
        require(previous.equals(new Intensity(4.0f, 1.7f)), "Unexpected multipliers at the maximum setting");
        require(Intensity.fromGameRule(256).equals(previous), "Over-range values must be clamped");
        require(Intensity.fromGameRule(-1).equals(Intensity.fromGameRule(0)), "Under-range values must be clamped");
        DirectionConfusionCheck.main(args);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

package dev.craftovsuppression;

import net.neoforged.neoforge.common.ModConfigSpec;

final class SuppressionConfig {
    static final ModConfigSpec SERVER;
    static final ModConfigSpec.BooleanValue ENABLED;
    static final ModConfigSpec.DoubleValue RADIUS;

    static final ModConfigSpec CLIENT;
    static final ModConfigSpec.DoubleValue VIGNETTE;
    static final ModConfigSpec.DoubleValue BLUR;
    static final ModConfigSpec.DoubleValue CHROMATIC_ABERRATION;
    static final ModConfigSpec.IntValue RECOVERY_MILLIS;

    static {
        var server = new ModConfigSpec.Builder();
        ENABLED = server.comment("Enable TaCZ bullet near-miss detection and suppression from bullet hits and near misses.")
                .define("enabled", true);
        RADIUS = server.comment("Maximum distance from the player's eyes to a passing bullet, in blocks.")
                .defineInRange("radius", Suppression.DEFAULT_RADIUS, 0.25, 8.0);
        SERVER = server.build();

        var client = new ModConfigSpec.Builder();
        VIGNETTE = client.comment("Maximum edge darkening. Set to 0 to disable.")
                .defineInRange("vignette", 0.46, 0.0, 1.0);
        BLUR = client.comment("Maximum edge blur radius in pixels at 1080p. Set to 0 to disable.")
                .defineInRange("blur", 4.0, 0.0, 12.0);
        CHROMATIC_ABERRATION = client.comment("Maximum color separation in pixels at 1080p. Set to 0 to disable.")
                .defineInRange("chromatic_aberration", 2.5, 0.0, 12.0);
        RECOVERY_MILLIS = client.comment("Time in milliseconds for maximum suppression to fade.")
                .defineInRange("recovery_millis", 950, 100, 3000);
        CLIENT = client.build();
    }

    private SuppressionConfig() {}
}

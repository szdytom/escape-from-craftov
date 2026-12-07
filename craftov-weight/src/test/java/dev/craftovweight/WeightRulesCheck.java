package dev.craftovweight;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;

final class WeightRulesCheck {
    public static void main(String[] args) throws IOException {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();

        var config = defaultConfig();
        var rules = decode(config);
        if (rules.items().grams(ResourceLocation.fromNamespaceAndPath("craftov", "fireball")) != 105) {
            throw new AssertionError("Each fireball must weigh 105 grams");
        }
        requireThresholds(rules.thresholds(1, 0), 20_000, 35_000, 50_000);
        requireThresholds(rules.thresholds(1, 5_000), 22_000, 38_500, 55_000);
        var trained = rules.thresholds(1, 12_500);
        requireThresholds(trained, 25_000, 43_750, 62_500);
        requireThresholds(rules.thresholds(1, 25_000), 30_000, 52_500, 75_000);
        requireThresholds(rules.thresholds(1, 45_000), 38_000, 66_500, 95_000);
        requireThresholds(rules.thresholds(1.5, 12_500), 37_500, 65_625, 93_750);
        requireThresholds(rules.thresholds(2 * 1.12, 12_500), 56_000, 98_000, 140_000);

        requireStage(trained, 24_999, WeightRules.Stage.NORMAL);
        requireStage(trained, 25_000, WeightRules.Stage.BURDENED);
        requireStage(trained, 43_749, WeightRules.Stage.BURDENED);
        requireStage(trained, 43_750, WeightRules.Stage.OVERLOADED);
        requireStage(trained, 62_499, WeightRules.Stage.OVERLOADED);
        requireStage(trained, 62_500, WeightRules.Stage.IMMOBILE);

        config.getAsJsonObject("burdened").addProperty("at_grams", 10_000);
        config.getAsJsonObject("overloaded").addProperty("at_grams", 30_000);
        config.addProperty("immobile_at_grams", 50_001);
        requireThresholds(decode(config).thresholds(1, 0), 20_004, 35_007, 50_010);
        requireThresholds(decode(config).thresholds(1, 5_000), 22_004, 38_507, 55_010);

        config.addProperty("immobile_at_grams", 1);
        requireThresholds(decode(config).thresholds(0.05, 0), 4, 7, 10);
        config.addProperty("immobile_at_grams", Integer.MAX_VALUE);
        requireThresholds(decode(config).thresholds(16, Integer.MAX_VALUE),
                27_487_790_684L, 48_103_633_697L, 68_719_476_710L);
        config.addProperty("immobile_at_grams", 0);
        if (WeightRules.CODEC.parse(JsonOps.INSTANCE, config).error().isEmpty()) {
            throw new AssertionError("The third base threshold must be positive");
        }
        System.out.println("Validated the 4:7:10 weight thresholds, training, multipliers, and legacy rules.");
    }

    private static JsonObject defaultConfig() throws IOException {
        try (var stream = WeightRulesCheck.class.getResourceAsStream("/data/craftov_weight/weight_rules.json")) {
            if (stream == null) throw new IOException("Missing default weight rules");
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static WeightRules decode(JsonObject config) {
        return WeightRules.CODEC.parse(JsonOps.INSTANCE, config).getOrThrow();
    }

    private static void requireThresholds(WeightRules.Thresholds actual, long burdened, long overloaded, long immobile) {
        if (actual.burdened() != burdened || actual.overloaded() != overloaded || actual.immobile() != immobile) {
            throw new AssertionError("Expected %d, %d, %d grams but got %d, %d, %d".formatted(
                    burdened, overloaded, immobile, actual.burdened(), actual.overloaded(), actual.immobile()));
        }
    }

    private static void requireStage(WeightRules.Thresholds thresholds, long grams, WeightRules.Stage expected) {
        if (thresholds.stage(grams) != expected) {
            throw new AssertionError("Expected %s at %d grams but got %s".formatted(expected, grams, thresholds.stage(grams)));
        }
    }
}

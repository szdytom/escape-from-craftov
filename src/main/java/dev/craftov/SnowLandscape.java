package dev.craftov;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static dev.craftov.RaidLayout.Point;
import static dev.craftov.RaidLayout.Rect;
import static dev.craftov.SnowLayout.*;

final class SnowLandscape {
    private static final int FOREST_GRID = 7;
    private static final int RESEARCH_TREE_SPACING = 20;
    private static final int LAKE_SPIKES = 60;

    private final SnowLayout layout;
    private final Random forestRandom;
    private final Noise broad;
    private final Noise hills;
    private final Noise detail;
    private final Noise woodland;
    private final Noise woodlandEdge;
    private final Noise species;
    private final byte[] ridge = new byte[EDGE * EDGE];

    SnowLandscape(SnowLayout layout, List<Feature> landIce) {
        this.layout = layout;
        var terrainRandom = new Random(layout.seed ^ 0x3942bd3197aa5c87L);
        broad = new Noise(145, terrainRandom);
        hills = new Noise(83, terrainRandom);
        detail = new Noise(31, terrainRandom);
        forestRandom = new Random(layout.seed ^ 0x4fd15630952c3b27L);
        woodland = new Noise(65, forestRandom);
        woodlandEdge = new Noise(23, forestRandom);
        species = new Noise(112, forestRandom);
        addRidges(terrainRandom, landIce);
    }

    double relief(int x, int z) {
        return 4.5 * broad.at(x, z) + 4.5 * hills.at(x, z) + 1.5 * detail.at(x, z);
    }

    int ridgeHeight(int x, int z) { return ridge[z * EDGE + x]; }

    private void addRidges(Random random, List<Feature> ice) {
        var centers = new ArrayList<Point>();
        int[] remaining = {6, 3, 1};
        for (int attempt = 0; attempt < 2400 && centers.size() < 10; attempt++) {
            var center = new Point(random.nextInt(45, EDGE - 45), random.nextInt(45, EDGE - 45));
            int region = layout.region(center.x(), center.z());
            if (remaining[region] == 0 || centers.stream().anyMatch(p -> p.distanceSquared(center) < 55 * 55)
                    || layout.traps.stream().anyMatch(p -> p.distanceSquared(center) < 24 * 24)
                    || ice.stream().anyMatch(f -> f.center().distanceSquared(center) < 22 * 22)) continue;
            var crest = new Ridge(center, random.nextInt(10, 19), random.nextInt(3, 6), random.nextInt(3, 6),
                    random.nextDouble(Math.PI));
            if (!ridgeFits(crest, region)) continue;
            int radius = crest.length;
            for (int z = center.z() - radius; z <= center.z() + radius; z++) {
                for (int x = center.x() - radius; x <= center.x() + radius; x++) {
                    double profile = crest.profile(x, z, 0);
                    ridge[z * EDGE + x] = (byte) Math.round(crest.height * Math.max(0, 1 - profile));
                }
            }
            centers.add(center);
            remaining[region]--;
        }
    }

    private boolean ridgeFits(Ridge crest, int region) {
        int margin = 10;
        int radius = crest.length + margin;
        for (int z = crest.center.z() - radius; z <= crest.center.z() + radius; z++) {
            for (int x = crest.center.x() - radius; x <= crest.center.x() + radius; x++) {
                if (crest.profile(x, z, margin) > 1) continue;
                if (layout.region(x, z) != region || layout.road(x, z) || layout.pad(x, z) || layout.apron(x, z) != 0
                        || layout.wall(x, z) != 0 || layout.lake(x, z) || layout.waterfront(x, z) != 0
                        || layout.terrainPeak(x, z)) return false;
            }
        }
        return true;
    }

    private static final class Ridge {
        private final Point center;
        private final int length;
        private final int width;
        private final int height;
        private final double cosine;
        private final double sine;

        Ridge(Point center, int length, int width, int height, double angle) {
            this.center = center;
            this.length = length;
            this.width = width;
            this.height = height;
            cosine = Math.cos(angle);
            sine = Math.sin(angle);
        }

        double profile(int x, int z, int margin) {
            int dx = x - center.x(), dz = z - center.z();
            double along = (cosine * dx + sine * dz) / (length + margin);
            double across = (-sine * dx + cosine * dz) / (width + margin);
            return along * along + across * across;
        }
    }

    void addTrees(List<Feature> features) {
        var trees = new ArrayList<Feature>();
        // Seeded jitter gives each woodland a dense interior and a broken edge.
        for (int z = 8; z < EDGE - FOREST_GRID - 8; z += FOREST_GRID) {
            for (int x = 8; x < EDGE - FOREST_GRID - 8; x += FOREST_GRID) {
                var point = new Point(x + forestRandom.nextInt(FOREST_GRID), z + forestRandom.nextInt(FOREST_GRID));
                int region = layout.region(point.x(), point.z());
                double canopy = woodland.at(point.x(), point.z()) + 0.3 * woodlandEdge.at(point.x(), point.z());
                double chance = 0.02;
                if (region == 2) chance = 0.035;
                else if (canopy > 0.08) chance = region == 0 ? 0.22 : 0.19;
                if (forestRandom.nextDouble() >= chance || !treeFits(point, features)) continue;
                int spacing = region == 2 ? RESEARCH_TREE_SPACING : 5;
                if (trees.stream().anyMatch(tree -> tree.center().distanceSquared(point) < spacing * spacing)) continue;
                trees.add(tree(point, region));
            }
        }
        features.addAll(trees);
    }

    private boolean treeFits(Point point, List<Feature> landIce) {
        if (!layout.clear(point, 4)) return false;
        for (int z = point.z() - 2; z <= point.z() + 2; z++) {
            for (int x = point.x() - 2; x <= point.x() + 2; x++) {
                if (ridgeHeight(x, z) != 0 || layout.waterfront(x, z) != 0) return false;
            }
        }
        return landIce.stream().noneMatch(f -> f.center().distanceSquared(point) < 7 * 7)
                && layout.traps.stream().noneMatch(trap -> trap.distanceSquared(point) < 7 * 7);
    }

    private Feature tree(Point point, int region) {
        double preference = species.at(point.x(), point.z());
        double spruceChance = (region == 0 ? 0.65 : 0.50) + 0.38 * preference;
        double choice = forestRandom.nextDouble();
        if (choice < spruceChance) return new Feature(point, forestRandom.nextInt(6, 12), 3, FeatureKind.SPRUCE);
        if (region != 2 && choice < spruceChance + 0.05) {
            return new Feature(point, forestRandom.nextInt(10, 14), 2, FeatureKind.TALL_BIRCH);
        }
        return new Feature(point, forestRandom.nextInt(5, 8), 2, FeatureKind.BIRCH);
    }

    void addLakeIce(List<Feature> features) {
        var random = new Random(layout.seed ^ 0x2a06ae05b94e6dd9L);
        var center = new Point(layout.lakeCenter().x() - 12, layout.lakeCenter().z() + 6);
        var track = layout.iceTrack;
        var trackTiles = track.tiles().stream().map(tile -> tile.bounds(track.corner())).toList();
        var spikes = new ArrayList<Feature>();
        for (int attempt = 0; attempt < 4000 && spikes.size() < LAKE_SPIKES; attempt++) {
            int dx = random.nextInt(-47, 48);
            int dz = random.nextInt(-36, 37);
            double ellipse = dx * dx / (47.0 * 47) + dz * dz / (36.0 * 36);
            if (ellipse > 1.0 || random.nextDouble() < ellipse * 0.45) continue;
            var point = new Point(center.x() + dx, center.z() + dz);
            boolean tall = spikes.size() % 9 == 0;
            int radius = tall ? random.nextInt(2, 4) : random.nextInt(1, 4);
            var buffer = Rect.between(point, point).expand(radius + 1);
            if (trackTiles.stream().anyMatch(buffer::overlaps)) continue;
            if (!lakeIceFits(point, radius)) continue;
            if (spikes.stream().anyMatch(f -> {
                int spacing = f.radius() + radius + 3;
                return f.center().distanceSquared(point) < spacing * spacing;
            })) continue;
            int height = tall ? random.nextInt(12, 19) : random.nextInt(3, 9);
            spikes.add(new Feature(point, height, radius, FeatureKind.LAKE_ICE));
        }
        features.addAll(spikes);
    }

    private boolean lakeIceFits(Point point, int radius) {
        int margin = radius + 7;
        for (int z = point.z() - margin; z <= point.z() + margin; z++) {
            for (int x = point.x() - margin; x <= point.x() + margin; x++) {
                if (!layout.lake(x, z) || layout.waterfront(x, z) != 0 || layout.lakeOpening(x, z)
                        || layout.wall(x, z) != 0) return false;
            }
        }
        return true;
    }

    private static final class Noise {
        private final int scale;
        private final double[][] field;

        Noise(int scale, Random random) {
            this.scale = scale;
            int size = EDGE / scale + 2;
            field = new double[size][size];
            for (var row : field) {
                for (int i = 0; i < row.length; i++) row[i] = random.nextDouble(-1, 1);
            }
        }

        double at(int x, int z) {
            int ix = x / scale, iz = z / scale;
            double tx = smooth(x % scale / (double) scale), tz = smooth(z % scale / (double) scale);
            return mix(mix(field[iz][ix], field[iz][ix + 1], tx),
                    mix(field[iz + 1][ix], field[iz + 1][ix + 1], tx), tz);
        }

        private static double smooth(double t) { return t * t * (3 - 2 * t); }
        private static double mix(double a, double b, double t) { return a + (b - a) * t; }
    }
}

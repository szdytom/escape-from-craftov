package dev.craftov;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.resources.ResourceLocation;

import static dev.craftov.RaidLayout.*;

final class RaidCover {
    static final int ROAD_BUFFER = 4;
    private static final int GRID = 9;
    private static final int EDGE_BUFFER = 12;
    private static final int ROUTE_BAND = 38;
    private static final int MIN_CLEARANCE = 11;
    private static final int MAX_GAP = 48;
    private static final Facing[] FACINGS = Facing.values();

    record Model(ResourceLocation id, Footprint size, boolean natural) {}
    record Placement(Model model, Rect bounds, Facing facing, int y) {}
    private record Candidate(Point center, int district, boolean roadside, double variation, Placement placement) {}

    static List<Placement> plan(RaidDestination destination, Layout layout, long seed, List<Model> models) {
        if (models.isEmpty()) return List.of();
        return new RaidCover(destination, layout, seed, models).plan();
    }

    private final RaidDestination destination;
    private final Layout layout;
    private final int edge;
    private final boolean[] reserved;
    private final Distance roads;
    private final Distance hazard;
    private final Distance clearance;
    private final Random random;
    private final List<Model> natural;
    private final List<Model> fixtures;
    private final Map<Model, List<Point>> used = new HashMap<>();
    private final List<Placement> places = new ArrayList<>();

    private RaidCover(RaidDestination destination, Layout layout, long seed, List<Model> models) {
        this.destination = destination;
        this.layout = layout;
        edge = destination.edge;
        reserved = new boolean[edge * edge];
        roads = new Distance(edge);
        hazard = new Distance(edge);
        clearance = new Distance(edge);
        random = new Random(seed ^ 0x24869e07e862ca9bL);
        natural = models.stream().filter(Model::natural).toList();
        fixtures = models.stream().filter(model -> !model.natural()).toList();
    }

    private List<Placement> plan() {
        markTerrain();
        var bands = candidates();
        int[] quotas = switch (destination) {
            case YARD -> new int[] {50, 70, 50};
            case CINDER -> new int[] {55, 35, 60};
            case SNOW -> new int[] {95, 120, 80};
        };
        for (int district = 0; district < quotas.length; district++) {
            final int area = district;
            var available = new ArrayList<>(bands.stream().filter(candidate -> candidate.district == area).toList());
            int quota = quotas[district];
            int near = fill(available, quota * 2 / 3, true);
            int far = fill(available, quota - near, false);
            fill(available, quota - near - far, true);
        }
        return List.copyOf(places);
    }

    private void markTerrain() {
        var snow = layout.snow();
        var terrain = layout.terrain();
        for (int z = 0; z < edge; z++) {
            for (int x = 0; x < edge; x++) {
                int i = index(x, z);
                if (snow != null) {
                    if (snow.road(x, z)) roads.values[i] = 0;
                    if (snow.lake(x, z)) hazard.values[i] = 0;
                    reserved[i] = snow.pad(x, z) || snow.apron(x, z) != 0 || snow.wall(x, z) != 0
                            || snow.peak(x, z) || snow.ridgeHeight(x, z) != 0 || snow.waterfront(x, z) != 0
                            || Math.abs(snow.railDistance(x, z)) <= 4;
                } else {
                    if (terrain.road(x, z)) roads.values[i] = 0;
                    if (terrain.ground(x, z) <= RaidTerrain.WATER || terrain.lava(x, z)) hazard.values[i] = 0;
                    reserved[i] = terrain.yard(x, z) || terrain.bridge(x, z);
                    if (destination == RaidDestination.YARD && Math.abs(z - layout.passZ()) <= 16
                            && Math.abs(x - terrain.ridge(z)) <= 20) reserved[i] = true;
                }
            }
        }
        if (snow == null) {
            for (var site : layout.buildings()) {
                int buffer = site.role() == Role.START || site.role() == Role.EXIT ? 16 : 7;
                protectSite(site.bounds(), buffer);
            }
            for (var parcel : layout.parcels()) protectSite(parcel.bounds(), 5);
            if (layout.traderCamp() != null) protectSite(layout.traderCamp().bounds(), 10);
            for (var bridge : layout.crossings()) protect(Rect.between(bridge.west(), bridge.east()).expand(16));
            for (var tree : terrain.trees()) protectFeature(new Point(tree.x(), tree.z()), 4);
        } else {
            protectSite(snow.labBounds, 8);
            protectSite(snow.deployment.bounds(), 16);
            for (var exit : snow.extractions) protectSite(exit.bounds(), 16);
            for (var module : snow.service) protectSite(module.bounds(), 7);
            for (var module : snow.outposts) protectSite(module.bounds(), 7);
            for (var station : snow.stations) protectSite(station.headhouse().bounds(), 16);
            for (var detail : snow.features) {
                if (detail.kind() != SnowLayout.FeatureKind.LAKE_ICE) protectFeature(detail.center(), 4);
            }
            for (var trap : snow.traps) protect(Rect.between(trap, trap).expand(7));
            for (var work : snow.works) protect(Rect.between(work.center(), work.center()).expand(5));
        }
        for (int z = 1; z < edge - 1; z++) {
            for (int x = 1; x < edge - 1; x++) {
                int i = index(x, z);
                if (roads.values[i] == 0 || hazard.values[i] == 0) continue;
                int y = layout.walkingFloor(x, z);
                if (layout.walkingFloor(x - 1, z) >= y + 2 || layout.walkingFloor(x + 1, z) >= y + 2
                        || layout.walkingFloor(x, z - 1) >= y + 2 || layout.walkingFloor(x, z + 1) >= y + 2) {
                    clearance.values[i] = 0;
                }
            }
        }
        roads.measure();
        hazard.measure();
        clearance.measure();
    }

    private void protectSite(Rect bounds, int buffer) {
        protect(bounds.expand(buffer));
        clearance.mark(bounds);
    }

    private void protectFeature(Point center, int buffer) {
        protect(Rect.between(center, center).expand(buffer));
        clearance.values[index(center.x(), center.z())] = 0;
    }

    private void protect(Rect bounds) {
        for (int z = Math.max(0, bounds.minZ()); z < Math.min(edge, bounds.maxZ()); z++) {
            Arrays.fill(reserved, index(Math.max(0, bounds.minX()), z), index(Math.min(edge, bounds.maxX()), z), true);
        }
    }

    private List<Candidate> candidates() {
        var candidates = new ArrayList<Candidate>();
        // Separate from terrain and route noise. A wide grid creates patches with quieter gaps between them.
        var variation = new double[edge / 64 + 2][edge / 64 + 2];
        for (var row : variation) Arrays.setAll(row, unused -> random.nextDouble());
        for (int z = EDGE_BUFFER; z < edge - EDGE_BUFFER - GRID; z += GRID) {
            for (int x = EDGE_BUFFER; x < edge - EDGE_BUFFER - GRID; x += GRID) {
                int cx = x + random.nextInt(GRID);
                int cz = z + random.nextInt(GRID);
                int i = index(cx, cz);
                if (roads.values[i] > 108 || clearance.values[i] < MIN_CLEARANCE || !available(cx, cz)) continue;
                int district = district(cx, cz);
                boolean roadside = roads.values[i] <= ROUTE_BAND;
                double fixtureChance = switch (destination) {
                    case YARD -> district == 0 ? 0.28 : 0.72;
                    case CINDER -> district == 2 ? 0.52 : 0.26;
                    case SNOW -> district == 0 ? 0.14 : district == 1 ? 0.46 : 0.70;
                };
                boolean built = random.nextDouble() < fixtureChance * (roadside ? 1.0 : 0.55);
                var placement = tryModels(built ? fixtures : natural, cx, cz);
                if (placement == null) placement = tryModels(built ? natural : fixtures, cx, cz);
                if (placement != null) {
                    double score = sample(variation, cx, cz) * 14 + random.nextDouble();
                    candidates.add(new Candidate(new Point(cx, cz), district, roadside, score, placement));
                }
            }
        }
        return candidates;
    }

    private int district(int x, int z) {
        return switch (destination) {
            case YARD -> x < FREIGHT_START ? 0 : x < BONDED_START ? 1 : 2;
            case CINDER -> x < layout.terrain().river(z) ? 0 : x < layout.terrain().ridge(z) ? 1 : 2;
            case SNOW -> layout.snow().region(x, z);
        };
    }

    private Placement tryModels(List<Model> models, int x, int z) {
        if (models.isEmpty()) return null;
        int first = random.nextInt(models.size());
        int turn = random.nextInt(FACINGS.length);
        for (int n = 0; n < models.size(); n++) {
            var model = models.get((first + n) % models.size());
            for (int facing = 0; facing < FACINGS.length; facing++) {
                var rotation = FACINGS[(turn + facing) % FACINGS.length];
                boolean sideways = rotation.dx != 0;
                int width = sideways ? model.size.depth() : model.size.width();
                int depth = sideways ? model.size.width() : model.size.depth();
                var bounds = new Rect(x - width / 2, z - depth / 2, x - width / 2 + width, z - depth / 2 + depth);
                int y = floor(bounds);
                if (y >= 0) return new Placement(model, bounds, rotation, y);
            }
        }
        return null;
    }

    private int floor(Rect bounds) {
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int z = bounds.minZ(); z < bounds.maxZ(); z++) {
            for (int x = bounds.minX(); x < bounds.maxX(); x++) {
                if (!available(x, z)) return -1;
                int y = layout.walkingFloor(x, z);
                highest = Math.max(highest, y);
                lowest = Math.min(lowest, y);
                if (highest - lowest > 1) return -1;
            }
        }
        return highest;
    }

    private boolean available(int x, int z) {
        int i = index(x, z);
        return !reserved[i] && roads.values[i] > ROAD_BUFFER
                && hazard.values[i] > (destination == RaidDestination.CINDER ? 7 : 5);
    }

    private int fill(List<Candidate> candidates, int quota, boolean roadside) {
        int count = 0;
        while (count < quota) {
            int best = -1;
            double score = 0;
            for (int i = 0; i < candidates.size(); i++) {
                var candidate = candidates.get(i);
                int distance = clearance.values[index(candidate.center.x(), candidate.center.z())];
                if (candidate.roadside != roadside || distance < MIN_CLEARANCE) continue;
                double value = Math.min(distance, MAX_GAP) + candidate.variation;
                if (value <= score || used.getOrDefault(candidate.placement.model, List.of()).stream()
                        .anyMatch(point -> point.distanceSquared(candidate.center) < 27 * 27)) continue;
                best = i;
                score = value;
            }
            if (best < 0) break;
            var chosen = candidates.remove(best);
            places.add(chosen.placement);
            used.computeIfAbsent(chosen.placement.model, unused -> new ArrayList<>()).add(chosen.center);
            clearance.add(chosen.placement.bounds);
            count++;
        }
        return count;
    }

    private static double sample(double[][] noise, int x, int z) {
        int gridX = x / 64;
        int gridZ = z / 64;
        double dx = x % 64 / 64.0;
        double dz = z % 64 / 64.0;
        double near = noise[gridZ][gridX] * (1 - dx) + noise[gridZ][gridX + 1] * dx;
        double far = noise[gridZ + 1][gridX] * (1 - dx) + noise[gridZ + 1][gridX + 1] * dx;
        return near * (1 - dz) + far * dz;
    }

    private int index(int x, int z) { return z * edge + x; }

    // Chebyshev distance lets the same field protect diagonals at the edge of a road and rank open ground.
    private static final class Distance {
        private final int edge;
        private final int[] values;

        Distance(int edge) {
            this.edge = edge;
            values = new int[edge * edge];
            Arrays.fill(values, edge);
        }

        void mark(Rect bounds) {
            for (int z = Math.max(0, bounds.minZ()); z < Math.min(edge, bounds.maxZ()); z++) {
                Arrays.fill(values, z * edge + Math.max(0, bounds.minX()), z * edge + Math.min(edge, bounds.maxX()), 0);
            }
        }

        void add(Rect bounds) {
            var near = bounds.expand(MAX_GAP);
            for (int z = Math.max(0, near.minZ()); z < Math.min(edge, near.maxZ()); z++) {
                int dz = Math.max(bounds.minZ() - z, z - bounds.maxZ() + 1);
                for (int x = Math.max(0, near.minX()); x < Math.min(edge, near.maxX()); x++) {
                    int dx = Math.max(bounds.minX() - x, x - bounds.maxX() + 1);
                    int i = z * edge + x;
                    values[i] = Math.min(values[i], Math.max(0, Math.max(dx, dz)));
                }
            }
        }

        void measure() {
            sweep(0, edge, 1);
            sweep(edge - 1, -1, -1);
        }

        private void sweep(int first, int end, int step) {
            for (int z = first; z != end; z += step) {
                int row = z * edge;
                for (int x = first; x != end; x += step) {
                    int i = row + x;
                    int value = values[i];
                    if (value == 0) continue;
                    if (x != first) value = Math.min(value, values[i - step] + 1);
                    if (z != first) {
                        int previous = i - step * edge;
                        value = Math.min(value, values[previous] + 1);
                        if (x > 0) value = Math.min(value, values[previous - 1] + 1);
                        if (x + 1 < edge) value = Math.min(value, values[previous + 1] + 1);
                    }
                    values[i] = value;
                }
            }
        }
    }
}

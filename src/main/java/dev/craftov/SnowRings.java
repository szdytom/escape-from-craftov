package dev.craftov;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.function.Supplier;

import static dev.craftov.RaidLayout.*;
import static dev.craftov.SnowLayout.EDGE;

final class SnowRings {
    private static final int[] PERTURBATIONS = {-7, 0, 7};
    private static final List<Plan> PLANS = loadPlans();
    private static final List<Facing> GATE_SIDES = List.of(Facing.WEST, Facing.NORTH, Facing.EAST, Facing.SOUTH);
    private static final int WALL = 1;
    static final int PIER = 2;
    static final int PORTAL = 3;
    static final int JAMB = 4;

    // The approved outlines are control polygons. Corner cuts can extend or retract
    // along the adjacent straights without changing their angles.
    private record Plan(long seed, int[][] outer, int[][] inner, int[][] gates, Map<String, int[]> sites) {}

    record Gate(Point center, Facing outward, int ring, int width) {
        Point approach(boolean outside) { return center.step(outside ? outward : outward.opposite(), 24); }

        private int lateral(int x, int z) {
            return outward.dx == 0 ? Math.abs(x - center.x()) : Math.abs(z - center.z());
        }

        boolean near(int x, int z, int distance) {
            int normal = outward.dx == 0 ? Math.abs(z - center.z()) : Math.abs(x - center.x());
            return normal <= distance && lateral(x, z) <= width / 2 + distance;
        }
    }

    final List<Point> outer;
    final List<Point> inner;
    final List<Gate> gates;
    private final Plan plan;
    private final int dx;
    private final int dz;
    private final byte[] regions = new byte[EDGE * EDGE];
    private final byte[] walls = new byte[EDGE * EDGE];
    private final byte[] wallRings = new byte[EDGE * EDGE];

    private static List<Plan> loadPlans() {
        var source = Objects.requireNonNull(SnowRings.class.getResourceAsStream("/assets/craftov/layouts/frostfield-rings.json"));
        try (var reader = new InputStreamReader(source, StandardCharsets.UTF_8)) {
            return List.of(new Gson().fromJson(reader, Plan[].class));
        } catch (java.io.IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
    }

    static List<Supplier<SnowRings>> candidates(long seed) {
        var random = new Random(seed ^ 0xca71db98e5L);
        var exact = PLANS.stream().filter(plan -> plan.seed == seed).findFirst();
        var candidates = new ArrayList<Supplier<SnowRings>>();
        // Fall back to the approved geometry if a translation crowds a site against the edge.
        var shapes = new ArrayList<>(PLANS);
        Collections.shuffle(shapes, random);
        if (exact.isPresent()) {
            var plan = exact.get();
            shapes.remove(plan);
            shapes.addFirst(plan);
        }
        for (var plan : shapes) {
            int x = exact.isPresent() ? 0 : PERTURBATIONS[random.nextInt(PERTURBATIONS.length)];
            int z = exact.isPresent() ? 0 : PERTURBATIONS[random.nextInt(PERTURBATIONS.length)];
            if (exact.isEmpty()) {
                long variation = random.nextLong();
                candidates.add(() -> new SnowRings(plan, x, z, new Random(variation)));
            }
            candidates.add(() -> new SnowRings(plan, 0, 0, null));
        }
        return candidates;
    }

    private SnowRings(Plan plan, int dx, int dz, Random variation) {
        this.plan = plan;
        this.dx = dx;
        this.dz = dz;
        outer = polygon(plan.outer, variation);
        inner = polygon(plan.inner, variation);
        var openings = new ArrayList<Gate>();
        for (int index = 0; index < plan.gates.length; index++) {
            var side = GATE_SIDES.get(index % GATE_SIDES.size());
            int ring = index / 4 + 1;
            int width = side == Facing.WEST || side == Facing.EAST ? 13 : 9;
            var center = point(plan.gates[index]);
            if (variation != null) {
                var contour = ring == 1 ? outer : inner;
                var shifted = center.step(side.dx == 0 ? Facing.EAST : Facing.SOUTH,
                        PERTURBATIONS[variation.nextInt(PERTURBATIONS.length)]);
                if (fitsGate(contour, shifted, side, width)) center = shifted;
            }
            if (!fitsGate(ring == 1 ? outer : inner, center, side, width)) {
                throw new UnusableLayout("No straight Frostfield gate segment at " + center);
            }
            openings.add(new Gate(center, side, ring, width));
        }
        gates = List.copyOf(openings);
        fillRegion(outer, (byte) 1);
        fillRegion(inner, (byte) 2);
        outline(outer, 1);
        outline(inner, 2);
    }

    private List<Point> polygon(int[][] control, Random variation) {
        var points = Arrays.stream(control).map(this::point).toList();
        if (variation == null) return points;
        var result = new ArrayList<>(points);
        for (int i = 0; i < points.size(); i++) {
            int next = (i + 1) % points.size();
            var a = points.get(i);
            var b = points.get(next);
            int x = b.x() - a.x();
            int z = b.z() - a.z();
            if (x == 0 || z == 0) continue;
            var before = points.get((i + points.size() - 1) % points.size());
            var after = points.get((i + 2) % points.size());
            if (a.distanceSquared(before) < 28 * 28 || b.distanceSquared(after) < 28 * 28) continue;
            boolean firstHorizontal = before.z() == a.z() && after.x() == b.x();
            boolean firstVertical = before.x() == a.x() && after.z() == b.z();
            if (!firstHorizontal && !firstVertical) continue;
            int units = variation.nextInt(-3, 4);
            int length = Math.min(Math.abs(x), Math.abs(z));
            int stepX = units * (x / length);
            int stepZ = units * (z / length);
            result.set(i, firstHorizontal ? new Point(a.x() - stepX, a.z()) : new Point(a.x(), a.z() - stepZ));
            result.set(next, firstHorizontal ? new Point(b.x(), b.z() + stepZ) : new Point(b.x() + stepX, b.z()));
        }
        return List.copyOf(result);
    }

    private static boolean fitsGate(List<Point> contour, Point center, Facing outward, int width) {
        int margin = width / 2 + 5;
        for (int i = 0; i < contour.size(); i++) {
            var a = contour.get(i);
            var b = contour.get((i + 1) % contour.size());
            if (outward.dx == 0 && a.z() == center.z() && b.z() == center.z()
                    && overlapsSegment(center.x(), margin, a.x(), b.x())) return true;
            if (outward.dz == 0 && a.x() == center.x() && b.x() == center.x()
                    && overlapsSegment(center.z(), margin, a.z(), b.z())) return true;
        }
        return false;
    }

    private static boolean overlapsSegment(int center, int margin, int first, int last) {
        return center - margin >= Math.min(first, last) && center + margin <= Math.max(first, last);
    }

    Point site(String code) { return point(plan.sites.get(code)); }

    Facing frontage(String code) {
        var site = plan.sites.get(code);
        int x = site[2] - site[0];
        int z = site[3] - site[1];
        return Math.abs(x) > Math.abs(z) ? x < 0 ? Facing.WEST : Facing.EAST
                : z < 0 ? Facing.NORTH : Facing.SOUTH;
    }

    private Point point(int[] xy) { return new Point(xy[0] + dx, xy[1] + dz); }

    int region(int x, int z) { return regions[z * EDGE + x]; }
    int wall(int x, int z) { return walls[z * EDGE + x]; }
    int wallRing(int x, int z) { return wallRings[z * EDGE + x]; }

    private void fillRegion(List<Point> shape, byte region) {
        var intersections = new double[shape.size()];
        for (int z = 0; z < EDGE; z++) {
            int count = 0;
            for (int i = 0; i < shape.size(); i++) {
                var first = shape.get(i);
                var second = shape.get((i + 1) % shape.size());
                if ((first.z() > z) == (second.z() > z)) continue;
                intersections[count++] = first.x() + (double) (z - first.z()) * (second.x() - first.x())
                        / (second.z() - first.z());
            }
            Arrays.sort(intersections, 0, count);
            for (int i = 0; i < count; i += 2) {
                int left = Math.max(0, (int) Math.ceil(intersections[i]));
                int right = Math.min(EDGE, (int) Math.ceil(intersections[i + 1]));
                Arrays.fill(regions, z * EDGE + left, z * EDGE + right, region);
            }
        }
    }

    private void outline(List<Point> contour, int ring) {
        for (int edge = 0; edge < contour.size(); edge++) {
            var first = contour.get(edge);
            var last = contour.get((edge + 1) % contour.size());
            var axis = RaidRoutes.raster(List.of(first, last));
            for (int index = 0; index < axis.size(); index++) {
                var point = axis.get(index);
                int radius = index % 14 == 0 ? 2 : 1;
                for (int z = point.z() - radius; z <= point.z() + radius; z++) {
                    for (int x = point.x() - radius; x <= point.x() + radius; x++) {
                        int cell = z * EDGE + x;
                        walls[cell] = (byte) Math.max(walls[cell], radius == 2 ? PIER : WALL);
                        wallRings[cell] = (byte) ring;
                    }
                }
            }
        }
        for (var gate : gates) {
            if (gate.ring != ring) continue;
            for (int z = gate.center.z() - 10; z <= gate.center.z() + 10; z++) {
                for (int x = gate.center.x() - 10; x <= gate.center.x() + 10; x++) {
                    int cell = z * EDGE + x;
                    if (wallRings[cell] != ring || !gate.near(x, z, 2)) continue;
                    walls[cell] = gate.lateral(x, z) <= gate.width / 2 ? (byte) PORTAL : (byte) JAMB;
                }
            }
        }
    }
}

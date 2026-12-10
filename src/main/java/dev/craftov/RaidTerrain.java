package dev.craftov;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class RaidTerrain {
    static final int EDGE = RaidLayout.EDGE;
    static final int BEDROCK = 48;
    static final int WATER = 62;
    static final int TOP = 159;
    private static final int[][] CALDERAS = {
            {40, 267, 53, 84}, {49, 532, 57, 77}, {405, 49, 72, 48}, {409, 755, 79, 47},
            {732, 65, 67, 59}, {763, 733, 59, 64}, {779, 409, 39, 60}, {28, 749, 31, 40}
    };

    enum Surface {
        MEADOW, FOREST, SCRUB, ROCK, GRAVEL, SILT, TRACK, ROAD, DECK, YARD, ASPHALT, HARDSTAND, ALLOTMENT,
        ASHFALL, CRIMSON, WARPED, BASALT, SOUL, LAVA_SHORE
    }

    record Tree(int x, int z, int height, boolean pine) {}

    private final long seed;
    private final boolean cinder;
    private final short[] height = new short[EDGE * EDGE];
    private final short[] grade = new short[EDGE * EDGE];
    private final byte[] surfaces = new byte[EDGE * EDGE];
    private final byte[] roads = new byte[EDGE * EDGE];
    private final boolean[] highwayCenter = new boolean[EDGE * EDGE];
    private final boolean[] yards = new boolean[EDGE * EDGE];
    private final boolean[] lava;
    private final int[] river = new int[EDGE];
    private final int[] ridge = new int[EDGE];
    private List<Tree> trees = List.of();

    RaidTerrain(long seed) {
        this(seed, false, false);
    }

    RaidTerrain(long seed, boolean cinder, boolean mirrored) {
        this.seed = seed;
        this.cinder = cinder;
        lava = cinder ? new boolean[EDGE * EDGE] : null;
        Arrays.fill(grade, (short) -1);
        for (int z = 0; z < EDGE; z++) {
            if (cinder) {
                river[z] = RaidLayout.FREIGHT_START + (int) (29 * wave(11, z / 139.0) + 13 * wave(13, z / 64.0));
                ridge[z] = RaidLayout.BONDED_START + (int) (27 * wave(17, z / 156.0) + 13 * wave(19, z / 67.0));
            } else {
                river[z] = RaidLayout.FREIGHT_START + (int) (33 * wave(11, z / 169.0) + 17 * wave(13, z / 72.0));
                ridge[z] = RaidLayout.BONDED_START + (int) (39 * wave(17, z / 168.0) + 11 * wave(19, z / 91.0));
            }
        }
        for (int z = 0; z < EDGE; z++) {
            for (int x = 0; x < EDGE; x++) {
                if (cinder) formCinder(x, z, mirrored);
                else form(x, z);
            }
        }
    }

    private void form(int x, int z) {
        int cell = index(x, z);
        double region = noise(31, x, z, 145);
        double hills = noise(37, x, z, 83);
        double hillsDetail = noise(41, x, z, 31);
        double texture = noise(43, x, z, 10);
        double east = Math.max(0.0, (x - 380) / 420.0);
        double ground = 76 + 8 * region + 8 * hills + 3 * hillsDetail + 1.6 * texture
                + east * (5 + 7 * Math.abs(hills));
        int outer = Math.min(Math.min(x, EDGE - 1 - x), Math.min(z, EDGE - 1 - z));
        ground += Math.max(0, 10 - outer) * (0.5 + Math.abs(hillsDetail) * 0.30);
        int ridgeline = Math.abs(x - ridge[z]);
        double foothills = Math.max(0.0, 1.0 - ridgeline / (33 + 5 * hills));
        ground += foothills * (4 + 5 * hillsDetail)
                + Math.max(0.0, 1.0 - ridgeline / (13 + 2 * hills)) * (17 + 4 * hillsDetail);
        int riverGap = Math.abs(x - river[z]);
        int channel = 16 + (int) (7 * (1 + wave(23, z / 91.0)));
        if (riverGap < channel) {
            ground = WATER - 2 - 5 * Math.sqrt(1.0 - (double) riverGap / channel) + texture;
        } else if (riverGap < channel + 15) {
            double bank = (double) (riverGap - channel) / 15;
            ground = (WATER - 1) + bank * (Math.max(76, ground) - WATER + 1);
        }
        height[cell] = (short) Math.round(ground);
        double canopy = noise(49, x, z, 65) + 0.3 * noise(53, x, z, 23);
        Surface surface;
        if (ground <= WATER + 2) surface = Surface.SILT;
        else if (ridgeline < 6 + 4 * hillsDetail || ground > 98 + 9 * hillsDetail + 4 * texture
                || riverGap < channel + 7) surface = texture < 0.20 ? Surface.ROCK : Surface.GRAVEL;
        else if (canopy > -0.09) surface = Surface.FOREST;
        else if (x >= 340 && hillsDetail + region < -0.15) surface = Surface.SCRUB;
        else surface = Surface.MEADOW;
        surfaces[cell] = (byte) surface.ordinal();
    }

    private void formCinder(int x, int z, boolean mirrored) {
        double region = noise(31, x, z, 118);
        double ledge = noise(37, x, z, 64);
        double detail = noise(41, x, z, 21);
        double scree = noise(43, x, z, 8);
        double easternHeights = smooth(Math.clamp((x - 533) / 87.0, 0, 1));
        double earth = 81 + 8 * region + 11 * ledge + 4 * detail + 1.8 * scree + 5 * easternHeights;
        double broadRavine = (Math.abs(x - river[z]) - 41 - 8 * wave(23, z / 83.0)) / 17;
        double splitRavine = (Math.abs(x - ridge[z]) - 37 - 7 * wave(25, z / 103.0)) / 16;
        double shore = Math.min(broadRavine, splitRavine) + 0.19 * detail + 0.09 * scree;
        int localZ = mirrored ? EDGE - 1 - z : z;
        for (var basin : CALDERAS) {
            if (Math.abs(x - basin[0]) > basin[2] + 18 || Math.abs(localZ - basin[1]) > basin[3] + 18) continue;
            double dx = (double) (x - basin[0]) / basin[2];
            double dz = (double) (localZ - basin[1]) / basin[3];
            shore = Math.min(shore, 3.4 * (Math.sqrt(dx * dx + dz * dz) - 1) + 0.50 * detail + 0.23 * scree);
        }
        earth += Math.max(0, ledge + detail * 0.6 - 0.56) * (16 + 8 * easternHeights);
        int floor = (int) Math.round(mix(WATER - 1, Math.max(WATER + 9, earth), smooth(Math.clamp(shore, 0, 1))));
        if (shore < 0) floor = Math.max(BEDROCK + 2, WATER - 2 + (int) (6 * Math.max(-1.7, shore) + scree));
        int cell = index(x, z);
        height[cell] = (short) floor;
        lava[cell] = floor < WATER;
        surfaces[cell] = (byte) cinderCover(x, z, floor, region, ledge, detail).ordinal();
    }

    private Surface cinderCover(int x, int z, int floor, double region, double ledge, double detail) {
        if (floor <= WATER + 1) return Surface.LAVA_SHORE;
        double spores = noise(49, x, z, 77) + 0.30 * noise(53, x, z, 29);
        if (floor > 94 + 5 * detail || x > 420 && ledge + detail * 0.4 > 0.32) return Surface.BASALT;
        if (x < 440 && spores > 0.46) return Surface.CRIMSON;
        if (x >= 287 && spores < -0.48) return Surface.WARPED;
        if (region + ledge * 0.35 < -0.23) return Surface.SOUL;
        return Surface.ASHFALL;
    }

    int river(int z) { return river[z]; }
    int ridge(int z) { return ridge[z]; }
    boolean cinder() { return cinder; }
    boolean lava(int x, int z) { return cinder && lava[index(x, z)]; }
    int ground(int x, int z) { return height[index(x, z)]; }
    Surface surface(int x, int z) { return TYPES[surfaces[index(x, z)]]; }
    boolean road(int x, int z) { return roads[index(x, z)] != 0; }
    boolean track(int x, int z) { return roads[index(x, z)] == RaidLayout.RoadKind.TRACK.ordinal() + 1; }
    boolean yard(int x, int z) { return yards[index(x, z)]; }
    boolean bridge(int x, int z) { return isBridge(index(x, z)); }
    boolean centerMarking(int x, int z) {
        int cell = index(x, z);
        return highwayCenter[cell] && ROAD_TYPES[roads[cell] - 1].highway() && (x + z) % 12 < 5;
    }

    RaidLayout.RoadKind bridgeKind(int x, int z) {
        return ROAD_TYPES[roads[index(x, z)] - 1];
    }

    RaidLayout.RoadKind roadKind(int x, int z) {
        return road(x, z) ? bridgeKind(x, z) : null;
    }
    int walkingFloor(int x, int z) {
        int cell = index(x, z);
        return grade[cell] < 0 ? height[cell] : grade[cell];
    }
    List<Tree> trees() { return trees; }

    double routingCost(int x, int z) {
        var surface = surface(x, z);
        double steep = Math.abs(ground(x + 2, z) - ground(x - 2, z))
                + Math.abs(ground(x, z + 2) - ground(x, z - 2));
        double obstruction = switch (surface) {
            case SILT, LAVA_SHORE -> 30;
            case ROCK, BASALT -> 1.8;
            case FOREST, CRIMSON, WARPED -> 0.6;
            default -> 0.0;
        };
        return 1.0 + steep * steep * 0.17 + obstruction + 0.5 * noise(59, x, z, 33);
    }

    void terrace(RaidLayout.Building building) {
        var bounds = building.bounds().expand(3);
        var skirt = bounds.expand(5);
        for (int z = skirt.minZ(); z < skirt.maxZ(); z++) {
            for (int x = skirt.minX(); x < skirt.maxX(); x++) {
                int distance = Math.max(Math.max(bounds.minX() - x, x - bounds.maxX() + 1),
                        Math.max(bounds.minZ() - z, z - bounds.maxZ() + 1));
                int cell = index(x, z);
                if (distance <= 0) {
                    height[cell] = (short) building.y();
                    yards[cell] = true;
                    surfaces[cell] = (byte) Surface.YARD.ordinal();
                } else {
                    height[cell] = (short) Math.round(height[cell] + (building.y() - height[cell]) * (6 - distance) / 6.0);
                }
            }
        }
    }

    void trace(List<RaidLayout.Road> paths, int ridgePass) {
        for (var road : paths) {
            var points = road.points();
            int length = points.size();
            for (int i = 0; i < length; i++) {
                var p = points.get(i);
                int elevation = gradeAt(road.kind(), points, i, ridgePass);
                int radius = road.kind().radius;
                if (road.kind().highway()) highwayCenter[index(p.x(), p.z())] = true;
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (Math.abs(dx) + Math.abs(dz) > radius) continue;
                        mark(p.x() + dx, p.z() + dz, elevation, road.kind());
                    }
                }
            }
        }
        relaxGrades();
        for (int i = 0; i < grade.length; i++) {
            if (roads[i] == 0) continue;
            if (isBridge(i)) {
                height[i] = (short) Math.min(height[i], grade[i] - 1);
                surfaces[i] = (byte) Surface.DECK.ordinal();
                continue;
            }
            height[i] = grade[i];
            if (!yards[i]) {
                var kind = ROAD_TYPES[roads[i] - 1];
                surfaces[i] = (byte) switch (kind) {
                    case TRAIL -> Surface.TRACK.ordinal();
                    case PAVED, HIGHWAY -> Surface.ASPHALT.ordinal();
                    default -> Surface.ROAD.ordinal();
                };
            }
        }
    }

    void develop(RaidDevelopments.Parcel parcel) {
        var ground = parcel.kind() == RaidDevelopments.Kind.ALLOTMENTS ? Surface.ALLOTMENT
                : parcel.kind().paved ? Surface.HARDSTAND : Surface.YARD;
        develop(parcel.bounds(), parcel.y(), ground);
    }

    void develop(RaidLayout.Rect lot, int y, Surface ground) {
        var skirt = lot.expand(5);
        for (int z = skirt.minZ(); z < skirt.maxZ(); z++) {
            for (int x = skirt.minX(); x < skirt.maxX(); x++) {
                int cell = index(x, z);
                if (roads[cell] != 0 || yards[cell]) continue;
                if (lot.contains(x, z)) {
                    height[cell] = (short) y;
                    surfaces[cell] = (byte) ground.ordinal();
                    yards[cell] = true;
                } else {
                    int distance = Math.max(Math.max(lot.minX() - x, x - lot.maxX() + 1),
                            Math.max(lot.minZ() - z, z - lot.maxZ() + 1));
                    height[cell] = (short) Math.round(height[cell] + (y - height[cell]) * (5 - distance) / 5.0);
                }
            }
        }
    }

    void connectParcel(List<RaidLayout.Point> approach, int y, boolean paved) {
        for (var p : approach) {
            int cell = index(p.x(), p.z());
            if (roads[cell] != 0) continue;
            roads[cell] = (byte) (RaidLayout.RoadKind.DRIVE.ordinal() + 1);
            height[cell] = grade[cell] = (short) y;
            if (!yards[cell]) surfaces[cell] = (byte) (paved ? Surface.ASPHALT.ordinal() : Surface.ROAD.ordinal());
        }
    }

    void finish() {
        trees = plantTrees();
    }

    private int gradeAt(RaidLayout.RoadKind kind, List<RaidLayout.Point> points, int i, int ridgePass) {
        var point = points.get(i);
        if (yard(point.x(), point.z())) return ground(point.x(), point.z());
        if (kind.bridge()) {
            var west = points.getFirst();
            var east = points.getLast();
            int slope = kind == RaidLayout.RoadKind.FORTRESS_BRIDGE ? 1 : 2;
            int left = Math.min(WATER + 23, ground(west.x() - 2, west.z())) - i / slope;
            int right = Math.min(WATER + 23, ground(east.x() + 2, east.z())) - (points.size() - 1 - i) / slope;
            int clearance = switch (kind) {
                case FOOTBRIDGE -> 6;
                case FORTRESS_BRIDGE -> 14;
                default -> 10;
            };
            return Math.max(WATER + clearance, Math.max(left, right));
        }
        int samples = 0;
        int sum = 0;
        for (int sample = Math.max(0, i - 4); sample <= Math.min(points.size() - 1, i + 4); sample += 2) {
            var p = points.get(sample);
            sum += ground(p.x(), p.z());
            samples++;
        }
        int elevation = Math.round((float) sum / samples);
        if (cinder) return Math.max(WATER + 3, elevation);
        int distance = Math.abs(point.x() - ridge(point.z()));
        if (distance < 21 && Math.abs(point.z() - ridgePass) < 15) {
            elevation = Math.min(elevation, 86 + distance / 4);
        }
        return Math.max(WATER + 1, elevation);
    }

    private void mark(int x, int z, int elevation, RaidLayout.RoadKind kind) {
        int cell = index(x, z);
        int road = kind.ordinal() + 1;
        if (road < roads[cell]) return;
        if (yards[cell]) elevation = height[cell];
        if (road == roads[cell]) elevation = Math.min(elevation, grade[cell]);
        grade[cell] = (short) elevation;
        roads[cell] = (byte) road;
    }

    private void relaxGrades() {
        var queue = new ArrayDeque<Integer>();
        for (int i = 0; i < grade.length; i++) {
            if (roads[i] != 0) queue.addLast(i);
        }
        propagate(queue, false);
        for (int i = 0; i < grade.length; i++) {
            if (roads[i] != 0 && fixed(i)) queue.addLast(i);
        }
        propagate(queue, true);
    }

    private void propagate(ArrayDeque<Integer> queue, boolean raise) {
        while (!queue.isEmpty()) {
            int cell = queue.removeFirst();
            relax(queue, cell, cell - EDGE, raise);
            relax(queue, cell, cell + EDGE, raise);
            relax(queue, cell, cell - 1, raise);
            relax(queue, cell, cell + 1, raise);
        }
    }

    private void relax(ArrayDeque<Integer> queue, int cell, int neighbor, boolean raise) {
        if (roads[neighbor] == 0 || fixed(neighbor)) return;
        int limit = grade[cell] + (raise ? -1 : 1);
        if (raise ? grade[neighbor] < limit : grade[neighbor] > limit) {
            grade[neighbor] = (short) limit;
            queue.addLast(neighbor);
        }
    }

    private boolean fixed(int cell) {
        return yards[cell] || isBridge(cell);
    }

    private boolean isBridge(int cell) {
        return roads[cell] != 0 && ROAD_TYPES[roads[cell] - 1].bridge();
    }

    private List<Tree> plantTrees() {
        var result = new ArrayList<Tree>();
        for (int z = 7; z < EDGE - 10; z += 5) {
            for (int x = 7; x < EDGE - 10; x += 5) {
                int px = x + (int) (5 * scatter(61, x, z));
                int pz = z + (int) (5 * scatter(67, x, z));
                var surface = surface(px, pz);
                double chance = switch (surface) {
                    case FOREST -> px < 267 ? 0.38 : 0.27;
                    case MEADOW -> 0.020;
                    case CRIMSON -> 0.23;
                    case WARPED -> 0.22;
                    default -> 0.0;
                };
                if (scatter(71, px, pz) >= chance || nearClearing(px, pz)) continue;
                boolean tall = cinder ? surface == Surface.WARPED : ground(px, pz) > 82 || scatter(73, px, pz) < 0.49;
                int height = cinder ? (tall ? 8 : 6) + (int) (5 * scatter(79, px, pz))
                        : (tall ? 6 : 4) + (int) (3 * scatter(79, px, pz));
                result.add(new Tree(px, pz, height, tall));
            }
        }
        return List.copyOf(result);
    }

    private boolean nearClearing(int x, int z) {
        for (int dz = -4; dz <= 4; dz++) {
            for (int dx = -4; dx <= 4; dx++) {
                if (road(x + dx, z + dz) || yard(x + dx, z + dz) || lava(x + dx, z + dz)) return true;
            }
        }
        return false;
    }

    double scatter(int key, int x, int z) {
        long value = seed + key * 0x165667B19E3779F9L + x * 0x9E3779B97F4A7C15L + z * 0xD1B54A32D192ED03L;
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return ((value ^ (value >>> 31)) >>> 11) * 0x1.0p-53;
    }

    private double noise(int key, int x, int z, int scale) {
        int ix = x / scale;
        int iz = z / scale;
        double tx = smooth((double) (x % scale) / scale);
        double tz = smooth((double) (z % scale) / scale);
        return 2 * mix(mix(scatter(key, ix, iz), scatter(key, ix + 1, iz), tx),
                mix(scatter(key, ix, iz + 1), scatter(key, ix + 1, iz + 1), tx), tz) - 1;
    }

    private double wave(int key, double t) {
        int i = (int) t;
        return 2 * mix(scatter(key, i, 0), scatter(key, i + 1, 0), smooth(t - i)) - 1;
    }

    private static double smooth(double t) { return t * t * (3 - 2 * t); }
    private static double mix(double a, double b, double t) { return a + (b - a) * t; }
    private static int index(int x, int z) { return z * EDGE + x; }

    private static final Surface[] TYPES = Surface.values();
    private static final RaidLayout.RoadKind[] ROAD_TYPES = RaidLayout.RoadKind.values();
}

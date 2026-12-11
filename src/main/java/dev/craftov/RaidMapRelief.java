package dev.craftov;

import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

final class RaidMapRelief {
    private static final int PIXEL_SCALE = 2;
    private static final int BLOCKS_PER_PIXEL = RaidMap.BLOCKS_PER_PIXEL * PIXEL_SCALE;
    private static final int SLOPE_RADIUS = 2;
    private static final int[][] YARD_COLORS = {
            {0xFF263F39, 0xFF315345, 0xFF42664F, 0xFF527D58, 0xFF689365, 0xFF82A772, 0xFFA0B983},
            {0xFF383C32, 0xFF4A4D36, 0xFF5F613D, 0xFF777442, 0xFF908951, 0xFFA99B5E, 0xFFC3B374},
            {0xFF42332E, 0xFF554235, 0xFF6A5140, 0xFF846245, 0xFF9E7952, 0xFFB78D5F, 0xFFD0A36E}
    };
    private static final int[][] CINDER_COLORS = {
            {0xFF362C2E, 0xFF473638, 0xFF604847, 0xFF745953, 0xFF906D5E, 0xFFA9816A, 0xFFC29679},
            {0xFF3D2535, 0xFF522D42, 0xFF67364C, 0xFF80445B, 0xFF9A5468, 0xFFB16C7B, 0xFFC8898D},
            {0xFF21373A, 0xFF28494B, 0xFF305B57, 0xFF3C6E64, 0xFF528675, 0xFF69A087, 0xFF89B695},
            {0xFF252C36, 0xFF323847, 0xFF424858, 0xFF565C70, 0xFF6C7286, 0xFF888A9D, 0xFFA3A4B4},
            {0xFF373137, 0xFF473E48, 0xFF5C4F5D, 0xFF715F6C, 0xFF897179, 0xFFA28581, 0xFFB99C8E}
    };
    private static final int[] SNOW = {
            0xFF637D93, 0xFF7890A1, 0xFF91A5B1, 0xFFA8BBC2, 0xFFBFCCD0, 0xFFD4DDD9, 0xFFE8E9DD
    };
    private static final int[] WATER = {0xFF244D67, 0xFF2B617A, 0xFF36768B, 0xFF478F9C};
    private static final int[] LAVA = {0xFF983D2A, 0xFFAC492A, 0xFFC75A2B, 0xFFDC712F};
    private static final int INK = 0xFF232D31;
    private static final int[] SMOOTHING = {1, 2, 1};

    private record Samples(byte[] terrain, float[] heights) {}

    private RaidMapRelief() {}

    static int yardRegionColor(int region) {
        return YARD_COLORS[region][2];
    }

    static int contourInterval(RaidDestination destination) {
        return destination == RaidDestination.SNOW ? 12 : 8;
    }

    static int textureSize(RaidMap map) {
        return map.size() / PIXEL_SCALE;
    }

    static int[] render(RaidMap map) {
        int size = textureSize(map);
        var overview = sampleOverview(map, size);
        byte[] terrain = overview.terrain();
        float[] heights = overview.heights();
        var colors = new int[terrain.length];
        float[] relief = heights == null ? null : smooth(overview, size);
        int interval = contourInterval(map.destination());
        int lowland = map.destination() == RaidDestination.SNOW ? SnowLayout.FLOOR : RaidTerrain.WATER + 12;
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                int i = z * size + x;
                int tile = Byte.toUnsignedInt(terrain[i]);
                int left = Byte.toUnsignedInt(terrain[x == 0 ? i : i - 1]);
                int right = Byte.toUnsignedInt(terrain[x == size - 1 ? i : i + 1]);
                int up = Byte.toUnsignedInt(terrain[z == 0 ? i : i - size]);
                int down = Byte.toUnsignedInt(terrain[z == size - 1 ? i : i + size]);
                if (land(tile)) {
                    int color = relief == null ? flatLandColor(tile)
                            : landColor(tile, x, z, relief, size, lowland, interval);
                    int shore = shore(left, right, up, down);
                    if (shore != 0) color = shore;
                    else if (road(left) || road(right) || road(up) || road(down)) color = mix(0.66F, color, INK);
                    colors[i] = color;
                } else if (fluid(tile)) {
                    boolean edge = land(left) || land(right) || land(up) || land(down);
                    int height = heights == null ? RaidTerrain.WATER - 4 : Mth.floor(heights[i]);
                    colors[i] = fluidColor(tile, height, edge);
                } else {
                    colors[i] = routeColor(tile);
                }
            }
        }
        return colors;
    }

    private static Samples sampleOverview(RaidMap map, int size) {
        var terrain = new byte[size * size];
        var heights = map.elevations().length == 0 ? null : new float[terrain.length];
        byte[] source = map.terrain();
        byte[] sourceHeights = map.elevations();
        int stride = map.size();
        int samplesPerPixel = PIXEL_SCALE * PIXEL_SCALE;
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                int start = z * PIXEL_SCALE * stride + x * PIXEL_SCALE;
                int tile = Byte.toUnsignedInt(source[start]);
                int priority = routePriority(tile);
                int elevation = 0;
                for (int dz = 0; dz < PIXEL_SCALE; dz++) {
                    for (int dx = 0; dx < PIXEL_SCALE; dx++) {
                        int index = start + dz * stride + dx;
                        int candidate = Byte.toUnsignedInt(source[index]);
                        int candidatePriority = routePriority(candidate);
                        if (candidatePriority > priority) {
                            tile = candidate;
                            priority = candidatePriority;
                        }
                        if (heights != null) elevation += Byte.toUnsignedInt(sourceHeights[index]);
                    }
                }
                int pixel = z * size + x;
                terrain[pixel] = (byte) tile;
                if (heights != null) heights[pixel] = (float) elevation / samplesPerPixel;
            }
        }
        return new Samples(terrain, heights);
    }

    private static int routePriority(int tile) {
        // Keep narrow routes visible when several terrain samples share an overview pixel.
        return switch (tile) {
            case RaidMap.FORTRESS -> 4;
            case RaidMap.BRIDGE, RaidMap.SNOW_WALL -> 3;
            case RaidMap.ROAD, RaidMap.SNOW_ROAD -> 2;
            case RaidMap.TRAIL -> 1;
            default -> 0;
        };
    }

    private static boolean land(int tile) {
        return tile < RaidMap.WATER || tile >= RaidMap.CINDER_LAND && tile < RaidMap.LAVA
                || tile == RaidMap.SNOW || tile == RaidMap.SNOW_HIGH
                || tile >= RaidMap.YARD_FOREST && tile < RaidMap.YARD_ROCK + 3;
    }

    private static boolean road(int tile) {
        return switch (tile) {
            case RaidMap.ROAD, RaidMap.BRIDGE, RaidMap.FORTRESS, RaidMap.SNOW_ROAD -> true;
            default -> false;
        };
    }

    private static boolean fluid(int tile) {
        return tile == RaidMap.WATER || tile == RaidMap.LAVA || tile == RaidMap.ICE;
    }

    private static int shore(int left, int right, int up, int down) {
        if (left == RaidMap.WATER || right == RaidMap.WATER || up == RaidMap.WATER || down == RaidMap.WATER) {
            return 0xFF20383A;
        }
        if (left == RaidMap.LAVA || right == RaidMap.LAVA || up == RaidMap.LAVA || down == RaidMap.LAVA) {
            return 0xFF30262C;
        }
        if (left == RaidMap.ICE || right == RaidMap.ICE || up == RaidMap.ICE || down == RaidMap.ICE) {
            return 0xFF30485B;
        }
        return 0;
    }

    private static int fluidColor(int tile, int height, boolean edge) {
        int depth = Mth.clamp((height - RaidTerrain.WATER + 8) / 2, 0, 3);
        return switch (tile) {
            case RaidMap.WATER -> edge ? 0xFF63A5AF : WATER[depth];
            case RaidMap.LAVA -> edge ? 0xFFFFA447 : LAVA[depth];
            default -> edge ? 0xFF75ACBC : 0xFF427C97;
        };
    }

    private static int landColor(int tile, int x, int z, float[] relief, int size, int lowland, int interval) {
        float height = relief[z * size + x];
        int run = 2 * SLOPE_RADIUS * BLOCKS_PER_PIXEL;
        float dx = (sample(relief, size, x + SLOPE_RADIUS, z) - sample(relief, size, x - SLOPE_RADIUS, z)) / run;
        float dz = (sample(relief, size, x, z + SLOPE_RADIUS) - sample(relief, size, x, z - SLOPE_RADIUS)) / run;
        // Light comes from the upper left of the north-up map.
        float light = Mth.clamp(dx * 0.79F + dz * 0.61F, -1F, 1F);
        int level = Math.round(2.5F + (height - lowland) * 0.09F + light * 3.4F);
        int color = landRamp(tile)[Mth.clamp(level + coverShade(tile), 0, RaidMap.LAND_SHADES - 1)];

        // Ink the higher side of each contour once, without shading the whole elevation band.
        int contour = Mth.floor(height / interval);
        float below = Math.min(
                Math.min(sample(relief, size, x - 1, z), sample(relief, size, x + 1, z)),
                Math.min(sample(relief, size, x, z - 1), sample(relief, size, x, z + 1)));
        if (Math.max(Math.abs(dx), Math.abs(dz)) > 0.045F && below < contour * interval) {
            return mix(contour % 2 == 0 ? 0.49F : 0.31F, color, INK);
        }
        return color;
    }

    private static int[] landRamp(int tile) {
        if (tile < RaidMap.WATER) return YARD_COLORS[tile / RaidMap.LAND_SHADES];
        if (tile < RaidMap.LAVA) return CINDER_COLORS[(tile - RaidMap.CINDER_LAND) / RaidMap.LAND_SHADES];
        if (tile >= RaidMap.YARD_ROCK) return YARD_COLORS[tile - RaidMap.YARD_ROCK];
        if (tile >= RaidMap.YARD_FOREST) return YARD_COLORS[tile - RaidMap.YARD_FOREST];
        return SNOW;
    }

    private static int coverShade(int tile) {
        if (tile >= RaidMap.YARD_ROCK) return 1;
        if (tile >= RaidMap.YARD_FOREST) return -1;
        return 0;
    }

    private static int flatLandColor(int tile) {
        int level = tile < RaidMap.WATER ? tile % RaidMap.LAND_SHADES
                : tile < RaidMap.LAVA ? (tile - RaidMap.CINDER_LAND) % RaidMap.LAND_SHADES
                : tile == RaidMap.SNOW_HIGH ? 5 : 2;
        return landRamp(tile)[level];
    }

    private static int routeColor(int tile) {
        return switch (tile) {
            case RaidMap.ROAD -> 0xFFD6CBA6;
            case RaidMap.BRIDGE -> 0xFFE2BC7F;
            case RaidMap.FORTRESS -> 0xFFFFD395;
            case RaidMap.TRAIL -> 0xFFAE9C79;
            case RaidMap.SNOW_ROAD -> 0xFF657781;
            case RaidMap.SNOW_WALL -> 0xFF293849;
            default -> INK;
        };
    }

    private static float[] smooth(Samples overview, int size) {
        var elevations = new float[size * size];
        for (int i = 0; i < elevations.length; i++) {
            int tile = Byte.toUnsignedInt(overview.terrain()[i]);
            elevations[i] = switch (tile) {
                case RaidMap.WATER, RaidMap.LAVA -> RaidTerrain.WATER;
                case RaidMap.ICE -> SnowLayout.LAKE_HEIGHT;
                default -> overview.heights()[i];
            };
        }
        // Average adjacent heights to keep individual block steps from dominating the slope.
        var rows = new float[elevations.length];
        var result = new float[elevations.length];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                float sum = 0;
                for (int k = 0; k < SMOOTHING.length; k++) {
                    sum += SMOOTHING[k] * sample(elevations, size, x + k - 1, z);
                }
                rows[z * size + x] = sum / 4;
            }
        }
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                float sum = 0;
                for (int k = 0; k < SMOOTHING.length; k++) {
                    sum += SMOOTHING[k] * sample(rows, size, x, z + k - 1);
                }
                result[z * size + x] = sum / 4;
            }
        }
        return result;
    }

    private static float sample(float[] heights, int size, int x, int z) {
        return heights[Mth.clamp(z, 0, size - 1) * size + Mth.clamp(x, 0, size - 1)];
    }

    private static int mix(float factor, int low, int high) {
        return FastColor.ARGB32.lerp(factor, low, high);
    }
}

package dev.craftov;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;

/** Lightweight nearby hard-cover selection, including a wall-corner peek position. */
final class GunnerCover {
    interface Probe {
        boolean standable(BlockPos pos);
        boolean blocked(BlockPos pos, double eyeHeight);
    }

    record Spot(BlockPos cover, BlockPos peek) {}

    private static final int[][] PEEK_OFFSETS = {
        {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1},
        {2, 0}, {-2, 0}, {0, 2}, {0, -2},
    };

    private GunnerCover() {}

    static List<BlockPos> searchOrder(BlockPos origin, int radius, int limit) {
        var positions = new ArrayList<BlockPos>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) continue;
                positions.add(origin.offset(dx, 0, dz));
            }
        }
        positions.sort(Comparator.comparingInt(pos -> pos.distManhattan(origin) * 100
                + Math.abs(pos.getX() - origin.getX()) * 3 + Math.abs(pos.getZ() - origin.getZ()) * 2));
        return positions.size() <= limit ? positions : positions.subList(0, limit);
    }

    static Spot find(Probe probe, BlockPos origin, int radius, double coverEyeHeight, double peekEyeHeight,
                     boolean wantPeek, int limit) {
        Spot fallback = null;
        for (BlockPos cover : searchOrder(origin, radius, limit)) {
            if (!probe.standable(cover)) continue;
            if (!probe.blocked(cover, coverEyeHeight)) continue;
            if (!wantPeek) return new Spot(cover, null);
            for (int[] offset : PEEK_OFFSETS) {
                BlockPos peek = cover.offset(offset[0], 0, offset[1]);
                if (!probe.standable(peek) || probe.blocked(peek, peekEyeHeight)) continue;
                return new Spot(cover, peek);
            }
            if (fallback == null) fallback = new Spot(cover, null);
        }
        return fallback;
    }
}

package dev.craftov;

import dev.craftov.RaidLayout.Facing;
import dev.craftov.RaidLayout.Point;
import dev.craftov.RaidLayout.Rect;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

final class SnowDefense {
    static final int COMMAND = 30_000;
    static final int STAIR = 30_001;
    static final int COURTYARD = 30_002;
    static final int STATION_PATROL = 30_003;
    static final int WEST_RESERVE = 30_004;
    static final int EAST_RESERVE = 30_005;
    static final int FIRST_SQUAD = 30_006;

    static final int REINFORCEMENT_CALL_TICKS = 200;
    static final int FIRST_REINFORCEMENT_TICKS = 0;
    static final int SECOND_REINFORCEMENT_TICKS = 180;

    record Work(Point center, int floor, Facing front, int region, boolean roof) {
        BlockPos at(int side, int y, int depth) {
            return new BlockPos(center.x() - front.dz * side + front.dx * depth, floor + y,
                    center.z() + front.dx * side + front.dz * depth);
        }

        void build(ServerLevel level) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    set(level, at(x, 0, z), Blocks.POLISHED_ANDESITE);
                    for (int y = 1; y <= 3; y++) set(level, at(x, y, z), Blocks.AIR);
                    if (roof) set(level, at(x, 4, z), Blocks.SPRUCE_SLAB);
                }
                for (int y = 1; y <= 3; y++) set(level, at(x, y, -2), Blocks.STONE_BRICKS);
            }
            for (int x : new int[]{-2, 2}) {
                for (int z = -1; z <= 1; z++) set(level, at(x, 1, z), Blocks.STONE_BRICKS);
                if (roof) {
                    for (int y = 2; y <= 3; y++) set(level, at(x, y, 2), Blocks.STRIPPED_SPRUCE_LOG);
                }
            }
        }

        List<BlockPos> posts() {
            return List.of(at(-1, 1, -1), at(1, 1, 1), at(-1, 1, 2));
        }
    }

    static List<Work> works(SnowLayout layout) {
        var station = layout.stations.getLast().headhouse().door();
        var extraction = layout.extractions.getLast().door();
        var works = new ArrayList<Work>();
        for (int region = 0; region < 3; region++) {
            var candidates = new ArrayList<Work>();
            for (int z = 16; z < SnowLayout.EDGE - 16; z += 5) {
                for (int x = 16; x < SnowLayout.EDGE - 16; x += 5) {
                    if (layout.region(x, z) != region || layout.labBounds.expand(5).contains(x, z)) continue;
                    var p = new Point(x, z);
                    var front = roadFacing(layout, p);
                    if (front == null || !layout.clear(p, 3) || protectedSite(layout, p)
                            || layout.features.stream().anyMatch(feature -> feature.center().distanceSquared(p) < 6 * 6)
                            || layout.traps.stream().anyMatch(trap -> trap.distanceSquared(p) < 6 * 6)) continue;
                    int floor = layout.ground(x, z);
                    boolean flat = true;
                    for (int dz = -2; dz <= 2; dz++) {
                        for (int dx = -2; dx <= 2; dx++) {
                            flat &= Math.abs(layout.ground(x + dx, z + dz) - floor) <= 1;
                        }
                    }
                    if (flat) candidates.add(new Work(p, floor, front, region, (x + z) % 3 != 0));
                }
            }
            if (region == 2) {
                for (var target : List.of(station, station, layout.lab, layout.lab, extraction, extraction)) {
                    candidates.sort(Comparator.comparingInt(work -> work.center.distanceSquared(target)));
                    takeWork(works, candidates);
                }
            } else {
                int district = region;
                var anchors = layout.outposts.stream().filter(module ->
                        layout.region(module.door().x(), module.door().z()) == district)
                        .map(SnowLayout.Module::door).toList();
                for (int count = 0; count < 3 && !candidates.isEmpty(); count++) {
                    var target = anchors.get(count * anchors.size() / 3);
                    candidates.sort(Comparator.comparingInt(work -> work.center.distanceSquared(target)));
                    takeWork(works, candidates);
                }
            }
        }
        return List.copyOf(works);
    }

    private static void takeWork(List<Work> works, List<Work> candidates) {
        if (candidates.isEmpty()) return;
        var selected = candidates.getFirst();
        works.add(selected);
        candidates.removeIf(work -> work.center.distanceSquared(selected.center) < 16 * 16);
    }

    private static boolean protectedSite(SnowLayout layout, Point point) {
        if (layout.deployment.door().distanceSquared(point) < 85 * 85) return true;
        if (layout.extractions.stream().anyMatch(exit -> exit.bounds().expand(16).contains(point.x(), point.z()))) return true;
        return layout.stations.stream().anyMatch(station -> station.headhouse().bounds().expand(5).contains(point.x(), point.z()));
    }

    private static Facing roadFacing(SnowLayout layout, Point p) {
        for (int distance = 4; distance <= 10; distance++) {
            for (var front : Facing.values()) {
                var road = p.step(front, distance);
                if (layout.road(road.x(), road.z())) return front;
            }
        }
        return null;
    }

    static void buildLaboratoryDrives(ServerLevel level, SnowLayout layout) {
        for (int group : new int[]{WEST_RESERVE, EAST_RESERVE}) {
            boolean west = group == WEST_RESERVE;
            int end = west ? 421 : 578;
            int turn = west ? 445 : 546;
            for (int x = Math.min(end, turn); x <= Math.max(end, turn); x++) {
                for (int z = 498; z <= 502; z++) plow(level, layout.labPoint(x, z));
            }
            for (int z = 473; z <= 502; z++) {
                for (int x = turn - 2; x <= turn + 2; x++) plow(level, layout.labPoint(x, z));
            }
        }
    }

    private static void plow(ServerLevel level, Point point) {
        var floor = new BlockPos(point.x(), SnowLayout.FLOOR, point.z());
        set(level, floor, Blocks.POLISHED_ANDESITE);
        for (int y = 1; y <= 3; y++) set(level, floor.above(y), Blocks.AIR);
    }

    static List<BlockPos> reservePosts(SnowLayout layout, int group, int squad) {
        boolean west = group == WEST_RESERVE;
        int start = west ? 425 : 574;
        var posts = new ArrayList<BlockPos>();
        for (int i = 0; i < squad; i++) {
            posts.add(labPosition(layout, start + (west ? i / 2 : -i / 2), 499 + 2 * (i % 2)));
        }
        return List.copyOf(posts);
    }

    static List<BlockPos> reserveRoute(SnowLayout layout, int group, int slot) {
        int turn = group == WEST_RESERVE ? 445 : 546;
        return List.of(labPosition(layout, turn, 500),
                labPosition(layout, turn - 1 + 2 * (slot % 2), 476 + 4 * (slot / 2)));
    }

    private static BlockPos labPosition(SnowLayout layout, int x, int z) {
        var point = layout.labPoint(x, z);
        return new BlockPos(point.x(), SnowLayout.FLOOR + 1, point.z());
    }

    static Rect bounds(List<BlockPos> positions, int margin) {
        return new Rect(positions.stream().mapToInt(BlockPos::getX).min().orElseThrow(),
                positions.stream().mapToInt(BlockPos::getZ).min().orElseThrow(),
                positions.stream().mapToInt(BlockPos::getX).max().orElseThrow() + 1,
                positions.stream().mapToInt(BlockPos::getZ).max().orElseThrow() + 1).expand(margin);
    }

    static void set(ServerLevel level, BlockPos pos, Block block) {
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private SnowDefense() {}
}

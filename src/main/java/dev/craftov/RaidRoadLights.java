package dev.craftov;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;

import static dev.craftov.RaidLayout.*;

final class RaidRoadLights {
    private record Piece(BlockPos pos, BlockState state) {}

    private final Layout layout;
    private final RaidTerrain terrain;
    private final SnowLayout snow;
    private final CinderRoadLights cinder;
    private final int edge;
    private final short[] floors;
    private final short[] ground;
    private final Rect labShell;
    private final Map<Long, BlockState> blocks = new HashMap<>();
    private final Map<Long, List<Piece>> chunks = new HashMap<>();

    RaidRoadLights(Layout layout, CinderRoadLights cinder) {
        this.layout = layout;
        this.cinder = cinder;
        terrain = layout.terrain();
        snow = layout.snow();
        edge = snow == null ? EDGE : SnowLayout.EDGE;
        floors = new short[edge * edge];
        ground = new short[edge * edge];
        labShell = snow == null ? null : snow.labRect(new Rect(0, 0, SnowLaboratory.WIDTH, SnowLaboratory.DEPTH));
        for (int z = 0; z < edge; z++) {
            for (int x = 0; x < edge; x++) {
                if (road(x, z)) floors[index(x, z)] = (short) layout.walkingFloor(x, z);
            }
        }
        if (snow == null) {
            for (var route : layout.roads()) {
                var kind = route.kind();
                var lamp = RoadLamp.forRoad(terrain.cinder(), kind);
                if (lamp != null) lightRoute(route.points(), kind.radius, lamp, kind);
            }
            for (var bridge : layout.crossings()) lightBridge(bridge);
        } else {
            for (var route : snow.routes) {
                lightRoute(route.points(), route.width() / 2, route.width() == 7 ? RoadLamp.C1 : RoadLamp.C2, null);
            }
            lightLabDrives();
        }
        blocks.forEach((key, state) -> {
            var pos = BlockPos.of(key);
            chunks.computeIfAbsent(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4), unused -> new ArrayList<>())
                    .add(new Piece(pos, state));
        });
        blocks.clear();
    }

    private void lightRoute(List<Point> poles, int radius, RoadLamp lamp, RoadKind kind) {
        if (poles.size() < 2) return;
        var occupied = new java.util.BitSet(poles.size());
        for (int i = 0; i < poles.size(); i += lamp.spacing) {
            boolean left = !lamp.staggered || i / lamp.spacing % 2 == 0;
            for (int offset : new int[] {0, 1, -1, 2, -2}) {
                int p = i + offset;
                if (p < 0 || p >= poles.size() || occupied.get(p)) continue;
                var at = poles.get(p);
                if (!matches(at, lamp, kind)) continue;
                var from = poles.get(Math.min(p, poles.size() - 2));
                var to = poles.get(Math.min(p + 1, poles.size() - 1));
                var forward = Direction.fromDelta(to.x() - from.x(), 0, to.z() - from.z());
                if (forward == null) continue;
                var side = left ? forward.getCounterClockWise() : forward.getClockWise();
                if (tryStamp(at, radius, lamp, forward, side)
                        || (!lamp.staggered && tryStamp(at, radius, lamp, forward, side.getOpposite()))) {
                    occupied.set(p);
                    break;
                }
            }
        }
    }

    private boolean matches(Point at, RoadLamp lamp, RoadKind kind) {
        if (!inside(at.x(), at.z()) || floor(at.x(), at.z()) == 0) return false;
        if (snow == null) return terrain.roadKind(at.x(), at.z()) == kind && !terrain.yard(at.x(), at.z());
        if (lamp == RoadLamp.C3) return exteriorDrive(at.x(), at.z());
        return snow.road(at.x(), at.z()) && snow.mainRoad(at.x(), at.z()) == (lamp == RoadLamp.C1);
    }

    private boolean tryStamp(Point at, int radius, RoadLamp lamp, Direction forward, Direction side) {
        var inward = side.getOpposite();
        int x = at.x() + (radius + 1) * side.getStepX(), z = at.z() + (radius + 1) * side.getStepZ();
        int y = floor(x + inward.getStepX(), z + inward.getStepZ());
        if (y == 0 || !shoulder(x, z)) return false;
        var pieces = new ArrayList<Piece>();
        lamp.build((along, up, in, state) -> pieces.add(new Piece(new BlockPos(
                x + along * forward.getStepX() + in * inward.getStepX(), y + up,
                z + along * forward.getStepZ() + in * inward.getStepZ()), state)), forward, inward);
        for (var piece : pieces) {
            var pos = piece.pos();
            int px = pos.getX(), pz = pos.getZ(), py = pos.getY();
            if (!inside(px, pz) || protectedColumn(px, pz) || blocks.containsKey(pos.asLong())) return false;
            int road = floor(px, pz);
            if (road != 0) {
                if (py <= y + 1 || py < road + 3) return false;
            } else if (py <= y + 1) {
                if (!shoulder(px, pz) || Math.abs(naturalGround(px, pz) - y) > 2) return false;
                int previous = ground[index(px, pz)];
                if (previous != 0 && previous != y) return false;
            } else if (py <= ground(px, pz, naturalGround(px, pz))) {
                return false;
            }
        }
        for (var piece : pieces) {
            var pos = piece.pos();
            if (pos.getY() <= y + 1) ground[index(pos.getX(), pos.getZ())] = (short) y;
            blocks.put(pos.asLong(), piece.state());
        }
        return true;
    }

    private void lightLabDrives() {
        for (int z : new int[]{snow.lab.z() - 24, snow.lab.z()}) {
            for (var range : List.of(new Point(snow.labBounds.minX(), labShell.minX() - 1),
                    new Point(labShell.maxX(), snow.labBounds.maxX() - 1))) {
                var path = RaidRoutes.raster(List.of(new Point(range.x(), z), new Point(range.z(), z)));
                lightRoute(path, 4, RoadLamp.C3, null);
            }
        }
    }

    private void lightBridge(Crossing bridge) {
        var kind = bridge.kind();
        int z = bridge.west().z(), first = bridge.west().x() + 1, last = bridge.east().x() - 1;
        int spacing = switch (kind) {
            case HIGHWAY_BRIDGE -> terrain.cinder() ? 6 : 13;
            case SERVICE_BRIDGE -> terrain.cinder() ? 3 : 13;
            case FOOTBRIDGE -> terrain.cinder() ? 5 : 15;
            case FORTRESS_BRIDGE -> 5;
            default -> throw new IllegalArgumentException("Expected a bridge");
        };
        if (kind == RoadKind.FORTRESS_BRIDGE) {
            var fortress = CinderBridge.in(layout).stream().filter(it -> it.crossing().equals(bridge)).findFirst().orElseThrow();
            for (int x = first; x <= last; x += spacing) bridgeCenter(x, z, fortress);
            for (var partition : fortress.partitions()) {
                bridgeCenter(partition.x() - 1, z, fortress);
                bridgeCenter(partition.x() + 1, z, fortress);
            }
            return;
        }
        int index = 0;
        for (int x = first; x <= last; index++) {
            for (int side : new int[]{-1, 1}) {
                int rail = z + side * kind.radius;
                if (terrain.bridge(x, rail) && terrain.bridgeKind(x, rail) == kind) {
                    bridgeEdge(kind, x, terrain.walkingFloor(x, rail), rail, index);
                }
            }
            if (x == last) break;
            int step = Math.min(spacing, last - x);
            while (step > 1 && step + 2 * bridgeRise(x, x + step, z) > spacing) step--;
            x += step;
        }
    }

    private int bridgeRise(int from, int to, int z) {
        int low = terrain.walkingFloor(from, z), high = low;
        for (int x = from + 1; x <= to; x++) {
            int grade = terrain.walkingFloor(x, z);
            low = Math.min(low, grade);
            high = Math.max(high, grade);
        }
        return high - low;
    }

    private void bridgeCenter(int x, int z, CinderBridge fortress) {
        if (!terrain.bridge(x, z) || fortress.partitions().stream().anyMatch(wall -> wall.x() == x)) return;
        put(x, terrain.walkingFloor(x, z), z, Blocks.GLOWSTONE.defaultBlockState());
    }

    private void bridgeEdge(RoadKind kind, int x, int y, int z, int index) {
        switch (kind) {
            case HIGHWAY_BRIDGE -> {
                if (terrain.cinder()) {
                    boolean soul = (index & 1) == 0;
                    put(x, y + 1, z, (soul ? Blocks.SOUL_SAND : Blocks.NETHERRACK).defaultBlockState());
                    put(x, y + 2, z, (soul ? Blocks.SOUL_FIRE : Blocks.FIRE).defaultBlockState());
                } else {
                    put(x, y + 1, z, RoadLamp.copper(Blocks.COPPER_BULB));
                    put(x, y + 2, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
                }
            }
            case SERVICE_BRIDGE -> {
                put(x, y + 1, z, (terrain.cinder() ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_DEEPSLATE).defaultBlockState());
                put(x, y + 2, z, terrain.cinder()
                        ? Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, true)
                        : Blocks.SEA_LANTERN.defaultBlockState());
                if (!terrain.cinder()) put(x, y + 3, z, Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
            }
            case FOOTBRIDGE -> {
                if (terrain.cinder()) put(x, y + 1, z, CinderSurface.FOOTBRIDGE_RAIL);
                put(x, y + 2, z, (terrain.cinder() ? Blocks.SOUL_LANTERN : Blocks.LANTERN)
                        .defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
            default -> throw new IllegalArgumentException("Expected a bridge edge");
        }
    }

    private void put(int x, int y, int z, BlockState state) {
        blocks.put(BlockPos.asLong(x, y, z), state);
    }

    int ground(int x, int z, int natural) {
        int y = ground[index(x, z)];
        return y == 0 ? natural : y;
    }

    void paint(LevelChunk chunk) {
        for (var piece : chunks.getOrDefault(chunk.getPos().toLong(), List.of())) {
            var pos = piece.pos();
            ArenaSurface.set(chunk, pos.getX(), pos.getY(), pos.getZ(), piece.state());
            if (piece.state().getBlock() instanceof EntityBlock block) {
                var entity = block.newBlockEntity(pos, piece.state());
                if (entity != null) chunk.addAndRegisterBlockEntity(entity);
            }
        }
    }

    void checkLightAtEdges(ThreadedLevelLightEngine lights, ChunkPos chunk) {
        for (int i = 0; i < 16; i++) {
            checkColumn(lights, chunk.getMinBlockX() + i, chunk.getMinBlockZ());
            checkColumn(lights, chunk.getMinBlockX() + i, chunk.getMaxBlockZ());
            if (i == 0 || i == 15) continue;
            checkColumn(lights, chunk.getMinBlockX(), chunk.getMinBlockZ() + i);
            checkColumn(lights, chunk.getMaxBlockX(), chunk.getMinBlockZ() + i);
        }
    }

    private void checkColumn(ThreadedLevelLightEngine lights, int x, int z) {
        int floor = floor(x, z);
        if (floor == 0) return;
        for (int y = floor + 1; y <= floor + 6; y++) lights.checkBlock(new BlockPos(x, y, z));
    }

    private boolean shoulder(int x, int z) {
        return inside(x, z) && floor(x, z) == 0 && !protectedColumn(x, z)
                && (snow == null ? terrain.ground(x, z) > RaidTerrain.WATER : !snow.lake(x, z));
    }

    private boolean protectedColumn(int x, int z) {
        if (snow == null) return terrain.yard(x, z) || terrain.bridge(x, z)
                || (cinder != null && cinder.lampFloor(x, z) != 0);
        return snow.wall(x, z) != 0 || labShell.contains(x, z)
                || (snow.pad(x, z) && !snow.labBounds.contains(x, z));
    }

    private boolean exteriorDrive(int x, int z) {
        return snow.labDrive(x, z) && !labShell.contains(x, z);
    }

    private boolean road(int x, int z) {
        return snow == null ? terrain.road(x, z) && (!terrain.yard(x, z) || terrain.bridge(x, z))
                : snow.road(x, z) || exteriorDrive(x, z);
    }

    private int naturalGround(int x, int z) {
        return snow == null ? terrain.ground(x, z) : snow.ground(x, z);
    }

    int floor(int x, int z) {
        return inside(x, z) ? floors[index(x, z)] : 0;
    }

    List<ChunkPos> roadChunks() {
        var result = new ArrayList<ChunkPos>();
        for (int z = 0; z < edge; z += 16) {
            for (int x = 0; x < edge; x += 16) {
                if (hasRoad(x, z)) result.add(new ChunkPos(x >> 4, z >> 4));
            }
        }
        return result;
    }

    private boolean hasRoad(int firstX, int firstZ) {
        for (int z = firstZ; z < Math.min(firstZ + 16, edge); z++) {
            for (int x = firstX; x < Math.min(firstX + 16, edge); x++) {
                if (floor(x, z) != 0) return true;
            }
        }
        return false;
    }

    private boolean inside(int x, int z) {
        return x >= 0 && x < edge && z >= 0 && z < edge;
    }

    private int index(int x, int z) {
        return z * edge + x;
    }
}

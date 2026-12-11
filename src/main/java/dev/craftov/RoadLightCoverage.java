package dev.craftov;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

final class RoadLightCoverage {
    private static final int MIN_LIGHT = 5;
    private static final int FILL_LIGHT = 9;
    private static final int CHUNKS_PER_TICK = 12;
    private static final long TICK_BUDGET = 12_000_000;
    private static final long RAID_BUDGET = 2_000_000;
    private static final int RAID_WINDOW = 4;
    private static final int SPAWN_RADIUS = 3;
    private static final Direction[] NEIGHBORS = Direction.values();
    private static final BlockState FILL = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, FILL_LIGHT);

    private final ServerLevel level;
    private final RaidRoadLights roads;
    private final ArrayDeque<ChunkPos> chunks;
    private final List<Pending> pending = new ArrayList<>();
    private final Long2ByteOpenHashMap newLight = new Long2ByteOpenHashMap();
    private List<ChunkPos> focus = List.of();

    private static final class Pending {
        final ChunkPos pos;
        final CompletableFuture<ChunkResult<ChunkAccess>> chunk;
        CompletableFuture<?> lighting;

        Pending(ServerLevel level, ChunkPos pos) {
            this.pos = pos;
            chunk = ArenaPreparation.requestChunk(level, pos);
        }
    }

    RoadLightCoverage(ServerLevel level, RaidRoadLights roads, List<ChunkPos> chunks) {
        this.level = level;
        this.roads = roads;
        this.chunks = new ArrayDeque<>(chunks);
    }

    boolean step() {
        return step(Integer.MAX_VALUE, TICK_BUDGET, CHUNKS_PER_TICK, false);
    }

    boolean finishAroundSpawn(BlockPos spawn) {
        prioritize(List.of(new ChunkPos(spawn)));
        return step(SPAWN_RADIUS, TICK_BUDGET, CHUNKS_PER_TICK, false);
    }

    boolean stepDuringRaid(List<ChunkPos> players) {
        if (players.isEmpty()) return false;
        prioritize(players);
        return step(Integer.MAX_VALUE, RAID_BUDGET, RAID_WINDOW, true);
    }

    private void prioritize(List<ChunkPos> positions) {
        if (focus.equals(positions)) return;
        focus = positions;
        var sorted = new ArrayList<>(chunks);
        sorted.sort(Comparator.comparingInt(this::distance).thenComparingInt(pos -> pos.z).thenComparingInt(pos -> pos.x));
        chunks.clear();
        chunks.addAll(sorted);
    }

    private int distance(ChunkPos pos) {
        int closest = Integer.MAX_VALUE;
        for (var point : focus) {
            closest = Math.min(closest, Math.max(Math.abs(pos.x - point.x), Math.abs(pos.z - point.z)));
        }
        return closest;
    }

    private boolean step(int radius, long budget, int window, boolean live) {
        var cache = level.getChunkSource();
        long until = System.nanoTime() + budget;
        var iterator = pending.iterator();
        while (iterator.hasNext() && System.nanoTime() < until) {
            var entry = iterator.next();
            if (entry.lighting == null) {
                if (!entry.chunk.isDone()) break;
                if (entry.chunk.join().orElse(null) == null) {
                    throw new IllegalStateException("Could not load road chunk " + entry.pos);
                }
                if (fill(entry.pos, live)) {
                    entry.lighting = cache.getLightEngine().waitForPendingTasks(entry.pos.x, entry.pos.z);
                }
            }
            if (entry.lighting != null) {
                if (!entry.lighting.isDone()) continue;
                entry.lighting.join();
            }
            cache.removeRegionTicket(ArenaPreparation.PREPARING, entry.pos, 0, entry.pos);
            iterator.remove();
        }
        while (pending.size() < window && within(radius)) {
            var pos = chunks.removeFirst();
            cache.addRegionTicket(ArenaPreparation.PREPARING, pos, 0, pos);
            pending.add(new Pending(level, pos));
        }
        return pending.isEmpty() && !within(radius);
    }

    private boolean within(int radius) {
        return !chunks.isEmpty() && (radius == Integer.MAX_VALUE || distance(chunks.getFirst()) <= radius);
    }

    void close() {
        for (var entry : pending) {
            level.getChunkSource().removeRegionTicket(ArenaPreparation.PREPARING, entry.pos, 0, entry.pos);
            entry.chunk.cancel(false);
        }
        pending.clear();
    }

    private boolean fill(ChunkPos chunk, boolean live) {
        newLight.clear();
        boolean changed = false;
        for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
            for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
                int floor = roads.floor(x, z);
                if (floor == 0) continue;
                var feet = new BlockPos(x, floor + 1, z);
                if (newLight.get(feet.asLong()) >= MIN_LIGHT || level.getBrightness(LightLayer.BLOCK, feet) >= MIN_LIGHT
                        || !isWalkable(level, feet)) continue;
                var source = findOverhead(feet, chunk);
                if (source != null) {
                    level.setBlock(source, FILL, Block.UPDATE_CLIENTS);
                    spread(source, FILL_LIGHT, chunk);
                } else if (live) {
                    // Leave the walking surface intact once players can interact with it.
                    if (!level.isEmptyBlock(feet)) continue;
                    level.setBlock(feet, FILL, Block.UPDATE_CLIENTS);
                    spread(feet, FILL_LIGHT, chunk);
                } else {
                    // A two-block-high passage may have no free space above head height.
                    var paving = feet.below();
                    level.setBlock(paving, Blocks.GLOWSTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    spread(feet, Blocks.GLOWSTONE.defaultBlockState().getLightEmission() - 1, chunk);
                }
                changed = true;
            }
        }
        return changed;
    }

    static boolean isWalkable(ServerLevel level, BlockPos feet) {
        var feetState = level.getBlockState(feet);
        if (!feetState.getFluidState().isEmpty() || !feetState.getCollisionShape(level, feet).isEmpty()) return false;
        var head = feet.above();
        if (!level.getBlockState(head).getCollisionShape(level, head).isEmpty()) return false;
        var paving = feet.below();
        return !level.getBlockState(paving).getCollisionShape(level, paving).isEmpty();
    }

    private BlockPos findOverhead(BlockPos feet, ChunkPos chunk) {
        if (isOverhead(feet.above(2))) return feet.above(2);
        var visited = new LongOpenHashSet();
        var queue = new ArrayDeque<Step>();
        queue.add(new Step(feet, 0));
        visited.add(feet.asLong());
        while (!queue.isEmpty()) {
            var step = queue.removeFirst();
            if (isOverhead(step.pos())) return step.pos();
            if (step.distance() == FILL_LIGHT - MIN_LIGHT) continue;
            for (var direction : NEIGHBORS) {
                var next = step.pos().relative(direction);
                var state = loadedState(next, chunk);
                if (state != null && state.isAir() && visited.add(next.asLong())) {
                    queue.addLast(new Step(next, step.distance() + 1));
                }
            }
        }
        return null;
    }

    private boolean isOverhead(BlockPos pos) {
        int floor = roads.floor(pos.getX(), pos.getZ());
        if (floor == 0 || pos.getY() < floor + 3) return false;
        return level.isEmptyBlock(pos) && level.isEmptyBlock(pos.below()) && level.isEmptyBlock(pos.below(2));
    }

    private void spread(BlockPos source, int emission, ChunkPos chunk) {
        var queue = new ArrayDeque<Step>();
        queue.add(new Step(source, 0));
        while (!queue.isEmpty()) {
            var step = queue.removeFirst();
            long key = step.pos().asLong();
            int light = emission - step.distance();
            if (newLight.get(key) >= light) continue;
            newLight.put(key, (byte) light);
            if (light == MIN_LIGHT) continue;
            for (var direction : NEIGHBORS) {
                var next = step.pos().relative(direction);
                var state = loadedState(next, chunk);
                if (state != null && (state.isAir() || state.is(Blocks.LIGHT))) {
                    queue.addLast(new Step(next, step.distance() + 1));
                }
            }
        }
    }

    private BlockState loadedState(BlockPos pos, ChunkPos chunk) {
        // Let the vanilla engine confirm light that crosses a chunk boundary.
        return (pos.getX() >> 4) == chunk.x && (pos.getZ() >> 4) == chunk.z ? level.getBlockState(pos) : null;
    }

    private record Step(BlockPos pos, int distance) {}
}

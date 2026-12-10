package dev.craftov;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

final class RoadLightCoverage {
    private static final int MIN_LIGHT = 5;
    private static final int FILL_LIGHT = 9;
    private static final int CHUNKS_PER_TICK = 12;
    private static final long TICK_BUDGET = 12_000_000;
    private static final Direction[] NEIGHBORS = Direction.values();
    private static final BlockState FILL = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, FILL_LIGHT);

    private final ServerLevel level;
    private final RaidRoadLights roads;
    private final List<ChunkPos> chunks;
    private final List<CompletableFuture<?>> lighting = new ArrayList<>();
    private final Long2ByteOpenHashMap newLight = new Long2ByteOpenHashMap();
    private int nextChunk;

    RoadLightCoverage(ServerLevel level, RaidRoadLights roads) {
        this.level = level;
        this.roads = roads;
        chunks = roads.roadChunks();
    }

    boolean step() {
        lighting.removeIf(future -> {
            if (!future.isDone()) return false;
            future.join();
            return true;
        });
        var cache = level.getChunkSource();
        long until = System.nanoTime() + TICK_BUDGET;
        for (int i = 0; i < CHUNKS_PER_TICK && nextChunk < chunks.size() && System.nanoTime() < until; i++) {
            var pos = chunks.get(nextChunk++);
            cache.getChunk(pos.x, pos.z, true);
            if (fill(pos)) lighting.add(cache.getLightEngine().waitForPendingTasks(pos.x, pos.z));
        }
        return nextChunk == chunks.size() && lighting.isEmpty();
    }

    private boolean fill(ChunkPos chunk) {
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

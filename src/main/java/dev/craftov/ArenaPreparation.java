package dev.craftov;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

final class ArenaPreparation {
    private static final int PAINT_WINDOW = 64;
    private static final long PAINT_NANOS = 18_000_000;
    private static final TicketType<ChunkPos> PREPARING =
            TicketType.create("craftov_preparing", Comparator.comparingLong(ChunkPos::toLong));

    private record Pending(ChunkPos pos, CompletableFuture<ChunkResult<ChunkAccess>> future) {}

    private final ServerLevel level;
    private final CompletableFuture<RaidLayout.Layout> planning;
    private final List<Pending> pending = new ArrayList<>();
    private List<ChunkPos> positions;
    private RaidLayout.Layout layout;
    private ArenaSurface surface;
    private int queued;
    private int painted;

    ArenaPreparation(ServerLevel level, RaidConfig config, long seed) {
        this.level = level;
        var footprints = ArenaWorld.footprints(config);
        planning = CompletableFuture.supplyAsync(() -> RaidLayout.generate(seed, footprints), Util.backgroundExecutor());
    }

    RaidLayout.Layout step() {
        if (layout == null) {
            if (!planning.isDone()) return null;
            layout = planning.join();
            surface = new ArenaSurface(layout.terrain());
            positions = new ArrayList<>();
            for (int z = 0; z <= ArenaWorld.LAST_CHUNK; z++) {
                for (int x = 0; x <= ArenaWorld.LAST_CHUNK; x++) positions.add(new ChunkPos(x, z));
            }
        }

        var cache = level.getChunkSource();
        long until = System.nanoTime() + PAINT_NANOS;
        var iterator = pending.iterator();
        while (iterator.hasNext() && System.nanoTime() < until) {
            var entry = iterator.next();
            if (!entry.future.isDone()) continue;
            var chunk = entry.future.join().orElse(null);
            if (!(chunk instanceof LevelChunk full)) throw new IllegalStateException("Could not prepare chunk " + entry.pos);
            surface.paint(level, full);
            cache.removeRegionTicket(PREPARING, entry.pos, 0, entry.pos);
            iterator.remove();
            painted++;
        }
        while (queued < positions.size() && pending.size() < PAINT_WINDOW) {
            var position = positions.get(queued++);
            cache.addRegionTicket(PREPARING, position, 0, position);
            // This public vanilla method waits when invoked on the server thread.
            var future = CompletableFuture.supplyAsync(
                    () -> cache.getChunkFuture(position.x, position.z, ChunkStatus.FULL, true), Util.backgroundExecutor())
                    .thenCompose(result -> result);
            pending.add(new Pending(position, future));
        }
        return painted == positions.size() ? layout : null;
    }

    int percent() {
        return positions == null ? 0 : painted * 100 / positions.size();
    }

    void close() {
        planning.cancel(false);
        for (var entry : pending) {
            level.getChunkSource().removeRegionTicket(PREPARING, entry.pos, 0, entry.pos);
            entry.future.cancel(false);
        }
        pending.clear();
    }
}

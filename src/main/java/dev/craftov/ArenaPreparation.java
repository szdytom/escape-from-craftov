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

    private static final class Pending {
        final ChunkPos pos;
        final CompletableFuture<ChunkResult<ChunkAccess>> chunk;
        CompletableFuture<?> lighting;

        Pending(ChunkPos pos, CompletableFuture<ChunkResult<ChunkAccess>> chunk) {
            this.pos = pos;
            this.chunk = chunk;
        }
    }

    private final ServerLevel level;
    private final RaidDestination destination;
    private final CompletableFuture<RaidLayout.Layout> planning;
    private final List<Pending> pending = new ArrayList<>();
    private List<ChunkPos> positions;
    private RaidLayout.Layout layout;
    private ArenaSurface surface;
    private int queued;
    private int painted;

    ArenaPreparation(ServerLevel level, RaidConfig.District district, RaidDestination destination, long seed) {
        this.level = level;
        this.destination = destination;
        planning = CompletableFuture.supplyAsync(() -> switch (destination) {
            case SNOW -> SnowLayout.generate(seed);
            case CINDER -> CinderLayout.generate(seed, ArenaWorld.footprints(district));
            case YARD -> RaidLayout.generate(seed, ArenaWorld.footprints(district));
        }, Util.backgroundExecutor());
    }

    RaidLayout.Layout step() {
        if (layout == null) {
            if (!planning.isDone()) return null;
            layout = planning.join();
            surface = new ArenaSurface(layout);
            positions = new ArrayList<>();
            int last = (destination.edge - 1) >> 4;
            for (int z = 0; z <= last; z++) {
                for (int x = 0; x <= last; x++) positions.add(new ChunkPos(x, z));
            }
        }

        var cache = level.getChunkSource();
        long until = System.nanoTime() + PAINT_NANOS;
        var iterator = pending.iterator();
        while (iterator.hasNext() && System.nanoTime() < until) {
            var entry = iterator.next();
            if (entry.lighting == null) {
                if (!entry.chunk.isDone()) continue;
                var chunk = entry.chunk.join().orElse(null);
                if (!(chunk instanceof LevelChunk full)) throw new IllegalStateException("Could not prepare chunk " + entry.pos);
                surface.paint(level, full);
                // Keep the painted sections available to the light engine until it has processed them.
                entry.lighting = cache.getLightEngine().waitForPendingTasks(entry.pos.x, entry.pos.z);
            }
            if (!entry.lighting.isDone()) continue;
            entry.lighting.join();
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
            entry.chunk.cancel(false);
        }
        pending.clear();
    }
}

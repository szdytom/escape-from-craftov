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
    static final long PAINT_NANOS = 18_000_000;
    static final long BASE_NANOS = 3_000_000;
    static final TicketType<ChunkPos> PREPARING =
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
    private final RaidConfig.District district;
    private final long seed;
    private CompletableFuture<Plan> planning;
    private final List<Pending> pending = new ArrayList<>();
    private List<ChunkPos> positions;
    private RaidLayout.Layout layout;
    private ArenaSurface surface;
    private List<ChunkPos> roadChunks;
    private RaidRoadLights roads;
    private RoadLightCoverage coverage;
    private SnowArena snow;
    private int queued;
    private int painted;

    private record Plan(RaidLayout.Layout layout, ArenaSurface surface, RaidRoadLights roads,
                        List<ChunkPos> roadChunks) {}

    ArenaPreparation(ServerLevel level, RaidConfig.District district, RaidDestination destination, long seed) {
        this.level = level;
        this.district = district;
        this.destination = destination;
        this.seed = seed;
    }

    RaidLayout.Layout step() {
        return step(PAINT_NANOS, PAINT_WINDOW);
    }

    RaidLayout.Layout stepAtBase() {
        return step(BASE_NANOS, 8);
    }

    long seed() {
        return seed;
    }

    private RaidLayout.Layout step(long budget, int window) {
        if (layout == null) {
            if (planning == null) startPlanning();
            if (!planning.isDone()) return null;
            var plan = planning.join();
            planning = null;
            layout = plan.layout();
            roads = plan.roads();
            roadChunks = plan.roadChunks();
            surface = plan.surface();
            positions = new ArrayList<>();
            int last = (destination.edge - 1) >> 4;
            for (int z = 0; z <= last; z++) {
                for (int x = 0; x <= last; x++) positions.add(new ChunkPos(x, z));
            }
        }

        var cache = level.getChunkSource();
        long until = System.nanoTime() + budget;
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
        while (queued < positions.size() && pending.size() < window) {
            var position = positions.get(queued++);
            cache.addRegionTicket(PREPARING, position, 0, position);
            pending.add(new Pending(position, requestChunk(level, position)));
        }
        if (painted != positions.size()) return null;
        surface = null;
        return layout;
    }

    static CompletableFuture<ChunkResult<ChunkAccess>> requestChunk(ServerLevel level, ChunkPos pos) {
        var cache = level.getChunkSource();
        // The public vanilla method waits when invoked on the server thread.
        return CompletableFuture.supplyAsync(
                () -> cache.getChunkFuture(pos.x, pos.z, ChunkStatus.FULL, true), Util.backgroundExecutor())
                .thenCompose(result -> result);
    }

    boolean finishLighting() {
        if (coverage == null) coverage = roadCoverage();
        return coverage.step();
    }

    RoadLightCoverage roadCoverage() {
        return new RoadLightCoverage(level, roads, roadChunks);
    }

    boolean prepareStructures(SnowArena.Catalog snowCatalog, RaidConfig.Rules rules, long budget) {
        if (destination != RaidDestination.SNOW) return true;
        long until = System.nanoTime() + budget;
        if (snow == null) snow = new SnowArena(layout.snow(), snowCatalog, rules);
        return snow.prepareStructures(level, until);
    }

    SnowArena snow() {
        return snow;
    }

    private void startPlanning() {
        var catalog = ArenaCover.load(level, destination);
        var models = catalog.models();
        planning = CompletableFuture.supplyAsync(() -> {
            var layout = switch (destination) {
                case SNOW -> SnowLayout.generate(seed);
                case CINDER -> CinderLayout.generate(seed, ArenaWorld.footprints(district));
                case YARD -> RaidLayout.generate(seed, ArenaWorld.footprints(district));
            };
            var cinder = destination == RaidDestination.CINDER ? new CinderSurface(layout) : null;
            var roadLights = new RaidRoadLights(layout, cinder == null ? null : cinder.roadLights);
            var cover = new ArenaCover(layout, catalog, RaidCover.plan(destination, layout, seed, models));
            return new Plan(layout, new ArenaSurface(layout, cover, cinder, roadLights), roadLights, roadLights.roadChunks());
        }, Util.backgroundExecutor());
    }

    int percent() {
        return positions == null ? 0 : painted * 99 / positions.size();
    }

    void close() {
        if (planning != null) planning.cancel(false);
        for (var entry : pending) {
            level.getChunkSource().removeRegionTicket(PREPARING, entry.pos, 0, entry.pos);
            entry.chunk.cancel(false);
        }
        pending.clear();
        if (coverage != null) coverage.close();
    }
}

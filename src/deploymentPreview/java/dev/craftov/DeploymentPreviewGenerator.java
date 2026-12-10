package dev.craftov;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Craftov.ID)
public final class DeploymentPreviewGenerator {
    private static final boolean VERIFY_SNOW = System.getProperty("craftov.verifySnowDefense") != null;
    private static final long SEED = Long.getLong("craftov.verifySnowDefense", 42L);
    private static final List<RaidDestination> MAPS = VERIFY_SNOW ? List.of(RaidDestination.SNOW)
            : List.of(RaidDestination.values());
    private static final List<String> BOUNDS = new ArrayList<>();
    private static RaidConfig config;
    private static Manufacturing manufacturing;
    private static ServerLevel level;
    private static ArenaPreparation preparation;
    private static SnowElevatorRuntimeCheck elevatorCheck;
    private static int nextMap;
    private static int lastProgress;
    private static boolean sitePlaced;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) throws IOException {
        if (!Boolean.getBoolean("craftov.generateDeploymentPreviews")) return;
        var server = event.getServer();
        config = RaidConfig.load(server);
        manufacturing = Manufacturing.load(server, config.base());
        server.tickRateManager().setTickRate(100.0F);
        prepare(server);
    }

    private static void prepare(MinecraftServer server) {
        var destination = MAPS.get(nextMap);
        level = Objects.requireNonNull(server.getLevel(destination.dimension), "Missing " + destination.dimension.location());
        preparation = new ArenaPreparation(level, config.district(destination), destination, SEED);
        lastProgress = 0;
        sitePlaced = false;
        Craftov.LOG.info("Generating deployment preview for {} with seed {}", destination, SEED);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) throws IOException {
        if (preparation == null) return;
        var server = event.getServer();
        var destination = MAPS.get(nextMap);
        if (elevatorCheck != null) {
            if (elevatorCheck.tick()) elevatorCheck = null;
            return;
        }
        if (sitePlaced) {
            if (preparation.finishLighting()) finishMap(server, destination);
            return;
        }
        var layout = preparation.step();
        if (layout == null) {
            if (preparation.percent() >= lastProgress + 20) {
                lastProgress = preparation.percent();
                Craftov.LOG.info("Preparing {} preview: {}%", destination, lastProgress);
            }
            return;
        }
        var supplies = new ManufacturingLoot(manufacturing, TeamData.get(server.overworld()), destination, layout, SEED, Set.of());
        sitePlaced = true;
        if (destination == RaidDestination.SNOW) {
            var snow = new SnowArena(layout.snow(), SnowArena.Catalog.load(server), config.rules());
            var site = snow.assemble(level, layout, VERIFY_SNOW ? 4 : 1, false, supplies.archiveRecipes(), Set.of());
            if (VERIFY_SNOW) {
                SnowDefenseRuntimeCheck.verify(level, snow, layout.snow(), site);
                elevatorCheck = new SnowElevatorRuntimeCheck(level, layout.snow());
                return;
            }
            // mcmap renders blocks, so interior item frames are unnecessary.
        } else {
            ArenaWorld.placeSites(level, config, destination, layout, SEED, 1, ArenaWorld.ArmoryPrize.NONE,
                    List.of(), supplies, Set.of());
        }
    }

    private static void finishMap(MinecraftServer server, RaidDestination destination) throws IOException {
        preparation.close();
        preparation = null;
        level.save(null, true, false);
        int bottom = destination == RaidDestination.SNOW ? SnowLayout.BOTTOM : RaidTerrain.BEDROCK;
        int top = destination == RaidDestination.SNOW ? SnowLayout.TOP : RaidTerrain.TOP;
        BOUNDS.add("%s %d %d %d".formatted(destination.dimension.location(), destination.edge - 1, bottom, top));
        if (++nextMap < MAPS.size()) {
            prepare(server);
        } else {
            Files.write(Path.of("preview-maps.txt"), BOUNDS);
            server.halt(false);
        }
    }
}

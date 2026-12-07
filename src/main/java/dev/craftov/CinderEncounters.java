package dev.craftov;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.state.properties.BellAttachType;

import static dev.craftov.RaidEncounters.Duty;
import static dev.craftov.RaidEncounters.Encounter;

final class CinderEncounters {
    private static final int WARDEN_GROUP = -1;
    private static final int BOMBER_CHANCE = 65;

    static List<Encounter> plan(ServerLevel level, RaidConfig config, RaidLayout.Layout layout,
                                List<RaidEncounters.Post> posts, BlockPos start, List<ArenaWorld.Exit> exits,
                                Random random) {
        var encounters = new ArrayList<Encounter>();
        addWarden(config, layout.high(), start, encounters);
        for (var post : posts) {
            var modules = config.cinder().modules().get(post.building().role());
            if (modules.get(post.building().variant()).structure().getPath().endsWith("/cracked_belfry")) {
                var building = post.building();
                int center = building.size().width() / 2;
                var bell = ArenaWorld.at(building, center + 1, 1, 7);
                addSentry(level, config, post.markers(), bell, start, exits, encounters,
                        new RaidEncounters.Garrison(building.bounds(), building.y()));
            }
        }
        var bridges = CinderBridge.in(layout);
        var deepBridges = bridges.stream().filter(bridge -> bridge.deep(layout)).toList();
        var supportBridge = deepBridges.isEmpty() ? null : deepBridges.get(random.nextInt(deepBridges.size()));
        for (int i = 0; i < bridges.size(); i++) {
            var bridge = bridges.get(i);
            CinderBridgeGarrison.place(level, config, layout, bridge, start, exits, random, encounters,
                    bridge == supportBridge, i == 0 || i == bridges.size() - 1);
        }
        addBridgePosts(level, config, layout, start, exits, encounters);
        if (random.nextInt(100) < BOMBER_CHANCE) {
            addBomber(level, config, layout, start, exits, encounters, random);
        }
        return List.copyOf(encounters);
    }

    private static void addBridgePosts(ServerLevel level, RaidConfig config, RaidLayout.Layout layout, BlockPos start,
                                       List<ArenaWorld.Exit> exits, List<Encounter> encounters) {
        for (var crossing : layout.crossings()) {
            if (crossing.kind() != RaidLayout.RoadKind.HIGHWAY_BRIDGE
                    && crossing.kind() != RaidLayout.RoadKind.SERVICE_BRIDGE) continue;
            for (boolean west : new boolean[] {true, false}) {
                var loadout = !west && crossing.kind() == RaidLayout.RoadKind.HIGHWAY_BRIDGE
                        ? RaidConfig.CinderEnemy.BRIDGE_MG : RaidConfig.CinderEnemy.BRIDGE_SMG;
                var profile = config.cinderEnemies().get(loadout);
                var station = CinderBridgePost.place(level, layout, crossing, west, start, exits);
                if (station == null) {
                    Craftov.LOG.warn("No usable bridge sentry post at {} end of {}", west ? "west" : "east", crossing);
                    continue;
                }
                encounters.add(onPost(profile, Duty.BRIDGE_SENTRY, station.cover(), station.route(),
                        start, station.entrance(), station.area(), encounters.size()));
            }
        }
    }

    private static void addWarden(RaidConfig config, RaidLayout.Building fort, BlockPos start,
                                  List<Encounter> encounters) {
        int center = fort.size().width() / 2;
        var front = ArenaWorld.at(fort, center, 1, 4);
        var retreat = ArenaWorld.at(fort, center, 1, fort.size().depth() - 3);
        var bounds = fort.bounds();
        var garrison = new RaidEncounters.Garrison(bounds, fort.y());
        var frontHall = RaidLayout.Rect.between(fort.at(0, 0), fort.at(fort.size().width() - 1, 8));
        encounters.add(new Encounter(config.cinderEnemies().get(RaidConfig.CinderEnemy.FURNACE_WARDEN),
                YardGunner.Faction.SECURITY, front, List.of(front), bounds.minX(), bounds.maxX(), WARDEN_GROUP,
                start, Duty.FURNACE_WARDEN, retreat, bounds, null, garrison));
        for (int side : new int[] {-1, 1}) {
            var guard = ArenaWorld.at(fort, center + side * 4, 1, 4);
            var edge = ArenaWorld.at(fort, center + side * 4, 1, 8);
            encounters.add(new Encounter(config.cinderEnemies().get(RaidConfig.CinderEnemy.BRIDGE_GUARD),
                    YardGunner.Faction.SECURITY, guard, List.of(guard, edge), bounds.minX(), bounds.maxX(),
                    WARDEN_GROUP, start, Duty.WARDEN_ESCORT, null, frontHall, null, garrison));
        }
    }

    private static void addSentry(ServerLevel level, RaidConfig config, List<BlockPos> candidates, BlockPos bell,
                                  BlockPos start, List<ArenaWorld.Exit> exits, List<Encounter> encounters,
                                  RaidEncounters.Garrison garrison) {
        if (!available(level, bell, start, exits, encounters)) return;
        var spawn = candidates.stream().filter(pos -> pos.distSqr(bell) >= 16 && pos.distSqr(bell) <= 196)
                .filter(pos -> available(level, pos, start, exits, encounters)).findFirst().orElse(null);
        if (spawn == null) return;
        level.setBlock(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR),
                Block.UPDATE_CLIENTS);
        encounters.add(new Encounter(config.cinderEnemies().get(RaidConfig.CinderEnemy.BELL_SENTRY),
                RaidEncounters.faction(RaidLayout.district(spawn.getX())), spawn, List.of(spawn), 0, ArenaWorld.EDGE,
                -2 - encounters.size(), start, Duty.BELL_SENTRY, bell, null, null, garrison));
    }

    private static void addBomber(ServerLevel level, RaidConfig config, RaidLayout.Layout layout, BlockPos start,
                                  List<ArenaWorld.Exit> exits, List<Encounter> encounters, Random random) {
        for (int attempt = 0; attempt < 512; attempt++) {
            int x = random.nextInt(6, ArenaWorld.EDGE - 6);
            int z = random.nextInt(6, ArenaWorld.EDGE - 6);
            if (layout.terrain().bridge(x, z) || layout.terrain().walkingFloor(x, z) <= RaidTerrain.WATER) continue;
            var spawn = ArenaWorld.deckPosition(layout, x, z);
            if (!available(level, spawn, start, exits, encounters)) continue;
            var route = new ArrayList<BlockPos>();
            route.add(spawn);
            for (var offset : List.of(spawn.east(6), spawn.west(6), spawn.north(6), spawn.south(6))) {
                var point = ArenaWorld.deckPosition(layout, offset.getX(), offset.getZ());
                if (point.distSqr(spawn) <= 64 && available(level, point, start, exits, encounters)) route.add(point);
            }
            encounters.add(new Encounter(config.cinderEnemies().get(RaidConfig.CinderEnemy.BOMBER),
                    YardGunner.Faction.BOMBERS, spawn, List.copyOf(route), 0, ArenaWorld.EDGE, -100, start,
                    Duty.BOMBER, null, null));
            return;
        }
    }

    private static Encounter onPost(RaidConfig.Enemy profile, Duty duty, BlockPos spawn,
                                    List<BlockPos> route, BlockPos start, BlockPos objective,
                                    RaidLayout.Rect movementArea, int index) {
        return new Encounter(profile, RaidEncounters.faction(RaidLayout.district(spawn.getX())),
                spawn, route, 0, ArenaWorld.EDGE, -2 - index, start, duty, objective, movementArea);
    }

    private static boolean available(ServerLevel level, BlockPos point, BlockPos start, List<ArenaWorld.Exit> exits,
                                     List<Encounter> encounters) {
        return RaidEncounters.allowed(point, start, exits) && RaidEncounters.isWalkable(level, point)
                && encounters.stream().noneMatch(encounter -> encounter.pos().distSqr(point) < 9);
    }
}

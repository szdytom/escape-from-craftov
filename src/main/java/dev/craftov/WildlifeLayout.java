package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;

import static dev.craftov.RaidTerrain.WATER;

final class WildlifeLayout {
    enum Species {
        SHEEP, COW, PIG, CHICKEN, CAT, RABBIT, FOX, FROG, SALMON, SQUID, STRIDER, GOAT, POLAR_BEAR;

        boolean aquatic() { return this == SALMON || this == SQUID; }
    }

    record Group(Species species, BlockPos anchor, int size) {}

    private final Random random;
    private final List<Group> groups = new ArrayList<>();

    private WildlifeLayout(long seed) { random = new Random(seed ^ 0x48ef8b19c64d1b4fL); }

    static List<Group> plan(RaidDestination destination, RaidLayout.Layout layout, long seed) {
        var plan = new WildlifeLayout(seed);
        switch (destination) {
            case YARD -> plan.yard(layout);
            case CINDER -> plan.cinder(layout.terrain());
            case SNOW -> plan.snow(layout.snow());
        }
        return List.copyOf(plan.groups);
    }

    private void yard(RaidLayout.Layout layout) {
        var terrain = layout.terrain();
        var salmon = new ArrayList<BlockPos>();
        var footbridgeSalmon = new ArrayList<BlockPos>();
        var squid = new ArrayList<BlockPos>();
        var frogs = new ArrayList<BlockPos>();
        for (int z = 40; z < RaidLayout.EDGE - 40; z += 7) {
            int center = terrain.river(z);
            boolean nearCrossing = false;
            boolean nearFootbridge = false;
            for (var crossing : layout.crossings()) {
                int distance = Math.abs(crossing.west().z() - z);
                if (distance <= 100) nearCrossing = true;
                if (distance >= 10 && distance <= 32 && crossing.kind() == RaidLayout.RoadKind.FOOTBRIDGE) nearFootbridge = true;
            }
            if (!nearCrossing) continue;
            for (int x = center - 35; x <= center + 35; x += 3) {
                if (terrain.road(x, z) || terrain.yard(x, z)) continue;
                int floor = terrain.ground(x, z);
                if (floor <= WATER - 4) {
                    var point = new BlockPos(x, WATER - 1, z);
                    salmon.add(point);
                    if (nearFootbridge) footbridgeSalmon.add(point);
                }
                if (floor <= WATER - 5) squid.add(new BlockPos(x, WATER - 2, z));
                if (floor >= WATER && floor <= WATER + 3) frogs.add(new BlockPos(x, floor + 1, z));
            }
        }
        add(Species.SALMON, footbridgeSalmon, 1, 3, 5, 65);
        add(Species.SALMON, salmon, 3 - groups.size(), 3, 5, 65);
        add(Species.FROG, frogs, 3, 2, 3, 55);
        if (random.nextInt(4) != 0) add(Species.SQUID, squid, 2, 1, 2, 42);

        var excluded = new ArrayList<RaidLayout.Rect>();
        layout.buildings().forEach(building -> excluded.add(building.bounds().expand(4)));
        layout.parcels().forEach(parcel -> excluded.add(parcel.bounds().expand(4)));
        layout.exits().forEach(exit -> excluded.add(exit.bounds().expand(20)));
        excluded.add(layout.start().bounds().expand(28));
        excluded.add(layout.high().bounds().expand(8));
        excluded.add(layout.traderCamp().bounds().expand(8));
        var meadow = new ArrayList<BlockPos>();
        var woods = new ArrayList<BlockPos>();
        var homes = new ArrayList<BlockPos>();
        for (int z = 20; z < RaidLayout.EDGE - 20; z += 7) {
            for (int x = 20; x < RaidLayout.EDGE - 20; x += 7) {
                if (terrain.ground(x, z) <= WATER + 2 || terrain.road(x, z) || terrain.yard(x, z)
                        || contains(excluded, x, z)) continue;
                var point = new BlockPos(x, terrain.ground(x, z) + 1, z);
                var surface = terrain.surface(x, z);
                if (surface == RaidTerrain.Surface.MEADOW && nearRoad(terrain, x, z)) meadow.add(point);
                if ((surface == RaidTerrain.Surface.FOREST || surface == RaidTerrain.Surface.SCRUB)
                        && nearRoad(terrain, x, z)) woods.add(point);
                if (RaidLayout.district(x) == RaidLayout.Role.SERVICE && nearServiceBuilding(layout, x, z)) homes.add(point);
            }
        }
        var land = new EnumMap<Species, List<BlockPos>>(Species.class);
        land.put(Species.SHEEP, meadow);
        land.put(Species.COW, meadow);
        land.put(Species.PIG, woods);
        land.put(Species.RABBIT, woods);
        land.put(Species.FOX, woods);
        land.put(Species.CHICKEN, homes);
        land.put(Species.CAT, homes);
        var pool = new ArrayList<>(land.keySet());
        Collections.shuffle(pool, random);
        for (var species : pool.subList(0, random.nextInt(5, 8))) {
            boolean solitary = species == Species.FOX || species == Species.CAT;
            add(species, land.get(species), 2, solitary ? 1 : 2, solitary ? 1 : 3, 45);
        }
    }

    private static boolean nearRoad(RaidTerrain terrain, int x, int z) {
        return terrain.road(x + 16, z) || terrain.road(x - 16, z)
                || terrain.road(x, z + 16) || terrain.road(x, z - 16)
                || terrain.road(x + 19, z + 19) || terrain.road(x - 19, z - 19);
    }

    private static boolean nearServiceBuilding(RaidLayout.Layout layout, int x, int z) {
        for (var building : layout.buildings()) {
            if (building.role() == RaidLayout.Role.SERVICE && building.bounds().expand(22).contains(x, z)) return true;
        }
        return false;
    }

    private void cinder(RaidTerrain terrain) {
        for (int river = 0; river < 2; river++) {
            var channel = new ArrayList<BlockPos>();
            for (int z = 66; z < RaidLayout.EDGE - 66; z += 9) {
                int center = river == 0 ? terrain.river(z) : terrain.ridge(z);
                for (int x = center - 15; x <= center + 15; x += 5) {
                    if (terrain.lava(x, z) && !terrain.road(x, z) && terrain.ground(x, z) < WATER - 1) {
                        channel.add(new BlockPos(x, WATER + 1, z));
                    }
                }
            }
            add(Species.STRIDER, channel, 1, 1, 2, 90);
        }
    }

    private void snow(SnowLayout layout) {
        var shore = new ArrayList<BlockPos>();
        var woods = new ArrayList<BlockPos>();
        var slopes = new ArrayList<BlockPos>();
        var excluded = new ArrayList<RaidLayout.Rect>();
        excluded.add(SnowLayout.OUTER.expand(18));
        layout.outposts.forEach(module -> excluded.add(module.bounds().expand(12)));
        layout.service.forEach(module -> excluded.add(module.bounds().expand(12)));
        layout.stations.forEach(station -> excluded.add(station.headhouse().bounds().expand(28)));
        SnowLayout.EXITS.forEach(exit -> excluded.add(SnowLayout.entry(exit).bounds().expand(24)));
        excluded.add(SnowLayout.entry(SnowLayout.START).bounds().expand(30));
        for (int z = 28; z < SnowLayout.EDGE - 28; z += 9) {
            for (int x = 28; x < SnowLayout.EDGE - 28; x += 9) {
                if (layout.road(x, z) || layout.pad(x, z) || layout.lake(x, z) || layout.peak(x, z)
                        || contains(excluded, x, z)) continue;
                var pos = new BlockPos(x, layout.ground(x, z) + 1, z);
                var point = new RaidLayout.Point(x, z);
                if (layout.lake(x + 13, z) || layout.lake(x - 13, z)
                        || layout.lake(x, z + 13) || layout.lake(x, z - 13)) shore.add(pos);
                if (layout.features.stream().anyMatch(feature -> feature.tree() && feature.center().distanceSquared(point) < 18 * 18)) {
                    woods.add(pos);
                }
                if (layout.peak(x + 16, z) || layout.peak(x - 16, z)
                        || layout.peak(x, z + 16) || layout.peak(x, z - 16)) slopes.add(pos);
            }
        }
        add(Species.POLAR_BEAR, shore, random.nextInt(1, 3), 1, 1, 104);
        add(Species.RABBIT, shore, 2, 2, 3, 42);
        add(Species.RABBIT, woods, 3, 2, 3, 55);
        add(Species.FOX, woods, 3, 1, 1, 62);
        add(Species.GOAT, slopes, 3, 2, 3, 70);
        for (var opening : layout.lakeOpenings) {
            groups.add(new Group(Species.SALMON, new BlockPos(opening.x(), SnowLayout.LAKE_HEIGHT - 2, opening.z()),
                    random.nextInt(3, 6)));
        }
    }

    private static boolean contains(List<RaidLayout.Rect> excluded, int x, int z) {
        for (var bounds : excluded) if (bounds.contains(x, z)) return true;
        return false;
    }

    private void add(Species species, List<BlockPos> candidates, int count, int minSize, int maxSize, int spacing) {
        Collections.shuffle(candidates, random);
        int remaining = count;
        for (var pos : candidates) {
            if (groups.stream().anyMatch(group -> group.anchor.closerThan(pos, group.species == species ? spacing : 19))) continue;
            groups.add(new Group(species, pos, random.nextInt(minSize, maxSize + 1)));
            if (--remaining == 0) return;
        }
    }
}

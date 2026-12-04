package dev.craftov;

import dev.craftov.SnowLayout.Module;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static dev.craftov.SnowLayout.*;

public final class SnowLayoutCheck {
    public static void main(String[] args) {
        var stationPositions = List.of(new HashSet<RaidLayout.Point>(), new HashSet<RaidLayout.Point>(),
                new HashSet<RaidLayout.Point>());
        var compositions = new HashSet<List<Module>>();
        var potCounts = new HashSet<Integer>();
        for (long i = 0; i < 128; i++) {
            long seed = (i % 2 == 0 ? i : -i) * 0x9E3779B97F4A7C15L;
            var layout = SnowLayout.generate(seed);
            var snow = layout.snow();
            var sites = new ArrayList<>(snow.outposts);
            snow.stations.forEach(station -> sites.add(station.headhouse()));
            sites.add(SnowLayout.entry(START));
            EXITS.forEach(exit -> sites.add(SnowLayout.entry(exit)));
            var connected = connectedRoads(snow);
            for (int index = 0; index < sites.size(); index++) {
                var site = sites.get(index);
                var bounds = site.bounds();
                require(inBounds(bounds.minX(), bounds.minZ()) && inBounds(bounds.maxX() - 1, bounds.maxZ() - 1),
                        seed, "Site outside map " + site);
                require(!bounds.overlaps(OUTER), seed, "Site intersects outer laboratory " + site);
                require(connected[site.door().z() * EDGE + site.door().x()], seed, "Road misses doorway " + site);
                for (var other : sites.subList(index + 1, sites.size())) {
                    require(!bounds.overlaps(other.bounds()), seed, "Site collision " + site + " with " + other);
                }
            }
            require(snow.crateCount() >= 500 && snow.crateCount() <= 550, seed, "Incorrect number of container markers");
            require(snow.traps.size() >= 14 && snow.traps.size() <= 20, seed, "Incorrect number of traps");
            require(snow.rooms.size() >= 12 && snow.rooms.size() <= 16, seed, "Incorrect number of rooms");
            require(snow.rooms.getFirst().model() == Model.CONTAINMENT, seed, "Missing Boss room");
            for (int index = 0; index < snow.rooms.size(); index++) {
                var room = snow.rooms.get(index);
                var bounds = room.bounds();
                var link = snow.links.get(index);
                require(INNER.contains(bounds.minX(), bounds.minZ()) && INNER.contains(bounds.maxX() - 1, bounds.maxZ() - 1),
                        seed, "Room outside inner walls " + room);
                require(link.first().equals(room.door().step(room.front(), 1)) && link.floor() == room.floor(),
                        seed, "Corridor misses room " + room);
                for (var other : snow.rooms.subList(index + 1, snow.rooms.size())) {
                    require(room.floor() != other.floor() || !bounds.overlaps(other.bounds()), seed, "Room collision " + room);
                }
            }
            for (var link : snow.sideLinks) {
                require(link.first().z() == link.second().z() && link.second().x() - link.first().x() == 3
                        && snow.rooms.stream().anyMatch(room -> room.floor() == link.floor()
                                && room.bounds().contains(link.first().x(), link.first().z()))
                        && snow.rooms.stream().anyMatch(room -> room.floor() == link.floor()
                                && room.bounds().contains(link.second().x(), link.second().z())), seed,
                        "Side corridor misses adjacent rooms " + link);
            }
            require(snow.peak(snow.peaks.getFirst().center().x(), snow.peaks.getFirst().center().z()), seed, "Missing peak");
            require(snow.lake(232, 342), seed, "Missing lake");
            checkWildlife(layout, seed);
            potCounts.add(RaidLayoutCheck.checkPots(RaidDestination.SNOW, layout, seed));
            for (int index = 0; index < snow.stations.size(); index++) {
                var station = snow.stations.get(index);
                stationPositions.get(index).add(station.track());
                for (int d = -14; d <= 14; d++) {
                    var rail = station.track().step(station.travel(), d);
                    require(snow.railDistance(rail.x(), rail.z()) == 0, seed, "Platform misses railway " + station);
                }
            }
            require(snow.railDistance(snow.track.minX() - 2, snow.track.minZ() - 2) == 2,
                    seed, "Tunnel loses walking clearance at corner");
            compositions.add(snow.rooms);
            if (i % 16 == 0) {
                var repeat = SnowLayout.generate(seed).snow();
                require(snow.rooms.equals(repeat.rooms) && snow.stations.equals(repeat.stations)
                        && snow.traps.equals(repeat.traps) && snow.outposts.equals(repeat.outposts), seed, "Layout is not deterministic");
            }
        }
        require(stationPositions.stream().allMatch(positions -> positions.size() >= 4), 0, "Station location never varied");
        require(compositions.size() == 128, 0, "Laboratory composition did not vary");
        require(potCounts.size() > 10, 0, "Pot counts did not vary enough");
        System.out.println("Validated 128 Frostfield layouts, laboratory corridors, station sites, hazards, crate budgets, wildlife habitats and pot groups.");
    }

    private static void checkWildlife(RaidLayout.Layout layout, long seed) {
        var groups = WildlifeLayout.plan(RaidDestination.SNOW, layout, seed);
        var snow = layout.snow();
        require(groups.stream().map(WildlifeLayout.Group::species).distinct().count() == 5, seed, "Frostfield species missing");
        long bears = groups.stream().filter(group -> group.species() == WildlifeLayout.Species.POLAR_BEAR).count();
        require(bears >= 1 && bears <= 2, seed, "Wrong number of bears: " + bears);
        for (var opening : snow.lakeOpenings) {
            require(snow.lake(opening.x(), opening.z()) && snow.lakeOpening(opening.x(), opening.z()), seed, "Dry lake opening");
            require(groups.stream().anyMatch(group -> group.species() == WildlifeLayout.Species.SALMON
                    && group.anchor().getX() == opening.x() && group.anchor().getZ() == opening.z()), seed, "Opening has no salmon");
        }
        for (var group : groups) {
            var pos = group.anchor();
            if (group.species().aquatic()) continue;
            require(!snow.lake(pos.getX(), pos.getZ()) && !snow.road(pos.getX(), pos.getZ())
                    && !snow.pad(pos.getX(), pos.getZ()) && !snow.peak(pos.getX(), pos.getZ()), seed,
                    "Land wildlife overlaps a landmark: " + group);
        }
    }

    private static boolean[] connectedRoads(SnowLayout snow) {
        var visited = new boolean[EDGE * EDGE];
        var pending = new ArrayDeque<Integer>();
        int start = START.z() * EDGE + START.x();
        visited[start] = true;
        pending.add(start);
        while (!pending.isEmpty()) {
            int point = pending.removeFirst();
            int x = point % EDGE;
            int z = point / EDGE;
            for (var direction : RaidLayout.Facing.values()) {
                int xx = x + direction.dx;
                int zz = z + direction.dz;
                if (!inBounds(xx, zz) || !snow.road(xx, zz)) continue;
                int next = zz * EDGE + xx;
                if (visited[next]) continue;
                visited[next] = true;
                pending.add(next);
            }
        }
        return visited;
    }

    private static void require(boolean pass, long seed, String description) {
        if (!pass) throw new AssertionError("Seed " + seed + ": " + description);
    }
}

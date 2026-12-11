package dev.craftov;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

import static dev.craftov.RaidLayout.*;
import static dev.craftov.SnowLayout.LAKE_HEIGHT;

final class SnowIceTrack {
    static final int SIZE = 19;
    private static final int MID = SIZE / 2;
    private static final Point GRID_START = new Point(2, 0);
    private static final BlockPos PIVOT = new BlockPos(MID, 0, MID);

    enum Piece { START, STRAIGHT, BOOST, LEFT_BEND, RIGHT_BEND, PADDOCK }

    record Tile(Piece piece, Point cell, Facing rotation) {
        Point origin(Point corner) {
            return new Point(corner.x() + cell.x() * SIZE, corner.z() + cell.z() * SIZE);
        }

        Rect bounds(Point corner) {
            var origin = origin(corner);
            return new Rect(origin.x(), origin.z(), origin.x() + SIZE, origin.z() + SIZE);
        }

        void place(ServerLevel level, Point corner, RandomSource random) {
            var at = origin(corner);
            var settings = new StructurePlaceSettings().setRotation(ArenaWorld.rotation(rotation))
                    .setRotationPivot(PIVOT).setRandom(random).setIgnoreEntities(true);
            ArenaWorld.place(level, Craftov.id("snow/ice_track/" + piece.name().toLowerCase(Locale.ROOT)),
                    new BlockPos(at.x(), LAKE_HEIGHT, at.z()), settings, random);
        }
    }

    record Plan(Point corner, List<Tile> tiles) {
        Rect entrance() {
            return tiles.getLast().bounds(corner);
        }

        List<BlockPos> boatGrid() {
            var start = new Point(corner.x() + GRID_START.x() * SIZE, corner.z());
            return List.of(new BlockPos(start.x() + 3, LAKE_HEIGHT + 1, start.z() + 6),
                    new BlockPos(start.x() + 3, LAKE_HEIGHT + 1, start.z() + 11),
                    new BlockPos(start.x() + 7, LAKE_HEIGHT + 1, start.z() + 6),
                    new BlockPos(start.x() + 7, LAKE_HEIGHT + 1, start.z() + 11));
        }

        void spawnBoats(ServerLevel level, Predicate<Boat> add) {
            for (var point : boatGrid()) {
                var boat = EntityType.BOAT.create(level);
                if (boat == null) throw new IllegalStateException("Could not create an ice track boat");
                boat.setVariant(Boat.Type.SPRUCE);
                boat.moveTo(point.getX() + 0.5, point.getY(), point.getZ() + 0.5, -90, 0);
                if (!add.test(boat)) throw new IllegalStateException("Could not place ice track boat at " + point);
            }
        }
    }

    static Plan plan(SnowLayout layout) {
        var tiles = course(layout.seed);
        var shape = new Rect(tiles.stream().mapToInt(tile -> tile.cell.x()).min().orElseThrow() * SIZE, -SIZE,
                (tiles.stream().mapToInt(tile -> tile.cell.x()).max().orElseThrow() + 1) * SIZE,
                (tiles.stream().mapToInt(tile -> tile.cell.z()).max().orElseThrow() + 1) * SIZE);
        var lake = layout.lakeCenter();
        var desired = new Point(lake.x() + 80 - (shape.minX() + shape.maxX()) / 2,
                lake.z() - (shape.minZ() + shape.maxZ()) / 2);
        for (int radius = 0; radius <= 36; radius += 3) {
            for (int z = -radius; z <= radius; z += 3) {
                for (int x = -radius; x <= radius; x += 3) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                    var corner = new Point(desired.x() + x, desired.z() + z);
                    if (tiles.stream().allMatch(tile -> fits(layout, tile.bounds(corner).expand(1)))) {
                        return new Plan(corner, tiles);
                    }
                }
            }
        }
        throw new UnusableLayout("No lake ice parcel for the Frostfield ice track");
    }

    private static boolean fits(SnowLayout layout, Rect tile) {
        for (int z = tile.minZ(); z < tile.maxZ(); z++) {
            for (int x = tile.minX(); x < tile.maxX(); x++) {
                if (!SnowLayout.inBounds(x, z) || layout.region(x, z) != 0 || layout.wall(x, z) != 0
                        || !layout.terrainLake(x, z) || !layout.lake(x, z) || layout.lakeOpening(x, z)
                        || layout.waterfront(x, z) != 0 || layout.apron(x, z) != 0) return false;
            }
        }
        return true;
    }

    static List<Tile> course(long seed) {
        var random = new Random(seed ^ 0x621de3471b85fa29L);
        int west = random.nextInt(2);
        int east = random.nextInt(3, 5);
        var path = new ArrayList<Point>();
        for (int x = west; x <= east; x++) path.add(new Point(x, 0));
        int depth = random.nextInt(2, 4);
        for (int z = 1; z <= depth; z++) path.add(new Point(east, z));
        // Walk west along the far side of the circuit, inserting a chicane when two depths differ.
        for (int x = east - 1; x >= west; x--) {
            path.add(new Point(x, depth));
            if (x == west) break;
            int next = random.nextInt(2, 4);
            if (depth != next) path.add(new Point(x, next));
            depth = next;
        }
        for (int z = depth - 1; z > 0; z--) path.add(new Point(west, z));

        var tiles = new ArrayList<Tile>();
        var straights = new ArrayList<Integer>();
        for (int i = 0; i < path.size(); i++) {
            var point = path.get(i);
            var incoming = direction(path.get(Math.floorMod(i - 1, path.size())), point);
            var outgoing = direction(point, path.get((i + 1) % path.size()));
            var rotation = Facing.values()[Math.floorMod(incoming.ordinal() - Facing.EAST.ordinal(), 4)];
            Piece piece;
            if (point.equals(GRID_START)) {
                piece = Piece.START;
            } else if (incoming == outgoing) {
                straights.add(i);
                piece = Piece.STRAIGHT;
            } else {
                piece = outgoing.ordinal() == (incoming.ordinal() + 1) % 4 ? Piece.RIGHT_BEND : Piece.LEFT_BEND;
            }
            tiles.add(new Tile(piece, point, rotation));
        }
        int boost = straights.get(random.nextInt(straights.size()));
        var straight = tiles.get(boost);
        tiles.set(boost, new Tile(Piece.BOOST, straight.cell, straight.rotation));
        tiles.add(new Tile(Piece.PADDOCK, GRID_START.step(Facing.NORTH, 1), Facing.NORTH));
        return List.copyOf(tiles);
    }

    private static Facing direction(Point from, Point to) {
        for (var facing : Facing.values()) {
            if (from.step(facing, 1).equals(to)) return facing;
        }
        throw new IllegalArgumentException("Nonadjacent ice track cells: " + from + " and " + to);
    }
}

package dev.craftov;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static dev.craftov.RaidLayout.*;

final class SnowLaboratory {
    static final int WIDTH = 109;
    static final int DEPTH = 129;
    static final int AXIS = DEPTH / 2;
    static final int CLEAR_HEIGHT = 9;
    static final int CEILING_OFFSET = CLEAR_HEIGHT + 1;
    static final int LEVEL_STEP = CEILING_OFFSET + 1;
    static final int BASEMENT = -LEVEL_STEP;
    static final int UPPER = LEVEL_STEP;
    static final int ROOF = 2 * LEVEL_STEP;
    static final int ELEVATOR_PIT_DEPTH = 7;
    static final int COURT_DOOR = 44;
    static final int LIGHT_SPACING = 3;
    static final int CEILING_LIGHT_PITCH = 5;
    private static final int PITCH = 10;

    static final Rect COURT = new Rect(25, 40, 93, 89);
    static final Rect BRIDGE = new Rect(10, 59, 15, 70);
    static final Rect TERRACE = new Rect(30, 30, 90, 40);
    private static final Rect NORTH = new Rect(0, 0, WIDTH, 40);
    private static final Rect EAST = new Rect(93, 40, WIDTH, 89);
    private static final Rect WEST = new Rect(0, 40, 25, 59);
    private static final Rect LOWER = new Rect(0, 37, 101, 92);
    private static final Rect PAVILION = new Rect(30, 15, 70, 30);
    private static final Rect MAIN = new Rect(70, 15, 79, 34);
    private static final Rect WEST_ACCESS = new Rect(16, 50, 25, 59);
    private static final List<Rect> GROUND = List.of(NORTH, mirror(NORTH), EAST, WEST, mirror(WEST));

    enum Use { EMPTY, CORNER, SAMPLE, COMMAND, ELEVATOR, SPIRAL, MAIN, UPPER, SMALL_LIBRARY, DINING_HALL }

    record Room(Rect bounds, Facing facing, Point door, Use use) {
        boolean hasRoomGuards() {
            return switch (use) {
                case ELEVATOR, SPIRAL, MAIN, UPPER -> false;
                default -> true;
            };
        }

        boolean square(int cells) {
            int size = PITCH * cells - 1;
            return bounds.maxX() - bounds.minX() == size && bounds.maxZ() - bounds.minZ() == size;
        }

        Point center() {
            return new Point((bounds.minX() + bounds.maxX()) / 2, (bounds.minZ() + bounds.maxZ()) / 2);
        }

        List<Aisle> ceilingPairs() {
            int width = bounds.maxX() - bounds.minX();
            int depth = bounds.maxZ() - bounds.minZ();
            var direction = width >= depth ? Facing.EAST : Facing.SOUTH;
            int radius = (Math.max(width, depth) - 3) / 2;
            return new Aisle(center().step(direction, -radius), center().step(direction, radius)).ceilingPairs();
        }

        Room mirror() {
            var mirrored = SnowLaboratory.mirror(bounds);
            var direction = facing.dx == 0 ? facing.opposite() : facing;
            return new Room(mirrored, direction, new Point(door.x(), DEPTH - 1 - door.z()), use);
        }
    }

    record Storey(int floor, List<Rect> deck, List<Room> rooms) {
        boolean contains(int x, int z) {
            for (var area : deck) if (area.contains(x, z)) return true;
            return false;
        }

        boolean isInterior(Room room) {
            for (var side : Facing.values()) {
                if (hasExteriorWall(room, side)) return false;
            }
            return true;
        }

        boolean hasExteriorWall(Room room, Facing side) {
            var box = room.bounds();
            if (side.dx == 0) {
                int z = side == Facing.NORTH ? box.minZ() - 1 : box.maxZ();
                for (int x = box.minX(); x < box.maxX(); x++) {
                    if (!contains(x, z)) return true;
                }
            } else {
                int x = side == Facing.WEST ? box.minX() - 1 : box.maxX();
                for (int z = box.minZ(); z < box.maxZ(); z++) {
                    if (!contains(x, z)) return true;
                }
            }
            return false;
        }
    }

    record Plan(List<Storey> storeys) {
        Room room(Use use) {
            return storeys.stream().flatMap(storey -> storey.rooms.stream())
                    .filter(room -> room.use == use).findFirst().orElseThrow();
        }

        boolean inside(int x, double y, int z) {
            for (var storey : storeys) {
                int top = storey.floor + LEVEL_STEP;
                if (y >= storey.floor && y < top && storey.contains(x, z)) return true;
            }
            return false;
        }
    }

    private record Cells(int x, int z, int columns, int rows) {
        Rect bounds(int originX, int originZ) {
            int left = originX + x * PITCH;
            int front = originZ + z * PITCH;
            return new Rect(left, front, left + columns * PITCH - 1, front + rows * PITCH - 1);
        }
    }

    static Plan plan(long seed) {
        int stairs = new Random(seed ^ 0x59f2851fL).nextBoolean() ? 2 : 4;
        var upperRoom = new Cells(stairs, 0, 2, 1);
        var ground = surface(new Random(seed ^ 0x937f211bL), 0, null);
        var upper = surface(new Random(seed ^ 0x193f291fL), UPPER, upperRoom);
        var rooms = new Random(seed ^ 0x5a35cbd1L);
        if (rooms.nextBoolean()) {
            var furnished = smallLibrary(ground, rooms);
            if (furnished == ground) upper = smallLibrary(upper, rooms);
            ground = furnished;
        } else {
            var furnished = smallLibrary(upper, rooms);
            if (furnished == upper) ground = smallLibrary(ground, rooms);
            upper = furnished;
        }
        return new Plan(List.of(lower(new Random(seed ^ 0x436df077L)), ground, upper, roof(upperRoom)));
    }

    private static Storey smallLibrary(Storey storey, Random random) {
        var candidates = storey.rooms().stream()
                .filter(room -> room.use() == Use.EMPTY && room.square(1) && storey.isInterior(room))
                .toList();
        return furnish(storey, candidates, Use.SMALL_LIBRARY, random);
    }

    private static Storey furnish(Storey storey, List<Room> candidates, Use use, Random random) {
        if (candidates.isEmpty()) return storey;
        var chosen = candidates.get(random.nextInt(candidates.size()));
        var rooms = new ArrayList<>(storey.rooms());
        rooms.set(rooms.indexOf(chosen), new Room(chosen.bounds(), chosen.facing(), chosen.door(), use));
        return new Storey(storey.floor(), storey.deck(), List.copyOf(rooms));
    }

    private static Storey surface(Random random, int floor, Cells upperRoom) {
        var rooms = new ArrayList<Room>();
        strip(rooms, random, 0, 0, 10, 1, Facing.SOUTH, true);
        var corner = new Rect(100, 0, WIDTH, 19);
        pair(rooms, new Room(corner, Facing.WEST, new Point(99, 12), Use.CORNER));
        strip(rooms, random, 100, 20, 1, 4, Facing.WEST, true);
        if (floor == UPPER) {
            rooms.add(room(new Rect(100, 60, WIDTH, 69), Facing.WEST, Use.EMPTY));
        }
        strip(rooms, random, 0, 40, 1, 2, Facing.EAST, true);
        pair(rooms, room(new Rect(16, 40, 25, 49), Facing.WEST, Use.EMPTY));
        rooms.add(room(WEST_ACCESS, Facing.WEST, Use.ELEVATOR));
        rooms.add(room(mirror(WEST_ACCESS), Facing.WEST, Use.SPIRAL));
        pair(rooms, room(MAIN, Facing.SOUTH, Use.MAIN));

        var special = floor == 0 ? new Cells(random.nextInt(5), 0, 2, 2) : upperRoom;
        if (floor == 0) {
            var sample = room(special.bounds(10, 15), Facing.SOUTH, Use.SAMPLE);
            rooms.add(sample);
            rooms.add(room(mirror(sample.bounds), Facing.NORTH, Use.COMMAND));
        } else {
            pair(rooms, room(special.bounds(10, 15), Facing.NORTH, Use.UPPER));
        }
        for (var cell : pack(random, 8, 2, List.of(new Cells(6, 0, 1, 2), special))) {
            var face = cell.z == 0 && cell.rows == 1 ? Facing.NORTH : Facing.SOUTH;
            pair(rooms, room(cell.bounds(10, 15), face, Use.EMPTY));
        }
        var deck = new ArrayList<>(GROUND);
        if (floor == UPPER) deck.add(BRIDGE);
        return new Storey(floor, List.copyOf(deck), List.copyOf(rooms));
    }

    private static Storey lower(Random random) {
        var rooms = new ArrayList<Room>();
        for (boolean south : List.of(false, true)) {
            var branch = new ArrayList<Room>();
            for (var cell : pack(random, 7, 2, List.of())) {
                var face = cell.z == 0 && cell.rows == 1 ? Facing.NORTH : Facing.SOUTH;
                // Leave the same one-block partition beside the west access room.
                branch.add(room(cell.bounds(WEST_ACCESS.maxX() + 1, 42), face, Use.EMPTY));
            }
            strip(branch, random, 0, 40, 1, 2, Facing.EAST, false);
            branch.add(room(new Rect(16, 40, 25, 49), Facing.WEST, Use.EMPTY));
            branch.add(room(WEST_ACCESS, Facing.WEST, south ? Use.SPIRAL : Use.ELEVATOR));
            rooms.addAll(south ? branch.stream().map(Room::mirror).toList() : branch);
        }
        rooms.add(room(new Rect(0, 60, 9, 69), Facing.EAST, Use.EMPTY));
        var storey = new Storey(BASEMENT, List.of(LOWER), List.copyOf(rooms));
        var candidates = rooms.stream().filter(room -> room.use() == Use.EMPTY && room.square(2)).toList();
        return furnish(storey, candidates, Use.DINING_HALL, random);
    }

    private static Storey roof(Cells upperRoom) {
        var rooms = new ArrayList<Room>();
        for (int x : new int[]{2, 4}) {
            var bounds = new Cells(x, 0, 2, 1).bounds(10, 15);
            pair(rooms, room(bounds, Facing.SOUTH, x == upperRoom.x ? Use.UPPER : Use.EMPTY));
        }
        pair(rooms, room(MAIN, Facing.SOUTH, Use.MAIN));
        return new Storey(ROOF, List.of(PAVILION, mirror(PAVILION), MAIN, mirror(MAIN)), List.copyOf(rooms));
    }

    private static void strip(List<Room> rooms, Random random, int x, int z, int columns, int rows,
                              Facing face, boolean symmetric) {
        for (var cell : pack(random, columns, rows, List.of())) {
            var room = room(cell.bounds(x, z), face, Use.EMPTY);
            if (symmetric) pair(rooms, room);
            else rooms.add(room);
        }
    }

    private static void pair(List<Room> rooms, Room room) {
        rooms.add(room);
        rooms.add(room.mirror());
    }

    private static Room room(Rect bounds, Facing facing, Use use) {
        int x = (bounds.minX() + bounds.maxX()) / 2;
        int z = (bounds.minZ() + bounds.maxZ()) / 2;
        var door = switch (facing) {
            case NORTH -> new Point(x, bounds.minZ() - 1);
            case SOUTH -> new Point(x, bounds.maxZ());
            case WEST -> new Point(bounds.minX() - 1, z);
            case EAST -> new Point(bounds.maxX(), z);
        };
        return new Room(bounds, facing, door, use);
    }

    static boolean exteriorOpening(Storey storey, int x, int z, Facing facing) {
        if (storey.floor == 0) {
            int courtyardEdge = facing == Facing.SOUTH ? NORTH.maxZ() - 1 : DEPTH - NORTH.maxZ();
            boolean eastPassage = facing == Facing.EAST && x == WIDTH - 1
                    || facing == Facing.WEST && x == EAST.minX();
            return eastPassage && Math.abs(z - AXIS) <= 3
                    || facing.dz != 0 && z == courtyardEdge && Math.abs(x - COURT_DOOR) <= 3;
        }
        if (storey.floor != ROOF || facing.dz == 0) return false;
        int terraceEdge = facing == Facing.SOUTH ? PAVILION.maxZ() - 1 : DEPTH - PAVILION.maxZ();
        if (z == terraceEdge && Math.abs(x - 47) <= 2) return true;
        for (var room : storey.rooms) {
            if (room.use == Use.MAIN && room.facing == facing && z == room.door.z() - facing.dz
                    && Math.abs(x - room.door.x()) <= 1) return true;
        }
        return false;
    }

    record Aisle(Point start, Point end) {
        Aisle(int x0, int z0, int x1, int z1) {
            this(new Point(x0, z0), new Point(x1, z1));
        }

        Aisle mirror() {
            return new Aisle(start.x(), DEPTH - 1 - start.z(), end.x(), DEPTH - 1 - end.z());
        }

        int length() {
            return Math.abs(start.x() - end.x()) + Math.abs(start.z() - end.z());
        }

        Point at(int offset) {
            return new Point(start.x() + Integer.compare(end.x(), start.x()) * offset,
                    start.z() + Integer.compare(end.z(), start.z()) * offset);
        }

        List<Aisle> ceilingPairs() {
            var pairs = new ArrayList<Aisle>();
            for (int offset = 0; offset < length(); offset += CEILING_LIGHT_PITCH) {
                pairs.add(new Aisle(at(offset), at(offset + 1)));
            }
            return pairs;
        }
    }

    static List<Aisle> aisles(int floor) {
        if (floor == BASEMENT) {
            int north = LOWER.minZ() + 1;
            int south = DEPTH - 1 - north;
            return List.of(new Aisle(12, AXIS, 97, AXIS), new Aisle(12, north, 12, south),
                    new Aisle(97, north, 97, south), new Aisle(12, north, 97, north), new Aisle(12, south, 97, south));
        }
        if (floor == ROOF) {
            var gallery = new Aisle(33, 27, 67, 27);
            return List.of(gallery, gallery.mirror());
        }
        var north = List.of(new Aisle(4, 12, 96, 12), new Aisle(4, 37, 96, 37), new Aisle(4, 12, 4, 37));
        var result = new ArrayList<>(north);
        for (var aisle : north) result.add(aisle.mirror());
        result.add(new Aisle(96, 12, 96, DEPTH - 13));
        if (floor == UPPER) {
            result.add(new Aisle(12, 37, 12, DEPTH - 38));
        } else {
            var branch = new Aisle(12, 37, 12, 56);
            result.add(branch);
            result.add(branch.mirror());
            result.add(new Aisle(94, AXIS, WIDTH - 2, AXIS));
        }
        return result;
    }

    private static Rect mirror(Rect rect) {
        return new Rect(rect.minX(), DEPTH - rect.maxZ(), rect.maxX(), DEPTH - rect.minZ());
    }

    // The first free cell always admits a 1×1. A shared one-block partition
    // becomes interior space when two or four cells are assigned to one room.
    private static List<Cells> pack(Random random, int width, int depth, List<Cells> reserved) {
        var used = new boolean[depth][width];
        for (var cells : reserved) mark(used, cells);
        var rooms = new ArrayList<Cells>();
        for (int z = 0; z < depth; z++) {
            for (int x = 0; x < width; x++) {
                if (used[z][x]) continue;
                var choices = new ArrayList<Cells>();
                for (int rows = 1; rows <= Math.min(2, depth - z); rows++) {
                    for (int columns = 1; columns <= Math.min(2, width - x); columns++) {
                        if (used[z][x + columns - 1] || used[z + rows - 1][x]
                                || used[z + rows - 1][x + columns - 1]) continue;
                        var candidate = new Cells(x, z, columns, rows);
                        for (int weight = 0; weight < rows * columns; weight++) choices.add(candidate);
                    }
                }
                var selected = choices.get(random.nextInt(choices.size()));
                rooms.add(selected);
                mark(used, selected);
            }
        }
        return rooms;
    }

    private static void mark(boolean[][] used, Cells cells) {
        for (int z = cells.z; z < cells.z + cells.rows; z++) {
            for (int x = cells.x; x < cells.x + cells.columns; x++) used[z][x] = true;
        }
    }

    private SnowLaboratory() {}
}

package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import static dev.craftov.RaidLayout.Facing;
import static dev.craftov.RaidLayout.Point;
import static dev.craftov.RaidLayout.Rect;
import static dev.craftov.SnowLaboratory.*;

final class SnowArchitecture {
    private static final String[] CROP_WALL_DEVICES = {"crop_camera_rack", "crop_sample_analyzer", "crop_control_panel"};
    private static final List<String> BASEMENT_ROOMS = List.of("warehouse_iii", "conduit_laboratory",
            "sculk_laboratory", "beacon_laboratory", "shooting_training_room", "copper_oxidation_laboratory",
            "herobrine_laboratory", "rail_duplication_laboratory", "spawner_observation_room");
    private static final List<String> INTERIOR_ROOMS = List.of("office_ii", "office_iv", "warehouse_ii", "tiered_classroom",
            "evil_altar", "frozen_nether_laboratory", "geology_laboratory",
            "large_warehouse_i", "large_warehouse_ii", "nether_reactor_altar",
            "dripstone_ecology_chamber", "basalt_delta_ecology_chamber");
    private static final List<String> WINDOW_ROOMS = List.of("office_i", "bamboo_room", "wide_window_library",
            "wheat_room", "carrot_room", "potato_room", "amethyst_optics_laboratory", "brewing_lab",
            "railway_laboratory", "weapon_showroom", "conference_room_i", "ancient_plant_room",
            "lush_cave_ecology_chamber", "swamp_ecology_chamber", "observation_station", "office_iii",
            "ice_spikes_ecology_chamber", "mushroom_fields_ecology_chamber", "desert_ruin_ecology_chamber");
    private static final List<String> INTERIOR_OR_WINDOW_ROOMS = List.of("nether_portal_laboratory", "redstone_dice",
            "redstone_laboratory_i", "redstone_laboratory_ii", "redstone_laboratory_iii",
            "logistics_transport_laboratory");
    private static final List<String> EXTERIOR_FALLBACK_ROOMS = List.of("redstone_dice", "redstone_laboratory_iii",
            "redstone_laboratory_i", "redstone_laboratory_ii");
    private static final List<String> BASEMENT_OR_INTERIOR_ROOMS = List.of("conference_room_ii",
            "villager_trading_hall", "villager_trading_hall_ii", "specimen_storage");
    private static final List<String> CORNER_ROOMS = List.of("redstone_laboratory_i_corner",
            "ancient_plant_room_corner", "warehouse_iii_corner", "break_room_corner");

    static Map<RoomSlot, String> laboratory(ServerLevel level, SnowLayout layout) {
        return new Assembly(level, layout).build();
    }

    static void place(ServerLevel level, String name, BlockPos anchor, StructurePlaceSettings settings) {
        ArenaWorld.place(level, Craftov.id("snow/facility/" + name), anchor, settings.setIgnoreEntities(true),
                RandomSource.create(anchor.asLong()));
    }

    record RoomSlot(int floor, Room room) {}

    static Point roomOrigin(Room room) {
        var box = room.bounds();
        var face = room.facing();
        int x = face == Facing.EAST || face == Facing.SOUTH ? box.maxX() - 1 : box.minX();
        int z = face == Facing.SOUTH || face == Facing.WEST ? box.maxZ() - 1 : box.minZ();
        return new Point(x, z);
    }

    private static RoomSlot windowLibrary(ServerLevel level, SnowLayout layout) {
        var candidates = new ArrayList<RoomSlot>();
        for (var storey : layout.laboratory.storeys()) {
            if (storey.floor() != 0 && storey.floor() != UPPER) continue;
            for (var room : storey.rooms()) {
                if (room.use() != Use.EMPTY || !room.square(1)) continue;
                // Match the installed glass at seated eye height across the desk.
                if (hasRearWindow(level, layout, storey, room)) {
                    candidates.add(new RoomSlot(storey.floor(), room));
                }
            }
        }
        return candidates.isEmpty() ? null : candidates.get(RandomSource.create(layout.seed ^ 0x42272c9fL)
                .nextInt(candidates.size()));
    }

    private static RoomSlot warehouse(ServerLevel level, SnowLayout layout, RoomSlot windowLibrary) {
        var candidates = new ArrayList<RoomSlot>();
        for (var storey : layout.laboratory.storeys()) {
            if (storey.floor() != 0 && storey.floor() != UPPER) continue;
            for (var room : storey.rooms()) {
                if (room.use() != Use.EMPTY || !room.square(1)
                        || !room.door().equals(room.center().step(room.facing(), 5))) continue;
                var slot = new RoomSlot(storey.floor(), room);
                // The same template keeps its side-mounted instruments on solid walls in both layouts.
                if (!slot.equals(windowLibrary) && (storey.isInterior(room) || hasRearWindow(level, layout, storey, room))) {
                    candidates.add(slot);
                }
            }
        }
        return candidates.isEmpty() ? null : candidates.get(RandomSource.create(layout.seed ^ 0x43bc27fbL)
                .nextInt(candidates.size()));
    }

    private static boolean hasRearWindow(ServerLevel level, SnowLayout layout, Storey storey, Room room) {
        var rear = room.facing().opposite();
        var across = tangent(rear);
        if (!storey.hasExteriorWall(room, rear) || storey.hasExteriorWall(room, across)
                || storey.hasExteriorWall(room, across.opposite())) return false;
        var sill = room.center().step(rear, (depth(room) + 1) / 2);
        if (width(room) == 19) {
            // A pier can stand behind the middle aisle, between the two window bays.
            return hasWindow(level, layout, storey.floor(), sill.step(across, -5), across)
                    || hasWindow(level, layout, storey.floor(), sill.step(across, 5), across);
        }
        return hasWindow(level, layout, storey.floor(), sill, across);
    }

    private static int width(Room room) {
        var bounds = room.bounds();
        return room.facing().dx == 0 ? bounds.maxX() - bounds.minX() : bounds.maxZ() - bounds.minZ();
    }

    private static int depth(Room room) {
        var bounds = room.bounds();
        return room.facing().dx == 0 ? bounds.maxZ() - bounds.minZ() : bounds.maxX() - bounds.minX();
    }

    private static boolean fits(Room room, int width, int depth) {
        return width == width(room) && depth == depth(room)
                && room.door().equals(room.center().step(room.facing(), (depth + 1) / 2));
    }

    private static RoomSlot windowCropRoom(ServerLevel level, SnowLayout layout) {
        var candidates = new ArrayList<RoomSlot>();
        for (var storey : layout.laboratory.storeys()) {
            if (storey.floor() != 0 && storey.floor() != UPPER) continue;
            for (var room : storey.rooms()) {
                if (room.use() != Use.EMPTY || !fits(room, 19, 9)) continue;
                var rear = room.facing().opposite();
                var across = tangent(rear);
                var center = room.center();
                if (!storey.hasExteriorWall(room, rear)) continue;
                if (!hasEquipmentWall(level, layout, storey.floor(), center, across, rear)
                        || !hasEquipmentWall(level, layout, storey.floor(), center, across.opposite(), rear)) continue;
                // The two beds sit five blocks to either side of the center aisle.
                var sill = center.step(rear, 5);
                if (hasWindow(level, layout, storey.floor(), sill.step(across, -5), across)
                        || hasWindow(level, layout, storey.floor(), sill.step(across, 5), across)) {
                    candidates.add(new RoomSlot(storey.floor(), room));
                }
            }
        }
        if (candidates.isEmpty()) return null;
        var random = RandomSource.create(RandomSupport.mixStafford13(layout.seed ^ 0x51bdd2efL));
        return candidates.get(random.nextInt(candidates.size()));
    }

    private static String cropTemplate(long seed) {
        return (RandomSupport.mixStafford13(seed ^ 0x3762ea19L) & 1) == 0 ? "pumpkin_room" : "melon_room";
    }

    private static boolean hasEquipmentWall(ServerLevel level, SnowLayout layout, int floor, Point center,
                                            Facing side, Facing rear) {
        var wall = center.step(side, 10);
        var inward = Direction.fromDelta(-side.dx, 0, -side.dz);
        for (int offset = -1; offset <= 1; offset++) {
            var at = wall.step(rear, offset);
            var pos = layout.labBlock(at.x(), floor + 3, at.z());
            if (!level.getBlockState(pos).isFaceSturdy(level, pos, inward)) return false;
        }
        return true;
    }

    private static boolean hasWindow(ServerLevel level, SnowLayout layout, int floor, Point at, Facing across) {
        for (int offset = -1; offset <= 1; offset++) {
            var point = at.step(across, offset);
            if (!level.getBlockState(layout.labBlock(point.x(), floor + 3, point.z())).is(Blocks.LIGHT_GRAY_STAINED_GLASS_PANE)) {
                return false;
            }
        }
        return true;
    }

    private enum Panel {
        GROUND("ground"), UPPER("upper"), BRIDGE("bridge"), PAVILION("pavilion"),
        ENTRY("entry"), RETAINING("retaining");

        final String template;

        Panel(String template) {
            this.template = template;
        }
    }

    private record Wall(Point start, Facing face, int length) {
        Point at(int offset) { return start.step(tangent(face), offset); }
    }

    private static final class Assembly {
        private final ServerLevel level;
        private final SnowLayout layout;
        private final Map<String, StructureTemplate> templates = new HashMap<>();
        private final RandomSource random;

        Assembly(ServerLevel level, SnowLayout layout) {
            this.level = level;
            this.layout = layout;
            random = RandomSource.create(layout.seed);
        }

        Map<RoomSlot, String> build() {
            var storeys = layout.laboratory.storeys();
            for (var storey : storeys) {
                for (var deck : storey.deck()) {
                    tile(storey.floor() >= UPPER ? "roof_deck" : "deck", deck, storey.floor());
                }
            }
            courtyard();
            var ground = storeys.get(1);
            for (var storey : storeys) {
                for (var room : storey.rooms()) partitions(storey, room.bounds());
                facade(storey, storey.floor() == UPPER ? ground : storey);
                for (var room : storey.rooms()) door(storey, room);
            }
            columns(ground, storeys.get(2));
            columns(storeys.getLast(), null);
            var furnished = selectRooms(storeys);
            for (var storey : storeys) {
                for (var room : storey.rooms()) {
                    var slot = new RoomSlot(storey.floor(), room);
                    var name = furnished.get(slot);
                    if (name == null) {
                        stairs(slot.floor(), room);
                    } else {
                        furnish(name, slot.floor(), room);
                        if (name.equals("pumpkin_room") || name.equals("melon_room")) {
                            furnishCropDevices(slot.floor(), room);
                        }
                    }
                }
                illuminate(storey, furnished);
            }
            elevator();
            return Collections.unmodifiableMap(furnished);
        }

        private Map<RoomSlot, String> selectRooms(List<Storey> storeys) {
            var furnished = new LinkedHashMap<RoomSlot, String>();
            var window = windowLibrary(level, layout);
            var crops = windowCropRoom(level, layout);
            var warehouse = warehouse(level, layout, window);
            if (window != null) furnished.put(window, "window_library");
            if (crops != null) furnished.put(crops, cropTemplate(layout.seed));
            if (warehouse != null) furnished.put(warehouse, "warehouse_i");
            var corners = new ArrayList<RoomSlot>();
            for (var storey : storeys) {
                for (var room : storey.rooms()) {
                    var slot = new RoomSlot(storey.floor(), room);
                    switch (room.use()) {
                        case CORNER -> corners.add(slot);
                        case SAMPLE -> furnished.put(slot, "core_sample_cold_storage");
                        case SMALL_LIBRARY -> furnished.put(slot, "small_library");
                        case DINING_HALL -> furnished.put(slot, "dining_hall");
                        default -> {}
                    }
                }
            }
            Collections.shuffle(corners, new Random(layout.seed ^ 0xaef5c1878af2df5fL));
            for (int i = 0; i < Math.min(corners.size(), CORNER_ROOMS.size()); i++) {
                furnished.put(corners.get(i), CORNER_ROOMS.get(i));
            }

            var windows = new ArrayList<RoomSlot>();
            var interiors = new ArrayList<RoomSlot>();
            var basement = new ArrayList<RoomSlot>();
            var exterior = new ArrayList<RoomSlot>();
            var other = new ArrayList<RoomSlot>();
            for (var storey : storeys) {
                if (storey.floor() == ROOF) continue;
                for (var room : storey.rooms()) {
                    var slot = new RoomSlot(storey.floor(), room);
                    if (room.use() != Use.EMPTY || furnished.containsKey(slot)) continue;
                    if (!clearRoomEdges(slot)) throw new IllegalStateException("Obstructed laboratory room: " + slot);
                    other.add(slot);
                    if (storey.floor() == BASEMENT) {
                        basement.add(slot);
                    } else if (storey.isInterior(room)) {
                        interiors.add(slot);
                    } else if (hasRearWindow(level, layout, storey, room)) {
                        windows.add(slot);
                    } else {
                        exterior.add(slot);
                    }
                }
            }
            var selection = new Random(layout.seed ^ 0xe1cd4edefc4afc27L);
            var surface = new ArrayList<>(interiors);
            surface.addAll(windows);
            fillRooms(INTERIOR_OR_WINDOW_ROOMS, surface, furnished, selection);
            var windowless = new ArrayList<>(basement);
            windowless.addAll(interiors);
            fillRooms(BASEMENT_OR_INTERIOR_ROOMS, windowless, furnished, selection);
            var compatible = new ArrayList<>(surface);
            compatible.addAll(basement);
            fillRooms(List.of("tnt_duplication_laboratory"), compatible, furnished, selection);
            fillRooms(WINDOW_ROOMS, windows, furnished, selection);
            fillRooms(INTERIOR_ROOMS, interiors, furnished, selection);
            fillRooms(BASEMENT_ROOMS, basement, furnished, selection);
            fillRooms(List.of("end_portal_room"), other, furnished, selection);
            // Append the fixed hall so existing rooms keep their seeded crate and sentry rolls.
            furnished.put(new RoomSlot(0, layout.laboratory.room(Use.COMMAND)), "command_hall");
            fillRemainingRooms(windows, furnished, selection, List.of(WINDOW_ROOMS, INTERIOR_OR_WINDOW_ROOMS));
            fillRemainingRooms(interiors, furnished, selection,
                    List.of(INTERIOR_ROOMS, INTERIOR_OR_WINDOW_ROOMS, BASEMENT_OR_INTERIOR_ROOMS));
            fillRemainingRooms(basement, furnished, selection, List.of(BASEMENT_ROOMS, BASEMENT_OR_INTERIOR_ROOMS));
            fillRemainingRooms(exterior, furnished, selection, List.of(EXTERIOR_FALLBACK_ROOMS));
            return furnished;
        }

        private boolean clearRoomEdges(RoomSlot slot) {
            // Check that the shell has left the template footprint clear.
            var bounds = slot.room().bounds();
            for (int y = slot.floor() + 1; y <= slot.floor() + 2; y++) {
                for (int x = bounds.minX(); x < bounds.maxX(); x++) {
                    if (!level.isEmptyBlock(layout.labBlock(x, y, bounds.minZ()))
                            || !level.isEmptyBlock(layout.labBlock(x, y, bounds.maxZ() - 1))) return false;
                }
                for (int z = bounds.minZ() + 1; z < bounds.maxZ() - 1; z++) {
                    if (!level.isEmptyBlock(layout.labBlock(bounds.minX(), y, z))
                            || !level.isEmptyBlock(layout.labBlock(bounds.maxX() - 1, y, z))) return false;
                }
            }
            return true;
        }

        private void fillRooms(List<String> pool, List<RoomSlot> slots, Map<RoomSlot, String> furnished,
                               Random selection) {
            var names = new ArrayList<>(pool);
            Collections.shuffle(names, selection);
            Collections.shuffle(slots, selection);
            for (String name : names) {
                var size = template("rooms/" + name).getSize();
                for (var slot : slots) {
                    if (!furnished.containsKey(slot) && fits(slot.room(), size.getX(), size.getZ())) {
                        furnished.put(slot, name);
                        break;
                    }
                }
            }
        }

        private void fillRemainingRooms(List<RoomSlot> slots, Map<RoomSlot, String> furnished,
                                        Random selection, List<List<String>> pools) {
            var names = pools.stream().flatMap(List::stream).toList();
            for (var slot : slots) {
                if (furnished.containsKey(slot)) continue;
                var matches = names.stream().filter(name -> {
                    var size = template("rooms/" + name).getSize();
                    return fits(slot.room(), size.getX(), size.getZ());
                }).toList();
                if (matches.isEmpty()) throw new IllegalStateException("No compatible laboratory room for " + slot);
                furnished.put(slot, matches.get(selection.nextInt(matches.size())));
            }
        }

        private void furnish(String name, int floor, Room room) {
            var origin = roomOrigin(room);
            paste("rooms/" + name, origin.x(), floor, origin.z(), room.facing());
        }

        private void furnishCropDevices(int floor, Room room) {
            var rear = room.facing().opposite();
            var across = tangent(room.facing());
            var center = room.center();
            var devices = RandomSource.create(RandomSupport.mixStafford13(layout.seed ^ 0x683534b3L));
            int first = devices.nextInt(CROP_WALL_DEVICES.length);
            int second = (first + 1 + devices.nextInt(CROP_WALL_DEVICES.length - 1)) % CROP_WALL_DEVICES.length;
            var left = center.step(across, -9).step(rear, 1);
            var right = center.step(across, 9).step(rear, -1);
            paste(CROP_WALL_DEVICES[first], left.x(), floor + 3, left.z(), across.opposite());
            paste(CROP_WALL_DEVICES[second], right.x(), floor + 3, right.z(), across);
        }

        private void partitions(Storey storey, Rect room) {
            int y = storey.floor();
            String prefix = "partition_";
            String width = prefix + (room.maxX() - room.minX());
            String depth = prefix + (room.maxZ() - room.minZ());
            paste(width, room.minX(), y, room.minZ() - 1, Facing.NORTH);
            paste(width, room.minX(), y, room.maxZ(), Facing.NORTH);
            paste(depth, room.minX() - 1, y, room.minZ(), Facing.EAST);
            paste(depth, room.maxX(), y, room.minZ(), Facing.EAST);
            for (int x : new int[]{room.minX() - 1, room.maxX()}) {
                for (int z : new int[]{room.minZ() - 1, room.maxZ()}) paste(prefix + "1", x, y, z, Facing.NORTH);
            }
        }

        private void door(Storey storey, Room room) {
            var inside = room.door().step(room.facing().opposite(), 1);
            if (edge(storey, inside.x(), inside.z(), room.facing())
                    && exteriorOpening(storey, inside.x(), inside.z(), room.facing())) return;
            var start = room.door().step(tangent(room.facing()), -1);
            paste("door", start.x(), storey.floor(), start.z(), room.facing());
        }

        private void facade(Storey storey, Storey openings) {
            var runs = walls(storey);
            for (var wall : runs) {
                var piers = piers(wall, openings);
                closeReturns(storey, wall, piers);
                for (int start = 0; start < wall.length();) {
                    var type = panel(storey, wall.at(start), wall.face());
                    int end = start + 1;
                    while (end < wall.length() && end - start < 16 && !piers[start] && !piers[end]
                            && type == panel(storey, wall.at(end), wall.face())) end++;
                    int width = end - start;
                    String variant = switch (type) {
                        case GROUND, UPPER, PAVILION -> width >= 5 ? "_" + variant(wall, start, end) : "_solid";
                        case BRIDGE -> width == 1 ? "_solid" : "";
                        default -> "";
                    };
                    var anchor = wall.at(start).step(wall.face(), 3);
                    paste(type.template + variant + "_" + width, anchor.x(), storey.floor(), anchor.z(), wall.face());
                    start = end;
                }
            }
            if (storey.floor() >= UPPER) {
                // The parapet sill closes the joint where two projecting cornices meet.
                for (var wall : runs) roofEdge(wall, storey.floor() + LEVEL_STEP);
            }
            for (var rect : storey.deck()) {
                for (int z = rect.minZ(); z < rect.maxZ(); z++) {
                    for (int x = rect.minX(); x < rect.maxX(); x++) {
                        for (int dx : new int[]{-1, 1}) {
                            for (int dz : new int[]{-1, 1}) {
                                if (storey.contains(x + dx, z) || storey.contains(x, z + dz)
                                        || storey.contains(x + dx, z + dz)) continue;
                                String corner = switch (storey.floor()) {
                                    case BASEMENT -> "retaining_corner";
                                    case 0 -> "corner_double";
                                    default -> "corner";
                                };
                                paste(corner, x + dx, storey.floor(), z + dz, Facing.NORTH);
                                if (storey.floor() == 0) {
                                    paste("plinth", x + 2 * dx, 0, z + dz, Facing.NORTH);
                                    paste("plinth", x + dx, 0, z + 2 * dz, Facing.NORTH);
                                    paste("plinth", x + 2 * dx, 0, z + 2 * dz, Facing.NORTH);
                                }
                                if (storey.floor() >= UPPER) {
                                    paste("roof_edge_1", x + dx, storey.floor() + LEVEL_STEP, z + dz, Facing.NORTH);
                                }
                            }
                        }
                    }
                }
            }
        }

        private static void closeReturns(Storey storey, Wall wall, boolean[] solid) {
            var before = wall.at(-1).step(wall.face(), 1);
            var after = wall.at(wall.length()).step(wall.face(), 1);
            // A perpendicular pier projects up to three blocks into a concave corner.
            for (int i = 0; i < Math.min(3, wall.length()); i++) {
                if (storey.contains(before.x(), before.z())) solid[i] = true;
                if (storey.contains(after.x(), after.z())) solid[wall.length() - 1 - i] = true;
            }
        }

        private void roofEdge(Wall wall, int roof) {
            for (int offset = 0; offset < wall.length();) {
                int width = span(wall.length() - offset);
                var anchor = wall.at(offset).step(wall.face(), 1);
                paste("roof_edge_" + width, anchor.x(), roof, anchor.z(), wall.face());
                offset += width;
            }
        }

        private String variant(Wall wall, int start, int end) {
            var a = wall.at(start);
            var b = wall.at(end - 1);
            int x = (a.x() + b.x()) / 2;
            int sumZ = a.z() + b.z();
            int foldedZ = Math.min(sumZ, 2 * (DEPTH - 1) - sumZ) / 2;
            var face = wall.face();
            int strip = face.dx == 0 ? x / 22 : foldedZ / 22;
            int line = face.dx == 0 ? foldedZ : x;
            int side = sumZ > 2 * AXIS && face.dz != 0 ? face.opposite().ordinal() : face.ordinal();
            long key = BlockPos.asLong(strip, side, line);
            int choice = (int) RandomSupport.mixStafford13(layout.seed ^ key ^ 0x47ae31c2e5294301L) & 7;
            return switch (choice) {
                case 0, 1, 2 -> "glass";
                case 3, 4, 5 -> "slots";
                default -> "fins";
            };
        }

        private void columns(Storey base, Storey upper) {
            for (var wall : walls(base)) {
                var piers = piers(wall, base);
                for (int offset = 0; offset < wall.length(); offset++) {
                    if (!piers[offset]) continue;
                    var at = wall.at(offset);
                    if (upper != null && !edge(upper, at.x(), at.z(), wall.face())) continue;
                    var anchor = at.step(wall.face(), upper == null ? 3 : 4);
                    paste(upper == null ? "pavilion_column" : "column", anchor.x(), base.floor(), anchor.z(), wall.face());
                }
            }
        }

        private static ArrayList<Wall> walls(Storey storey) {
            var walls = new ArrayList<Wall>();
            for (var face : Facing.values()) {
                var along = tangent(face);
                for (var rect : storey.deck()) {
                    for (int z = rect.minZ(); z < rect.maxZ(); z++) {
                        for (int x = rect.minX(); x < rect.maxX(); x++) {
                            if (!edge(storey, x, z, face) || edge(storey, x - along.dx, z - along.dz, face)) continue;
                            int count = 1;
                            while (edge(storey, x + count * along.dx, z + count * along.dz, face)) count++;
                            walls.add(new Wall(new Point(x, z), face, count));
                        }
                    }
                }
            }
            return walls;
        }

        private static boolean[] piers(Wall wall, Storey openings) {
            int last = wall.length() - 1;
            var piers = new boolean[wall.length()];
            if (openings.floor() == BASEMENT) return piers;
            int bays = Math.max(1, (wall.length() + 4) / 10);
            for (int i = 0; i <= bays / 2; i++) {
                int offset = i * last / bays;
                piers[offset] = piers[last - offset] = true;
            }
            for (int offset = 0; offset <= last; offset++) {
                if (!opening(openings, wall, offset)) continue;
                piers[offset] = false;
                for (int direction : new int[]{-1, 1}) {
                    int jamb = offset + direction;
                    if (jamb < 0 || jamb > last || opening(openings, wall, jamb)) continue;
                    piers[jamb] = true;
                    int neighbor = jamb + direction;
                    if (neighbor > 0 && neighbor < last) piers[neighbor] = false;
                }
            }
            return piers;
        }

        private static boolean opening(Storey storey, Wall wall, int offset) {
            var at = wall.at(offset);
            return exteriorOpening(storey, at.x(), at.z(), wall.face());
        }

        private static boolean edge(Storey storey, int x, int z, Facing face) {
            return storey.contains(x, z) && !storey.contains(x + face.dx, z + face.dz);
        }

        private static Panel panel(Storey storey, Point at, Facing face) {
            int floor = storey.floor();
            if (floor == BASEMENT) return Panel.RETAINING;
            if (exteriorOpening(storey, at.x(), at.z(), face)) return Panel.ENTRY;
            return switch (floor) {
                case 0 -> Panel.GROUND;
                case UPPER -> BRIDGE.contains(at.x(), at.z()) ? Panel.BRIDGE : Panel.UPPER;
                default -> Panel.PAVILION;
            };
        }

        private void courtyard() {
            tile("snow", COURT, 0);
            int start = layout.labBounds.minX() - layout.labPoint(0, 0).x();
            int end = layout.labBounds.maxX() - layout.labPoint(0, 0).x();
            tile("paving", new Rect(start, AXIS - 2, end, AXIS + 3), 0);
            tile("paving", new Rect(COURT_DOOR - 2, 40, COURT_DOOR + 3, 89), 0);
            var features = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
            var generator = level.getChunkSource().getGenerator();
            for (int x : new int[]{58, 76}) {
                for (int z : new int[]{48, DEPTH - 53}) {
                    paste("planter", x, 1, z, Facing.NORTH);
                    var root = layout.labBlock(x + 5, 2, z + 3);
                    var tree = features.getHolderOrThrow(x == 58 ? TreeFeatures.SPRUCE : TreeFeatures.PINE).value();
                    if (!tree.place(level, generator, RandomSource.create(layout.seed ^ root.asLong()), root)) {
                        throw new IllegalStateException("Could not place the laboratory spruce at " + root);
                    }
                    paste("copper_light", x, 2, z, Facing.NORTH);
                }
            }
        }

        private void stairs(int floor, Room room) {
            String name = switch (room.use()) {
                case SPIRAL -> floor == BASEMENT || floor == 0 ? "spiral" : null;
                case MAIN -> floor < ROOF ? "stair" : null;
                case UPPER -> floor == UPPER ? "stair" : null;
                default -> null;
            };
            if (name == null) return;
            var rect = room.bounds();
            int x = (rect.minX() + rect.maxX() - 9) / 2;
            int z = (rect.minZ() + rect.maxZ() - 9) / 2;
            paste(name, x, floor, z, Facing.NORTH);
        }

        private void elevator() {
            var room = layout.laboratory.room(Use.ELEVATOR).bounds();
            var anchor = layout.labBlock(room.maxX() - 1, BASEMENT - ELEVATOR_PIT_DEPTH, room.minZ());
            // The template faces south. Turn its entry west and suppress shape
            // updates during placement so observers do not start the parked car.
            var settings = new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90)
                    .setIgnoreEntities(true).setKnownShape(true);
            if (!template("elevator").placeInWorld(level, anchor, anchor, settings, random,
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) {
                throw new IllegalStateException("Could not place the laboratory elevator at " + anchor);
            }
        }

        private void illuminate(Storey storey, Map<RoomSlot, String> furnished) {
            int floor = storey.floor();
            int ceiling = floor + CEILING_OFFSET;
            var floorLights = new ArrayList<Point>();
            var corridors = aisles(floor);
            for (var aisle : corridors) {
                for (int step = 0; step <= aisle.length(); step += LIGHT_SPACING) {
                    var at = aisle.at(step);
                    if (!storey.contains(at.x(), at.z()) || !hallFixtureClear(floor, at)
                            || !spaced(at, floorLights, LIGHT_SPACING)) continue;
                    paste("glowstone", at.x(), floor, at.z(), Facing.NORTH);
                    floorLights.add(at);
                }
            }
            if (floor == 0 || floor == UPPER) {
                // Keep the long gallery's lighting continuous where shorter corridors meet it.
                corridors = corridors.stream().sorted(Comparator.comparingInt(Aisle::length).reversed()).toList();
            }
            var ceilingLights = new ArrayList<Point>();
            for (var aisle : corridors) {
                for (var pair : aisle.ceilingPairs()) {
                    if (!spaced(pair.start(), ceilingLights, CEILING_LIGHT_PITCH - 1)
                            || !spaced(pair.end(), ceilingLights, CEILING_LIGHT_PITCH - 1)) continue;
                    if (ceilingPair(ceiling, pair)) {
                        ceilingLights.add(pair.start());
                        ceilingLights.add(pair.end());
                    }
                }
            }
            for (var room : storey.rooms()) {
                String stairLights = switch (room.use()) {
                    case MAIN -> floor == ROOF ? "main_landing_lights" : "main_stair_lights";
                    case UPPER -> floor == ROOF ? "upper_landing_lights" : "upper_stair_lights";
                    case SPIRAL -> floor == UPPER ? "spiral_landing_lights" : "spiral_stair_lights";
                    default -> null;
                };
                if (stairLights != null) {
                    var bounds = room.bounds();
                    paste(stairLights, bounds.minX(), floor, bounds.minZ(), Facing.NORTH);
                    continue;
                }
                var name = furnished.get(new RoomSlot(floor, room));
                if (name != null && !List.of("dining_hall", "pumpkin_room", "melon_room").contains(name)) continue;
                for (var pair : room.ceilingPairs()) ceilingPair(ceiling, pair);
            }
        }

        private boolean ceilingPair(int ceiling, Aisle pair) {
            var start = pair.start();
            var end = pair.end();
            if (!ceilingMaterial(start, ceiling) || !ceilingMaterial(end, ceiling)) return false;
            var face = start.x() == end.x() ? Facing.EAST : Facing.NORTH;
            paste("ceiling_pair", Math.min(start.x(), end.x()), ceiling, Math.min(start.z(), end.z()), face);
            return true;
        }

        private boolean ceilingMaterial(Point at, int ceiling) {
            return level.getBlockState(layout.labBlock(at.x(), ceiling, at.z())).is(Blocks.LIGHT_GRAY_CONCRETE);
        }

        private static boolean spaced(Point at, ArrayList<Point> lights, int pitch) {
            for (var other : lights) {
                if (Math.abs(other.x() - at.x()) + Math.abs(other.z() - at.z()) < pitch) return false;
            }
            return true;
        }

        private boolean hallFixtureClear(int floor, Point at) {
            var pos = layout.labBlock(at.x(), floor, at.z());
            return level.isEmptyBlock(pos.above()) && level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP);
        }

        private void tile(String name, Rect area, int floor) {
            for (int z = area.minZ(); z < area.maxZ();) {
                int depth = span(area.maxZ() - z);
                for (int x = area.minX(); x < area.maxX();) {
                    int width = span(area.maxX() - x);
                    paste(name + "_" + width + "_" + depth, x, floor, z, Facing.NORTH);
                    x += width;
                }
                z += depth;
            }
        }

        private static int span(int remaining) { return Integer.highestOneBit(Math.min(16, remaining)); }

        private StructureTemplate template(String name) {
            return templates.computeIfAbsent(name, key -> level.getStructureManager()
                    .get(Craftov.id("snow/facility/lab/" + key))
                    .orElseThrow(() -> new IllegalStateException("Missing laboratory piece " + key)));
        }

        private void paste(String name, int x, int y, int z, Facing facing) {
            var template = template(name);
            var anchor = layout.labBlock(x, y, z);
            Rotation rotation = ArenaWorld.rotation(facing);
            var settings = new StructurePlaceSettings().setRotation(rotation).setIgnoreEntities(true).setKnownShape(true);
            if (!template.placeInWorld(level, anchor, anchor, settings, random, Block.UPDATE_CLIENTS)) {
                throw new IllegalStateException("Could not place laboratory piece " + name + " at " + anchor);
            }
        }
    }

    private static Facing tangent(Facing outward) { return Facing.values()[(outward.ordinal() + 1) % 4]; }

    private SnowArchitecture() {}
}

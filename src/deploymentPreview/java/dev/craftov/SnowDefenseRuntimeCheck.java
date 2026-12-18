package dev.craftov;

import com.entropy.tacz_turrets.turret.TurretEntity;
import dev.searchablecrates.SearchableCrates;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = Craftov.ID)
final class SnowDefenseRuntimeCheck {
    private static ServerLevel sentryPreviewLevel;

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void allowPreviewSentry(EntityJoinLevelEvent event) {
        // The preview has no active raid, so the normal arena listener cancels new entities.
        if (event.getLevel() == sentryPreviewLevel && !event.loadedFromDisk()
                && event.getEntity() instanceof TurretEntity sentry && CinderSentries.isBuildingSentry(sentry)) {
            event.setCanceled(false);
        }
    }

    static void verify(ServerLevel level, SnowArena snow, SnowLayout layout, ArenaWorld.Site site) {
        for (int squad = 1; squad <= 6; squad++) {
            var encounters = squad == 4 ? site.encounters() : snow.encounters(level, site.spawn(), site.exits(), squad);
            verifyRoster(encounters, layout, squad, site.spawn(), site.exits());
        }
        verifyStairs(level, snow, layout);
        verifyIceTrack(level, layout.iceTrack);
        sentryPreviewLevel = level;
        try {
            snow.laboratorySentries(level);
        } finally {
            sentryPreviewLevel = null;
        }
        verifyLaboratory(level, layout, snow.laboratoryRooms(), snow.samplePoint());
        var commander = site.encounters().stream().filter(encounter -> encounter.duty() == RaidEncounters.Duty.SNOW_COMMANDER)
                .findFirst().orElseThrow();
        var boss = commander.create(level);
        boss.setOnGround(true);
        require(boss.getMaxHealth() == 240, "Wrong commander health");
        var retreat = boss.getNavigation().createPath(commander.objective(), 0);
        require(retreat != null && retreat.canReach(), "Commander cannot reach the second position");
        var hall = layout.laboratory.room(SnowLaboratory.Use.COMMAND);
        var hallSlot = new SnowArchitecture.RoomSlot(0, hall);
        require("command_hall".equals(snow.laboratoryRooms().get(hallSlot)), "Missing command hall on 1F");
        requireRoute(boss, layout.labBlock(hall.door().x(), 1, hall.door().z()), commander.pos());
        verifyCommandHallAlarm(level, snow, layout, hall);
        for (int group : new int[]{SnowDefense.WEST_RESERVE, SnowDefense.EAST_RESERVE}) {
            var encounter = site.encounters().stream().filter(member -> member.group() == group).findFirst().orElseThrow();
            var guard = encounter.create(level);
            guard.setOnGround(true);
            for (var rally : snow.reinforcementRoute(group, 0)) {
                var path = guard.getNavigation().createPath(rally, 0);
                require(path != null && path.canReach(), "Reserve squad cannot reach " + rally + " from " + guard.blockPosition());
                var arrival = Vec3.atBottomCenterOf(rally);
                guard.setPos(arrival.x, arrival.y, arrival.z);
            }
        }
        Craftov.LOG.info("Validated Frostfield seed {}: station stairs and fire lanes, base and room rosters, commander retreat and both reserves", layout.seed);
    }

    private static void verifyCommandHallAlarm(ServerLevel level, SnowArena snow, SnowLayout layout, SnowLaboratory.Room hall) {
        var alarmGlass = hall.ceilingPairs().stream()
                .flatMap(pair -> java.util.stream.Stream.of(pair.start(), pair.end()))
                .map(point -> layout.labBlock(point.x(), SnowLaboratory.CEILING_OFFSET, point.z()))
                .filter(pos -> level.getBlockState(pos).is(Blocks.SEA_LANTERN))
                .map(BlockPos::below).toList();
        require(alarmGlass.size() == 4, "Expected four command hall alarm lights");
        for (var pos : alarmGlass) require(level.isEmptyBlock(pos), "Blocked command hall alarm light at " + pos);
        snow.phaseTwo(level);
        try {
            for (var pos : alarmGlass) {
                require(level.getBlockState(pos).is(Blocks.RED_STAINED_GLASS), "Command hall alarm did not turn red at " + pos);
            }
        } finally {
            for (var pos : alarmGlass) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static void verifyLaboratory(ServerLevel level, SnowLayout layout, Map<SnowArchitecture.RoomSlot, String> rooms,
                                         BlockPos samplePoint) {
        for (var storey : layout.laboratory.storeys()) {
            for (var room : storey.rooms()) {
                if (storey.floor() != SnowLaboratory.ROOF && room.use() == SnowLaboratory.Use.EMPTY) {
                    var slot = new SnowArchitecture.RoomSlot(storey.floor(), room);
                    require(rooms.containsKey(slot), "Unfurnished laboratory room " + slot);
                }
                var door = room.door();
                require(RaidEncounters.isWalkable(level, layout.labBlock(door.x(), storey.floor() + 1, door.z())),
                        "Blocked laboratory door " + room + " on floor " + storey.floor());
                if (room.use() == SnowLaboratory.Use.SMALL_LIBRARY) {
                    var center = room.center();
                    var ladder = center.step(room.facing().opposite(), 3);
                    for (int y = 1; y <= 7; y++) {
                        var pos = layout.labBlock(ladder.x(), storey.floor() + y, ladder.z());
                        require(level.getBlockState(pos).is(Blocks.LADDER) && level.getBlockState(pos).canSurvive(level, pos),
                                "Unsupported library ladder at " + pos);
                    }
                    verifyLibraryChandelier(level, layout, storey.floor(), room);
                }
                switch (room.use()) {
                    case SPIRAL, MAIN, UPPER -> verifyStairLanding(level, layout, storey.floor(), room);
                    default -> { }
                }
            }
        }
        var routeProbe = EntityType.VILLAGER.create(level);
        require(routeProbe != null, "Could not create laboratory path probe");
        verifyFurnishedRooms(level, layout, rooms, routeProbe);
        verifyCoreSampleColdStorage(level, layout, rooms, routeProbe, samplePoint);
        verifyDiningHall(level, layout, routeProbe);
        var spiral = layout.laboratory.room(SnowLaboratory.Use.SPIRAL).door();
        var corridor = spiral.step(RaidLayout.Facing.WEST, 2);
        var basement = layout.labBlock(corridor.x(), SnowLaboratory.BASEMENT + 1, corridor.z());
        var ground = layout.labBlock(corridor.x(), 1, corridor.z());
        var upper = layout.labBlock(corridor.x(), SnowLaboratory.UPPER + 1, corridor.z());
        requireRoute(routeProbe, basement, ground);
        requireRoute(routeProbe, ground, upper);
        requireRoute(routeProbe, layout.labBlock(-4, 1, SnowLaboratory.AXIS),
                layout.labBlock(31, 1, SnowLaboratory.AXIS));
        requireRoute(routeProbe, layout.labBlock(SnowLaboratory.WIDTH + 4, 1, SnowLaboratory.AXIS),
                layout.labBlock(86, 1, SnowLaboratory.AXIS));
        verifyCourtyardEntrances(level, layout, routeProbe);
        requireRoute(routeProbe, layout.labBlock(12, SnowLaboratory.UPPER + 1, 55),
                layout.labBlock(12, SnowLaboratory.UPPER + 1, 73));
        for (int z : new int[]{37, SnowLaboratory.DEPTH - 38}) {
            requireRoute(routeProbe, layout.labBlock(74, SnowLaboratory.UPPER + 1, z),
                    layout.labBlock(74, SnowLaboratory.ROOF + 1, z));
        }
        for (var room : layout.laboratory.storeys().get(2).rooms()) {
            if (room.use() != SnowLaboratory.Use.UPPER) continue;
            var entry = room.door();
            int deck = entry.z() < SnowLaboratory.AXIS ? 37 : SnowLaboratory.DEPTH - 38;
            requireRoute(routeProbe, layout.labBlock(entry.x(), SnowLaboratory.UPPER + 1, entry.z()),
                    layout.labBlock(47, SnowLaboratory.ROOF + 1, deck));
        }
        verifyLaboratoryFinishes(level, layout);
        Craftov.LOG.info("Validated laboratory doors, courtyard and exterior entrances, spirals, bridge, roof paths and finishes");
    }

    private static void verifyFurnishedRooms(ServerLevel level, SnowLayout layout,
                                             Map<SnowArchitecture.RoomSlot, String> rooms,
                                             net.minecraft.world.entity.Mob routeProbe) {
        try {
            var candidates = RaidConfig.read(level.getServer(), "snow_lab_crate_candidates");
            var mounts = RaidConfig.read(level.getServer(), "snow_sentry_mounts");
            var cornerNames = new HashSet<String>();
            var sentries = new HashMap<BlockPos, TurretEntity>();
            for (var entity : level.getAllEntities()) {
                if (entity instanceof TurretEntity sentry) {
                    require(sentries.putIfAbsent(sentry.blockPosition(), sentry) == null,
                            "Overlapping laboratory sentries at " + sentry.blockPosition());
                }
            }
            int deployed = sentries.size();
            int eligible = 0;
            for (var entry : rooms.entrySet()) {
                var slot = entry.getKey();
                var name = entry.getValue();
                var room = slot.room();
                var door = room.door();
                var inside = door.step(room.facing().opposite(), 1);
                requireRoute(routeProbe, layout.labBlock(door.x(), slot.floor() + 1, door.z()),
                        layout.labBlock(inside.x(), slot.floor() + 1, inside.z()));
                var corner = SnowArchitecture.roomOrigin(room);
                var origin = layout.labBlock(corner.x(), slot.floor(), corner.z());
                var rotation = ArenaWorld.rotation(room.facing());
                var structure = Craftov.id("snow/facility/lab/rooms/" + name);
                var template = level.getStructureManager().get(structure).orElseThrow();
                var size = template.getSize();
                var crop = SnowArchitecture.laboratoryCrop(name);
                if (crop != null) {
                    var plants = template.filterBlocks(origin, new StructurePlaceSettings().setRotation(rotation), crop);
                    require(!plants.isEmpty(), "Missing planted crops in template " + name);
                    for (var plant : plants) {
                        require(level.getBlockState(plant.pos()) == plant.state()
                                        && level.getBlockState(plant.pos().below()).is(Blocks.FARMLAND),
                                "Missing planted crop or farmland in " + name + " at " + plant.pos());
                    }
                }
                boolean cornerRoom = room.use() == SnowLaboratory.Use.CORNER;
                if (cornerRoom) {
                    require(cornerNames.add(name), "Repeated laboratory corner variant " + name);
                    require(size.getX() == 19 && size.getZ() == 9, "Incorrect corner template size for " + name);
                    verifyCornerApproach(level, layout, slot, routeProbe);
                }
                int roomCrates = 0;
                var cratePoints = SnowArena.Catalog.points(candidates, name);
                for (var offset : cratePoints) {
                    var pos = origin.offset(StructureTemplate.transform(offset, Mirror.NONE, rotation, BlockPos.ZERO));
                    var state = level.getBlockState(pos);
                    boolean crate = state.is(SearchableCrates.LOOT_CRATE.get()) || state.is(SearchableCrates.MATERIAL_CRATE.get())
                            || state.is(SearchableCrates.AMMO_CRATE.get()) || state.is(SearchableCrates.TACTICAL_CRATE.get());
                    require((crate || level.isEmptyBlock(pos)) && level.isEmptyBlock(pos.above()),
                            "Blocked crate candidate in " + name + " at " + pos + " for " + slot);
                    if (crate) {
                        roomCrates++;
                        var contents = level.getBlockEntity(pos);
                        require(contents != null && contents.saveWithoutMetadata(level.registryAccess()).getInt("SearchableSlots") > 0,
                                "Missing loot in laboratory crate at " + pos);
                    } else if (cornerRoom) {
                        require(RaidEncounters.isWalkable(level, pos), "Unsupported corner crate candidate at " + pos);
                        requireRoute(routeProbe, layout.labBlock(door.x(), slot.floor() + 1, door.z()), pos);
                    }
                }
                require(roomCrates == (cratePoints.isEmpty() ? 0 : 1), "Wrong crate count in " + name + " for " + slot);
                var roomMounts = RaidConfig.sentryMounts(mounts.getAsJsonArray(name), size, structure);
                if (!roomMounts.isEmpty()) eligible++;
                int roomSentries = 0;
                for (var mount : roomMounts) {
                    var pos = origin.offset(StructureTemplate.transform(mount.offset(), Mirror.NONE, rotation, BlockPos.ZERO));
                    var facing = rotation.rotate(mount.facing());
                    require(RaidSentries.canMount(level, pos, Direction.UP) && level.isEmptyBlock(pos.below()),
                            "Blocked or unsupported sentry candidate in " + name + " at " + pos);
                    if (cornerRoom) verifyCornerSentryView(level, layout, slot, pos, facing);
                    var sentry = sentries.remove(pos);
                    if (sentry != null) {
                        roomSentries++;
                        verifyRoomSentry(level, sentry, pos, facing, origin.getY());
                    }
                }
                require(roomSentries <= 1, "Multiple sentries in " + slot);
                switch (name) {
                    case "window_library" -> verifyWindowLibrary(level, layout, routeProbe, slot);
                    case "melon_room", "pumpkin_room" -> verifyWindowCropRoom(level, layout, routeProbe, slot, name);
                    case "warehouse_i" -> verifyWarehouse(level, layout, routeProbe, slot);
                    case "conference_room_i" -> verifyRoomLight(level, layout, slot, "Conference Room I", 8);
                    case "small_classroom_i" -> verifyRoomLight(level, layout, slot, "Small Classroom I", 8);
                    case "trap_room_i" -> {
                        require(slot.floor() == SnowLaboratory.BASEMENT && room.square(1), "Trap Room I needs a 1×1 basement slot");
                        verifyRoomLight(level, layout, slot, "Trap Room I", 8);
                    }
                    case "logistics_transport_laboratory" -> verifyRoomLight(level, layout, slot, "Logistics lab", 8);
                    case "specimen_storage" -> verifyRoomLight(level, layout, slot, "Specimen storage", 8);
                    case "evil_altar" -> verifyRoomLight(level, layout, slot, "Evil Altar", 5);
                    case "swamp_ecology_chamber" -> verifyRoomLight(level, layout, slot, "Swamp Ecology Chamber", 8);
                    case "ice_spikes_ecology_chamber", "mushroom_fields_ecology_chamber", "desert_ruin_ecology_chamber",
                            "dripstone_ecology_chamber", "basalt_delta_ecology_chamber" ->
                            verifyRoomLight(level, layout, slot, name, 8);
                    case "office_iv" -> verifyOfficeIV(level, layout, routeProbe, slot);
                    case "break_room_corner" -> verifyBreakRoom(level, layout, slot, name);
                    case "ancient_plant_room_corner" -> {
                        var paintings = SnowArena.laboratoryPaintings(level, layout, Map.of(slot, name));
                        require(paintings.size() == 4 && paintings.stream().allMatch(Painting::survives),
                                "Corner cultivation artwork must fit the front wall");
                    }
                    default -> {}
                }
                Craftov.LOG.info("Validated room {} on floor {} at {}, facing {}", name, slot.floor(),
                        room.bounds(), room.facing());
            }
            require(cornerNames.size() == 4, "Expected four laboratory corner variants, found " + cornerNames);
            require(sentries.isEmpty(), "Laboratory sentries outside candidate mounts: " + sentries.keySet());
            Craftov.LOG.info("Validated {} laboratory sentries across {} eligible rooms", deployed, eligible);
        } catch (IOException error) {
            throw new IllegalStateException("Could not verify Frostfield room markers", error);
        }
    }

    private static void verifyRoomSentry(ServerLevel level, TurretEntity sentry, BlockPos pos, Direction facing, int floor) {
        require(sentry.getAttachFace() == Direction.UP && Direction.fromYRot(sentry.getYRot()) == facing,
                "Incorrect laboratory sentry orientation at " + pos);
        var target = FakePlayerFactory.getMinecraft(level);
        double x = pos.getX() + 0.5 + facing.getStepX() * 0.25;
        double z = pos.getZ() + 0.5 + facing.getStepZ() * 0.25;
        target.setPos(x, floor + 1, z);
        require(CinderSentries.permitsTarget(sentry, target), "Laboratory sentry cannot target its own floor at " + pos);
        target.setPos(x, floor + 0.5, z);
        require(CinderSentries.permitsTarget(sentry, target), "Laboratory sentry cannot target its own floor slab at " + pos);
        target.setPos(x, floor + SnowLaboratory.LEVEL_STEP + 1, z);
        require(!CinderSentries.permitsTarget(sentry, target), "Laboratory sentry can target the next floor at " + pos);
        target.setPos(x, floor - 1, z);
        require(!CinderSentries.permitsTarget(sentry, target), "Laboratory sentry can target the floor below at " + pos);
    }

    private static void verifyBreakRoom(ServerLevel level, SnowLayout layout, SnowArchitecture.RoomSlot slot, String name) {
        var bounds = slot.room().bounds();
        int y = slot.floor() + 3;
        int sideZ = bounds.minZ() == 0 ? bounds.minZ() - 1 : bounds.maxZ();
        var pane = Blocks.LIGHT_GRAY_STAINED_GLASS_PANE;
        boolean rearWindow = IntStream.range(bounds.minZ(), bounds.maxZ())
                .anyMatch(z -> level.getBlockState(layout.labBlock(bounds.maxX(), y, z)).is(pane));
        boolean sideWindow = IntStream.range(bounds.minX(), bounds.maxX())
                .anyMatch(x -> level.getBlockState(layout.labBlock(x, y, sideZ)).is(pane));
        require(rearWindow && sideWindow, "Break room needs windows on both exterior walls");
        var paintings = SnowArena.laboratoryPaintings(level, layout, Map.of(slot, name));
        require(paintings.size() == 2 && paintings.stream().allMatch(Painting::survives),
                "Break room artwork must fit the dividers");
        verifyRoomLight(level, layout, slot, "Break room", 8);
    }

    private static void verifyCoreSampleColdStorage(ServerLevel level, SnowLayout layout,
                                                     Map<SnowArchitecture.RoomSlot, String> rooms,
                                                     net.minecraft.world.entity.Mob routeProbe, BlockPos samplePoint) {
        var room = layout.laboratory.room(SnowLaboratory.Use.SAMPLE);
        var slot = new SnowArchitecture.RoomSlot(0, room);
        require("core_sample_cold_storage".equals(rooms.get(slot)), "Missing main sample cold storage on 1F");
        require(samplePoint.equals(layout.labBlock(room.center().x(), 1, room.center().z()))
                        && RaidEncounters.isWalkable(level, samplePoint),
                "Core sample position is blocked or has moved: " + samplePoint);
        var door = layout.labBlock(room.door().x(), 1, room.door().z());
        var original = level.getBlockState(samplePoint);
        // Test the occupied sample pad as it appears with the objective active.
        level.setBlock(samplePoint, Blocks.LODESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        try {
            for (var direction : Direction.Plane.HORIZONTAL) {
                var approach = samplePoint.relative(direction);
                require(RaidEncounters.isWalkable(level, approach), "Blocked core sample approach at " + approach);
                requireRoute(routeProbe, door, approach);
            }
            verifyRoomLight(level, layout, slot, "Core sample cold storage", 8);
        } finally {
            level.setBlock(samplePoint, original, Block.UPDATE_CLIENTS);
        }
    }

    private static void verifyCornerApproach(ServerLevel level, SnowLayout layout,
                                             SnowArchitecture.RoomSlot slot, net.minecraft.world.entity.Mob routeProbe) {
        var room = slot.room();
        var rear = room.facing().opposite();
        var across = RaidLayout.Facing.values()[(room.facing().ordinal() + 1) % 4];
        int y = slot.floor() + 1;
        for (int x = -1; x <= 1; x++) {
            for (int depth = 0; depth <= 3; depth++) {
                var point = room.door().step(across, x).step(rear, depth);
                var pos = layout.labBlock(point.x(), y, point.z());
                require(RaidEncounters.isWalkable(level, pos) && level.isEmptyBlock(pos.above(2)),
                        "Blocked corner approach at " + pos + " for " + slot);
            }
        }
        var outside = room.door().step(room.facing(), 1);
        var inside = room.door().step(rear, 3);
        requireRoute(routeProbe, layout.labBlock(outside.x(), y, outside.z()),
                layout.labBlock(inside.x(), y, inside.z()));
    }

    private static void verifyCornerSentryView(ServerLevel level, SnowLayout layout, SnowArchitecture.RoomSlot slot,
                                               BlockPos mount, Direction facing) {
        var bounds = layout.labRect(slot.room().bounds());
        var muzzle = Vec3.atBottomCenterOf(mount).add(0, 0.6, 0);
        var floor = new BlockPos(mount.getX(), SnowLayout.FLOOR + slot.floor() + 1, mount.getZ());
        for (int depth = 2; depth <= 6; depth++) {
            for (int side = -1; side <= 1; side++) {
                var target = floor.relative(facing, depth).relative(facing.getClockWise(), side);
                if (bounds.contains(target.getX(), target.getZ()) && RaidEncounters.isWalkable(level, target)
                        && unobstructed(level, muzzle, Vec3.atBottomCenterOf(target).add(0, 1.62, 0))) return;
            }
        }
        throw new IllegalStateException("No clear sightline from corner sentry candidate at " + mount + " for " + slot);
    }

    private static void verifyOfficeIV(ServerLevel level, SnowLayout layout, net.minecraft.world.entity.Mob routeProbe,
                                       SnowArchitecture.RoomSlot slot) {
        var room = slot.room();
        var door = room.door();
        var rear = room.facing().opposite();
        var across = RaidLayout.Facing.values()[(rear.ordinal() + 1) % 4];
        var screen = door.step(rear, 3);
        var inside = screen.step(rear, 1);
        int y = slot.floor() + 1;
        var entrance = layout.labBlock(door.x(), y, door.z());
        var destination = layout.labBlock(inside.x(), y, inside.z());
        for (int offset = -1; offset <= 1; offset++) {
            var point = screen.step(across, offset);
            for (int lift = 0; lift < 3; lift++) {
                var pos = layout.labBlock(point.x(), y + lift, point.z());
                require(level.getBlockState(pos).isCollisionShapeFullBlock(level, pos),
                        "Office IV vestibule has a gap at " + pos);
            }
        }
        for (int side : new int[]{-1, 1}) {
            var near = screen.step(across, 2 * side);
            var far = screen.step(across, 3 * side);
            var turn = layout.labBlock(near.x(), y, near.z());
            require(RaidEncounters.isWalkable(level, turn)
                            && RaidEncounters.isWalkable(level, layout.labBlock(far.x(), y, far.z())),
                    "Office IV vestibule needs a two-block bypass at " + turn);
            requireRoute(routeProbe, entrance, turn);
            requireRoute(routeProbe, turn, destination);
        }
        var paintings = SnowArena.laboratoryPaintings(level, layout, Map.of(slot, "office_iv"));
        require(paintings.size() == 2 && paintings.stream().allMatch(painting -> painting.survives()),
                "Office IV artwork must fit the rear wall");
        verifyRoomLight(level, layout, slot, "Office IV", 8);
    }

    private static void verifyWindowLibrary(ServerLevel level, SnowLayout layout, net.minecraft.world.entity.Mob routeProbe,
                                            SnowArchitecture.RoomSlot slot) {
        var room = slot.room();
        int floor = slot.floor();
        var rear = room.facing().opposite();
        var across = RaidLayout.Facing.values()[(rear.ordinal() + 1) % 4];
        var center = room.center();
        var desk = center.step(rear, 4);
        require(level.getBlockState(layout.labBlock(desk.x(), floor + 1, desk.z())).is(Blocks.OAK_SLAB),
                "Window library desk is missing at rear wall");
        for (int side : new int[]{-1, 1}) {
            var seat = center.step(rear, 3).step(across, side);
            var shelves = center.step(rear, -1).step(across, side * 4);
            require(level.getBlockState(layout.labBlock(seat.x(), floor + 1, seat.z())).is(Blocks.SPRUCE_STAIRS)
                            && level.getBlockState(layout.labBlock(shelves.x(), floor + 2, shelves.z())).is(Blocks.BOOKSHELF),
                    "Window library is missing a chair or side bookshelf");
        }
        var door = room.door();
        var reading = center.step(rear, 2);
        requireRoute(routeProbe, layout.labBlock(door.x(), floor + 1, door.z()),
                layout.labBlock(reading.x(), floor + 1, reading.z()));
        verifyLibraryChandelier(level, layout, floor, room);
        Craftov.LOG.info("Validated window library on floor {} at {}", floor, room.bounds());
    }

    private static void verifyLibraryChandelier(ServerLevel level, SnowLayout layout, int floor, SnowLaboratory.Room room) {
        var arm = RaidLayout.Facing.values()[(room.facing().ordinal() + 1) % 4];
        for (int offset : new int[]{-2, 0, 2}) {
            var fixture = room.center().step(arm, offset);
            var pos = layout.labBlock(fixture.x(), floor + 6, fixture.z());
            var state = level.getBlockState(pos);
            require(state.is(Blocks.LANTERN) && state.getValue(net.minecraft.world.level.block.LanternBlock.HANGING)
                            && state.canSurvive(level, pos),
                    "Unsupported hanging lantern at " + pos);
        }
    }

    private static void verifyWindowCropRoom(ServerLevel level, SnowLayout layout, net.minecraft.world.entity.Mob routeProbe,
                                             SnowArchitecture.RoomSlot slot, String template) {
        var room = slot.room();
        var center = room.center();
        var rear = room.facing().opposite();
        var across = RaidLayout.Facing.values()[(rear.ordinal() + 1) % 4];
        int y = slot.floor() + 1;
        var entrance = layout.labBlock(room.door().x(), y, room.door().z());
        var aisle = center.step(rear, 3);
        requireRoute(routeProbe, entrance, layout.labBlock(aisle.x(), y, aisle.z()));
        var fruit = template.equals("pumpkin_room") ? Blocks.PUMPKIN : Blocks.MELON;
        var stem = fruit == Blocks.PUMPKIN ? Blocks.ATTACHED_PUMPKIN_STEM : Blocks.ATTACHED_MELON_STEM;
        for (int side : new int[]{-1, 1}) {
            var cabinet = center.step(rear, -2).step(across, 5 * side);
            for (int offset = -1; offset <= 1; offset++) {
                var at = cabinet.step(across, offset);
                var base = layout.labBlock(at.x(), y, at.z());
                require(level.getBlockState(base).isCollisionShapeFullBlock(level, base)
                                && level.getBlockState(base.above()).isCollisionShapeFullBlock(level, base.above()),
                        "Crop room cabinet must provide full two-block cover at " + base);
            }
            var bypass = center.step(rear, -1).step(across, 8 * side);
            requireRoute(routeProbe, entrance, layout.labBlock(bypass.x(), y, bypass.z()));
            var bed = center.step(rear, 1).step(across, 5 * side);
            var crop = layout.labBlock(bed.x(), y + 1, bed.z());
            var plant = bed.step(rear, 1);
            var pos = layout.labBlock(plant.x(), y + 1, plant.z());
            var state = level.getBlockState(pos);
            require(level.getBlockState(crop).is(fruit) && state.is(stem) && state.canSurvive(level, pos),
                    "Crop room fruit or attached stem is missing at " + crop);
            var device = center.step(across, 9 * side);
            var bulb = level.getBlockState(layout.labBlock(device.x(), y + 4, device.z()));
            require(bulb.is(Blocks.WAXED_COPPER_BULB) && bulb.getValue(CopperBulbBlock.LIT),
                    "Crop room wall equipment is missing its lit bulb at " + device);
        }
        Craftov.LOG.info("Validated {} on floor {} at {}, facing {}", template, slot.floor(), room.bounds(), room.facing());
        verifyRoomLight(level, layout, slot, "Crop room", 8);
    }

    private static void verifyWarehouse(ServerLevel level, SnowLayout layout, net.minecraft.world.entity.Mob routeProbe,
                                        SnowArchitecture.RoomSlot slot) {
        var room = slot.room();
        int floor = slot.floor();
        var storey = layout.laboratory.storeys().stream().filter(candidate -> candidate.floor() == floor)
                .findFirst().orElseThrow();
        var rear = room.facing().opposite();
        var across = RaidLayout.Facing.values()[(rear.ordinal() + 1) % 4];
        var center = room.center();
        var door = layout.labBlock(room.door().x(), floor + 1, room.door().z());
        for (var side : List.of(across, across.opposite())) {
            var alley = center.step(rear, 3).step(side, 3);
            requireRoute(routeProbe, door, layout.labBlock(alley.x(), floor + 1, alley.z()));
            for (int offset : new int[]{-1, 1}) {
                var rack = center.step(side, 2).step(rear, offset);
                var bottom = layout.labBlock(rack.x(), floor + 1, rack.z());
                require(level.getBlockState(bottom).is(SearchableCrates.LOOT_BARREL.get())
                                && level.getBlockState(bottom.above()).is(SearchableCrates.LOOT_BARREL.get()),
                        "Warehouse rack is missing its barrels at " + bottom);
            }
        }
        boolean interior = storey.isInterior(room);
        if (!interior) {
            for (int offset = -1; offset <= 1; offset++) {
                var sill = center.step(rear, 4).step(across, offset);
                var window = sill.step(rear, 1);
                require(level.isEmptyBlock(layout.labBlock(sill.x(), floor + 3, sill.z()))
                                && level.getBlockState(layout.labBlock(window.x(), floor + 3, window.z()))
                                        .is(Blocks.LIGHT_GRAY_STAINED_GLASS_PANE),
                        "Warehouse rear window is blocked at " + window);
            }
        }
        verifyRoomLight(level, layout, slot, "Warehouse", 8);
        Craftov.LOG.info("Validated {} warehouse on floor {} at {}", interior ? "interior" : "window-side", floor, room.bounds());
    }

    private static void verifyRoomLight(ServerLevel level, SnowLayout layout, SnowArchitecture.RoomSlot slot,
                                        String roomName, int requiredLight) {
        var bounds = slot.room().bounds();
        var min = layout.labBlock(bounds.minX(), slot.floor() + 1, bounds.minZ());
        var max = layout.labBlock(bounds.maxX() - 1, slot.floor() + SnowLaboratory.CLEAR_HEIGHT, bounds.maxZ() - 1);
        var engine = level.getChunkSource().getLightEngine();
        var settled = CompletableFuture.allOf(ChunkPos.rangeClosed(new ChunkPos(min.offset(-1, 0, -1)),
                        new ChunkPos(max.offset(1, 0, 1)))
                .map(chunk -> engine.waitForPendingTasks(chunk.x, chunk.z)).toArray(CompletableFuture[]::new))
                .orTimeout(30, TimeUnit.SECONDS);
        level.getServer().managedBlock(() -> {
            engine.tryScheduleUpdate();
            return settled.isDone();
        });
        settled.join();

        int minimum = 15;
        BlockPos darkest = min;
        for (var pos : BlockPos.betweenClosed(min, max)) {
            if (level.getBlockState(pos).getLightBlock(level, pos) >= 15) continue;
            int light = level.getBrightness(LightLayer.BLOCK, pos);
            if (light < minimum) {
                minimum = light;
                darkest = pos.immutable();
            }
        }
        require(minimum >= requiredLight, roomName + " block light is " + minimum + " at " + darkest);
        Craftov.LOG.info("Validated {} block light: minimum {} at {}", roomName, minimum, darkest);
    }

    private static void verifyDiningHall(ServerLevel level, SnowLayout layout, net.minecraft.world.entity.Mob routeProbe) {
        for (var room : layout.laboratory.storeys().getFirst().rooms()) {
            if (room.use() != SnowLaboratory.Use.DINING_HALL) continue;
            var center = room.center();
            var rear = room.facing().opposite();
            var across = RaidLayout.Facing.values()[(rear.ordinal() + 1) % 4];
            int floor = SnowLaboratory.BASEMENT;
            for (int side : new int[]{-1, 1}) {
                var counter = center.step(rear, 6).step(across, side * 5);
                require(level.getBlockState(layout.labBlock(counter.x(), floor + 1, counter.z())).is(Blocks.SMOOTH_QUARTZ),
                        "Missing laboratory serving counter");
            }
            var kitchen = center.step(rear, 8);
            var door = room.door();
            var entrance = layout.labBlock(door.x(), floor + 1, door.z());
            var service = layout.labBlock(kitchen.x(), floor + 1, kitchen.z());
            for (int side : new int[]{-3, 3}) {
                var vestibule = center.step(rear, -7).step(across, side);
                var turn = layout.labBlock(vestibule.x(), floor + 1, vestibule.z());
                var aisle = center.step(rear, -3).step(across, side);
                var bypass = layout.labBlock(aisle.x(), floor + 1, aisle.z());
                requireRoute(routeProbe, entrance, turn);
                requireRoute(routeProbe, turn, bypass);
                requireRoute(routeProbe, bypass, service);
            }
            for (var cover : List.of(center.step(rear, -7), center.step(rear, -3), center.step(rear, -2).step(across, 5),
                    center.step(rear, -1).step(across, -5))) {
                var base = layout.labBlock(cover.x(), floor + 1, cover.z());
                require(level.getBlockState(base).is(Blocks.WHITE_CONCRETE)
                                && level.getBlockState(base.above()).is(Blocks.GRAY_CONCRETE),
                        "Dining hall cover must stand at least two blocks high");
            }
            for (var candle : List.of(center.step(rear, -5).step(across, 5), center.step(rear, 2).step(across, -4))) {
                var at = layout.labBlock(candle.x(), floor + 2, candle.z());
                var state = level.getBlockState(at);
                require(state.getBlock() instanceof net.minecraft.world.level.block.CandleBlock
                                && state.getValue(net.minecraft.world.level.block.CandleBlock.LIT) && state.canSurvive(level, at),
                        "Missing supported candle on a dining table at " + at);
            }
            for (var planter : List.of(center.step(rear, -4).step(across, -5), center.step(rear, 1).step(across, 4))) {
                var at = layout.labBlock(planter.x(), floor + 2, planter.z());
                var state = level.getBlockState(at);
                require(state.getBlock() instanceof net.minecraft.world.level.block.FlowerPotBlock && state.canSurvive(level, at),
                        "Missing supported plant pot on a dining table at " + at);
            }
            int ceiling = floor + SnowLaboratory.CEILING_OFFSET - 1;
            for (int offset : new int[]{-4, 4}) {
                var chandelier = center.step(rear, offset);
                require(level.getBlockState(layout.labBlock(chandelier.x(), ceiling, chandelier.z()))
                                .is(Blocks.WAXED_WEATHERED_CUT_COPPER), "Missing chandelier mount in the dining ceiling");
                for (var direction : RaidLayout.Facing.values()) {
                    var arm = chandelier.step(direction, 3);
                    var pos = layout.labBlock(arm.x(), floor + 6, arm.z());
                    var state = level.getBlockState(pos);
                    require(state.is(Blocks.LANTERN) && state.getValue(net.minecraft.world.level.block.LanternBlock.HANGING)
                                    && state.canSurvive(level, pos),
                            "Unsupported dining hall lantern at " + pos);
                }
            }
            require(level.getBlockState(layout.labBlock(center.x(), ceiling, center.z())).is(Blocks.WAXED_WEATHERED_COPPER_GRATE)
                            && level.getBlockState(layout.labBlock(center.x(), ceiling + 1, center.z()))
                                    .is(Blocks.LIGHT_GRAY_CONCRETE),
                    "Missing independent dining ceiling below the laboratory ceiling");
            var stove = center.step(rear, 9).step(across, 4);
            var guard = stove.step(room.facing(), 1);
            var fire = level.getBlockState(layout.labBlock(stove.x(), floor + 1, stove.z()));
            require(fire.is(Blocks.CAMPFIRE) && fire.getValue(net.minecraft.world.level.block.CampfireBlock.LIT)
                            && level.getBlockState(layout.labBlock(guard.x(), floor + 1, guard.z())).is(Blocks.IRON_BARS),
                    "Missing guarded campfire at the dining hall stove");
            var paintings = SnowArena.laboratoryPaintings(level, layout,
                    Map.of(new SnowArchitecture.RoomSlot(floor, room), "dining_hall"));
            require(paintings.size() == 2 && paintings.stream().allMatch(painting -> painting.survives()),
                    "Dining hall artwork must fit the side walls");
            Craftov.LOG.info("Validated basement dining vestibule, bypasses, fixtures and wall art at {}", room.bounds());
        }
    }

    private static void verifyCourtyardEntrances(ServerLevel level, SnowLayout layout,
                                                net.minecraft.world.entity.Mob routeProbe) {
        var court = SnowLaboratory.COURT;
        int center = SnowLaboratory.COURT_DOOR;
        for (int z : new int[]{court.minZ(), court.maxZ() - 1}) {
            int outward = z < SnowLaboratory.AXIS ? 1 : -1;
            requireRoute(routeProbe, layout.labBlock(center, 1, z + 4 * outward),
                    layout.labBlock(center, 1, z - 2 * outward));
            for (int x = center - 3; x <= center + 3; x++) {
                require(level.isEmptyBlock(layout.labBlock(x, 4, z)), "Courtyard portal obstructed");
                require(level.getBlockState(layout.labBlock(x, SnowLaboratory.UPPER, z + outward))
                        .is(Blocks.SMOOTH_QUARTZ), "Courtyard lintel interrupted at " + x + ", " + z);
            }
            for (int x : new int[]{center - 4, center + 4}) {
                require(level.getBlockState(layout.labBlock(x, 0, z + 3 * outward)).is(Blocks.POLISHED_DEEPSLATE)
                                && level.getBlockState(layout.labBlock(x, 1, z + 3 * outward)).is(Blocks.POLISHED_DEEPSLATE_SLAB),
                        "Courtyard pier missing its projected base");
                for (int y = 0; y < SnowLaboratory.ROOF; y++) {
                    require(level.getBlockState(layout.labBlock(x, y, z + 2 * outward)).is(Blocks.WHITE_CONCRETE),
                            "Courtyard pier interrupted at " + x + ", " + y + ", " + z);
                }
            }
        }
    }

    private static void verifyLaboratoryFinishes(ServerLevel level, SnowLayout layout) {
        require(level.getBlockState(layout.labBlock(55, 0, -1)).is(Blocks.WHITE_CONCRETE)
                        && level.getBlockState(layout.labBlock(55, 0, -2)).is(Blocks.POLISHED_DEEPSLATE)
                        && level.getBlockState(layout.labBlock(-2, 0, -2)).is(Blocks.POLISHED_DEEPSLATE),
                "Exterior plinth does not project from the concrete wall at the corner");
        for (var storey : layout.laboratory.storeys()) {
            if (storey.floor() < SnowLaboratory.UPPER) continue;
            int roof = storey.floor() + SnowLaboratory.LEVEL_STEP;
            for (var deck : storey.deck()) {
                for (int x = deck.minX(); x < deck.maxX(); x++) {
                    for (int z = deck.minZ(); z < deck.maxZ(); z++) {
                        for (var face : RaidLayout.Facing.values()) {
                            int edgeX = x + face.dx;
                            int edgeZ = z + face.dz;
                            if (!storey.contains(edgeX, edgeZ)) verifyRoofEdge(level, layout.labBlock(edgeX, roof, edgeZ));
                        }
                    }
                }
            }
        }
        verifyRoofEdge(level, layout.labBlock(-1, SnowLaboratory.ROOF, -1));
        for (int x : new int[]{63, 81}) {
            for (int z : new int[]{51, SnowLaboratory.DEPTH - 50}) {
                require(level.getBlockState(layout.labBlock(x, 2, z)).is(Blocks.SPRUCE_LOG), "Missing courtyard spruce");
            }
        }
        for (var aisle : SnowLaboratory.aisles(SnowLaboratory.BASEMENT)) {
            for (int offset = 0; offset <= aisle.length(); offset++) {
                var point = aisle.at(offset);
                var at = layout.labBlock(point.x(), SnowLaboratory.BASEMENT + 1, point.z());
                require(RaidEncounters.isWalkable(level, at), "Blocked basement aisle at " + at);
            }
        }
        for (int floor : new int[]{0, SnowLaboratory.UPPER}) {
            for (int z = 12; z <= SnowLaboratory.DEPTH - 13; z++) {
                var pos = layout.labBlock(96, floor + SnowLaboratory.CEILING_OFFSET, z);
                boolean lit = (z - 12) % SnowLaboratory.CEILING_LIGHT_PITCH < 2;
                require(level.getBlockState(pos).is(lit ? Blocks.SEA_LANTERN : Blocks.LIGHT_GRAY_CONCRETE),
                        "Interrupted laboratory east gallery lighting at " + pos);
            }
        }
        for (var room : layout.laboratory.storeys().getLast().rooms()) {
            if (room.use() != SnowLaboratory.Use.MAIN) continue;
            var door = room.door();
            for (int x = door.x() - 1; x <= door.x() + 1; x++) {
                var at = layout.labBlock(x, SnowLaboratory.ROOF + 4, door.z());
                require(level.isEmptyBlock(at) && level.getBlockState(at.above()).is(Blocks.WHITE_CONCRETE),
                        "Roof terrace opening must be four blocks high at " + at);
            }
        }
        for (int x = 12; x <= 96; x++) {
            var pos = layout.labBlock(x, SnowLaboratory.BASEMENT, SnowLaboratory.AXIS);
            require(level.getBlockState(pos).is(Blocks.GLOWSTONE) == ((x - 12) % 3 == 0),
                    "Basement glowstone spacing at " + x);
            var ceiling = pos.above(SnowLaboratory.CEILING_OFFSET);
            var material = (x - 12) % 5 < 2 ? Blocks.SEA_LANTERN : Blocks.LIGHT_GRAY_CONCRETE;
            require(level.getBlockState(ceiling).is(material)
                            && level.isEmptyBlock(ceiling.below(SnowLaboratory.CLEAR_HEIGHT)),
                    "Basement ceiling or clear height at " + x);
        }
        require(level.getBlockState(layout.labBlock(SnowLaboratory.COURT_DOOR, 6, 42)).is(Blocks.GRAY_CONCRETE),
                "The courtyard canopy is missing its gray fascia");
        var soffit = level.getBlockState(layout.labBlock(SnowLaboratory.COURT_DOOR, 5, 42));
        require(soffit.is(Craftov.WHITE_CONCRETE_STAIRS.get()) && soffit.getValue(StairBlock.HALF) == Half.TOP
                        && soffit.getValue(StairBlock.FACING) == Direction.NORTH,
                "The north wing canopy must use a stair soffit facing back into the wall");
        var canopyCap = level.getBlockState(layout.labBlock(SnowLaboratory.COURT_DOOR, 7, 42));
        require(canopyCap.is(Craftov.WHITE_CONCRETE_SLAB.get()) && canopyCap.getValue(SlabBlock.TYPE) == SlabType.BOTTOM,
                "The courtyard canopy is missing its concrete slab cap");
    }

    private static void verifyRoofEdge(ServerLevel level, BlockPos pos) {
        require(level.getBlockState(pos).is(Blocks.SMOOTH_QUARTZ)
                        && level.getBlockState(pos.above()).is(Blocks.WHITE_CONCRETE)
                        && level.getBlockState(pos.above(2)).is(Blocks.SMOOTH_QUARTZ_SLAB),
                "Laboratory parapet interrupted at " + pos);
    }

    private static void verifyStairLanding(ServerLevel level, SnowLayout layout, int floor, SnowLaboratory.Room room) {
        var bounds = room.bounds();
        for (int x = bounds.minX(); x < bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z < bounds.maxZ(); z++) {
                var pos = layout.labBlock(x, floor, z);
                if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.below()) || !level.isEmptyBlock(pos.below(2))
                        || !level.isEmptyBlock(pos.above()) || !level.isEmptyBlock(pos.above(2))) continue;
                for (var direction : Direction.Plane.HORIZONTAL) {
                    var rim = pos.relative(direction).above();
                    require(!RaidEncounters.isWalkable(level, rim), "Unguarded stair opening beside " + rim);
                }
            }
        }
    }

    private static void requireRoute(net.minecraft.world.entity.Mob probe, BlockPos from, BlockPos to) {
        var start = Vec3.atBottomCenterOf(from);
        probe.setPos(start.x, start.y, start.z);
        probe.setOnGround(true);
        var path = probe.getNavigation().createPath(to, 0);
        require(path != null && path.canReach()
                        || from.getY() != to.getY() && playerCanWalk(probe.level(), from, to),
                "Laboratory path blocked between " + from + " and " + to);
    }

    // A winding stair admits a player using the edges of the steps even where a
    // mob cannot navigate block centers. Check the actual assembled collision shapes.
    private static boolean playerCanWalk(net.minecraft.world.level.Level level, BlockPos from, BlockPos to) {
        var start = new BlockPos(from.getX() * 4 + 2, from.getY() * 2, from.getZ() * 4 + 2);
        var end = new BlockPos(to.getX() * 4 + 2, to.getY() * 2, to.getZ() * 4 + 2);
        int minX = Math.min(start.getX(), end.getX()) - 96;
        int maxX = Math.max(start.getX(), end.getX()) + 96;
        int minZ = Math.min(start.getZ(), end.getZ()) - 96;
        int maxZ = Math.max(start.getZ(), end.getZ()) + 96;
        int minY = Math.min(start.getY(), end.getY());
        int maxY = Math.max(start.getY(), end.getY());
        var queue = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty()) {
            var at = queue.removeFirst();
            if (at.equals(end)) return true;
            for (var direction : Direction.Plane.HORIZONTAL) {
                for (int rise : new int[]{0, 1, -1, -2}) {
                    var next = at.relative(direction).above(rise);
                    if (next.getX() < minX || next.getX() > maxX || next.getZ() < minZ || next.getZ() > maxZ
                            || next.getY() < minY || next.getY() > maxY || visited.contains(next)) continue;
                    var box = playerBox(next.getX() / 4.0, next.getY() / 2.0, next.getZ() / 4.0);
                    if (!level.noCollision(box) || level.noCollision(box.move(0, -0.06, 0))) continue;
                    var across = playerBox((at.getX() + next.getX()) / 8.0,
                            Math.max(at.getY(), next.getY()) / 2.0, (at.getZ() + next.getZ()) / 8.0);
                    if (!level.noCollision(across)) continue;
                    visited.add(next);
                    queue.addLast(next);
                }
            }
        }
        return false;
    }

    private static AABB playerBox(double x, double y, double z) {
        return new AABB(x - 0.3, y + 0.001, z - 0.3, x + 0.3, y + 1.8, z + 0.3);
    }

    private static void verifyIceTrack(ServerLevel level, SnowIceTrack.Plan track) {
        var positions = new HashSet<BlockPos>();
        track.spawnBoats(level, boat -> {
            var pos = boat.blockPosition();
            require(positions.add(pos) && level.noCollision(boat)
                            && level.getBlockState(pos.below()).is(Blocks.PACKED_ICE)
                            && boat.getGroundFriction() >= Blocks.PACKED_ICE.getFriction(),
                    "Ice track starting grid has no room or ice under a boat at " + pos);
            return true;
        });
        require(positions.equals(new HashSet<>(track.boatGrid())), "Incorrect ice track starting grid");
        Craftov.LOG.info("Validated Frostfield ice track starting grid at {}", track.entrance());
    }

    private static void verifyRoster(List<RaidEncounters.Encounter> encounters, SnowLayout layout, int squad,
                                     BlockPos spawn, List<ArenaWorld.Exit> exits) {
        var roomGuards = encounters.stream().filter(encounter -> encounter.duty() == RaidEncounters.Duty.SNOW_LAB_GUARD).toList();
        var ambushes = encounters.stream().filter(encounter -> encounter.duty() == RaidEncounters.Duty.SNOW_AMBUSH).toList();
        var base = encounters.stream().filter(encounter -> encounter.duty() != RaidEncounters.Duty.SNOW_LAB_GUARD
                && encounter.duty() != RaidEncounters.Duty.SNOW_AMBUSH).toList();
        var groups = base.stream().collect(Collectors.groupingBy(RaidEncounters.Encounter::group, Collectors.counting()));
        for (var entry : groups.entrySet()) {
            int group = entry.getKey();
            long size = entry.getValue();
            var members = base.stream().filter(encounter -> encounter.group() == group).toList();
            boolean ordinaryRoad = group >= SnowDefense.FIRST_SQUAD && group < RaidAmbushes.GROUP_BASE
                    && members.stream().allMatch(encounter -> encounter.garrison() == null);
            if (ordinaryRoad) {
                require(size >= 1 && size <= 4, "Invalid ordinary road patrol size: " + group + "=" + size);
                require(members.stream().allMatch(encounter -> encounter.duty() == RaidEncounters.Duty.SNOW_PATROL
                                || encounter.duty() == RaidEncounters.Duty.SNOW_FIREBALL),
                        "Ordinary road patrol has a non-road duty in group " + group);
            } else {
                require(size >= 2 && size <= 5, "Invalid squad size: " + group + "=" + size);
            }
        }
        require(groups.get(SnowDefense.COMMAND) == 5, "Missing commander escorts");
        var command = base.stream().filter(encounter -> encounter.group() == SnowDefense.COMMAND).toList();
        require(command.stream().filter(encounter -> encounter.duty() == RaidEncounters.Duty.SNOW_COMMANDER).count() == 1
                        && command.stream().allMatch(encounter -> encounter.duty() == RaidEncounters.Duty.SNOW_COMMANDER
                        || encounter.duty().elite()), "Invalid command squad roles");
        int stairExpected = squad == 1 ? 3 : squad == 2 ? 4 : 5;
        int courtyardExpected = squad <= 2 ? 3 : 4;
        int stationExpected = squad == 1 ? 2 : 3;
        int reserveExpected = squad <= 2 ? 3 : 4;
        require(groups.get(SnowDefense.STAIR) == stairExpected, "Wrong stair squad roster");
        require(base.stream().filter(encounter -> encounter.group() == SnowDefense.STAIR)
                        .allMatch(encounter -> encounter.duty() == RaidEncounters.Duty.SNOW_STAIR),
                "Stair squad has non-stair roles");
        require(groups.get(SnowDefense.COURTYARD) == courtyardExpected, "Wrong courtyard squad roster");
        require(base.stream().filter(encounter -> encounter.group() == SnowDefense.COURTYARD)
                        .allMatch(encounter -> encounter.duty() == RaidEncounters.Duty.SNOW_PATROL
                                || encounter.duty() == RaidEncounters.Duty.SNOW_FIREBALL),
                "Courtyard squad has invalid roles");
        require(groups.get(SnowDefense.STATION_PATROL) == stationExpected, "Wrong research station roster");
        require(base.stream().filter(encounter -> encounter.group() == SnowDefense.STATION_PATROL)
                        .allMatch(encounter -> encounter.duty() == RaidEncounters.Duty.SNOW_PATROL),
                "Station patrol has non-patrol roles");
        for (int group : new int[]{SnowDefense.WEST_RESERVE, SnowDefense.EAST_RESERVE}) {
            require(groups.get(group) == reserveExpected, "Wrong reserve squad roster: " + group);
            require(base.stream().filter(encounter -> encounter.group() == group)
                            .allMatch(encounter -> encounter.duty() == RaidEncounters.Duty.SNOW_PATROL),
                    "Reserve squad has non-patrol roles: " + group);
        }
        var ambushGroups = ambushes.stream().collect(Collectors.groupingBy(RaidEncounters.Encounter::group));
        require(ambushGroups.size() <= RaidAmbushes.maxSquads(squad), "Too many ambush squads: " + ambushGroups.size());
        if (squad == 1) require(ambushGroups.size() <= 1, "Solo raid has too many ambush squads");
        for (var entry : ambushGroups.entrySet()) {
            require(entry.getKey() >= RaidAmbushes.GROUP_BASE && !groups.containsKey(entry.getKey())
                            && !roomGuards.stream().anyMatch(guard -> guard.group() == entry.getKey()),
                    "Ambush group collides with another squad: " + entry.getKey());
            require(entry.getValue().size() == RaidAmbushes.members(squad),
                    "Wrong ambush squad size for group " + entry.getKey() + ": " + entry.getValue().size());
            require(entry.getValue().stream().allMatch(encounter -> encounter.duty() == RaidEncounters.Duty.SNOW_AMBUSH
                            && encounter.ambush() != null && !RaidAmbushes.inSafeZone(encounter.pos(), spawn, exits)),
                    "Invalid ambush post or safe-zone intrusion in group " + entry.getKey());
        }
        require(encounters.stream().map(RaidEncounters.Encounter::pos).distinct().count() == encounters.size(), "Overlapping posts");
        require(roomGuards.stream().noneMatch(encounter -> groups.containsKey(encounter.group())), "Room guards added to existing squads");
        require(roomGuards.stream().noneMatch(encounter -> ambushGroups.containsKey(encounter.group())),
                "Room guards added to ambush squads");
        var remaining = new HashSet<>(roomGuards);
        for (var storey : layout.laboratory.storeys()) {
            for (var room : storey.rooms()) {
                if (!room.hasRoomGuards()) continue;
                var bounds = layout.labRect(room.bounds());
                var members = roomGuards.stream().filter(encounter -> encounter.pos().getY() == SnowLayout.FLOOR + storey.floor() + 1
                        && bounds.contains(encounter.pos().getX(), encounter.pos().getZ())).toList();
                require(members.size() == 1 || members.size() == 2, "Wrong room guard count in " + room);
                require(members.stream().map(RaidEncounters.Encounter::group).distinct().count() == 1, "Room guards split into squads");
                remaining.removeAll(members);
            }
        }
        require(remaining.isEmpty(), "Room guards stationed outside laboratory rooms");
        require(roomGuards.stream().allMatch(encounter -> encounter.profile().health() == 22 && encounter.profile().armor() == 1
                && encounter.profile().weapons().stream().allMatch(weapon -> weapon.style() == RaidConfig.WeaponStyle.SMG
                        || weapon.style() == RaidConfig.WeaponStyle.SHOTGUN)), "Incorrect room guard loadout");
        var staffing = RaidStaffing.forSquad(squad).snowSites;
        int[] expected = {staffing.outer(), staffing.middle(), staffing.deep(), staffing.interior()};
        int[] actual = new int[4];
        for (var encounter : base) {
            actual[encounter.duty().laboratory() ? 3 : layout.region(encounter.pos().getX(), encounter.pos().getZ())]++;
        }
        require(java.util.Arrays.equals(expected, actual), "Wrong regional distribution: " + java.util.Arrays.toString(actual));
        if (squad == 4) {
            Craftov.LOG.info("Validated {} base guards, {} additional laboratory room guards and {} ambush guards",
                    base.size(), roomGuards.size(), ambushes.size());
            long elites = encounters.stream().filter(encounter -> encounter.duty().elite()).count();
            require(elites >= 12 && elites <= 16, "Wrong number of elite guards: " + elites);
        }
    }

    private static void verifyStairs(ServerLevel level, SnowArena snow, SnowLayout layout) {
        for (var station : layout.stations) {
            var metro = new SnowMetro(station);
            boolean research = station.headhouse().model() == SnowLayout.Model.RESEARCH_STATION;
            var platform = metro.at(10, SnowLayout.RAIL, 13);
            var entrance = research ? metro.at(-13, SnowLayout.FLOOR + 3, 19) : metro.at(-11, SnowLayout.FLOOR + 1, 20);
            require(playerCanWalk(level, platform, entrance),
                    "Cannot walk from the platform up to " + station.headhouse().model());
            require(playerCanWalk(level, entrance, platform),
                    "Cannot walk down to the platform in " + station.headhouse().model());
            if (research) {
                var street = metro.at(-20, SnowLayout.FLOOR + 1, 19);
                require(playerCanWalk(level, street, entrance) && playerCanWalk(level, entrance, street),
                        "Cannot walk between the research station approach and the street");
            }
            if (station.headhouse().model() == SnowLayout.Model.FIELD_STATION) {
                var foot = station.headhouse().at(26, 7);
                var deck = station.headhouse().at(26, 13);
                require(playerCanWalk(level, new BlockPos(foot.x(), SnowLayout.FLOOR + 1, foot.z()),
                                new BlockPos(deck.x(), SnowLayout.FLOOR + 6, deck.z())),
                        "Cannot walk up to the field station loading gallery");
                for (int depth = 13; depth <= 23; depth++) {
                    var edge = station.headhouse().at(22, depth);
                    var guard = new BlockPos(edge.x(), SnowLayout.FLOOR + 6, edge.z());
                    require(level.getBlockState(guard).isCollisionShapeFullBlock(level, guard)
                                    && level.getBlockState(guard.above()).isCollisionShapeFullBlock(level, guard.above()),
                            "Gap in the field station gallery guard at " + guard);
                }
            }
            for (int along = -10; along <= 0; along++) {
                for (int side = 17; side <= 23; side++) {
                    if (along == 0 || side == 17 || side == 23) {
                        var curb = metro.at(along, SnowLayout.FLOOR + 1, side);
                        require(level.getBlockState(curb).is(Blocks.POLISHED_DEEPSLATE)
                                        && level.getBlockState(curb.above()).is(Blocks.LIGHT_BLUE_STAINED_GLASS),
                                "Gap in the station stair parapet at " + curb);
                    }
                }
            }
            // Both turns end at solid walls rather than a floor edge over another flight.
            for (int[] turn : new int[][]{{9, SnowLayout.FLOOR - 10}, {-12, SnowLayout.RAIL + 16}}) {
                for (int side = 15; side <= 22; side++) {
                    var wall = metro.at(turn[0], turn[1] + 1, side);
                    require(level.getBlockState(wall).isCollisionShapeFullBlock(level, wall)
                                    && level.getBlockState(wall.above()).isCollisionShapeFullBlock(level, wall.above()),
                            "Open end of a station stair landing at " + wall);
                }
            }
        }
        var metro = new SnowMetro(layout.stations.getLast());
        var stair = snow.stairDefense();
        require(RaidSentries.canMount(level, stair.sentry(), Direction.UP), "Invalid station sentry mount");
        var muzzle = Vec3.atBottomCenterOf(stair.sentry()).add(0, 0.6, 0);
        int exposed = 0;
        for (int along = -10; along <= -4; along++) {
            for (int side = 18; side <= 22; side++) {
                int floor = SnowLayout.FLOOR - (along + 11) / 2;
                var feet = Vec3.atBottomCenterOf(metro.at(along, floor + 1, side));
                var eye = feet.add(0, 1.62, 0);
                if (stair.lane().contains(feet) && unobstructed(level, muzzle, eye)) exposed++;
            }
        }
        require(exposed >= 4, "Station sentry does not cover enough upper steps: " + exposed);
        require(!stair.lane().contains(Vec3.atBottomCenterOf(metro.at(6, SnowLayout.FLOOR - 9, 20))),
                "Station sentry can target the lower landing");

        var upperSeal = metro.at(-6, SnowLayout.FLOOR, 20);
        var lowerSeal = metro.at(10, SnowLayout.RAIL, 14);
        var savedUpper = level.getBlockState(upperSeal);
        var savedLower = level.getBlockState(lowerSeal);
        var tread = metro.at(-6, SnowLayout.FLOOR - 2, 20);
        var savedTread = level.getBlockState(tread);
        metro.damageStairs(level);
        require(level.getBlockState(upperSeal).is(Blocks.REINFORCED_DEEPSLATE)
                        && level.getBlockState(lowerSeal).is(Blocks.REINFORCED_DEEPSLATE)
                        && level.isEmptyBlock(tread)
                        && metro.protectsDamagedStairs(upperSeal) && metro.protectsDamagedStairs(lowerSeal),
                "The damaged station did not seal both ends of the stairwell");
        var platform = metro.at(10, SnowLayout.RAIL, 13);
        var bottomLanding = metro.at(10, SnowLayout.RAIL, 19);
        require(!playerCanWalk(level, platform, bottomLanding), "The platform can bypass the damaged stairway seal");
        metro.repair(level);
        require(level.getBlockState(upperSeal) == savedUpper && level.getBlockState(lowerSeal) == savedLower
                        && level.getBlockState(tread) == savedTread && !metro.protectsDamagedStairs(upperSeal),
                "Station repair did not restore the stairway");
        require(playerCanWalk(level, platform, bottomLanding), "Station repair did not reopen the way from the platform");
    }

    private static boolean unobstructed(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private SnowDefenseRuntimeCheck() {}
}

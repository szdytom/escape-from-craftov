package dev.craftov;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import static dev.craftov.RaidDevelopments.Kind.*;
import static dev.craftov.RaidLayout.*;

final class FieldOperations {
    private static final String DOCUMENT = "craftov_objective";
    private static final String SEED = "craftov_raid_seed";
    private static final String DESERT_EAGLE_RAID = "craftov_desert_eagle_raid";
    private static final TagKey<Block> BREACH_OBJECTIVE_BLOCKS = TagKey.create(Registries.BLOCK, Craftov.id("breachable"));

    private enum Action { RECORD, TAKE, DELIVER }
    private record Target(String label, String objective, Action action, String document) {}
    record Recovery(UUID player, boolean east, List<ItemStack> items) {}

    private final long seed;
    private final RaidDestination destination;
    private final ServerLevel level;
    private final Layout layout;
    private final RaidConfig.District district;
    private final Set<String> pending;
    private final ServiceBridge serviceBridge;
    private final SnowArena snow;
    private final Map<BlockPos, Target> targets = new LinkedHashMap<>();
    private final List<RaidMap.Site> objectiveSites = new ArrayList<>();
    private final Set<BlockPos> used = new HashSet<>();
    private final Set<String> completed = new HashSet<>();
    private final Map<String, Integer> countedKills = new LinkedHashMap<>();
    private final List<FishingSpots.Spot> fishingSpots;
    private final Map<UUID, Map<String, Integer>> fishingCatches = new LinkedHashMap<>();
    private final Set<String> fishedDocuments = new HashSet<>();
    private boolean eastBreach;

    FieldOperations(ServerLevel level, ArenaWorld.Site site, RaidConfig.District district, Set<String> pending,
                    RaidDestination destination, long seed, ServiceBridge serviceBridge, SnowArena snow) {
        this.level = level;
        this.layout = site.layout();
        this.district = district;
        this.pending = pending;
        this.destination = destination;
        this.seed = seed;
        this.serviceBridge = serviceBridge;
        this.snow = snow;
        fishingSpots = FishingSpots.plan(destination, layout);
        if (destination == RaidDestination.YARD) yard();
        else if (destination == RaidDestination.CINDER) cinder(site.wardenCache());
        else snow();
    }

    private void yard() {
        var repair = layout.parcels().stream().filter(parcel -> parcel.kind() == MOTOR_POOL)
                .min(java.util.Comparator.comparingInt(parcel -> parcel.gate().z()))
                .map(RaidDevelopments.Parcel::gate).orElseGet(() -> building("motor_workshop"));
        take("line_plan", repair);
        take("motor_pool_order", repair);
        if (pending("bridge_repair")) {
            take("bridge_fuse", "bridge_repair", near(layout.start()), "bridge_fuse");
            var station = serviceBridge.station();
            setTarget(ArenaWorld.deckPosition(layout, station.x(), station.z()),
                    new Target("bridge_repair", "bridge_repair", Action.DELIVER, "bridge_fuse"));
        }
        record("rail_survey", parcel(RAIL_TERMINAL).gate());
        take("inspection_record", parcel(SECURITY_YARD).gate());
        take("armory_ledger", inside(layout.high()));
        take("armory_dispatch", near(layout.high()));
        take("bolt_action_register", layout.high().rear());
        take("inspection_supply_order", parcel(SECURITY_YARD).local(25, 8));
        take("discarded_log", parcel(SECURITY_YARD).local(25, 8));
        record("bridge_road", bridge(RoadKind.HIGHWAY_BRIDGE));
        record("bridge_service", bridge(RoadKind.SERVICE_BRIDGE));
        record("bridge_foot", bridge(RoadKind.FOOTBRIDGE));
        take("rail_parcel", "rail_delivery", parcel(SERVICE_ROW).gate(), "rail_parcel");
        deliver("rail_delivery", parcel(RAIL_TERMINAL).gate(), "rail_parcel");
        take("chief_hat", building("break_room"));
        take("lost_radio", parcel(RAIL_TERMINAL).local(22, 7));
        record("empty_truck", parcel(SECURITY_YARD).gate());

        int wrong = Math.floorMod(seed, 3);
        var depot = parcel(DISTRIBUTION);
        take("loading_bay_order", depot.gate());
        String[] seals = {"seal_a", "seal_b", "seal_c"};
        for (int i = 0; i < seals.length; i++) {
            Point point = depot.local(30 + i * 8, 4);
            if (i == wrong && pending("wrong_manifest")) {
                place(point, new Target(seals[i], "wrong_manifest", Action.TAKE, "wrong_manifest"));
            } else {
                record(seals[i], point);
            }
        }
    }

    private void cinder(BlockPos wardenCache) {
        take("survey_notes", near(cinderBuilding("basalt_survey", Role.SERVICE)));
        if (pending("cinder_freight")) {
            var keep = layout.high();
            place(keep.at(keep.size().width() - 4, keep.size().depth() - 4),
                    new Target("cinder_freight_check", "cinder_freight_check", Action.RECORD, ""));
        }
        take("cinder_freight", inside(layout.high()));
        take("cold_package", "hot_return", near(layout.start()), "cold_package");
        deliver("hot_return", near(cinderBuilding("ash_kilns", Role.SERVICE)), "cold_package");
        var belfry = cinderBuilding("cracked_belfry", Role.BONDED);
        take("belfry_clock", belfry.at(belfry.size().width() / 2, 8));
        var dock = cinderBuilding("obsidian_docks", Role.FREIGHT);
        take("dock_log", dock.at(dock.size().width() / 2, 9));
        record("cinder_dispatch_record", dock.at(4, 5));
        take(Operations.CINDER_DISPATCH, dock.at(dock.size().width() - 5, 13));
        if (pending(Operations.CINDER_SUPPLY_ORDER) && wardenCache != null) {
            objectiveSites.add(marker(wardenCache.getX(), wardenCache.getZ(), Operations.CINDER_SUPPLY_ORDER));
        }
        if (pending(Operations.CINDER_BRIDGE_SENTRIES)) {
            layout.crossings().stream().filter(this::westRiverSentryBridge).forEach(crossing ->
                    objectiveSites.add(marker((crossing.west().x() + crossing.east().x()) / 2,
                            crossing.west().z(), Operations.CINDER_BRIDGE_SENTRIES)));
        }
    }

    private void snow() {
        if (pending(Operations.SNOW_METRO_RIDE)) {
            var entrance = snow.lakesideMetroEntrance();
            objectiveSites.add(marker(entrance.x(), entrance.z(), Operations.SNOW_METRO_RIDE));
        }
        if (pending(Operations.METRO_REPAIR)) {
            setTarget(snow.questPoint(SnowLayout.Model.SNOWPLOW),
                    new Target("snow_stair_kit", Operations.METRO_REPAIR, Action.TAKE, "snow_stair_kit"));
            setTarget(snow.metroConsole(), new Target(Operations.METRO_REPAIR, Operations.METRO_REPAIR,
                    Action.DELIVER, "snow_stair_kit"));
        }
        if (pending(Operations.SNOW_SUPPLY)) {
            setTarget(snow.questPoint(SnowLayout.Model.CRAWLER_SHOP),
                    new Target(Operations.SNOW_SUPPLY, Operations.SNOW_SUPPLY, Action.TAKE, Operations.SNOW_SUPPLY));
        }
        if (pending(Operations.SNOW_SAMPLES)) {
            setTarget(snow.samplePoint(),
                    new Target(Operations.SNOW_SAMPLES, Operations.SNOW_SAMPLES, Action.TAKE, Operations.SNOW_SAMPLES));
        }
        if (pending(Operations.SNOW_RESCUE_LOG)) {
            setTarget(snow.questPoint(SnowLayout.Model.LAKE_RESCUE),
                    new Target(Operations.SNOW_RESCUE_LOG, Operations.SNOW_RESCUE_LOG, Action.TAKE,
                            Operations.SNOW_RESCUE_LOG));
        }
        if (pending(Operations.SNOW_WEATHER_READING)) {
            setTarget(snow.questPoint(SnowLayout.Model.SOUTH_WEATHER),
                    new Target(Operations.SNOW_WEATHER_READING, Operations.SNOW_WEATHER_READING, Action.RECORD, ""));
        }
        if (pending(Operations.SNOW_RADIO_CHECK)) {
            setTarget(snow.questPoint(SnowLayout.Model.RADIO_RELAY),
                    new Target(Operations.SNOW_RADIO_CHECK, Operations.SNOW_RADIO_CHECK, Action.RECORD, ""));
        }
    }

    boolean pending(String objective) {
        return pending.contains(objective);
    }

    void rideMetro(ServerPlayer player) {
        if (!pending(Operations.SNOW_METRO_RIDE) || !(player.getVehicle() instanceof Minecart cart)
                || cart.getBlockY() != SnowLayout.RAIL || cart.getDeltaMovement().horizontalDistanceSqr() < 0.01) return;
        if (completed.add(Operations.SNOW_METRO_RIDE)) {
            player.sendSystemMessage(Component.translatable("quest.craftov.field_logged",
                    QuestBook.objective(Operations.SNOW_METRO_RIDE)));
        }
    }

    void blastSentry() {
        if (pending(Operations.SENTRY_BLAST)) completed.add(Operations.SENTRY_BLAST);
    }

    void useSentryBypass() {
        if (pending(Operations.SENTRY_BYPASS)) completed.add(Operations.SENTRY_BYPASS);
    }

    private void take(String objective, Point point) {
        take(objective, objective, point, objective);
    }

    private void take(String label, String objective, Point point, String document) {
        if (pending(objective)) place(point, new Target(label, objective, Action.TAKE, document));
    }

    private void deliver(String objective, Point point, String document) {
        if (pending(objective)) place(point, new Target(objective, objective, Action.DELIVER, document));
    }

    private void record(String objective, Point point) {
        if (pending(objective)) place(point, new Target(objective, objective, Action.RECORD, ""));
    }

    private RaidDevelopments.Parcel parcel(RaidDevelopments.Kind kind) {
        return layout.parcels().stream().filter(parcel -> parcel.kind() == kind).findFirst().orElseThrow();
    }

    private Point building(String key) {
        return layout.buildings().stream()
                .filter(building -> district.modules().get(building.role()).get(building.variant()).structure().getPath()
                        .endsWith("/" + key))
                .findFirst().map(FieldOperations::near)
                .orElseGet(() -> layout.buildings().stream().filter(building -> building.role() == Role.SERVICE)
                        .findFirst().map(FieldOperations::near).orElseThrow());
    }

    private Building cinderBuilding(String key, Role bank) {
        var sites = layout.buildings().stream().filter(building -> building.role() == bank).toList();
        return sites.stream().filter(building -> district.modules().get(bank).get(building.variant()).structure().getPath()
                        .endsWith("/" + key))
                .findFirst().orElseGet(sites::getFirst);
    }

    private Point bridge(RoadKind kind) {
        var crossing = layout.crossings().stream().filter(value -> value.kind() == kind).findFirst().orElseThrow();
        return new Point((crossing.west().x() + crossing.east().x()) / 2, crossing.west().z());
    }

    private static Point near(Building building) {
        return building.door().step(building.front(), 3);
    }

    private static Point inside(Building building) {
        return building.at(building.size().width() / 2 + 2, 3);
    }

    private void place(Point anchor, Target target) {
        // Keep the interactive block out of doorways and leave a neighboring square to stand on.
        BlockPos fallback = null;
        var camp = layout.traderCamp();
        var campBounds = camp == null ? null : camp.bounds();
        for (int distance = 0; distance <= 7; distance++) {
            for (int dx = -distance; dx <= distance; dx++) {
                for (int dz = -distance; dz <= distance; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) != distance) continue;
                    int x = anchor.x() + dx;
                    int z = anchor.z() + dz;
                    if (campBounds != null && campBounds.contains(x, z)) continue;
                    BlockPos feet = ArenaWorld.deckPosition(layout, x, z);
                    if (!ArenaWorld.inside(Vec3.atCenterOf(feet)) || targets.containsKey(feet) || targets.containsKey(feet.below())
                            || !level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above())) continue;
                    var floor = level.getBlockState(feet.below());
                    if (!floor.blocksMotion() || (destination == RaidDestination.CINDER
                            && floor.is(CinderRoadLights.BULB.getBlock()))) continue;
                    if (fallback == null) fallback = feet;
                    if (adjacentWalkable(feet) < 2 || layout.terrain().road(x, z)) continue;
                    setTarget(feet, target);
                    return;
                }
            }
        }
        // In a narrow route, use the standing surface itself as the interactive marker.
        if (fallback != null) {
            level.setBlock(fallback.below(), Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            targets.put(fallback.below(), target);
            return;
        }
        throw new IllegalStateException("Could not place quest target " + target.label + " near " + anchor);
    }

    private int adjacentWalkable(BlockPos feet) {
        int count = 0;
        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var neighbor = feet.relative(direction);
            if (level.isEmptyBlock(neighbor) && level.isEmptyBlock(neighbor.above())
                    && level.getBlockState(neighbor.below()).blocksMotion()) count++;
        }
        return count;
    }

    private void setTarget(BlockPos pos, Target target) {
        level.setBlock(pos, Blocks.LODESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        targets.put(pos, target);
    }

    List<RaidMap.Site> markers() {
        var sites = new ArrayList<>(objectiveSites);
        targets.forEach((pos, target) -> sites.add(marker(pos.getX(), pos.getZ(), target.label)));
        for (var spot : fishingSpots) {
            if (pending(spot.objective())) sites.add(marker(spot.shore().x(), spot.shore().z(), spot.objective()));
            else if (destination == RaidDestination.CINDER) {
                sites.add(marker(spot.shore().x(), spot.shore().z(), spot.objective() + "_site"));
            }
        }
        if (destination == RaidDestination.YARD && pending(Operations.FISH_TRIAL)) {
            var shore = fishingSpots.getFirst().shore();
            sites.add(marker(shore.x(), shore.z(), Operations.FISH_TRIAL));
        }
        return sites;
    }

    boolean lavaFishing(BlockPos bobber) {
        return destination == RaidDestination.CINDER && fishingSpots.stream().anyMatch(spot -> spot.contains(bobber));
    }

    void addFishingDocument(ServerPlayer player, BlockPos bobber, List<ItemStack> drops) {
        for (var spot : fishingSpots) {
            if (spot.document() && pending(spot.objective()) && !fishedDocuments.contains(spot.objective())
                    && spot.reached(bobber, player.blockPosition())) drops.add(document(spot.objective(), seed));
        }
    }

    void fishingCatch(ServerPlayer player, BlockPos bobber, List<ItemStack> drops) {
        for (ItemStack stack : drops) {
            String id = documentId(stack);
            if (id.equals(Operations.FISH_SPOOL) || id.equals(Operations.FISH_TACKLE)) fishedDocuments.add(id);
        }
        if (destination == RaidDestination.YARD && pending(Operations.FISH_TRIAL)
                && FishingSpots.westRiver(layout.terrain(), bobber, player.blockPosition())) {
            countCatch(player, Operations.FISH_TRIAL);
        }
        for (var spot : fishingSpots) {
            if (!spot.document() && pending(spot.objective()) && spot.reached(bobber, player.blockPosition())) {
                countCatch(player, spot.objective());
            }
        }
    }

    private void countCatch(ServerPlayer player, String objective) {
        var catches = fishingCatches.computeIfAbsent(player.getUUID(), unused -> new LinkedHashMap<>());
        catches.compute(objective, (id, previous) -> previous == null ? 1
                : Math.min(previous + 1, Operations.objective(id).target()));
    }

    private static RaidMap.Site marker(int x, int z, String label) {
        var point = new Point(x, z);
        return new RaidMap.Site(RaidMap.Kind.OBJECTIVE, Rect.between(point, point), point, label);
    }

    boolean isTarget(BlockPos pos) {
        return targets.containsKey(pos);
    }

    boolean interact(BlockPos pos, ServerPlayer player) {
        var target = targets.get(pos);
        if (target == null) return false;
        if (used.contains(pos)) return true;
        var feedback = Component.translatable("quest.craftov.field_logged", QuestBook.objective(target.label));
        switch (target.action) {
            case RECORD -> completed.add(target.objective);
            case TAKE -> {
                if (target.document.equals("cinder_freight") && !completed.contains("cinder_freight_check")) {
                    player.sendSystemMessage(Component.translatable("quest.craftov.cinder_freight_check_needed"));
                    return true;
                }
                if (!player.getInventory().add(document(target.document, seed))) {
                    player.sendSystemMessage(Component.translatable("quest.craftov.inventory_full"));
                    return true;
                }
                if (target.document.equals("wrong_manifest")) completed.add(target.label);
                if (target.document.equals(Operations.SNOW_SAMPLES)) Craftov.snowSampleTaken(pos);
            }
            case DELIVER -> {
                if (!deliverDocument(target.document, player)) {
                    player.sendSystemMessage(Component.translatable("quest.craftov.needs_document",
                            QuestBook.objective(target.document)));
                    return true;
                }
                if (target.objective.equals("bridge_repair")) {
                    serviceBridge.repair(level);
                    feedback = Component.translatable("quest.craftov.bridge_repaired");
                } else if (target.objective.equals(Operations.METRO_REPAIR)) {
                    snow.repairMetro(level);
                    feedback = Component.translatable("quest.craftov.snow_metro_repaired");
                }
                completed.add(target.objective);
            }
        }
        used.add(pos);
        player.sendSystemMessage(feedback);
        return true;
    }

    private boolean deliverDocument(String document, ServerPlayer player) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (!document.equals(documentId(stack))) continue;
            stack.shrink(1);
            inventory.setChanged();
            return true;
        }
        return false;
    }

    static ItemStack document(String id, long seed) {
        var item = new ItemStack(id.equals("chief_hat") ? Items.LEATHER_HELMET : Craftov.FIELD_DOCUMENT.get());
        item.set(DataComponents.CUSTOM_NAME, Component.translatable("document.craftov." + id));
        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> {
            tag.putString(DOCUMENT, id);
            tag.putLong(SEED, seed);
        });
        return item;
    }

    static boolean isDocument(ItemStack stack) {
        var tag = stack.get(DataComponents.CUSTOM_DATA);
        return tag != null && tag.contains(DOCUMENT);
    }

    private String documentId(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(DOCUMENT)) return "";
        var tag = data.copyTag();
        return tag.getLong(SEED) == seed ? tag.getString(DOCUMENT) : "";
    }

    void kill(RaidEncounters.Encounter encounter, BlockPos pos, net.minecraft.resources.ResourceLocation gunId) {
        if (destination == RaidDestination.CINDER && pending(Operations.CINDER_BRIDGE_SENTRIES)
                && encounter.duty() == RaidEncounters.Duty.BRIDGE_SENTRY && encounter.objective() != null
                && layout.crossings().stream().filter(this::westRiverSentryBridge).anyMatch(crossing ->
                        atBridgeEnd(encounter.objective(), crossing.west()) || atBridgeEnd(encounter.objective(), crossing.east()))) {
            countedKills.merge(Operations.CINDER_BRIDGE_SENTRIES, 1, Integer::sum);
        }
        if (destination != RaidDestination.YARD) return;
        if (pending(Operations.BONDED_GUARDS) && encounter.profile().type() == RaidConfig.Threat.WARDEN
                && district(encounter.pos().getX()) == Role.BONDED) {
            countedKills.merge(Operations.BONDED_GUARDS, 1, Integer::sum);
        }
        if (pending("pistol_test") && encounter.profile().type() == RaidConfig.Threat.PATROL && district(pos.getX()) == Role.FREIGHT
                && Operations.pistol(gunId)) completed.add("pistol_test");
        if (pending("shotgun_test") && parcel(DISTRIBUTION).bounds().expand(24).contains(pos.getX(), pos.getZ())
                && Operations.shotgun(gunId)) {
            completed.add("shotgun_test");
        }
    }

    private boolean westRiverSentryBridge(RaidLayout.Crossing crossing) {
        return (crossing.kind() == RoadKind.HIGHWAY_BRIDGE || crossing.kind() == RoadKind.SERVICE_BRIDGE)
                && (crossing.west().x() + crossing.east().x()) / 2 == layout.terrain().river(crossing.west().z());
    }

    private static boolean atBridgeEnd(BlockPos objective, Point end) {
        return objective.getX() == end.x() && objective.getZ() == end.z();
    }

    void markDesertEagleRecovery(ItemStack weapon) {
        if (pending(Operations.RECOVER_DESERT_EAGLE) && Operations.DESERT_EAGLE.matches(weapon)) {
            CustomData.update(DataComponents.CUSTOM_DATA, weapon, tag -> tag.putLong(DESERT_EAGLE_RAID, seed));
        }
    }

    boolean recoveredDesertEagle(ItemStack stack) {
        if (!pending(Operations.RECOVER_DESERT_EAGLE) || !Operations.DESERT_EAGLE.matches(stack)) return false;
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(DESERT_EAGLE_RAID) && data.copyTag().getLong(DESERT_EAGLE_RAID) == seed;
    }

    void breach(BlockPos pos, BlockState state) {
        if (pending("east_breach") && destination == RaidDestination.YARD && district(pos.getX()) == Role.BONDED
                && state.is(BREACH_OBJECTIVE_BLOCKS) && pos.getY() > layout.walkingFloor(pos.getX(), pos.getZ())) {
            eastBreach = true;
        }
    }

    Map<String, Integer> extract(List<Recovery> recoveries) {
        var earned = new LinkedHashMap<>(countedKills);
        completed.stream().filter(id -> !id.equals("cinder_dispatch_record") && !id.equals("cinder_freight_check"))
                .forEach(id -> earned.put(id, 1));
        if (destination == RaidDestination.YARD && pending("yard_extract")) earned.put("yard_extract", 1);
        boolean east = recoveries.stream().anyMatch(Recovery::east);
        if (east && eastBreach) earned.put("east_breach", 1);
        if (!east) earned.remove("empty_truck");
        for (Recovery recovery : recoveries) {
            fishingCatches.getOrDefault(recovery.player(), Map.of())
                    .forEach((id, amount) -> earned.merge(id, amount, Integer::sum));
            for (ItemStack stack : recovery.items()) {
                if (recoveredDesertEagle(stack)) {
                    earned.merge(Operations.RECOVER_DESERT_EAGLE, 1, Integer::sum);
                    CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(DESERT_EAGLE_RAID));
                } else if (isDocument(stack)) {
                    String id = documentId(stack);
                    boolean needsEast = id.equals("cinder_freight") || id.equals(Operations.SNOW_SAMPLES);
                    boolean dispatch = id.equals(Operations.CINDER_DISPATCH);
                    if (pending(id) && (!needsEast || recovery.east())
                            && (!dispatch || completed.contains("cinder_dispatch_record"))) {
                        earned.put(id, 1);
                        if (dispatch) earned.put("cinder_dispatch_record", 1);
                    }
                    stack.setCount(0);
                }
            }
        }
        return earned;
    }
}

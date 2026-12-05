package dev.craftov;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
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

    private final long seed;
    private final RaidDestination destination;
    private final ServerLevel level;
    private final Layout layout;
    private final RaidConfig.District district;
    private final Set<String> pending;
    private final ServiceBridge serviceBridge;
    private final Map<BlockPos, Target> targets = new LinkedHashMap<>();
    private final Set<BlockPos> used = new HashSet<>();
    private final Set<String> completed = new HashSet<>();
    private boolean eastBreach;

    FieldOperations(ServerLevel level, ArenaWorld.Site site, RaidConfig.District district, Set<String> pending,
                    RaidDestination destination, long seed, ServiceBridge serviceBridge) {
        this.level = level;
        this.layout = site.layout();
        this.district = district;
        this.pending = pending;
        this.destination = destination;
        this.seed = seed;
        this.serviceBridge = serviceBridge;
        if (destination == RaidDestination.YARD) yard();
        else if (destination == RaidDestination.CINDER) cinder();
    }

    private void yard() {
        var repair = layout.parcels().stream().filter(parcel -> parcel.kind() == MOTOR_POOL)
                .min(java.util.Comparator.comparingInt(parcel -> parcel.gate().z()))
                .map(RaidDevelopments.Parcel::gate).orElseGet(() -> building("motor_workshop"));
        take("line_plan", repair);
        if (pending("bridge_repair")) {
            take("bridge_fuse", "bridge_repair", near(layout.start()), "bridge_fuse");
            var station = serviceBridge.station();
            setTarget(ArenaWorld.deckPosition(layout, station.x(), station.z()),
                    new Target("bridge_repair", "bridge_repair", Action.DELIVER, "bridge_fuse"));
        }
        record("rail_survey", parcel(RAIL_TERMINAL).gate());
        take("inspection_record", parcel(SECURITY_YARD).gate());
        take("armory_ledger", inside(layout.high()));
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

    private void cinder() {
        take("survey_notes", building("basalt_survey"));
        take("cinder_freight", inside(layout.high()));
        take("cold_package", "hot_return", near(layout.start()), "cold_package");
        deliver("hot_return", building("ash_kilns"), "cold_package");
        record("belfry_clock", building("cracked_belfry"));
        take("dock_log", building("obsidian_docks"));
    }

    boolean pending(String objective) {
        return pending.contains(objective);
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
                            || !level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above())
                            || !level.getBlockState(feet.below()).blocksMotion()) continue;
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
        List<RaidMap.Site> sites = new ArrayList<>();
        targets.forEach((pos, target) -> {
            var point = new Point(pos.getX(), pos.getZ());
            sites.add(new RaidMap.Site(RaidMap.Kind.OBJECTIVE, Rect.between(point, point), point, target.label));
        });
        return sites;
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
                if (!player.getInventory().add(document(target.document))) {
                    player.sendSystemMessage(Component.translatable("quest.craftov.inventory_full"));
                    return true;
                }
                if (target.document.equals("wrong_manifest")) completed.add(target.label);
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

    private ItemStack document(String id) {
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
        if (destination != RaidDestination.YARD) return;
        if (pending("pistol_test") && encounter.profile().type() == RaidConfig.Threat.PATROL && district(pos.getX()) == Role.FREIGHT
                && Operations.pistol(gunId)) completed.add("pistol_test");
        if (pending("shotgun_test") && parcel(DISTRIBUTION).bounds().expand(24).contains(pos.getX(), pos.getZ())
                && Operations.shotgun(gunId)) {
            completed.add("shotgun_test");
        }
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

    Map<String, Integer> extract(boolean east, List<ItemStack> recovered) {
        var earned = new LinkedHashMap<String, Integer>();
        completed.forEach(id -> earned.put(id, 1));
        if (destination == RaidDestination.YARD && pending("yard_extract")) earned.put("yard_extract", 1);
        if (east && eastBreach) earned.put("east_breach", 1);
        if (!east) earned.remove("empty_truck");
        for (ItemStack stack : recovered) {
            if (recoveredDesertEagle(stack)) {
                earned.merge(Operations.RECOVER_DESERT_EAGLE, 1, Integer::sum);
                CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(DESERT_EAGLE_RAID));
            } else if (isDocument(stack)) {
                String id = documentId(stack);
                if (pending(id) && (east || !id.equals("cinder_freight"))) earned.put(id, 1);
                stack.setCount(0);
            }
        }
        return earned;
    }
}

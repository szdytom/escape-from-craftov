package dev.craftov;

import com.google.gson.JsonObject;
import dev.craftov.RaidLayout.Facing;
import dev.craftov.RaidLayout.Point;
import dev.craftov.SnowLayout.Module;
import dev.searchablecrates.LootCrate;
import dev.searchablecrates.SearchableCrates;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static dev.craftov.SnowLayout.*;
import static dev.craftov.RaidEncounters.Duty;

final class SnowArena {
    private enum Supplies { RANDOM, FOOD, AMMO, MEDICINE, TACTICAL }
    private enum SupplyKind {
        GENERAL(SearchableCrates.LOOT_CRATE), MATERIAL(SearchableCrates.MATERIAL_CRATE),
        AMMO(SearchableCrates.AMMO_CRATE), TACTICAL(SearchableCrates.TACTICAL_CRATE);

        final Supplier<? extends Block> block;

        SupplyKind(Supplier<? extends Block> block) { this.block = block; }

        String id() { return name().toLowerCase(Locale.ROOT); }
    }
    private record SupplyPoint(BlockPos pos, SupplyKind kind) {}
    private record Replacement(BlockPos pos, boolean food, boolean surplus) {}
    private record SwapQuota(int ammo, int food, int general) {}

    private static final List<SwapQuota> SWAP_QUOTAS = List.of(
            new SwapQuota(6, 3, 6), new SwapQuota(7, 3, 4), new SwapQuota(5, 2, 4));
    private static final List<String> SUPPLY_TIERS = List.of("outer", "supply", "research");
    private static final List<String> SUPPLY_ATTACHMENTS = List.of("muzzle_silencer_knight_qd", "scope_lpvo_1_6");
    private static final List<String> RESEARCH_ATTACHMENTS = List.of(
            "muzzle_silencer_knight_qd", "scope_lpvo_1_6", "scope_mk4ert", "stock_psg", "muzzle_silencer_sg");

    enum Guard {
        PATROL("MK18", "mk18", "556x45", RaidConfig.Threat.PATROL, RaidConfig.WeaponStyle.STANDARD, 24, 1),
        FACILITY("HK MK23", "hk_mk23", "45acp", RaidConfig.Threat.LOOKOUT, RaidConfig.WeaponStyle.STANDARD, 20, 1),
        SMG("MP5A5", "hk_mp5a5", "9mm", RaidConfig.Threat.PATROL, RaidConfig.WeaponStyle.SMG, 22, 1),
        SHOTGUN("M870", "m870", "12g", RaidConfig.Threat.PATROL, RaidConfig.WeaponStyle.SHOTGUN, 22, 1),
        VECTOR("Vector", "vector45", "45acp", RaidConfig.Threat.PATROL, RaidConfig.WeaponStyle.SMG, 24, 1),
        P90("P90", "p90", "57x28", RaidConfig.Threat.PATROL, RaidConfig.WeaponStyle.SMG, 24, 1),
        RIFLE("QBZ-191", "qbz_191", "58x42", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.STANDARD, 28, 1),
        INNER("FN FAL", "fn_fal", "308", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.SEMI_RIFLE, 32, 2),
        BREACHER("AA-12", "aa12", "12g", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.SHOTGUN, 38, 2),
        OBSERVER("MRAD", "mrad", "338", RaidConfig.Threat.MARKSMAN, RaidConfig.WeaponStyle.BOLT_ACTION, 34, 1),
        PRECISION("SPR-15 HB", "spr15hb", "556x45", RaidConfig.Threat.MARKSMAN, RaidConfig.WeaponStyle.SEMI_RIFLE, 30, 1),
        HEAVY("G3", "hk_g3", "308", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.SEMI_RIFLE, 40, 2),
        SUPPORT("PKM", "pkm", "762x54", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.SUPPORT, 42, 2),
        COMMANDER("PKM", "pkm", "762x54", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.SUPPORT, 240, 2);

        final RaidConfig.Stack gun;
        final RaidConfig.Stack ammo;
        final RaidConfig.Threat threat;
        final RaidConfig.WeaponStyle style;
        final int health;
        final int armor;
        final String title;

        Guard(String title, String gun, String ammo, RaidConfig.Threat threat, RaidConfig.WeaponStyle style,
              int health, int armor) {
            this.title = title;
            this.gun = stack(RaidConfig.Kind.GUN, "tacz", gun, 1);
            this.ammo = stack(RaidConfig.Kind.AMMO, "tacz", ammo, 1);
            this.threat = threat;
            this.style = style;
            this.health = health;
            this.armor = armor;
        }

        RaidConfig.Enemy profile(Duty duty, int squad) {
            if (duty == Duty.SNOW_FIREBALL) {
                return new RaidConfig.Enemy(RaidConfig.Threat.PATROL, "Fireball crossbowman", 30, 1,
                        List.of(new RaidConfig.Crossbow(1)), 1);
            }
            var mode = switch (this) {
                case COMMANDER, SUPPORT, PATROL, SMG, RIFLE, VECTOR, P90 -> com.tacz.guns.api.item.gun.FireMode.AUTO;
                default -> com.tacz.guns.api.item.gun.FireMode.SEMI;
            };
            boolean elite = duty.elite() || this == COMMANDER;
            var weapon = RaidConfig.snowGun(gun, style, mode, elite ? 24 : 8, elite ? 0 : 24);
            int hp = switch (duty) {
                case SNOW_COMMANDER -> health - (4 - squad) * 24;
                case SNOW_LAB -> style == RaidConfig.WeaponStyle.SMG ? 44 : 48;
                case SNOW_LAB_CLOSE -> 60;
                case SNOW_LAB_LEADER -> 64;
                case SNOW_LAB_SUPPORT -> 68;
                case SNOW_LAB_HEAVY -> 72;
                default -> health;
            };
            return new RaidConfig.Enemy(threat, title, hp, armor, List.of(weapon), 1);
        }

        ItemStack ammo(int count) {
            return new RaidConfig.Stack(ammo.kind(), ammo.id(), count).create();
        }
    }

    private record ExtractionControls(BlockPos lever, BlockPos lamp, BlockPos approach) {}

    record Catalog(Map<Model, List<BlockPos>> crates, Map<Model, List<SupplyPoint>> extraCrates,
                   Map<Model, List<BlockPos>> archives, Map<Model, List<BlockPos>> posts,
                   List<BlockPos> spawns, Map<Model, ExtractionControls> controls,
                   Map<Model, List<CinderSentries.Mount>> sentryMounts) {
        static Catalog load(MinecraftServer server) throws IOException {
            var json = RaidConfig.read(server, "snow_layout");
            var archiveJson = RaidConfig.read(server, "snow_archives");
            var sentryJson = RaidConfig.read(server, "snow_sentry_mounts");
            var sites = new EnumMap<Model, List<BlockPos>>(Model.class);
            var extraCrates = new EnumMap<Model, List<SupplyPoint>>(Model.class);
            var archives = new EnumMap<Model, List<BlockPos>>(Model.class);
            var posts = new EnumMap<Model, List<BlockPos>>(Model.class);
            var controls = new EnumMap<Model, ExtractionControls>(Model.class);
            var sentryMounts = new EnumMap<Model, List<CinderSentries.Mount>>(Model.class);
            for (var model : Model.values()) {
                var name = id(model);
                var structure = Craftov.id("snow/" + name);
                var template = server.getStructureManager().get(structure);
                if (template.isEmpty()) {
                    throw new IOException("Missing Snowfield template " + name);
                }
                var size = template.get().getSize();
                if (size.getX() != model.size.width() || size.getZ() != model.size.depth()) {
                    throw new IOException("Incorrect Snowfield template footprint " + name + ": " + size);
                }
                var building = json.getAsJsonObject(name);
                if (building == null) throw new IOException("Missing Snowfield template markers " + name);
                int grade = building.has("floor") ? building.get("floor").getAsInt() : 0;
                if (grade != model.belowGrade) throw new IOException("Incorrect Snowfield floor offset " + name);
                sites.put(model, points(building, "crates"));
                var supplies = new ArrayList<SupplyPoint>();
                for (var kind : List.of(SupplyKind.GENERAL, SupplyKind.MATERIAL)) {
                    String key = kind.id() + "_crates";
                    if (building.has(key)) {
                        for (var position : points(building, key)) supplies.add(new SupplyPoint(position, kind));
                    }
                }
                extraCrates.put(model, List.copyOf(supplies));
                if (archiveJson.has(name)) archives.put(model, points(archiveJson, name));
                if (building.has("posts")) posts.put(model, points(building, "posts"));
                var mounts = RaidConfig.sentryMounts(sentryJson.getAsJsonArray(name), size, structure);
                boolean hasMounts = !mounts.isEmpty();
                if (hasMounts != model.supportsSentries()) {
                    throw new IOException("Incorrect Snowfield sentry markers " + name);
                }
                sentryMounts.put(model, mounts);
                if (model == Model.NORTHWEST_EXIT || model == Model.SOUTHEAST_EXIT) {
                    var locations = points(building, "controls");
                    if (locations.size() != 3) throw new IOException("Incorrect Snowfield extraction markers " + name);
                    controls.put(model, new ExtractionControls(locations.get(0), locations.get(1), locations.get(2)));
                }
            }
            for (var guard : Guard.values()) {
                guard.gun.validate();
                guard.ammo.validate();
            }
            var spawns = points(json.getAsJsonObject("deployment"), "spawns");
            if (spawns.size() != 6 || new HashSet<>(spawns).size() != 6) {
                throw new IOException("Incorrect Snowfield deployment markers");
            }
            return new Catalog(Map.copyOf(sites), Map.copyOf(extraCrates), Map.copyOf(archives), Map.copyOf(posts), spawns,
                    Map.copyOf(controls), Map.copyOf(sentryMounts));
        }

        static List<BlockPos> points(JsonObject building, String key) {
            var positions = new ArrayList<BlockPos>();
            for (var element : building.getAsJsonArray(key)) {
                var point = element.getAsJsonArray();
                positions.add(new BlockPos(point.get(0).getAsInt(), point.get(1).getAsInt(), point.get(2).getAsInt()));
            }
            return List.copyOf(positions);
        }
    }

    private final SnowLayout layout;
    private final Catalog catalog;
    private final RaidConfig.Rules rules;
    private final List<SnowMetro> metros;
    private final SnowWallSentries wallSentries;
    private final Map<Model, BlockPos> questPoints = new EnumMap<>(Model.class);
    private final HashSet<BlockPos> placedCrates = new HashSet<>();
    private final Map<Guard, Map<Duty, RaidConfig.Enemy>> guardProfiles = new EnumMap<>(Guard.class);
    private SnowArchitecture.Assembly laboratoryAssembly;
    private ArrayDeque<Runnable> structures;
    private final List<ArenaWorld.Exit> exits = new ArrayList<>();
    private final List<List<BlockPos>> metroCrates = new ArrayList<>();
    private boolean structuresReady;
    private Map<SnowArchitecture.RoomSlot, String> laboratoryRooms = Map.of();
    private SnowMetro.StairDefense stairs;
    private BlockPos alarmPanel;
    private List<BlockPos> alarmPanels = List.of();
    private boolean alarmCut;
    private BlockPos bossCache;
    private BlockPos samplePoint;
    private List<BlockPos> alarmLights = List.of();
    private boolean bossDefeated;

    SnowArena(SnowLayout layout, Catalog catalog, RaidConfig.Rules rules) {
        this.layout = layout;
        this.catalog = catalog;
        this.rules = rules;
        metros = layout.stations.stream().map(SnowMetro::new).toList();
        wallSentries = new SnowWallSentries(layout);
    }

    boolean prepareStructures(ServerLevel level, long until) {
        if (structuresReady) return true;
        if (structures == null) {
            if (laboratoryAssembly == null) laboratoryAssembly = new SnowArchitecture.Assembly(level, layout);
            if (!laboratoryAssembly.step(until)) return false;
            laboratoryRooms = laboratoryAssembly.rooms();
            laboratoryAssembly = null;
            planStructures(level);
        }
        while (!structures.isEmpty() && System.nanoTime() < until) structures.removeFirst().run();
        structuresReady = structures.isEmpty();
        return structuresReady;
    }

    private void planStructures(ServerLevel level) {
        structures = new ArrayDeque<>();
        var placement = RandomSource.create(layout.seed);
        structures.add(() -> place(level, layout.deployment, placement));
        for (var module : layout.extractions) structures.add(() -> exits.add(extraction(level, module, placement)));
        for (var module : layout.outposts) structures.add(() -> place(level, module, placement));
        for (var module : layout.service) structures.add(() -> place(level, module, placement));
        var iceTrack = layout.iceTrack;
        var trackPlacement = RandomSource.create(layout.seed);
        for (var tile : iceTrack.tiles()) structures.add(() -> tile.place(level, iceTrack.corner(), trackPlacement));
        for (int index = 0; index < metros.size(); index++) {
            var metro = metros.get(index);
            var station = layout.stations.get(index).headhouse();
            structures.add(() -> {
                place(level, station, placement);
                if (station.model() == Model.FIELD_STATION) {
                    var axis = station.front().dx == 0
                            ? net.minecraft.world.level.block.state.properties.RailShape.EAST_WEST
                            : net.minecraft.world.level.block.state.properties.RailShape.NORTH_SOUTH;
                    var rail = Blocks.RAIL.defaultBlockState().setValue(net.minecraft.world.level.block.RailBlock.SHAPE, axis);
                    for (int x = 1; x < station.model().size.width() - 1; x++) {
                        var bed = world(station, x, 0, -4);
                        level.setBlock(bed, Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_CLIENTS);
                        level.setBlock(bed.above(), rail, Block.UPDATE_CLIENTS);
                    }
                }
                metroCrates.add(metro.build(level));
            });
        }
    }

    ArenaWorld.Site assemble(ServerLevel level, RaidLayout.Layout raidLayout, int squad, boolean metroRepair,
                             List<Manufacturing.Recipe> archiveRecipes, java.util.Set<String> objectives) {
        prepareStructures(level, Long.MAX_VALUE);
        var random = new Random(layout.seed ^ 0xaf88e4e66f1e1df7L);
        var replacements = new ArrayList<List<Replacement>>();
        for (var quota : SWAP_QUOTAS) replacements.add(new ArrayList<>(quota.ammo() + quota.food()));
        var spawns = catalog.spawns.stream().map(offset -> world(layout.deployment, offset)).toList();

        for (var module : layout.outposts) {
            int tier = region(module);
            stock(level, module, random, tier, replacements.get(tier), squad);
        }
        for (var module : layout.service) {
            stock(level, module, random, 2, replacements.get(2), squad);
        }
        var sample = layout.laboratory.room(SnowLaboratory.Use.SAMPLE);
        var command = layout.laboratory.room(SnowLaboratory.Use.COMMAND);
        samplePoint = labPoint(sample.center(), 1);
        // Both guaranteed rewards sit outside the rooms, against their gallery walls.
        var trainingCache = layout.labBlock(sample.door().x() - 4, 1, sample.door().z() + 1);
        bossCache = layout.labBlock(command.door().x() + 4, 1, command.door().z() - 1);
        crate(level, trainingCache, random, 2, Guard.BREACHER, false, true, Supplies.RANDOM, squad);
        crate(level, bossCache, random, 2, Guard.COMMANDER, true, false, Supplies.TACTICAL, squad);
        for (int index = 0; index < metros.size(); index++) {
            for (var position : metroCrates.get(index)) {
                crate(level, position, random, index, Guard.FACILITY, false, false, Supplies.RANDOM, squad);
            }
        }
        if (placedCrates.size() != layout.crateCount()) {
            throw new IllegalStateException("Incorrect Snowfield crate count: " + placedCrates.size());
        }
        // The original crate types and loot share a random stream. Rebalance after those rolls
        // with a separate stream so the same seed keeps its barrels and fixed supplies.
        var supplyRandom = new Random(layout.seed ^ 0x80efa5b16438929dL);
        for (int area = 0; area < replacements.size(); area++) {
            replaceSupplies(level, replacements.get(area), SWAP_QUOTAS.get(area), Math.min(area, 2), supplyRandom);
        }
        for (var module : layout.outposts) placeExtraSupplies(level, module, region(module), supplyRandom);
        for (var module : layout.service) placeExtraSupplies(level, module, 2, supplyRandom);
        placeLaboratoryCrates(level);
        placedCrates.addAll(placeArchives(level, archiveRecipes));
        RaidMusic.stock(level, RaidDestination.SNOW, raidLayout, layout.seed, placedCrates);

        var researchMetro = metros.getLast();
        stairs = researchMetro.defendResearchExit(level);
        if (objectives.contains(Operations.METRO_REPAIR)) {
            questPoint(level, layout.stations.getLast().headhouse());
            questPoint(level, site(Model.SNOWPLOW));
            level.setBlock(metroConsole().above(), Blocks.RED_STAINED_GLASS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        if (metroRepair) researchMetro.damageStairs(level);
        if (objectives.contains(Operations.SNOW_SUPPLY)) questPoint(level, site(Model.CRAWLER_SHOP));
        if (objectives.contains(Operations.SNOW_RESCUE_LOG)) questPoint(level, site(Model.LAKE_RESCUE));
        if (objectives.contains(Operations.SNOW_WEATHER_READING)) questPoint(level, site(Model.SOUTH_WEATHER));
        if (objectives.contains(Operations.SNOW_RADIO_CHECK)) questPoint(level, site(Model.RADIO_RELAY));
        questPoint(level, site(Model.GRIT_SHELTER));

        for (var work : layout.works) work.build(level);
        installAlarmPanel(level);
        validate(level, spawns, "deployment");
        var encounters = encounters(level, spawns.getFirst(), exits, squad);
        var traps = RaidTraps.placeSnow(level, layout, encounters);
        return new ArenaWorld.Site(List.copyOf(spawns), List.copyOf(exits), raidLayout, encounters, null,
                traps, List.of());
    }

    private Module site(Model model) {
        return layout.outposts.stream().filter(module -> module.model() == model).findFirst().orElseThrow();
    }

    private void questPoint(ServerLevel level, Module module) {
        int center = module.model().size.width() / 2;
        for (int z = 4; z < module.model().size.depth() - 2; z++) {
            for (int dx : new int[]{-3, 3, -2, 2, -4, 4}) {
                var point = world(module, center + dx, 1, z);
                if (posts(module).contains(point) || !RaidEncounters.isWalkable(level, point)
                        || Direction.Plane.HORIZONTAL.stream()
                                .filter(direction -> RaidEncounters.isWalkable(level, point.relative(direction))).count() < 2) {
                    continue;
                }
                questPoints.put(module.model(), point);
                return;
            }
        }
        throw new IllegalStateException("No objective position in " + module.model());
    }

    BlockPos questPoint(Model model) { return questPoints.get(model); }
    BlockPos samplePoint() { return samplePoint; }
    Map<SnowArchitecture.RoomSlot, String> laboratoryRooms() { return laboratoryRooms; }
    BlockPos metroConsole() { return questPoint(Model.RESEARCH_STATION); }
    Point lakesideMetroEntrance() { return layout.stations.getFirst().headhouse().door(); }
    BlockPos traderPosition() { return questPoint(Model.GRIT_SHELTER); }

    boolean isLaboratoryCrop(BlockPos pos, Block crop) {
        var local = pos.subtract(layout.labBlock(0, 0, 0));
        var room = laboratoryRooms.entrySet().stream().filter(entry -> entry.getKey().floor() + 2 == local.getY()
                && entry.getKey().room().bounds().contains(local.getX(), local.getZ()))
                .map(Map.Entry::getValue).findFirst().orElse("");
        return SnowArchitecture.laboratoryCrop(room) == crop;
    }

    boolean protectsDamagedStairs(BlockPos pos) { return metros.getLast().protectsDamagedStairs(pos); }

    void repairMetro(ServerLevel level) {
        metros.getLast().repair(level);
        level.setBlock(metroConsole().above(), Blocks.LIME_STAINED_GLASS.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    static List<Module> sentryBuildings(SnowLayout layout) {
        var random = new Random(layout.seed ^ 0x1627f4d8d432e671L);
        var buildings = new ArrayList<Module>();
        for (var group : List.of(layout.outposts, layout.service)) {
            for (var module : group) {
                if (!module.model().supportsSentries()) continue;
                int region = layout.region(module.door().x(), module.door().z());
                if (random.nextInt(100) < 30 + 20 * region) buildings.add(module);
            }
        }
        return List.copyOf(buildings);
    }

    void sentries(ServerLevel level) {
        var random = new Random(layout.seed ^ 0x4976a2e5cc8ba127L);
        for (var module : sentryBuildings(layout)) {
            var rotation = ArenaWorld.rotation(module.front());
            var mounts = new ArrayList<CinderSentries.Mount>();
            for (var marker : catalog.sentryMounts.get(module.model())) {
                var pos = world(module, marker.offset().below(module.model().belowGrade));
                if (RaidSentries.canMount(level, pos, Direction.UP) && level.isEmptyBlock(pos.below())) {
                    mounts.add(new CinderSentries.Mount(pos, rotation.rotate(marker.facing())));
                }
            }
            if (mounts.isEmpty()) {
                Craftov.LOG.warn("No usable Frostfield sentry mounts in {} at {}", module.model(), module.door());
                continue;
            }
            var mount = mounts.get(random.nextInt(mounts.size()));
            var tier = sentryTier(module);
            RaidSentries.place(level, mount.offset(), Direction.UP, mount.facing().toYRot(),
                    Craftov.id(tier.loadouts.getFirst()),
                    turret -> CinderSentries.configure(turret, tier, mount.facing(), module.bounds()));
        }
        var stairTier = CinderSentries.Tier.SNOW_STAIR;
        RaidSentries.place(level, stairs.sentry(), Direction.UP, stairs.facing().toYRot(),
                Craftov.id(stairTier.loadouts.getFirst()),
                turret -> CinderSentries.configureStair(turret, stairs));
        wallSentries.build(level);
        laboratorySentries(level);
    }

    void laboratorySentries(ServerLevel level) {
        var random = new Random(layout.seed ^ 0xc75bd1b8b47915deL);
        var tier = CinderSentries.Tier.SNOW_PATROL;
        try {
            var markers = RaidConfig.read(level.getServer(), "snow_sentry_mounts");
            for (var furnished : laboratoryRooms.entrySet()) {
                var entries = markers.getAsJsonArray(furnished.getValue());
                if (entries == null || entries.isEmpty() || !random.nextBoolean()) continue;

                var slot = furnished.getKey();
                var structure = Craftov.id("snow/facility/lab/rooms/" + furnished.getValue());
                var template = level.getStructureManager().get(structure).orElseThrow();
                var origin = SnowArchitecture.roomOrigin(slot.room());
                var anchor = layout.labBlock(origin.x(), slot.floor(), origin.z());
                var rotation = ArenaWorld.rotation(slot.room().facing());
                var mounts = new ArrayList<CinderSentries.Mount>();
                for (var marker : RaidConfig.sentryMounts(entries, template.getSize(), structure)) {
                    var pos = anchor.offset(StructureTemplate.transform(marker.offset(), Mirror.NONE, rotation, BlockPos.ZERO));
                    if (RaidSentries.canMount(level, pos, Direction.UP) && level.isEmptyBlock(pos.below())) {
                        mounts.add(new CinderSentries.Mount(pos, rotation.rotate(marker.facing())));
                    }
                }
                if (mounts.isEmpty()) {
                    Craftov.LOG.warn("No usable Frostfield laboratory sentry mounts in {} at {}", structure, anchor);
                    continue;
                }
                var mount = mounts.get(random.nextInt(mounts.size()));
                var bounds = layout.labRect(slot.room().bounds());
                RaidSentries.place(level, mount.offset(), Direction.UP, mount.facing().toYRot(),
                        Craftov.id(tier.loadouts.getFirst()),
                        turret -> CinderSentries.configureRoom(turret, tier, mount.facing(), bounds, anchor.getY()));
            }
        } catch (IOException error) {
            throw new IllegalStateException("Could not load the laboratory sentry mounts", error);
        }
    }

    private CinderSentries.Tier sentryTier(Module module) {
        return switch (module.model()) {
            case SAMPLE_YARD, COLD_TRIAL -> CinderSentries.Tier.SNOW_ROCKET;
            default -> switch (region(module)) {
                case 0 -> CinderSentries.Tier.SNOW_PATROL;
                case 1 -> CinderSentries.Tier.SNOW_SUPPLY;
                default -> CinderSentries.Tier.SNOW_RESEARCH;
            };
        };
    }

    void activateWallSentries(ServerLevel level, List<ServerPlayer> players) {
        wallSentries.activate(level, players);
    }

    private void place(ServerLevel level, Module module, RandomSource random) {
        var origin = world(module, 0, -module.model().belowGrade, 0);
        var id = Craftov.id("snow/" + id(module.model()));
        ArenaWorld.place(level, id, origin, ArenaWorld.rotation(module.front()), random);
    }

    void furnishDisplays(ServerLevel level) {
        for (var module : layout.outposts) {
            switch (module.model()) {
                case FISHING_SHED -> {
                    for (int z : new int[]{8, 9, 10}) {
                        wallDisplay(level, module, 6, 3, z, Direction.EAST, new ItemStack(Items.FISHING_ROD));
                    }
                }
                case FORESTRY -> {
                    var maps = SnowSurveyMaps.get(level);
                    for (int row = 0; row < 2; row++) {
                        for (int column = 0; column < 3; column++) {
                            wallDisplay(level, module, 6, 4 - row, 12 - 2 * column, Direction.EAST,
                                    maps.sheet(level, layout, column, row));
                        }
                    }
                }
                case GRIT_SHELTER -> {
                    wallDisplay(level, module, 3, 3, 3, Direction.EAST, new ItemStack(Items.IRON_SHOVEL));
                    wallDisplay(level, module, 3, 3, 4, Direction.EAST, new ItemStack(Items.IRON_PICKAXE));
                    wallDisplay(level, module, 3, 3, 5, Direction.EAST, new ItemStack(Items.STONE_SHOVEL));
                }
                default -> { }
            }
        }
        for (var painting : laboratoryPaintings(level, layout, laboratoryRooms)) {
            if (level.getEntitiesOfClass(Painting.class, painting.getBoundingBox()).isEmpty()
                    && !Craftov.addArenaPlacement(level, painting)) {
                throw new IllegalStateException("Could not place laboratory painting at " + painting.blockPosition());
            }
        }
    }

    static List<Painting> laboratoryPaintings(ServerLevel level, SnowLayout layout,
                                              Map<SnowArchitecture.RoomSlot, String> rooms) {
        if (rooms.isEmpty()) return List.of();
        var result = new ArrayList<Painting>();
        try {
            var artworks = RaidConfig.read(level.getServer(), "snow_lab_paintings");
            var registry = level.registryAccess().registryOrThrow(Registries.PAINTING_VARIANT);
            for (var furnished : rooms.entrySet()) {
                var artwork = artworks.getAsJsonArray(furnished.getValue());
                if (artwork == null) continue;
                var slot = furnished.getKey();
                var origin = SnowArchitecture.roomOrigin(slot.room());
                var anchor = layout.labBlock(origin.x(), slot.floor(), origin.z());
                var rotation = ArenaWorld.rotation(slot.room().facing());
                for (var entry : artwork) {
                    var art = entry.getAsJsonObject();
                    var pos = art.getAsJsonArray("pos");
                    var offset = new BlockPos(pos.get(0).getAsInt(), pos.get(1).getAsInt(), pos.get(2).getAsInt());
                    var position = anchor.offset(StructureTemplate.transform(offset, Mirror.NONE, rotation, BlockPos.ZERO));
                    var direction = rotation.rotate(Direction.byName(art.get("facing").getAsString()));
                    var variant = ResourceKey.create(Registries.PAINTING_VARIANT,
                            ResourceLocation.parse(art.get("variant").getAsString()));
                    result.add(new Painting(level, position, direction, registry.getHolderOrThrow(variant)));
                }
            }
        } catch (IOException error) {
            throw new IllegalStateException("Could not load the laboratory paintings", error);
        }
        return result;
    }

    private static void wallDisplay(ServerLevel level, Module module, int x, int y, int z, Direction facing,
                                    ItemStack item) {
        var direction = ArenaWorld.rotation(module.front()).rotate(facing);
        var pos = world(module, x, y, z);
        var frame = new ItemFrame(level, pos, direction);
        if (!level.getEntitiesOfClass(ItemFrame.class, frame.getBoundingBox()).isEmpty()) return;
        frame.setItem(item, false);
        var data = new CompoundTag();
        frame.addAdditionalSaveData(data);
        data.putBoolean("Fixed", true);
        frame.readAdditionalSaveData(data);
        if (!Craftov.addArenaPlacement(level, frame)) {
            throw new IllegalStateException("Could not place wall display at " + pos);
        }
    }

    private static String id(Model model) { return model.name().toLowerCase(Locale.ROOT); }

    private void stock(ServerLevel level, Module module, Random random, int tier,
                       List<Replacement> replacements, int squad) {
        var positions = catalog.crates.get(module.model());
        if (positions.size() < module.crates()) throw new IllegalStateException("Insufficient loot markers: " + module.model());
        var gun = switch (module.model()) {
            case LAKE_PATROL, SOUTH_PATROL, NORTH_PATROL, DEPLOYMENT, NORTHWEST_EXIT, SOUTHEAST_EXIT,
                 LAKE_STATION, FIELD_STATION, RESEARCH_STATION, FISHING_SHED, FORESTRY, DORMITORY,
                 GRIT_SHELTER, AVALANCHE, FIELD_INFIRMARY -> Guard.FACILITY;
            case SOUTH_WEATHER, EAST_SUPPLY, NORTH_WAREHOUSE, LOADING_SHED, SERVICE_STATION, STORAGE_YARD,
                 LAKE_RESCUE, SNOWPLOW, RADIO_RELAY, HEATING_PLANT, CRAWLER_SHOP, FUEL_FARM -> Guard.PATROL;
            case EAST_PUMP -> Guard.OBSERVER;
            case GRID_STATION, COLD_TRIAL, HILL_OBSERVATORY, QUARANTINE_SHOP, SAMPLE_YARD,
                 CROP_GREENHOUSE, ICE_DRILL -> Guard.INNER;
        };
        int ammo = 0;
        int food = 0;
        for (int i = 0; i < module.crates(); i++) {
            var local = positions.get(i);
            var position = world(module, local.getX(), local.getY(), local.getZ());
            var supplies = i != 0 ? Supplies.RANDOM : switch (module.model()) {
                case LAKE_RESCUE -> Supplies.FOOD;
                case SNOWPLOW -> Supplies.AMMO;
                case FIELD_INFIRMARY -> Supplies.MEDICINE;
                case RADIO_RELAY, EAST_SUPPLY, HEATING_PLANT, CRAWLER_SHOP, NORTH_WAREHOUSE,
                     SAMPLE_YARD, HILL_OBSERVATORY -> Supplies.TACTICAL;
                default -> Supplies.RANDOM;
            };
            crate(level, position, random, tier, gun, false, false, supplies, squad);
            if (supplies == Supplies.RANDOM) {
                var state = level.getBlockState(position);
                if (state.is(SearchableCrates.AMMO_CRATE.get())) {
                    replacements.add(new Replacement(position, false, ammo++ > 0));
                } else if (state.is(SearchableCrates.FOOD_CRATE.get())) {
                    replacements.add(new Replacement(position, true, food++ > 0));
                }
            }
        }
    }

    private static void replaceSupplies(ServerLevel level, List<Replacement> candidates, SwapQuota quota, int tier,
                                        Random random) {
        Collections.shuffle(candidates, random);
        candidates.sort(Comparator.comparing(Replacement::surplus).reversed());
        int ammo = quota.ammo();
        int food = quota.food();
        int swapped = 0;
        for (var candidate : candidates) {
            if (ammo == 0 && food == 0) break;
            if (candidate.food()) {
                if (food == 0) continue;
                food--;
            } else {
                if (ammo == 0) continue;
                ammo--;
            }
            var kind = swapped++ < quota.general() ? SupplyKind.GENERAL : SupplyKind.MATERIAL;
            stockSupplyCrate(level, candidate.pos(), kind, tier, random);
        }
    }

    private void placeExtraSupplies(ServerLevel level, Module module, int tier, Random random) {
        for (var supply : catalog.extraCrates().get(module.model())) {
            var pos = world(module, supply.pos());
            if (!level.isEmptyBlock(pos) || !placedCrates.add(pos)) {
                throw new IllegalStateException("Blocked Snowfield supply crate at " + pos + " in " + module.model());
            }
            stockSupplyCrate(level, pos, supply.kind(), tier, random);
        }
    }

    private void placeLaboratoryCrates(ServerLevel level) {
        var random = new Random(layout.seed ^ 0x580bf84c5d7c41a3L);
        var kinds = SupplyKind.values();
        try {
            var markers = RaidConfig.read(level.getServer(), "snow_lab_crate_candidates");
            for (var furnished : laboratoryRooms.entrySet()) {
                var slot = furnished.getKey();
                var origin = SnowArchitecture.roomOrigin(slot.room());
                var anchor = layout.labBlock(origin.x(), slot.floor(), origin.z());
                var rotation = ArenaWorld.rotation(slot.room().facing());
                var candidates = new ArrayList<BlockPos>();
                for (var offset : Catalog.points(markers, furnished.getValue())) {
                    var pos = anchor.offset(StructureTemplate.transform(offset, Mirror.NONE, rotation, BlockPos.ZERO));
                    if (level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above())) candidates.add(pos);
                }
                if (candidates.isEmpty()) continue;
                var pos = candidates.get(random.nextInt(candidates.size()));
                if (!placedCrates.add(pos)) throw new IllegalStateException("Duplicate laboratory crate at " + pos);
                var kind = kinds[random.nextInt(kinds.length)];
                var block = kind.block.get();
                level.setBlock(pos, block.defaultBlockState().rotate(rotation), Block.UPDATE_CLIENTS);
                if (!(level.getBlockEntity(pos) instanceof LootCrate crate)) {
                    throw new IllegalStateException("Missing laboratory crate at " + pos);
                }
                var loot = new ArrayList<ItemStack>();
                switch (kind) {
                    case AMMO -> loot.add(switch (random.nextInt(3)) {
                        case 0 -> Guard.INNER.ammo(32);
                        case 1 -> Guard.OBSERVER.ammo(20);
                        default -> Guard.COMMANDER.ammo(32);
                    });
                    case TACTICAL -> stockTacticalGear(loot, 2, random);
                    default -> {}
                }
                long seed = random.nextLong();
                loot.addAll(ArenaWorld.rollAmmoBoxLoot(level, block, pos, 2, seed));
                loot.addAll(rollSupplyLoot(level, pos, "laboratory", kind, seed));
                crate.setLoot(loot, null);
            }
        } catch (IOException error) {
            throw new IllegalStateException("Could not load the laboratory crate candidates", error);
        }
    }

    private List<BlockPos> placeArchives(ServerLevel level, List<Manufacturing.Recipe> recipes) {
        var candidates = new ArrayList<RaidArchives.Candidate>();
        for (var group : List.of(layout.outposts, layout.service)) {
            for (var module : group) {
                var role = switch (region(module)) {
                    case 0 -> RaidLayout.Role.SERVICE;
                    case 1 -> RaidLayout.Role.FREIGHT;
                    default -> RaidLayout.Role.BONDED;
                };
                var rotation = ArenaWorld.rotation(module.front());
                for (var offset : catalog.archives.getOrDefault(module.model(), List.of())) {
                    candidates.add(new RaidArchives.Candidate(world(module, offset), role, rotation));
                }
            }
        }
        return RaidArchives.place(level, RaidDestination.SNOW, candidates, layout.seed, recipes);
    }

    private static void stockSupplyCrate(ServerLevel level, BlockPos pos, SupplyKind kind, int tier, Random random) {
        var block = kind.block.get();
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (!(level.getBlockEntity(pos) instanceof LootCrate crate)) throw new IllegalStateException("Missing crate at " + pos);
        var loot = rollSupplyLoot(level, pos, SUPPLY_TIERS.get(tier), kind, random.nextLong());
        crate.setLoot(loot.stream().limit(LootCrate.CAPACITY).toList(), null);
    }

    private static List<ItemStack> rollSupplyLoot(ServerLevel level, BlockPos pos, String district, SupplyKind kind, long seed) {
        var path = "snow/crates/" + district + "_" + kind.id();
        var table = ResourceKey.create(Registries.LOOT_TABLE, Craftov.id(path));
        return ArenaWorld.rollCrateLoot(level, table, pos, seed);
    }

    private static int ammoCrateRounds(Guard gun, int tier, RandomSource random) {
        // Account for the caliber's resale price and the ordinary loot already in the box.
        double expected = switch (gun) {
            case FACILITY -> switch (tier) {
                case 0 -> 21.07;
                case 1 -> 59.89;
                default -> 51.16;
            };
            case PATROL -> tier == 0 ? 6.04 : 19.48;
            case OBSERVER -> 8.765;
            case INNER -> tier == 1 ? 12.72 : 8.72;
            default -> throw new IllegalArgumentException("No ordinary ammunition crate for " + gun);
        };
        int whole = (int) expected;
        return whole + (random.nextDouble() < expected - whole ? 1 : 0);
    }

    private static void stockTacticalGear(List<ItemStack> loot, int tier, Random random) {
        loot.add(tier == 1 ? Guard.RIFLE.ammo(24) : Guard.INNER.ammo(18));
        var attachments = tier == 1 ? SUPPLY_ATTACHMENTS : RESEARCH_ATTACHMENTS;
        var attachment = attachments.get(random.nextInt(attachments.size()));
        loot.add(stack(RaidConfig.Kind.ATTACHMENT, "tacz", attachment, 1).create());
        if (random.nextInt(4) == 0) loot.add((tier == 1 ? Guard.RIFLE : Guard.HEAVY).gun.create());
    }

    private void crate(ServerLevel level, BlockPos at, Random random, int tier, Guard gun, boolean cache,
                       boolean coldCache, Supplies supplies, int squad) {
        if (!placedCrates.add(at)) throw new IllegalStateException("Duplicate Snowfield container at " + at);
        var block = cache ? SearchableCrates.TACTICAL_CRATE.get() : switch (supplies) {
            case FOOD -> SearchableCrates.FOOD_CRATE.get();
            case AMMO -> SearchableCrates.AMMO_CRATE.get();
            case MEDICINE -> SearchableCrates.LOOT_CRATE.get();
            case TACTICAL -> SearchableCrates.TACTICAL_CRATE.get();
            case RANDOM -> switch (random.nextInt(10)) {
                case 0, 1 -> SearchableCrates.AMMO_CRATE.get();
                case 2 -> coldCache ? SearchableCrates.LOOT_BARREL.get() : SearchableCrates.FOOD_CRATE.get();
                default -> SearchableCrates.LOOT_BARREL.get();
            };
        };
        level.setBlock(at, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (!(level.getBlockEntity(at) instanceof LootCrate crate)) throw new IllegalStateException("Missing crate at " + at);
        if (block == SearchableCrates.FOOD_CRATE.get()) {
            var food = ArenaWorld.rollFoodCrateLoot(level, RaidConfig.LATE_FOOD_CRATE_TABLE, at, random.nextLong(), squad);
            crate.setLoot(food.stream().limit(LootCrate.CAPACITY).toList(), null);
            return;
        }
        var ammoBoxLoot = ArenaWorld.rollAmmoBoxLoot(level, block, at, tier, layout.seed ^ at.asLong());
        if (supplies == Supplies.AMMO) {
            var loot = new ArrayList<>(ammoBoxLoot);
            loot.addFirst(gun.ammo(24));
            crate.setLoot(loot, null);
            return;
        }
        if (supplies == Supplies.MEDICINE) {
            var treatment = stack(RaidConfig.Kind.POTION, "minecraft", "healing", 1).create();
            crate.setLoot(List.of(treatment, treatment.copy()), Component.translatable("container.craftov.snow_medical"));
            return;
        }
        var loot = new ArrayList<ItemStack>();
        if (cache || coldCache) {
            loot.add(new ItemStack(Craftov.COLD_LOAD_CORE.get()));
            loot.add(new ItemStack(Items.RABBIT_STEW));
            if (coldCache) loot.add(new ItemStack(Items.RABBIT_STEW));
            loot.add(new ItemStack(Items.CHORUS_FRUIT, coldCache ? 2 : 1));
        }
        int roll = random.nextInt(8);
        loot.add(switch (roll) {
            case 0 -> stack(RaidConfig.Kind.ITEM, "minecraft", "bread", random.nextInt(1, 4)).create();
            case 1 -> stack(RaidConfig.Kind.ITEM, "minecraft", "leather", random.nextInt(1, 4)).create();
            case 2 -> stack(RaidConfig.Kind.ITEM, "minecraft", "iron_nugget", random.nextInt(2, 10)).create();
            case 3 -> stack(RaidConfig.Kind.ITEM, "minecraft", "sugar", random.nextInt(1, 4)).create();
            case 4 -> stack(RaidConfig.Kind.ITEM, "minecraft", "copper_ingot", random.nextInt(1, 4)).create();
            case 5 -> stack(RaidConfig.Kind.POTION, "minecraft", "healing", 1).create();
            default -> gun.ammo(gun == Guard.OBSERVER ? random.nextInt(2, 6) : random.nextInt(4, 13));
        });
        if (random.nextInt(7) < tier) loot.add(gun.ammo(gun == Guard.OBSERVER ? 4 : 8));
        if (cache) {
            loot.add(Guard.COMMANDER.ammo(32));
            loot.add(stack(RaidConfig.Kind.ITEM, "minecraft", "diamond", 2).create());
            loot.add(stack(RaidConfig.Kind.POTION, "minecraft", "strong_healing", 2).create());
            if (random.nextInt(6) == 0) loot.add(stack(RaidConfig.Kind.GUN, "tacz", "hcar", 1).create());
        } else if (supplies == Supplies.TACTICAL) {
            if (tier > 0) stockTacticalGear(loot, tier, random);
        } else if (random.nextInt(tier == 2 ? 42 : tier == 1 ? 85 : 140) == 0) {
            loot.add(gun.gun.create());
            loot.add(gun.ammo(gun == Guard.OBSERVER ? 6 : 12));
        }
        loot.addAll(ammoBoxLoot);
        if (!cache && !coldCache) {
            // Keep the original random stream for later crate types and guaranteed caches.
            long supplySeed = layout.seed ^ at.asLong() ^ 0x5892e4a6bf68da59L;
            if (block == SearchableCrates.AMMO_CRATE.get()) {
                var supplyRandom = RandomSource.create(supplySeed);
                loot.addFirst(gun.ammo(ammoCrateRounds(gun, tier, supplyRandom)));
                loot.addAll(rollSupplyLoot(level, at, SUPPLY_TIERS.get(tier), SupplyKind.AMMO, supplyRandom.nextLong()));
            } else if (supplies == Supplies.TACTICAL) {
                loot.addAll(rollSupplyLoot(level, at, SUPPLY_TIERS.get(tier), SupplyKind.TACTICAL, supplySeed));
            }
        }
        crate.setLoot(loot, cache ? Component.translatable("container.craftov.snow_cache") : null);
    }

    private static RaidConfig.Stack stack(RaidConfig.Kind kind, String namespace, String path, int count) {
        return new RaidConfig.Stack(kind, ResourceLocation.fromNamespaceAndPath(namespace, path), count);
    }

    private ArenaWorld.Exit extraction(ServerLevel level, Module module, RandomSource random) {
        place(level, module, random);
        var controls = catalog.controls.get(module.model());
        var lever = world(module, controls.lever);
        var lamp = world(module, controls.lamp);
        var standing = world(module, controls.approach);
        validate(level, List.of(standing), "extraction console approach");
        level.setBlock(lever.below(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR), Block.UPDATE_ALL);
        level.setBlock(lamp, Blocks.REDSTONE_LAMP.defaultBlockState(), Block.UPDATE_CLIENTS);
        var rect = module.bounds();
        return new ArenaWorld.Exit(lever, lamp, new AABB(rect.minX() + 2, standing.getY(), rect.minZ() + 3,
                rect.maxX() - 2, standing.getY() + 4, rect.maxZ() - 3));
    }

    List<RaidEncounters.Encounter> encounters(ServerLevel level, BlockPos spawn,
                                                     List<ArenaWorld.Exit> exits, int squad) {
        var plan = new ArrayList<RaidEncounters.Encounter>();
        var occupied = new HashSet<>(questPoints.values());
        occupied.add(alarmPanel);
        occupied.add(samplePoint);
        occupied.add(bossCache);
        var hall = layout.laboratory.room(SnowLaboratory.Use.COMMAND);
        var initial = labPoint(hall.center().step(hall.facing(), 4), 1);
        var retreat = labPoint(hall.center().step(hall.facing().opposite(), 4), 1);
        var hallBounds = layout.labRect(hall.bounds());
        alarmLights = hall.ceilingPairs().stream()
                .flatMap(pair -> java.util.stream.Stream.of(pair.start(), pair.end()))
                .map(point -> labPoint(point, SnowLaboratory.CEILING_OFFSET))
                .filter(pos -> level.getBlockState(pos).is(Blocks.SEA_LANTERN)).toList();
        add(level, plan, occupied, Guard.COMMANDER, Duty.SNOW_COMMANDER, List.of(initial), retreat,
                hallBounds, spawn, null, SnowDefense.COMMAND, squad);
        var escorts = labPosts(level, hall, 0).stream().filter(pos -> pos.distSqr(retreat) >= 4).toList();
        placeSquad(level, plan, occupied, escorts, 4, hallBounds.expand(4), spawn,
                SnowDefense.COMMAND, 3, List.of(), new RaidEncounters.Garrison(hallBounds, FLOOR), true);

        var roads = roadPosts(level, spawn, exits);
        var researchStation = layout.stations.getLast().headhouse().door();
        int stairsCount = squad == 1 ? 3 : squad == 2 ? 4 : 5;
        placeSquad(level, plan, occupied, stairs.guards(), stairsCount, SnowDefense.bounds(stairs.guards(), 2),
                spawn, SnowDefense.STAIR, 2, List.of(), null, false);
        var stationRoads = roads.stream().filter(pos -> horizontal(pos, researchStation) <= 72 * 72).toList();
        fixedRoadSquad(level, plan, occupied, stationRoads, researchStation, squad <= 2 ? 3 : 4,
                spawn, SnowDefense.COURTYARD, false);
        fixedRoadSquad(level, plan, occupied, stationRoads, researchStation.step(layout.stations.getLast().platform(), 32),
                squad == 1 ? 2 : 3, spawn, SnowDefense.STATION_PATROL, true);
        for (int group : new int[]{SnowDefense.WEST_RESERVE, SnowDefense.EAST_RESERVE}) {
            int count = squad <= 2 ? 3 : 4;
            var positions = SnowDefense.reservePosts(layout, group, count);
            var route = roadRoute(level, positions.getFirst(), 2);
            placeSquad(level, plan, occupied, positions, count, SnowDefense.bounds(positions, 16), spawn,
                    group, 2, route, null, false);
        }
        int researchFixed = plan.size() - 5;
        var sites = RaidStaffing.forSquad(squad).snowSites;
        int[] ground = {sites.outer(), sites.middle(), sites.deep() - researchFixed};
        int nextGroup = SnowDefense.FIRST_SQUAD;
        for (int region = 0; region < 3; region++) {
            int district = region;
            int start = plan.size();
            var modules = new ArrayList<>((region == 2 ? layout.service : layout.outposts).stream()
                    .filter(module -> region(module) == district).toList());
            if (region == 0) {
                var west = exits.getFirst().lever();
                modules.sort(Comparator.comparingInt(module -> -horizontal(west, module.door())));
            }
            var groups = new ArrayList<GuardPosts>();
            for (var work : layout.works) {
                if (work.region() == region) groups.add(new GuardPosts(work.posts(), SnowDefense.bounds(work.posts(), 5), work.floor()));
            }
            for (var module : modules) {
                groups.add(new GuardPosts(sitePosts(level, module, spawn, exits), module.bounds(), module.floor()));
            }
            nextGroup = siteSquads(level, plan, occupied, groups, ground[region] / 2, spawn, nextGroup, region);
            var localRoads = roads.stream().filter(pos -> layout.region(pos.getX(), pos.getZ()) == district).toList();
            int remaining = ground[region] - (plan.size() - start);
            nextGroup = roadSquads(level, plan, occupied, localRoads, remaining, spawn, nextGroup, region);
            if (plan.size() - start != ground[region]) {
                throw new IllegalStateException("Frostfield region " + region + " planned " + (plan.size() - start)
                        + " of " + ground[region] + " guards for seed " + layout.seed);
            }
        }
        int labRemaining = sites.interior() - 5;
        int entrance = labRemaining * 12 / 60;
        int upper = labRemaining * 15 / 60;
        int basement = labRemaining * 13 / 60;
        for (int sector = 0; sector < 4; sector++) {
            var groups = new ArrayList<GuardPosts>();
            for (var storey : layout.laboratory.storeys()) {
                for (var room : storey.rooms()) {
                    if (room.use() != SnowLaboratory.Use.EMPTY && room.use() != SnowLaboratory.Use.CORNER
                            && room.use() != SnowLaboratory.Use.SAMPLE
                            && room.use() != SnowLaboratory.Use.SMALL_LIBRARY && room.use() != SnowLaboratory.Use.DINING_HALL) continue;
                    int area = storey.floor() < 0 ? 3 : storey.floor() > 0 ? 2
                            : room.center().x() < 35 ? 0 : 1;
                    if (area != sector) continue;
                    groups.add(new GuardPosts(labPosts(level, room, storey.floor()),
                            layout.labRect(room.bounds()), FLOOR + storey.floor()));
                }
            }
            int count = switch (sector) {
                case 0 -> entrance;
                case 1 -> labRemaining - entrance - upper - basement;
                case 2 -> upper;
                default -> basement;
            };
            int start = plan.size();
            nextGroup = siteSquads(level, plan, occupied, groups, count, spawn, nextGroup, 3);
            if (plan.size() - start != count) throw new IllegalStateException("Incomplete laboratory sector " + sector);
        }
        addLaboratoryRoomGuards(level, plan, occupied, spawn, nextGroup);
        addAmbushes(level, plan, occupied, spawn, exits, squad);
        return List.copyOf(plan);
    }

    private void addAmbushes(ServerLevel level, List<RaidEncounters.Encounter> plan, HashSet<BlockPos> occupied,
                             BlockPos spawn, List<ArenaWorld.Exit> exits, int squad) {
        var sites = new ArrayList<RaidAmbushes.Site>();
        for (var group : List.of(layout.outposts, layout.service)) {
            for (var module : group) {
                int region = region(module);
                var role = switch (region) {
                    case 0 -> RaidLayout.Role.SERVICE;
                    case 1 -> RaidLayout.Role.FREIGHT;
                    default -> RaidLayout.Role.BONDED;
                };
                sites.add(new RaidAmbushes.Site(module.bounds(), module.front(), module.floor(), role));
            }
        }
        if (sites.isEmpty()) return;
        var random = new Random(layout.seed ^ 0x2f6d1e4a9b7c3d51L);
        var planned = RaidAmbushes.plan(sites, spawn, exits, List.copyOf(occupied), EDGE, squad, random,
                pos -> layout.ground(pos.getX(), pos.getZ()) == pos.getY() - 1 && RaidEncounters.isWalkable(level, pos),
                (x, z, floor) -> new BlockPos(x, layout.ground(x, z) + 1, z),
                pos -> !layout.labBounds.expand(20).contains(pos.getX(), pos.getZ())
                        && layout.wall(pos.getX(), pos.getZ()) == 0 && !layout.lake(pos.getX(), pos.getZ()));
        int index = 0;
        for (var ambush : planned) {
            int group = RaidAmbushes.GROUP_BASE + index++;
            int region = ambush.role() == RaidLayout.Role.SERVICE ? 0
                    : ambush.role() == RaidLayout.Role.FREIGHT ? 1 : 2;
            for (int member = 0; member < ambush.hidden().size(); member++) {
                var pos = ambush.hidden().get(member);
                var guard = switch ((region + member) % 4) {
                    case 0 -> Guard.SMG;
                    case 1 -> Guard.PATROL;
                    case 2 -> region == 0 ? Guard.VECTOR : Guard.RIFLE;
                    default -> Guard.PATROL;
                };
                var profile = guardProfiles.computeIfAbsent(guard, unused -> new EnumMap<>(Duty.class))
                        .computeIfAbsent(Duty.SNOW_AMBUSH, duty -> guard.profile(duty, 1));
                occupied.add(pos);
                plan.add(new RaidEncounters.Encounter(profile, YardGunner.Faction.SECURITY, pos, List.of(pos),
                        ambush.area().minX(), ambush.area().maxX(), group, spawn, Duty.SNOW_AMBUSH,
                        null, ambush.area(), null, null, false,
                        new RaidEncounters.Ambush(ambush.triggerArea(), List.of(ambush.sortie().get(member)), ambush.area(), ambush.floor())));
            }
        }
    }

    private void addLaboratoryRoomGuards(ServerLevel level, List<RaidEncounters.Encounter> plan,
                                         HashSet<BlockPos> occupied, BlockPos spawn, int group) {
        var random = new Random(layout.seed ^ 0x8db490660a17ad9bL);
        for (var storey : layout.laboratory.storeys()) {
            for (var room : storey.rooms()) {
                if (!room.hasRoomGuards()) continue;
                var bounds = layout.labRect(room.bounds());
                int floor = FLOOR + storey.floor();
                var posts = new ArrayList<BlockPos>();
                for (int z = bounds.minZ(); z < bounds.maxZ(); z++) {
                    for (int x = bounds.minX(); x < bounds.maxX(); x++) {
                        var pos = new BlockPos(x, floor + 1, z);
                        if (vacant(occupied, pos) && RaidEncounters.isWalkable(level, pos)) posts.add(pos);
                    }
                }
                if (posts.isEmpty()) throw new IllegalStateException("No available laboratory guard post in " + room);
                int count = Math.min(1 + random.nextInt(2), posts.size());
                var garrison = new RaidEncounters.Garrison(bounds, floor);
                for (int i = 0; i < count; i++) {
                    var pos = posts.remove(random.nextInt(posts.size()));
                    var guard = random.nextBoolean() ? Guard.SHOTGUN : Guard.SMG;
                    add(level, plan, occupied, guard, Duty.SNOW_LAB_GUARD, List.of(pos), null,
                            bounds.expand(5), spawn, garrison, group, 1);
                }
                group++;
            }
        }
    }

    private BlockPos labPoint(Point local, int y) {
        return layout.labBlock(local.x(), y, local.z());
    }

    private List<BlockPos> labPosts(ServerLevel level, SnowLaboratory.Room room, int floor) {
        var posts = new ArrayList<BlockPos>();
        var box = room.bounds();
        for (int z = box.minZ() + 2; z < box.maxZ() - 1; z += 3) {
            for (int x = box.minX() + 2; x < box.maxX() - 1; x += 3) {
                var pos = layout.labBlock(x, floor + 1, z);
                if (RaidEncounters.isWalkable(level, pos)) posts.add(pos);
            }
        }
        return posts;
    }

    private int region(Module module) {
        return layout.region(module.door().x(), module.door().z());
    }

    private record GuardPosts(List<BlockPos> points, RaidLayout.Rect bounds, int floor) {}

    private int siteSquads(ServerLevel level, List<RaidEncounters.Encounter> plan, HashSet<BlockPos> occupied,
                           List<GuardPosts> sites, int count, BlockPos spawn, int group, int region) {
        for (boolean placed = true; count >= 2 && placed;) {
            placed = false;
            for (var site : sites) {
                if (count < 2) break;
                var posts = site.points().stream().filter(pos -> vacant(occupied, pos)).toList();
                int members = Math.min(region == 0 ? 3 : 4, Math.min(count, posts.size()));
                if (count - members == 1) members = members > 2 ? members - 1 : 0;
                if (members < 2) continue;
                var garrison = new RaidEncounters.Garrison(site.bounds(), site.floor());
                placeSquad(level, plan, occupied, posts, members, site.bounds().expand(5), spawn, group++,
                        region, List.of(), garrison, false);
                count -= members;
                placed = true;
            }
        }
        return group;
    }

    private void fixedRoadSquad(ServerLevel level, List<RaidEncounters.Encounter> plan, HashSet<BlockPos> occupied,
                                List<BlockPos> candidates, Point target, int count, BlockPos spawn,
                                int group, boolean patrol) {
        var posts = candidates.stream().filter(pos -> vacant(occupied, pos))
                .sorted(Comparator.comparingInt(pos -> horizontal(pos, target))).limit(count).toList();
        if (posts.size() < count) throw new IllegalStateException("Missing Frostfield road posts for squad " + group);
        var route = patrol ? roadRoute(level, posts.getFirst(), 2) : List.<BlockPos>of();
        var area = SnowDefense.bounds(posts, patrol ? 15 : 9);
        placeSquad(level, plan, occupied, posts, count, area, spawn, group, 2, route,
                patrol ? null : new RaidEncounters.Garrison(area, FLOOR + 1), false);
    }

    private int roadSquads(ServerLevel level, List<RaidEncounters.Encounter> plan, HashSet<BlockPos> occupied,
                           List<BlockPos> roads, int remaining, BlockPos spawn, int group, int region) {
        int[] clearance = new int[roads.size()];
        boolean[] checkpoints = new boolean[roads.size()];
        for (int i = 0; i < roads.size(); i++) {
            var pos = roads.get(i);
            checkpoints[i] = nearCheckpoint(pos);
            clearance[i] = occupied.stream().mapToInt(other -> RaidEncounters.horizontalDistanceSquared(pos, other))
                    .min().orElse(Integer.MAX_VALUE);
        }
        for (int number = 0; remaining > 0; number++) {
            int wanted = RaidPatrols.roadSquadSize(region, number, remaining);
            var ranked = new ArrayList<Integer>();
            for (int i = 0; i < roads.size(); i++) {
                if (clearance[i] >= 16) ranked.add(i);
            }
            boolean checkpoint = number % 2 == 0;
            ranked.sort(Comparator.<Integer>comparingInt(i -> clearance[i] + (checkpoint && checkpoints[i] ? 3600 : 0)).reversed());
            List<BlockPos> posts = List.of();
            for (int index : ranked) {
                var anchor = roads.get(index);
                int count = wanted;
                posts = ranked.stream().map(roads::get)
                        .filter(pos -> pos.distSqr(anchor) <= 14 * 14)
                        .sorted(Comparator.comparingDouble(anchor::distSqr)).limit(count).toList();
                if (posts.size() == count) break;
            }
            if (posts.size() != wanted) break;
            var route = roadRoute(level, posts.getFirst(), region);
            placeSquad(level, plan, occupied, posts, wanted, SnowDefense.bounds(posts, 15), spawn,
                    group++, region, route, null, false);
            remaining -= wanted;
            for (int i = 0; i < roads.size(); i++) {
                for (var post : posts) {
                    clearance[i] = Math.min(clearance[i], RaidEncounters.horizontalDistanceSquared(post, roads.get(i)));
                }
            }
        }
        return group;
    }

    private List<BlockPos> roadRoute(ServerLevel level, BlockPos anchor, int region) {
        var route = new ArrayList<BlockPos>();
        route.add(anchor);
        for (var direction : Direction.Plane.HORIZONTAL) {
            for (int step = 1; step <= 12; step++) {
                var next = anchor.relative(direction, step);
                if (layout.region(next.getX(), next.getZ()) != region || !layout.road(next.getX(), next.getZ())
                        || !RaidEncounters.isWalkable(level, next)) break;
                if (step % 4 == 0) route.add(next);
            }
        }
        return List.copyOf(route);
    }

    private void placeSquad(ServerLevel level, List<RaidEncounters.Encounter> plan, HashSet<BlockPos> occupied,
                            List<BlockPos> posts, int count, RaidLayout.Rect area, BlockPos spawn, int group,
                            int region, List<BlockPos> route, RaidEncounters.Garrison garrison, boolean escort) {
        int placed = 0;
        var positions = new ArrayList<BlockPos>();
        for (var pos : posts) {
            if (!vacant(occupied, pos)) continue;
            positions.add(pos);
            if (positions.size() == count) break;
        }
        if (positions.size() != count) throw new IllegalStateException("Incomplete Frostfield squad " + group + ": " + positions);
        for (var pos : positions) {
            var duty = Duty.SNOW_PATROL;
            var guard = switch ((group + placed) % 6) {
                case 0 -> Guard.VECTOR;
                case 1 -> Guard.P90;
                case 2 -> Guard.SMG;
                case 3 -> Guard.PATROL;
                default -> region == 0 ? Guard.PATROL : Guard.RIFLE;
            };
            if (group == SnowDefense.STAIR) {
                duty = Duty.SNOW_STAIR;
                guard = placed < 2 ? (placed == 0 ? Guard.VECTOR : Guard.P90) : Guard.PATROL;
            } else if (group == SnowDefense.COURTYARD && placed == count - 1
                    || region == 2 && group >= SnowDefense.FIRST_SQUAD && group % 11 == 0 && placed == count - 1) {
                duty = Duty.SNOW_FIREBALL;
            } else if (region == 3) {
                long labIndex = plan.stream().filter(enemy -> enemy.duty().laboratory() && enemy.group() != SnowDefense.COMMAND).count();
                duty = escort || labIndex % 5 == 0 ? eliteDuty(escort ? placed : (int) (labIndex / 5)) : Duty.SNOW_LAB;
                guard = switch (duty) {
                    case SNOW_LAB_CLOSE -> placed % 2 == 0 ? Guard.VECTOR : Guard.BREACHER;
                    case SNOW_LAB_SUPPORT -> Guard.SUPPORT;
                    case SNOW_LAB_HEAVY -> (group & 1) == 0 ? Guard.HEAVY : Guard.INNER;
                    case SNOW_LAB_LEADER -> Guard.RIFLE;
                    default -> guard;
                };
            } else if (region == 2 && garrison != null && group % 13 == 0 && placed == 0) {
                guard = Guard.OBSERVER;
                duty = Duty.SNOW_OBSERVER;
            }
            var waypoints = new ArrayList<BlockPos>();
            waypoints.add(pos);
            for (var waypoint : route) if (!waypoint.equals(pos)) waypoints.add(waypoint);
            add(level, plan, occupied, guard, duty, waypoints, null, area, spawn, garrison, group, 1);
            placed++;
        }
    }

    private static Duty eliteDuty(int index) {
        return switch (index % 4) {
            case 0 -> Duty.SNOW_LAB_CLOSE;
            case 1 -> Duty.SNOW_LAB_SUPPORT;
            case 2 -> Duty.SNOW_LAB_HEAVY;
            default -> Duty.SNOW_LAB_LEADER;
        };
    }

    private static boolean vacant(HashSet<BlockPos> occupied, BlockPos pos) {
        return !occupied.contains(pos);
    }

    private static int horizontal(BlockPos pos, Point point) {
        return new Point(pos.getX(), pos.getZ()).distanceSquared(point);
    }

    private List<BlockPos> sitePosts(ServerLevel level, Module module, BlockPos spawn, List<ArenaWorld.Exit> exits) {
        var candidates = new java.util.LinkedHashSet<>(posts(module));
        for (int z = 2; z < module.model().size.depth() - 1; z += 2) {
            for (int x = 2; x < module.model().size.width() - 1; x += 2) {
                candidates.add(world(module, x, 1, z));
            }
        }
        return candidates.stream().filter(pos -> RaidEncounters.allowed(pos, spawn, exits, 72))
                .filter(pos -> RaidEncounters.isWalkable(level, pos)).toList();
    }

    private List<BlockPos> roadPosts(ServerLevel level, BlockPos spawn, List<ArenaWorld.Exit> exits) {
        var candidates = new ArrayList<BlockPos>();
        for (int z = 12; z < EDGE - 12; z += 3) {
            for (int x = 12; x < EDGE - 12; x += 3) {
                if (!layout.road(x, z) || layout.wall(x, z) != 0 || layout.pad(x, z)
                        || layout.labBounds.contains(x, z)) continue;
                var pos = new BlockPos(x, FLOOR + 1, z);
                if (RaidEncounters.allowed(pos, spawn, exits, 76) && RaidEncounters.isWalkable(level, pos)) candidates.add(pos);
            }
        }
        return List.copyOf(candidates);
    }

    private boolean nearCheckpoint(BlockPos pos) {
        var point = new Point(pos.getX(), pos.getZ());
        return layout.rings.gates.stream().anyMatch(gate -> point.distanceSquared(gate.center()) <= 48 * 48)
                || layout.stations.stream().skip(1)
                .anyMatch(station -> point.distanceSquared(station.headhouse().door()) <= 45 * 45);
    }

    private List<BlockPos> posts(Module module) {
        var markers = catalog.posts.get(module.model());
        if (markers != null) return markers.stream().map(pos -> world(module, pos)).toList();
        int center = module.model().size.width() / 2;
        return List.of(world(module, center, 1, 5), world(module, center, 1, 8), world(module, center, 1, 2));
    }

    private void add(ServerLevel level, List<RaidEncounters.Encounter> encounters, HashSet<BlockPos> occupied,
                            Guard guard, Duty duty, List<BlockPos> route, BlockPos target, RaidLayout.Rect area,
                            BlockPos spawn, RaidEncounters.Garrison garrison, int group, int squad) {
        var walkable = route.stream().filter(pos -> RaidEncounters.isWalkable(level, pos)).toList();
        if (walkable.isEmpty() || !walkable.getFirst().equals(route.getFirst())
                || target != null && !RaidEncounters.isWalkable(level, target)) {
            throw new IllegalStateException("Invalid Snowfield patrol for " + duty + " at " + route);
        }
        occupied.add(walkable.getFirst());
        var profile = duty == Duty.SNOW_COMMANDER ? guard.profile(duty, squad)
                : guardProfiles.computeIfAbsent(guard, unused -> new EnumMap<>(Duty.class))
                        .computeIfAbsent(duty, role -> guard.profile(role, 1));
        encounters.add(new RaidEncounters.Encounter(profile, YardGunner.Faction.SECURITY,
                walkable.getFirst(), walkable, area.minX(), area.maxX(), group, spawn, duty, target, area, null, garrison));
    }

    private static void validate(ServerLevel level, List<BlockPos> positions, String name) {
        for (var pos : positions) {
            if (!RaidEncounters.isWalkable(level, pos)) throw new IllegalStateException("Blocked " + name + " at " + pos);
        }
    }

    private void installAlarmPanel(ServerLevel level) {
        alarmPanel = layout.labBlock(96, 1, SnowLaboratory.AXIS - 9);
        level.setBlock(alarmPanel, Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.FLOOR), Block.UPDATE_ALL);
        alarmPanels = List.of(layout.labBlock(96, SnowLaboratory.CEILING_OFFSET, SnowLaboratory.AXIS - 12),
                        layout.labBlock(96, SnowLaboratory.UPPER + SnowLaboratory.CEILING_OFFSET, SnowLaboratory.AXIS - 12),
                        layout.labBlock(97, SnowLaboratory.BASEMENT + SnowLaboratory.CEILING_OFFSET, SnowLaboratory.AXIS - 11))
                .stream().filter(lamp -> level.getBlockState(lamp).is(Blocks.SEA_LANTERN)
                        && level.getBlockState(lamp.south()).is(Blocks.SEA_LANTERN)).toList();
    }

    boolean laboratory(Vec3 point) {
        var corner = layout.labPoint(0, 0);
        return layout.laboratory.inside((int) Math.floor(point.x) - corner.x(), point.y - FLOOR,
                (int) Math.floor(point.z) - corner.z());
    }

    SnowMetro.StairDefense stairDefense() { return stairs; }

    boolean stairTarget(Vec3 point) { return stairs.lane().contains(point) || stairs.upperApproach().contains(point); }

    boolean fireballTarget(Vec3 point) { return !laboratory(point) && !metros.getLast().researchStairwell(point); }

    boolean alarmPanel(BlockPos pos) { return pos.equals(alarmPanel); }

    void cutAlarm() { alarmCut = true; }

    boolean alarmCut() { return alarmCut; }

    void laboratoryAlarm(ServerLevel level, boolean called) {
        for (var lamp : alarmPanels) {
            var color = called ? Blocks.REDSTONE_BLOCK : Blocks.SHROOMLIGHT;
            SnowDefense.set(level, lamp, color);
            SnowDefense.set(level, lamp.south(), color);
            level.playSound(null, lamp, called ? net.minecraft.sounds.SoundEvents.BELL_BLOCK
                    : net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value(), net.minecraft.sounds.SoundSource.HOSTILE, 1.8F, 0.7F);
        }
    }

    BlockPos laboratoryWatchPost(ServerLevel level, RaidEncounters.Encounter encounter, int slot) {
        if (encounter.garrison() == null) return encounter.pos();
        for (var storey : layout.laboratory.storeys()) {
            if (FLOOR + storey.floor() != encounter.garrison().floor()) continue;
            for (var room : storey.rooms()) {
                if (!layout.labRect(room.bounds()).contains(encounter.pos().getX(), encounter.pos().getZ())) continue;
                var door = room.door().step(room.facing().opposite(), 2);
                var side = room.facing().dx == 0 ? Facing.EAST : Facing.SOUTH;
                var pos = labPoint(door.step(side, slot % 2 == 0 ? -2 : 2), storey.floor() + 1);
                if (RaidEncounters.isWalkable(level, pos)) return pos;
            }
        }
        return encounter.pos();
    }

    BlockPos escortPost(ServerLevel level, BlockPos origin, int slot) {
        var center = layout.laboratory.room(SnowLaboratory.Use.COMMAND).center();
        var pos = layout.labBlock(center.x() + (slot % 2 == 0 ? -4 : 4), 1,
                center.z() + (slot < 2 ? 5 : -3));
        return RaidEncounters.isWalkable(level, pos) ? pos : origin;
    }

    List<BlockPos> reinforcementRoute(int group, int slot) {
        return SnowDefense.reserveRoute(layout, group, slot);
    }

    boolean reserveCrate(BlockPos pos) { return pos.equals(bossCache); }

    boolean cacheLocked(BlockPos pos) { return reserveCrate(pos) && !bossDefeated; }

    void phaseTwo(ServerLevel level) {
        for (var pos : alarmLights) {
            level.setBlock(pos.below(), Blocks.RED_STAINED_GLASS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    void defeat() { bossDefeated = true; }

    static BlockPos world(Module module, int x, int y, int z) {
        var point = module.at(x, z);
        return new BlockPos(point.x(), module.floor() + y, point.z());
    }

    private static BlockPos world(Module module, BlockPos offset) {
        return world(module, offset.getX(), offset.getY(), offset.getZ());
    }
}

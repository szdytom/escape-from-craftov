package dev.craftov;

import com.google.gson.JsonObject;
import dev.craftov.RaidLayout.Point;
import dev.craftov.SnowLayout.Module;
import dev.searchablecrates.LootCrate;
import dev.searchablecrates.SearchableCrates;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;

import static dev.craftov.SnowLayout.*;
import static dev.craftov.RaidEncounters.Duty;

final class SnowArena {
    private enum Supplies { RANDOM, FOOD, AMMO, MEDICINE, TACTICAL }
    private enum SupplyKind { GENERAL, MATERIAL }
    private record SupplyPoint(BlockPos pos, SupplyKind kind) {}
    private record Replacement(BlockPos pos, boolean food, boolean surplus) {}
    private record SwapQuota(int ammo, int food, int general) {}

    // The last quota covers rooms inside the laboratory, separately from the research grounds.
    private static final List<SwapQuota> SWAP_QUOTAS = List.of(
            new SwapQuota(6, 3, 6), new SwapQuota(7, 3, 4), new SwapQuota(5, 2, 4), new SwapQuota(6, 4, 6));
    private static final List<String> SUPPLY_TIERS = List.of("outer", "supply", "research");

    enum Guard {
        PATROL("MK18", "mk18", "556x45", RaidConfig.Threat.PATROL, RaidConfig.WeaponStyle.STANDARD, 24, 1),
        FACILITY("HK MK23", "hk_mk23", "45acp", RaidConfig.Threat.LOOKOUT, RaidConfig.WeaponStyle.STANDARD, 20, 1),
        SMG("MP5A5", "hk_mp5a5", "9mm", RaidConfig.Threat.PATROL, RaidConfig.WeaponStyle.SMG, 22, 1),
        RIFLE("QBZ-191", "qbz_191", "58x42", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.STANDARD, 28, 1),
        INNER("FN FAL", "fn_fal", "308", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.SEMI_RIFLE, 32, 2),
        BREACHER("AA-12", "aa12", "12g", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.SHOTGUN, 38, 2),
        OBSERVER("MRAD", "mrad", "338", RaidConfig.Threat.MARKSMAN, RaidConfig.WeaponStyle.BOLT_ACTION, 34, 1),
        PRECISION("SPR-15 HB", "spr15hb", "556x45", RaidConfig.Threat.MARKSMAN, RaidConfig.WeaponStyle.SEMI_RIFLE, 30, 1),
        HEAVY("G3", "hk_g3", "308", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.SEMI_RIFLE, 40, 2),
        SUPPORT("PKM", "pkm", "762x54", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.SUPPORT, 42, 2),
        COMMANDER("PKM", "pkm", "762x54", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.SUPPORT, 72, 2);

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

        RaidConfig.Enemy profile(int squad) {
            var mode = switch (this) {
                case COMMANDER, SUPPORT, PATROL, SMG, RIFLE -> com.tacz.guns.api.item.gun.FireMode.AUTO;
                default -> com.tacz.guns.api.item.gun.FireMode.SEMI;
            };
            var weapon = RaidConfig.snowGun(gun, style, mode, this == COMMANDER ? 60 : 24);
            int hp = health + (this == COMMANDER ? (squad - 1) * 12 : 0);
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
                for (var kind : SupplyKind.values()) {
                    String key = kind.name().toLowerCase(Locale.ROOT) + "_crates";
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
            if (spawns.size() != 4 || new HashSet<>(spawns).size() != 4) {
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
    private final List<SnowGate> gates;
    private final SnowWallSentries wallSentries;
    private final Map<Model, BlockPos> questPoints = new EnumMap<>(Model.class);
    private final HashSet<BlockPos> placedCrates = new HashSet<>();
    private BlockPos bossCache;
    private List<BlockPos> alarmLights = List.of();
    private boolean bossDefeated;

    SnowArena(SnowLayout layout, Catalog catalog, RaidConfig.Rules rules) {
        this.layout = layout;
        this.catalog = catalog;
        this.rules = rules;
        metros = layout.stations.stream().map(SnowMetro::new).toList();
        gates = List.of(checkpointGate(layout, 466), checkpointGate(layout, 528));
        wallSentries = new SnowWallSentries(layout);
    }

    private static SnowGate checkpointGate(SnowLayout layout, int x) {
        var point = layout.labPoint(x, 476);
        return new SnowGate(point.x(), point.z());
    }

    ArenaWorld.Site assemble(ServerLevel level, RaidLayout.Layout raidLayout, int squad, boolean metroRepair,
                             List<Manufacturing.Recipe> archiveRecipes, java.util.Set<String> objectives) {
        var random = new Random(layout.seed ^ 0xaf88e4e66f1e1df7L);
        var placement = RandomSource.create(layout.seed);
        var exits = new ArrayList<ArenaWorld.Exit>();
        var replacements = new ArrayList<List<Replacement>>();
        for (var quota : SWAP_QUOTAS) replacements.add(new ArrayList<>(quota.ammo() + quota.food()));
        SnowArchitecture.laboratory(level, layout);
        for (var gate : gates) gate.build(level);
        // The sliding panels guard the central lab, independently of the eight ring portals.
        place(level, layout.deployment, placement);
        var spawns = catalog.spawns.stream().map(offset -> world(layout.deployment, offset)).toList();
        for (var module : layout.extractions) exits.add(extraction(level, module, placement));

        for (var module : layout.outposts) {
            place(level, module, placement);
            int tier = region(module);
            stock(level, module, random, tier, false, replacements.get(tier), squad);
        }
        for (var module : layout.service) {
            place(level, module, placement);
            stock(level, module, random, 2, false, replacements.get(2), squad);
        }
        var coldRoom = layout.rooms.stream().filter(module -> module.model() == Model.COLD).findFirst().orElseThrow();
        for (var module : layout.rooms) {
            place(level, module, placement);
            stock(level, module, random, 2, module.equals(coldRoom), replacements.get(3), squad);
        }
        // Plant after the surrounding rooms are in place so their block updates
        // cannot uproot the beds while the covered laboratory is still lighting.
        var growth = layout.rooms.stream().filter(room -> room.model() == Model.GROWTH).findFirst().orElseThrow();
        for (int x : new int[]{7, 8, 12, 13}) {
            var crop = x < 10 ? Blocks.CARROTS : Blocks.WHEAT;
            var mature = crop.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, 7);
            for (int z = 5; z <= 10; z++) {
                level.setBlock(world(growth, x, 2, z), mature, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        var gallery = layout.labPoint(469, 483);
        SnowArchitecture.place(level, "gallery_display", new BlockPos(gallery.x(), FLOOR + 8, gallery.z()),
                new StructurePlaceSettings());
        for (int index = 0; index < metros.size(); index++) {
            var station = layout.stations.get(index).headhouse();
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
            for (var position : metros.get(index).build(level)) {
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
        for (var module : layout.rooms) placeExtraSupplies(level, module, 2, supplyRandom);
        placedCrates.addAll(placeArchives(level, archiveRecipes));
        RaidMusic.stock(level, RaidDestination.SNOW, raidLayout, layout.seed, placedCrates);

        if (metroRepair) metros.getFirst().damageStairs(level);
        if (objectives.contains(Operations.METRO_REPAIR)) {
            questPoint(level, layout.stations.getFirst().headhouse());
            questPoint(level, site(Model.SNOWPLOW));
            level.setBlock(metroConsole().above(), Blocks.RED_STAINED_GLASS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        if (objectives.contains(Operations.SNOW_SUPPLY)) questPoint(level, site(Model.CRAWLER_SHOP));
        if (objectives.contains(Operations.SNOW_SAMPLES)) questPoint(level, coldRoom);
        questPoint(level, site(Model.GRIT_SHELTER));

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
    BlockPos metroConsole() { return questPoint(Model.LAKE_STATION); }
    BlockPos traderPosition() { return questPoint(Model.GRIT_SHELTER); }

    void repairMetro(ServerLevel level) {
        metros.getFirst().repair(level);
        level.setBlock(metroConsole().above(), Blocks.LIME_STAINED_GLASS.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    static List<Module> sentryBuildings(SnowLayout layout) {
        var random = new Random(layout.seed ^ 0x1627f4d8d432e671L);
        var buildings = new ArrayList<Module>();
        for (var group : List.of(layout.outposts, layout.service, layout.rooms)) {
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
        wallSentries.build(level);
    }

    private CinderSentries.Tier sentryTier(Module module) {
        return switch (module.model()) {
            case SAMPLE_YARD, COLD_TRIAL -> CinderSentries.Tier.SNOW_ROCKET;
            case RECEPTION, WORKSHOP, SECURITY, POWER, EXCHANGER -> CinderSentries.Tier.SNOW_MACHINE_GUN;
            case SEALED_STORAGE -> CinderSentries.Tier.SNOW_ELITE;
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
        // Decorations enter the same active raid as other persistent entities.
        // Before RaidServer assigns its site, the arena rejects new entities.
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
        for (var module : layout.rooms) {
            if (module.model() == Model.WORKSHOP) {
                var tools = List.of(Items.IRON_PICKAXE, Items.COPPER_INGOT, Items.SHEARS,
                        Items.IRON_AXE, Items.BRUSH, Items.IRON_SHOVEL);
                for (int i = 0; i < tools.size(); i++) {
                    wallDisplay(level, module, 14, 4 - i / 3, 4 + 2 * (i % 3), Direction.WEST,
                            new ItemStack(tools.get(i)));
                }
            } else if (module.model() == Model.SEALED_STORAGE) {
                for (int x : new int[]{5, 11}) {
                    var face = x == 5 ? Direction.EAST : Direction.WEST;
                    for (int z : new int[]{3, 7, 11}) {
                        wallDisplay(level, module, x, 3, z, face,
                                new ItemStack(x == 5 ? Blocks.COPPER_GRATE : Items.LANTERN));
                        wallDisplay(level, module, x, 2, z, face,
                                new ItemStack(x == 5 ? Items.IRON_INGOT : Items.HOPPER));
                    }
                }
            }
        }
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
        if (!level.addFreshEntity(frame)) throw new IllegalStateException("Could not place wall display at " + pos);
    }

    private static String id(Model model) { return model.name().toLowerCase(Locale.ROOT); }

    private void stock(ServerLevel level, Module module, Random random, int tier, boolean trainingColdRoom,
                       List<Replacement> replacements, int squad) {
        var positions = catalog.crates.get(module.model());
        if (positions.size() < module.crates()) throw new IllegalStateException("Insufficient loot markers: " + module.model());
        var gun = switch (module.model()) {
            case LAKE_PATROL, SOUTH_PATROL, NORTH_PATROL, RECEPTION, CHANGING, TRIAGE, ARCHIVE, OFFICE,
                 DEPLOYMENT, NORTHWEST_EXIT,
                 SOUTHEAST_EXIT, LAKE_STATION, FIELD_STATION, RESEARCH_STATION,
                 FISHING_SHED, FORESTRY, DORMITORY, GRIT_SHELTER, AVALANCHE, FIELD_INFIRMARY -> Guard.FACILITY;
            case SOUTH_WEATHER, EAST_SUPPLY, NORTH_WAREHOUSE, LOADING_SHED, SERVICE_STATION, STORAGE_YARD,
                 WORKSHOP, LAKE_RESCUE, SNOWPLOW, RADIO_RELAY,
                 HEATING_PLANT, CRAWLER_SHOP, FUEL_FARM, SORTING, AIRLOCK, PRETREATMENT, EXCHANGER,
                 REFRIGERATION, EFFLUENT -> Guard.PATROL;
            case EAST_PUMP, OBSERVATION -> Guard.OBSERVER;
            case GRID_STATION, COLD_TRIAL, HILL_OBSERVATORY, QUARANTINE_SHOP, SAMPLE_YARD, POWER,
                 CROP_GREENHOUSE, ICE_DRILL, DATA, MICROSCOPY, CHEMISTRY, THERMAL, MATERIALS,
                 GROWTH, SEALED_STORAGE, SECURITY -> Guard.INNER;
            case COLD, CONTAINMENT -> Guard.BREACHER;
        };
        int ammo = 0;
        int food = 0;
        for (int i = 0; i < module.crates(); i++) {
            var local = positions.get(i);
            var position = world(module, local.getX(), local.getY(), local.getZ());
            boolean cache = module.model() == Model.CONTAINMENT && i == 0;
            var supplies = i != 0 ? Supplies.RANDOM : switch (module.model()) {
                case LAKE_RESCUE -> Supplies.FOOD;
                case SNOWPLOW -> Supplies.AMMO;
                case FIELD_INFIRMARY -> Supplies.MEDICINE;
                case RADIO_RELAY, EAST_SUPPLY, HEATING_PLANT, CRAWLER_SHOP, NORTH_WAREHOUSE,
                     SAMPLE_YARD, HILL_OBSERVATORY, SEALED_STORAGE -> Supplies.TACTICAL;
                default -> Supplies.RANDOM;
            };
            boolean coldCache = trainingColdRoom && i == 0;
            crate(level, position, random, tier, gun, cache, coldCache, supplies, squad);
            if (cache) bossCache = position;
            if (supplies == Supplies.RANDOM && !cache && !coldCache) {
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

    private List<BlockPos> placeArchives(ServerLevel level, List<Manufacturing.Recipe> recipes) {
        var candidates = new ArrayList<RaidArchives.Candidate>();
        for (var group : List.of(layout.outposts, layout.service, layout.rooms)) {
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
        var block = kind == SupplyKind.GENERAL ? SearchableCrates.LOOT_CRATE.get() : SearchableCrates.MATERIAL_CRATE.get();
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (!(level.getBlockEntity(pos) instanceof LootCrate crate)) throw new IllegalStateException("Missing crate at " + pos);
        var path = "snow/" + SUPPLY_TIERS.get(tier) + "_" + kind.name().toLowerCase(Locale.ROOT);
        var table = ResourceKey.create(Registries.LOOT_TABLE, Craftov.id(path));
        var loot = ArenaWorld.rollCrateLoot(level, table, pos, random.nextLong());
        crate.setLoot(loot.stream().limit(LootCrate.CAPACITY).toList(), null);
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
            loot.add(new ItemStack(tier == 0 ? Items.GOLD_INGOT : Items.EMERALD, tier == 0 ? 2 : 1));
            if (tier > 0) {
                loot.add(tier == 1 ? Guard.RIFLE.ammo(24) : Guard.INNER.ammo(18));
                loot.add(stack(RaidConfig.Kind.ATTACHMENT, "tacz",
                        random.nextBoolean() ? "scope_lpvo_1_6" : "muzzle_silencer_knight_qd", 1).create());
                if (random.nextInt(4) == 0) loot.add((tier == 1 ? Guard.RIFLE : Guard.HEAVY).gun.create());
            }
        } else if (random.nextInt(tier == 2 ? 42 : tier == 1 ? 85 : 140) == 0) {
            loot.add(gun.gun.create());
            loot.add(gun.ammo(gun == Guard.OBSERVER ? 6 : 12));
        }
        loot.addAll(ammoBoxLoot);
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

    private List<RaidEncounters.Encounter> encounters(ServerLevel level, BlockPos spawn,
                                                     List<ArenaWorld.Exit> exits, int squad) {
        var plan = new ArrayList<RaidEncounters.Encounter>();
        var occupied = new HashSet<>(questPoints.values());
        var hall = layout.rooms.getFirst();
        var initial = world(hall, 8, 1, 4);
        var retreat = world(hall, 8, 1, 12);
        alarmLights = List.of(world(hall, 5, 5, 6), world(hall, 11, 5, 12));
        for (var alarm : alarmLights) level.setBlock(alarm, Blocks.SEA_LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        add(level, plan, Guard.COMMANDER.profile(squad), Duty.SNOW_COMMANDER,
                List.of(initial), retreat, hall.bounds(), spawn);
        occupied.add(initial);
        var post = layout.labPoint(521, 477);
        var checkpoint = new BlockPos(post.x(), FLOOR + 1, post.z());
        add(level, plan, Guard.BREACHER.profile(squad), Duty.SNOW_BREACHER,
                List.of(checkpoint, checkpoint.west(3)), null, layout.labBounds, spawn);
        occupied.add(checkpoint);

        var staffing = RaidStaffing.forSquad(squad);
        var sites = staffing.snowSites;
        var reinforcements = staffing.reinforcements(RaidDestination.SNOW);
        var outer = new ArrayList<>(layout.outposts.stream().filter(module -> region(module) == 0).toList());
        if (staffing == RaidStaffing.SOLO) {
            var westExit = RaidEncounters.westExit(exits);
            outer.sort(Comparator.comparing(module -> RaidEncounters.onWestApproach(module.door(), spawn, westExit)));
        }
        placeSiteGuards(level, plan, occupied, outer, sites.outer(), reinforcements.outer(), 0, spawn, exits);
        placeSiteGuards(level, plan, occupied, layout.outposts.stream().filter(module -> region(module) == 1).toList(),
                sites.middle(), reinforcements.middle(), 1, spawn, exits);
        placeSiteGuards(level, plan, occupied, layout.service,
                sites.deep(), reinforcements.deep(), 2, spawn, exits);
        placeSiteGuards(level, plan, occupied, layout.rooms.subList(1, layout.rooms.size()),
                sites.interior(), reinforcements.interior(), 3, spawn, exits);

        var candidates = roadPosts(level, spawn, exits);
        placeRoadGuards(level, plan, occupied, candidates, 0, 32, spawn, false);
        placeRoadGuards(level, plan, occupied, candidates, 1, 28, spawn, false);
        placeRoadGuards(level, plan, occupied, candidates, 2, 16, spawn, false);
        placeRoadGuards(level, plan, occupied, candidates, 0, 8, spawn, true);
        placeRoadGuards(level, plan, occupied, candidates, 1, 10, spawn, true);
        placeRoadGuards(level, plan, occupied, candidates, 2, 8, spawn, true);
        return List.copyOf(plan);
    }

    private int region(Module module) {
        return layout.region(module.door().x(), module.door().z());
    }

    private void placeSiteGuards(ServerLevel level, List<RaidEncounters.Encounter> plan, HashSet<BlockPos> occupied,
                                 List<Module> modules, int count, int reinforcements, int tier, BlockPos spawn,
                                 List<ArenaWorld.Exit> exits) {
        var positions = modules.stream().map(module -> sitePosts(level, module, spawn, exits, tier)).toList();
        int[] next = new int[modules.size()];
        int placed = 0;
        for (boolean progress = true; placed < count && progress;) {
            progress = false;
            for (int index = 0; index < modules.size() && placed < count; index++) {
                var module = modules.get(index);
                var candidates = positions.get(index);
                while (next[index] < candidates.size()) {
                    var pos = candidates.get(next[index]++);
                    if (occupied.stream().anyMatch(other -> other.distSqr(pos) < 9)) continue;
                    addSiteGuard(level, plan, module, pos, spawn, tier, placed, modules.size(), false);
                    occupied.add(pos);
                    placed++;
                    progress = true;
                    break;
                }
            }
        }
        if (placed < count) Craftov.LOG.warn("Planned {} of {} Frostfield site guards for tier {}", placed, count, tier);
        int added = 0;
        for (int pass = 0; pass < 2 && added < reinforcements; pass++) {
            for (int index = 0; index < modules.size() && added < reinforcements; index++) {
                var pos = RaidEncounters.reinforcementPost(positions.get(index), occupied);
                if (pos == null) continue;
                addSiteGuard(level, plan, modules.get(index), pos, spawn, tier, placed + added, modules.size(), true);
                occupied.add(pos);
                added++;
            }
        }
        if (added < reinforcements) {
            Craftov.LOG.warn("Planned {} of {} requested Frostfield reinforcements for tier {}", added, reinforcements, tier);
        }
    }

    private void addSiteGuard(ServerLevel level, List<RaidEncounters.Encounter> plan, Module module, BlockPos pos,
                              BlockPos spawn, int tier, int placed, int siteCount, boolean reinforcement) {
        var guard = switch (tier) {
            case 0 -> module.model() == Model.SNOWPLOW || module.model() == Model.RADIO_RELAY
                    ? placed % 3 == 0 ? Guard.PATROL : Guard.SMG
                    : placed % 3 == 0 ? Guard.FACILITY : Guard.SMG;
            case 1 -> placed % 5 == 0 ? Guard.PRECISION : placed % 3 == 0 ? Guard.INNER : Guard.RIFLE;
            case 2 -> module.model() == Model.HILL_OBSERVATORY && placed < siteCount
                    ? Guard.OBSERVER : placed % 4 == 0 ? Guard.PRECISION : Guard.INNER;
            default -> switch (module.model()) {
                case AIRLOCK, RECEPTION, CHANGING, TRIAGE, QUARANTINE_SHOP -> Guard.BREACHER;
                case SECURITY, POWER -> placed % 2 == 0 ? Guard.HEAVY : Guard.SUPPORT;
                case SEALED_STORAGE, REFRIGERATION, COLD, OBSERVATION -> Guard.HEAVY;
                default -> Guard.INNER;
            };
        };
        var duty = guard == Guard.FACILITY ? Duty.SNOW_FACILITY
                : tier == 0 ? Duty.SNOW_PATROL : guard == Guard.OBSERVER || guard == Guard.PRECISION
                ? Duty.SNOW_OBSERVER : Duty.SNOW_INNER;
        var route = new ArrayList<BlockPos>();
        route.add(pos);
        if (!reinforcement) {
            for (var marker : posts(module)) {
                if (marker.distSqr(pos) < 144 && marker.getY() == pos.getY()) route.add(marker);
            }
        }
        var profile = guard.profile(1);
        if (guard == Guard.FACILITY) {
            profile = profile.withWeapons(rules.loadout(RaidConfig.Loadout.PISTOL_SENTRY, profile));
        }
        add(level, plan, profile, duty, route, null, module.bounds().expand(4), spawn);
    }

    private List<BlockPos> sitePosts(ServerLevel level, Module module, BlockPos spawn, List<ArenaWorld.Exit> exits, int tier) {
        var candidates = new java.util.LinkedHashSet<>(posts(module));
        for (int z = 2; z < module.model().size.depth() - 1; z += 2) {
            for (int x = 2; x < module.model().size.width() - 1; x += 2) {
                candidates.add(world(module, x, 1, z));
            }
        }
        return candidates.stream().filter(pos -> RaidEncounters.allowed(pos, spawn, exits, tier == 0 ? 64 : 40))
                .filter(pos -> RaidEncounters.isWalkable(level, pos)).toList();
    }

    private List<BlockPos> roadPosts(ServerLevel level, BlockPos spawn, List<ArenaWorld.Exit> exits) {
        var candidates = new ArrayList<BlockPos>();
        for (int z = 12; z < EDGE - 12; z += 3) {
            for (int x = 12; x < EDGE - 12; x += 3) {
                if (!layout.road(x, z) || layout.wall(x, z) != 0 || layout.pad(x, z)
                        || layout.labBounds.contains(x, z)) continue;
                var pos = new BlockPos(x, FLOOR + 1, z);
                if (RaidEncounters.allowed(pos, spawn, exits, 64) && RaidEncounters.isWalkable(level, pos)) {
                    candidates.add(pos);
                }
            }
        }
        return candidates;
    }

    private void placeRoadGuards(ServerLevel level, List<RaidEncounters.Encounter> plan, HashSet<BlockPos> occupied,
                                 List<BlockPos> candidates, int region, int count, BlockPos spawn, boolean checkpoint) {
        var points = candidates.stream().filter(pos -> layout.region(pos.getX(), pos.getZ()) == region
                && (checkpoint == nearCheckpoint(pos))).toList();
        int[] clearance = new int[points.size()];
        for (int index = 0; index < points.size(); index++) {
            var pos = points.get(index);
            clearance[index] = occupied.stream().mapToInt(other -> RaidEncounters.horizontalDistanceSquared(pos, other))
                    .min().orElse(Integer.MAX_VALUE);
        }
        int placed = 0;
        for (; placed < count; placed++) {
            int best = -1;
            for (int index = 0; index < points.size(); index++) {
                if (clearance[index] >= 16 && (best < 0 || clearance[index] > clearance[best])) best = index;
            }
            if (best < 0) break;
            var pos = points.get(best);
            for (int index = 0; index < points.size(); index++) {
                clearance[index] = Math.min(clearance[index], RaidEncounters.horizontalDistanceSquared(pos, points.get(index)));
            }
            var guard = switch (region) {
                case 0 -> checkpoint && placed % 3 == 0 ? Guard.PATROL : Guard.SMG;
                case 1 -> placed % 5 == 0 ? Guard.INNER : Guard.RIFLE;
                default -> placed % 4 == 0 ? Guard.PRECISION : Guard.INNER;
            };
            var route = new ArrayList<BlockPos>();
            route.add(pos);
            for (var direction : Direction.Plane.HORIZONTAL) {
                for (int step = 1; step <= 8; step++) {
                    var next = pos.relative(direction, step);
                    if (layout.region(next.getX(), next.getZ()) != region || !layout.road(next.getX(), next.getZ())
                            || !RaidEncounters.isWalkable(level, next)) break;
                    if (step == 4 || step == 8) route.add(next);
                }
            }
            add(level, plan, guard.profile(1), guard == Guard.PRECISION ? Duty.SNOW_OBSERVER : Duty.SNOW_PATROL,
                    route, null, RaidLayout.Rect.between(new Point(pos.getX() - 14, pos.getZ() - 14),
                            new Point(pos.getX() + 14, pos.getZ() + 14)), spawn);
            occupied.add(pos);
        }
        if (placed < count) Craftov.LOG.warn("Planned {} of {} Frostfield {} guards in region {}", placed, count,
                checkpoint ? "checkpoint" : "road", region);
    }

    private boolean nearCheckpoint(BlockPos pos) {
        var point = new Point(pos.getX(), pos.getZ());
        return layout.rings.gates.stream().anyMatch(gate -> point.distanceSquared(gate.center()) <= 48 * 48)
                || layout.stations.stream().filter(station -> station.headhouse().model() != Model.LAKE_STATION)
                .anyMatch(station -> point.distanceSquared(station.headhouse().door()) <= 45 * 45);
    }

    private List<BlockPos> posts(Module module) {
        var markers = catalog.posts.get(module.model());
        if (markers != null) {
            return markers.stream().map(pos -> world(module, pos)).toList();
        }
        int center = module.model().size.width() / 2;
        return List.of(world(module, center, 1, 5), world(module, center, 1, 8),
                world(module, center, 1, 2));
    }

    private static void add(ServerLevel level, List<RaidEncounters.Encounter> encounters, RaidConfig.Enemy profile,
                            Duty duty, List<BlockPos> route, BlockPos target, RaidLayout.Rect area, BlockPos spawn) {
        var walkable = route.stream().filter(pos -> RaidEncounters.isWalkable(level, pos)).toList();
        if (walkable.isEmpty() || target != null && !RaidEncounters.isWalkable(level, target)) {
            throw new IllegalStateException("Invalid Snowfield patrol for " + duty + " at " + route);
        }
        encounters.add(new RaidEncounters.Encounter(profile, YardGunner.Faction.SECURITY, walkable.getFirst(),
                walkable, area.minX(), area.maxX(), 30000 + encounters.size(), spawn, duty, target, area));
    }

    private static void validate(ServerLevel level, List<BlockPos> positions, String name) {
        for (var pos : positions) {
            if (!RaidEncounters.isWalkable(level, pos)) throw new IllegalStateException("Blocked " + name + " at " + pos);
        }
    }

    void tick(ServerLevel level) {
        metros.forEach(metro -> metro.tick(level));
        gates.forEach(gate -> gate.tick(level));
    }

    boolean control(ServerLevel level, BlockPos pos) {
        for (var metro : metros) if (metro.start(level, pos)) return true;
        return false;
    }

    boolean cacheLocked(BlockPos pos) { return pos.equals(bossCache) && !bossDefeated; }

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

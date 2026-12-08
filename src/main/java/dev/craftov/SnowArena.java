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
import net.minecraft.world.phys.Vec3;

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
    private static final List<String> SUPPLY_ATTACHMENTS = List.of("muzzle_silencer_knight_qd", "scope_lpvo_1_6");
    private static final List<String> RESEARCH_ATTACHMENTS = List.of(
            "muzzle_silencer_knight_qd", "scope_lpvo_1_6", "scope_mk4ert", "stock_psg", "muzzle_silencer_sg");

    enum Guard {
        PATROL("MK18", "mk18", "556x45", RaidConfig.Threat.PATROL, RaidConfig.WeaponStyle.STANDARD, 24, 1),
        FACILITY("HK MK23", "hk_mk23", "45acp", RaidConfig.Threat.LOOKOUT, RaidConfig.WeaponStyle.STANDARD, 20, 1),
        SMG("MP5A5", "hk_mp5a5", "9mm", RaidConfig.Threat.PATROL, RaidConfig.WeaponStyle.SMG, 22, 1),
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
    private final Map<Guard, Map<Duty, RaidConfig.Enemy>> guardProfiles = new EnumMap<>(Guard.class);
    private SnowMetro.StairDefense stairs;
    private BlockPos alarmPanel;
    private List<BlockPos> alarmPanels = List.of();
    private boolean alarmCut;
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

        var researchMetro = metros.getLast();
        stairs = researchMetro.defendResearchExit(level);
        if (objectives.contains(Operations.METRO_REPAIR)) {
            questPoint(level, layout.stations.getLast().headhouse());
            questPoint(level, site(Model.SNOWPLOW));
            level.setBlock(metroConsole().above(), Blocks.RED_STAINED_GLASS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        if (metroRepair) researchMetro.damageStairs(level);
        if (objectives.contains(Operations.SNOW_SUPPLY)) questPoint(level, site(Model.CRAWLER_SHOP));
        if (objectives.contains(Operations.SNOW_SAMPLES)) questPoint(level, coldRoom);
        if (objectives.contains(Operations.SNOW_RESCUE_LOG)) questPoint(level, site(Model.LAKE_RESCUE));
        if (objectives.contains(Operations.SNOW_WEATHER_READING)) questPoint(level, site(Model.SOUTH_WEATHER));
        if (objectives.contains(Operations.SNOW_RADIO_CHECK)) questPoint(level, site(Model.RADIO_RELAY));
        questPoint(level, site(Model.GRIT_SHELTER));

        SnowDefense.buildLaboratoryDrives(level, layout);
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
    BlockPos metroConsole() { return questPoint(Model.RESEARCH_STATION); }
    Point lakesideMetroEntrance() { return layout.stations.getFirst().headhouse().door(); }
    BlockPos traderPosition() { return questPoint(Model.GRIT_SHELTER); }

    boolean protectsDamagedStairs(BlockPos pos) { return metros.getLast().protectsDamagedStairs(pos); }

    void repairMetro(ServerLevel level) {
        metros.getLast().repair(level);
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
        var stairTier = CinderSentries.Tier.SNOW_STAIR;
        RaidSentries.place(level, stairs.sentry(), Direction.UP, stairs.facing().toYRot(),
                Craftov.id(stairTier.loadouts.getFirst()),
                turret -> CinderSentries.configureStair(turret, stairs));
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
                var attachments = tier == 1 ? SUPPLY_ATTACHMENTS : RESEARCH_ATTACHMENTS;
                var attachment = attachments.get(random.nextInt(attachments.size()));
                loot.add(stack(RaidConfig.Kind.ATTACHMENT, "tacz", attachment, 1).create());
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

    List<RaidEncounters.Encounter> encounters(ServerLevel level, BlockPos spawn,
                                                     List<ArenaWorld.Exit> exits, int squad) {
        var plan = new ArrayList<RaidEncounters.Encounter>();
        var occupied = new HashSet<>(questPoints.values());
        occupied.add(alarmPanel);
        var hall = layout.rooms.getFirst();
        var initial = world(hall, 8, 1, 4);
        var retreat = world(hall, 8, 1, 12);
        alarmLights = List.of(world(hall, 5, 5, 6), world(hall, 11, 5, 12));
        for (var alarm : alarmLights) SnowDefense.set(level, alarm, Blocks.SEA_LANTERN);
        add(level, plan, occupied, Guard.COMMANDER, Duty.SNOW_COMMANDER, List.of(initial), retreat,
                hall.bounds(), spawn, null, SnowDefense.COMMAND, squad);
        var escorts = sitePosts(level, hall, spawn, exits).stream().filter(pos -> pos.distSqr(retreat) >= 4).toList();
        placeSquad(level, plan, occupied, escorts, 4, hall.bounds().expand(4), spawn,
                SnowDefense.COMMAND, 3, List.of(), new RaidEncounters.Garrison(hall.bounds(), hall.floor()), true);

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
            int area = sector;
            var rooms = layout.rooms.subList(1, layout.rooms.size()).stream()
                    .filter(room -> labSector(room) == area).toList();
            var groups = new ArrayList<GuardPosts>();
            if (sector == 0) {
                for (int[] checkpoint : new int[][]{{469, 476}, {521, 477}}) {
                    var positions = new ArrayList<BlockPos>();
                    for (int z = -2; z <= 2; z++) {
                        for (int x = -2; x <= 2; x += 2) {
                            var point = layout.labPoint(checkpoint[0] + x, checkpoint[1] + z);
                            var pos = new BlockPos(point.x(), FLOOR + 1, point.z());
                            if (RaidEncounters.isWalkable(level, pos)) positions.add(pos);
                        }
                    }
                    if (positions.size() >= 3) {
                        groups.add(new GuardPosts(List.copyOf(positions.subList(0, 3)),
                                SnowDefense.bounds(positions, 3), FLOOR));
                    }
                }
            }
            for (var room : rooms) {
                groups.add(new GuardPosts(sitePosts(level, room, spawn, exits), room.bounds(), room.floor()));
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
        return List.copyOf(plan);
    }

    private static int labSector(Module room) {
        if (room.floor() > FLOOR) return 2;
        if (room.floor() < FLOOR) return 3;
        return switch (room.model()) {
            case RECEPTION, AIRLOCK, CHANGING, TRIAGE -> 0;
            default -> 1;
        };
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
        for (int number = 0; remaining >= 2; number++) {
            int wanted = Math.min(remaining, region == 0 ? 3 : 4);
            if (remaining - wanted == 1) wanted--;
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

    void tick(ServerLevel level) {
        metros.forEach(metro -> metro.tick(level));
        gates.forEach(gate -> gate.tick(level));
    }

    private void installAlarmPanel(ServerLevel level) {
        var room = layout.rooms.stream().filter(module -> module.model() == Model.SECURITY).findFirst().orElseThrow();
        var crates = catalog.crates.get(room.model()).stream().map(pos -> world(room, pos)).toList();
        for (int z = 3; z < room.model().size.depth() - 2 && alarmPanel == null; z++) {
            for (int x : new int[]{2, room.model().size.width() - 3}) {
                var pos = world(room, x, 1, z);
                if (crates.contains(pos) || !RaidEncounters.isWalkable(level, pos) || !level.isEmptyBlock(pos)) continue;
                alarmPanel = pos;
                break;
            }
        }
        if (alarmPanel == null) throw new IllegalStateException("Missing Frostfield alarm panel position");
        level.setBlock(alarmPanel, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR), Block.UPDATE_ALL);
        var lamps = new ArrayList<BlockPos>();
        for (var model : List.of(Model.SECURITY, Model.OBSERVATION, Model.POWER)) {
            var post = layout.rooms.stream().filter(module -> module.model() == model).findFirst().orElseThrow();
            var lamp = world(post, post.model().size.width() / 2, 4, 2);
            SnowDefense.set(level, lamp, Blocks.SEA_LANTERN);
            lamps.add(lamp);
        }
        alarmPanels = List.copyOf(lamps);
    }

    boolean laboratory(Vec3 point) {
        var corner = layout.labPoint(448, 448);
        double x = point.x - corner.x();
        double z = point.z - corner.z();
        if (point.y < FLOOR - 8 || point.y > FLOOR + 18) return false;
        return x >= 20 && x <= 81 && z >= 5 && z <= 58
                || x >= 20 && x <= 64 && z >= 58 && z <= 103
                || x >= 12 && x < 20 && z >= 15 && z <= 39;
    }

    SnowMetro.StairDefense stairDefense() { return stairs; }

    boolean stairTarget(Vec3 point) { return stairs.lane().contains(point) || stairs.upperApproach().contains(point); }

    boolean fireballTarget(Vec3 point) { return !laboratory(point) && !metros.getLast().researchStairwell(point); }

    boolean alarmPanel(BlockPos pos) { return pos.equals(alarmPanel); }

    void cutAlarm() { alarmCut = true; }

    boolean alarmCut() { return alarmCut; }

    void laboratoryAlarm(ServerLevel level, boolean called) {
        for (var lamp : alarmPanels) {
            SnowDefense.set(level, lamp, called ? Blocks.REDSTONE_BLOCK : Blocks.SHROOMLIGHT);
            level.playSound(null, lamp, called ? net.minecraft.sounds.SoundEvents.BELL_BLOCK
                    : net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value(), net.minecraft.sounds.SoundSource.HOSTILE, 1.8F, 0.7F);
        }
    }

    BlockPos laboratoryWatchPost(ServerLevel level, RaidEncounters.Encounter encounter, int slot) {
        if (encounter.garrison() == null) return encounter.pos();
        for (var room : layout.rooms) {
            int x = encounter.pos().getX();
            int z = encounter.pos().getZ();
            if (room.floor() != encounter.garrison().floor() || !room.bounds().contains(x, z)) continue;
            int center = room.model().size.width() / 2;
            for (int depth : new int[]{2, 3, 1}) {
                var position = world(room, center + (slot % 2 == 0 ? -2 : 2), 1, depth);
                if (RaidEncounters.isWalkable(level, position)) return position;
            }
        }
        return encounter.pos();
    }

    BlockPos escortPost(ServerLevel level, BlockPos origin, int slot) {
        var hall = layout.rooms.getFirst();
        var pos = switch (slot) {
            case 0 -> world(hall, 11, 1, 11);
            case 1 -> world(hall, 5, 1, 5);
            case 2 -> world(hall, 11, 1, 8);
            default -> world(hall, 4, 1, 9);
        };
        return RaidEncounters.isWalkable(level, pos) ? pos : origin;
    }

    List<BlockPos> reinforcementRoute(int group, int slot) {
        return SnowDefense.reserveRoute(layout, group, slot);
    }

    boolean control(ServerLevel level, BlockPos pos) {
        for (var metro : metros) if (metro.start(level, pos)) return true;
        return false;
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

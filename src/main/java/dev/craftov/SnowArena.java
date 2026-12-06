package dev.craftov;

import com.google.gson.JsonObject;
import dev.craftov.SnowLayout.Module;
import dev.searchablecrates.LootCrate;
import dev.searchablecrates.SearchableCrates;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;

import static dev.craftov.SnowLayout.*;
import static dev.craftov.RaidEncounters.Duty;

final class SnowArena {
    private enum Supplies { RANDOM, FOOD, AMMO, MEDICINE }

    enum Guard {
        PATROL("MK18", "mk18", "556x45", RaidConfig.Threat.PATROL, RaidConfig.WeaponStyle.STANDARD, 24, 1),
        FACILITY("HK MK23", "hk_mk23", "45acp", RaidConfig.Threat.LOOKOUT, RaidConfig.WeaponStyle.STANDARD, 20, 1),
        INNER("FN FAL", "fn_fal", "308", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.SEMI_RIFLE, 28, 2),
        BREACHER("AA-12", "aa12", "12g", RaidConfig.Threat.WARDEN, RaidConfig.WeaponStyle.SHOTGUN, 38, 2),
        OBSERVER("MRAD", "mrad", "338", RaidConfig.Threat.MARKSMAN, RaidConfig.WeaponStyle.BOLT_ACTION, 34, 1),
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
            var mode = this == COMMANDER ? com.tacz.guns.api.item.gun.FireMode.AUTO
                    : this == PATROL ? com.tacz.guns.api.item.gun.FireMode.AUTO
                    : com.tacz.guns.api.item.gun.FireMode.SEMI;
            var weapon = RaidConfig.snowGun(gun, style, mode, this == COMMANDER ? 60 : 24);
            int hp = health + (this == COMMANDER ? (squad - 1) * 12 : 0);
            return new RaidConfig.Enemy(threat, title, hp, armor, List.of(weapon), 1);
        }

        ItemStack ammo(int count) {
            return new RaidConfig.Stack(ammo.kind(), ammo.id(), count).create();
        }
    }

    private record ExtractionControls(BlockPos lever, BlockPos lamp, BlockPos approach) {}

    record Catalog(Map<Model, List<BlockPos>> crates, Map<Model, List<BlockPos>> posts,
                   List<BlockPos> spawns, Map<Model, ExtractionControls> controls) {
        static Catalog load(MinecraftServer server) throws IOException {
            var json = RaidConfig.read(server, "snow_layout");
            var sites = new EnumMap<Model, List<BlockPos>>(Model.class);
            var posts = new EnumMap<Model, List<BlockPos>>(Model.class);
            var controls = new EnumMap<Model, ExtractionControls>(Model.class);
            for (var model : Model.values()) {
                var name = id(model);
                var template = server.getStructureManager().get(Craftov.id("snow/" + name));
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
                if (building.has("posts")) posts.put(model, points(building, "posts"));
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
            return new Catalog(Map.copyOf(sites), Map.copyOf(posts), spawns, Map.copyOf(controls));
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
    }

    private static SnowGate checkpointGate(SnowLayout layout, int x) {
        var point = layout.labPoint(x, 476);
        return new SnowGate(point.x(), point.z());
    }

    ArenaWorld.Site assemble(ServerLevel level, RaidLayout.Layout raidLayout, int squad) {
        var random = new Random(layout.seed ^ 0xaf88e4e66f1e1df7L);
        var placement = RandomSource.create(layout.seed);
        var exits = new ArrayList<ArenaWorld.Exit>();
        SnowArchitecture.laboratory(level, layout);
        for (var gate : gates) gate.build(level);
        // The sliding panels guard the central lab, independently of the eight ring portals.
        place(level, layout.deployment, placement);
        var spawns = catalog.spawns.stream().map(offset -> world(layout.deployment, offset)).toList();
        for (var module : layout.extractions) exits.add(extraction(level, module, placement));

        for (var module : layout.outposts) {
            place(level, module, placement);
            stock(level, module, random, layout.region(module.door().x(), module.door().z()), false);
        }
        for (var module : layout.service) {
            place(level, module, placement);
            stock(level, module, random, 2, false);
        }
        var coldRoom = layout.rooms.stream().filter(module -> module.model() == Model.COLD).findFirst().orElseThrow();
        for (var module : layout.rooms) {
            place(level, module, placement);
            stock(level, module, random, 2, module.equals(coldRoom));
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
                crate(level, position, random, 0, Guard.FACILITY, false, false, Supplies.RANDOM);
            }
        }

        validate(level, spawns, "deployment");
        if (placedCrates.size() != layout.crateCount()) {
            throw new IllegalStateException("Incorrect Snowfield crate count: " + placedCrates.size());
        }
        var encounters = encounters(level, spawns.getFirst(), squad);
        return new ArenaWorld.Site(List.copyOf(spawns), List.copyOf(exits), raidLayout, encounters, null,
                java.util.Set.of(), List.of());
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

    private void stock(ServerLevel level, Module module, Random random, int tier, boolean trainingColdRoom) {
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
        for (int i = 0; i < module.crates(); i++) {
            var local = positions.get(i);
            var position = world(module, local.getX(), local.getY(), local.getZ());
            boolean cache = module.model() == Model.CONTAINMENT && i == 0;
            var supplies = i != 0 ? Supplies.RANDOM : switch (module.model()) {
                case LAKE_RESCUE -> Supplies.FOOD;
                case SNOWPLOW -> Supplies.AMMO;
                case FIELD_INFIRMARY -> Supplies.MEDICINE;
                default -> Supplies.RANDOM;
            };
            crate(level, position, random, tier, gun, cache, trainingColdRoom && i == 0, supplies);
            if (cache) bossCache = position;
        }
    }

    private void crate(ServerLevel level, BlockPos at, Random random, int tier, Guard gun, boolean cache,
                       boolean coldCache, Supplies supplies) {
        if (!placedCrates.add(at)) throw new IllegalStateException("Duplicate Snowfield container at " + at);
        var block = cache ? SearchableCrates.TACTICAL_CRATE.get() : switch (supplies) {
            case FOOD -> SearchableCrates.FOOD_CRATE.get();
            case AMMO -> SearchableCrates.AMMO_CRATE.get();
            case MEDICINE -> SearchableCrates.LOOT_CRATE.get();
            case RANDOM -> switch (random.nextInt(10)) {
                case 0, 1 -> SearchableCrates.AMMO_CRATE.get();
                case 2 -> coldCache ? SearchableCrates.LOOT_BARREL.get() : SearchableCrates.FOOD_CRATE.get();
                default -> SearchableCrates.LOOT_BARREL.get();
            };
        };
        level.setBlock(at, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (!(level.getBlockEntity(at) instanceof LootCrate crate)) throw new IllegalStateException("Missing crate at " + at);
        if (block == SearchableCrates.FOOD_CRATE.get()) {
            var food = ArenaWorld.rollCrateLoot(level, RaidConfig.LATE_FOOD_CRATE_TABLE, at, random.nextLong());
            crate.setLoot(food.stream().limit(LootCrate.CAPACITY).toList(), null);
            return;
        }
        if (supplies == Supplies.AMMO) {
            crate.setLoot(List.of(gun.ammo(24)), null);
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
        } else if (random.nextInt(tier == 2 ? 42 : tier == 1 ? 85 : 140) == 0) {
            loot.add(gun.gun.create());
            loot.add(gun.ammo(gun == Guard.OBSERVER ? 6 : 12));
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

    private List<RaidEncounters.Encounter> encounters(ServerLevel level, BlockPos spawn, int squad) {
        var encounters = new ArrayList<RaidEncounters.Encounter>();
        var hall = layout.rooms.getFirst();
        var initial = world(hall, 8, 1, 4);
        var retreat = world(hall, 8, 1, 12);
        alarmLights = List.of(world(hall, 5, 5, 6), world(hall, 11, 5, 12));
        for (var alarm : alarmLights) level.setBlock(alarm, Blocks.SEA_LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        add(level, encounters, Guard.COMMANDER.profile(squad), Duty.SNOW_COMMANDER,
                List.of(initial), retreat, hall.bounds(), spawn);
        var post = layout.labPoint(521, 477);
        var checkpoint = new BlockPos(post.x(), FLOOR + 1, post.z());
        add(level, encounters, Guard.BREACHER.profile(squad), Duty.SNOW_BREACHER,
                List.of(checkpoint, checkpoint.west(3)), null, layout.labBounds, spawn);
        var lookout = layout.outposts.stream().filter(module -> module.model() == Model.EAST_PUMP).findFirst().orElseThrow();
        add(level, encounters, Guard.OBSERVER.profile(squad), Duty.SNOW_OBSERVER, posts(lookout), null,
                lookout.bounds().expand(6), spawn);

        for (int index = 0; index < layout.outposts.size(); index++) {
            var module = layout.outposts.get(index);
            if (module.equals(lookout)) continue;
            var route = posts(module);
            if (route.isEmpty()) continue;
            var type = switch (module.model()) {
                case FORESTRY, DORMITORY, FIELD_INFIRMARY -> Guard.FACILITY;
                case LAKE_RESCUE, SNOWPLOW, RADIO_RELAY -> Guard.PATROL;
                default -> index % 3 == 0 ? Guard.FACILITY : Guard.PATROL;
            };
            var duty = type == Guard.FACILITY ? Duty.SNOW_FACILITY : Duty.SNOW_PATROL;
            var loadout = type == Guard.FACILITY ? RaidConfig.Loadout.PISTOL_SENTRY
                    : switch (module.model()) {
                        case LAKE_PATROL, SOUTH_PATROL, NORTH_PATROL -> RaidConfig.Loadout.SMG_ROAD_PATROL;
                        default -> RaidConfig.Loadout.OUTDOOR_PATROL;
                    };
            var profile = type.profile(squad);
            add(level, encounters, profile.withWeapons(rules.loadout(loadout, profile)), duty,
                    route, null, module.bounds().expand(6), spawn);
            if (module.model() == Model.LAKE_RESCUE || module.model() == Model.SNOWPLOW
                    || module.model() == Model.FIELD_INFIRMARY) {
                var sentry = Guard.FACILITY.profile(squad);
                add(level, encounters, sentry.withWeapons(rules.loadout(RaidConfig.Loadout.PISTOL_SENTRY, sentry)),
                        Duty.SNOW_FACILITY, List.of(route.getLast()), null, module.bounds().expand(6), spawn);
            }
        }
        for (var module : layout.service) {
            add(level, encounters, Guard.INNER.profile(squad), Duty.SNOW_INNER,
                    posts(module), null, module.bounds().expand(6), spawn);
        }
        for (int index = 1; index < layout.rooms.size(); index++) {
            var module = layout.rooms.get(index);
            var route = posts(module);
            if (route.isEmpty()) continue;
            add(level, encounters, Guard.INNER.profile(squad), Duty.SNOW_INNER,
                    route, null, module.bounds().expand(3), spawn);
        }
        return List.copyOf(encounters);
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

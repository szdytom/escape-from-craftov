package dev.craftov;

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

    record Catalog(Map<Model, List<BlockPos>> crates) {
        static Catalog load(MinecraftServer server) throws IOException {
            var json = RaidConfig.read(server, "snow_layout");
            var sites = new EnumMap<Model, List<BlockPos>>(Model.class);
            for (var model : Model.values()) {
                var name = id(model);
                if (server.getStructureManager().get(Craftov.id("snow/" + name)).isEmpty()) {
                    throw new IOException("Missing Snowfield template " + name);
                }
                var positions = new ArrayList<BlockPos>();
                var points = json.getAsJsonObject(name).getAsJsonArray("crates");
                for (var element : points) {
                    var point = element.getAsJsonArray();
                    positions.add(new BlockPos(point.get(0).getAsInt(), point.get(1).getAsInt(), point.get(2).getAsInt()));
                }
                sites.put(model, List.copyOf(positions));
            }
            for (var guard : Guard.values()) {
                guard.gun.validate();
                guard.ammo.validate();
            }
            return new Catalog(Map.copyOf(sites));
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
        gates = List.of(checkpointGate(layout, 420), checkpointGate(layout, 579));
    }

    private static SnowGate checkpointGate(SnowLayout layout, int x) {
        var point = layout.labPoint(x, 500);
        return new SnowGate(point.x(), point.z());
    }

    ArenaWorld.Site assemble(ServerLevel level, RaidLayout.Layout raidLayout, int squad) {
        var random = new Random(layout.seed ^ 0xaf88e4e66f1e1df7L);
        var placement = RandomSource.create(layout.seed);
        var spawns = new ArrayList<BlockPos>();
        var exits = new ArrayList<ArenaWorld.Exit>();
        SnowArchitecture.mainHalls(level, layout);
        for (var gate : gates) gate.build(level);
        // The sliding panels guard the central lab, independently of the eight ring portals.
        place(level, layout.deployment, placement);
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 6; dz <= 7; dz++) spawns.add(world(layout.deployment, 8 + dx, 1, dz));
        }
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
        SnowArchitecture.completeRooms(level, layout);
        for (int index = 0; index < metros.size(); index++) {
            place(level, layout.stations.get(index).headhouse(), placement);
            for (var position : metros.get(index).build(level)) {
                crate(level, position, random, 0, Guard.FACILITY, false, false);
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
        var origin = world(module, 0, 0, 0);
        var id = Craftov.id("snow/" + id(module.model()));
        ArenaWorld.place(level, id, origin, ArenaWorld.rotation(module.front()), random);
    }

    private static String id(Model model) { return model.name().toLowerCase(Locale.ROOT); }

    private void stock(ServerLevel level, Module module, Random random, int tier, boolean trainingColdRoom) {
        var positions = catalog.crates.get(module.model());
        if (positions.size() < module.crates()) throw new IllegalStateException("Insufficient loot markers: " + module.model());
        var gun = switch (module.model()) {
            case CABIN, CLEAN, ARCHIVE, STATION, ENTRY -> Guard.FACILITY;
            case WEATHER, DEPOT, WORKSHOP -> Guard.PATROL;
            case PUMP, OBSERVATION -> Guard.OBSERVER;
            case GRID, POWER, ARMORY -> Guard.INNER;
            case COLD, CONTAINMENT -> Guard.BREACHER;
        };
        for (int i = 0; i < module.crates(); i++) {
            var local = positions.get(i);
            var position = world(module, local.getX(), local.getY(), local.getZ());
            boolean cache = module.model() == Model.CONTAINMENT && i == 0;
            crate(level, position, random, tier, gun, cache, trainingColdRoom && i == 0);
            if (cache) bossCache = position;
        }
    }

    private void crate(ServerLevel level, BlockPos at, Random random, int tier, Guard gun, boolean cache,
                       boolean coldCache) {
        if (!placedCrates.add(at)) throw new IllegalStateException("Duplicate Snowfield container at " + at);
        var block = cache ? SearchableCrates.TACTICAL_CRATE.get() : switch (random.nextInt(10)) {
            case 0, 1 -> SearchableCrates.AMMO_CRATE.get();
            case 2 -> coldCache ? SearchableCrates.LOOT_BARREL.get() : SearchableCrates.FOOD_CRATE.get();
            default -> SearchableCrates.LOOT_BARREL.get();
        };
        level.setBlock(at, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (!(level.getBlockEntity(at) instanceof LootCrate crate)) throw new IllegalStateException("Missing crate at " + at);
        if (block == SearchableCrates.FOOD_CRATE.get()) {
            var food = ArenaWorld.rollCrateLoot(level, RaidConfig.LATE_FOOD_CRATE_TABLE, at, random.nextLong());
            crate.setLoot(food.stream().limit(LootCrate.CAPACITY).toList(), null);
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

    private static ArenaWorld.Exit extraction(ServerLevel level, Module module, RandomSource random) {
        ArenaWorld.place(level, Craftov.id("snow/entry"), world(module, 0, 0, 0), ArenaWorld.rotation(module.front()), random);
        var let = world(module, 5, 2, 6);
        level.setBlock(let.below(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(let, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR), Block.UPDATE_ALL);
        var lamp = world(module, 4, 1, 6);
        level.setBlock(lamp, Blocks.REDSTONE_LAMP.defaultBlockState(), Block.UPDATE_CLIENTS);
        var rect = module.bounds();
        return new ArenaWorld.Exit(let, lamp, new AABB(rect.minX() + 2, FLOOR + 1, rect.minZ() + 3,
                rect.maxX() - 2, FLOOR + 5, rect.maxZ() - 3));
    }

    private List<RaidEncounters.Encounter> encounters(ServerLevel level, BlockPos spawn, int squad) {
        var encounters = new ArrayList<RaidEncounters.Encounter>();
        var hall = layout.rooms.getFirst();
        var initial = world(hall, 12, 1, 7);
        var retreat = world(hall, 12, 1, 17);
        alarmLights = List.of(world(hall, 10, 4, 6), world(hall, 14, 4, 16));
        for (var alarm : alarmLights) level.setBlock(alarm, Blocks.SEA_LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        add(level, encounters, Guard.COMMANDER.profile(squad), Duty.SNOW_COMMANDER,
                List.of(initial), retreat, hall.bounds(), spawn);
        var post = layout.labPoint(572, 501);
        var checkpoint = new BlockPos(post.x(), FLOOR + 1, post.z());
        add(level, encounters, Guard.BREACHER.profile(squad), Duty.SNOW_BREACHER,
                List.of(checkpoint, checkpoint.west(3)), null, layout.labBounds, spawn);
        var lookout = layout.outposts.get(7);
        add(level, encounters, Guard.OBSERVER.profile(squad), Duty.SNOW_OBSERVER, posts(lookout), null,
                lookout.bounds().expand(6), spawn);

        for (int index = 0; index < layout.outposts.size(); index++) {
            if (index == 7) continue;
            var module = layout.outposts.get(index);
            var type = index % 3 == 0 ? Guard.FACILITY : Guard.PATROL;
            var duty = type == Guard.FACILITY ? Duty.SNOW_FACILITY : Duty.SNOW_PATROL;
            var loadout = type == Guard.FACILITY ? RaidConfig.Loadout.PISTOL_SENTRY
                    : module.model() == Model.CABIN ? RaidConfig.Loadout.SMG_ROAD_PATROL : RaidConfig.Loadout.OUTDOOR_PATROL;
            var profile = type.profile(squad);
            add(level, encounters, profile.withWeapons(rules.loadout(loadout, profile)), duty,
                    posts(module), null, module.bounds().expand(6), spawn);
        }
        for (var module : layout.service) {
            add(level, encounters, Guard.INNER.profile(squad), Duty.SNOW_INNER,
                    posts(module), null, module.bounds().expand(6), spawn);
        }
        for (int index = 1; index < layout.rooms.size(); index++) {
            var module = layout.rooms.get(index);
            add(level, encounters, Guard.INNER.profile(squad), Duty.SNOW_INNER,
                    posts(module), null, module.bounds().expand(3), spawn);
        }
        return List.copyOf(encounters);
    }

    private static List<BlockPos> posts(Module module) {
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
}

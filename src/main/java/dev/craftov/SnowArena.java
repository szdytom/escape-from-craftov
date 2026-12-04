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
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;

import static dev.craftov.SnowLayout.*;
import static dev.craftov.RaidEncounters.Duty;

final class SnowArena {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState PANEL = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState BASE = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState FRAME = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState SLAB = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState LIGHT = Blocks.SEA_LANTERN.defaultBlockState();
    private static final BlockState SNOW = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 2);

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
    private final List<SnowMetro> metros;
    private final List<SnowGate> gates = List.of(new SnowGate(INNER.minX(), 500), new SnowGate(INNER.maxX() - 1, 500));
    private final HashSet<BlockPos> placedCrates = new HashSet<>();
    private BlockPos bossCache;
    private List<BlockPos> alarmLights = List.of();
    private boolean bossDefeated;

    SnowArena(SnowLayout layout, Catalog catalog) {
        this.layout = layout;
        this.catalog = catalog;
        metros = layout.stations.stream().map(SnowMetro::new).toList();
    }

    ArenaWorld.Site assemble(ServerLevel level, RaidLayout.Layout raidLayout, int squad) {
        var random = new Random(layout.seed ^ 0xaf88e4e66f1e1df7L);
        var placement = RandomSource.create(layout.seed);
        var spawns = new ArrayList<BlockPos>();
        var exits = new ArrayList<ArenaWorld.Exit>();
        yardWalls(level, OUTER, 7, true);
        yardWalls(level, INNER, 9, false);
        for (var gate : gates) gate.build(level);
        hall(level, 420, 495, 579, 505, FLOOR, true);
        hall(level, 429, 495, 570, 505, FLOOR + 8, true);
        for (var link : layout.links) {
            int x = link.first().x();
            hall(level, x - 3, Math.min(link.first().z(), link.second().z()),
                    x + 3, Math.max(link.first().z(), link.second().z()), link.floor(), false);
            int spine = link.first().z() < 500 ? 495 : 505;
            fill(level, x - 2, link.floor() + 1, spine, x + 2, link.floor() + 4, spine, AIR);
        }
        stairs(level, 426, 502, Direction.EAST);
        stairs(level, 573, 502, Direction.WEST);
        place(level, SnowLayout.entry(START), placement);
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 6; dz <= 7; dz++) spawns.add(world(SnowLayout.entry(START), 8 + dx, 1, dz));
        }
        for (var point : EXITS) exits.add(extraction(level, point, placement));

        for (var module : layout.outposts) {
            place(level, module, placement);
            stock(level, module, random, 0, false);
        }
        for (var module : layout.service) {
            place(level, module, placement);
            stock(level, module, random, 1, false);
        }
        var coldRoom = layout.rooms.stream().filter(module -> module.model() == Model.COLD).findFirst().orElseThrow();
        for (var module : layout.rooms) {
            place(level, module, placement);
            stock(level, module, random, 2, module.equals(coldRoom));
        }
        for (var link : layout.sideLinks) {
            int low = link.first().x();
            int high = link.second().x();
            int y = link.floor();
            int z = link.first().z();
            hall(level, low, z - 2, high, z + 2, y, true);
            fill(level, low, y + 1, z - 1, high, y + 3, z + 1, AIR);
        }
        for (var module : layout.rooms) roof(level, module);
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
        return new ArenaWorld.Site(List.copyOf(spawns), List.copyOf(exits), raidLayout, encounters, null, java.util.Set.of());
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

    private static ArenaWorld.Exit extraction(ServerLevel level, RaidLayout.Point point, RandomSource random) {
        var module = SnowLayout.entry(point);
        ArenaWorld.place(level, Craftov.id("snow/entry"), world(module, 0, 0, 0), ArenaWorld.rotation(module.front()), random);
        var let = world(module, 5, 2, 6);
        level.setBlock(let.below(), FRAME, Block.UPDATE_CLIENTS);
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
        for (var alarm : alarmLights) level.setBlock(alarm, LIGHT, Block.UPDATE_CLIENTS);
        add(level, encounters, Guard.COMMANDER, Duty.SNOW_COMMANDER, List.of(initial), retreat, hall.bounds(), spawn, squad);
        var checkpoint = new BlockPos(INNER.maxX() - 8, FLOOR + 1, 502);
        add(level, encounters, Guard.BREACHER, Duty.SNOW_BREACHER, List.of(checkpoint, checkpoint.west(3)),
                null, INNER, spawn, squad);
        var lookout = layout.outposts.get(5);
        add(level, encounters, Guard.OBSERVER, Duty.SNOW_OBSERVER, posts(lookout), null,
                lookout.bounds().expand(6), spawn, squad);

        for (int index = 0; index < layout.outposts.size(); index++) {
            if (index == 5) continue;
            var module = layout.outposts.get(index);
            var type = index % 3 == 0 ? Guard.FACILITY : Guard.PATROL;
            var duty = type == Guard.FACILITY ? Duty.SNOW_FACILITY : Duty.SNOW_PATROL;
            add(level, encounters, type, duty, posts(module), null, module.bounds().expand(6), spawn, squad);
        }
        for (int index = 1; index < layout.rooms.size(); index++) {
            var module = layout.rooms.get(index);
            add(level, encounters, Guard.INNER, Duty.SNOW_INNER, posts(module), null, module.bounds().expand(3), spawn, squad);
        }
        return List.copyOf(encounters);
    }

    private static List<BlockPos> posts(Module module) {
        int center = module.model().size.width() / 2;
        return List.of(world(module, center, 1, 5), world(module, center, 1, 8),
                world(module, center, 1, 2));
    }

    private static void add(ServerLevel level, List<RaidEncounters.Encounter> encounters, Guard guard, Duty duty,
                            List<BlockPos> route, BlockPos target, RaidLayout.Rect area, BlockPos spawn, int squad) {
        var walkable = route.stream().filter(pos -> RaidEncounters.isWalkable(level, pos)).toList();
        if (walkable.isEmpty() || target != null && !RaidEncounters.isWalkable(level, target)) {
            throw new IllegalStateException("Invalid Snowfield patrol for " + duty + " at " + route);
        }
        encounters.add(new RaidEncounters.Encounter(guard.profile(squad), YardGunner.Faction.SECURITY, walkable.getFirst(),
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

    private static void yardWalls(ServerLevel level, RaidLayout.Rect rect, int height, boolean outer) {
        for (int x = rect.minX(); x < rect.maxX(); x++) {
            for (int z : new int[]{rect.minZ(), rect.maxZ() - 1}) {
                var out = z == rect.minZ() ? Direction.NORTH : Direction.SOUTH;
                wallColumn(level, x, z, x - rect.minX(), out, height, outer);
            }
        }
        for (int z = rect.minZ() + 1; z < rect.maxZ() - 1; z++) {
            for (int x : new int[]{rect.minX(), rect.maxX() - 1}) {
                var out = x == rect.minX() ? Direction.WEST : Direction.EAST;
                if (Math.abs(z - 500) <= (outer ? 3 : 7)) {
                    int doorTop = FLOOR + (outer ? 5 : 3);
                    fill(level, x, doorTop + 1, z, x, FLOOR + height, z, FRAME);
                    put(level, x, FLOOR + height + 1, z, SNOW);
                    for (int i = 1; i <= 2; i++) put(level, x + out.getStepX() * i, doorTop + 1, z, SLAB);
                } else if (!outer && z >= 527 && z <= 529) {
                    fill(level, x, FLOOR + 4, z, x, FLOOR + height, z, FRAME);
                    put(level, x, FLOOR + 4, z, LIGHT);
                } else {
                    wallColumn(level, x, z, z - rect.minZ(), out, height, outer);
                }
            }
        }
    }

    private static void wallColumn(ServerLevel level, int x, int z, int offset, Direction out, int height, boolean outer) {
        boolean stonePier = offset % 14 < 2;
        boolean window = !outer && offset % 14 >= 5 && offset % 14 < 10;
        for (int y = 1; y <= height; y++) {
            if (window && y >= 4 && y <= 6) {
                put(level, x - out.getStepX(), FLOOR + y, z - out.getStepZ(),
                        Blocks.CYAN_STAINED_GLASS.defaultBlockState());
            } else {
                put(level, x, FLOOR + y, z, stonePier ? FRAME : y < 3 ? BASE : PANEL);
            }
            if (stonePier && y <= height - 1) {
                put(level, x + out.getStepX(), FLOOR + y, z + out.getStepZ(), FRAME);
                if (y <= height - 2) put(level, x + 2 * out.getStepX(), FLOOR + y, z + 2 * out.getStepZ(), FRAME);
            }
        }
        put(level, x, FLOOR + height + 1, z, stonePier ? LIGHT : SNOW);
        if (stonePier) put(level, x + out.getStepX(), FLOOR + 3, z + out.getStepZ(), LIGHT);
    }

    private static void hall(ServerLevel level, int minX, int minZ, int maxX, int maxZ, int floor, boolean eastWest) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int along = eastWest ? x : z;
                boolean wall = eastWest ? z == minZ || z == maxZ : x == minX || x == maxX;
                put(level, x, floor, z, along % 6 == 0 && !wall ? LIGHT : SLAB);
                put(level, x, floor + 7, z, wall ? FRAME : PANEL);
                // The second floor starts at +8, so snow only caps the top floor.
                if (floor > FLOOR) put(level, x, floor + 8, z, SNOW);
                if (wall) {
                    for (int y = 1; y <= 6; y++) {
                        put(level, x, floor + y, z, along % 13 == 0 ? FRAME
                                : y == 3 ? Blocks.BLUE_TERRACOTTA.defaultBlockState() : PANEL);
                    }
                } else if (along % 8 == 0) {
                    put(level, x, floor + 6, z, LIGHT);
                }
            }
        }
    }

    private static void roof(ServerLevel level, Module module) {
        int y = module.floor() + 8;
        var bounds = module.bounds();
        for (int x = bounds.minX(); x < bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z < bounds.maxZ(); z++) {
                var point = new BlockPos(x, y, z);
                if (!level.isEmptyBlock(point) || !level.isEmptyBlock(point.above())) continue;
                int margin = Math.min(Math.min(x - bounds.minX(), bounds.maxX() - 1 - x),
                        Math.min(z - bounds.minZ(), bounds.maxZ() - 1 - z));
                if (margin >= 3) {
                    put(level, x, y, z, Blocks.SNOW_BLOCK.defaultBlockState());
                    put(level, x, y + 1, z, SNOW);
                } else if (margin == 0) {
                    put(level, x, y, z, Blocks.POLISHED_ANDESITE_SLAB.defaultBlockState());
                } else {
                    put(level, x, y, z, SNOW);
                }
            }
        }
    }

    private static void stairs(ServerLevel level, int x, int z, Direction direction) {
        var step = Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, direction);
        for (int i = 0; i < 8; i++) {
            for (int width = 0; width < 2; width++) {
                int xx = x + i * direction.getStepX();
                put(level, xx, FLOOR + i - 1, z + width, BASE);
                put(level, xx, FLOOR + i, z + width, step);
                fill(level, xx, FLOOR + i + 1, z + width, xx, FLOOR + i + 4, z + width, AIR);
            }
        }
        put(level, x + 8 * direction.getStepX(), FLOOR + 8, z, LIGHT);
        put(level, x + 8 * direction.getStepX(), FLOOR + 8, z + 1, SLAB);
    }

    private static void fill(ServerLevel level, int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                for (int y = y1; y <= y2; y++) put(level, x, y, z, state);
            }
        }
    }

    private static void put(ServerLevel level, int x, int y, int z, BlockState block) {
        level.setBlock(new BlockPos(x, y, z), block, Block.UPDATE_CLIENTS);
    }
}

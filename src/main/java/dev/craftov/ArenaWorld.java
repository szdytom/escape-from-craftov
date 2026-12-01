package dev.craftov;

import com.tacz.guns.api.TimelessAPI;
import dev.searchablecrates.LootCrate;
import dev.searchablecrates.SearchableCrates;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class ArenaWorld {
    static final int Y = 80;
    static final int HEIGHT = 10;
    static final int EDGE = RaidLayout.EDGE;
    static final int LAST_CHUNK = (EDGE - 1) >> 4;
    record Exit(BlockPos lever, BlockPos lamp, AABB zone) {}
    record Site(BlockPos spawn, AABB highZone, List<Exit> exits) {}

    static void place(ServerLevel level, net.minecraft.resources.ResourceLocation structure,
                      BlockPos anchor, Rotation rotation, RandomSource random) {
        var placement = new StructurePlaceSettings().setRotation(rotation)
                .setRandom(random).setIgnoreEntities(true);
        var template = level.getServer().getStructureManager().get(structure).orElseThrow();
        if (!template.placeInWorld(level, anchor, anchor, placement, random, Block.UPDATE_CLIENTS)) {
            throw new IllegalStateException("Could not place " + structure + " at " + anchor);
        }
    }

    static void forceChunks(ServerLevel level, boolean forced) {
        for (int x = 0; x <= LAST_CHUNK; x++) {
            for (int z = 0; z <= LAST_CHUNK; z++) {
                level.setChunkForced(x, z, forced);
            }
        }
    }

    static void clear(ServerLevel level) {
        var entities = new ArrayList<Entity>();
        for (Entity entity : level.getAllEntities()) {
            if (!(entity instanceof Player)) entities.add(entity);
        }
        entities.forEach(Entity::discard);
        for (int chunkX = 0; chunkX <= LAST_CHUNK; chunkX++) {
            for (int chunkZ = 0; chunkZ <= LAST_CHUNK; chunkZ++) {
                level.getChunk(chunkX, chunkZ);
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(0, Y, 0, EDGE - 1, Y + HEIGHT - 1, EDGE - 1)) {
            if (!level.isEmptyBlock(pos)) {
                // Clear container contents before the onRemove hook can drop them.
                if (level.getBlockEntity(pos) instanceof Container container) container.clearContent();
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    static Site build(ServerLevel level, RaidConfig config, long seed, int squadSize,
                      Map<UUID, RaidConfig.Enemy> enemies) {
        var random = new Random(seed);
        var placementRandom = RandomSource.create(seed);
        var footprints = new EnumMap<RaidLayout.Role, List<RaidLayout.Footprint>>(RaidLayout.Role.class);
        config.modules().forEach((role, modules) -> footprints.put(role,
                modules.stream().map(RaidConfig.Module::footprint).toList()));
        RaidLayout.Layout layout = RaidLayout.generate(seed, footprints);
        terrain(level, layout, random);
        var exits = new ArrayList<Exit>();
        var posts = new ArrayList<RaidEncounters.Post>();

        for (var building : layout.buildings()) {
            var role = building.role();
            var module = config.modules().get(role).get(building.variant());
            Rotation rotation = switch (building.front()) {
                case NORTH -> Rotation.NONE;
                case EAST -> Rotation.CLOCKWISE_90;
                case SOUTH -> Rotation.CLOCKWISE_180;
                case WEST -> Rotation.COUNTERCLOCKWISE_90;
            };
            place(level, module.structure(), at(building, 0, 0, 0), rotation, placementRandom);
            verifyDoor(level, building, 0);
            if (role == RaidLayout.Role.HIGH) verifyDoor(level, building, building.size().depth() - 1);

            for (int i = 0; i < module.loot().size(); i++) {
                boolean prize = role == RaidLayout.Role.HIGH && i == 0;
                var lootRole = role == RaidLayout.Role.HIGH && !prize ? RaidLayout.Role.BONDED : role;
                fill(level, config.rules(), lootRole, prize, at(building, module.loot().get(i)), random);
            }
            int center = building.size().width() / 2;
            if (role == RaidLayout.Role.EXIT) {
                var lever = at(building, center, 2, 6);
                var lamp = at(building, center - 1, 1, 6);
                if (!level.getBlockState(lever).is(Blocks.LEVER)
                        || !level.getBlockState(lamp).is(Blocks.REDSTONE_LAMP)) {
                    throw new IllegalStateException("Incomplete extraction controls at " + lever);
                }
                exits.add(new Exit(lever, lamp, area(building.bounds(), 1)));
            } else if (!module.posts().isEmpty()) {
                var positions = module.posts().stream().map(offset -> at(building, offset)).toList();
                var route = new ArrayList<>(positions);
                route.add(at(building, center, 1, 0));
                var door = building.door().step(building.front(), 4);
                route.add(new BlockPos(door.x(), Y + 1, door.z()));
                if (role == RaidLayout.Role.HIGH) {
                    route.add(at(building, center, 1, building.size().depth() - 1));
                }
                posts.add(new RaidEncounters.Post(building, positions, List.copyOf(route)));
            }
        }

        var start = at(layout.start(), layout.start().size().width() / 2, 1, 5);
        RaidEncounters.populate(level, config.rules(), layout, posts, start, exits, squadSize, random, enemies);
        return new Site(start, area(layout.high().bounds(), 2), List.copyOf(exits));
    }

    private static void verifyDoor(ServerLevel level, RaidLayout.Building building, int depth) {
        int center = building.size().width() / 2;
        for (int x = center - 1; x <= center + 1; x++) {
            BlockPos door = at(building, x, 1, depth);
            if (!level.isEmptyBlock(door) || !level.isEmptyBlock(door.above()) || level.isEmptyBlock(door.below())) {
                throw new IllegalStateException("Blocked building entrance at " + door);
            }
        }
    }

    private static BlockPos at(RaidLayout.Building building, BlockPos local) {
        return at(building, local.getX(), local.getY(), local.getZ());
    }

    private static BlockPos at(RaidLayout.Building building, int x, int y, int z) {
        var point = building.at(x, z);
        return new BlockPos(point.x(), Y + y, point.z());
    }

    private static void terrain(ServerLevel level, RaidLayout.Layout layout, Random random) {
        var position = new BlockPos.MutableBlockPos();
        var lots = layout.buildings().stream().map(RaidLayout.Building::bounds).toList();
        double offset = random.nextDouble() * 32;
        for (int x = 0; x < EDGE; x++) {
            for (int z = 0; z < EDGE; z++) {
                if (!layout.onLand(x, z)) continue;
                boolean edge = !layout.onLand(x - 1, z) || !layout.onLand(x + 1, z)
                        || !layout.onLand(x, z - 1) || !layout.onLand(x, z + 1);
                if (edge) {
                    boolean pillar = (x + z) % 8 == 0;
                    ground(level, position, x, z, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                    for (int y = 1; y <= (pillar ? 4 : 3); y++) {
                        Block wall = pillar && y == 4 ? Blocks.SEA_LANTERN
                                : y == 3 ? Blocks.SMOOTH_STONE : Blocks.DEEPSLATE_BRICKS;
                        level.setBlock(position.set(x, Y + y, z), wall.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                    continue;
                }
                double patch = Math.sin((x + offset) / 6) + Math.cos((z - offset) / 8)
                        + Math.sin((x + z) / 8.0) * 0.5 + random.nextDouble() * 0.4;
                Block surface = switch (RaidLayout.district(x)) {
                    case SERVICE -> patch > 0.8 ? Blocks.MOSS_BLOCK : patch < -1.05 ? Blocks.COBBLESTONE : Blocks.COARSE_DIRT;
                    case FREIGHT -> patch > 0.55 ? Blocks.TUFF : patch < -0.95 ? Blocks.COBBLESTONE : Blocks.ANDESITE;
                    default -> patch > 0.55 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE;
                };
                ground(level, position, x, z, surface.defaultBlockState());
            }
        }
        // Draw avenues last so lane markings continue across junctions.
        var roads = layout.roads().stream().sorted(java.util.Comparator.comparingInt(r -> -r.kind().ordinal())).toList();
        for (var road : roads) {
            var strip = road.ground();
            boolean eastWest = road.start().z() == road.end().z();
            for (int x = strip.minX(); x < strip.maxX(); x++) {
                for (int z = strip.minZ(); z < strip.maxZ(); z++) {
                    int lane = eastWest ? Math.abs(z - road.start().z()) : Math.abs(x - road.start().x());
                    Block paving = switch (road.kind()) {
                        case DRIVE -> Blocks.ANDESITE;
                        case LANE -> lane == 0 ? Blocks.STONE_BRICKS : Blocks.SMOOTH_STONE;
                        case AVENUE -> {
                            if (lane == 2) yield switch (RaidLayout.district(x)) {
                                case SERVICE -> Blocks.CYAN_CONCRETE;
                                case FREIGHT -> Blocks.ORANGE_CONCRETE;
                                default -> Blocks.RED_CONCRETE;
                            };
                            int along = eastWest ? x : z;
                            yield lane == 0 && (along % 8 < 2) ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.GRAY_CONCRETE;
                        }
                    };
                    ground(level, position, x, z, paving.defaultBlockState());
                }
            }
        }
        for (int i = 0; i < 55; i++) {
            int x = 7 + random.nextInt(EDGE - 14);
            int z = 7 + random.nextInt(EDGE - 14);
            var clearing = new RaidLayout.Rect(x - 1, z - 1, x + 3, z + 3);
            if (!layout.onLand(x - 1, z - 1) || !layout.onLand(x + 2, z + 2)
                    || lots.stream().anyMatch(lot -> clearing.overlaps(lot.expand(1)))
                    || roads.stream().anyMatch(road -> clearing.overlaps(road.ground()))) continue;
            Block material = switch (RaidLayout.district(x)) {
                case SERVICE -> Blocks.AZALEA_LEAVES;
                case FREIGHT -> Blocks.STRIPPED_SPRUCE_WOOD;
                default -> Blocks.POLISHED_DEEPSLATE;
            };
            BlockState state = material == Blocks.AZALEA_LEAVES ? material.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true) : material.defaultBlockState();
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) {
                    int height = 1 + random.nextInt(2);
                    for (int dy = 1; dy <= height; dy++) {
                        level.setBlock(position.set(x + dx, Y + dy, z + dz), state, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private static void ground(ServerLevel level, BlockPos.MutableBlockPos position, int x, int z, BlockState state) {
        level.setBlock(position.set(x, Y, z), state, Block.UPDATE_CLIENTS);
    }

    private static void fill(ServerLevel level, RaidConfig.Rules rules, RaidLayout.Role role,
                             boolean prize, BlockPos pos, Random random) {
        // Older standalone world packs used a barrel at the same catalog position.
        if (level.getBlockState(pos).is(Blocks.BARREL)) {
            level.setBlock(pos, SearchableCrates.LOOT_CRATE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        if (!(level.getBlockEntity(pos) instanceof LootCrate crate)) {
            throw new IllegalStateException("No loot container at " + pos);
        }
        var specification = rules.loot().get(role);
        var loot = level.getServer().reloadableRegistries().getLootTable(specification.table());
        var context = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .create(LootContextParamSets.CHEST);
        var contents = new ArrayList<ItemStack>();
        if (prize) {
            rules.addLoot(contents, new RaidConfig.Stack(RaidConfig.Kind.ITEM, rules.cargo(), 1).create());
        }
        var items = specification.bonus();
        long lootSeed = random.nextLong();
        if (random.nextInt(100) < specification.bonusChance()) {
            var reward = items.get(random.nextInt(items.size()));
            rules.addLoot(contents, reward.create());
            if (prize && reward.kind() == RaidConfig.Kind.GUN) {
                var ammo = TimelessAPI.getCommonGunIndex(reward.id()).orElseThrow().getGunData().getAmmoId();
                rules.addLoot(contents, new RaidConfig.Stack(RaidConfig.Kind.AMMO, ammo, 24).create());
            }
        }
        loot.getRandomItems(context, lootSeed).forEach(stack -> rules.addLoot(contents, stack));
        var slots = contents.subList(0, Math.min(contents.size(), LootCrate.CAPACITY));
        Collections.shuffle(slots, random);
        crate.setLoot(slots, prize ? Component.translatable("container.craftov.armory_cache") : null);
    }

    static void lamp(ServerLevel level, Exit exit, boolean lit) {
        var state = level.getBlockState(exit.lamp);
        if (state.is(Blocks.REDSTONE_LAMP)) {
            level.setBlock(exit.lamp, state.setValue(RedstoneLampBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    static boolean inside(Vec3 pos) {
        return pos.x >= 0 && pos.x < EDGE && pos.z >= 0 && pos.z < EDGE && pos.y >= Y && pos.y < Y + 28;
    }

    static boolean protectedByExit(BlockPos pos, Collection<Exit> exits) {
        Vec3 center = Vec3.atCenterOf(pos);
        return exits.stream().anyMatch(exit -> exit.zone.inflate(1).contains(center));
    }

    private static AABB area(RaidLayout.Rect bounds, int inset) {
        return new AABB(bounds.minX() + inset, Y + 1, bounds.minZ() + inset,
                bounds.maxX() - inset, Y + 5, bounds.maxZ() - inset);
    }
}

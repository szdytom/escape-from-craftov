package dev.craftov;

import com.tacz.guns.api.TimelessAPI;
import dev.searchablecrates.LootCrate;
import dev.searchablecrates.SearchableCrates;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class ArenaWorld {
    private static final int MAX_FOOD_CRATE_ROLLS = 7;
    static final int EDGE = RaidLayout.EDGE;
    record Exit(BlockPos lever, BlockPos lamp, AABB zone) {}
    record Site(List<BlockPos> spawns, List<Exit> exits, RaidLayout.Layout layout,
                List<RaidEncounters.Encounter> encounters, BlockPos wardenCache, Set<BlockPos> traps,
                List<BlockPos> priorityPots) {
        BlockPos spawn() { return spawns.getFirst(); }
    }

    static void place(ServerLevel level, ResourceLocation structure,
                      BlockPos anchor, Rotation rotation, RandomSource random) {
        var placement = new StructurePlaceSettings().setRotation(rotation)
                .setRandom(random).setIgnoreEntities(true);
        place(level, structure, anchor, placement, random);
    }

    static StructureTemplate place(ServerLevel level, ResourceLocation structure,
                                   BlockPos anchor, StructurePlaceSettings placement, RandomSource random) {
        return place(level, structure, anchor, placement, random, Block.UPDATE_CLIENTS);
    }

    static StructureTemplate place(ServerLevel level, ResourceLocation structure, BlockPos anchor,
                                   StructurePlaceSettings placement, RandomSource random, int flags) {
        var template = level.getServer().getStructureManager().get(structure).orElseThrow();
        if (RaidDestination.isArena(level.dimension())) {
            placement = placement.copy().addProcessor(DecorativeSigns.PROCESSOR);
        }
        if (!template.placeInWorld(level, anchor, anchor, placement, random, flags)) {
            throw new IllegalStateException("Could not place " + structure + " at " + anchor);
        }
        return template;
    }

    static List<BlockPos> placeDevelopment(ServerLevel level, String name, BlockPos origin, RaidLayout.Facing front) {
        var placement = new StructurePlaceSettings().setRotation(rotation(front)).setIgnoreEntities(true);
        var template = place(level, Craftov.id("development/" + name), origin, placement, RandomSource.create(origin.asLong()));
        return template.filterBlocks(origin, placement, SearchableCrates.LOOT_BARREL.get()).stream()
                .map(StructureTemplate.StructureBlockInfo::pos).toList();
    }

    static Rotation rotation(RaidLayout.Facing front) {
        return switch (front) {
            case NORTH -> Rotation.NONE;
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
        };
    }

    static void discardEntities(ServerLevel level) {
        var entities = new ArrayList<Entity>();
        for (Entity entity : level.getAllEntities()) {
            if (!(entity instanceof Player)) entities.add(entity);
        }
        entities.forEach(Entity::discard);
    }

    static Map<RaidLayout.Role, List<RaidLayout.Footprint>> footprints(RaidConfig.District district) {
        var footprints = new EnumMap<RaidLayout.Role, List<RaidLayout.Footprint>>(RaidLayout.Role.class);
        district.modules().forEach((role, modules) -> footprints.put(role,
                modules.stream().map(RaidConfig.Module::footprint).toList()));
        return footprints;
    }

    enum ArmoryPrize {
        NONE, GUNSMITH, KEY;

        static ArmoryPrize forTeam(TeamData team) {
            if (team.cinderUnlocked || !Operations.complete(team, Operations.BONDED)) return NONE;
            return team.gunsmithInstalled ? KEY : GUNSMITH;
        }
    }

    static Site placeSites(ServerLevel level, RaidConfig config, RaidDestination destination,
                           RaidLayout.Layout layout, long seed, int squadSize, ArmoryPrize armoryPrize,
                           List<RaidConfig.Stack> starterKit, ManufacturingLoot manufacturing,
                           Set<String> pendingObjectives) {
        var random = new Random(seed);
        var district = config.district(destination);
        var placementRandom = RandomSource.create(seed);
        var exits = new ArrayList<Exit>();
        var posts = new ArrayList<RaidEncounters.Post>();
        var archives = new ArrayList<RaidArchives.Candidate>();
        var crates = new ArrayList<BlockPos>();
        BlockPos wardenCache = null;

        for (var building : layout.buildings()) {
            var role = building.role();
            var module = district.modules().get(role).get(building.variant());
            place(level, module.structure(), at(building, 0, 0, 0), rotation(building.front()), placementRandom);
            verifyDoor(level, building, 0);
            if (role == RaidLayout.Role.HIGH) verifyDoor(level, building, building.size().depth() - 1);
            for (var offset : config.archives().getOrDefault(module.structure(), List.of())) {
                archives.add(new RaidArchives.Candidate(at(building, offset), role, rotation(building.front())));
            }

            for (int i = 0; i < module.loot().size(); i++) {
                boolean prize = role == RaidLayout.Role.HIGH && i == 0;
                var lootRole = role == RaidLayout.Role.HIGH && !prize ? RaidLayout.Role.BONDED : role;
                var source = i == 0 ? ManufacturingLoot.building(destination, role, module) : null;
                var pos = at(building, module.loot().get(i));
                boolean wardenSupplies = destination == RaidDestination.CINDER && role == RaidLayout.Role.HIGH && i == 1;
                var guaranteed = new ArrayList<ItemStack>();
                if (role == RaidLayout.Role.START && i == 0) {
                    starterKit.stream().map(RaidConfig.Stack::create).forEach(guaranteed::add);
                }
                if (source == Manufacturing.Source.ASH_KILNS || wardenSupplies) {
                    guaranteed.add(new ItemStack(Craftov.HEAT_LOAD_PLATE.get()));
                    guaranteed.add(new ItemStack(Items.COOKED_PORKCHOP, wardenSupplies ? 1 : 2));
                    guaranteed.add(new ItemStack(Items.CHORUS_FRUIT, wardenSupplies ? 1 : 2));
                }
                if (wardenSupplies && pendingObjectives.contains(Operations.CINDER_SUPPLY_ORDER)) {
                    guaranteed.add(FieldOperations.document(Operations.CINDER_SUPPLY_ORDER, seed));
                }
                fill(level, config.rules(), district.loot().get(lootRole), prize, destination, armoryPrize, guaranteed,
                        pos, random, manufacturing, source, lootRole, squadSize);
                crates.add(pos);
                if (wardenSupplies) wardenCache = pos;
            }
            int center = building.size().width() / 2;
            if (role == RaidLayout.Role.EXIT) {
                var lever = at(building, module.controlX(), module.controlFloor() + 2, module.controlDepth());
                var lamp = at(building, module.controlX() - 1, module.controlFloor() + 1, module.controlDepth());
                if (!level.getBlockState(lever).is(Blocks.LEVER)
                        || !level.getBlockState(lamp).is(Blocks.REDSTONE_LAMP)) {
                    throw new IllegalStateException("Incomplete extraction controls at " + lever);
                }
                exits.add(new Exit(lever, lamp, area(building, 1)));
            } else if (!module.posts().isEmpty()) {
                var positions = module.posts().stream().map(offset -> at(building, offset)).toList();
                var route = new ArrayList<>(positions);
                route.add(at(building, center, 1, 0));
                var door = building.door().step(building.front(), 4);
                route.add(new BlockPos(door.x(), layout.terrain().walkingFloor(door.x(), door.z()) + 1, door.z()));
                if (role == RaidLayout.Role.HIGH) {
                    route.add(at(building, center, 1, building.size().depth() - 1));
                }
                posts.add(new RaidEncounters.Post(building, positions, List.copyOf(route)));
            }
        }

        var parcelPosts = new HashMap<RaidDevelopments.Parcel, List<BlockPos>>();
        for (var parcel : layout.parcels()) {
            var structures = ArenaDevelopments.place(level, parcel, seed);
            crates.addAll(structures.loot());
            for (int i = 0; i < structures.loot().size(); i++) {
                fill(level, config.rules(), district.loot().get(parcel.district()), false, destination, ArmoryPrize.NONE,
                        List.of(), structures.loot().get(i), random, manufacturing,
                        i == 0 ? ManufacturingLoot.parcel(layout, parcel) : null, parcel.district(), squadSize);
            }
            parcelPosts.put(parcel, structures.posts());
        }
        var priorityPots = new ArrayList<BlockPos>();
        var furnishingsRandom = new Random(seed ^ 0x444cbd2ed09ab21eL);
        for (var fortress : CinderBridge.in(layout)) {
            fortress.verifyWalkways(level, layout);
            var furnishings = fortress.furnish(level, layout, furnishingsRandom);
            priorityPots.addAll(furnishings.pots());
            for (var pos : furnishings.archives()) {
                var facing = pos.getZ() < fortress.crossing().west().z() ? Rotation.CLOCKWISE_180 : Rotation.NONE;
                archives.add(new RaidArchives.Candidate(pos, RaidLayout.district(pos.getX()), facing));
            }
            var point = fortress.cache();
            var bridgeCrates = new ArrayList<>(furnishings.crates());
            bridgeCrates.addFirst(deckPosition(layout, point.x(), point.z()));
            for (var cache : bridgeCrates) {
                if (!level.isEmptyBlock(cache)) throw new IllegalStateException("Blocked bridge cache at " + cache);
                level.setBlock(cache, SearchableCrates.LOOT_CRATE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                var role = RaidLayout.district(cache.getX());
                fill(level, config.rules(), district.loot().get(role), false, destination, ArmoryPrize.NONE, List.of(), cache,
                        furnishingsRandom, manufacturing, null, role, squadSize);
            }
            crates.addAll(bridgeCrates);
        }
        var start = layout.start();
        int center = start.size().width() / 2;
        int spawnY = district.modules().get(start.role()).get(start.variant()).deploymentFloor() + 1;
        var spawns = List.of(at(start, center, spawnY, 6), at(start, center + 1, spawnY, 6),
                at(start, center, spawnY, 7), at(start, center + 1, spawnY, 7),
                at(start, center, spawnY, 8), at(start, center + 1, spawnY, 8));
        for (var spawn : spawns) {
            if (!level.isEmptyBlock(spawn) || !level.isEmptyBlock(spawn.above()) || level.isEmptyBlock(spawn.below())) {
                throw new IllegalStateException("Obstructed deployment position at " + spawn);
            }
        }
        var camp = layout.traderCamp();
        if (camp != null) {
            var role = RaidLayout.Role.SERVICE;
            for (var barrel : camp.place(level)) {
                fill(level, config.rules(), district.loot().get(role), false, destination, ArmoryPrize.NONE, List.of(), barrel,
                        random, manufacturing, null, role, squadSize);
            }
        }
        crates.addAll(RaidArchives.place(level, destination, archives, seed, manufacturing.archiveRecipes()));
        RaidMusic.stock(level, destination, layout, seed, crates);
        var encounters = RaidEncounters.plan(level, config, destination, layout, posts, parcelPosts,
                spawns.getFirst(), exits, squadSize, random);
        var traps = RaidTraps.place(level, layout, seed, encounters);
        return new Site(spawns, List.copyOf(exits), layout, encounters, wardenCache, traps, List.copyOf(priorityPots));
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

    static BlockPos deckPosition(RaidLayout.Layout layout, int x, int z) {
        return new BlockPos(x, layout.walkingFloor(x, z) + 1, z);
    }

    private static BlockPos at(RaidLayout.Building building, BlockPos local) {
        return at(building, local.getX(), local.getY(), local.getZ());
    }

    static BlockPos at(RaidLayout.Building building, int x, int y, int z) {
        var point = building.at(x, z);
        return new BlockPos(point.x(), building.y() + y, point.z());
    }

    private static void fill(ServerLevel level, RaidConfig.Rules rules, RaidConfig.DistrictLoot districtLoot,
                             boolean prize, RaidDestination destination, ArmoryPrize armoryPrize,
                             List<ItemStack> guaranteed, BlockPos pos, Random random,
                             ManufacturingLoot manufacturing, Manufacturing.Source source, RaidLayout.Role role,
                             int squadSize) {
        if (!(level.getBlockEntity(pos) instanceof LootCrate crate)) {
            throw new IllegalStateException("No loot container at " + pos);
        }
        var block = BuiltInRegistries.BLOCK.getKey(crate.getBlockState().getBlock());
        var specification = districtLoot.forBlock(block);
        var contents = new ArrayList<ItemStack>();
        for (var supply : guaranteed) rules.addLoot(contents, supply);
        var supplies = manufacturing.forCrate(source, role, crate.getBlockState(), pos);
        if (prize) {
            // The armory and fortress main crates always hold one revival totem.
            contents.add(new ItemStack(Items.TOTEM_OF_UNDYING));
        }
        if (prize && destination == RaidDestination.YARD) {
            switch (armoryPrize) {
                case GUNSMITH -> contents.add(Manufacturing.gunsmithTable());
                case KEY -> contents.add(new ItemStack(Craftov.CINDER_KEY.get()));
                case NONE -> { }
            }
            var manifest = new RaidConfig.Stack(RaidConfig.Kind.ITEM, rules.cargo(), 1).create();
            manifest.set(DataComponents.ITEM_NAME, Component.translatable("document.craftov.armory_manifest"));
            rules.addLoot(contents, manifest);
        }
        int protectedSlots = contents.size();
        long lootSeed = random.nextLong();
        for (var pool : specification.pools()) {
            int rolls = pool.rolls();
            if (pool.extraChance() > 0 && random.nextInt(100) < pool.extraChance()) rolls++;
            if (rolls == 0) continue;
            var items = new ArrayList<>(pool.items());
            for (int i = 0; i < rolls; i++) {
                var reward = items.remove(random.nextInt(items.size()));
                rules.addLoot(contents, reward.create());
                if (prize && reward.kind() == RaidConfig.Kind.GUN) {
                    var ammo = TimelessAPI.getCommonGunIndex(reward.id()).orElseThrow().getGunData().getAmmoId();
                    rules.addLoot(contents, new RaidConfig.Stack(RaidConfig.Kind.AMMO, ammo, 24).create());
                }
            }
        }
        int tier = switch (role) {
            case SERVICE -> 0;
            case FREIGHT -> 1;
            case BONDED, HIGH -> 2;
            case START, EXIT -> -1;
        };
        contents.addAll(rollAmmoBoxLoot(level, crate.getBlockState().getBlock(), pos, tier, lootSeed));
        var tableLoot = block.equals(SearchableCrates.FOOD_CRATE.getId())
                ? rollFoodCrateLoot(level, specification.table(), pos, lootSeed, squadSize)
                : rollCrateLoot(level, specification.table(), pos, lootSeed);
        tableLoot.stream()
                .filter(stack -> !stack.is(Items.CHEST))
                .forEach(stack -> rules.addLoot(contents, stack));
        // The opening supplies and guaranteed progression items take priority over ordinary loot.
        var slots = new ArrayList<>(contents.subList(0, Math.min(contents.size(), LootCrate.CAPACITY)));
        int reserved = Math.min(protectedSlots, slots.size());
        Collections.shuffle(slots.subList(reserved, slots.size()), random);
        for (var supply : supplies.reserved()) {
            if (reserved == LootCrate.CAPACITY) break;
            if (slots.size() == LootCrate.CAPACITY) slots.removeLast();
            slots.add(reserved++, supply);
        }
        var title = prize ? Component.translatable(destination == RaidDestination.CINDER
                ? "container.craftov.cinder_cache" : "container.craftov.armory_cache") : supplies.title();
        crate.setLoot(slots, title);
    }

    static List<ItemStack> rollAmmoBoxLoot(ServerLevel level, Block block, BlockPos pos, int tier, long seed) {
        if (tier < 0) return List.of();
        String kind;
        if (block == SearchableCrates.AMMO_CRATE.get()) kind = "ammo";
        else if (block == SearchableCrates.TACTICAL_CRATE.get()) kind = "tactical";
        else return List.of();
        var table = ResourceKey.create(Registries.LOOT_TABLE, Craftov.id("ammo_box/" + kind + "_" + tier));
        return rollCrateLoot(level, table, pos, seed ^ 0x9a53fbcf02e6ae61L);
    }

    static int foodCrateRolls(int squadSize) {
        return Math.max(2, Math.min(MAX_FOOD_CRATE_ROLLS, squadSize + 1));
    }

    static List<ItemStack> rollFoodCrateLoot(ServerLevel level, ResourceKey<LootTable> table, BlockPos pos, long seed,
                                             int squadSize) {
        int rolls = foodCrateRolls(squadSize);
        var loot = new ArrayList<ItemStack>();
        for (int roll = 0; roll < rolls; roll++) {
            loot.addAll(rollCrateLoot(level, table, pos, seed + roll * 0x9E3779B97F4A7C15L));
        }
        return loot;
    }

    static List<ItemStack> rollCrateLoot(ServerLevel level, ResourceKey<LootTable> table, BlockPos pos, long seed) {
        var loot = level.getServer().reloadableRegistries().getLootTable(table);
        var context = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .create(LootContextParamSets.CHEST);
        return loot.getRandomItems(context, seed);
    }

    static void lamp(ServerLevel level, Exit exit, boolean lit) {
        var state = level.getBlockState(exit.lamp);
        if (state.is(Blocks.REDSTONE_LAMP)) {
            level.setBlock(exit.lamp, state.setValue(RedstoneLampBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    static boolean inside(Vec3 pos) {
        return inside(RaidDestination.YARD, pos);
    }

    static boolean inside(RaidDestination destination, Vec3 pos) {
        int bottom = destination == RaidDestination.SNOW ? SnowLayout.BOTTOM : RaidTerrain.BEDROCK;
        int top = destination == RaidDestination.SNOW ? SnowLayout.TOP : RaidTerrain.TOP;
        return pos.x >= 0 && pos.x < destination.edge && pos.z >= 0 && pos.z < destination.edge
                && pos.y >= bottom && pos.y < top + 25;
    }

    static boolean protectedByExit(BlockPos pos, Collection<Exit> exits) {
        Vec3 center = Vec3.atCenterOf(pos);
        return exits.stream().anyMatch(exit -> exit.zone.inflate(1).contains(center));
    }

    private static AABB area(RaidLayout.Building building, int inset) {
        var bounds = building.bounds();
        return new AABB(bounds.minX() + inset, building.y() + 1, bounds.minZ() + inset,
                bounds.maxX() - inset, building.y() + 5, bounds.maxZ() - inset);
    }
}

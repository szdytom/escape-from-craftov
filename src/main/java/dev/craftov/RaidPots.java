package dev.craftov;

import com.tacz.guns.api.event.server.AmmoHitBlockEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedEntry;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.entity.PotDecorations;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import static dev.craftov.RaidLayout.*;

final class RaidPots {
    private static final int MIN_SPACING = 20;
    private static final Rect SNOW_FACILITY = SnowLayout.OUTER.expand(12);
    private static final Rect SNOW_APPROACH = SnowLayout.OUTER.expand(160);
    private static final Facing[] FACINGS = Facing.values();

    // Weights follow the shared NPC tiers from miscellaneous through jackpot.
    private static final List<Loot> LOOT = List.of(
            new Loot(weights(100, 0, 0, 0, 0), weights(230, 740, 27, 2, 1)),
            new Loot(weights(85, 14, 1, 0, 0), weights(160, 756, 77, 6, 1)),
            new Loot(weights(72, 25, 3, 0, 0), weights(100, 752, 130, 16, 2)),
            new Loot(weights(64, 31, 5, 0, 0), weights(70, 718, 185, 24, 3)),
            new Loot(weights(54, 38, 8, 0, 0), weights(50, 672, 236, 38, 4)),
            new Loot(weights(45, 43, 11, 1, 0), weights(35, 616, 280, 62, 7)),
            new Loot(weights(35, 50, 14, 1, 0), weights(25, 580, 310, 75, 10)),
            new Loot(weights(28, 53, 17, 2, 0), weights(15, 529, 338, 102, 16)),
            new Loot(weights(22, 53, 22, 3, 0), weights(10, 460, 365, 140, 25)));

    record Group(int zone, List<BlockPos> positions) {}

    private record Loot(WeightedRandomList<WeightedEntry.Wrapper<NpcValueLoot.Tier>> plain,
                        WeightedRandomList<WeightedEntry.Wrapper<NpcValueLoot.Tier>> decorated) {}

    static void place(ServerLevel level, RaidDestination destination, ArenaWorld.Site site, long seed,
                      NpcValueLoot pools, FieldOperations operations) {
        var waypoints = site.encounters().stream().flatMap(encounter -> encounter.route().stream()).distinct().toList();
        var priority = site.priorityPots().stream().filter(pos -> !waypoints.contains(pos)
                && !operations.isTarget(pos.below()) && canPlace(level, pos, destination)).toList();
        var groups = plan(destination, site.layout(), seed, priority, pos -> !operations.isTarget(pos.below())
                && waypoints.stream().noneMatch(waypoint -> waypoint.distSqr(pos) <= 4)
                && canPlace(level, pos, destination));
        var sherds = BuiltInRegistries.ITEM.getTag(ItemTags.DECORATED_POT_SHERDS).orElseThrow().stream()
                .map(Holder::value).toList();
        var random = RandomSource.create(seed ^ 0x145f30b252c2d1fbL);
        for (var group : groups) {
            for (var pos : group.positions()) {
                boolean decorated = random.nextInt(10) < 3;
                var loot = roll(pools, destination, group.zone(), decorated, random);
                level.setBlock(pos, Blocks.DECORATED_POT.defaultBlockState(), Block.UPDATE_CLIENTS);
                if (!(level.getBlockEntity(pos) instanceof DecoratedPotBlockEntity pot)) {
                    throw new IllegalStateException("Missing pot block entity at " + pos);
                }
                if (decorated) {
                    var patterns = new PotDecorations(sherd(sherds, random), sherd(sherds, random),
                            sherd(sherds, random), sherd(sherds, random));
                    pot.setFromItem(DecoratedPotBlockEntity.createDecoratedPotItem(patterns));
                }
                loot.limitSize(loot.getMaxStackSize());
                pot.setTheItem(loot);
                pot.setChanged();
            }
        }
    }

    private static boolean canPlace(ServerLevel level, BlockPos pos, RaidDestination destination) {
        if (destination == RaidDestination.SNOW && level.getBlockState(pos).is(Blocks.SNOW)) {
            var floor = pos.below();
            return level.isEmptyBlock(pos.above()) && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
        }
        return RaidEncounters.isWalkable(level, pos);
    }

    private static Item sherd(List<Item> sherds, RandomSource random) {
        return sherds.get(random.nextInt(sherds.size()));
    }

    static ItemStack roll(NpcValueLoot pools, RaidDestination destination, int zone, boolean decorated,
                          RandomSource random) {
        if (!decorated && random.nextInt(10) < 4) return ItemStack.EMPTY;
        var profile = LOOT.get(destination.ordinal() * 3 + zone);
        var tiers = decorated ? profile.decorated() : profile.plain();
        return pools.roll(tiers.getRandom(random).orElseThrow().data(), destination, random);
    }

    private static WeightedRandomList<WeightedEntry.Wrapper<NpcValueLoot.Tier>> weights(int... weights) {
        var entries = new ArrayList<WeightedEntry.Wrapper<NpcValueLoot.Tier>>();
        for (var tier : NpcValueLoot.Tier.values()) {
            int weight = weights[tier.ordinal()];
            if (weight > 0) entries.add(WeightedEntry.wrap(tier, weight));
        }
        return WeightedRandomList.create(entries);
    }

    static List<Group> plan(RaidDestination destination, Layout layout, long seed, List<BlockPos> priority,
                            Predicate<BlockPos> clear) {
        var random = new Random(seed ^ 0x7d67dc14a06f86a3L);
        var roadAnchors = List.of(new ArrayList<Point>(), new ArrayList<Point>(), new ArrayList<Point>());
        for (int z = 12; z < destination.edge - 12; z += 3) {
            for (int x = 12; x < destination.edge - 12; x += 3) {
                if (road(layout, x, z)) roadAnchors.get(zone(destination, layout, x, z)).add(new Point(x, z));
            }
        }
        var reserved = reserved(layout);
        var preferred = new ArrayList<Group>();
        var groups = new ArrayList<Group>();
        for (int zone = 0; zone < roadAnchors.size(); zone++) {
            var anchors = roadAnchors.get(zone);
            int remaining = destination == RaidDestination.SNOW ? random.nextInt(61, 73) : random.nextInt(45, 56);
            int district = zone;
            var indoor = priority.stream().filter(pos -> zone(destination, layout, pos.getX(), pos.getZ()) == district)
                    .limit(remaining).toList();
            if (!indoor.isEmpty()) preferred.add(new Group(zone, indoor));
            remaining -= indoor.size();
            for (int attempts = 0; remaining > 0 && !anchors.isEmpty() && attempts < 1200; attempts++) {
                var anchor = anchors.get(random.nextInt(anchors.size()));
                var origin = anchor.step(FACINGS[random.nextInt(FACINGS.length)], random.nextInt(6, 21));
                if (groups.stream().anyMatch(group -> {
                    var first = group.positions().getFirst();
                    return origin.distanceSquared(new Point(first.getX(), first.getZ())) < MIN_SPACING * MIN_SPACING;
                })) continue;
                int count = random.nextInt(Math.min(4, remaining), Math.min(10, remaining) + 1);
                if (remaining > count && remaining - count < 4) count = remaining <= 10 ? remaining : remaining - 4;
                var front = FACINGS[random.nextInt(FACINGS.length)];
                int width = random.nextBoolean() ? count : (count + 1) / 2;
                var group = group(destination, layout, origin, front, count, width, zone, reserved, clear);
                if (group.isEmpty()) continue;
                groups.add(new Group(zone, group));
                remaining -= group.size();
            }
            if (remaining > 0) Craftov.LOG.warn("Could not place {} pots in {} zone {} for seed {}",
                    remaining, destination, zone, seed);
        }
        preferred.addAll(groups);
        return List.copyOf(preferred);
    }

    private static List<BlockPos> group(RaidDestination destination, Layout layout, Point origin, Facing front,
                                        int count, int width, int zone, List<Rect> reserved, Predicate<BlockPos> clear) {
        var positions = new ArrayList<BlockPos>(count);
        var side = FACINGS[(front.ordinal() + 1) % FACINGS.length];
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int index = 0; index < count; index++) {
            var point = origin.step(front, index % width).step(side, index / width);
            int x = point.x();
            int z = point.z();
            if (x < 8 || x >= destination.edge - 8 || z < 8 || z >= destination.edge - 8
                    || zone(destination, layout, x, z) != zone || road(layout, x, z)
                    || reserved.stream().anyMatch(area -> area.contains(x, z)) || !dryGround(layout, x, z)) return List.of();
            var pos = ArenaWorld.deckPosition(layout, x, z);
            low = Math.min(low, pos.getY());
            high = Math.max(high, pos.getY());
            if (high - low > 1 || !clear.test(pos)) return List.of();
            positions.add(pos);
        }
        return List.copyOf(positions);
    }

    private static List<Rect> reserved(Layout layout) {
        var areas = new ArrayList<Rect>();
        var snow = layout.snow();
        if (snow != null) {
            areas.add(SnowLayout.INNER.expand(3));
            areas.add(SnowLayout.entry(SnowLayout.START).bounds().expand(20));
            for (var exit : SnowLayout.EXITS) areas.add(SnowLayout.entry(exit).bounds().expand(16));
            for (var module : snow.outposts) areas.add(module.bounds().expand(3));
            for (var module : snow.service) areas.add(module.bounds().expand(3));
            for (var station : snow.stations) areas.add(station.headhouse().bounds().expand(4));
            for (var trap : snow.traps) areas.add(Rect.between(trap, trap).expand(5));
        } else {
            for (var building : layout.buildings()) {
                int buffer = building.role() == Role.START || building.role() == Role.EXIT ? 20 : 4;
                areas.add(building.bounds().expand(buffer));
            }
            for (var parcel : layout.parcels()) areas.add(parcel.bounds().expand(2));
            if (layout.traderCamp() != null) areas.add(layout.traderCamp().bounds().expand(6));
        }
        return areas;
    }

    private static boolean dryGround(Layout layout, int x, int z) {
        var snow = layout.snow();
        if (snow != null) {
            // Leave space alongside the perimeter wall and its gates.
            var wall = SnowLayout.OUTER;
            if (wall.expand(2).contains(x, z) && !wall.expand(-2).contains(x, z)) return false;
            return !snow.lake(x, z) && !snow.peak(x, z);
        }
        var terrain = layout.terrain();
        return terrain.ground(x, z) > RaidTerrain.WATER && !terrain.lava(x, z) && !terrain.yard(x, z);
    }

    private static boolean road(Layout layout, int x, int z) {
        return layout.snow() == null ? layout.terrain().road(x, z) : layout.snow().road(x, z);
    }

    private static int zone(RaidDestination destination, Layout layout, int x, int z) {
        return switch (destination) {
            case YARD -> x < FREIGHT_START ? 0 : x < BONDED_START ? 1 : 2;
            case CINDER -> x < layout.terrain().river(z) ? 0 : x < layout.terrain().ridge(z) ? 1 : 2;
            case SNOW -> SNOW_FACILITY.contains(x, z) ? 2 : SNOW_APPROACH.contains(x, z) ? 1 : 0;
        };
    }

    static void dropContentsOnly(BlockDropsEvent event) {
        if (event.getState().is(Blocks.DECORATED_POT) && RaidDestination.isArena(event.getLevel().dimension())) {
            // The contents spill independently in DecoratedPotBlock.onRemove.
            event.getDrops().clear();
        }
    }

    static void bulletHit(AmmoHitBlockEvent event) {
        if (!event.getState().is(Blocks.DECORATED_POT) || !(event.getLevel() instanceof ServerLevel level)
                || !RaidDestination.isArena(level.dimension())
                || !level.getGameRules().getBoolean(GameRules.RULE_PROJECTILESCANBREAKBLOCKS)) return;
        var pos = event.getHitResult().getBlockPos();
        var state = level.getBlockState(pos);
        if (state.is(Blocks.DECORATED_POT) && event.getAmmo().mayInteract(level, pos)) {
            shatter(level, pos, state, event.getAmmo());
        }
    }

    static boolean shatter(ServerLevel level, BlockPos pos, BlockState state, @Nullable Entity breaker) {
        level.setBlock(pos, state.setValue(DecoratedPotBlock.CRACKED, true), Block.UPDATE_INVISIBLE);
        return level.destroyBlock(pos, false, breaker);
    }
}

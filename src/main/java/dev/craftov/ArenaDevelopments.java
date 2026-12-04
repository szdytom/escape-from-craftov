package dev.craftov;

import dev.searchablecrates.LootCrateBlock;
import dev.searchablecrates.SearchableCrates;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

final class ArenaDevelopments {
    record Structures(List<BlockPos> loot, List<BlockPos> posts) {}

    static Structures place(ServerLevel level, RaidDevelopments.Parcel site, long seed) {
        var name = site.kind().name().toLowerCase(Locale.ROOT);
        var barrels = ArenaWorld.placeDevelopment(level, name, at(site, 0, 0, 0), site.front());
        var loot = new ArrayList<BlockPos>();
        List<BlockPos> posts = List.of();
        switch (site.kind()) {
            case SERVICE_ROW -> {
                loot.add(cache(level, site, 12, 5, 19, SearchableCrates.LOOT_CRATE.get()));
                loot.add(cache(level, site, 36, 1, 21, SearchableCrates.FOOD_CRATE.get()));
            }
            case MOTOR_POOL -> loot.add(cache(level, site, 14, 1, 21, SearchableCrates.MATERIAL_CRATE.get()));
            case ALLOTMENTS -> {
                randomizeCropAges(level, site, seed);
                loot.add(cache(level, site, 44, 1, 19, SearchableCrates.FOOD_CRATE.get()));
            }
            case DISTRIBUTION -> {
                loot.add(cache(level, site, 14, 1, 39, SearchableCrates.MATERIAL_CRATE.get()));
                loot.add(cache(level, site, 7, 1, 14, SearchableCrates.FOOD_CRATE.get()));
                loot.add(cache(level, site, 54, 6, 40, SearchableCrates.TACTICAL_CRATE.get()));
                posts = List.of(at(site, 52, 6, 38));
            }
            case RAIL_TERMINAL -> loot.add(cache(level, site, 16, 1, 33, SearchableCrates.AMMO_CRATE.get()));
            case TANK_FARM -> {
                loot.add(cache(level, site, 40, 1, 29, SearchableCrates.AMMO_CRATE.get()));
                loot.add(cache(level, site, 42, 1, 10, SearchableCrates.AMMO_CRATE.get()));
                loot.add(cache(level, site, 15, 1, 29, SearchableCrates.LOOT_CRATE.get()));
            }
            case SECURITY_YARD -> {
                loot.add(cache(level, site, 25, 6, 35, SearchableCrates.TACTICAL_CRATE.get()));
                loot.add(cache(level, site, 51, 1, 24, SearchableCrates.AMMO_CRATE.get()));
                posts = List.of(at(site, 16, 6, 29));
            }
            case UTILITIES -> loot.add(cache(level, site, 9, 1, 20, SearchableCrates.MATERIAL_CRATE.get()));
        }
        barrels.stream().filter(pos -> level.getBlockState(pos).is(SearchableCrates.LOOT_BARREL.get())).forEach(loot::add);
        return new Structures(List.copyOf(loot), posts);
    }

    private static void randomizeCropAges(LevelAccessor level, RaidDevelopments.Parcel site, long seed) {
        var random = RandomSource.create(seed ^ at(site, 0, 0, 0).asLong());
        var bounds = site.bounds();
        int y = site.y() + 1;
        for (var pos : BlockPos.betweenClosed(bounds.minX(), y, bounds.minZ(), bounds.maxX() - 1, y, bounds.maxZ() - 1)) {
            if (level.getBlockState(pos).getBlock() instanceof CropBlock crop) {
                int age = random.nextInt(crop.getMaxAge() + 1);
                level.setBlock(pos, crop.getStateForAge(age), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static BlockPos cache(ServerLevel level, RaidDevelopments.Parcel site, int x, int y, int z,
                                  LootCrateBlock crate) {
        var pos = at(site, x, y, z);
        var facing = ArenaWorld.rotation(site.front()).rotate(Direction.NORTH);
        level.setBlock(pos, crate.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing),
                Block.UPDATE_CLIENTS);
        return pos;
    }

    private static BlockPos at(RaidDevelopments.Parcel site, int x, int y, int z) {
        var point = site.local(x, z);
        return new BlockPos(point.x(), site.y() + y, point.z());
    }
}

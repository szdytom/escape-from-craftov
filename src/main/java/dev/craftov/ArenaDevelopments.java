package dev.craftov;

import dev.searchablecrates.LootCrateBlock;
import dev.searchablecrates.SearchableCrates;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

final class ArenaDevelopments {
    private static final Block MASONRY = Blocks.STONE_BRICKS;
    private static final Block TIMBER = Blocks.STRIPPED_SPRUCE_WOOD;

    record Structures(List<BlockPos> loot, List<BlockPos> posts) {}

    static Structures place(ServerLevel level, RaidDevelopments.Parcel site) {
        var plot = new Plot(level, site);
        switch (site.kind()) {
            case SERVICE_ROW -> serviceRow(plot);
            case MOTOR_POOL -> {
                plot.placeTemplate("motor_pool");
                plot.cache(14, 1, 21, SearchableCrates.MATERIAL_CRATE.get());
            }
            case ALLOTMENTS -> {
                plot.placeTemplate("allotments");
                plot.cache(44, 1, 19, SearchableCrates.FOOD_CRATE.get());
            }
            case DISTRIBUTION -> distribution(plot);
            case RAIL_TERMINAL -> {
                plot.placeTemplate("rail_terminal");
                plot.cache(16, 1, 33, SearchableCrates.AMMO_CRATE.get());
            }
            case TANK_FARM -> {
                plot.placeTemplate("tank_farm");
                plot.cache(40, 1, 29, SearchableCrates.AMMO_CRATE.get());
                plot.cache(42, 1, 10, SearchableCrates.MATERIAL_CRATE.get());
                plot.cache(15, 1, 29, SearchableCrates.LOOT_CRATE.get());
            }
            case SECURITY_YARD -> securityYard(plot);
            case UTILITIES -> {
                plot.placeTemplate("utilities");
                plot.cache(9, 1, 20, SearchableCrates.MATERIAL_CRATE.get());
            }
        }
        plot.barrels.stream().filter(pos -> level.getBlockState(pos).is(SearchableCrates.LOOT_BARREL.get()))
                .forEach(plot.loot::add);
        return new Structures(List.copyOf(plot.loot), List.copyOf(plot.posts));
    }

    private static void serviceRow(Plot p) {
        p.fill(1, 0, 1, 46, 0, 8, Blocks.ANDESITE);
        p.fill(1, 0, 26, 46, 0, 30, Blocks.GRAVEL);
        ArenaArchitecture.serviceBuildings(p);
        p.fill(2, 1, 24, 13, 1, 24, Blocks.MOSSY_COBBLESTONE_WALL);
        p.fill(19, 1, 24, 29, 1, 24, Blocks.OAK_FENCE);
        p.fill(34, 1, 25, 45, 1, 25, Blocks.MOSSY_COBBLESTONE_WALL);
        p.fill(2, 0, 6, 45, 0, 11, Blocks.STONE_BRICKS);
        for (int x : new int[]{4, 13, 20, 29, 36, 43}) {
            p.put(x, 1, 8, Blocks.BARREL);
            p.put(x, 2, 8, Blocks.POTTED_FERN);
        }
        lamp(p, 18, 8);
        lamp(p, 32, 8);
    }

    private static void distribution(Plot p) {
        fence(p, false);
        ArenaArchitecture.distributionBuildings(p);
        house(p, 59, 4, 69, 11, Blocks.BRICKS, Blocks.MUD_BRICKS);
        p.fill(60, 1, 9, 64, 1, 9, Blocks.SPRUCE_SLAB);
        p.put(64, 1, 9, Blocks.CARTOGRAPHY_TABLE);
        p.put(60, 1, 10, Blocks.BOOKSHELF);
        p.put(67, 1, 10, Blocks.BARREL);
        p.fill(30, 0, 7, 30, 0, 37, Blocks.YELLOW_TERRACOTTA);
        p.fill(46, 0, 13, 46, 0, 44, Blocks.YELLOW_TERRACOTTA);
        for (int z : new int[]{12, 26, 40}) {
            container(p, 33, z, 4, 8, z == 26 ? Blocks.ORANGE_TERRACOTTA : Blocks.CYAN_TERRACOTTA);
        }
        container(p, 40, 27, 4, 10, Blocks.BLUE_TERRACOTTA);
        container(p, 40, 39, 4, 8, Blocks.TERRACOTTA);
        p.fill(59, 5, 4, 69, 5, 11, Blocks.BRICKS);
        p.fill(58, 6, 3, 70, 6, 12, Blocks.SMOOTH_STONE_SLAB);
        p.fill(58, 7, 3, 70, 10, 12, Blocks.AIR);
        p.fill(60, 2, 4, 62, 3, 4, Blocks.GLASS);
        p.fill(66, 2, 4, 68, 3, 4, Blocks.GLASS);
        p.fill(63, 1, 4, 65, 3, 4, Blocks.AIR);
        p.fill(63, 4, 2, 65, 4, 3, Blocks.SMOOTH_STONE_SLAB);
        p.hangingLantern(64, 3, 3);
        p.put(61, 2, 9, Blocks.LANTERN);
        p.fill(67, 1, 3, 69, 1, 3, Blocks.OAK_LEAVES);
        lamp(p, 39, 19);
        lamp(p, 31, 11);
        lamp(p, 46, 35);
    }

    private static void securityYard(Plot p) {
        fence(p, true);
        ArenaArchitecture.inspectionHall(p);
        ArenaArchitecture.gatehouse(p);
        shed(p, 43, 12, 61, 39, Blocks.POLISHED_ANDESITE, Blocks.DEEPSLATE_TILES);
        // Open the vehicle shed toward the inspection lane. Retain the rear supply wall and the service benches.
        p.fill(44, 1, 12, 60, 5, 12, Blocks.AIR);
        p.fill(43, 1, 14, 43, 5, 36, Blocks.AIR);
        for (int z : new int[]{13, 21, 29, 37}) {
            p.fill(43, 1, z, 43, 6, z, Blocks.POLISHED_ANDESITE);
            p.stair(43, 1, z - 1, Blocks.STONE_BRICK_STAIRS, RaidLayout.Facing.SOUTH);
            p.hangingLantern(44, 5, z + 1);
        }
        p.fill(5, 0, 4, 16, 0, 12, Blocks.SMOOTH_STONE);
        p.fill(6, 1, 5, 6, 1, 11, Blocks.OAK_LEAVES);
        p.fill(45, 6, 18, 60, 6, 18, Blocks.POLISHED_DEEPSLATE);
        for (int x : new int[]{48, 54, 59}) p.hangingLantern(x, 5, 18);
        p.fill(58, 1, 20, 58, 2, 28, Blocks.BARREL);
        p.put(47, 1, 35, Blocks.SMITHING_TABLE);
        for (int x : new int[]{47, 51, 55, 59}) p.fill(x, 0, 4, x, 0, 9, Blocks.WHITE_CONCRETE);
        p.fill(31, 0, 3, 33, 0, 13, Blocks.GRAY_CONCRETE);
        p.fill(35, 1, 14, 35, 2, 33, Blocks.IRON_BARS);
        p.fill(35, 1, 17, 35, 2, 20, Blocks.AIR);
        p.fill(35, 1, 25, 35, 2, 28, Blocks.AIR);
        p.fill(36, 1, 37, 41, 2, 38, Blocks.GRAY_CONCRETE);
        p.fill(4, 1, 42, 15, 2, 43, Blocks.POLISHED_DEEPSLATE);
        p.fill(20, 0, 10, 27, 0, 13, Blocks.STONE_BRICKS);
        vehicle(p, 52, 5, Blocks.GRAY_TERRACOTTA);
        lamp(p, 33, 11);
        lamp(p, 38, 37);
        p.cache(51, 1, 24, SearchableCrates.AMMO_CRATE.get());
    }

    private static void house(Plot p, int x, int z, int ex, int ez, Block wall, Block roof) {
        p.fill(x, 0, z, ex, 0, ez, MASONRY);
        p.walls(x, 1, z, ex, 4, ez, wall);
        p.walls(x, 1, z, ex, 1, ez, MASONRY);
        for (int column : new int[]{x, ex}) {
            for (int row : new int[]{z, ez}) p.fill(column, 2, row, column, 4, row, Blocks.POLISHED_ANDESITE);
        }
        p.fill(x + 2, 2, z, x + 3, 3, z, Blocks.GRAY_STAINED_GLASS_PANE);
        p.fill(ex - 3, 2, ez, ex - 2, 3, ez, Blocks.GLASS_PANE);
        int door = (x + ex) / 2;
        p.fill(door, 1, z, door + 1, 3, z, Blocks.AIR);
        for (int column = x - 1; column <= ex + 1; column++) {
            int rise = Math.min(3, Math.min(column - x + 1, ex + 1 - column) / 2);
            p.fill(column, 5 + rise, z - 1, column, 5 + rise, ez + 1, roof);
            p.fill(column, 5, z, column, 4 + rise, z, wall);
            p.fill(column, 5, ez, column, 4 + rise, ez, wall);
        }
        p.fill(ex - 2, 5, ez - 2, ex - 1, 8, ez - 1, Blocks.BRICKS);
        int beam = (z + ez) / 2;
        p.fill(x + 1, 4, beam, ex - 1, 4, beam, TIMBER);
        p.hangingLantern(door, 3, beam);
    }

    private static void shed(Plot p, int x, int z, int ex, int ez, Block wall, Block roof) {
        p.fill(x, 0, z, ex, 0, ez, Blocks.SMOOTH_STONE);
        p.walls(x, 1, z, ex, 6, ez, wall);
        int loading = (x + ex) / 2;
        p.fill(loading - 3, 1, z, loading + 3, 4, z, Blocks.AIR);
        p.fill(x, 5, z - 1, ex, 5, z - 1, Blocks.POLISHED_ANDESITE_SLAB);
        for (int column : new int[]{x, loading - 4, loading + 4, ex}) {
            p.fill(column, 2, z - 1, column, 6, z - 1, Blocks.STONE_BRICKS);
            p.put(column, 1, z - 1, Blocks.POLISHED_DEEPSLATE);
        }
        p.fill(x + 2, 4, z, loading - 5, 5, z, Blocks.GRAY_STAINED_GLASS_PANE);
        p.fill(loading + 5, 4, ez, ex - 2, 5, ez, Blocks.GRAY_STAINED_GLASS_PANE);
        for (int column = x - 1; column <= ex + 1; column++) {
            int height = 7 + Math.min(5, Math.min(column - x + 1, ex + 1 - column) / 3);
            p.fill(column, height, z - 1, column, height, ez + 1, roof);
            if (height > 8 && column % 7 == 0) {
                p.fill(column, height, z + 3, column, height, ez - 3, Blocks.LIGHT_GRAY_STAINED_GLASS);
            }
        }
        for (int aisle = x + 3; aisle < ex - 4; aisle += 7) {
            p.fill(aisle, 1, z + 6, aisle + 1, 2, Math.min(ez - 7, z + 13), TIMBER);
            if (ez - z >= 20) p.fill(aisle, 1, ez - 10, aisle + 1, 3, ez - 6, Blocks.BROWN_TERRACOTTA);
        }
        for (int row = z + 3; row < ez; row += 6) {
            p.fill(x + 1, 6, row, ex - 1, 6, row, Blocks.POLISHED_DEEPSLATE);
            p.hangingLantern(loading - 4, 5, row);
            p.hangingLantern(loading + 4, 5, row);
        }
    }

    private static void fence(Plot p, boolean secure) {
        int ex = p.site.kind().width - 2;
        int ez = p.site.kind().depth - 2;
        int gate = p.site.kind().width / 2;
        Block barrier = secure ? Blocks.DEEPSLATE_BRICKS : MASONRY;
        p.walls(1, 1, 1, ex, 1, ez, barrier);
        p.walls(1, 2, 1, ex, secure ? 4 : 3, ez, Blocks.IRON_BARS);
        p.fill(gate - 3, 1, 1, gate + 3, 4, 1, Blocks.AIR);
        p.fill(gate - 5, 1, 0, gate - 4, 4, 2, barrier);
        p.fill(gate + 4, 1, 0, gate + 5, 4, 2, barrier);
        if (secure) {
            // A blocked maintenance opening is an alternate way into the yard for squads carrying TNT.
            int access = ez - 8;
            p.fill(ex, 1, access - 1, ex, 4, access + 1, Blocks.BRICKS);
        }
    }

    private static void container(Plot p, int x, int z, int w, int d, Block shell) {
        p.fill(x, 1, z, x + w - 1, 3, z + d - 1, shell);
        p.fill(x + 1, 3, z, x + w - 2, 3, z + d - 1, Blocks.GRAY_CONCRETE);
        p.fill(x + 1, 1, z, x + w - 2, 2, z, Blocks.POLISHED_ANDESITE);
    }

    private static void vehicle(Plot p, int x, int z, Block color) {
        p.fill(x, 1, z, x + 2, 2, z + 4, color);
        p.fill(x, 3, z + 1, x + 2, 3, z + 3, color);
        p.fill(x, 2, z, x + 2, 2, z, Blocks.GRAY_STAINED_GLASS);
        p.put(x, 1, z + 1, Blocks.BLACK_CONCRETE);
        p.put(x + 2, 1, z + 1, Blocks.BLACK_CONCRETE);
        p.put(x, 1, z + 4, Blocks.BLACK_CONCRETE);
        p.put(x + 2, 1, z + 4, Blocks.BLACK_CONCRETE);
    }

    private static void lamp(Plot p, int x, int z) {
        p.fill(x, 1, z, x, 5, z, Blocks.ANDESITE_WALL);
        p.put(x, 6, z, Blocks.SEA_LANTERN);
    }

    static final class Plot {
        private final ServerLevel level;
        private final RaidDevelopments.Parcel site;
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        private final List<BlockPos> loot = new ArrayList<>();
        private final Set<BlockPos> barrels = new LinkedHashSet<>();
        private final List<BlockPos> posts = new ArrayList<>();

        Plot(ServerLevel level, RaidDevelopments.Parcel site) {
            this.level = level;
            this.site = site;
        }

        void placeTemplate(String name) {
            var origin = site.local(0, 0);
            barrels.addAll(ArenaWorld.placeDevelopment(level, name, new BlockPos(origin.x(), site.y(), origin.z()), site.front()));
        }

        void walls(int x, int low, int z, int ex, int high, int ez, Block block) {
            fill(x, low, z, ex, high, z, block);
            fill(x, low, ez, ex, high, ez, block);
            fill(x, low, z + 1, x, high, ez - 1, block);
            fill(ex, low, z + 1, ex, high, ez - 1, block);
        }

        void fill(int x, int low, int z, int ex, int high, int ez, Block block) {
            var state = block.defaultBlockState();
            for (int row = z; row <= ez; row++) {
                for (int column = x; column <= ex; column++) {
                    for (int y = low; y <= high; y++) put(column, y, row, state);
                }
            }
        }

        void cache(int x, int y, int z, LootCrateBlock crate) {
            Direction front = switch (site.front()) {
                case NORTH -> Direction.NORTH;
                case EAST -> Direction.EAST;
                case SOUTH -> Direction.SOUTH;
                case WEST -> Direction.WEST;
            };
            put(x, y, z, crate.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front));
            loot.add(cursor.immutable());
        }

        void post(int x, int y, int z) {
            var point = site.local(x, z);
            posts.add(new BlockPos(point.x(), site.y() + y, point.z()));
        }

        void stair(int x, int y, int z, Block block, RaidLayout.Facing facing) {
            put(x, y, z, block.defaultBlockState().setValue(StairBlock.FACING, rotated(facing)));
        }

        void hangingLantern(int x, int y, int z) {
            put(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }

        private Direction rotated(RaidLayout.Facing facing) {
            Direction direction = switch (facing) {
                case NORTH -> Direction.NORTH;
                case EAST -> Direction.EAST;
                case SOUTH -> Direction.SOUTH;
                case WEST -> Direction.WEST;
            };
            for (int rotation = 0; rotation < site.front().ordinal(); rotation++) direction = direction.getClockWise();
            return direction;
        }

        void put(int x, int y, int z, Block block) {
            put(x, y, z, block.defaultBlockState());
        }

        private void put(int x, int y, int z, BlockState state) {
            var point = site.local(x, z);
            if (!site.bounds().contains(point.x(), point.z())) {
                throw new IllegalArgumentException(site.kind() + " block outside parcel at " + x + "," + z);
            }
            cursor.set(point.x(), site.y() + y, point.z());
            if (state.is(Blocks.BARREL)) {
                var facing = state.getValue(BlockStateProperties.FACING);
                state = SearchableCrates.LOOT_BARREL.get().defaultBlockState().setValue(BlockStateProperties.FACING, facing);
                barrels.add(cursor.immutable());
            }
            level.setBlock(cursor, state, Block.UPDATE_CLIENTS);
        }
    }
}

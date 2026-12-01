package dev.craftov;

import dev.searchablecrates.LootCrateBlock;
import dev.searchablecrates.SearchableCrates;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RailShape;

final class ArenaDevelopments {
    private static final Block MASONRY = Blocks.STONE_BRICKS;
    private static final Block TIMBER = Blocks.STRIPPED_SPRUCE_WOOD;

    record Structures(List<BlockPos> loot, List<BlockPos> posts) {}

    static Structures place(ServerLevel level, RaidDevelopments.Parcel site) {
        var plot = new Plot(level, site);
        switch (site.kind()) {
            case SERVICE_ROW -> serviceRow(plot);
            case MOTOR_POOL -> motorPool(plot);
            case ALLOTMENTS -> allotments(plot);
            case DISTRIBUTION -> distribution(plot);
            case RAIL_TERMINAL -> railTerminal(plot);
            case TANK_FARM -> tankFarm(plot);
            case SECURITY_YARD -> securityYard(plot);
            case UTILITIES -> utilities(plot);
        }
        return new Structures(List.copyOf(plot.loot), List.copyOf(plot.posts));
    }

    private static void serviceRow(Plot p) {
        p.fill(1, 0, 1, 46, 0, 8, Blocks.ANDESITE);
        p.fill(1, 0, 26, 46, 0, 30, Blocks.GRAVEL);
        ArenaArchitecture.serviceBuildings(p);
        p.fill(2, 1, 24, 13, 1, 24, Blocks.MOSSY_COBBLESTONE_WALL);
        p.fill(19, 1, 24, 29, 1, 24, Blocks.OAK_FENCE);
        p.fill(34, 1, 25, 45, 1, 25, Blocks.MOSSY_COBBLESTONE_WALL);
        vehicle(p, 7, 3, Blocks.BLUE_TERRACOTTA);
        vehicle(p, 38, 3, Blocks.OXIDIZED_COPPER);
        lamp(p, 18, 8);
        lamp(p, 32, 8);
    }

    private static void motorPool(Plot p) {
        p.fill(2, 0, 2, 45, 0, 28, Blocks.LIGHT_GRAY_CONCRETE);
        shed(p, 3, 11, 23, 24, Blocks.POLISHED_ANDESITE, Blocks.DEEPSLATE_TILES, false);
        for (int x : new int[]{30, 36, 42}) {
            p.fill(x - 1, 0, 9, x - 1, 0, 23, Blocks.WHITE_CONCRETE);
            vehicle(p, x, 12, x == 36 ? Blocks.RED_TERRACOTTA : Blocks.LIGHT_GRAY_TERRACOTTA);
        }
        p.fill(30, 1, 26, 42, 1, 29, Blocks.COBBLESTONE_WALL);
        p.cache(14, 1, 21, SearchableCrates.MATERIAL_CRATE.get());
    }

    private static void allotments(Plot p) {
        p.fill(6, 0, 6, 47, 0, 30, Blocks.DIRT);
        for (int z = 7; z < 30; z += 4) {
            p.fill(7, 0, z, 44, 0, z, Blocks.COARSE_DIRT);
            p.fill(7, 0, z + 1, 44, 0, z + 1, Blocks.MUD);
            p.fill(7, 0, z + 2, 44, 0, z + 2, Blocks.MOSS_BLOCK);
        }
        p.fill(7, 0, 20, 44, 0, 20, Blocks.MUD_BRICKS);
        house(p, 48, 16, 55, 25, TIMBER, Blocks.BRICKS);
        p.fill(9, 1, 32, 15, 1, 33, Blocks.HAY_BLOCK);
        p.fill(28, 1, 32, 41, 1, 32, Blocks.OAK_FENCE);
    }

    private static void distribution(Plot p) {
        fence(p, false);
        ArenaArchitecture.distributionBuildings(p);
        house(p, 59, 4, 69, 11, Blocks.BRICKS, Blocks.MUD_BRICKS);
        p.fill(30, 0, 7, 30, 0, 37, Blocks.YELLOW_TERRACOTTA);
        p.fill(46, 0, 13, 46, 0, 44, Blocks.YELLOW_TERRACOTTA);
        for (int z : new int[]{12, 26, 40}) {
            container(p, 33, z, 4, 8, z == 26 ? Blocks.ORANGE_TERRACOTTA : Blocks.CYAN_TERRACOTTA);
        }
        container(p, 40, 27, 4, 10, Blocks.BLUE_TERRACOTTA);
        container(p, 40, 39, 4, 8, Blocks.TERRACOTTA);
        vehicle(p, 8, 3, Blocks.WHITE_TERRACOTTA);
        vehicle(p, 45, 4, Blocks.BLUE_TERRACOTTA);
        lamp(p, 31, 11);
        lamp(p, 46, 35);
    }

    private static void railTerminal(Plot p) {
        fence(p, false);
        ArenaArchitecture.railwayBuildings(p);
        for (int z : new int[]{9, 16}) {
            p.fill(3, 0, z - 1, 58, 0, z + 1, Blocks.GRAVEL);
            for (int x = 4; x <= 56; x++) {
                if (x % 3 == 0) p.fill(x, 0, z - 1, x, 0, z + 1, TIMBER);
                p.rail(x, z);
            }
        }
        container(p, 9, 14, 15, 5, Blocks.RED_TERRACOTTA);
        container(p, 34, 7, 15, 5, Blocks.GRAY_TERRACOTTA);
        p.fill(4, 1, 21, 58, 1, 21, Blocks.SMOOTH_STONE);
        p.fill(51, 1, 25, 58, 2, 26, TIMBER);
        p.fill(6, 1, 18, 10, 3, 19, Blocks.YELLOW_CONCRETE);
        p.fill(6, 4, 18, 22, 4, 18, Blocks.YELLOW_CONCRETE);
    }

    private static void tankFarm(Plot p) {
        fence(p, false);
        tank(p, 12, 18, 7);
        tank(p, 31, 19, 8);
        tank(p, 21, 26, 5);
        p.fill(11, 2, 8, 39, 2, 8, Blocks.WEATHERED_COPPER);
        p.fill(39, 2, 8, 39, 2, 20, Blocks.WEATHERED_COPPER);
        for (int x : new int[]{11, 18, 25, 32, 39}) p.fill(x, 1, 8, x, 2, 8, Blocks.ANDESITE_WALL);
        lamp(p, 42, 24);
        p.cache(40, 1, 29, SearchableCrates.AMMO_CRATE.get());
    }

    private static void securityYard(Plot p) {
        fence(p, true);
        ArenaArchitecture.inspectionHall(p);
        ArenaArchitecture.gatehouse(p);
        shed(p, 43, 12, 61, 39, Blocks.POLISHED_ANDESITE, Blocks.DEEPSLATE_TILES, false);
        house(p, 5, 4, 15, 11, MASONRY, Blocks.DEEPSLATE_TILES);
        p.fill(30, 1, 10, 36, 1, 10, Blocks.POLISHED_DEEPSLATE_WALL);
        p.fill(35, 1, 14, 35, 2, 33, Blocks.IRON_BARS);
        p.fill(35, 1, 17, 35, 2, 20, Blocks.AIR);
        p.fill(35, 1, 25, 35, 2, 28, Blocks.AIR);
        p.fill(36, 1, 37, 41, 2, 38, Blocks.GRAY_CONCRETE);
        p.fill(4, 1, 42, 15, 2, 43, Blocks.POLISHED_DEEPSLATE);
        container(p, 20, 5, 5, 8, Blocks.GREEN_TERRACOTTA);
        vehicle(p, 52, 5, Blocks.GRAY_TERRACOTTA);
        lamp(p, 33, 11);
        lamp(p, 38, 37);
        p.cache(51, 1, 24, SearchableCrates.AMMO_CRATE.get());
    }

    private static void utilities(Plot p) {
        fence(p, false);
        house(p, 5, 13, 15, 24, MASONRY, Blocks.DEEPSLATE_TILES);
        for (int x : new int[]{22, 30}) {
            p.fill(x, 1, 10, x + 4, 4, 16, Blocks.POLISHED_ANDESITE);
            p.fill(x + 1, 5, 11, x + 1, 7, 15, Blocks.IRON_BARS);
            p.fill(x + 3, 5, 11, x + 3, 7, 15, Blocks.LIGHTNING_ROD);
        }
        p.fill(23, 1, 20, 34, 1, 23, Blocks.EXPOSED_COPPER);
        lamp(p, 32, 23);
    }

    private static void house(Plot p, int x, int z, int ex, int ez, Block wall, Block roof) {
        p.fill(x, 0, z, ex, 0, ez, MASONRY);
        p.walls(x, 1, z, ex, 4, ez, wall);
        p.fill(x + 2, 2, z, x + 3, 3, z, Blocks.GRAY_STAINED_GLASS_PANE);
        p.fill(ex - 3, 2, ez, ex - 2, 3, ez, Blocks.GLASS_PANE);
        int door = (x + ex) / 2;
        p.fill(door, 1, z, door + 1, 3, z, Blocks.AIR);
        for (int column = x - 1; column <= ex + 1; column++) {
            int rise = Math.min(3, Math.min(column - x + 1, ex + 1 - column) / 2);
            p.fill(column, 5 + rise, z - 1, column, 5 + rise, ez + 1, roof);
        }
        p.fill(ex - 2, 5, ez - 2, ex - 1, 8, ez - 1, Blocks.BRICKS);
    }

    private static void shed(Plot p, int x, int z, int ex, int ez, Block wall, Block roof, boolean sideDoor) {
        p.fill(x, 0, z, ex, 0, ez, Blocks.SMOOTH_STONE);
        p.walls(x, 1, z, ex, 6, ez, wall);
        int loading = (x + ex) / 2;
        p.fill(loading - 3, 1, z, loading + 3, 4, z, Blocks.AIR);
        if (sideDoor) {
            int side = (z + ez) / 2;
            p.fill(ex, 1, side - 2, ex, 4, side + 2, Blocks.AIR);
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

    private static void tank(Plot p, int x, int z, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 > radius * radius) continue;
                p.put(x + dx, 7, z + dz, Blocks.SMOOTH_STONE);
                if (d2 >= (radius - 1) * (radius - 1)) {
                    p.fill(x + dx, 1, z + dz, x + dx, 6, z + dz, Blocks.POLISHED_ANDESITE);
                    p.put(x + dx, 5, z + dz, Blocks.LIGHT_GRAY_TERRACOTTA);
                }
            }
        }
        p.fill(x - 1, 8, z - 1, x + 1, 8, z + 1, Blocks.WEATHERED_CUT_COPPER);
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
        private final List<BlockPos> posts = new ArrayList<>();

        Plot(ServerLevel level, RaidDevelopments.Parcel site) {
            this.level = level;
            this.site = site;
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
            Direction direction = switch (facing) {
                case NORTH -> Direction.NORTH;
                case EAST -> Direction.EAST;
                case SOUTH -> Direction.SOUTH;
                case WEST -> Direction.WEST;
            };
            for (int rotation = 0; rotation < site.front().ordinal(); rotation++) direction = direction.getClockWise();
            put(x, y, z, block.defaultBlockState().setValue(StairBlock.FACING, direction));
        }

        void rail(int x, int z) {
            boolean eastWest = site.front() == RaidLayout.Facing.NORTH || site.front() == RaidLayout.Facing.SOUTH;
            put(x, 1, z, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,
                    eastWest ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH));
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
            level.setBlock(cursor, state, Block.UPDATE_CLIENTS);
        }
    }
}

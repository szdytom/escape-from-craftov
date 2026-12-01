package dev.craftov;

import dev.searchablecrates.SearchableCrates;
import dev.craftov.ArenaDevelopments.Plot;
import dev.craftov.RaidLayout.Facing;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

final class ArenaArchitecture {
    private static final Block MASONRY = Blocks.STONE_BRICKS;
    private static final Block TRIM = Blocks.POLISHED_ANDESITE;
    private static final Block PLASTER = Blocks.WHITE_TERRACOTTA;
    private static final Block STEEL = Blocks.POLISHED_DEEPSLATE;
    private static final Block CONCRETE = Blocks.SMOOTH_STONE;
    private static final Block GLASS = Blocks.LIGHT_BLUE_STAINED_GLASS;
    private static final Block PANE = Blocks.GRAY_STAINED_GLASS_PANE;

    static void serviceBuildings(Plot p) {
        lodging(p);
        cornerWorkshop(p);
        rowHouse(p);
    }

    private static void lodging(Plot p) {
        p.fill(3, 0, 10, 14, 0, 22, MASONRY);
        p.walls(3, 1, 10, 14, 7, 22, PLASTER);
        p.walls(3, 1, 10, 14, 1, 22, MASONRY);
        p.walls(3, 4, 10, 14, 4, 22, Blocks.SMOOTH_STONE);
        p.fill(4, 4, 11, 13, 4, 21, Blocks.SPRUCE_PLANKS);
        p.fill(5, 4, 13, 6, 4, 17, Blocks.AIR);
        stairs(p, 5, 0, 14, 4, Blocks.SPRUCE_STAIRS);

        p.fill(8, 0, 8, 11, 0, 9, MASONRY);
        p.fill(8, 1, 10, 10, 3, 10, Blocks.AIR);
        p.fill(8, 1, 22, 10, 2, 22, Blocks.AIR);
        p.fill(7, 4, 7, 11, 4, 9, Blocks.DARK_OAK_PLANKS);
        p.fill(7, 5, 7, 11, 5, 7, Blocks.IRON_BARS);
        p.fill(7, 5, 8, 7, 5, 9, Blocks.IRON_BARS);
        p.fill(11, 5, 8, 11, 5, 9, Blocks.IRON_BARS);
        p.fill(8, 5, 10, 10, 7, 10, Blocks.AIR);
        for (int x : new int[]{5, 12}) {
            p.fill(x, 2, 10, x, 3, 10, PANE);
            p.fill(x, 5, 10, x, 6, 10, PANE);
            p.fill(x, 2, 22, x, 3, 22, PANE);
            p.fill(x, 5, 22, x, 6, 22, PANE);
        }
        p.fill(8, 5, 18, 8, 7, 20, PLASTER);
        p.fill(8, 5, 18, 8, 6, 19, Blocks.AIR);
        p.fill(11, 5, 20, 13, 5, 20, Blocks.BROWN_WOOL);
        p.put(4, 3, 12, Blocks.SEA_LANTERN);
        p.put(12, 5, 13, Blocks.LANTERN);
        pitchedRoof(p, 3, 8, 10, 14, 22, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_STAIRS);
        p.fill(12, 8, 19, 13, 13, 20, Blocks.BRICKS);
        p.cache(12, 5, 19, SearchableCrates.LOOT_CRATE.get());
    }

    private static void cornerWorkshop(Plot p) {
        p.fill(19, 0, 12, 30, 0, 23, TRIM);
        p.walls(19, 1, 12, 30, 5, 23, Blocks.BRICKS);
        p.fill(20, 2, 12, 23, 3, 12, PANE);
        p.fill(26, 2, 12, 29, 3, 12, PANE);
        p.fill(24, 1, 12, 25, 3, 12, Blocks.AIR);
        p.fill(23, 1, 23, 27, 3, 23, Blocks.AIR);
        p.fill(18, 4, 10, 31, 4, 11, Blocks.GREEN_TERRACOTTA);
        for (int x : new int[]{19, 23, 26, 30}) p.fill(x, 1, 11, x, 4, 11, Blocks.DARK_OAK_FENCE);
        p.fill(19, 6, 12, 30, 6, 23, Blocks.GRAY_CONCRETE);
        p.walls(19, 7, 12, 30, 7, 23, Blocks.BRICK_WALL);
        p.fill(23, 6, 16, 26, 6, 19, GLASS);
        p.fill(20, 1, 16, 23, 1, 16, Blocks.SMOOTH_STONE_SLAB);
        p.fill(28, 1, 17, 29, 2, 19, Blocks.BROWN_TERRACOTTA);
        p.put(22, 1, 19, Blocks.CRAFTING_TABLE);
        p.put(24, 2, 20, Blocks.LANTERN);
    }

    private static void rowHouse(Plot p) {
        p.fill(34, 0, 12, 44, 0, 23, Blocks.MUD_BRICKS);
        p.walls(34, 1, 12, 44, 4, 23, Blocks.MUD_BRICKS);
        for (int x : new int[]{34, 39, 44}) {
            p.fill(x, 1, 12, x, 4, 12, Blocks.STRIPPED_DARK_OAK_LOG);
        }
        p.fill(35, 2, 12, 37, 3, 12, PANE);
        p.fill(38, 1, 12, 39, 3, 12, Blocks.AIR);
        p.fill(39, 1, 23, 40, 2, 23, Blocks.AIR);
        p.fill(35, 4, 10, 42, 4, 11, Blocks.DARK_OAK_SLAB);
        p.fill(35, 1, 11, 35, 4, 11, Blocks.DARK_OAK_FENCE);
        p.fill(42, 1, 11, 42, 4, 11, Blocks.DARK_OAK_FENCE);
        pitchedRoof(p, 34, 5, 12, 44, 23, Blocks.BRICKS, Blocks.BRICK_STAIRS);
        p.fill(37, 5, 12, 40, 7, 13, PLASTER);
        p.fill(38, 6, 12, 39, 6, 12, GLASS);
        p.fill(37, 8, 11, 40, 8, 14, Blocks.DEEPSLATE_TILE_SLAB);
        p.fill(42, 1, 20, 43, 1, 21, Blocks.BROWN_WOOL);
        p.put(36, 2, 20, Blocks.LANTERN);
        p.cache(36, 1, 21, SearchableCrates.FOOD_CRATE.get());
    }

    static void distributionBuildings(Plot p) {
        loadingHall(p);
        sortingHall(p);
        linkWalkway(p);
    }

    private static void loadingHall(Plot p) {
        p.fill(4, 0, 10, 28, 0, 43, CONCRETE);
        p.walls(4, 1, 10, 28, 8, 43, Blocks.POLISHED_ANDESITE);
        p.walls(4, 1, 10, 28, 2, 43, Blocks.DEEPSLATE_BRICKS);
        for (int x : new int[]{7, 19}) p.fill(x, 1, 10, x + 5, 5, 10, Blocks.AIR);
        p.fill(13, 1, 43, 17, 4, 43, Blocks.AIR);
        p.fill(28, 1, 25, 28, 4, 30, Blocks.AIR);
        for (int z : new int[]{13, 21, 29, 37, 41}) {
            p.fill(5, 1, z, 5, 8, z, STEEL);
            p.fill(27, 1, z, 27, 8, z, STEEL);
            p.fill(5, 8, z, 27, 8, z, STEEL);
            p.put(16, 7, z, Blocks.SEA_LANTERN);
        }
        for (int start : new int[]{4, 12, 20}) {
            for (int i = 0; i < 8; i++) {
                int x = start + i;
                int roof = 9 + i / 2;
                p.fill(x, roof, 9, x, roof, 44, Blocks.WEATHERED_CUT_COPPER);
                p.fill(x, 9, 10, x, roof - 1, 10, Blocks.POLISHED_ANDESITE);
                p.fill(x, 9, 43, x, roof - 1, 43, Blocks.POLISHED_ANDESITE);
            }
            p.fill(start + 7, 9, 11, start + 7, 11, 42, GLASS);
        }
        p.fill(28, 9, 10, 28, 12, 43, Blocks.POLISHED_ANDESITE);
        p.fill(4, 8, 9, 28, 8, 9, Blocks.OXIDIZED_CUT_COPPER);
        p.fill(7, 1, 24, 9, 3, 33, Blocks.BROWN_TERRACOTTA);
        p.fill(17, 1, 18, 19, 2, 24, Blocks.STRIPPED_SPRUCE_WOOD);
        p.fill(17, 1, 31, 19, 3, 36, Blocks.GRAY_TERRACOTTA);
        p.fill(23, 5, 28, 27, 5, 40, Blocks.SMOOTH_STONE);
        p.fill(22, 6, 28, 22, 6, 40, Blocks.IRON_BARS);
        p.fill(24, 6, 40, 27, 6, 40, Blocks.IRON_BARS);
        stairs(p, 25, 0, 23, 5, Blocks.POLISHED_ANDESITE_STAIRS);
        p.cache(14, 1, 39, SearchableCrates.MATERIAL_CRATE.get());
        p.cache(7, 1, 14, SearchableCrates.FOOD_CRATE.get());
    }

    private static void sortingHall(Plot p) {
        p.fill(49, 0, 17, 70, 0, 44, CONCRETE);
        p.walls(49, 1, 17, 70, 8, 44, Blocks.LIGHT_GRAY_CONCRETE);
        p.walls(49, 1, 17, 70, 1, 44, MASONRY);
        p.fill(56, 1, 17, 63, 5, 17, Blocks.AIR);
        p.fill(49, 1, 26, 49, 4, 30, Blocks.AIR);
        p.fill(58, 1, 44, 63, 4, 44, Blocks.AIR);
        p.fill(48, 9, 16, 71, 9, 45, Blocks.DEEPSLATE_TILES);
        p.fill(55, 9, 19, 64, 9, 42, Blocks.AIR);
        p.walls(55, 10, 18, 64, 12, 43, Blocks.POLISHED_DEEPSLATE);
        p.fill(55, 11, 19, 55, 12, 42, GLASS);
        p.fill(64, 11, 19, 64, 12, 42, GLASS);
        p.fill(54, 13, 17, 65, 13, 44, Blocks.DEEPSLATE_TILES);
        p.fill(56, 14, 19, 63, 14, 42, Blocks.DEEPSLATE_TILE_SLAB);
        for (int z : new int[]{21, 27, 37, 42}) {
            p.fill(68, 2, z, 69, 3, z + 1, Blocks.BROWN_TERRACOTTA);
            p.put(60, 8, z, Blocks.SEA_LANTERN);
        }
        p.fill(50, 5, 25, 56, 5, 42, Blocks.SMOOTH_STONE);
        p.fill(57, 6, 25, 57, 6, 42, Blocks.IRON_BARS);
        stairs(p, 51, 0, 20, 5, Blocks.POLISHED_ANDESITE_STAIRS);
        p.fill(55, 6, 37, 55, 8, 42, Blocks.LIGHT_GRAY_TERRACOTTA);
        p.fill(55, 6, 38, 55, 7, 39, Blocks.AIR);
        p.put(52, 6, 41, Blocks.LANTERN);
        p.cache(54, 6, 40, SearchableCrates.TACTICAL_CRATE.get());
        p.post(52, 6, 38);
    }

    private static void linkWalkway(Plot p) {
        p.fill(25, 5, 33, 52, 5, 35, Blocks.POLISHED_ANDESITE);
        p.fill(28, 6, 33, 28, 8, 35, Blocks.AIR);
        p.fill(49, 6, 33, 49, 8, 35, Blocks.AIR);
        p.fill(27, 7, 32, 50, 7, 32, GLASS);
        p.fill(27, 7, 36, 50, 7, 36, GLASS);
        p.fill(27, 6, 32, 50, 6, 32, STEEL);
        p.fill(27, 6, 36, 50, 6, 36, STEEL);
        p.fill(27, 9, 32, 50, 9, 36, Blocks.DEEPSLATE_TILES);
        for (int x : new int[]{31, 47}) {
            p.fill(x, 1, 32, x, 9, 32, STEEL);
            p.fill(x, 1, 36, x, 9, 36, STEEL);
        }
        p.put(37, 8, 34, Blocks.SEA_LANTERN);
        p.put(43, 8, 34, Blocks.SEA_LANTERN);
    }

    static void inspectionHall(Plot p) {
        p.fill(5, 0, 15, 30, 0, 38, Blocks.POLISHED_ANDESITE);
        p.walls(5, 1, 15, 30, 9, 38, Blocks.DEEPSLATE_BRICKS);
        p.fill(14, 1, 15, 21, 5, 15, Blocks.AIR);
        p.fill(30, 1, 23, 30, 4, 28, Blocks.AIR);
        p.fill(8, 1, 38, 11, 3, 38, Blocks.AIR);
        p.fill(4, 10, 14, 31, 10, 39, Blocks.DEEPSLATE_TILES);
        p.walls(5, 11, 15, 30, 11, 38, Blocks.POLISHED_DEEPSLATE_WALL);
        p.fill(10, 10, 19, 24, 10, 26, GLASS);
        p.fill(18, 11, 32, 27, 11, 36, Blocks.POLISHED_ANDESITE);
        p.fill(21, 12, 33, 25, 12, 35, Blocks.WEATHERED_CUT_COPPER);
        for (int x : new int[]{7, 12, 22, 27}) {
            p.fill(x, 6, 15, x + 1, 8, 15, GLASS);
            p.fill(x, 6, 38, x + 1, 8, 38, PANE);
        }
        p.fill(6, 5, 27, 29, 5, 37, CONCRETE);
        p.fill(6, 6, 27, 6, 6, 37, Blocks.IRON_BARS);
        p.fill(10, 6, 26, 29, 6, 26, Blocks.IRON_BARS);
        stairs(p, 7, 0, 22, 5, Blocks.POLISHED_ANDESITE_STAIRS);
        p.fill(19, 6, 30, 29, 8, 30, Blocks.LIGHT_GRAY_TERRACOTTA);
        p.fill(22, 6, 30, 23, 8, 30, Blocks.AIR);
        p.fill(24, 7, 30, 27, 8, 30, PANE);
        p.fill(27, 6, 34, 28, 7, 37, Blocks.CHISELED_BOOKSHELF);
        p.fill(10, 1, 19, 12, 2, 23, Blocks.POLISHED_DEEPSLATE);
        p.fill(22, 0, 17, 22, 0, 26, Blocks.YELLOW_TERRACOTTA);
        p.put(17, 9, 22, Blocks.SEA_LANTERN);
        p.put(24, 6, 34, Blocks.LANTERN);
        p.cache(25, 6, 35, SearchableCrates.TACTICAL_CRATE.get());
        p.post(16, 6, 29);
    }

    static void gatehouse(Plot p) {
        p.walls(25, 1, 2, 29, 8, 8, Blocks.POLISHED_DEEPSLATE);
        p.fill(26, 1, 8, 27, 3, 8, Blocks.AIR);
        p.fill(26, 1, 2, 27, 3, 2, Blocks.AIR);
        stairs(p, 26, 0, 3, 5, Blocks.POLISHED_ANDESITE_STAIRS);
        p.fill(26, 5, 8, 29, 5, 8, CONCRETE);
        p.fill(28, 5, 5, 44, 5, 7, CONCRETE);
        stairs(p, 43, 0, 3, 5, Blocks.POLISHED_ANDESITE_STAIRS);
        p.fill(43, 5, 8, 44, 5, 8, CONCRETE);
        p.fill(29, 6, 5, 29, 8, 7, Blocks.AIR);
        p.fill(28, 6, 5, 29, 8, 7, Blocks.AIR);
        p.fill(30, 6, 4, 42, 7, 4, PANE);
        p.fill(30, 6, 8, 42, 7, 8, Blocks.IRON_BARS);
        p.fill(24, 9, 1, 45, 9, 9, Blocks.DEEPSLATE_TILES);
        p.fill(40, 1, 3, 41, 8, 3, Blocks.POLISHED_DEEPSLATE);
        p.fill(43, 6, 9, 44, 7, 9, Blocks.IRON_BARS);
        p.put(34, 8, 6, Blocks.SEA_LANTERN);
    }

    static void railwayBuildings(Plot p) {
        p.fill(9, 0, 23, 49, 0, 35, CONCRETE);
        p.walls(13, 1, 25, 43, 5, 35, Blocks.BRICKS);
        p.fill(23, 1, 25, 28, 3, 25, Blocks.AIR);
        p.fill(13, 1, 29, 13, 3, 31, Blocks.AIR);
        p.fill(12, 6, 24, 44, 6, 36, Blocks.DEEPSLATE_TILES);
        p.walls(20, 7, 26, 32, 10, 33, Blocks.BRICKS);
        p.fill(24, 8, 26, 28, 10, 26, PLASTER);
        p.fill(25, 8, 26, 27, 10, 26, Blocks.QUARTZ_BLOCK);
        p.put(26, 9, 26, Blocks.POLISHED_DEEPSLATE);
        p.fill(19, 11, 25, 33, 11, 34, Blocks.DEEPSLATE_TILES);
        p.fill(22, 12, 27, 30, 12, 32, Blocks.DEEPSLATE_TILE_SLAB);
        for (int x : new int[]{10, 17, 24, 31, 38, 45, 51}) {
            p.fill(x, 1, 22, x, 5, 22, STEEL);
            p.fill(x, 5, 22, x, 5, 25, STEEL);
            p.put(x, 4, 23, Blocks.SEA_LANTERN);
        }
        p.fill(8, 5, 21, 52, 5, 23, Blocks.WEATHERED_CUT_COPPER);
        p.fill(8, 6, 24, 52, 6, 25, Blocks.WEATHERED_CUT_COPPER);
        p.fill(16, 1, 32, 22, 1, 32, Blocks.DARK_OAK_SLAB);
        p.fill(30, 1, 29, 35, 1, 30, CONCRETE);
        p.fill(35, 2, 29, 35, 4, 30, PANE);
        p.cache(16, 1, 33, SearchableCrates.AMMO_CRATE.get());
    }

    private static void pitchedRoof(Plot p, int x, int base, int z, int ex, int ez, Block roof, Block stairs) {
        for (int column = x - 1; column <= ex + 1; column++) {
            int height = Math.min(column - x + 1, ex + 1 - column);
            int next = height / 2;
            for (int row = z - 1; row <= ez + 1; row++) {
                if (height % 2 == 1) {
                    p.stair(column, base + next, row, stairs, column < (x + ex) / 2 ? Facing.EAST : Facing.WEST);
                } else {
                    p.put(column, base + next, row, roof);
                }
            }
            p.fill(column, base, z, column, base + next - 1, z, PLASTER);
            p.fill(column, base, ez, column, base + next - 1, ez, PLASTER);
        }
    }

    private static void stairs(Plot p, int x, int y, int z, int rise, Block material) {
        for (int offset = 0; offset < rise; offset++) {
            for (int width = 0; width < 2; width++) {
                p.stair(x + width, y + offset + 1, z + offset, material, Facing.SOUTH);
            }
        }
    }
}

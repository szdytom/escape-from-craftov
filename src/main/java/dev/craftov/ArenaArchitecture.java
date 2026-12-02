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
        p.walls(3, 1, 10, 14, 7, 22, Blocks.SPRUCE_PLANKS);
        p.walls(3, 1, 10, 14, 1, 22, MASONRY);
        p.walls(3, 4, 10, 14, 4, 22, Blocks.SMOOTH_STONE);
        for (int x : new int[]{3, 7, 11, 14}) {
            p.fill(x, 1, 9, x, 7, 9, Blocks.STRIPPED_DARK_OAK_LOG);
            p.put(x, 1, 9, Blocks.POLISHED_ANDESITE);
        }
        p.fill(4, 4, 9, 13, 4, 9, Blocks.DARK_OAK_SLAB);
        p.fill(4, 7, 9, 13, 7, 9, Blocks.DARK_OAK_SLAB);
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
        for (int x : new int[]{10, 13}) {
            for (int z : new int[]{13, 16}) {
                p.put(x, 5, z, Blocks.RED_WOOL);
                p.put(x, 5, z + 1, Blocks.WHITE_WOOL);
            }
            p.put(x, 5, 20, Blocks.BARREL);
        }
        p.fill(4, 1, 18, 4, 1, 20, Blocks.SPRUCE_SLAB);
        p.fill(11, 1, 16, 13, 1, 16, Blocks.SPRUCE_PLANKS);
        p.put(13, 2, 16, Blocks.LANTERN);
        p.put(4, 3, 12, Blocks.SEA_LANTERN);
        p.put(12, 5, 15, Blocks.LANTERN);
        pitchedRoof(p, 3, 8, 10, 14, 22, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_STAIRS);
        p.fill(12, 8, 19, 13, 13, 20, Blocks.BRICKS);
        for (int x : new int[]{3, 14}) {
            int outside = x == 3 ? 2 : 15;
            for (int z : new int[]{10, 16, 22}) {
                p.fill(outside, 1, z, outside, 7, z, Blocks.STRIPPED_DARK_OAK_LOG);
                p.put(outside, 1, z, MASONRY);
            }
            for (int z : new int[]{12, 18}) {
                p.fill(x, 2, z, x, 3, z + 2, PANE);
                p.fill(x, 5, z, x, 6, z + 2, PANE);
                p.fill(outside, 4, z, outside, 4, z + 2, Blocks.DARK_OAK_SLAB);
            }
        }
        p.fill(11, 1, 21, 13, 2, 21, Blocks.BOOKSHELF);
        p.put(9, 3, 16, Blocks.LANTERN);
        p.put(11, 7, 18, Blocks.SEA_LANTERN);
        p.cache(12, 5, 19, SearchableCrates.LOOT_CRATE.get());
    }

    private static void cornerWorkshop(Plot p) {
        p.fill(19, 0, 12, 30, 0, 23, TRIM);
        p.walls(19, 1, 12, 30, 5, 23, Blocks.BRICKS);
        p.fill(20, 2, 12, 23, 3, 12, PANE);
        p.fill(26, 2, 12, 29, 3, 12, PANE);
        p.fill(24, 1, 12, 25, 3, 12, Blocks.AIR);
        p.fill(23, 1, 23, 27, 3, 23, Blocks.AIR);
        p.walls(19, 5, 12, 30, 7, 23, Blocks.BRICKS);
        p.fill(21, 5, 12, 28, 6, 12, GLASS);
        p.fill(30, 5, 15, 30, 6, 20, GLASS);
        for (int x : new int[]{19, 30}) {
            for (int z : new int[]{12, 23}) p.fill(x, 1, z - 1, x, 7, z - 1, TRIM);
        }
        p.fill(19, 4, 10, 30, 4, 11, Blocks.SPRUCE_PLANKS);
        p.fill(20, 4, 9, 29, 4, 9, Blocks.SPRUCE_SLAB);
        p.walls(18, 8, 11, 31, 8, 24, Blocks.SMOOTH_STONE);
        p.fill(19, 8, 12, 30, 8, 23, Blocks.GRAY_CONCRETE);
        p.fill(23, 8, 16, 26, 8, 19, GLASS);
        p.fill(18, 3, 16, 18, 3, 20, Blocks.POLISHED_ANDESITE_SLAB);
        p.fill(19, 2, 16, 19, 3, 20, PANE);
        for (int x : new int[]{20, 29}) {
            p.put(x, 7, 13, Blocks.SEA_LANTERN);
            p.hangingLantern(x, 3, 11);
        }
        p.fill(20, 1, 16, 23, 1, 16, Blocks.SMOOTH_STONE_SLAB);
        p.fill(28, 1, 17, 29, 2, 19, Blocks.BROWN_TERRACOTTA);
        p.put(22, 1, 19, Blocks.CRAFTING_TABLE);
        p.put(23, 1, 19, Blocks.ANVIL);
        p.put(28, 1, 21, Blocks.SMITHING_TABLE);
        p.put(29, 1, 22, Blocks.BARREL);
        p.hangingLantern(22, 5, 17);
        p.hangingLantern(27, 5, 21);
    }

    private static void rowHouse(Plot p) {
        p.fill(34, 0, 12, 44, 0, 23, Blocks.MUD_BRICKS);
        p.walls(34, 1, 12, 44, 4, 23, PLASTER);
        p.walls(34, 1, 12, 44, 1, 23, Blocks.MUD_BRICKS);
        for (int x : new int[]{34, 39, 44}) {
            p.fill(x, 1, 12, x, 4, 12, Blocks.STRIPPED_DARK_OAK_LOG);
        }
        p.fill(35, 2, 12, 37, 3, 12, PANE);
        p.fill(38, 1, 12, 39, 3, 12, Blocks.AIR);
        p.fill(39, 1, 23, 40, 2, 23, Blocks.AIR);
        p.fill(35, 4, 10, 42, 4, 11, Blocks.DARK_OAK_SLAB);
        p.fill(35, 1, 11, 35, 4, 11, Blocks.DARK_OAK_FENCE);
        p.fill(42, 1, 11, 42, 4, 11, Blocks.DARK_OAK_FENCE);
        p.walls(34, 5, 12, 44, 8, 23, PLASTER);
        p.fill(35, 4, 13, 43, 4, 22, Blocks.SPRUCE_PLANKS);
        p.fill(37, 4, 14, 38, 4, 17, Blocks.AIR);
        for (int x : new int[]{35, 40}) {
            p.fill(x, 5, 12, x + 2, 7, 12, GLASS);
            p.fill(x, 5, 11, x + 2, 5, 11, Blocks.SPRUCE_SLAB);
            p.put(x + 1, 6, 11, Blocks.POTTED_POPPY);
        }
        for (int z : new int[]{14, 19}) {
            p.fill(44, 2, z, 44, 3, z + 2, PANE);
            p.fill(44, 6, z, 44, 7, z + 2, PANE);
            p.fill(45, 5, z, 45, 5, z + 2, Blocks.SMOOTH_STONE_SLAB);
        }
        pitchedRoof(p, 34, 9, 12, 44, 23, Blocks.BRICKS, Blocks.BRICK_STAIRS);
        p.fill(35, 5, 18, 38, 7, 18, PLASTER);
        p.fill(37, 5, 18, 38, 6, 18, Blocks.AIR);
        p.put(40, 7, 20, Blocks.LANTERN);
        stairs(p, 37, 0, 14, 4, Blocks.SPRUCE_STAIRS);
        p.fill(39, 5, 18, 42, 5, 18, Blocks.SPRUCE_FENCE);
        p.put(40, 5, 21, Blocks.RED_WOOL);
        p.put(40, 5, 22, Blocks.WHITE_WOOL);
        p.put(41, 5, 22, Blocks.BARREL);
        p.fill(42, 1, 20, 43, 1, 21, Blocks.SPRUCE_PLANKS);
        p.put(43, 2, 21, Blocks.LANTERN);
        p.put(42, 1, 15, Blocks.BOOKSHELF);
        p.put(43, 1, 16, Blocks.FURNACE);
        p.hangingLantern(37, 3, 20);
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
        for (int x : new int[]{6, 14, 22}) {
            p.fill(x, 1, 10, x + 4, 5, 10, Blocks.AIR);
            p.fill(x, 4, 10, x + 4, 7, 10, Blocks.ORANGE_TERRACOTTA);
            p.fill(x, 5, 10, x + 4, 5, 10, Blocks.SMOOTH_STONE);
            p.fill(x - 1, 1, 9, x - 1, 8, 9, TRIM);
            p.fill(x + 5, 1, 9, x + 5, 8, 9, TRIM);
            p.fill(x, 8, 8, x + 4, 8, 9, Blocks.SMOOTH_STONE_SLAB);
            p.put(x - 1, 6, 8, Blocks.LANTERN);
            p.put(x - 1, 1, 8, Blocks.YELLOW_CONCRETE);
            p.fill(x, 0, 4, x, 0, 8, Blocks.WHITE_CONCRETE);
        }
        p.fill(13, 1, 43, 17, 4, 43, Blocks.AIR);
        p.fill(28, 1, 25, 28, 4, 30, Blocks.AIR);
        for (int z : new int[]{13, 21, 29, 37, 41}) {
            p.fill(5, 1, z, 5, 8, z, STEEL);
            p.fill(27, 1, z, 27, 8, z, STEEL);
            p.fill(5, 8, z, 27, 8, z, STEEL);
            p.put(16, 7, z, Blocks.SEA_LANTERN);
        }
        p.fill(3, 9, 9, 29, 9, 44, Blocks.DEEPSLATE_TILES);
        p.walls(3, 10, 9, 29, 10, 44, Blocks.SMOOTH_STONE_SLAB);
        for (int x : new int[]{4, 28}) {
            int outside = x == 4 ? 3 : 29;
            for (int z : new int[]{11, 18, 33, 42}) {
                p.fill(outside, 1, z, outside, 8, z, TRIM);
                p.fill(x, 3, z + 1, x, 5, Math.min(42, z + 4), PANE);
            }
        }
        for (int x : new int[]{10, 20}) {
            p.fill(x, 10, 18, x + 2, 10, 20, Blocks.POLISHED_ANDESITE_SLAB);
        }
        p.fill(7, 1, 24, 9, 3, 33, Blocks.BROWN_TERRACOTTA);
        p.fill(17, 1, 18, 19, 2, 24, Blocks.STRIPPED_SPRUCE_WOOD);
        p.fill(17, 1, 31, 19, 3, 36, Blocks.GRAY_TERRACOTTA);
        for (int z : new int[]{16, 21, 26, 31, 36}) {
            p.put(10, 1, z, Blocks.BARREL);
            p.put(11, 1, z, Blocks.SPRUCE_SLAB);
            p.put(20, 1, z, Blocks.SCAFFOLDING);
            p.put(21, 1, z, Blocks.GRAY_CARPET);
        }
        p.fill(12, 0, 12, 12, 0, 37, Blocks.YELLOW_TERRACOTTA);
        p.fill(16, 0, 12, 16, 0, 37, Blocks.YELLOW_TERRACOTTA);
        p.fill(23, 5, 28, 27, 5, 40, Blocks.SMOOTH_STONE);
        p.fill(22, 6, 28, 22, 6, 40, Blocks.IRON_BARS);
        p.fill(24, 6, 40, 27, 6, 40, Blocks.IRON_BARS);
        stairs(p, 25, 0, 23, 5, Blocks.POLISHED_ANDESITE_STAIRS);
        for (int x : new int[]{10, 18}) {
            p.fill(x, 1, 16, x + 1, 1, 24, Blocks.HOPPER);
            for (int z : new int[]{16, 20, 24}) p.put(x + 1, 2, z, Blocks.BROWN_CARPET);
        }
        for (int z : new int[]{12, 19, 26, 34, 40}) {
            p.fill(5, 8, z, 27, 8, z, STEEL);
            for (int x : new int[]{8, 15, 21}) p.fill(x, 5, z, x, 7, z, Blocks.CHAIN);
            for (int x : new int[]{8, 15, 21}) p.hangingLantern(x, 4, z);
        }
        p.cache(14, 1, 39, SearchableCrates.MATERIAL_CRATE.get());
        p.cache(7, 1, 14, SearchableCrates.FOOD_CRATE.get());
    }

    private static void sortingHall(Plot p) {
        p.fill(49, 0, 17, 70, 0, 44, CONCRETE);
        p.walls(49, 1, 17, 70, 8, 44, Blocks.LIGHT_GRAY_CONCRETE);
        p.walls(49, 1, 17, 70, 1, 44, MASONRY);
        p.walls(49, 4, 17, 70, 4, 44, Blocks.ORANGE_TERRACOTTA);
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
            p.fill(70, 2, z, 70, 8, z, TRIM);
            p.fill(68, 2, z, 69, 3, z + 1, Blocks.BROWN_TERRACOTTA);
            p.put(60, 8, z, Blocks.SEA_LANTERN);
        }
        for (int z : new int[]{21, 37, 42}) p.fill(49, 2, z, 49, 8, z, TRIM);
        for (int z : new int[]{23, 29, 35, 41}) {
            p.fill(59, 1, z, 63, 1, z, Blocks.SMOOTH_STONE_SLAB);
            p.put(60, 1, z, Blocks.BARREL);
            p.put(63, 2, z, Blocks.ORANGE_TERRACOTTA);
        }
        p.put(67, 1, 20, Blocks.CARTOGRAPHY_TABLE);
        p.fill(50, 5, 25, 56, 5, 42, Blocks.SMOOTH_STONE);
        p.fill(57, 6, 25, 57, 6, 42, Blocks.IRON_BARS);
        stairs(p, 51, 0, 20, 5, Blocks.POLISHED_ANDESITE_STAIRS);
        p.fill(55, 6, 37, 55, 8, 42, Blocks.LIGHT_GRAY_TERRACOTTA);
        p.fill(55, 6, 38, 55, 7, 39, Blocks.AIR);
        p.put(52, 6, 41, Blocks.LANTERN);
        for (int z : new int[]{18, 24, 32, 39, 43}) {
            for (int x : new int[]{48, 71}) {
                p.fill(x, 1, z, x, 8, z, TRIM);
                p.put(x, 1, z + 1, Blocks.DEEPSLATE_BRICKS);
            }
        }
        p.fill(50, 4, 16, 55, 4, 16, Blocks.SMOOTH_STONE_SLAB);
        p.fill(64, 4, 16, 69, 4, 16, Blocks.SMOOTH_STONE_SLAB);
        p.fill(51, 2, 17, 54, 3, 17, PANE);
        p.fill(65, 2, 17, 68, 3, 17, PANE);
        for (int z : new int[]{21, 28, 35}) {
            p.fill(57, 1, z, 61, 1, z, Blocks.HOPPER);
            p.put(62, 1, z, Blocks.BARREL);
        }
        for (int z : new int[]{20, 26, 32, 39}) {
            p.fill(49, 8, z, 70, 8, z, STEEL);
            for (int x : new int[]{52, 63, 67}) {
                if (x == 52 && z >= 32) {
                    p.put(x, 5, z, CONCRETE);
                } else {
                    p.fill(x, 5, z, x, 7, z, Blocks.CHAIN);
                }
                p.hangingLantern(x, 4, z);
            }
        }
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
        p.walls(5, 1, 15, 30, 9, 38, Blocks.POLISHED_ANDESITE);
        p.walls(5, 1, 15, 30, 2, 38, Blocks.DEEPSLATE_BRICKS);
        p.fill(14, 1, 15, 21, 5, 15, Blocks.AIR);
        p.fill(30, 1, 23, 30, 4, 28, Blocks.AIR);
        p.fill(8, 1, 38, 11, 3, 38, Blocks.AIR);
        pitchedRoof(p, 5, 10, 15, 30, 38, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_STAIRS);
        for (int z : new int[]{16, 22, 30, 37}) {
            for (int x : new int[]{4, 31}) {
                p.fill(x, 1, z, x, 9, z, TRIM);
                p.put(x, 1, z - 1, Blocks.STONE_BRICKS);
                p.put(x, 8, z - 1, Blocks.CHISELED_STONE_BRICKS);
            }
        }
        for (int z : new int[]{18, 24, 32}) {
            p.fill(5, 2, z, 5, 7, z + 2, PANE);
            p.fill(4, 1, z, 4, 1, z + 2, Blocks.POLISHED_ANDESITE_SLAB);
        }
        for (int x : new int[]{7, 12, 22, 27}) {
            p.fill(x, 6, 15, x + 1, 8, 15, GLASS);
            p.fill(x, 6, 38, x + 1, 8, 38, PANE);
        }
        for (int x : new int[]{5, 9, 13, 22, 26, 30}) {
            p.fill(x, 1, 14, x, 8, 14, Blocks.STONE_BRICKS);
            p.put(x, 9, 14, Blocks.CHISELED_STONE_BRICKS);
        }
        for (int x = 9; x <= 26; x++) {
            int height = 10 + Math.min(x - 9, 26 - x) / 2;
            p.fill(x, 10, 14, x, height, 14, Blocks.STONE_BRICKS);
            p.stair(x, height + 1, 14, Blocks.DEEPSLATE_TILE_STAIRS, x < 17 ? Facing.EAST : Facing.WEST);
        }
        p.fill(14, 6, 14, 21, 6, 14, Blocks.POLISHED_ANDESITE_SLAB);
        p.fill(11, 9, 13, 24, 9, 14, Blocks.SMOOTH_STONE_SLAB);
        p.fill(13, 8, 14, 22, 8, 14, TRIM);
        for (int z : new int[]{19, 24, 32, 36}) {
            p.put(17, 0, z, Blocks.OCHRE_FROGLIGHT);
            p.fill(6, 9, z, 29, 9, z, STEEL);
            p.hangingLantern(9, 8, z);
            p.hangingLantern(26, 8, z);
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
        p.fill(13, 0, 17, 13, 0, 26, Blocks.YELLOW_TERRACOTTA);
        for (int z : new int[]{18, 23, 27}) {
            p.hangingLantern(17, 9, z);
            p.put(25, 1, z, Blocks.BARREL);
        }
        p.put(24, 1, 20, Blocks.CARTOGRAPHY_TABLE);
        p.put(27, 6, 33, Blocks.LECTERN);
        p.put(17, 9, 22, Blocks.SEA_LANTERN);
        p.put(24, 6, 34, Blocks.LANTERN);
        p.cache(25, 6, 35, SearchableCrates.TACTICAL_CRATE.get());
        p.post(16, 6, 29);
    }

    static void gatehouse(Plot p) {
        // The low gate office and the glazed guard booth flank the vehicle entrance.
        p.fill(19, 0, 2, 29, 0, 10, CONCRETE);
        p.walls(19, 1, 2, 29, 4, 10, TRIM);
        p.fill(21, 2, 2, 27, 3, 2, GLASS);
        p.fill(29, 2, 4, 29, 3, 7, GLASS);
        p.fill(25, 1, 10, 27, 3, 10, Blocks.AIR);
        p.fill(18, 5, 1, 30, 5, 11, Blocks.DEEPSLATE_TILE_SLAB);
        p.fill(20, 1, 4, 24, 1, 4, Blocks.SPRUCE_PLANKS);
        p.put(21, 2, 4, Blocks.LANTERN);
        p.put(23, 2, 4, Blocks.LECTERN);
        p.fill(20, 1, 9, 22, 2, 9, Blocks.BOOKSHELF);
        p.fill(19, 1, 1, 24, 1, 1, Blocks.OAK_LEAVES);
        p.fill(40, 0, 2, 46, 0, 8, CONCRETE);
        p.walls(40, 1, 2, 46, 3, 8, TRIM);
        p.fill(41, 2, 2, 45, 3, 2, GLASS);
        p.fill(40, 2, 3, 40, 3, 6, GLASS);
        p.fill(42, 1, 8, 44, 3, 8, Blocks.AIR);
        p.fill(39, 4, 1, 47, 4, 9, Blocks.DEEPSLATE_TILE_SLAB);
        p.put(45, 1, 6, Blocks.CARTOGRAPHY_TABLE);
        p.put(45, 2, 6, Blocks.LANTERN);
        p.fill(38, 1, 4, 38, 3, 4, Blocks.SMOOTH_STONE);
        for (int x = 34; x <= 38; x++) {
            p.put(x, 2, 4, x % 2 == 0 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE);
        }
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

"""Fixed buildings and yards for three Cargo Yard parcels."""

MASONRY = "stone_bricks"
TRIM = "polished_andesite"
PLASTER = "white_terracotta"
STEEL = "polished_deepslate"
CONCRETE = "smooth_stone"
GLASS = "light_blue_stained_glass"
PANE = "gray_stained_glass_pane"
TIMBER = "stripped_spruce_wood"


def lodging(s):
    s.box(3, 0, 10, 14, 0, 22, MASONRY)
    walls(s, 3, 1, 10, 14, 7, 22, "spruce_planks")
    walls(s, 3, 1, 10, 14, 1, 22, MASONRY)
    walls(s, 3, 4, 10, 14, 4, 22, "smooth_stone")
    for x in (3, 7, 11, 14):
        s.box(x, 1, 9, x, 7, 9, "stripped_dark_oak_log")
        s.block(x, 1, 9, "polished_andesite")
    s.box(4, 4, 9, 13, 4, 9, "dark_oak_slab")
    s.box(4, 7, 9, 13, 7, 9, "dark_oak_slab")
    s.box(4, 4, 11, 13, 4, 21, "spruce_planks")
    s.box(5, 4, 13, 6, 4, 17, "air")
    stairs(s, 5, 0, 14, 4, "spruce_stairs")

    s.box(8, 0, 8, 11, 0, 9, MASONRY)
    s.box(8, 1, 10, 10, 3, 10, "air")
    s.box(8, 1, 22, 10, 2, 22, "air")
    s.box(7, 4, 7, 11, 4, 9, "dark_oak_planks")
    s.box(7, 5, 7, 11, 5, 7, "iron_bars")
    s.box(7, 5, 8, 7, 5, 9, "iron_bars")
    s.box(11, 5, 8, 11, 5, 9, "iron_bars")
    s.box(8, 5, 10, 10, 7, 10, "air")
    for x in (5, 12):
        s.box(x, 2, 10, x, 3, 10, PANE)
        s.box(x, 5, 10, x, 6, 10, PANE)
        s.box(x, 2, 22, x, 3, 22, PANE)
        s.box(x, 5, 22, x, 6, 22, PANE)
    s.box(8, 5, 18, 8, 7, 20, PLASTER)
    s.box(8, 5, 18, 8, 6, 19, "air")
    for x in (10, 13):
        for z in (13, 16):
            s.block(x, 5, z, "red_wool")
            s.block(x, 5, z + 1, "white_wool")
        s.block(x, 5, 20, "barrel")
    s.box(4, 1, 18, 4, 1, 20, "spruce_slab")
    s.box(11, 1, 16, 13, 1, 16, "spruce_planks")
    s.block(13, 2, 16, "lantern")
    s.block(4, 3, 12, "sea_lantern")
    s.block(12, 5, 15, "lantern")
    roof(s, 3, 8, 10, 14, 22, "deepslate_tiles", "deepslate_tile_stairs")
    s.box(12, 8, 19, 13, 13, 20, "bricks")
    for x in (3, 14):
        outside = 2 if x == 3 else 15
        for z in (10, 16, 22):
            s.box(outside, 1, z, outside, 7, z, "stripped_dark_oak_log")
            s.block(outside, 1, z, MASONRY)
        for z in (12, 18):
            s.box(x, 2, z, x, 3, z + 2, PANE)
            s.box(x, 5, z, x, 6, z + 2, PANE)
            s.box(outside, 4, z, outside, 4, z + 2, "dark_oak_slab")
    s.box(11, 1, 21, 13, 2, 21, "bookshelf")
    s.block(9, 3, 16, "lantern")
    s.block(11, 7, 18, "sea_lantern")


def corner_workshop(s):
    s.box(19, 0, 12, 30, 0, 23, TRIM)
    walls(s, 19, 1, 12, 30, 5, 23, "bricks")
    s.box(20, 2, 12, 23, 3, 12, PANE)
    s.box(26, 2, 12, 29, 3, 12, PANE)
    s.box(24, 1, 12, 25, 3, 12, "air")
    s.box(23, 1, 23, 27, 3, 23, "air")
    walls(s, 19, 5, 12, 30, 7, 23, "bricks")
    s.box(21, 5, 12, 28, 6, 12, GLASS)
    s.box(30, 5, 15, 30, 6, 20, GLASS)
    for x in (19, 30):
        for z in (12, 23):
            s.box(x, 1, z - 1, x, 7, z - 1, TRIM)
    s.box(19, 4, 10, 30, 4, 11, "spruce_planks")
    s.box(20, 4, 9, 29, 4, 9, "spruce_slab")
    walls(s, 18, 8, 11, 31, 8, 24, "smooth_stone")
    s.box(19, 8, 12, 30, 8, 23, "gray_concrete")
    s.box(23, 8, 16, 26, 8, 19, GLASS)
    s.box(18, 3, 16, 18, 3, 20, "polished_andesite_slab")
    s.box(19, 2, 16, 19, 3, 20, PANE)
    for x in (20, 29):
        s.block(x, 7, 13, "sea_lantern")
        hanging_lantern(s, x, 3, 11)
    s.box(20, 1, 16, 23, 1, 16, "smooth_stone_slab")
    s.box(28, 1, 17, 29, 2, 19, "brown_terracotta")
    s.block(22, 1, 19, "crafting_table")
    s.block(23, 1, 19, "anvil")
    s.block(28, 1, 21, "smithing_table")
    s.block(29, 1, 22, "barrel")
    hanging_lantern(s, 22, 5, 17)
    hanging_lantern(s, 27, 5, 21)


def row_house(s):
    s.box(34, 0, 12, 44, 0, 23, "mud_bricks")
    walls(s, 34, 1, 12, 44, 4, 23, PLASTER)
    walls(s, 34, 1, 12, 44, 1, 23, "mud_bricks")
    for x in (34, 39, 44):
        s.box(x, 1, 12, x, 4, 12, "stripped_dark_oak_log")
    s.box(35, 2, 12, 37, 3, 12, PANE)
    s.box(38, 1, 12, 39, 3, 12, "air")
    s.box(39, 1, 23, 40, 2, 23, "air")
    s.box(35, 4, 10, 42, 4, 11, "dark_oak_slab")
    s.box(35, 1, 11, 35, 4, 11, "dark_oak_fence")
    s.box(42, 1, 11, 42, 4, 11, "dark_oak_fence")
    walls(s, 34, 5, 12, 44, 8, 23, PLASTER)
    s.box(35, 4, 13, 43, 4, 22, "spruce_planks")
    s.box(37, 4, 14, 38, 4, 17, "air")
    for x in (35, 40):
        s.box(x, 5, 12, x + 2, 7, 12, GLASS)
        s.box(x, 5, 11, x + 2, 5, 11, "spruce_slab")
        s.block(x + 1, 6, 11, "potted_poppy")
    for z in (14, 19):
        s.box(44, 2, z, 44, 3, z + 2, PANE)
        s.box(44, 6, z, 44, 7, z + 2, PANE)
        s.box(45, 5, z, 45, 5, z + 2, "smooth_stone_slab")
    roof(s, 34, 9, 12, 44, 23, "bricks", "brick_stairs")
    s.box(35, 5, 18, 38, 7, 18, PLASTER)
    s.box(37, 5, 18, 38, 6, 18, "air")
    s.block(40, 7, 20, "lantern")
    stairs(s, 37, 0, 14, 4, "spruce_stairs")
    s.box(39, 5, 18, 42, 5, 18, "spruce_fence")
    s.block(40, 5, 21, "red_wool")
    s.block(40, 5, 22, "white_wool")
    s.block(41, 5, 22, "barrel")
    s.box(42, 1, 20, 43, 1, 21, "spruce_planks")
    s.block(43, 2, 21, "lantern")
    s.block(42, 1, 15, "bookshelf")
    s.block(43, 1, 16, "furnace")
    hanging_lantern(s, 37, 3, 20)


def loading_hall(s):
    s.box(4, 0, 10, 28, 0, 43, CONCRETE)
    walls(s, 4, 1, 10, 28, 8, 43, "polished_andesite")
    walls(s, 4, 1, 10, 28, 2, 43, "deepslate_bricks")
    for x in (6, 14, 22):
        s.box(x, 1, 10, x + 4, 5, 10, "air")
        s.box(x, 4, 10, x + 4, 7, 10, "orange_terracotta")
        s.box(x, 5, 10, x + 4, 5, 10, "smooth_stone")
        s.box(x - 1, 1, 9, x - 1, 8, 9, TRIM)
        s.box(x + 5, 1, 9, x + 5, 8, 9, TRIM)
        s.box(x, 8, 8, x + 4, 8, 9, "smooth_stone_slab")
        s.block(x - 1, 6, 8, "lantern")
        s.block(x - 1, 1, 8, "yellow_concrete")
        s.box(x, 0, 4, x, 0, 8, "white_concrete")
    s.box(13, 1, 43, 17, 4, 43, "air")
    s.box(28, 1, 25, 28, 4, 30, "air")
    for z in (13, 21, 29, 37, 41):
        s.box(5, 1, z, 5, 8, z, STEEL)
        s.box(27, 1, z, 27, 8, z, STEEL)
        s.box(5, 8, z, 27, 8, z, STEEL)
        s.block(16, 7, z, "sea_lantern")
    s.box(3, 9, 9, 29, 9, 44, "deepslate_tiles")
    walls(s, 3, 10, 9, 29, 10, 44, "smooth_stone_slab")
    for x in (4, 28):
        outside = 3 if x == 4 else 29
        for z in (11, 18, 33, 42):
            s.box(outside, 1, z, outside, 8, z, TRIM)
            s.box(x, 3, z + 1, x, 5, min(42, z + 4), PANE)
    for x in (10, 20):
        s.box(x, 10, 18, x + 2, 10, 20, "polished_andesite_slab")
    s.box(7, 1, 24, 9, 3, 33, "brown_terracotta")
    s.box(17, 1, 18, 19, 2, 24, "stripped_spruce_wood")
    s.box(17, 1, 31, 19, 3, 36, "gray_terracotta")
    for z in (16, 21, 26, 31, 36):
        s.block(10, 1, z, "barrel")
        s.block(11, 1, z, "spruce_slab")
        s.block(20, 1, z, "scaffolding")
        s.block(21, 1, z, "gray_carpet")
    s.box(12, 0, 12, 12, 0, 37, "yellow_terracotta")
    s.box(16, 0, 12, 16, 0, 37, "yellow_terracotta")
    s.box(23, 5, 28, 27, 5, 40, "smooth_stone")
    s.box(22, 6, 28, 22, 6, 40, "iron_bars")
    s.box(24, 6, 40, 27, 6, 40, "iron_bars")
    stairs(s, 25, 0, 23, 5, "polished_andesite_stairs")
    for x in (10, 18):
        s.box(x, 1, 16, x + 1, 1, 24, "hopper")
        for z in (16, 20, 24):
            s.block(x + 1, 2, z, "brown_carpet")
    for z in (12, 19, 26, 34, 40):
        s.box(5, 8, z, 27, 8, z, STEEL)
        for x in (8, 15, 21):
            s.box(x, 5, z, x, 7, z, "chain")
        for x in (8, 15, 21):
            hanging_lantern(s, x, 4, z)


def sorting_hall(s):
    s.box(49, 0, 17, 70, 0, 44, CONCRETE)
    walls(s, 49, 1, 17, 70, 8, 44, "light_gray_concrete")
    walls(s, 49, 1, 17, 70, 1, 44, MASONRY)
    walls(s, 49, 4, 17, 70, 4, 44, "orange_terracotta")
    s.box(56, 1, 17, 63, 5, 17, "air")
    s.box(49, 1, 26, 49, 4, 30, "air")
    s.box(58, 1, 44, 63, 4, 44, "air")
    s.box(48, 9, 16, 71, 9, 45, "deepslate_tiles")
    s.box(55, 9, 19, 64, 9, 42, "air")
    walls(s, 55, 10, 18, 64, 12, 43, "polished_deepslate")
    s.box(55, 11, 19, 55, 12, 42, GLASS)
    s.box(64, 11, 19, 64, 12, 42, GLASS)
    s.box(54, 13, 17, 65, 13, 44, "deepslate_tiles")
    s.box(56, 14, 19, 63, 14, 42, "deepslate_tile_slab")
    for z in (21, 27, 37, 42):
        s.box(70, 2, z, 70, 8, z, TRIM)
        s.box(68, 2, z, 69, 3, z + 1, "brown_terracotta")
        s.block(60, 8, z, "sea_lantern")
    for z in (21, 37, 42):
        s.box(49, 2, z, 49, 8, z, TRIM)
    for z in (23, 29, 35, 41):
        s.box(59, 1, z, 63, 1, z, "smooth_stone_slab")
        s.block(60, 1, z, "barrel")
        s.block(63, 2, z, "orange_terracotta")
    s.block(67, 1, 20, "cartography_table")
    s.box(50, 5, 25, 56, 5, 42, "smooth_stone")
    s.box(57, 6, 25, 57, 6, 42, "iron_bars")
    stairs(s, 51, 0, 20, 5, "polished_andesite_stairs")
    s.box(55, 6, 37, 55, 8, 42, "light_gray_terracotta")
    s.box(55, 6, 38, 55, 7, 39, "air")
    s.block(52, 6, 41, "lantern")
    for z in (18, 24, 32, 39, 43):
        for x in (48, 71):
            s.box(x, 1, z, x, 8, z, TRIM)
            s.block(x, 1, z + 1, "deepslate_bricks")
    s.box(50, 4, 16, 55, 4, 16, "smooth_stone_slab")
    s.box(64, 4, 16, 69, 4, 16, "smooth_stone_slab")
    s.box(51, 2, 17, 54, 3, 17, PANE)
    s.box(65, 2, 17, 68, 3, 17, PANE)
    for z in (21, 28, 35):
        s.box(57, 1, z, 61, 1, z, "hopper")
        s.block(62, 1, z, "barrel")
    for z in (20, 26, 32, 39):
        s.box(49, 8, z, 70, 8, z, STEEL)
        for x in (52, 63, 67):
            if x == 52 and z >= 32:
                s.block(x, 5, z, CONCRETE)
            else:
                s.box(x, 5, z, x, 7, z, "chain")
            hanging_lantern(s, x, 4, z)


def link_walkway(s):
    s.box(25, 5, 33, 52, 5, 35, "polished_andesite")
    s.box(28, 6, 33, 28, 8, 35, "air")
    s.box(49, 6, 33, 49, 8, 35, "air")
    s.box(27, 7, 32, 50, 7, 32, GLASS)
    s.box(27, 7, 36, 50, 7, 36, GLASS)
    s.box(27, 6, 32, 50, 6, 32, STEEL)
    s.box(27, 6, 36, 50, 6, 36, STEEL)
    s.box(27, 9, 32, 50, 9, 36, "deepslate_tiles")
    for x in (31, 47):
        s.box(x, 1, 32, x, 9, 32, STEEL)
        s.box(x, 1, 36, x, 9, 36, STEEL)
    s.block(37, 8, 34, "sea_lantern")
    s.block(43, 8, 34, "sea_lantern")


def inspection_hall(s):
    s.box(5, 0, 15, 30, 0, 38, "polished_andesite")
    walls(s, 5, 1, 15, 30, 9, 38, "polished_andesite")
    walls(s, 5, 1, 15, 30, 2, 38, "deepslate_bricks")
    s.box(14, 1, 15, 21, 5, 15, "air")
    s.box(30, 1, 23, 30, 4, 28, "air")
    s.box(8, 1, 38, 11, 3, 38, "air")
    roof(s, 5, 10, 15, 30, 38, "deepslate_tiles", "deepslate_tile_stairs")
    for z in (16, 22, 30, 37):
        for x in (4, 31):
            s.box(x, 1, z, x, 9, z, TRIM)
            s.block(x, 1, z - 1, "stone_bricks")
            s.block(x, 8, z - 1, "chiseled_stone_bricks")
    for z in (18, 24, 32):
        s.box(5, 2, z, 5, 7, z + 2, PANE)
        s.box(4, 1, z, 4, 1, z + 2, "polished_andesite_slab")
    for x in (7, 12, 22, 27):
        s.box(x, 6, 15, x + 1, 8, 15, GLASS)
        s.box(x, 6, 38, x + 1, 8, 38, PANE)
    for x in (5, 9, 13, 22, 26, 30):
        s.box(x, 1, 14, x, 8, 14, "stone_bricks")
        s.block(x, 9, 14, "chiseled_stone_bricks")
    for x in range(9, 27):
        height = 10 + min(x - 9, 26 - x) // 2
        s.box(x, 10, 14, x, height, 14, "stone_bricks")
        stair(s, x, height + 1, 14, "deepslate_tile_stairs", "east" if x < 17 else "west")
    s.box(14, 6, 14, 21, 6, 14, "polished_andesite_slab")
    s.box(11, 9, 13, 24, 9, 14, "smooth_stone_slab")
    s.box(13, 8, 14, 22, 8, 14, TRIM)
    for z in (19, 24, 32, 36):
        s.block(17, 0, z, "ochre_froglight")
        s.box(6, 9, z, 29, 9, z, STEEL)
        hanging_lantern(s, 9, 8, z)
        hanging_lantern(s, 26, 8, z)
    s.box(6, 5, 27, 29, 5, 37, CONCRETE)
    s.box(6, 6, 27, 6, 6, 37, "iron_bars")
    s.box(10, 6, 26, 29, 6, 26, "iron_bars")
    stairs(s, 7, 0, 22, 5, "polished_andesite_stairs")
    s.box(19, 6, 30, 29, 8, 30, "light_gray_terracotta")
    s.box(22, 6, 30, 23, 8, 30, "air")
    s.box(24, 7, 30, 27, 8, 30, PANE)
    s.box(27, 6, 34, 28, 7, 37, "chiseled_bookshelf")
    s.box(10, 1, 19, 12, 2, 23, "polished_deepslate")
    s.box(22, 0, 17, 22, 0, 26, "yellow_terracotta")
    s.box(13, 0, 17, 13, 0, 26, "yellow_terracotta")
    for z in (18, 23, 27):
        hanging_lantern(s, 17, 9, z)
        s.block(25, 1, z, "barrel")
    s.block(24, 1, 20, "cartography_table")
    s.block(27, 6, 33, "lectern")
    s.block(17, 9, 22, "sea_lantern")
    s.block(24, 6, 34, "lantern")


def gatehouse(s):
    # The low gate office and the glazed guard booth flank the vehicle entrance.
    s.box(19, 0, 2, 29, 0, 10, CONCRETE)
    walls(s, 19, 1, 2, 29, 4, 10, TRIM)
    s.box(21, 2, 2, 27, 3, 2, GLASS)
    s.box(29, 2, 4, 29, 3, 7, GLASS)
    s.box(25, 1, 10, 27, 3, 10, "air")
    s.box(18, 5, 1, 30, 5, 11, "deepslate_tile_slab")
    s.box(20, 1, 4, 24, 1, 4, "spruce_planks")
    s.block(21, 2, 4, "lantern")
    s.block(23, 2, 4, "lectern")
    s.box(20, 1, 9, 22, 2, 9, "bookshelf")
    s.box(19, 1, 1, 24, 1, 1, "oak_leaves")
    s.box(40, 0, 2, 46, 0, 8, CONCRETE)
    walls(s, 40, 1, 2, 46, 3, 8, TRIM)
    s.box(41, 2, 2, 45, 3, 2, GLASS)
    s.box(40, 2, 3, 40, 3, 6, GLASS)
    s.box(42, 1, 8, 44, 3, 8, "air")
    s.box(39, 4, 1, 47, 4, 9, "deepslate_tile_slab")
    s.block(45, 1, 6, "cartography_table")
    s.block(45, 2, 6, "lantern")
    s.box(38, 1, 4, 38, 3, 4, "smooth_stone")
    for x in range(34, 39):
        s.block(x, 2, 4, "red_concrete" if x % 2 == 0 else "white_concrete")


def roof(s, x, base, z, ex, ez, roof, stairs):
    for column in range(x - 1, ex + 2):
        height = min(column - x + 1, ex + 1 - column)
        rise = height // 2
        for row in range(z - 1, ez + 2):
            if height % 2 == 1:
                stair(s, column, base + rise, row, stairs, "east" if column < (x + ex) // 2 else "west")
            else:
                s.block(column, base + rise, row, roof)
        s.box(column, base, z, column, base + rise - 1, z, PLASTER)
        s.box(column, base, ez, column, base + rise - 1, ez, PLASTER)


def stairs(s, x, y, z, rise, material):
    for offset in range(rise):
        for width in range(2):
            stair(s, x + width, y + offset + 1, z + offset, material, "south")
def service_row(s):
    s.box(1, 0, 1, 46, 0, 8, "andesite")
    s.box(1, 0, 26, 46, 0, 30, "gravel")
    lodging(s)
    corner_workshop(s)
    row_house(s)
    s.box(2, 1, 24, 13, 1, 24, "mossy_cobblestone_wall")
    s.box(19, 1, 24, 29, 1, 24, "oak_fence")
    s.box(34, 1, 25, 45, 1, 25, "mossy_cobblestone_wall")
    s.box(2, 0, 6, 45, 0, 11, "stone_bricks")
    for x in (4, 13, 20, 29, 36, 43):
        s.block(x, 1, 8, "barrel")
        s.block(x, 2, 8, "potted_fern")
    lamp(s, 18, 8)
    lamp(s, 32, 8)


def distribution(s):
    fence(s, False)
    loading_hall(s)
    sorting_hall(s)
    link_walkway(s)
    house(s, 59, 4, 69, 11, "bricks", "mud_bricks")
    s.box(60, 1, 9, 64, 1, 9, "spruce_slab")
    s.block(64, 1, 9, "cartography_table")
    s.block(60, 1, 10, "bookshelf")
    s.block(67, 1, 10, "barrel")
    s.box(30, 0, 7, 30, 0, 37, "yellow_terracotta")
    s.box(46, 0, 13, 46, 0, 44, "yellow_terracotta")
    for z in (12, 26, 40):
        container(s, 33, z, 4, 8, "orange_terracotta" if z == 26 else "cyan_terracotta")
    container(s, 40, 27, 4, 10, "blue_terracotta")
    container(s, 40, 39, 4, 8, "terracotta")
    s.box(59, 5, 4, 69, 5, 11, "bricks")
    s.box(58, 6, 3, 70, 6, 12, "smooth_stone_slab")
    s.box(58, 7, 3, 70, 10, 12, "air")
    s.box(60, 2, 4, 62, 3, 4, "glass")
    s.box(66, 2, 4, 68, 3, 4, "glass")
    s.box(63, 1, 4, 65, 3, 4, "air")
    s.box(63, 4, 2, 65, 4, 3, "smooth_stone_slab")
    hanging_lantern(s, 64, 3, 3)
    s.block(61, 2, 9, "lantern")
    s.box(67, 1, 3, 69, 1, 3, "oak_leaves")
    lamp(s, 39, 19)
    lamp(s, 31, 11)
    lamp(s, 46, 35)


def security_yard(s):
    fence(s, True)
    inspection_hall(s)
    gatehouse(s)
    shed(s, 43, 12, 61, 39, "polished_andesite", "deepslate_tiles")
    # Open the vehicle shed toward the inspection lane. Retain the rear supply wall and the service benches.
    s.box(44, 1, 12, 60, 5, 12, "air")
    s.box(43, 1, 14, 43, 5, 36, "air")
    for z in (13, 21, 29, 37):
        s.box(43, 1, z, 43, 6, z, "polished_andesite")
        stair(s, 43, 1, z - 1, "stone_brick_stairs", "south")
        hanging_lantern(s, 44, 5, z + 1)
    s.box(5, 0, 4, 16, 0, 12, "smooth_stone")
    s.box(6, 1, 5, 6, 1, 11, "oak_leaves")
    s.box(45, 6, 18, 60, 6, 18, "polished_deepslate")
    for x in (48, 54, 59):
        hanging_lantern(s, x, 5, 18)
    s.box(58, 1, 20, 58, 2, 28, "barrel")
    s.block(47, 1, 35, "smithing_table")
    for x in (47, 51, 55, 59):
        s.box(x, 0, 4, x, 0, 9, "white_concrete")
    s.box(31, 0, 3, 33, 0, 13, "gray_concrete")
    s.box(35, 1, 14, 35, 2, 33, "iron_bars")
    s.box(35, 1, 17, 35, 2, 20, "air")
    s.box(35, 1, 25, 35, 2, 28, "air")
    s.box(36, 1, 37, 41, 2, 38, "gray_concrete")
    s.box(4, 1, 42, 15, 2, 43, "polished_deepslate")
    s.box(20, 0, 10, 27, 0, 13, "stone_bricks")
    vehicle(s, 52, 5, "gray_terracotta")
    lamp(s, 33, 11)
    lamp(s, 38, 37)


def house(s, x, z, ex, ez, wall, roof):
    s.box(x, 0, z, ex, 0, ez, MASONRY)
    walls(s, x, 1, z, ex, 4, ez, wall)
    walls(s, x, 1, z, ex, 1, ez, MASONRY)
    for column in (x, ex):
        for row in (z, ez):
            s.box(column, 2, row, column, 4, row, "polished_andesite")
    s.box(x + 2, 2, z, x + 3, 3, z, "gray_stained_glass_pane")
    s.box(ex - 3, 2, ez, ex - 2, 3, ez, "glass_pane")
    door = (x + ex) // 2
    s.box(door, 1, z, door + 1, 3, z, "air")
    for column in range(x - 1, ex + 2):
        rise = min(3, min(column - x + 1, ex + 1 - column) // 2)
        s.box(column, 5 + rise, z - 1, column, 5 + rise, ez + 1, roof)
        s.box(column, 5, z, column, 4 + rise, z, wall)
        s.box(column, 5, ez, column, 4 + rise, ez, wall)
    s.box(ex - 2, 5, ez - 2, ex - 1, 8, ez - 1, "bricks")
    beam = (z + ez) // 2
    s.box(x + 1, 4, beam, ex - 1, 4, beam, TIMBER)
    hanging_lantern(s, door, 3, beam)


def shed(s, x, z, ex, ez, wall, roof):
    s.box(x, 0, z, ex, 0, ez, "smooth_stone")
    walls(s, x, 1, z, ex, 6, ez, wall)
    loading = (x + ex) // 2
    s.box(loading - 3, 1, z, loading + 3, 4, z, "air")
    s.box(x, 5, z - 1, ex, 5, z - 1, "polished_andesite_slab")
    for column in (x, loading - 4, loading + 4, ex):
        s.box(column, 2, z - 1, column, 6, z - 1, "stone_bricks")
        s.block(column, 1, z - 1, "polished_deepslate")
    s.box(x + 2, 4, z, loading - 5, 5, z, "gray_stained_glass_pane")
    s.box(loading + 5, 4, ez, ex - 2, 5, ez, "gray_stained_glass_pane")
    for column in range(x - 1, ex + 2):
        height = 7 + min(5, min(column - x + 1, ex + 1 - column) // 3)
        s.box(column, height, z - 1, column, height, ez + 1, roof)
        if height > 8 and column % 7 == 0:
            s.box(column, height, z + 3, column, height, ez - 3, "light_gray_stained_glass")
    for aisle in range(x + 3, ex - 4, 7):
        s.box(aisle, 1, z + 6, aisle + 1, 2, min(ez - 7, z + 13), TIMBER)
        if ez - z >= 20:
            s.box(aisle, 1, ez - 10, aisle + 1, 3, ez - 6, "brown_terracotta")
    for row in range(z + 3, ez, 6):
        s.box(x + 1, 6, row, ex - 1, 6, row, "polished_deepslate")
        hanging_lantern(s, loading - 4, 5, row)
        hanging_lantern(s, loading + 4, 5, row)


def fence(s, secure):
    ex = s.size[0] - 2
    ez = s.size[2] - 2
    gate = s.size[0] // 2
    barrier = "deepslate_bricks" if secure else MASONRY
    walls(s, 1, 1, 1, ex, 1, ez, barrier)
    walls(s, 1, 2, 1, ex, 4 if secure else 3, ez, "iron_bars")
    s.box(gate - 3, 1, 1, gate + 3, 4, 1, "air")
    s.box(gate - 5, 1, 0, gate - 4, 4, 2, barrier)
    s.box(gate + 4, 1, 0, gate + 5, 4, 2, barrier)
    if secure:
        # A blocked maintenance opening is an alternate way into the yard for squads carrying TNT.
        access = ez - 8
        s.box(ex, 1, access - 1, ex, 4, access + 1, "bricks")


def container(s, x, z, w, d, shell):
    s.box(x, 1, z, x + w - 1, 3, z + d - 1, shell)
    s.box(x + 1, 3, z, x + w - 2, 3, z + d - 1, "gray_concrete")
    s.box(x + 1, 1, z, x + w - 2, 2, z, "polished_andesite")


def vehicle(s, x, z, color):
    s.box(x, 1, z, x + 2, 2, z + 4, color)
    s.box(x, 3, z + 1, x + 2, 3, z + 3, color)
    s.box(x, 2, z, x + 2, 2, z, "gray_stained_glass")
    s.block(x, 1, z + 1, "black_concrete")
    s.block(x + 2, 1, z + 1, "black_concrete")
    s.block(x, 1, z + 4, "black_concrete")
    s.block(x + 2, 1, z + 4, "black_concrete")


def lamp(s, x, z):
    s.box(x, 1, z, x, 5, z, "andesite_wall")
    s.block(x, 6, z, "sea_lantern")


def walls(s, x, low, z, ex, high, ez, block):
    s.box(x, low, z, ex, high, z, block)
    s.box(x, low, ez, ex, high, ez, block)
    s.box(x, low, z + 1, x, high, ez - 1, block)
    s.box(ex, low, z + 1, ex, high, ez - 1, block)


def stair(s, x, y, z, block, facing):
    s.block(x, y, z, block, facing=facing)


def hanging_lantern(s, x, y, z):
    s.block(x, y, z, "lantern", hanging="true")

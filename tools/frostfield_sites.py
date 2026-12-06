"""Individually built replacements for Frostfield's established route landmarks."""

from frostfield_buildings import Interior, LAMP, ceiling_lantern, door, gable, snow, wall_window

WOOD = "spruce_planks"
POST = "stripped_spruce_log"
STONE = "stone_bricks"
FRAME = "polished_deepslate"
PANEL = "light_gray_concrete"
WHITE = "white_concrete"
GLASS = "light_blue_stained_glass"
TRIM = "smooth_stone"


def surveyed(crates, points, lights, posts=()):
    return Interior(tuple((x, 1, z) for x, z in crates), tuple((x, 1, z) for x, z in posts),
                    tuple((x, 1, z) for x, z in lights), tuple((x, 1, z) for x, z in points))


def cabin_walls(s, x0, x1, z0, z1, y, wall, trim, sill="cobblestone"):
    s.box(x0, 0, z0, x1, 0, z1, WOOD)
    for z in (z0, z1):
        s.box(x0, 1, z, x1, y, z, wall)
        s.box(x0, 1, z, x1, 1, z, sill)
    for x in (x0, x1):
        s.box(x, 1, z0, x, y, z1, wall)
        s.box(x, 1, z0, x, 1, z1, sill)
        for z in (z0, z1):
            s.box(x, 1, z, x, y, z, trim)


def panel_walls(s, x0, x1, z0, z1, y, wall, accent, floor=TRIM):
    s.box(x0, 0, z0, x1, 0, z1, floor)
    for z in (z0, z1):
        s.box(x0, 1, z, x1, y, z, wall)
        s.box(x0, 1, z, x1, 1, z, FRAME)
        s.box(x0, 3, z, x1, 3, z, accent)
    for x in (x0, x1):
        s.box(x, 1, z0, x, y, z1, wall)
        s.box(x, 1, z0, x, 1, z1, FRAME)
        s.box(x, 3, z0, x, 3, z1, accent)
        for z in (z0, z1):
            s.box(x, 1, z, x, y, z, FRAME)


def doorway(s, center, z, width=3, height=3):
    radius = width // 2
    s.box(center - radius, 1, z, center + radius, height, z, "air")


def points_of_light(s, xs, zs, ceiling):
    for z in zs:
        for x in xs:
            s.block(x, 0, z, LAMP)
            s.block(x, ceiling, z, LAMP)


def lake_patrol(s):
    cabin_walls(s, 2, 15, 3, 14, 5, WOOD, POST)
    gable(s, 1, 16, 2, 15, 6, WOOD, "dark_oak")
    s.box(7, 0, 0, 11, 0, 3, WOOD)
    doorway(s, 9, 3)
    door(s, 8, 1, 3)
    wall_window(s, 6, 12, 2, 4, 14, POST)
    s.box(15, 3, 6, 15, 4, 12, GLASS)
    s.box(2, 2, 7, 2, 4, 10, GLASS)
    s.box(7, 5, 0, 12, 5, 3, WOOD)
    for x in (7, 12):
        s.box(x, 1, 1, x, 4, 1, POST)
    s.box(3, 1, 7, 4, 1, 11, WOOD)
    s.block(3, 2, 10, "cartography_table")
    s.box(7, 1, 12, 11, 1, 12, "spruce_stairs", facing="north")
    s.box(12, 1, 7, 13, 1, 9, "crafting_table")
    points_of_light(s, (6, 11), (6, 11), 5)
    return surveyed(((4, 5), (5, 11), (4, 12), (12, 12), (13, 11), (13, 6), (11, 5)),
                    ((9, 0), (9, 5), (10, 10), (9, 11)), ((9, 4), (6, 10), (11, 11)),
                    ((9, 6), (9, 9)))


def south_patrol(s):
    cabin_walls(s, 2, 16, 4, 14, 6, "oak_planks", POST, STONE)
    s.box(1, 7, 2, 17, 7, 15, "dark_oak_planks")
    s.box(2, 8, 4, 16, 8, 15, "dark_oak_slab", type="bottom")
    snow(s, 2, 9, 4, 15, 14)
    s.box(6, 0, 0, 12, 0, 4, STONE)
    doorway(s, 9, 4)
    s.box(7, 6, 0, 11, 6, 4, "dark_oak_planks")
    for x in (7, 11):
        s.box(x, 1, 1, x, 5, 1, POST)
    for x in (2, 16):
        s.box(x, 3, 7, x, 4, 11, "gray_stained_glass")
    s.box(3, 1, 5, 5, 1, 10, "spruce_stairs", facing="east")
    s.box(4, 5, 14, 14, 5, 14, "spruce_trapdoor", facing="north", open="true")
    s.box(11, 1, 8, 14, 1, 11, "smithing_table")
    s.box(5, 1, 13, 10, 1, 13, "stripped_oak_log", axis="x")
    points_of_light(s, (6, 10, 14), (6, 11), 6)
    return surveyed(((4, 11), (5, 12), (8, 12), (11, 12), (12, 12), (13, 13), (14, 6)),
                    ((9, 0), (9, 6), (7, 10), (10, 11)), ((9, 5), (7, 10), (10, 11)),
                    ((9, 6), (9, 9)))


def south_weather(s):
    panel_walls(s, 2, 22, 3, 16, 7, PANEL, "blue_terracotta")
    s.box(1, 8, 2, 23, 8, 17, TRIM)
    s.box(2, 9, 3, 22, 9, 16, WHITE)
    snow(s, 3, 10, 4, 21, 15)
    s.box(10, 0, 0, 14, 0, 2, TRIM)
    doorway(s, 12, 3)
    wall_window(s, 4, 19, 3, 5, 16, FRAME, GLASS)
    for x in (2, 22):
        s.box(x, 3, 5, x, 5, 12, GLASS)
    s.box(15, 10, 7, 15, 14, 7, "polished_deepslate_wall")
    s.box(10, 13, 7, 19, 13, 7, "iron_bars")
    s.box(15, 13, 5, 15, 13, 10, "iron_bars")
    s.block(15, 15, 7, "redstone_torch")
    s.box(6, 10, 9, 9, 11, 12, "smooth_quartz")
    s.box(7, 12, 10, 8, 12, 11, "gray_stained_glass")
    for x in (5, 19):
        s.box(x, 1, 6, x, 1, 13, "smooth_quartz")
        for z in (7, 10, 13):
            s.block(x, 2, z, "observer", facing="east" if x < 12 else "west")
    s.box(8, 1, 14, 16, 1, 14, "cartography_table")
    points_of_light(s, (5, 12, 19), (5, 10, 15), 7)
    return surveyed(((4, 5), (5, 5), (6, 5), (4, 9), (4, 12), (6, 14),
                     (18, 5), (19, 5), (20, 5), (20, 9), (20, 12), (18, 14)),
                    ((12, 0), (12, 7), (11, 13), (12, 15)), ((12, 4), (9, 9), (12, 13)),
                    ((12, 5), (12, 9)))


def north_patrol(s):
    cabin_walls(s, 3, 15, 3, 14, 8, WOOD, POST, "mossy_stone_bricks")
    for x in (3, 15):
        s.box(x, 4, 3, x, 4, 14, "dark_oak_planks")
        s.box(x, 6, 6, x, 7, 11, GLASS)
    for z in (3, 14):
        s.box(3, 4, z, 15, 4, z, "dark_oak_planks")
        wall_window(s, 6, 12, 6, 7, z, POST)
    s.box(2, 9, 2, 16, 9, 15, FRAME)
    s.box(2, 10, 2, 16, 10, 3, WOOD)
    s.box(2, 10, 14, 16, 10, 15, WOOD)
    s.box(2, 10, 3, 3, 10, 14, WOOD)
    s.box(15, 10, 3, 16, 10, 14, WOOD)
    snow(s, 3, 10, 4, 15, 13)
    s.box(6, 0, 0, 12, 0, 3, STONE)
    doorway(s, 9, 3)
    s.box(4, 4, 8, 7, 4, 13, "dark_oak_planks")
    for y in range(1, 5):
        s.block(6, y, 4 + y, "spruce_stairs", facing="south")
    s.box(7, 5, 8, 7, 5, 13, "spruce_fence")
    s.box(4, 1, 4, 5, 1, 5, "cartography_table")
    s.box(11, 1, 8, 14, 1, 10, WOOD)
    points_of_light(s, (7, 10, 13), (5, 11), 7)
    s.block(5, 4, 11, "shroomlight")
    return surveyed(((4, 6), (4, 8), (5, 12), (10, 12), (12, 12), (13, 11), (14, 5)),
                    ((9, 0), (9, 6), (9, 11), (8, 12)), ((9, 4), (8, 10), (9, 12)),
                    ((9, 6), (9, 10)))


def east_supply(s):
    cabin_walls(s, 2, 20, 3, 16, 5, WOOD, POST, STONE)
    s.box(1, 6, 2, 21, 6, 17, "dark_oak_planks")
    for x in range(2, 21):
        y = 7 + min(x - 2, 20 - x) // 3
        s.box(x, y, 2, x, y, 17, "spruce_slab", type="top")
        snow(s, x, y + 1, 3, x, 16)
    s.box(8, 0, 0, 14, 0, 18, STONE)
    for z in (3, 16):
        doorway(s, 11, z, 5, 4)
        for x in (7, 15):
            s.box(x, 1, z - 1, x, 5, z - 1, POST)
    s.box(7, 5, 0, 15, 5, 3, WOOD)
    for x in (4, 18):
        s.box(x, 3, 5, x, 3, 13, "spruce_slab", type="top")
        for z in (5, 9, 13):
            s.box(x, 1, z, x, 3, z, POST)
    for z in (5, 10, 14):
        ceiling_lantern(s, 11, 5, z)
        s.block(11, 0, z, LAMP)
    return surveyed(((5, 5), (5, 6), (5, 8), (5, 10), (5, 12), (5, 14),
                     (17, 5), (17, 6), (17, 8), (17, 10), (17, 12), (17, 14)),
                    ((11, 0), (11, 6), (11, 12), (11, 18)), ((11, 4), (8, 10), (15, 10), (11, 15)),
                    ((11, 5), (11, 12)))


OUTER_SITES = {
    "lake_patrol": lake_patrol, "south_patrol": south_patrol, "south_weather": south_weather,
    "north_patrol": north_patrol, "east_supply": east_supply,
}


def grid_station(s):
    panel_walls(s, 3, 35, 3, 23, 8, PANEL, "orange_terracotta")
    s.box(2, 9, 2, 36, 9, 24, FRAME)
    snow(s, 3, 10, 3, 35, 23)
    s.box(16, 0, 0, 22, 0, 26, TRIM)
    for z in (3, 23):
        doorway(s, 19, z, 5, 4)
        for x in (7, 13, 25, 31):
            wall_window(s, x - 2, x + 2, 4, 6, z, FRAME, GLASS)
    for x in (8, 26):
        s.box(x - 2, 10, 9, x + 2, 12, 18, FRAME)
        s.box(x - 1, 11, 9, x + 1, 11, 9, "waxed_exposed_copper_grate")
        s.box(x - 3, 13, 8, x + 3, 13, 19, TRIM)
        snow(s, x - 2, 14, 9, x + 2, 18)
        for z in (12, 15):
            s.block(x, 14, z, "lightning_rod", facing="up")
    for x in (8, 28):
        for z in (8, 16):
            s.box(x - 2, 1, z - 1, x + 2, 3, z + 1, FRAME)
            s.box(x - 1, 4, z, x + 1, 4, z, "waxed_exposed_cut_copper")
            for dx in (-1, 1):
                s.box(x + dx, 5, z, x + dx, 6, z, "lightning_rod", facing="up")
            s.block(x, 3, z + 1, "ochre_froglight")
            s.box(x - 3, 1, z + 3, x + 3, 1, z + 3, "iron_bars")
    points_of_light(s, (13, 19, 24), (5, 10, 15, 21), 8)
    crates = [(x, z) for x in (5, 12, 25, 32) for z in (5, 7, 13, 20)]
    crates.append((12, 21))
    return surveyed(crates, ((19, 0), (19, 7), (14, 11), (24, 16), (19, 25)),
                    ((19, 4), (14, 10), (24, 15), (19, 22)), ((19, 5), (19, 13), (19, 19)))


def north_warehouse(s):
    panel_walls(s, 3, 33, 3, 24, 9, "gray_concrete", "yellow_terracotta")
    for z in (3, 24):
        for center in (9, 18, 27):
            doorway(s, center, z, 5, 5)
            s.box(center - 3, 6, z, center + 3, 7, z, FRAME)
    s.box(2, 10, 2, 34, 10, 25, FRAME)
    for left in (5, 14, 23):
        s.box(left, 10, 9, left + 6, 10, 16, "air")
        for dx in range(7):
            x = left + dx
            y = 12 + dx // 3
            s.box(x, y, 8, x, y, 17, TRIM)
            s.box(x, 11, 8, x, y - 1, 8, GLASS)
            s.box(x, 11, 17, x, y - 1, 17, GLASS)
    s.box(15, 0, 0, 21, 0, 26, "gray_concrete")
    for x in (6, 12, 24, 30):
        for z in (7, 11, 15, 19):
            s.box(x, 1, z, x, 6, z, "stripped_spruce_log")
        for y in (2, 5):
            s.box(x, y, 7, x, y, 20, "spruce_slab", type="top")
        for z in (8, 12, 17):
            s.box(x, 3, z, x, 4, z + 1, "stripped_oak_log", axis="x")
    points_of_light(s, (9, 18, 27), (5, 10, 15, 21), 9)
    crates = [(x, z) for x in (7, 13, 23, 29) for z in (7, 10, 14, 17)]
    crates.extend(((4, 21), (31, 21)))
    return surveyed(crates, ((18, 0), (18, 8), (18, 16), (18, 26)),
                    ((18, 4), (9, 12), (27, 12), (18, 20)), ((18, 6), (18, 15)))


def east_pump(s):
    panel_walls(s, 2, 24, 3, 18, 6, "cyan_terracotta", "light_blue_concrete")
    s.box(1, 7, 2, 25, 7, 19, FRAME)
    snow(s, 2, 8, 3, 24, 18)
    s.box(11, 0, 0, 15, 0, 3, TRIM)
    doorway(s, 13, 3, 5, 4)
    s.box(11, 6, 1, 15, 6, 3, TRIM)
    wall_window(s, 4, 9, 3, 5, 3, FRAME, GLASS)
    wall_window(s, 17, 22, 3, 5, 3, FRAME, GLASS)
    s.box(10, 8, 8, 20, 9, 14, FRAME)
    s.box(11, 9, 8, 19, 9, 8, "waxed_oxidized_copper_grate")
    s.box(9, 10, 7, 21, 10, 15, TRIM)
    snow(s, 10, 11, 8, 20, 14)
    for x in (5, 8, 17, 20):
        s.box(x, 2, 14, x, 2, 19, "waxed_oxidized_cut_copper")
        s.box(x, 2, 19, x, 6, 19, "waxed_copper_block")
        s.block(x, 7, 19, "polished_andesite_wall")
        s.box(x, 1, 9, x + 1, 3, 10, "waxed_oxidized_copper")
    s.box(5, 5, 19, 20, 5, 19, "waxed_weathered_copper")
    points_of_light(s, (7, 13, 19), (5, 9, 14, 17), 6)
    return surveyed(((4, 6), (6, 6), (7, 7), (10, 10), (10, 14), (6, 16),
                     (18, 6), (20, 6), (21, 7), (19, 14), (20, 16), (21, 16)),
                    ((13, 0), (13, 6), (11, 12), (13, 17)), ((13, 5), (11, 10), (13, 16)),
                    ((13, 6), (13, 11), (13, 16)))


def loading_shed(s):
    s.box(2, 0, 1, 34, 0, 25, "polished_andesite")
    s.box(15, 0, 0, 21, 0, 26, "gray_concrete")
    s.box(2, 1, 3, 2, 7, 23, "gray_concrete")
    s.box(34, 1, 3, 34, 7, 23, "gray_concrete")
    for z in (4, 10, 16, 22):
        for x in (3, 12, 24, 33):
            s.box(x, 1, z, x, 7, z, FRAME)
            s.block(x, 2, z, "orange_terracotta")
        s.box(3, 7, z, 33, 7, z, FRAME)
        s.box(16, 6, z, 20, 6, z, LAMP)
    for x in range(1, 36):
        high = 8 + min(x - 1, 35 - x) // 6
        s.box(x, high, 2, x, high, 24, TRIM)
        if x % 5:
            snow(s, x, high + 1, 3, x, 23)
        else:
            s.box(x, high, 5, x, high, 21, GLASS)
    for x in (7, 26):
        for z in (6, 13, 19):
            s.box(x, 1, z, x + 3, 1, z + 2, "spruce_planks")
            s.box(x + 1, 2, z + 1, x + 3, 2, z + 2, "stripped_spruce_log", axis="x")
    for x in (15, 21):
        for z in range(3, 23, 2):
            s.block(x, 0, z, "yellow_terracotta")
    points_of_light(s, (6, 18, 30), (6, 12, 18, 23), 7)
    crates = [(x, z) for x in (6, 11, 25, 30) for z in (6, 11, 15, 20)]
    return surveyed(crates, ((18, 0), (18, 8), (18, 18), (18, 26)),
                    ((18, 4), (14, 12), (22, 18), (18, 23)), ((18, 6), (18, 17)))


def service_station(s):
    panel_walls(s, 2, 22, 3, 16, 6, "white_terracotta", "orange_terracotta")
    s.box(1, 7, 2, 23, 7, 17, "polished_andesite")
    s.box(1, 8, 2, 23, 8, 3, FRAME)
    s.box(9, 0, 0, 15, 0, 3, TRIM)
    doorway(s, 12, 3)
    s.box(7, 5, 0, 17, 5, 4, PANEL)
    s.box(8, 6, 0, 16, 6, 2, "orange_terracotta")
    for x in (8, 16):
        s.box(x, 1, 1, x, 4, 1, FRAME)
    for z in (3, 16):
        wall_window(s, 4, 8, 3, 4, z, FRAME, GLASS)
        wall_window(s, 16, 20, 3, 4, z, FRAME, GLASS)
    s.box(8, 1, 8, 8, 5, 15, PANEL)
    s.box(8, 1, 10, 8, 3, 12, "air")
    s.box(3, 1, 9, 4, 1, 14, "smithing_table")
    s.box(17, 1, 13, 21, 1, 13, "smooth_quartz")
    s.block(17, 2, 13, "brewing_stand")
    s.box(20, 1, 7, 20, 1, 11, "spruce_stairs", facing="west")
    points_of_light(s, (5, 12, 18), (5, 10, 14), 6)
    return surveyed(((4, 5), (5, 6), (6, 7), (5, 10), (5, 12), (5, 14),
                     (18, 6), (19, 7), (19, 9), (19, 11), (17, 14), (18, 14)),
                    ((12, 0), (12, 6), (12, 11), (6, 11), (18, 12)),
                    ((12, 4), (6, 10), (12, 12), (18, 12)), ((12, 6), (12, 11)))


def storage_yard(s):
    s.box(3, 0, 3, 35, 0, 25, "polished_andesite")
    s.box(16, 0, 0, 22, 0, 26, "gray_concrete")
    for x in (3, 35):
        s.box(x, 1, 3, x, 2, 25, FRAME)
        for z in range(3, 26, 5):
            s.box(x, 1, z, x, 4, z, STONE)
            s.block(x, 5, z, "lantern", hanging="false")
    for z in (3, 25):
        s.box(3, 1, z, 35, 2, z, FRAME)
        doorway(s, 19, z, 7, 3)
    for x in (6, 26):
        s.box(x, 6, 12, x + 6, 6, 23, WOOD)
        snow(s, x + 1, 7, 13, x + 5, 22)
        for z in (13, 22):
            for dx in (1, 5):
                s.box(x + dx, 1, z, x + dx, 5, z, POST)
                ceiling_lantern(s, x + dx + (1 if dx == 1 else -1), 5, z)
        s.box(x, 1, 17, x + 5, 2, 19, "stripped_spruce_log", axis="x")
        s.box(x + 1, 3, 18, x + 4, 3, 19, WOOD)
    s.box(7, 1, 6, 11, 2, 9, "blue_terracotta")
    s.box(27, 1, 6, 31, 2, 9, "orange_terracotta")
    points_of_light(s, (9, 19, 29), (11, 15, 21), 6)
    crates = [(x, z) for x in (6, 13, 25, 33) for z in (5, 10, 16, 21)]
    crates.append((17, 22))
    return surveyed(crates, ((19, 0), (19, 8), (19, 14), (19, 26)),
                    ((19, 4), (13, 12), (23, 16), (19, 22)), ((19, 6), (19, 17)))


SUPPLY_SITES = {
    "grid_station": grid_station, "north_warehouse": north_warehouse, "east_pump": east_pump,
    "loading_shed": loading_shed, "service_station": service_station, "storage_yard": storage_yard,
}


def cold_trial(s):
    panel_walls(s, 3, 33, 3, 24, 9, WHITE, "cyan_terracotta")
    s.box(2, 10, 2, 34, 10, 25, FRAME)
    snow(s, 3, 11, 3, 33, 24)
    s.box(15, 0, 0, 21, 0, 26, TRIM)
    for z in (3, 24):
        doorway(s, 18, z, 5, 4)
        for left in (5, 24):
            wall_window(s, left, left + 7, 4, 7, z, FRAME, GLASS)
    for x in (3, 33):
        s.box(x, 4, 8, x, 7, 20, GLASS)
        for z in (8, 14, 20):
            s.box(x, 1, z, x, 9, z, FRAME)
    for x in (6, 23):
        s.box(x, 11, 8, x + 7, 12, 18, "gray_concrete")
        s.box(x, 12, 9, x + 7, 12, 17, "waxed_oxidized_copper_grate")
        s.box(x - 1, 13, 7, x + 8, 13, 19, "white_concrete")
        snow(s, x, 14, 8, x + 7, 18)
        for z in (8, 16):
            s.box(x, 1, z, x + 6, 5, z + 4, "cyan_stained_glass")
            s.box(x + 1, 1, z + 1, x + 5, 3, z + 3, "packed_ice")
            s.box(x + 1, 5, z + 1, x + 5, 5, z + 3, LAMP)
    s.box(13, 0, 4, 13, 0, 23, "cyan_concrete")
    s.box(23, 0, 4, 23, 0, 23, "cyan_concrete")
    points_of_light(s, (5, 14, 18, 22, 31), (5, 11, 17, 22), 9)
    crates = [(x, z) for x in (5, 13, 22, 30) for z in (6, 10, 15, 21)]
    return surveyed(crates, ((18, 0), (18, 7), (18, 14), (18, 26)),
                    ((18, 4), (15, 11), (21, 15), (18, 21)), ((18, 6), (18, 15)))


def hill_observatory(s):
    panel_walls(s, 3, 27, 3, 20, 7, WHITE, "blue_terracotta")
    s.box(2, 8, 2, 28, 8, 21, TRIM)
    s.box(3, 9, 3, 27, 9, 20, FRAME)
    s.box(12, 0, 0, 18, 0, 3, TRIM)
    doorway(s, 15, 3)
    for z in (3, 20):
        wall_window(s, 4, 11, 4, 5, z, FRAME, GLASS)
        wall_window(s, 19, 26, 4, 5, z, FRAME, GLASS)
    for x in (3, 27):
        s.box(x, 3, 6, x, 5, 17, GLASS)
        for z in (6, 12, 17):
            s.box(x, 1, z, x, 7, z, FRAME)
    # A raised octagonal observing turret with a rotating-in-appearance block aperture.
    for dz in range(-7, 8):
        half = 7 if abs(dz) <= 3 else 10 - abs(dz)
        z = 13 + dz
        s.box(15 - half, 10, z, 15 + half, 10, z, FRAME)
        for x in (15 - half, 15 + half):
            s.box(x, 11, z, x, 14, z, GLASS)
            s.block(x, 15, z, WHITE)
        s.box(15 - half, 16, z, 15 + half, 16, z, "smooth_quartz")
    s.box(12, 17, 8, 18, 17, 16, FRAME)
    s.box(14, 18, 9, 16, 18, 15, "gray_stained_glass")
    s.box(14, 14, 5, 16, 15, 12, "polished_deepslate")
    s.box(13, 13, 5, 17, 15, 5, "polished_andesite")
    s.box(14, 14, 4, 16, 14, 4, "black_stained_glass")
    for x in (7, 21):
        s.box(x, 1, 7, x + 3, 1, 15, "smooth_quartz")
        for z in (8, 11, 14):
            s.block(x + 1, 2, z, "observer", facing="north")
            s.block(x + 2, 2, z, "lever", face="floor", facing="north")
    s.box(12, 1, 17, 18, 1, 17, "cartography_table")
    points_of_light(s, (6, 15, 25), (5, 10, 15, 19), 7)
    crates = [(x, z) for x in (6, 11, 20, 25) for z in (7, 11, 16)]
    crates.extend(((8, 18), (10, 18), (21, 18)))
    return surveyed(crates, ((15, 0), (15, 8), (15, 15), (16, 18)),
                    ((15, 4), (12, 11), (18, 13), (16, 18)), ((15, 6), (15, 13)))


def quarantine_shop(s):
    panel_walls(s, 3, 25, 3, 20, 7, WHITE, "yellow_terracotta")
    s.box(2, 8, 2, 26, 8, 21, FRAME)
    s.box(3, 9, 3, 25, 9, 20, PANEL)
    s.box(5, 10, 6, 11, 11, 14, "waxed_weathered_copper_grate")
    s.box(4, 12, 5, 12, 12, 15, WHITE)
    snow(s, 5, 13, 6, 11, 14)
    s.box(11, 0, 0, 17, 0, 22, TRIM)
    for z in (3, 11, 20):
        if z == 11:
            s.box(3, 1, z, 25, 6, z, PANEL)
        doorway(s, 14, z, 5, 4)
        s.box(11, 5, z, 17, 6, z, FRAME)
        s.box(12, 5, z, 16, 5, z, LAMP)
    for x in (4, 21):
        s.box(x, 1, 5, x + 3, 1, 8, "smooth_quartz")
        s.box(x + 1, 2, 6, x + 2, 4, 7, GLASS)
        s.box(x, 1, 13, x + 3, 1, 17, "smithing_table")
        s.box(x, 3, 13, x + 3, 3, 14, "waxed_cut_copper")
    points_of_light(s, (9, 14, 20), (5, 9, 13, 18), 7)
    crates = [(x, z) for x in (8, 10, 18, 20) for z in (6, 9, 15)]
    crates.extend(((5, 18), (8, 18), (23, 18)))
    return surveyed(crates, ((14, 0), (14, 8), (14, 12), (14, 22)),
                    ((14, 4), (14, 9), (14, 13), (14, 19)), ((14, 6), (14, 15)))


def sample_yard(s):
    s.box(3, 0, 3, 33, 0, 23, TRIM)
    s.box(14, 0, 0, 22, 0, 26, "gray_concrete")
    for x in (3, 33):
        s.box(x, 1, 3, x, 1, 24, FRAME)
        s.box(x, 2, 3, x, 3, 24, "iron_bars")
    for z in (3, 24):
        s.box(3, 1, z, 33, 1, z, FRAME)
        s.box(3, 2, z, 33, 3, z, "iron_bars")
        doorway(s, 18, z, 7, 3)
    s.box(4, 7, 7, 32, 7, 23, WHITE)
    s.box(4, 8, 8, 32, 8, 22, FRAME)
    snow(s, 5, 9, 9, 31, 21)
    for z in (8, 15, 22):
        for x in (5, 12, 24, 31):
            s.box(x, 1, z, x, 6, z, FRAME)
            s.block(x, 2, z, "cyan_terracotta")
        s.box(6, 6, z, 30, 6, z, FRAME)
        s.box(15, 6, z, 21, 6, z, LAMP)
    for x in (7, 26):
        s.box(x, 1, 10, x + 2, 3, 12, "iron_block")
        s.box(x, 1, 16, x + 2, 3, 18, "cyan_terracotta")
        for z in (11, 17):
            s.box(x + 3, 1, z, x + 3, 3, z, "iron_bars")
    points_of_light(s, (11, 18, 25), (9, 14, 20), 7)
    crates = [(x, z) for x in (6, 11, 25, 30) for z in (9, 13, 17, 21)]
    return surveyed(crates, ((18, 0), (18, 7), (18, 14), (18, 26)),
                    ((18, 5), (13, 12), (23, 16), (18, 21)), ((18, 7), (18, 15)))


INNER_SITES = {
    "cold_trial": cold_trial, "hill_observatory": hill_observatory,
    "quarantine_shop": quarantine_shop, "sample_yard": sample_yard,
}

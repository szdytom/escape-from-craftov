"""Frostfield's deployment shelter, two extractions and three metro headhouses."""

from frostfield_buildings import Interior, LAMP, ceiling_lantern, gable, snow, wall_window

FRAME = "polished_deepslate"
STONE = "stone_bricks"
PANEL = "light_gray_concrete"
WOOD = "spruce_planks"
POST = "stripped_spruce_log"
WHITE = "white_concrete"
GLASS = "light_blue_stained_glass"


def deployment(s):
    # Seven-block coach lane with a gabled portal; lower ticket office on the east side.
    s.box(1, 0, 1, 23, 0, 19, "stone_bricks")
    s.box(7, 0, 0, 15, 0, 20, "gravel")
    for x in (5, 16):
        for z in (2, 10, 18):
            if x == 16 and z == 10:
                continue
            s.box(x, 1, z, x + 1, 2, z + 1, STONE)
            s.box(x, 3, z, x + 1, 7, z + 1, "spruce_log")
        s.box(x, 7, 1, x + 1, 7, 19, "spruce_log", axis="z")
    for z in (1, 10, 19):
        s.box(4, 7, z, 18, 7, z, "spruce_log", axis="x")
        s.box(6, 6, z, 7, 6, z, "spruce_stairs", facing="west", half="top")
        s.box(14, 6, z, 15, 6, z, "spruce_stairs", facing="east", half="top")
        ceiling_lantern(s, 11, 6, z)
    gable(s, 3, 18, 0, 20, 8, WOOD, "dark_oak", slope=(2, 3))
    for z in (1, 18):
        s.box(17, 1, z, 23, 6, z, "light_gray_concrete")
        s.box(18, 3, z, 22, 5, z, "glass")
        s.box(18, 2, z, 22, 2, z, "yellow_terracotta")
    s.box(23, 1, 2, 23, 6, 17, WOOD)
    s.box(17, 7, 0, 24, 7, 19, "dark_oak_planks")
    s.box(18, 8, 0, 24, 8, 19, "snow", layers="4")
    s.box(17, 4, 4, 22, 4, 17, WOOD)
    s.box(17, 5, 4, 17, 5, 17, "spruce_fence")
    for z in (6, 11, 15):
        s.block(21, 1, z, "furnace", facing="west")
        s.block(22, 2, z, "barrel", facing="west")
        ceiling_lantern(s, 20, 3, z)
    for step in range(4):
        s.box(14 + step, 1, 15, 14 + step, 1 + step, 17, WOOD)
        s.box(14 + step, 1 + step, 15, 14 + step, 1 + step, 17, "spruce_stairs", facing="east")
    s.box(17, 5, 15, 17, 5, 17, "air")
    for z in (4, 12, 17):
        s.block(5, 3, z, "lantern")
        s.block(5, 2, z, STONE)
    for x in (5, 16):
        for z in (3, 10, 17):
            if x == 16 and z != 3:
                continue
            s.block(x, 4, z, "lantern")
            s.block(x, 5, z, "spruce_log")
    for z in (7, 12, 16):
        s.block(18, 1, z, "chest", facing="west")
        s.block(18, 5, z, "barrel", facing="west")
    for x in (18, 23):
        s.box(x, 1, 1, x, 6, 1, POST)
    s.box(18, 1, 1, 22, 1, 1, STONE)
    s.box(10, 11, 1, 12, 11, 1, "dark_oak_log", axis="x")
    ceiling_lantern(s, 11, 10, 1)
    for x in (6, 15):
        s.box(x, 1, 0, x, 2, 0, "stone_bricks")
        s.block(x, 3, 0, "lantern")
    for x in (20, 23):
        for z in (8, 14):
            s.box(x, 1, z, x, 4, z, "spruce_log")
    for z in (8, 10, 12, 14):
        s.block(21, 1, z, "furnace", facing="west")
        s.block(21, 2, z, "blast_furnace" if z == 10 else "chest", facing="west")
        s.block(21, 5, z, "barrel", facing="west")
    s.box(22, 4, 5, 22, 4, 16, "spruce_slab", type="top")
    for z in (7, 12, 16):
        s.box(17, 4, z, 20, 4, z, "dark_oak_log", axis="x")
        ceiling_lantern(s, 19, 3, z)
    for z in (3, 8, 13, 17):
        s.block(14, 0, z, "ochre_froglight")
        if z < 15:
            s.block(14, 1, z, "light_gray_carpet")
    s.box(13, 0, 4, 20, 0, 16, "smooth_stone")
    s.box(23, 3, 6, 23, 6, 12, "glass")
    s.box(23, 2, 5, 23, 2, 16, "yellow_terracotta")
    for x in (7, 14):
        s.box(x, 8, 0, x + 1, 8, 0, "dark_oak_log", axis="x")
    s.box(9, 9, 0, 12, 9, 0, "spruce_log", axis="x")
    s.box(10, 8, 0, 11, 8, 0, "spruce_log")
    ceiling_lantern(s, 11, 7, 0)
    return Interior((), (), ((12, 1, 3), (13, 1, 8), (16, 1, 12), (12, 1, 17)),
                    ((12, 1, 0), (12, 1, 7), (13, 1, 8), (12, 1, 20)))


def northwest_exit(s):
    s.box(1, 0, 0, 21, 0, 18, "smooth_stone")
    # A glazed maintenance bay stands behind the concrete loading canopy.
    s.box(13, 1, 7, 21, 8, 16, PANEL)
    s.box(14, 1, 8, 20, 7, 15, "air")
    s.box(14, 1, 7, 20, 5, 7, "glass")
    s.box(13, 2, 10, 13, 5, 14, "glass")
    s.box(13, 1, 8, 13, 3, 9, "air")
    s.box(14, 6, 7, 20, 6, 7, STONE)
    s.box(15, 7, 7, 18, 7, 7, "glass")
    s.box(12, 9, 6, 22, 9, 17, "smooth_stone")
    s.box(12, 10, 6, 22, 10, 17, "snow", layers="4")
    s.box(1, 7, 1, 14, 7, 16, "smooth_stone")
    s.box(1, 8, 1, 14, 8, 16, "snow", layers="3")
    for x in (2, 12):
        for z in (2, 16):
            s.box(x, 1, z, x, 6, z, "polished_andesite")
    s.box(3, 1, 16, 11, 5, 16, "glass")
    s.box(2, 1, 6, 2, 5, 15, "glass")
    for x in (4, 9):
        for z in (4, 9, 14):
            s.block(x, 7, z, LAMP)
    for z in range(5, 12):
        step = z - 4
        s.box(18, 1, z, 20, step, z, STONE)
        s.box(18, step, z, 20, step, z, "stone_brick_stairs", facing="south")
    for x in (5, 6, 7):
        s.block(x, 1, 14, "furnace", facing="north")
        s.block(x, 4, 14, "barrel", facing="north")
    s.box(4, 3, 14, 8, 3, 14, WOOD)
    for z in (11, 14):
        s.block(10, 1, z, "crafting_table")
    # Open the service wing onto the stair so it reads as one working room.
    s.box(13, 1, 8, 13, 5, 14, "air")
    s.box(14, 1, 7, 17, 5, 7, "glass")
    for x in (5, 7, 9):
        s.block(x, 1, 15, "chest", facing="north")
        s.block(x, 3, 14, "chest", facing="north")
    for x,z in ((4,4),(9,4),(4,10),(9,10)):
        s.block(x,7,z,"shroomlight")
    s.box(18,8,12,20,8,14, "smooth_stone")
    # The stair belongs on the open side of the maintenance bay. Its top
    # landing is exposed above the shelving and visible from the forecourt.
    s.box(13, 1, 5, 17, 5, 7, "air")
    for z in range(3, 10):
        rise = z - 2
        s.box(18, 1, z, 21, rise - 1, z, STONE)
        s.box(18, rise, z, 21, rise, z, "stone_brick_stairs", facing="south")
        s.box(18, rise + 1, z, 21, min(10, rise + 3), z, "air")
    s.box(13, 2, 16, 20, 6, 16, "glass")
    s.box(14, 6, 10, 17, 6, 15, "smooth_stone")
    s.box(14, 7, 10, 17, 7, 10, "iron_bars")
    for x in (5, 6, 7):
        s.block(x, 2, 14, "furnace", facing="north")
        s.block(x, 4, 14, "chest", facing="north")
    # The stair rises along the frontage so the lower flight, landing and
    # raised workshop door can all be seen from the sheltered waiting area.
    s.box(13, 1, 3, 21, 8, 11, "air")
    for rise in range(1, 8):
        x = 13 + rise
        s.box(x, 1, 7, x, rise - 1, 10, STONE)
        s.box(x, rise, 7, x, rise, 10, "stone_brick_stairs", facing="east")
    s.box(20, 7, 9, 21, 7, 13, "smooth_stone")
    s.box(14, 6, 11, 19, 6, 15, "smooth_stone")
    s.box(14, 2, 14, 20, 5, 14, "glass")
    for x in (13, 21):
        s.box(x, 1, 12, x, 8, 12, PANEL)
    for x in (15, 18):
        s.block(x, 6, 12, LAMP)
    for z in (3, 8, 14):
        s.block(10, 0, z, LAMP)
    for x in (6, 11):
        s.block(x, 3, 15, "lantern")
    return Interior((), (), ((11, 1, 3), (9, 1, 8), (11, 1, 15)),
                    ((11, 1, 0), (9, 1, 8), (11, 1, 12), (11, 1, 18)))


def southeast_exit(s):
    s.box(2, 0, 0, 22, 0, 22, "polished_andesite")
    s.box(3, 1, 6, 21, 1, 18, "smooth_stone")
    for z, facing in ((5, "south"), (19, "north")):
        s.box(3, 1, z, 21, 1, z, "quartz_stairs", facing=facing)
    for z in (5, 18):
        s.box(14, 2, z, 21, 8, z, WHITE)
        s.box(16, 4, z, 19, 7, z, "glass")
        s.box(14, 3, z, 21, 3, z, "cyan_concrete")
    s.box(21, 2, 5, 21, 8, 18, WHITE)
    s.box(21, 3, 5, 21, 3, 18, "cyan_concrete")
    s.box(21, 4, 7, 21, 7, 15, "glass")
    s.box(13, 9, 4, 22, 9, 19, WHITE)
    s.box(13, 10, 4, 22, 10, 19, "snow", layers="4")
    s.box(2, 8, 1, 15, 8, 18, PANEL)
    for z in (2, 17):
        for x in (3, 14):
            s.box(x, 1, z, x, 7, z, "smooth_stone")
    s.box(3, 2, 18, 14, 7, 18, WHITE)
    s.box(4, 3, 18, 13, 3, 18, "cyan_concrete")
    s.box(8, 2, 18, 11, 5, 18, "air")
    for x in (8, 12):
        for z in range(6, 18):
            s.block(x, 1, z, "yellow_terracotta")
    for x in (5, 11):
        for z in (4, 9, 14):
            s.block(x, 8, z, LAMP)
    s.box(15, 2, 7, 19, 2, 9, "smooth_quartz")
    s.block(18, 3, 8, "redstone_lamp", lit="true")
    s.block(18, 2, 8, "redstone_block")
    for x in (16, 18, 20):
        s.block(x, 2, 15, "barrel", facing="north")
    # The covered inspection passage runs beyond the rear opening.
    for x in (7, 13):
        s.box(x, 2, 17, x, 5, 22, FRAME)
    s.box(7, 6, 17, 13, 6, 22, PANEL)
    for z in (18,21):
        s.block(10,6,z,LAMP)
    for x in (8, 11):
        s.box(x,1,17,x,1,22,"yellow_terracotta")
    for x in (15, 17):
        s.block(x,2,14,"chest",facing="north")
    s.block(17,3,14,"chest",facing="north")
    for x in (5,11):
        for z in (4,9,14):
            s.block(x,8,z,"shroomlight")
    for x in (7, 13):
        s.box(x, 2, 18, x, 6, 22, "polished_andesite")
    s.box(8, 2, 22, 11, 4, 22, "gray_concrete")
    s.box(8, 5, 22, 11, 5, 22, LAMP)
    s.box(3, 1, 1, 9, 1, 4, "smooth_stone")
    s.box(4, 1, 4, 12, 1, 4, "quartz_stairs", facing="south")
    for x in (3, 14):
        s.box(x, 1, 3, x, 7, 3, "polished_andesite")
    s.box(3, 2, 5, 9, 2, 5, "air")
    # The elevated side exit keeps the control desk and passage on the same floor.
    s.box(12, 2, 21, 13, 4, 21, "air")
    for x, y, z in ((11, 0, 2), (10, 1, 7), (11, 1, 15)):
        s.block(x, y, z, LAMP)
    for z in (12, 14):
        s.block(17, 2, z, "quartz_stairs", facing="north")
    s.box(15, 2, 16, 16, 2, 16, "spruce_planks")
    s.block(15, 3, 16, "chest", facing="north")
    return Interior((), (), ((12, 1, 2), (11, 2, 8), (12, 2, 15), (12, 1, 21)),
                    ((12, 1, 0), (12, 2, 7), (11, 2, 10), (12, 2, 16), (12, 1, 22)))


def headhouse_floor(s, floor, track_marker):
    s.box(2, 0, 2, 32, 0, 24, floor)
    s.box(13, 0, 0, 21, 0, 4, floor)
    for x in (13, 21):
        s.box(x, 0, 5, x, 0, 11, track_marker)
    for x in (9, 17, 25):
        s.block(x, 0, 10, LAMP)
        s.block(x, 0, 4, LAMP)
    for x in (5, 29):
        s.block(x, 0, 14, LAMP)


def station_route():
    # The common metro template may enter from local x=6 or x=28, according to its mirror.
    return Interior((), (), ((17, 1, 4), (17, 1, 10), (6, 1, 14), (28, 1, 14)),
                    ((17, 1, 0), (17, 1, 10), (6, 1, 14), (28, 1, 14)))


def lake_station(s):
    headhouse_floor(s, "stone_bricks", "polished_andesite")
    # A raised center gable sits between two lower eaves. Its glazed end faces
    # the quay, with a sheltered platform under the projecting lintel.
    for z in range(1, 26):
        distance = abs(z - 13)
        height = 16 - distance if distance <= 6 else 8 - (distance - 7) // 3
        for x in range(2, 32):
            s.box(x, height - (1 if distance in (6, 7) else 0), z, x, height, z, "dark_oak_planks")
            s.block(x, height + 1, z, "snow", layers="3")
            if x in (3, 10, 17, 24, 30):
                s.block(x, height - 1, z, "spruce_log", axis="z")
        for x in (3, 29):
            s.box(x, 1, z, x, 1, z, "stone_bricks")
            s.box(x, 2, z, x, height - 2, z, "glass")
            if distance >= 7:
                s.box(x, 1, z, x, height - 2, z, WHITE)
                if 8 <= distance <= 10:
                    s.box(x, 2, z, x, 4, z, "glass")
            if distance in (6, 11):
                s.box(x, 1, z, x, height - 1, z, FRAME)
                s.block(x, 5, z, LAMP)
    for z in (2, 24):
        s.box(3, 1, z, 29, 6, z, WHITE)
        s.box(4, 2, z, 28, 4, z, "glass")
        for x in (3, 9, 15, 21, 26, 29):
            s.box(x, 1, z, x, 6, z, FRAME)
            s.block(x, 5, z, LAMP)
    s.box(14, 1, 2, 20, 4, 2, "air")
    s.box(29, 1, 10, 29, 4, 16, "glass")
    s.box(29, 1, 12, 29, 3, 14, "air")
    for z in (12, 14):
        for dy, half in ((1, "lower"), (2, "upper")):
            s.block(29, dy, z, "spruce_door", facing="east", half=half)
    for z in (9, 17):
        s.box(29, 1, z, 29, 5, z, WHITE)
        s.block(29, 4, z, LAMP)
    s.box(29, 6, 7, 32, 6, 19, "dark_oak_planks")
    s.box(29, 7, 7, 32, 7, 19, "snow", layers="3")
    for z in (7, 19):
        s.box(32, 1, z, 32, 2, z, STONE)
        s.box(32, 3, z, 32, 5, z, POST)
    s.box(30, 0, 1, 34, 0, 25, "polished_andesite")
    for z in range(2, 25):
        if z not in (12, 13, 14):
            s.block(34, 1, z, "stone_brick_wall")
        if z in (2, 8, 17, 24):
            s.box(34, 1, z, 34, 2, z, FRAME)
            s.block(34, 3, z, LAMP)
    for x in (7, 15, 23):
        for z in (6, 9):
            s.box(x, 1, z, x + 4, 1, z, "spruce_stairs", facing="north")
            for end in (x, x + 4):
                s.block(end, 1, z + 1, "spruce_sign", rotation="4")
        s.box(x, 13, 12, x + 1, 13, 13, POST)
        s.block(x, 13, 13, LAMP)
    for x in (6, 14, 22, 28):
        for z in (3, 23):
            s.block(x, 1, z, "spruce_planks")
            s.block(x, 2, z, "spruce_leaves", persistent="true")
    return station_route()


def field_station(s):
    headhouse_floor(s, "smooth_stone", "yellow_concrete")
    for x in range(1, 34):
        s.block(x, 0, 1, "smooth_stone")
    for z in (3, 24):
        s.box(2, 1, z, 32, 11, z, PANEL)
        s.box(3, 9, z, 31, 9, z, "yellow_terracotta")
        for x0, x1 in ((5, 15), (17, 28)):
            s.box(x0, 1, z, x1, 7, z, "air" if z == 3 else "glass")
        for x in (3, 16, 29, 31):
            s.box(x, 1, z, x, 2, z, FRAME)
    for x in (2, 32):
        s.box(x, 1, 3, x, 11, 24, PANEL)
        s.box(x, 2, 5, x, 8, 7, "waxed_cut_copper")
        s.box(x, 4, 10, x, 8, 21, "glass")
    s.box(1, 12, 2, 33, 12, 25, "smooth_stone")
    snow(s, 2, 13, 3, 32, 24)
    for z in (5, 10, 15, 20, 23):
        s.box(3, 11, z, 31, 11, z, "polished_andesite")
        for x in (5, 12, 21, 28):
            s.box(x, 11, z, x + 2, 11, z, LAMP)
    # Loading gallery on the east side, with a full-width straight flight.
    s.box(22, 5, 13, 31, 5, 23, "polished_andesite")
    s.box(22, 6, 13, 22, 6, 23, FRAME)
    s.box(22, 7, 13, 22, 7, 23, GLASS)
    s.box(30, 6, 13, 31, 6, 13, FRAME)
    s.box(30, 7, 13, 31, 7, 13, GLASS)
    for step in range(5):
        s.box(23, 1, 8 + step, 29, step, 8 + step, "polished_andesite")
        s.box(23, 1 + step, 8 + step, 29, 1 + step, 8 + step, "polished_andesite_stairs", facing="south")
        s.box(23, 1 + step, 8 + step, 29, 1 + step, 8 + step, "stone_brick_stairs", facing="south")
    for x in (22, 30):
        s.block(x, 1, 8, STONE)
        s.block(x, 2, 8, LAMP)
    s.box(4, 5, 22, 21, 5, 24, "polished_andesite")
    s.box(4, 6, 22, 21, 6, 22, "iron_trapdoor", half="top", open="true", facing="south")
    for x in (4, 12, 22, 31):
        s.box(x, 1, 22, x, 10, 22, PANEL)
        s.box(x, 7, 22, x, 8, 22, "orange_terracotta")
    for x, z in ((5, 8), (8, 19), (14, 22), (24, 21), (28, 20)):
        s.box(x, 1, z, x + 1, 2, z + 1, "barrel", facing="north")
    for x in (7, 20):
        s.box(x, 0, 3, x, 0, 22, "yellow_terracotta")
    # Deep jambs and separate upper panels cast shadows beside the yellow fascia.
    for x in (3, 16, 30):
        s.box(x, 1, 2, x + 1, 2, 3, FRAME)
        s.box(x, 3, 2, x + 1, 10, 3, "smooth_stone")
    s.box(3, 8, 2, 31, 8, 2, "smooth_stone")
    s.box(3, 9, 2, 31, 9, 2, "yellow_terracotta")
    s.box(3, 10, 2, 31, 11, 2, "smooth_stone")
    for x in (4, 29):
        s.box(x, 3, 2, x, 7, 2, "waxed_cut_copper")
    # The loading floor ends at a backed, stocked gallery.
    s.box(3, 1, 24, 31, 8, 24, PANEL)
    s.box(3, 9, 24, 31, 9, 24, "yellow_terracotta")
    for x in (6, 11, 16):
        s.box(x, 1, 19, x + 1, 1, 20, "spruce_planks")
        s.block(x, 2, 19, "chest", facing="north")
        s.block(x + 1, 2, 19, "barrel", facing="north")
        s.block(x, 3, 19, "chest", facing="north")
    for x in range(3, 32):
        s.block(x, 0, 0, "polished_andesite")
    return station_route()


def research_station(s):
    headhouse_floor(s, "smooth_stone", "cyan_terracotta")
    # The white control building steps up behind a short, glazed stair hood.
    s.box(3, 1, 4, 17, 11, 24, WHITE)
    s.box(4, 1, 5, 16, 10, 23, "air")
    s.box(2, 12, 3, 18, 12, 25, "smooth_quartz")
    for z in (5, 22):
        s.box(17, 1, z, 18, 9, z + 1, FRAME)
        s.box(17, 2, z, 18, 7, z, "waxed_cut_copper")
    s.box(18, 3, 10, 18, 9, 18, FRAME)
    s.box(18, 8, 11, 18, 9, 17, LAMP)
    for z in (8, 20):
        s.box(18, 3, z, 18, 10, z, FRAME)
        s.box(18, 5, z, 18, 9, z, "gray_stained_glass")
    for x in (4, 10, 15):
        for z in (4, 24):
            s.box(x, 3, z, x + 2, 7, z, "glass")
    s.box(6, 13, 14, 16, 15, 22, WHITE)
    s.box(16, 13, 16, 16, 14, 20, "gray_stained_glass")
    s.box(5, 16, 13, 17, 16, 23, "smooth_quartz")
    s.box(4, 13, 4, 7, 19, 7, FRAME)
    s.box(4, 19, 4, 7, 19, 7, LAMP)
    s.box(3, 20, 3, 8, 20, 8, "smooth_stone")
    # Flanking retaining walls follow the pitched glass down to the player.
    for x in range(18, 30):
        height = max(5, 7 - (x - 18) // 3)
        for z in (9, 20):
            s.box(x, 1, z, x, height - 1, z, FRAME)
            s.block(x, height, z, "polished_deepslate_slab", type="top")
            s.box(x, 1, z - 1 if z == 9 else z + 1, x, max(1, height - 3), z - 1 if z == 9 else z + 1, "stone_bricks")
        for z in range(10, 20):
            s.block(x, height, z, "light_blue_stained_glass")
            if x in (18, 23):
                s.block(x, height + 1, z, "light_blue_stained_glass_pane")
        for z in (10, 19):
            s.box(x, 1, z, x, 1, z, WHITE)
            s.block(x, 2, z, LAMP)
            s.box(x, 3, z, x, height - 1, z, "glass")
            if x in (18, 23):
                s.box(x, 1, z, x, height, z, FRAME)
    for z in (10, 18):
        s.box(29, 1, z, 29, 4, z + 1, "light_blue_stained_glass")
    s.box(29, 5, 12, 29, 5, 17, GLASS)
    # Looking down the flight, the far end is a window on the snow beyond.
    s.box(17, 1, 11, 17, 5, 18, "glass")
    s.box(18, 1, 11, 18, 5, 18, "glass")
    s.box(3, 1, 10, 3, 5, 20, "glass")
    for z in (5, 23):
        for step in range(6):
            x = 28 - step
            s.box(x, 1, z, x, step + 1, z + 1, "stone_bricks")
            s.box(x, step + 1, z, x, step + 1, z + 1, "stone_brick_stairs", facing="west")
    s.box(14, 1, 4, 17, 3, 4, "air")
    s.box(17, 1, 8, 17, 3, 13, "air")
    s.box(18, 1, 12, 18, 3, 13, "air")
    for x in (6, 11, 14):
        s.box(x, 10, 10, x, 10, 19, LAMP)
    return station_route()


TRANSPORT = {
    "deployment": deployment, "northwest_exit": northwest_exit, "southeast_exit": southeast_exit,
    "lake_station": lake_station, "field_station": field_station, "research_station": research_station,
}

SPAWNS = ((12, 1, 7), (13, 1, 7), (12, 1, 8), (13, 1, 8), (12, 1, 9), (13, 1, 9))
# Lever, lamp and where a standing player operates them. Positions are local to each template.
EXTRACTIONS = {
    "northwest_exit": ((8, 2, 8), (7, 1, 8), (9, 1, 8)),
    "southeast_exit": ((17, 3, 8), (18, 3, 8), (17, 2, 10)),
}

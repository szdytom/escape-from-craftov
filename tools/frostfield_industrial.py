"""Snowfield utility buildings with service access, plant and workshop interiors."""

from frostfield_buildings import Interior, LAMP, ceiling_lantern, door, snow, wall_window

FRAME = "polished_deepslate"
TRIM = "smooth_stone"
STONE = "stone_bricks"
COPPER = "waxed_copper_block"
OXIDE = "waxed_oxidized_copper"


def heating_plant(s):
    s.box(4, 0, 3, 36, 0, 28, "polished_andesite")
    s.box(17, 0, 0, 23, 0, 30, TRIM)
    for z in (3, 28):
        s.box(4, 1, z, 36, 11, z, "gray_concrete")
        wall_window(s, 6, 14, 3, 8, z, FRAME, "light_blue_stained_glass")
        wall_window(s, 26, 34, 3, 8, z, FRAME, "light_blue_stained_glass")
        s.box(18, 1, z, 22, 5, z, "air")
        s.box(17, 6, z - 1, 23, 7, z, TRIM)
    for x in (4, 36):
        s.box(x, 1, 3, x, 11, 28, "gray_concrete")
        for z in (6, 14, 22):
            s.box(x, 3, z, x, 8, z + 2, "light_blue_stained_glass")
    for x in (4, 13, 20, 27, 36):
        for z in (2, 29):
            if x != 20:
                s.box(x, 1, z, x, 11, z, TRIM)
    for z in (3, 11, 19, 28):
        for x in (3, 37):
            s.box(x, 1, z, x, 11, z, TRIM)
        s.box(4, 11, z, 36, 11, z, FRAME)
    s.box(3, 12, 2, 37, 12, 29, TRIM)
    s.box(13, 12, 6, 27, 12, 26, "air")
    s.box(12, 13, 6, 12, 14, 26, "light_blue_stained_glass")
    s.box(28, 13, 6, 28, 14, 26, "light_blue_stained_glass")
    for z in (6, 11, 16, 21, 26):
        s.box(12, 15, z, 28, 15, z, TRIM)
    for x in range(13, 28):
        for z in range(6, 27):
            if (z - 6) % 5 != 0:
                s.block(x, 15, z, "light_blue_stained_glass")
    snow(s, 4, 13, 3, 11, 28)
    snow(s, 29, 13, 3, 36, 28)
    for z in (9, 18):
        s.box(7, 12, z, 9, 22, z + 2, "deepslate_bricks")
        s.box(6, 23, z - 1, 10, 23, z + 3, TRIM)
        s.box(7, 24, z, 9, 24, z + 2, FRAME)

    # The exterior return pipes sit in open bays on the stack side.
    for z in (8, 17):
        s.box(2, 2, z, 3, 3, z + 4, "waxed_cut_copper")
        s.box(2, 3, z, 3, 9, z + 1, COPPER)
        s.box(2, 9, z, 4, 10, z + 2, "waxed_cut_copper")
    for x in (7, 10, 29, 32):
        s.box(x, 3, 3, x, 8, 3, "glass")
    s.box(17, 5, 1, 23, 5, 2, "smooth_stone_slab", type="top")
    # A pair of massive boilers sit under incoming overhead ducts.
    for z in (9, 17):
        s.box(10, 1, z, 15, 1, z + 4, FRAME)
        s.box(11, 2, z, 15, 4, z + 4, COPPER)
        s.box(10, 2, z, 10, 5, z + 4, FRAME)
        s.box(15, 2, z, 15, 4, z + 4, "waxed_cut_copper")
        for dz in (1, 2, 3):
            s.block(15, 2, z + dz, "ochre_froglight")
            s.block(16, 2, z + dz, "iron_bars")
        s.box(13, 5, z + 2, 13, 9, z + 2, COPPER)
        s.box(7, 9, z + 2, 13, 9, z + 2, "waxed_cut_copper")
        s.box(10, 5, z, 10, 10, z, FRAME)
        for dz in (1, 2, 3):
            s.block(15, 2, z + dz, "blast_furnace", facing="east", lit="true")
            s.block(15, 3, z + dz, "waxed_copper_grate")
    for z in (6, 11, 16, 21, 26):
        s.box(20, 0, z, 21, 0, z, LAMP)
        ceiling_lantern(s, 7, 10, z)
        ceiling_lantern(s, 33, 10, z)
        s.block(24, 0, z, LAMP)
        s.block(29, 0, z, LAMP)

    # A real staircase climbs to a railing-lined, three-wide service gallery.
    for rise in range(1, 6):
        z = 18 - rise
        s.box(27, 1, z, 31, rise - 1, z, STONE)
        for x in range(27, 32):
            s.block(x, rise, z, "stone_brick_stairs", facing="north", half="bottom", shape="straight")
        for x in (26, 32):
            s.block(x, rise, z, TRIM)
            s.block(x, rise + 1, z, "iron_bars")
    s.box(27, 5, 6, 34, 5, 12, STONE)
    # The gallery extends beside the stairs to the pipe-valve stations.
    s.box(32, 5, 12, 34, 5, 19, STONE)
    for z in range(6, 20):
        s.block(34, 6, z, "iron_bars")
        if z in (7, 12, 17):
            s.block(33, 5, z, LAMP)

    # The narrow pump annex connects the gallery hall to a rear service court.
    s.box(36, 0, 14, 40, 0, 26, TRIM)
    s.box(36, 7, 13, 40, 7, 26, FRAME)
    s.box(40, 1, 14, 40, 6, 26, "light_gray_concrete")
    for z in (14, 26):
        s.box(36, 1, z, 39, 6, z, "light_gray_concrete")
    s.box(36, 1, 18, 36, 3, 20, "air")
    s.box(37, 1, 26, 39, 3, 26, "air")
    s.box(37, 0, 27, 39, 0, 28, TRIM)
    s.box(38, 1, 15, 39, 3, 16, OXIDE)
    s.box(39, 4, 16, 39, 4, 24, "waxed_oxidized_cut_copper")
    for z in (17, 21, 24):
        s.block(38, 0, z, LAMP)
    # The double fire doors and concrete frame face the service road at both ends.
    for z in (3, 28):
        for x in (18, 22):
            s.box(x, 1, z, x, 4, z, FRAME)
        for x in (19,21):
            for y, half in ((1, "lower"), (2,"upper")):
                s.block(x,y,z,"dark_oak_door",facing="north",hinge="left" if x==19 else "right",half=half)
        s.box(19,3,z,21,4,z,"gray_stained_glass")
        for x in (17,23):
            s.block(x,4,z,"lantern")
    for z in (9,17):
        for x in (15,16):
            s.block(x,2,z+1,"ochre_froglight")
        s.box(15,3,z+1,15,3,z+3,"waxed_copper_grate")
        for dz in (1,2,3):
            s.block(16,2,z+dz,"iron_bars")
    for x in range(7,34):
        s.box(x,5,25,x,5,27,STONE)
        if x<28:
            s.block(x,6,25,"iron_bars")
    for z in (9,17):
        s.box(3,8,z,3,8,z+5,COPPER)
    for x in (19,21):
        s.block(x,0,3,TRIM)
    # The stair both faces the front aisle and serves a gallery wrapping
    # around the opposite end of the furnace hall.
    for x in range(7, 34):
        s.box(x, 5, 5, x, 5, 7, STONE)
        if x < 28:
            s.block(x, 6, 7, "iron_bars")
    for x in (12, 27):
        for z in (5, 7):
            s.box(x, 1, z, x, 4, z, FRAME)
    for z in (3, 28):
        for x in (6, 12, 27, 33):
            s.box(x, 3, z, x + 2, 8, z, "glass")
        for x in (4, 15, 25, 35):
            s.box(x, 1, z - 1 if z == 3 else z, x, 11, z if z == 3 else z + 1, "smooth_stone")
    s.box(16, 6, 28, 24, 6, 30, "smooth_stone")
    for x in (18, 22):
        s.block(x, 4, 29, "lantern", hanging="true")
    return Interior(
        crates=((7, 1, 6), (8, 1, 6), (9, 1, 7), (7, 1, 11), (7, 1, 15), (8, 1, 20),
                (14, 1, 24), (15, 1, 24), (25, 1, 5), (26, 1, 5), (32, 1, 22), (32, 1, 23),
                (33, 1, 24), (35, 1, 25), (37, 1, 22), (37, 1, 23), (32, 6, 10), (33, 6, 14)),
        posts=((19, 1, 5), (21, 1, 19), (36, 1, 19)),
        lights=((20, 1, 5), (17, 1, 12), (23, 1, 16), (29, 1, 24), (30, 6, 11), (38, 1, 21)),
        route=((20, 1, 0), (20, 1, 16), (25, 1, 23), (29, 1, 24), (29, 1, 18), (29, 6, 12),
               (30, 6, 10), (36, 1, 19), (38, 1, 25), (38, 1, 28), (20, 1, 30)),
    )


def crawler_shop(s):
    # Local y=2 is the road floor. The pit alone drops two blocks below that datum.
    s.box(3, 2, 3, 35, 2, 28, "polished_andesite")
    s.box(16, 2, 0, 22, 2, 30, "gray_concrete")
    for z in (3, 28):
        s.box(3, 3, z, 35, 12, z, "light_gray_concrete")
        s.box(3, 5, z, 35, 6, z, "blue_terracotta")
        for left, right in ((5, 11), (27, 33)):
            wall_window(s, left, right, 4, 8, z, FRAME, "gray_stained_glass")
        s.box(16, 3, z, 22, 8, z, "air")
        s.box(15, 9, z, 23, 10, min(z + 1, 28), FRAME)
    for x in (3, 35):
        s.box(x, 3, 3, x, 12, 28, "light_gray_concrete")
        s.box(x, 5, 3, x, 6, 28, "blue_terracotta")
        for z in (3, 11, 20, 28):
            s.box(x, 3, z, x, 12, z, FRAME)
        for z in (6, 14, 23):
            s.box(x, 7, z, x, 9, z + 2, "light_blue_stained_glass")
    for x in (3, 13, 25, 35):
        s.box(x, 3, 2, x, 12, 4, FRAME)
    s.box(2, 13, 2, 36, 13, 29, TRIM)
    for z in (8, 16, 24):
        s.box(6, 13, z, 32, 13, z + 2, "air")
        s.box(6, 14, z + 1, 32, 14, z + 2, "light_blue_stained_glass")
        s.box(5, 15, z, 33, 15, z, TRIM)
        s.box(5, 16, z + 1, 33, 16, z + 3, TRIM)
        snow(s, 6, 17, z + 2, 32, z + 3)
    for z in (7, 12, 17, 22, 26):
        s.box(4, 11, z, 34, 11, z, FRAME)
        for x in (7, 14, 20, 26, 32):
            ceiling_lantern(s, x, 10, z)
            s.block(x, 2, z, LAMP)
    for z in (3, 28):
        s.box(16, 11, z, 22, 11, z, "blue_terracotta")
    for z in range(5, 27):
        if z % 5 != 0:
            s.block(17, 2, z, "light_gray_concrete")
            s.block(21, 2, z, "light_gray_concrete")
    for x in (3, 35):
        for z in (6, 12, 18, 24):
            s.box(x, 5, z, x, 9, z + 3, "glass")
            outside = x - 1 if x == 3 else x + 1
            s.box(outside, 3, z - 1, outside, 12, z - 1, "smooth_stone")
            s.block(outside, 12, z, "smooth_stone_slab", type="top")
    for x in (12, 26):
        s.box(x, 3, 2, x + 1, 12, 3, "smooth_stone")
    # Stairs on both ends keep the inspection pit individually traversable.
    s.box(9, 0, 10, 13, 0, 20, FRAME)
    s.box(9, 1, 10, 13, 2, 20, "air")
    for x in range(9, 14):
        s.block(x, 2, 10, "stone_brick_stairs", facing="north", half="bottom", shape="straight")
        s.block(x, 1, 11, "stone_brick_stairs", facing="north", half="bottom", shape="straight")
        s.block(x, 2, 20, "stone_brick_stairs", facing="south", half="bottom", shape="straight")
        s.block(x, 1, 19, "stone_brick_stairs", facing="south", half="bottom", shape="straight")
    for z in (12, 15, 18):
        s.block(11, 0, z, LAMP)
    for x in (8, 14):
        for z in range(10, 21):
            s.block(x, 2, z, "yellow_terracotta" if z % 2 == 0 else "black_terracotta")

    # Tracks and the raised operator cabin are block furniture occupying the side bay.
    for x in (25, 31):
        s.box(x, 3, 10, x, 3, 20, "polished_deepslate_slab", type="top")
        s.box(x, 4, 11, x, 4, 19, FRAME)
        for z in range(11, 20, 2):
            s.block(x, 4, z, "chiseled_deepslate")
    s.box(26, 4, 10, 30, 4, 20, "gray_concrete")
    s.box(26, 5, 11, 30, 5, 19, "gray_terracotta")
    s.box(27, 6, 11, 29, 7, 13, "gray_stained_glass")
    s.box(26, 8, 10, 30, 8, 14, "polished_andesite_slab", type="bottom")
    for x in (26, 30):
        s.box(x, 6, 10, x, 7, 13, "glass")
        s.block(x, 5, 10, "ochre_froglight")
    for z in (11, 14, 17, 19):
        s.block(25, 4, z, "polished_blackstone_button", face="wall", facing="west")
        s.block(31, 4, z, "polished_blackstone_button", face="wall", facing="east")
    s.box(5, 3, 6, 6, 3, 20, "smooth_stone")
    s.box(5, 5, 6, 5, 5, 20, "spruce_slab", type="top")
    for z in (9, 15, 20):
        s.block(6, 4, z, "lantern", hanging="false")
    s.block(6, 3, 21, "smithing_table")
    for z in (9, 20):
        s.box(23, 3, z, 23, 9, z, "blue_terracotta")
    for z in (3,28):
        for x in (14,24):
            s.box(x,3,z,x,10,z,TRIM)
            s.block(x,7,z,"lantern")
    for x in (25,31):
        for z in range(11,20,2):
            s.block(x,4,z,"chiseled_polished_blackstone")
    for x in range(26,31):
        s.block(x,5,10,"gray_concrete")
        s.block(x,7,10,"glass")
    for x in (26,30):
        s.block(x,6,10,"ochre_froglight")
    s.box(27,5,14,29,5,20,"yellow_terracotta")
    for z in (14,20):
        s.box(26,6,z,30,6,z,"iron_bars")
    # The service body sits at the rear of the crawler. The grille and paired
    # headlights face the inspection trench and its rail.
    s.box(27, 6, 17, 30, 8, 20, "glass")
    s.box(26, 9, 16, 31, 9, 21, "polished_andesite_slab", type="top")
    for x in (26, 30):
        s.block(x, 6, 20, "ochre_froglight")
        s.block(x, 7, 20, "glass")
    for x in (25, 31):
        for z in range(11, 21):
            s.block(x, 3, z, "polished_blackstone")
            s.block(x, 4, z, "chiseled_deepslate" if z % 2 else FRAME)
    for z in (9, 20):
        s.box(23, 4, z, 23, 9, z, "air")
    for z in (8, 16, 24):
        s.box(6, 14, z, 32, 15, z, "glass")
    for x in (3, 35):
        for z in (6, 12, 18, 24):
            s.box(x, 5, z, x, 7, z + 3, "glass")
            s.box(x, 9, z, x, 9, z + 3, "blue_terracotta")
            s.box(x, 10, z, x, 10, z + 3, "stone_brick_slab", type="top")
    # Clerestories rise over alternate roof runs. The tall glazed face is visible
    # from the vehicle entrance and admits daylight down to the inspection pit.
    for z in (7, 15, 23):
        s.box(5, 13, z, 33, 17, z + 3, "air")
        s.box(5, 13, z + 3, 33, 15, z + 3, "light_blue_stained_glass")
        s.box(5, 13, z, 33, 16, z, "glass")
        for x in (5, 12, 19, 26, 33):
            s.box(x, 13, z, x, 16, z, FRAME)
        s.box(4, 17, z, 34, 17, z + 1, TRIM)
        s.box(4, 16, z + 2, 34, 16, z + 3, TRIM)
    s.box(24, 3, 13, 24, 4, 18, "polished_blackstone")
    for z in (13, 15, 17):
        s.block(24, 4, z, "chiseled_deepslate")
    s.box(26, 5, 20, 30, 5, 20, "polished_andesite")
    for x in (26, 30):
        s.block(x, 5, 20, "ochre_froglight")
    s.box(17, 2, 4, 22, 2, 27, "polished_andesite")
    return Interior(
        crates=((5, 4, 7), (5, 4, 9), (5, 4, 12), (5, 4, 16), (5, 4, 18), (5, 4, 20),
                (7, 3, 23), (8, 3, 23), (9, 3, 24), (10, 3, 24), (13, 3, 24),
                (27, 3, 22), (28, 3, 22), (29, 3, 22), (33, 3, 19), (33, 3, 21)),
        posts=((18, 3, 5), (21, 3, 12), (20, 3, 21)),
        lights=((19, 3, 5), (14, 3, 15), (11, 1, 15), (7, 3, 20), (32, 3, 18), (19, 3, 27)),
        route=((19, 3, 0), (19, 3, 8), (11, 3, 9), (11, 1, 14), (11, 3, 21), (18, 3, 24), (19, 3, 30)),
    )


def fuel_farm(s):
    s.box(3, 0, 3, 39, 0, 29, "polished_andesite")
    s.box(19, 0, 0, 23, 0, 3, TRIM)
    for z in (3, 29):
        s.box(3, 1, z, 39, 2, z, "deepslate_bricks")
        s.box(3, 3, z, 39, 3, z, "stone_brick_slab", type="bottom")
    for x in (3, 39):
        s.box(x, 1, 3, x, 2, 29, "deepslate_bricks")
        s.box(x, 3, 3, x, 3, 29, "stone_brick_slab", type="bottom")
    s.box(19, 1, 3, 23, 3, 3, "air")
    for x in (18, 24):
        s.box(x, 1, 2, x, 4, 3, "gray_concrete")
        s.block(x, 5, 2, "lantern", hanging="false")
    # Each tank has an eleven-block shell, recessed roof and external access.
    for cx in (13, 30):
        for dz in range(-5, 6):
            half = 5 if abs(dz) <= 2 else 7 - abs(dz)
            z = 14 + dz
            s.box(cx - half, 1, z, cx + half, 1, z, FRAME)
            s.box(cx - half, 2, z, cx + half, 2, z, "waxed_weathered_cut_copper")
            for x in (cx - half, cx + half):
                s.box(x, 3, z, x, 9, z, OXIDE)
                s.block(x, 5, z, "waxed_oxidized_cut_copper")
                s.block(x, 8, z, "waxed_weathered_cut_copper")
            if abs(dz) >= 3:
                s.box(cx - half, 3, z, cx + half, 9, z, "waxed_oxidized_cut_copper")
            s.box(cx - half, 10, z, cx + half, 10, z, FRAME)
        s.box(cx, 11, 14, cx, 13, 14, "iron_bars")
        s.block(cx, 14, 14, "lightning_rod", facing="up")
        s.box(cx - 3, 11, 13, cx - 1, 11, 15, "waxed_oxidized_copper_grate")
        s.block(cx - 2, 12, 14, "iron_trapdoor", half="top", facing="north")
        for x in (cx - 4, cx + 3):
            s.block(x, 10, 12, LAMP)
            s.block(x, 10, 16, LAMP)

    for cx in (13, 30):
        for dz in range(-5, 6):
            half = 5 if abs(dz) <= 2 else 7 - abs(dz)
            for x in range(cx - half, cx + half + 1):
                if abs(x - cx) == half or abs(dz) == 5:
                    for y in (3, 7):
                        s.block(x, y, 14 + dz, "polished_andesite")
                    if abs(dz) in (3, 4):
                        for y in (4, 6, 8):
                            s.block(x, y, 14 + dz, "waxed_weathered_cut_copper")
                    if not (14 + dz == 17 and x in (8, 9, 17, 18, 25, 26)):
                        s.block(x, 11, 14 + dz, "bamboo_fence")
    # The stair faces into the west court and leaves the ground-level service aisle clear.
    for y in range(1, 11):
        z = 6 + y
        for x in (4, 5, 6):
            s.block(x, y, z, "polished_deepslate_stairs", facing="south", half="bottom", shape="straight")
        s.block(4, y + 1, z, "iron_bars")
    s.box(4, 10, 17, 10, 10, 18, "polished_deepslate")
    s.box(4, 11, 18, 8, 11, 18, "iron_bars")
    s.box(8, 11, 17, 8, 11, 17, "air")
    s.box(17, 10, 16, 25, 10, 18, "polished_deepslate")
    for z in (16, 18):
        s.box(17, 11, z, 26, 11, z, "iron_bars")
    s.box(18, 11, 17, 18, 12, 17, "air")
    s.box(25, 11, 17, 25, 12, 17, "air")

    # The orange pump house closes the pipe circuit beside the containment court.
    s.box(28, 0, 21, 38, 0, 29, TRIM)
    for z in (21, 29):
        s.box(28, 1, z, 38, 5, z, "gray_concrete")
        s.box(28, 5, z, 38, 5, z, "orange_terracotta")
    for x in (28, 38):
        s.box(x, 1, 21, x, 5, 29, "gray_concrete")
        s.box(x, 2, 23, x, 4, 26, "light_blue_stained_glass")
    s.box(27, 6, 20, 39, 6, 29, FRAME)
    snow(s, 28, 7, 21, 38, 28)
    s.box(32, 1, 21, 34, 3, 21, "air")
    s.box(31, 5, 20, 35, 5, 22, "orange_terracotta")
    door(s, 32, 1, 21)
    # Both pumps stand against the east window. Their copper flanges face the aisle.
    for z in (23, 26):
        s.box(36, 1, z, 37, 1, z + 1, FRAME)
        s.block(36, 2, z, "waxed_copper_grate")
        s.block(37, 2, z, "polished_andesite")
        s.block(36, 2, z + 1, "waxed_cut_copper")
        s.block(37, 3, z, COPPER)
        s.block(37, 4, z, "lightning_rod", facing="up")
        s.box(36, 5, z, 37, 5, z, COPPER)
        s.block(35, 1, z, "waxed_copper_grate")
        s.block(33, 6, z, LAMP)
    s.box(37, 5, 21, 37, 5, 27, COPPER)
    s.box(29, 2, 29, 37, 2, 29, "yellow_terracotta")
    for z in (23, 27):
        ceiling_lantern(s, 33, 5, z)
    for z in (5, 10, 17, 24):
        s.block(21, 0, z, LAMP)
    # A matching street door faces the bund beyond the pump room.
    s.box(32,1,29,34,3,29,"air")
    door(s,32,1,29,"north")
    s.box(31,4,29,35,4,29,"orange_terracotta")
    for x in (28,38):
        s.box(x,3,22,x,4,27,"glass")
    s.box(14, 5, 20, 37, 5, 20, COPPER)
    s.box(14, 3, 18, 14, 5, 20, COPPER)
    s.box(26, 3, 20, 26, 5, 22, COPPER)
    s.box(29, 1, 23, 29, 1, 25, "spruce_planks")
    s.block(29, 2, 24, "barrel", facing="east")
    s.block(29, 2, 25, "crafting_table")
    s.box(28, 3, 29, 31, 3, 29, "yellow_terracotta")
    s.box(35, 3, 29, 38, 3, 29, "yellow_terracotta")
    for x in (4, 22, 37):
        s.block(x, 3, 29, "stone_bricks")
        s.block(x, 4, 29, "lantern")
    return Interior(
        crates=((7, 1, 5), (8, 1, 6), (9, 1, 6), (24, 1, 6), (25, 1, 6),
                (31, 1, 22), (35, 1, 22), (34, 1, 25), (31, 1, 27), (32, 1, 28),
                (34, 1, 28), (17, 11, 12), (29, 11, 12)),
        posts=((21, 1, 6), (22, 1, 14), (33, 1, 23)),
        lights=((21, 1, 5), (21, 1, 16), (33, 1, 22), (34, 1, 26),
                (15, 11, 12), (28, 11, 16)),
        route=((21, 1, 0), (21, 1, 16), (33, 1, 22), (33, 1, 27),
               (5, 1, 6), (5, 11, 17), (15, 11, 16), (21, 11, 17), (28, 11, 16)),
    )


INDUSTRIAL = {"heating_plant": heating_plant, "crawler_shop": crawler_shop, "fuel_farm": fuel_farm}

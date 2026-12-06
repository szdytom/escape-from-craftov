"""Field research buildings in Frostfield's inner district."""

from frostfield_buildings import Interior, LAMP, ceiling_lantern, door, mirrored_frontage, snow, wall_window

FRAME = "polished_deepslate"
WHITE = "white_concrete"
PANEL = "light_gray_concrete"
CYAN = "cyan_terracotta"
GLASS = "light_blue_stained_glass"


def crop_greenhouse(s):
    s.box(3, 0, 3, 38, 0, 24, "polished_andesite")
    s.box(18, 0, 0, 22, 0, 26, "smooth_quartz")
    for x in (3, 27):
        s.box(x, 1, 3, x, 7, 24, GLASS)
        s.box(x, 1, 3, x, 1, 24, WHITE)
        s.box(x, 2, 3, x, 2, 24, CYAN)
        for z in (3, 9, 15, 21, 24):
            s.box(x, 1, z, x, 8, z, WHITE)
    for z in (3, 24):
        s.box(3, 1, z, 27, 7, z, GLASS)
        s.box(3, 1, z, 27, 1, z, WHITE)
        s.box(3, 2, z, 27, 2, z, CYAN)
        for x in (4, 9, 15, 17, 23, 26):
            s.box(x, 1, z, x, 8, z, WHITE)
    for x in range(3, 28):
        high = 8 + min(x - 3, 27 - x) // 2
        for z in (3, 9, 15, 21, 24):
            s.box(x, high - 1, z, x, high, z, WHITE)
        for z in (3, 24):
            s.box(x, 8, z, x, high - 1, z, GLASS)
        for z in range(4, 24):
            s.block(x, high, z, WHITE if (z - 3) % 6 == 0 else GLASS)
        if x in (3, 6, 10, 15, 20, 24, 27):
            s.box(x, high, 2, x, high, 25, WHITE)
            snow(s, x, high + 1, 3, x, 24)
    for z in (3, 24):
        s.box(18, 1, z, 22, 4, z, "air")
        s.box(17, 5, z, 23, 6, z, WHITE)
    s.box(18, 6, 1, 22, 6, 3, WHITE)
    snow(s, 18, 7, 1, 22, 2)
    # Suspended lamps follow each high, tapered frame, leaving the full glass vault visible.
    for z in (3, 9, 15, 21, 24):
        s.box(14, 12, z, 16, 13, z, WHITE)
        s.block(15, 11, z, LAMP)
        for x in (3, 27):
            s.block(x, 4, z, LAMP)
    for z in range(4, 24, 3):
        s.block(20, 0, z, "iron_trapdoor", half="top", facing="south")
    for z in (3, 24):
        for x in (17, 23):
            s.box(x, 1, z, x, 5, z, WHITE)
        s.block(20, 5, z, LAMP)
    for x0, species in ((6, "wheat"), (12, "carrots"), (23, "beetroots")):
        s.box(x0 - 1, 1, 7, x0 + 2, 1, 20, "smooth_quartz")
        s.box(x0 - 2, 1, 7, x0 - 2, 1, 20, "smooth_quartz")
        for z in range(8, 20):
            for x in (x0, x0 + 1):
                s.block(x, 1, z, "farmland", moisture="7")
                s.block(x, 2, z, species, age="3" if species == "beetroots" else "7")
        s.box(x0 - 1, 1, 8, x0 - 1, 1, 19, "waxed_copper_grate", waterlogged="true")
    s.box(27, 0, 6, 38, 0, 22, "smooth_quartz")
    for z in (6, 22):
        s.box(27, 1, z, 38, 6, z, WHITE)
        s.box(27, 2, z, 38, 2, z, CYAN)
        wall_window(s, 29, 36, 3, 4, z, WHITE, GLASS)
    s.box(38, 1, 6, 38, 6, 22, WHITE)
    s.box(38, 2, 6, 38, 2, 22, CYAN)
    s.box(38, 3, 9, 38, 4, 19, GLASS)
    s.box(27, 7, 5, 39, 7, 23, FRAME)
    snow(s, 28, 8, 6, 38, 22)
    s.box(27, 1, 12, 27, 4, 16, "air")
    s.box(31, 1, 22, 33, 3, 22, "air")
    door(s, 33, 1, 22, "north")
    for z in (8, 15, 18):
        s.box(36, 1, z, 37, 1, z + 1, "smooth_quartz")
        s.block(36, 2, z, "flower_pot")
        s.block(34, 0, z, LAMP)
        s.block(33, 6, z, LAMP)
    for z in (3,24):
        s.box(19,3,z,21,4,z,"glass")
        for x in (19,21):
            for y, half in ((1,"lower"),(2,"upper")):
                s.block(x,y,z,"iron_door",facing="north",hinge="right" if x==19 else "left",half=half)
    s.box(18,0,4,22,0,23,"polished_deepslate")
    for z in range(5,24,3):
        s.block(20,0,z,"iron_trapdoor",half="top")
    for z in (3,9,15,21,24):
        for x in (3,27):
            s.box(x,3,z,x,4,z,LAMP)
    # The side lab is visible beyond the gable. A solid lower wall and a
    # narrow ring of cyan give the glass frame its two distinct courses.
    for z in (3, 24):
        s.box(3, 2, z, 27, 2, z, "cyan_concrete")
        s.box(18, 1, z, 22, 2, z, "air")
        for x in (19, 21):
            for y, half in ((1, "lower"), (2, "upper")):
                s.block(x, y, z, "iron_door", facing="north", half=half)
    s.box(27, 2, 6, 38, 2, 6, "cyan_concrete")
    s.box(28, 6, 5, 38, 6, 5, WHITE)
    for x in (28, 37):
        s.box(x, 1, 5, x, 5, 5, WHITE)
    for z in (6, 10, 14, 18, 22):
        for x in (18, 22):
            s.block(x, 0, z, LAMP)
    # A narrow irrigation row of cane grows behind the mature grain bed.
    for z in range(12, 19):
        s.block(9, 1, z, "sand")
        s.block(10, 1, z, "waxed_copper_grate", waterlogged="true")
        s.box(9, 2, z, 9, 3 + (z % 3 == 0), z, "sugar_cane")
    for x in range(4, 27):
        high = 8 + min(x - 3, 27 - x) // 2
        s.block(x, high, 2, WHITE)
        s.block(x, high - 1, 2, WHITE)
    return Interior(
        crates=((6, 1, 6), (7, 1, 6), (8, 1, 6), (11, 1, 6), (13, 1, 6), (14, 1, 6),
                (6, 1, 22), (8, 1, 22), (13, 1, 22), (14, 1, 22), (24, 1, 22),
                (29, 1, 8), (30, 1, 19), (35, 1, 20)),
        posts=((20, 1, 7), (20, 1, 17), (31, 1, 14)),
        lights=((20, 1, 4), (18, 1, 13), (20, 1, 21), (31, 1, 14), (35, 1, 19)),
        route=((20, 1, 0), (20, 1, 12), (28, 1, 14), (33, 1, 19), (20, 1, 26)),
    )


def ice_drill(s):
    # Street level is y=6. The left half is cut into rock and laid out around two stairways.
    s.box(3, 6, 2, 32, 6, 25, "polished_andesite")
    s.box(15, 6, 0, 19, 6, 26, "smooth_stone")
    s.box(7, 0, 8, 23, 0, 23, FRAME)
    s.box(7, 1, 8, 23, 6, 23, "air")
    for x in (7, 23):
        s.box(x, 1, 8, x, 6, 23, "stone_bricks")
        s.box(x, 2, 8, x, 2, 23, "polished_andesite")
    s.box(7, 1, 8, 23, 6, 8, "stone_bricks")
    s.box(7, 1, 23, 23, 6, 23, "stone_bricks")
    for y in range(1, 7):
        north = 14 - y
        south = 17 + y
        for x in (15, 16, 17, 18):
            for z, facing in ((north, "north"), (south, "south")):
                s.box(x, 1, z, x, y - 1, z, "stone_bricks")
                s.block(x, y, z, "stone_brick_stairs", facing=facing, half="bottom", shape="straight")
        s.block(14, y + 1, north, "iron_bars")
        s.block(19, y + 1, south, "iron_bars")
    s.box(8, 6, 8, 14, 6, 11, "smooth_stone")
    s.box(19, 6, 8, 22, 6, 11, "smooth_stone")
    s.box(8, 6, 20, 14, 6, 23, "smooth_stone")
    s.box(19, 6, 20, 22, 6, 23, "smooth_stone")
    for x in (7, 23):
        s.box(x, 7, 9, x, 7, 22, "iron_bars")
    for z in (8, 23):
        for x0, x1 in ((8, 14), (19, 22)):
            s.box(x0, 7, z, x1, 7, z, "iron_bars")

    # The rig is a gantry of solid piers, orange rim and a block-and-chain drill.
    for x in (6, 24):
        for z in (9, 19):
            s.box(x, 7, z, x, 20, z, "deepslate_tiles")
            s.box(x - 1, 7, z - 1, x + 1, 8, z + 1, "deepslate_bricks")
            s.box(x - 1, 17, z, x + 1, 19, z, "orange_terracotta")
            s.block(x, 16, z, LAMP)
        s.box(x, 20, 9, x, 20, 19, FRAME)
        s.box(x, 21, 9, x, 21, 19, "iron_bars")
    for z in (9, 14, 19):
        s.box(6, 20, z, 24, 20, z, FRAME)
        s.box(6, 21, z, 24, 21, z, "iron_bars")
    s.box(13, 18, 13, 17, 19, 15, "orange_terracotta")
    s.box(15, 10, 14, 15, 17, 14, "chain", axis="y")
    s.box(14, 8, 13, 16, 9, 15, "waxed_cut_copper")
    s.box(15, 6, 14, 15, 7, 14, "dripstone_block")
    for z in (12, 17):
        s.box(8, 1, z, 9, 1, z + 1, "packed_ice")
        s.block(10, 0, z, LAMP)
        s.block(21, 0, z, LAMP)
    for z in (13, 16, 19):
        s.box(21, 2, z, 22, 2, z, "smooth_stone_slab", type="top")
        s.block(22, 3, z, "blue_ice")
    s.box(9, 0, 13, 13, 0, 19, "smooth_stone")
    s.block(16, 0, 15, LAMP)
    s.block(12, 0, 17, LAMP)
    s.block(15, 0, 17, LAMP)
    for z in (4, 25):
        s.block(17, 6, z, LAMP)
    for x, z in ((13, 6), (21, 24)):
        s.box(x, 7, z, x, 10, z, FRAME)
        s.block(x, 11, z, LAMP)

    # Facing the pit, the far wall carries samples in three full-length iron shelves.
    for z in range(10, 22):
        for y in (1, 3, 5):
            s.block(22, y, z, "smooth_stone_slab", type="top")
            if z % 4 != 0 and y < 5:
                s.block(22, y + 1, z, "blue_ice")
        if z % 5 == 0:
            s.box(21, 1, z, 21, 5, z, "iron_bars")
    for z in (10, 14, 18, 21):
        s.block(18, 0, z, "iron_trapdoor", half="top", facing="north")
    for x in (6, 24):
        for z in (9, 19):
            s.box(x, 9, z, x + 1, 16, z + 1, "deepslate_tiles")
    s.box(7, 19, 10, 23, 19, 18, FRAME)
    s.box(13, 19, 12, 17, 19, 16, "waxed_cut_copper")
    for x in range(8, 23):
        s.block(x, 6, 7, "yellow_terracotta" if x % 2 else "black_concrete")
    # Low winch hut is placed beside the gantry and opens onto the driving lane.
    s.box(23, 6, 2, 33, 6, 13, "polished_andesite")
    for z in (2, 13):
        s.box(23, 7, z, 33, 12, z, PANEL)
        s.box(23, 8, z, 33, 8, z, "orange_terracotta")
        wall_window(s, 25, 31, 9, 10, z, FRAME, GLASS)
    for x in (23, 33):
        s.box(x, 7, 2, x, 12, 13, PANEL)
        s.box(x, 8, 2, x, 8, 13, "orange_terracotta")
    s.box(22, 13, 1, 34, 13, 14, FRAME)
    snow(s, 23, 14, 2, 33, 13)
    s.box(23, 7, 4, 23, 10, 6, "air")
    s.box(25, 7, 8, 26, 8, 10, "waxed_copper_block")
    s.box(30, 7, 5, 31, 7, 10, "smooth_stone")
    s.box(31, 9, 5, 31, 9, 10, "observer", facing="west")
    for z in (4, 8, 11):
        s.block(28, 6, z, LAMP)
        ceiling_lantern(s, 28, 11, z)
    # The sample racks have a ceiling; only the two stair mouths and bit well are open.
    s.box(8,6,11,21,6,19,"polished_deepslate")
    s.box(14,6,13,17,6,15,"air")
    for z in (12,16,19):
        ceiling_lantern(s,11,5,z)
        ceiling_lantern(s,20,5,z)
    for x in (8,22):
        s.box(x,3,8,x,3,23,"orange_terracotta")
    s.box(25,7,2,27,10,2,"smooth_stone")
    for y,half in ((7,"lower"),(8,"upper")):
        s.block(26,y,2,"iron_door",facing="north",half=half)
    s.block(26,10,2,LAMP)
    # The drill is an actual visible spindle beneath an open service deck.
    s.box(9, 19, 11, 21, 19, 17, "air")
    for x in (9, 21):
        s.box(x, 19, 10, x, 19, 18, "polished_deepslate")
    s.box(13, 19, 12, 17, 20, 16, "waxed_cut_copper")
    for y in range(10, 18):
        s.block(15, y, 14, "iron_bars" if y % 2 else "polished_andesite_wall")
        s.block(14, y, 14, "iron_bars")
    for z in range(9, 20):
        s.block(6, 20, z, "cut_copper")
        s.block(24, 20, z, "cut_copper")
    for y in range(8, 21):
        s.block(23, y, 9, "ladder", facing="west")
    for x in (8, 22):
        for z in (10, 18):
            ceiling_lantern(s, x, 17, z)
            s.block(x, 18, z, "spruce_fence")
    s.box(14, 0, 10, 14, 0, 21, "iron_trapdoor", half="top")
    for z in (12, 16, 20):
        s.block(22, 1, z + 1, "chest", facing="west")
        s.box(21, 3, z, 22, 3, z + 1, "iron_trapdoor", half="top")
    # A level landing beneath the rear deck looks north to the single flight.
    # The rack aisle stays clear from the last shelf to the base of the stair.
    s.box(15, 6, 9, 18, 7, 13, "air")
    s.box(15, 1, 18, 18, 5, 22, "air")
    s.box(14, 6, 18, 20, 6, 23, FRAME)
    s.box(16, 1, 22, 18, 4, 22, "air")
    s.box(18, 0, 10, 19, 0, 21, "iron_trapdoor", half="top")
    s.box(15, 1, 8, 18, 4, 8, "stone_bricks")
    s.block(20, 3, 8, "ochre_froglight")
    # Hold the samples on one side of a clear through-aisle. The stairs
    # climb along its left wall and open to daylight at the forecourt.
    for z in range(9, 14):
        rise = 14 - z
        s.box(15, 1, z, 18, 5, z, "air")
        s.box(12, 1, z, 15, rise, z, "stone_bricks")
        s.box(12, rise, z, 15, rise, z, "stone_brick_stairs", facing="north")
        s.box(12, rise + 1, z, 15, 7, z, "air")
        s.block(11, rise + 1, z, "iron_bars")
    s.box(12, 6, 8, 15, 6, 8, "stone_brick_stairs", facing="north")
    s.box(12, 7, 8, 15, 8, 8, "air")
    for z in range(8, 22):
        s.block(18, 0, z, "iron_trapdoor", half="top")
    s.box(17, 1, 8, 21, 4, 8, "polished_andesite")
    s.box(17, 2, 8, 21, 2, 8, "orange_terracotta")
    s.block(19, 3, 8, "chiseled_stone_bricks")
    s.box(16, 6, 8, 22, 6, 13, FRAME)
    for z in (10, 15, 20):
        ceiling_lantern(s, 19, 5, z)
    # A continuous steel drill shaft hangs from the headstock into the bit well.
    s.box(15, 8, 14, 15, 18, 14, "iron_block")
    s.box(14, 17, 13, 16, 18, 15, "polished_deepslate")
    for y in (10, 14):
        s.block(15, y, 14, "polished_basalt", axis="y")
        for x, z, face in ((14,14,"west"),(16,14,"east"),(15,13,"north"),(15,15,"south")):
            s.block(x, y, z, "polished_blackstone_button", face="wall", facing=face)
    s.block(15, 7, 14, "pointed_dripstone", vertical_direction="down", thickness="tip")
    for x in (8, 23):
        for z in range(8, 20):
            s.block(x, 7, z, "iron_bars")
    for x in range(17, 23):
        s.block(x, 7, 8, "iron_bars")
    return Interior(
        crates=((28, 7, 3), (29, 7, 3), (27, 7, 11), (29, 7, 11), (30, 8, 7),
                (11, 1, 13), (11, 1, 14), (12, 1, 14), (10, 1, 18), (12, 1, 19),
                (20, 1, 13), (20, 1, 16), (20, 1, 19), (13, 7, 24)),
        posts=((16, 7, 4), (28, 7, 6), (17, 7, 25)),
        lights=((17, 7, 5), (28, 7, 8), (16, 1, 14), (12, 1, 17), (20, 1, 17), (17, 7, 24)),
        route=((17, 7, 0), (17, 7, 5), (28, 7, 6), (16, 1, 14), (15, 1, 16), (17, 7, 24)),
    )


RESEARCH = {"crop_greenhouse": mirrored_frontage(crop_greenhouse), "ice_drill": ice_drill}

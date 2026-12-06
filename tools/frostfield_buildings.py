"""Measured ground buildings for the Frostfield architecture atlas."""

from collections import deque
from dataclasses import dataclass
import json
from pathlib import Path


DIMENSIONS = json.loads(Path(__file__).with_name("frostfield_dimensions.json").read_text(encoding="utf-8"))
SPRUCE = "spruce_planks"
POST = "stripped_spruce_log"
STONE = "stone_bricks"
LAMP = "sea_lantern"


@dataclass(frozen=True)
class Interior:
    crates: tuple
    posts: tuple
    lights: tuple
    route: tuple


def snow(s, x1, y, z1, x2, z2):
    for z in range(z1, z2 + 1):
        for x in range(x1, x2 + 1):
            if (3 * x + 2 * z) % 11 != 0:
                s.block(x, y, z, "snow", layers="1")


def ceiling_lantern(s, x, y, z):
    s.block(x, y, z, "lantern", hanging="true", waterlogged="false")


def slab(s, x, y, z, material):
    s.block(x, y, z, material + "_slab", type="bottom", waterlogged="false")


def door(s, x, y, z, facing="south"):
    for dy, half in enumerate(("lower", "upper")):
        s.block(x, y + dy, z, "spruce_door", facing=facing, half=half,
                hinge="right", open="true", powered="false")


def gable(s, left, right, z0, z1, high, wall, roof="spruce", slope=(2, 3)):
    rise, run = slope
    for x in range(left, right + 1):
        distance = min(x - left, right - x)
        y = high + distance * rise // run
        if distance:
            for z in (z0 + 1, z1 - 1):
                s.box(x, high - 1, z, x, y - 1, z, wall)
        s.box(x, y, z0, x, y, z1, roof + "_planks")
        # A solid roof deck supports the snow, including the first visible course at the eaves.
        layers = 2 + (distance * rise % run) * 6 // run
        s.box(x, y + 1, z0, x, y + 1, z1, "snow", layers=str(layers))


def wall_window(s, x0, x1, y0, y1, z, frame, glass="glass"):
    s.box(x0, y0 - 1, z, x1, y0 - 1, z, frame)
    s.box(x0, y0, z, x1, y1, z, glass)
    for x in range(x0 + 2, x1, 3):
        s.box(x, y0, z, x, y1, z, frame)


def pitched_snow(s, x0, x1, z0, z1, eave, rise, run, *, single=False):
    """Timber deck under a continuous stair-stepped snow cap, including the bargeboards."""
    for x in range(x0, x1 + 1):
        step = (x - x0) if single else min(x - x0, x1 - x)
        y = eave + step * rise // run
        s.box(x, y, z0, x, y, z1, "dark_oak_planks")
        layers = 2 + ((step * rise) % run) * 6 // run
        s.box(x, y + 1, z0, x, y + 1, z1, "snow", layers=str(layers))
        for z in (z0, z1):
            s.block(x, y, z, "spruce_stairs", facing="east" if single or x <= (x0 + x1) // 2 else "west", half="top")


def fishing_shed(s):
    # From the road the eave falls to the right, over the covered net rack.
    s.box(1, 0, 0, 15, 0, 11, SPRUCE)
    for x in range(5, 16):
        top = 5 + x // 4
        for z in (4, 11):
            s.box(x, 1, z, x, top - 1, z, SPRUCE)
        if x in (5, 15):
            s.box(x, 1, 4, x, top - 1, 11, SPRUCE)
    pitched_snow(s, 0, 16, 1, 12, 5, 1, 4, single=True)
    for x in (1, 5, 15):
        for z in (3, 11):
            s.box(x, 1, z, x, 4 + x // 4, z, "spruce_log")
    s.box(11, 2, 4, 13, 3, 4, "glass")
    s.box(7, 1, 4, 8, 3, 4, "air")
    for y, half in ((1, "lower"), (2, "upper")):
        s.block(7, y, 4, "spruce_door", facing="north", half=half, open="false", hinge="right")
    s.box(7, 3, 4, 8, 3, 4, SPRUCE)
    for x in (10, 14):
        s.box(x, 1, 2, x, 1, 3, "spruce_fence")
    s.box(7, 0, 0, 9, 0, 1, "spruce_stairs", facing="south")
    s.block(8, 5, 3, "spruce_log", axis="x")
    ceiling_lantern(s, 8, 4, 3)
    s.box(3, 1, 4, 4, 1, 4, "spruce_fence")
    s.box(2, 2, 5, 3, 3, 5, "cobweb")
    s.block(2, 1, 6, "barrel", facing="up")
    s.box(8, 2, 11, 10, 3, 11, "glass")
    s.block(10, 1, 10, "crafting_table")
    # Left shelves when looking towards the back window, right bench along the west wall.
    for y in (1, 3, 5):
        s.box(13, y, 5, 14, y, 10, "spruce_slab", type="top")
    for z in (6, 9):
        s.block(13, 2, z, "barrel", facing="west")
    s.box(6, 1, 5, 6, 1, 10, "spruce_planks")
    s.block(6, 2, 8, "lantern")
    s.box(5, 3, 5, 5, 3, 10, "stripped_spruce_log", axis="z")
    s.box(6, 5, 7, 14, 5, 7, "spruce_log", axis="x")
    ceiling_lantern(s, 10, 4, 7)
    s.block(11, 4, 10, "spruce_log", axis="x")
    ceiling_lantern(s, 11, 3, 10)
    s.block(8, 1, 9, "barrel", facing="up")
    # The timber stoop spans the front beneath the single-pitch bargeboard.
    for x in range(5,16):
        if x not in (7,8):
            s.box(x,1,2,x,1,3,"spruce_slab",type="bottom")
    s.block(9,1,3,"barrel",facing="up")
    s.block(10,1,2,"spruce_fence")
    s.block(14,1,2,"spruce_fence")
    s.box(11,2,4,13,4,4,"glass")
    s.block(9,5,3,"spruce_log",axis="z")
    ceiling_lantern(s,9,4,3)
    s.box(8,2,11,11,4,11,"glass")
    s.block(10,5,9,"spruce_log",axis="x")
    ceiling_lantern(s,10,4,9)
    s.box(7, 3, 11, 11, 4, 11, SPRUCE)
    s.box(8, 2, 11, 10, 3, 11, "glass")
    s.box(5, 5, 5, 14, 5, 10, "dark_oak_slab", type="top")
    ceiling_lantern(s, 9, 4, 9)
    for x in (5, 15):
        s.box(x, 1, 3, x, 5, 3, "spruce_log")
    s.box(6, 0, 1, 12, 0, 3, "spruce_planks")
    s.box(7, 0, 0, 10, 0, 0, "spruce_stairs", facing="south")
    s.box(11, 2, 4, 13, 4, 4, "glass")
    s.block(4, 2, 2, "barrel", facing="up")
    return Interior(((13, 2, 5), (13, 2, 8), (12, 1, 6), (12, 1, 9), (6, 2, 6),
                     (12, 1, 10), (3, 1, 9)), (), ((8, 1, 5), (10, 1, 8), (7, 1, 9)),
                    ((8, 1, 0), (8, 1, 4), (10, 1, 8), (7, 1, 9)))


def lake_rescue(s):
    # Twin five-wide segmented shutters beneath a shared nineteen-block timber gable.
    s.box(0, 0, 0, 32, 0, 21, "snow_block")
    s.box(6, 0, 0, 23, 0, 5, "packed_ice")
    s.box(7, 0, 5, 30, 0, 20, "stone")
    for x in (7, 23, 30):
        s.box(x, 1, 5, x, 6, 20, "spruce_planks")
    for z in (5, 20):
        s.box(7, 1, z, 30, 6, z, "spruce_planks")
        for x in range(6, 25):
            height = 7 + min(x - 6, 24 - x) * 2 // 3
            s.box(x, 6, z, x, height - 1, z, SPRUCE)
        s.box(8, 6, z, 22, 6, z, "red_concrete")
        s.box(9, 7, z, 21, 7, z, "orange_terracotta")
        s.box(12, 9, z, 18, 9, z, "glass")
        s.box(14, 10, z, 16, 10, z, "glass")
    pitched_snow(s, 6, 24, 3, 21, 7, 2, 3)
    for x in range(24, 33):
        roof = 7 - (x - 24) // 3
        s.box(x, roof, 3, x, roof, 21, SPRUCE)
        s.box(x, roof + 1, 3, x, roof + 1, 21, "snow", layers="4")
    s.box(24, 1, 5, 30, 5, 5, "orange_terracotta")
    for x in (7, 15, 23, 30):
        s.box(x, 1, 4, x, 2, 5, "cobblestone")
        s.box(x, 3, 4, x, 5, 5, "spruce_log")
    for left in (9, 17):
        s.box(left, 1, 5, left + 4, 2, 5, "iron_block")
        s.box(left, 3, 5, left + 4, 4, 5, "glass")
        s.box(left, 5, 4, left + 4, 5, 5, "stripped_spruce_log", axis="x")
        s.box(left, 0, 5, left + 4, 0, 19, "smooth_stone")
    s.box(25, 1, 5, 26, 3, 5, "air")
    for y, half in ((1, "lower"), (2, "upper")):
        s.block(26, y, 5, "spruce_door", facing="north", half=half, open="false", hinge="right")
    s.box(25, 3, 5, 26, 3, 5, SPRUCE)
    s.box(24, 0, 3, 27, 0, 4, "stone_bricks")
    s.box(24, 0, 2, 27, 0, 2, "stone_brick_stairs", facing="south")
    for x in (7, 23):
        s.box(x, 4, 6, x, 5, 19, "orange_terracotta")
        s.box(x, 5, 7, x, 5, 18, "red_terracotta")
    s.box(23, 3, 12, 23, 4, 16, "glass")
    s.box(28, 2, 5, 29, 3, 5, "glass")
    s.box(30, 2, 8, 30, 4, 16, "glass")
    s.box(23, 1, 10, 23, 4, 13, "air")
    s.box(15, 1, 20, 18, 4, 20, "air")
    s.box(8, 0, 20, 23, 0, 22, "smooth_stone")
    for x in (7, 15, 23, 27):
        s.block(x, 5, 3, "spruce_fence")
        ceiling_lantern(s, x, 4, 3)
    for z in (8, 15, 19):
        s.box(7, 7, z, 23, 7, z, "spruce_log", axis="x")
        for x in (10, 19):
            ceiling_lantern(s, x, 6, z)
    for z in (8, 14):
        s.box(11, 1, z + 1, 13, 1, z + 3, "oak_slab", type="bottom")
        for x, facing in ((10, "west"), (14, "east")):
            s.box(x, 1, z + 1, x, 1, z + 3, "oak_stairs", facing=facing)
        for end, facing in ((z, "north"), (z + 4, "south")):
            s.box(11, 1, end, 13, 1, end, "oak_stairs", facing=facing)
        s.box(11, 1, z + 2, 13, 1, z + 2, "oak_slab", type="top")
    for x0, x1 in ((1, 5), (8, 9)):
        for z in (6, 15):
            for x in (x0, x1):
                s.box(x, 1, z, x, 5, z, "spruce_log")
        for y in (1, 3, 5):
            s.box(x0, y, 7, x1, y, 14, "spruce_slab", type="top")
    for y in (1, 3):
        s.box(2, y + 1, 6, 4, y + 1, 6, "stripped_oak_log", axis="x")
    s.box(0, 6, 4, 6, 6, 17, SPRUCE)
    s.box(0, 7, 4, 6, 7, 17, "snow", layers="4")
    s.box(20, 1, 10, 22, 1, 17, SPRUCE)
    s.block(20, 2, 12, "lantern")
    s.block(21, 2, 13, "white_carpet")
    s.block(29, 1, 16, "cartography_table")
    for x,z in ((25,6),(24,12),(29,17),(18,10),(14,19),(8,16)):
        s.block(x, 5, z, "lantern", hanging="true")
        s.block(x, 6, z, "spruce_planks")
    for x in range(24,33):
        y=7-(x-24)//3
        s.block(x,y,2,"spruce_stairs",facing="west",half="top")
        s.block(x,y+1,3,"snow",layers="6")
    s.box(24,0,0,28,0,2,"cobblestone")
    s.box(24,1,3,28,1,4,"stone_bricks")
    s.box(25,1,3,25,1,4,"air")
    for x in (24,26,27,28):
        s.block(x,1,2,"stone_brick_stairs",facing="south")
    s.box(27,1,5,30,1,5,"spruce_log",axis="x")
    s.box(26,2,5,26,3,5,"spruce_planks")
    for y,half in ((1,"lower"),(2,"upper")):
        s.block(26,y,5,"spruce_door",facing="north",half=half)
    s.box(18,1,20,21,4,20,"glass")
    for z in (7,12,17):
        s.box(7,1,z,7,6,z,"spruce_log")
    for x in (9,17):
        s.box(x,2,5,x+4,2,5,"smooth_stone")
    # Overlapping the eaves and the outside stair lets the small side door
    # read separately from the two broad, metal-bottomed boat shutters.
    s.box(24, 4, 2, 30, 4, 3, "spruce_slab", type="top")
    for x in (24, 30):
        s.box(x, 1, 2, x, 1, 2, "stone_bricks")
        s.box(x, 2, 2, x, 4, 2, "spruce_log")
    for x in (9, 17):
        s.box(x, 1, 5, x + 4, 1, 5, "iron_block")
        for i in (0, 2, 4):
            s.block(x + i, 3, 5, "glass_pane")
    s.box(3, 1, 6, 4, 1, 15, "stripped_oak_log", axis="z")
    for x in (14, 18):
        s.block(x, 6, 10, "lantern", hanging="true")
        s.block(x, 7, 10, "spruce_log", axis="x")
    return Interior(((28,1,7),(29,1,8),(29,1,10),(29,1,12),(28,1,14),(27,1,17),
                     (28,1,19),(25,1,19),(20,2,11),(20,2,15),(21,2,17),(9,2,8),
                     (18,1,19),(8,1,18),(1,2,8),(5,2,14)),
                    ((25,1,8),(18,1,12),(16,1,17)),
                    ((25,1,5),(18,1,11),(15,1,10),(26,1,12),(19,1,15),(16,1,19)),
                    ((16,1,0),(25,1,4),(25,1,8),(23,1,11),(18,1,13),(16,1,21)))


def forestry(s):
    s.box(2, 0, 2, 18, 0, 17, SPRUCE)
    for z in (3, 17):
        s.box(2, 1, z, 18, 5, z, SPRUCE)
        s.box(2, 1, z, 18, 1, z, "mossy_cobblestone")
    for x in (2, 18):
        s.box(x, 1, 3, x, 5, 17, SPRUCE)
        s.box(x, 1, 3, x, 1, 17, "mossy_cobblestone")
        for z in (3, 8, 13, 17):
            s.box(x, 1, z, x, 5, z, POST)
    gable(s, 1, 19, 2, 18, 6, SPRUCE, "dark_oak")
    wall_window(s, 8, 12, 7, 8, 3, POST)
    s.box(5, 5, 11, 6, 11, 12, "cobblestone")
    s.box(5, 12, 11, 6, 12, 12, "mossy_stone_bricks")
    s.block(5, 13, 11, "stone_brick_slab", type="bottom")
    s.box(9, 0, 0, 13, 0, 3, "smooth_stone")
    s.box(10, 1, 3, 12, 3, 3, "air")
    door(s, 10, 1, 3)
    door(s, 12, 1, 3)
    s.box(8, 5, 1, 14, 5, 3, "dark_oak_planks")
    for x in (8, 14):
        s.box(x, 1, 2, x, 4, 2, POST)
    ceiling_lantern(s, 11, 4, 2)
    for x0, x1 in ((4, 8), (11, 16)):
        wall_window(s, x0, x1, 2, 3, 17, POST)
    s.box(2, 2, 9, 2, 3, 12, "glass")
    s.box(18, 2, 5, 18, 3, 8, "glass")
    s.box(19, 0, 3, 22, 0, 9, "cobblestone")
    s.box(18, 5, 3, 22, 5, 9, SPRUCE)
    snow(s, 19, 6, 4, 22, 8)
    s.box(22, 1, 4, 22, 4, 4, POST)
    for y in range(1, 4):
        s.box(19, y, 4, 22 - y, y, 8, "spruce_log", axis="z")
    for z in (3, 17):
        s.box(3, 1, z, 17, 2, z, "cobblestone")
    s.box(10, 1, 3, 12, 3, 3, "air")
    door(s, 10, 1, 3)
    for x, z in ((5, 1), (16, 1)):
        s.box(x, 1, z, x, 2, z, "mossy_stone_bricks")
        s.block(x, 3, z, "lantern")
    s.box(6, 2, 17, 14, 4, 17, "glass")
    for x in (5, 15):
        s.box(x, 2, 17, x, 5, 17, POST)
    for z in (7, 13):
        s.box(17, 3, z, 17, 4, z + 2, "chiseled_bookshelf", facing="west",
              slot_0_occupied="true", slot_2_occupied="true", slot_4_occupied="true")
    # Cartography bench, field-table and window seat use separate sides of the cabin.
    s.box(4, 1, 6, 4, 1, 11, "dark_oak_planks")
    s.box(4, 3, 6, 4, 3, 11, SPRUCE)
    s.box(8, 1, 15, 13, 1, 15, "dark_oak_stairs", facing="north")
    s.box(13, 1, 9, 15, 1, 11, "dark_oak_planks")
    s.block(13, 1, 9, "cartography_table")
    s.box(14, 2, 10, 15, 2, 10, "lectern", facing="east")
    s.box(12, 1, 9, 12, 1, 11, "green_carpet")
    s.box(17, 1, 8, 17, 3, 11, "bookshelf")
    for x in (2, 18):
        for z in (9, 10, 11):
            s.box(x, 2, z, x, 4, z, "glass")
    for z in (2, 3):
        s.box(4, 1, z, 7, 2, z, "mossy_cobblestone")
    for x, z in ((8, 7), (11, 11), (15, 14)):
        ceiling_lantern(s, x, 4, z)
        s.block(x, 5, z, "spruce_log", axis="x")
        s.block(x, 0, z, "spruce_planks")
    for y in (1,2,3):
        for x in range(19,24-y):
            s.box(x,y,2,x,y,6,"spruce_log",axis="z")
    s.box(18,5,1,22,5,8,"dark_oak_planks")
    s.box(18,6,1,22,6,8,"snow",layers="4")
    for z in (5,7,9,11,13):
        s.box(2,1,z,2,2,z,"mossy_cobblestone")
    for z in (7,10,13):
        s.box(4,3,z,4,3,z+1,"spruce_trapdoor",open="true",facing="east")
    s.box(17,2,6,17,5,12,"spruce_planks")
    for x in (5,15):
        s.block(x,3,16,"lantern")
    # Lower the wall plate to meet the roof on both sides of the cabin.
    for x in (2, 18):
        s.box(x, 5, 3, x, 6, 17, "spruce_log", axis="z")
        for z in (4, 9, 15):
            s.box(x, 1, z, x, 2, z, "cobblestone")
    s.box(5, 10, 11, 6, 14, 12, "cobblestone")
    s.box(5, 15, 11, 6, 15, 12, "mossy_stone_bricks")
    s.block(5, 16, 11, "campfire", lit="true")
    s.box(9, 1, 1, 13, 1, 2, "stone_brick_stairs", facing="south")
    s.box(10, 1, 2, 12, 1, 3, "air")
    s.box(8, 1, 2, 8, 2, 3, "stone_bricks")
    s.box(14, 1, 2, 14, 2, 3, "stone_bricks")
    s.box(5, 5, 5, 16, 5, 16, "spruce_slab", type="top")
    for z in (6, 11, 15):
        s.box(4, 5, z, 17, 5, z, "spruce_log", axis="x")
    s.box(12, 1, 9, 12, 1, 10, "cartography_table")
    s.block(14, 1, 9, "cartography_table")
    s.box(3, 1, 12, 3, 4, 15, "barrel", facing="east")
    for x in (8, 13):
        s.block(x, 4, 13, "lantern", hanging="true")
    # The bench sits below a single framed window, beside the wall atlas.
    s.box(3, 2, 17, 16, 4, 17, SPRUCE)
    s.box(8, 2, 17, 13, 4, 17, "glass")
    for x in (7, 14):
        s.box(x, 1, 17, x, 5, 17, POST)
    s.box(17, 1, 8, 17, 2, 13, "mossy_cobblestone")
    s.box(17, 3, 9, 17, 5, 13, SPRUCE)
    return Interior(
        crates=((5, 1, 4), (4, 2, 8), (4, 2, 10), (5, 1, 15), (6, 1, 15), (7, 1, 16),
                (14, 1, 16), (15, 1, 16), (16, 1, 16), (16, 1, 13), (17, 1, 6), (16, 1, 5)),
        posts=((11, 1, 5), (9, 1, 12)),
        lights=((11, 1, 4), (14, 1, 12), (10, 1, 14)),
        route=((11, 1, 0), (11, 1, 7), (12, 1, 12), (10, 1, 14)),
    )


def bed(s, x, y, z):
    s.block(x, y, z, "red_bed", facing="south", occupied="false", part="foot")
    s.block(x, y, z + 1, "red_bed", facing="south", occupied="false", part="head")


def dormitory(s):
    s.box(13, 0, 0, 19, 0, 15, "gravel")
    for left in (2, 20):
        right = left + 10
        s.box(left, 0, 2, right, 0, 21, SPRUCE)
        for z in (2, 21):
            s.box(left, 1, z, right, 6, z, POST)
            s.box(left, 1, z, right, 1, z, "cobblestone")
            wall_window(s, left + 4, left + 6, 3, 5, z, POST)
        for x in (left, right):
            s.box(x, 1, 2, x, 6, 21, SPRUCE)
            s.box(x, 1, 2, x, 1, 21, "cobblestone")
            for z in (2, 7, 12, 17, 21):
                s.box(x, 1, z, x, 6, z, POST)
            for z in (4, 8, 15, 18):
                s.box(x, 3, z, x, 4, z + 1, "glass")
        gable(s, left - 1, right + 1, 1, 22, 7, SPRUCE, "dark_oak")
        for z in (6, 12, 18):
            s.box(left + 1, 6, z, right - 1, 6, z, "spruce_log", axis="x")
            ceiling_lantern(s, left + 5, 5, z)
            s.block(left + 5, 0, z, "shroomlight")
        for x in (left + 2, right - 2):
            for z in (4, 17):
                bed(s, x, 1, z)
                s.box(x, 3, z, x, 3, z + 1, SPRUCE)
                bed(s, x, 4, z)
                s.box(x - 1, 1, z + 1, x - 1, 4, z + 1, POST)
                s.box(x - 1, 1, z, x - 1, 4, z, "ladder", facing="north")
        s.box(left + 4, 1, 8, left + 6, 1, 8, "green_carpet")
        s.box(left + 3, 1, 19, left + 3, 2, 20, "bookshelf")
        s.box(right - 3, 1, 19, right - 3, 2, 20, "barrel", facing="north")
    for x in (12, 20):
        s.box(x, 1, 3, x, 2, 9, "cobblestone")
    for x in (13, 19):
        s.block(x, 1, 2, "cobblestone_wall")
        s.block(x, 2, 2, "lantern")
    for left in (2, 20):
        for z in (2, 21):
            s.box(left + 1, 1, z, left + 9, 2, z, "cobblestone")
            s.box(left + 4, 3, z, left + 6, 5, z, "glass")
        s.box(left + 4, 1, 20, left + 6, 3, 21, "air")
        for x in (left + 2, left + 8):
            for z in (7, 8, 12, 13):
                s.block(x, 1, z, "red_wool")
                s.block(x, 3, z, "spruce_slab", type="top")
                s.block(x, 4, z, "red_carpet")
        for z in range(3, 21):
            s.box(left + 4, 0, z, left + 6, 0, z, "green_wool")
        for z in (4, 17):
            for dx in (2, 8):
                s.box(left + dx + 1, 1, z + 1, left + dx + 1, 4, z + 1, POST)
                s.box(left + dx + 1, 1, z, left + dx + 1, 4, z, "ladder", facing="north")
    s.box(12, 0, 10, 20, 0, 15, "stone_bricks")
    for z in (10, 15):
        s.box(12, 1, z, 20, 4, z, "glass")
        for x in (12, 16, 20):
            s.box(x, 1, z, x, 4, z, POST)
    s.box(12, 5, 9, 20, 5, 16, SPRUCE)
    snow(s, 13, 6, 10, 19, 15)
    s.box(15, 1, 10, 17, 3, 10, "air")
    s.box(15, 1, 15, 17, 3, 15, "air")
    for x in (12, 20):
        s.box(x, 1, 11, x, 3, 14, "air")
    for y, half in ((1, "lower"), (2, "upper")):
        s.block(15, y, 10, "spruce_door", facing="north", half=half, open="false", hinge="left")
    for x in (14, 18):
        ceiling_lantern(s, x, 4, 12)
    for left in (2,20):
        for x in (left,left+10):
            s.box(x,2,1,x,6,1,"spruce_log")
            s.block(x,1,1,"cobblestone")
        s.box(left+4,3,2,left+6,5,2,SPRUCE)
        s.box(left+5,3,2,left+5,5,2,"glass")
        for dx in (2,8):
            for z in (7,12):
                bed(s,left+dx,1,z)
                bed(s,left+dx,4,z)
                s.box(left+dx-1,1,z+1,left+dx-1,4,z+1,POST)
                s.box(left+dx-1,1,z,left+dx-1,4,z,"ladder",facing="north")
        for x in range(left+1,left+10):
            s.box(x,5,4,x,5,19,"spruce_planks")
        for z in (6,12,18):
            s.block(left+5,4,z,"lantern",hanging="true")
        s.box(left+2,1,15,left+8,4,15,"spruce_planks")
        s.box(left+4,1,15,left+6,3,15,"air")
    for x in (13,19):
        s.block(x,2,2,"spruce_fence")
        s.block(x,3,2,"lantern")
    # Two low wings frame the entrance at the end of the yard. Their gables
    # have horizontal timber infill and raised stone corners.
    for left in (2, 20):
        for x in range(left - 1, left + 12):
            distance = min(x - left + 1, left + 11 - x)
            new_y = 5 + distance // 2
            for z in range(1, 23):
                s.box(x, new_y + 1, z, x, 12, z, "air")
                s.block(x, new_y, z, "dark_oak_planks")
                s.block(x, new_y + 1, z, "snow", layers="3" if distance % 2 else "6")
            if left <= x <= left + 10:
                for z in (2, 21):
                    s.box(x, 5, z, x, new_y - 1, z, "spruce_planks")
        for x in (left, left + 10):
            s.box(x, 1, 1, x, 2, 1, "cobblestone")
            s.box(x, 3, 1, x, 4, 1, "spruce_log")
        s.box(left + 4, 2, 2, left + 6, 4, 2, "spruce_planks")
        s.box(left + 5, 2, 2, left + 5, 3, 2, "glass")
        s.box(left + 4, 6, 2, left + 6, 6, 2, "spruce_log", axis="x")
        # Bunk ladders and frames sit together, the central turn stays open.
        for x in (left + 2, left + 8):
            for z in (7, 12):
                s.box(x, 2, z, x, 2, z + 1, "spruce_slab", type="top")
                bed(s, x, 3, z)
                s.box(x, 4, z, x, 4, z + 1, "air")
        for z in (15, 21):
            for y, half in ((1,"lower"), (2,"upper")):
                s.block(left + 4, y, z, "spruce_door", facing="north", half=half)
        for x in (left + 3, left + 7):
            s.block(x, 4, 8, "lantern", hanging="true")
    s.box(12, 5, 9, 20, 5, 16, "dark_oak_planks")
    s.box(12, 6, 9, 20, 6, 16, "snow", layers="4")
    return Interior(
        crates=tuple((left + dx, 1, z) for left in (2, 20)
                     for dx, z in ((1, 9), (3, 10), (4, 12), (3, 16), (8, 10), (9, 9))),
        posts=((16, 1, 12), (7, 1, 12), (25, 1, 12)),
        lights=((16, 1, 11), (7, 1, 6), (7, 1, 17), (25, 1, 7), (25, 1, 17)),
        route=((16, 1, 0), (16, 1, 12), (7, 1, 12), (7, 1, 18), (25, 1, 12), (25, 1, 18)),
    )


def grit_shelter(s):
    s.box(2, 0, 0, 20, 0, 13, "gravel")
    s.box(2, 1, 11, 20, 5, 11, "cobblestone")
    s.box(2, 1, 4, 2, 4, 11, "cobblestone")
    s.box(20, 1, 4, 20, 4, 11, "cobblestone")
    for x in (2, 8, 14, 20):
        s.box(x, 1, 4, x, 6, 4, "spruce_log")
        s.box(x, 1, 6, x, 3, 11, "cobblestone")
        s.box(x, 6, 4, x, 6, 12, "spruce_log", axis="z")
    s.box(1, 7, 2, 21, 7, 12, "dark_oak_planks")
    s.box(1, 7, 2, 21, 7, 2, "dark_oak_log", axis="x")
    s.box(1, 6, 2, 21, 6, 2, "spruce_slab", type="top")
    snow(s, 2, 8, 3, 20, 11)
    for left, aggregate in ((3, "gravel"), (9, "sand"), (15, "andesite")):
        for y in range(1, 4):
            s.box(left, y, 6 + y, left + 3, y, 10, aggregate)
        s.block(left + 4, 1, 10, "cauldron")
        for z in (4, 9):
            s.box(left, 6, z, left + 4, 6, z, "spruce_log", axis="x")
            ceiling_lantern(s, left + 2, 5, z)
        s.block(left + 2, 0, 5, "shroomlight")
    for x in range(2, 21):
        s.block(x, 0, 5, "yellow_terracotta" if x % 2 == 0 else "black_terracotta")
    for x in (2, 8, 14, 20):
        s.box(x, 1, 5, x, 2, 7, "cobblestone")
    for x in (4, 10, 16):
        s.block(x, 5, 11, "spruce_trapdoor", open="true", facing="north")
    for x in range(1, 22):
        s.block(x, 8, 2, "snow", layers="4")
        s.block(x, 6, 1, "dark_oak_slab", type="top")
    for x in (2, 20):
        for z in range(1, 8):
            s.box(x, 1, z, x, 1 + z // 3, z, "cobblestone")
    s.block(20, 0, 8, "cobblestone")
    s.block(18, 1, 4, "crafting_table")
    # A five-block apron runs crosswise in front of the bins. The roof rests
    # on its end piers, so a player can see all three materials from one end.
    s.box(1,7,0,21,7,3,"dark_oak_planks")
    s.box(1,8,0,21,8,3,"snow",layers="4")
    for x in (8,14):
        s.box(x,1,4,x,5,4,"air")
    for x in (2,20):
        s.box(x,1,1,x,6,1,POST)
    s.box(2,1,3,2,5,10,"cobblestone")
    s.box(2,2,6,2,4,9,"spruce_planks")
    s.block(3,1,4,"chest",facing="east")
    s.block(3,1,5,"barrel",facing="east")
    for x in (5,11,17):
        s.box(x,6,3,x,6,7,"spruce_log",axis="z")
        ceiling_lantern(s,x,5,3)
    for left, aggregate in ((3, "gravel"), (9, "sand"), (15, "andesite")):
        for rise in range(1, 4):
            s.box(left, rise, 5 + rise, left + 3, rise, 10, aggregate)
        s.block(left + 2, 5, 4, "lantern", hanging="true")
    for x in (1, 21):
        for z in range(1, 8):
            s.box(x, 1, z, x, min(4, 1 + z // 2), z, "cobblestone")
    s.box(1, 6, 0, 21, 6, 0, "dark_oak_log", axis="x")
    s.box(3, 1, 9, 3, 4, 10, "spruce_planks")
    s.box(2, 1, 0, 2, 6, 9, "cobblestone")
    s.box(2, 3, 2, 2, 4, 6, "spruce_planks")
    s.block(3, 1, 3, "chest", facing="east")
    for x in (5, 11, 17):
        s.box(x, 6, 0, x, 6, 11, "spruce_log", axis="z")
    for x in range(3, 20):
        s.block(x, 0, 3, "yellow_concrete" if x % 2 else "black_concrete")
    return Interior(
        crates=((4, 1, 4), (6, 1, 4), (7, 1, 7), (9, 1, 4),
                (13, 1, 7), (17, 1, 4), (19, 1, 5)),
        posts=(),
        lights=((11, 1, 4), (5, 1, 5), (16, 1, 5)),
        route=((11, 1, 0), (11, 1, 4), (5, 1, 5), (16, 1, 5)),
    )


def snowplow(s):
    s.box(2, 0, 2, 34, 0, 24, "polished_andesite")
    s.box(14, 0, 0, 22, 0, 26, "gray_concrete")
    for z in (3, 24):
        s.box(2, 1, z, 34, 6, z, "yellow_terracotta")
        s.box(2, 1, z, 34, 1, z, STONE)
        s.box(10, 7, z, 34, 9, z, "yellow_terracotta")
    for x in (2, 10, 34):
        s.box(x, 1, 3, x, 6 if x == 2 else 9, 24, "yellow_terracotta")
        for z in (3, 9, 15, 21, 24):
            s.box(x, 1, z, x, 6 if x == 2 else 9, z, STONE)
    s.box(1, 7, 2, 10, 7, 25, STONE)
    s.box(9, 10, 2, 35, 10, 25, "polished_deepslate")
    s.box(9, 10, 2, 35, 10, 2, STONE)
    s.box(9, 11, 2, 35, 11, 2, "stone_brick_slab", type="bottom")
    snow(s, 2, 8, 3, 8, 24)
    snow(s, 10, 11, 3, 33, 24)
    for z, left, right in ((3, 15, 21), (24, 15, 21), (3, 25, 31)):
        s.box(left, 1, z, right, 5, z, "air")
        s.box(left - 1, 1, z, left - 1, 6, z, STONE)
        s.box(right + 1, 1, z, right + 1, 6, z, STONE)
        s.box(left - 1, 6, z - 1, right + 1, 6, z, STONE)
        for x in (left - 1, right + 1):
            ceiling_lantern(s, x, 4, z - 1)
    for x in (15, 21, 25, 31):
        for z in range(4, 24):
            if z % 5 != 1:
                s.block(x, 0, z, "light_gray_concrete")
    s.box(3, 1, 3, 3, 3, 3, "air")
    wall_window(s, 7, 10, 2, 4, 3, STONE)
    s.box(5, 1, 3, 7, 3, 3, "air")
    door(s, 6, 1, 3)
    s.box(4, 4, 1, 8, 4, 3, STONE)
    for x in (4, 8):
        s.box(x, 1, 2, x, 3, 2, POST)
    for x in (10, 22, 33):
        s.box(x, 8, 3, x + 1, 8, 3, "polished_deepslate")
        s.block(x, 9, 2, "stone_brick_stairs", facing="south", half="top")
    s.box(10, 1, 15, 10, 3, 18, "air")
    wall_window(s, 4, 8, 2, 4, 24, POST)
    for z in (5, 10, 15, 20):
        s.box(11, 8, z, 33, 8, z, "polished_deepslate")
        for x in (13, 18, 24, 31):
            ceiling_lantern(s, x, 7, z)
            s.block(x, 0, z, LAMP)
        s.block(7, 0, z, LAMP)
        s.block(7, 5, z, LAMP)
    for z in (7, 13, 19):
        s.box(11, 7, z, 33, 7, z, "polished_andesite")
    s.box(3, 1, 6, 3, 1, 15, SPRUCE)
    s.box(3, 3, 6, 3, 3, 15, SPRUCE)
    s.block(4, 1, 16, "smithing_table")
    s.block(4, 1, 17, "crafting_table")
    s.box(11, 1, 6, 11, 1, 12, SPRUCE)
    s.box(11, 3, 6, 11, 3, 12, SPRUCE)
    # Block-built plow: offset into the second bay with a walkable lane on both sides.
    s.box(25, 1, 8, 31, 1, 8, "iron_trapdoor", half="top")
    s.box(24, 2, 8, 32, 2, 8, "orange_terracotta")
    s.box(25, 2, 9, 31, 2, 18, "gray_concrete")
    for x in (25, 31):
        for z in (11, 16):
            s.box(x, 1, z, x, 2, z + 1, "black_concrete")
            s.block(x, 2, z, "polished_blackstone_button", facing="west" if x == 25 else "east", face="wall")
    s.box(26, 3, 10, 30, 3, 17, "orange_terracotta")
    for z in (12, 15):
        s.box(26, 4, z, 30, 5, z, "gray_stained_glass")
    for x in (26, 30):
        s.box(x, 4, 13, x, 5, 14, "gray_stained_glass")
    s.box(25, 6, 12, 31, 6, 15, "polished_andesite_slab", type="bottom")
    for x in range(25, 32):
        s.block(x, 1, 7, "iron_trapdoor", half="top", facing="north")
        s.block(x, 2, 7, "cut_red_sandstone_stairs", facing="south")
    for x in (25, 31):
        s.block(x, 3, 10, "ochre_froglight")
    s.box(26, 4, 12, 30, 5, 12, "glass")
    for x in (26, 30):
        s.box(x, 4, 12, x, 5, 12, "light_gray_concrete")
    s.block(27, 7, 13, "ochre_froglight")
    s.block(29, 7, 13, "ochre_froglight")
    # Wheel hubs sit on the outside faces. The orange mouldboard reaches
    # from the gray cutting edge up to the smaller bonnet and twin headlamps.
    for x in range(25,32):
        s.block(x,1,7,"iron_block")
        s.block(x,2,7,"cut_red_sandstone")
        s.block(x,3,8,"cut_red_sandstone_stairs",facing="south")
    for x in (25,31):
        s.block(x,3,10,"ochre_froglight")
        for z in (11,16):
            side=x-1 if x==25 else x+1
            s.block(side,1,z,"polished_blackstone_button",face="wall",facing="west" if x==25 else "east")
    for x in (27,29):
        s.block(x,7,13,"orange_stained_glass")
        s.block(x,6,13,"ochre_froglight")
    return Interior(
        crates=((12, 1, 4), (11, 2, 7), (11, 2, 9), (11, 2, 11), (11, 1, 21), (12, 1, 22),
                (4, 1, 5), (4, 1, 10), (4, 1, 12), (6, 1, 12), (5, 1, 18), (5, 1, 19),
                (26, 1, 20), (28, 1, 21), (30, 1, 21), (32, 1, 21)),
        posts=((18, 1, 5), (18, 1, 15), (28, 1, 20)),
        lights=((18, 1, 5), (23, 1, 13), (32, 1, 14), (7, 1, 17), (18, 1, 23)),
        route=((18, 1, 0), (18, 1, 10), (7, 1, 17), (32, 1, 14), (18, 1, 26)),
    )


def avalanche(s):
    s.box(2, 0, 2, 16, 0, 13, SPRUCE)
    s.box(7, 0, 0, 11, 0, 3, "polished_andesite")
    for z in (3, 13):
        s.box(2, 1, z, 16, 5, z, "light_gray_concrete")
        s.box(2, 1, z, 16, 1, z, STONE)
        for x in (4, 12, 15):
            s.box(x, 3, z, x + 1, 3, z, "light_blue_stained_glass")
    for x in (2, 16):
        s.box(x, 1, 3, x, 5, 13, "light_gray_concrete")
        s.box(x, 1, 3, x, 1, 13, STONE)
        for z in (6, 9, 11):
            s.box(x, 3, z, x, 3, z + 1, "light_blue_stained_glass")
    s.box(1, 6, 2, 17, 6, 14, STONE)
    s.box(2, 7, 3, 16, 7, 13, "polished_andesite_slab", type="bottom")
    snow(s, 3, 8, 4, 15, 12)
    s.box(8, 1, 3, 10, 3, 3, "air")
    door(s, 8, 1, 3)
    for x in (7, 11):
        s.box(x, 1, 2, x, 5, 2, STONE)
    s.box(7, 5, 1, 11, 5, 3, "stone_brick_slab", type="top")
    ceiling_lantern(s, 9, 4, 2)
    s.box(2, 7, 3, 16, 7, 13, "smooth_stone")
    s.box(2, 8, 3, 16, 8, 13, "snow", layers="2")
    for z in (5, 12):
        s.block(13, 8, z, "polished_deepslate_wall")
    s.box(13, 7, 10, 13, 8, 10, "polished_andesite_wall")
    s.block(13, 9, 10, "redstone_torch")
    for x in (2, 5, 13, 16):
        s.box(x, 1, 1, x, 2, 1, STONE)
        snow(s, x, 3, 1, x, 1)
    s.box(3, 1, 1, 4, 1, 1, "spruce_fence")
    s.box(14, 1, 1, 15, 1, 1, "spruce_fence")
    s.box(8, 1, 8, 11, 1, 9, "cartography_table")
    s.block(10, 2, 8, "lectern", facing="north")
    s.block(11, 2, 9, "light_weighted_pressure_plate")
    for x in (8, 11):
        s.block(x, 1, 7, "oak_trapdoor", open="true", facing="north")
    s.box(7, 0, 11, 11, 0, 12, "gray_wool")
    for x in (2, 16):
        s.box(x, 1, 3, x, 2, 13, STONE)
    for x in (2, 16):
        s.box(x, 2, 2, x, 3, 2, STONE)
    s.block(13, 8, 10, "iron_bars")
    s.block(14, 8, 10, "iron_trapdoor", half="bottom", open="true", facing="east")
    s.box(3, 1, 6, 3, 1, 10, SPRUCE)
    s.box(3, 3, 6, 3, 3, 10, SPRUCE)
    for x, z in ((7, 6), (12, 7), (7, 10), (12, 11)):
        s.block(x, 0, z, "spruce_planks")
        ceiling_lantern(s, x, 5, z)
    # The recessed porch sits beside the three narrow observation slots.
    s.box(6, 1, 1, 14, 5, 2, "air")
    s.box(3, 1, 3, 15, 5, 3, "light_gray_concrete")
    s.box(3, 1, 3, 15, 2, 3, "stone_bricks")
    for x in (4, 7, 10):
        s.box(x, 3, 3, x + 1, 3, 3, "glass")
    for x in (12, 16):
        s.box(x, 1, 1, x, 5, 2, "stone_bricks")
    s.box(12, 5, 1, 16, 5, 3, "stone_brick_slab", type="top")
    s.box(13, 1, 3, 15, 3, 3, "air")
    door(s, 14, 1, 3, "north")
    s.block(14, 4, 2, "lantern", hanging="true")
    s.box(13, 8, 10, 13, 11, 10, "iron_bars")
    for x in (12, 14):
        s.block(x, 10, 10, "iron_trapdoor", open="true", facing="east" if x == 12 else "west")
    s.block(13, 12, 10, "lightning_rod", facing="up")
    for z in (5, 7, 9):
        s.block(3, 4, z, "barrel", facing="east")
    s.box(9, 0, 0, 15, 0, 3, "stone_bricks")
    for x in (8, 11):
        s.block(x, 1, 7, "oak_trapdoor", facing="north", open="true")
    s.block(14, 4, 3, "ochre_froglight")
    s.box(14, 5, 3, 15, 5, 3, "smooth_stone")
    return Interior(
        crates=((3, 2, 6), (3, 2, 8), (3, 2, 10), (5, 1, 12), (6, 1, 12), (13, 1, 12), (14, 1, 12)),
        posts=(),
        lights=((14, 1, 4), (10, 1, 7), (7, 1, 10), (12, 1, 11)),
        route=((9, 1, 0), (9, 1, 6), (10, 1, 7), (12, 1, 10), (8, 1, 11)),
    )


def radio_relay(s):
    s.box(2, 0, 2, 24, 0, 18, "smooth_stone")
    s.box(11, 0, 0, 15, 0, 2, "stone_bricks")
    for z in (2, 18):
        s.box(2, 1, z, 24, 6, z, "light_gray_concrete")
        s.box(2, 1, z, 24, 1, z, STONE)
        s.box(2, 3, z, 24, 3, z, "blue_concrete")
        for left, right in ((4, 9), (17, 22)):
            wall_window(s, left, right, 3, 4, z, "blue_concrete")
    for x in (2, 24):
        s.box(x, 1, 2, x, 6, 18, "light_gray_concrete")
        s.box(x, 1, 2, x, 1, 18, STONE)
        s.box(x, 3, 2, x, 3, 18, "blue_concrete")
    s.box(1, 7, 1, 25, 7, 19, STONE)
    s.box(2, 8, 2, 24, 8, 18, "light_gray_concrete")
    snow(s, 3, 9, 3, 23, 17)
    for z in (2, 18):
        s.box(12, 1, z, 14, 3, z, "air")
    for x in (11, 15):
        s.box(x, 1, 1, x, 5, 1, STONE)
    s.box(11, 5, 0, 15, 5, 3, STONE)
    ceiling_lantern(s, 13, 4, 1)

    for x in (2, 24):
        for z in (5, 11):
            s.box(x, 3, z, x, 4, z + 3, "glass")
            s.box(x, 2, z, x, 2, z + 3, "blue_concrete")
    # Four piers meet a solid roof footing; square diaphragms break up the open steel shaft.
    s.box(14, 9, 10, 22, 9, 18, "polished_deepslate")
    for x in (15, 21):
        for z in (11, 17):
            s.box(x, 10, z, x, 25, z, "polished_deepslate")
            s.block(x, 26, z, "polished_deepslate_wall")
            s.block(x, 27, z, "redstone_torch")
    for y in (11, 15, 19, 23, 25):
        for x in (15, 21):
            s.box(x, y, 11, x, y, 17, "polished_deepslate")
        for z in (11, 17):
            s.box(15, y, z, 21, y, z, "polished_deepslate")
        for x in (17, 19):
            for z in (11, 17):
                s.box(x, y + 1, z, x, min(y + 3, 25), z, "iron_bars")
    for x in (13, 23):
        s.box(x, 22, 12, x, 25, 15, "iron_trapdoor", half="bottom",
              facing="east" if x == 13 else "west", open="true")
    for x, z in ((5, 5), (7, 14)):
        s.box(x, 9, z, x + 2, 10, z + 2, "smooth_stone")
        for px in (x, x + 2):
            s.block(px, 10, z, "iron_trapdoor", facing="north", open="true")

    for z in (5, 9, 13):
        s.box(3, 1, z, 7, 1, z + 1, "smooth_quartz")
        s.box(4, 2, z + 2, 5, 2, z + 2, "polished_andesite_stairs", facing="north")
        s.box(3, 3, z, 3, 5, z + 2, "observer", facing="east")
        s.block(3, 4, z + 1, "ochre_froglight")
        s.block(6, 2, z, "lever", face="floor", facing="south", powered="false")
        s.box(20, 1, z, 23, 1, z + 1, "smooth_quartz")
        s.block(22, 2, z, "observer", facing="west")
    s.box(9, 1, 3, 17, 5, 3, "light_gray_concrete")
    s.box(12, 1, 3, 14, 4, 3, "air")
    for x in (10, 16):
        s.box(x, 1, 5, x, 5, 5, "light_gray_concrete")
        s.block(x, 3, 5, "blue_concrete")
    for z in (6, 9, 12):
        s.block(3, 4, z, "redstone_lamp", lit="true")
        s.block(2, 4, z, "redstone_block")
        s.block(5, 2, z, "redstone_lamp", lit="true")
        s.block(5, 1, z, "redstone_block")
    for z in (5, 10, 15):
        s.box(3, 6, z, 23, 6, z, "smooth_stone")
        for x in (7, 13, 19):
            ceiling_lantern(s, x, 5, z)
            s.block(x, 0, z, LAMP)
    s.box(9, 1, 4, 17, 5, 4, "light_gray_concrete")
    s.box(12, 1, 4, 14, 3, 4, "air")
    s.box(9, 3, 4, 11, 3, 4, "blue_concrete")
    s.box(15, 3, 4, 17, 3, 4, "blue_concrete")
    for z in (6, 10, 14):
        s.box(5, 1, z, 7, 1, z, "smooth_quartz")
        s.block(6, 2, z, "redstone_lamp", lit="true")
        s.block(6, 1, z, "redstone_block")
        s.block(7, 2, z, "lever", face="floor")
        s.box(20, 1, z, 22, 1, z, "smooth_quartz")
        s.block(20, 2, z, "lever", face="floor")
        s.block(21, 2, z, "redstone_lamp", lit="true")
        s.block(21, 1, z, "redstone_block")
    for z in (6, 9, 12):
        s.block(2, 4, z, "light_gray_concrete")
        s.block(3, 4, z, "ochre_froglight")
    s.block(13, 1, 1, "chest", facing="south")
    for x in (12, 14):
        door(s, x, 1, 2, "north")
    # The radio operators sit in a separate bay within the tall tower base.
    for z in range(6, 15):
        s.box(6, 2, z, 6, 4, z, "observer", facing="east")
        s.block(6, 5, z, "smooth_stone_slab", type="top")
        s.block(7, 1, z, "air" if z in (8, 9, 11) else "smooth_quartz")
        if z in (7, 10, 13):
            s.block(6, 3, z, "redstone_lamp", lit="true")
            s.block(5, 3, z, "redstone_block")
            s.block(7, 2, z, "lever", face="floor", facing="east")
        if z not in (9, 10):
            s.box(17, 1, z, 17, 5, z, "light_gray_concrete")
            s.block(17, 2, z, "blue_concrete")
            s.box(17, 3, z, 17, 4, z, "glass")
    for z in (6, 12):
        s.block(16, 1, z, "smooth_quartz")
        s.block(16, 2, z, "redstone_lamp", lit="true")
        s.block(17, 2, z, "redstone_block")
    return Interior(
        crates=((8, 1, 4), (8, 1, 6), (8, 1, 8), (8, 1, 11), (8, 1, 14), (10, 1, 16),
                (19, 1, 4), (19, 1, 6), (19, 1, 9), (19, 1, 12), (19, 1, 15), (18, 1, 16)),
        posts=((13, 1, 5), (16, 1, 10), (13, 1, 15)),
        lights=((13, 1, 3), (7, 1, 8), (13, 1, 11), (18, 1, 15)),
        route=((13, 1, 0), (13, 1, 7), (7, 1, 8), (13, 1, 13), (18, 1, 15), (13, 1, 18)),
    )


def field_infirmary(s):
    s.box(3, 0, 2, 27, 0, 20, "smooth_quartz")
    s.box(12, 0, 0, 18, 0, 3, STONE)
    for z in (3, 20):
        s.box(3, 1, z, 27, 6, z, "white_concrete")
        s.box(3, 2, z, 27, 2, z, "red_terracotta")
        for x in (6, 9, 21, 24):
            s.box(x, 3, z, x + 1, 4, z, "glass")
    for x in (3, 27):
        s.box(x, 1, 3, x, 6, 20, "white_concrete")
        s.box(x, 2, 3, x, 2, 20, "red_terracotta")
        for z in (3, 8, 14, 20):
            s.box(x, 1, z, x, 6, z, POST)
        for z in (5, 10, 17):
            s.box(x, 3, z, x, 4, z + 1, "glass")
    gable(s, 2, 28, 2, 21, 7, "white_concrete", "dark_oak", slope=(1, 2))
    s.box(14, 8, 3, 16, 11, 3, "red_terracotta")
    s.box(12, 9, 3, 18, 10, 3, "red_terracotta")
    s.box(12, 6, 0, 18, 6, 4, "dark_oak_planks")
    snow(s, 12, 7, 1, 18, 3)
    for x in (12, 18):
        s.box(x, 1, 2, x, 5, 2, POST)
        s.block(x, 1, 2, STONE)
    for x in (13, 17):
        ceiling_lantern(s, x, 5, 2)
    for z in (3, 20):
        s.box(14, 1, z, 16, 4, z, "air")
        door(s, 14, 1, z)
        door(s, 16, 1, z)
    for z in (7, 12, 17):
        s.box(4, 6, z, 26, 6, z, "spruce_log", axis="x")
        for x in (8, 15, 22):
            ceiling_lantern(s, x, 5, z)
            s.block(x, 0, z, LAMP)
    for z in (7, 13, 17):
        for x, direction in ((6, -1), (24, 1)):
            facing = "west" if direction < 0 else "east"
            s.block(x, 1, z, "white_bed", facing=facing, part="foot", occupied="false")
            s.block(x + direction, 1, z, "white_bed", facing=facing, part="head", occupied="false")
            s.block(x + 2 * direction, 1, z, "spruce_planks")
            s.block(x + 2 * direction, 2, z, "lantern", hanging="false")
    for x in (3, 27):
        for z in (6, 11, 16):
            s.box(x, 3, z, x, 5, z + 2, "glass")
    for z in (4, 18):
        for x in (5, 25):
            s.block(x, 2, z, "potted_fern")
            s.block(x, 1, z, "spruce_planks")
    # Curtains are held by timber at the ends, with sufficient room to enter the bays.
    for z in (9, 15):
        for x0, x1 in ((22, 26),):
            s.box(x0, 4, z, x1, 4, z, "spruce_log", axis="x")
            for x in (x0, x1):
                s.box(x, 1, z, x, 4, z, POST)
            for x in range(x0 + 1, x1):
                s.block(x, 3, z + 1, "white_wall_banner", facing="south")
    s.box(8, 1, 18, 12, 1, 18, "smooth_quartz")
    s.block(8, 2, 18, "brewing_stand")
    s.block(10, 2, 18, "brewing_stand")
    s.box(18, 1, 18, 21, 1, 18, "smooth_quartz")
    s.box(5, 1, 4, 9, 1, 4, SPRUCE)
    s.box(5, 3, 4, 9, 3, 4, SPRUCE)
    s.box(12, 8, 3, 18, 11, 3, "white_concrete")
    s.box(15, 7, 3, 15, 11, 3, "red_terracotta")
    s.box(13, 9, 3, 17, 9, 3, "red_terracotta")
    s.box(10, 6, 0, 20, 6, 4, "dark_oak_planks")
    s.box(10, 7, 0, 20, 7, 3, "snow", layers="3")
    for x in (10, 20):
        s.box(x, 1, 1, x, 2, 2, "stone_bricks")
        s.box(x, 3, 1, x, 5, 1, POST)
    for x in (9, 18, 23):
        for z in (7, 16):
            s.box(x, 1, z - 1, x, 4, z - 1, POST)
            s.box(x, 4, z, x, 4, z + 2, "spruce_fence")
            s.box(x, 2, z, x, 3, z + 1, "white_wool")
        for z in (7, 16):
            for xx, part in ((x + 1, "head"), (x + 2, "foot")):
                s.block(xx, 1, z, "white_bed", facing="west", part=part)
    s.box(8, 2, 4, 8, 2, 4, "air")
    s.block(7, 4, 4, "brewing_stand")
    s.block(9, 4, 4, "flower_pot")
    s.box(22, 1, 12, 25, 1, 12, "smooth_quartz")
    s.block(24, 2, 12, "brewing_stand")
    # The dispensary opens directly onto the first bed bay.
    for x in (7, 11):
        s.box(x, 1, 8, x, 4, 8, POST)
    for y in (1, 3, 5):
        s.box(7, y, 8, 11, y, 8, "dark_oak_slab", type="top")
    s.block(8, 2, 8, "chest", facing="south")
    s.block(10, 2, 8, "barrel", facing="south")
    s.block(8, 4, 8, "brewing_stand")
    s.block(10, 4, 8, "potted_azure_bluet")
    for x in (8, 14, 19):
        for z, facing, head_z in ((10, "north", 9), (14, "south", 15)):
            s.block(x, 1, head_z, "white_bed", facing=facing, part="head")
            s.block(x, 1, z, "white_bed", facing=facing, part="foot")
    s.block(9, 3, 8, "white_concrete")
    s.block(9, 3, 9, "white_wall_banner", {
        "id": (8, "minecraft:banner"),
        "patterns": (9, (10, [{"color": (8, "red"), "pattern": (8, "minecraft:straight_cross")}])),
    }, facing="south")
    return Interior(
        crates=((6, 2, 4), (8, 2, 4), (7, 1, 5), (11, 1, 5),
                (20, 1, 4), (21, 1, 5), (22, 1, 6), (9, 1, 9), (10, 1, 11),
                (20, 1, 8), (21, 1, 11), (8, 1, 19), (9, 1, 19), (13, 1, 18),
                (16, 1, 18), (21, 1, 19)),
        posts=((15, 1, 6), (15, 1, 12), (16, 1, 15)),
        lights=((15, 1, 4), (8, 1, 7), (22, 1, 13), (11, 1, 17), (15, 1, 18)),
        route=((15, 1, 0), (15, 1, 7), (8, 1, 7), (22, 1, 13), (15, 1, 19), (15, 1, 20)),
    )


def mirrored_frontage(build):
    """Reflect the full template and its gameplay coordinates across the entrance centreline."""
    sides = {"east": "west", "west": "east", "right": "left", "left": "right",
             "inner_left": "inner_right", "inner_right": "inner_left",
             "outer_left": "outer_right", "outer_right": "outer_left"}

    def build_reflected(s):
        interior = build(s)
        last = s.size[0] - 1
        s.blocks = {(last - x, y, z): (block, {sides.get(k, k): sides.get(v, v)
                    for k, v in props.items()}, data) for (x, y, z), (block, props, data) in s.blocks.items()}

        def reflect(points):
            return tuple((last - x, y, z) for x, y, z in points)
        return Interior(reflect(interior.crates), reflect(interior.posts),
                        reflect(interior.lights), reflect(interior.route))
    return build_reflected


BUILDERS = {
    "lake_rescue": lake_rescue, "fishing_shed": fishing_shed, "forestry": mirrored_frontage(forestry),
    "dormitory": dormitory, "grit_shelter": grit_shelter, "snowplow": mirrored_frontage(snowplow),
    "avalanche": avalanche, "radio_relay": radio_relay, "field_infirmary": field_infirmary,
}



def validate_interior(s, name, interior):
    width, _, depth = s.size
    crate_positions = set(interior.crates)
    if len(crate_positions) != len(interior.crates):
        raise ValueError((name, "duplicate crate marker"))

    def tile(position):
        return s.blocks.get(position, ("air", {}, None))

    def open_space(position):
        block, props, _ = tile(position)
        return position not in crate_positions and (block in ("air", "rail")
                or block.endswith("_door") and props.get("open") == "true")

    def walkable(position):
        x, y, z = position
        return (0 <= x < width and 0 <= z < depth
                and open_space(position) and open_space((x, y + 1, z))
                and tile((x, y - 1, z))[0] != "air")

    def flat_neighbors(position):
        x, y, z = position
        return ((x + 1, y, z), (x - 1, y, z), (x, y, z + 1), (x, y, z - 1))

    def neighbors(position):
        x, y, z = position
        on_stair = tile((x, y - 1, z))[0].endswith("_stairs")
        for tx, ty, tz in flat_neighbors(position):
            yield (tx, ty, tz)
            if (on_stair or tile((tx, ty, tz))[0].endswith("_stairs")) and open_space((x, y + 2, z)):
                yield (tx, ty + 1, tz)
            if (on_stair or tile((tx, ty - 2, tz))[0].endswith("_stairs")) and open_space((tx, ty + 1, tz)):
                yield (tx, ty - 1, tz)

    origin = interior.route[0]
    reached = {origin}
    queue = deque([origin])
    if not walkable(origin):
        raise ValueError((name, "blocked road entrance", origin))
    while queue:
        for point in neighbors(queue.popleft()):
            if point not in reached and walkable(point):
                reached.add(point)
                queue.append(point)
    for point in (*interior.route, *interior.posts, *interior.lights):
        if point not in reached:
            raise ValueError((name, "unreachable interior marker", point))
    for x, y, z in interior.crates:
        if tile((x, y, z))[0] != "air":
            raise ValueError((name, "crate overlaps building", (x, y, z)))
        clearance = (*flat_neighbors((x, y, z)), *flat_neighbors((x, y - 1, z)))
        if not any(point in reached for point in clearance):
            raise ValueError((name, "no place to search crate", (x, y, z)))

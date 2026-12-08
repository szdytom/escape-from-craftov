"""Windowless 1×2 shrine built around the original Nether reactor pattern."""

from frostfield_lab_materials import BLACK, CEILING_Y, CLEAR
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (CLEAR, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((2, CEILING_Y - 1, 4, SOUTH), (6, CEILING_Y - 1, 16, NORTH))

WALL = "polished_blackstone_bricks"
TRIM = "polished_blackstone"
CARVING = "chiseled_polished_blackstone"
CRIMSON = "red_nether_bricks"
TILES = "deepslate_tiles"


def build(piece):
    piece.box(0, 0, 0, 8, 0, 18, BLACK)
    piece.box(1, 0, 1, 7, 0, 17, TILES)
    piece.box(3, 0, 0, 5, 0, 12, "nether_bricks")
    for x in (3, 5):
        piece.box(x, 0, 1, x, 0, 12, CRIMSON)
    for z in (3, 7, 11, 16):
        for x in (2, 6):
            piece.block(x, 0, z, CARVING)

    enclosure(piece)
    for z in (5, 9):
        piece.box(3, 1, z, 5, 2, z, TRIM)
        piece.block(4, 1, z, CRIMSON)
        piece.block(4, 2, z, CARVING)
        for x in (3, 5):
            piece.block(x, 2, z, "polished_basalt", axis="y")

    reactor(piece)
    lighting(piece)
    return ((1, 1, 13), (7, 1, 13))


def enclosure(piece):
    piece.box(0, CEILING_Y, 0, 8, CEILING_Y, 18, "deepslate_bricks")
    for x in (0, 8):
        piece.box(x, 1, 0, x, 9, 18, WALL)
        piece.box(x, 1, 1, x, 1, 17, TRIM)
        piece.box(x, 6, 1, x, 6, 17, CRIMSON)
        for z in (1, 5, 9, 13, 17):
            piece.box(x, 2, z, x, 9, z, "polished_basalt", axis="y")
            piece.block(x, 6, z, CARVING)
    for z in (3, 8, 14):
        piece.box(1, CEILING_Y, z, 7, CEILING_Y, z, TRIM)

    # Match the laboratory's centered three-wide, three-high doorway.
    for left, right in ((1, 2), (6, 7)):
        piece.box(left, 1, 0, right, 3, 0, WALL)
    piece.box(1, 4, 0, 7, 9, 0, WALL)
    piece.box(2, 4, 0, 6, 4, 0, CRIMSON)
    piece.block(4, 4, 0, CARVING)

    piece.box(1, 1, 18, 7, 9, 18, WALL)
    piece.box(2, 3, 18, 6, 8, 18, "nether_bricks")
    for x in (1, 7):
        piece.box(x, 1, 18, x, 9, 18, "polished_basalt", axis="y")
        piece.block(x, 6, 18, CARVING)
    for dy, row in enumerate((".BBB.", "BBBBB", "B.B.B", "BBBBB", ".B.B.")):
        for dx, block in enumerate(row):
            if block == "B":
                piece.block(2 + dx, 8 - dy, 18, "bone_block", axis="x")


def reactor(piece):
    piece.box(3, 1, 13, 5, 1, 15, TRIM)
    stair = "polished_blackstone_stairs"
    piece.box(3, 1, 12, 5, 1, 12, stair, facing=SOUTH, half="bottom")
    piece.box(3, 1, 16, 5, 1, 16, stair, facing=NORTH, half="bottom")
    piece.box(2, 1, 13, 2, 1, 15, stair, facing=EAST, half="bottom")
    piece.box(6, 1, 13, 6, 1, 15, stair, facing=WEST, half="bottom")
    for x, z, facing, shape in ((2, 12, SOUTH, "outer_left"), (6, 12, SOUTH, "outer_right"),
                                (2, 16, NORTH, "outer_right"), (6, 16, NORTH, "outer_left")):
        piece.block(x, 1, z, stair, facing=facing, half="bottom", shape=shape)

    # Bottom: gold corners. Middle: cobblestone corners and one diamond core.
    # Top: the same cobblestone cross as the bottom.
    for x in (3, 5):
        for z in (13, 15):
            piece.block(x, 2, z, "gold_block")
            piece.block(x, 3, z, "cobblestone")
    piece.block(4, 3, 14, "diamond_block")
    for y in (2, 4):
        piece.box(3, y, 14, 5, y, 14, "cobblestone")
        piece.block(4, y, 13, "cobblestone")
        piece.block(4, y, 15, "cobblestone")


def lighting(piece):
    for x, z in ((4, 3), (4, 8), (2, 14), (6, 14)):
        piece.box(x, 6, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, 5, z, "soul_lantern", hanging="true")

    for y, z in ((6, 7), (5, 11)):
        piece.block(1, y, z, "wall_torch", facing=EAST)
        piece.block(7, y, z, "wall_torch", facing=WEST)
    piece.block(4, 4, 1, "wall_torch", facing=SOUTH)
    piece.block(4, 5, 17, "wall_torch", facing=NORTH)

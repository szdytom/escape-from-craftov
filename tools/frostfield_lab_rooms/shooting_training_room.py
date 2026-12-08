"""Basement 2×2 exercise room with staggered cover and a sheltered fire alcove."""

from frostfield_lab_materials import BASE, BLACK, CEILING_Y, CLEAR, GRAY, YELLOW
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = (
    (8, CEILING_Y - 1, 5, SOUTH),
    (11, CEILING_Y - 1, 13, NORTH),
    (3, CEILING_Y - 1, 7, EAST),
    (16, CEILING_Y - 1, 12, WEST),
    (6, CEILING_Y - 1, 16, NORTH),
)

TILES = "deepslate_tiles"
LINING = "deepslate_bricks"
PANEL = "light_gray_concrete"
COPPER = "waxed_weathered_cut_copper"


def build(piece):
    piece.box(0, 0, 0, 18, 0, 18, BASE)
    piece.box(2, 0, 3, 16, 0, 16, GRAY)
    piece.box(7, 0, 0, 11, 0, 2, GRAY)
    for x in (7, 11):
        piece.box(x, 0, 0, x, 0, 2, YELLOW)
    for z in (3, 16):
        for x in (2, 8, 14):
            piece.box(x, 0, z, x + 2, 0, z, BLACK)
            piece.block(x, 0, z, YELLOW)

    lining(piece)
    cover(piece)
    fire_alcove(piece)
    lighting(piece)

    return ((2, 1, 1), (16, 1, 1), (1, 1, 13), (17, 1, 10), (6, 1, 17), (17, 1, 16))


def lining(piece):
    # Low impact panels leave the building shell and its north doorway in place.
    for x in (0, 18):
        piece.box(x, 1, 1, x, 2, 17, LINING)
        piece.box(x, 3, 1, x, 3, 17, GRAY)
    for z, runs in ((0, ((0, 6), (12, 18))), (18, ((0, 18),))):
        for left, right in runs:
            piece.box(left, 1, z, right, 2, z, LINING)
            piece.box(left, 3, z, right, 3, z, GRAY)
    for x, z in ((0, 4), (0, 15), (18, 4), (18, 15), (4, 18), (14, 18), (6, 0), (12, 0)):
        piece.box(x, 1, z, x, 4, z, TILES)
        piece.block(x, 3, z, COPPER)


def cover(piece):
    # The five freestanding groups leave a loop and several cross passages.
    piece.box(3, 1, 5, 6, 1, 5, BASE)
    piece.box(3, 2, 5, 6, 3, 5, PANEL)
    piece.box(3, 1, 6, 3, 2, 7, "tuff_bricks")
    piece.block(6, 2, 5, YELLOW)

    piece.box(14, 1, 5, 15, 2, 7, COPPER)
    piece.box(15, 3, 5, 15, 3, 6, "waxed_exposed_cut_copper")
    piece.box(14, 1, 8, 15, 1, 8, TILES)

    piece.box(8, 1, 9, 11, 1, 9, BLACK)
    piece.box(8, 2, 9, 11, 2, 9, PANEL)
    piece.box(10, 1, 10, 11, 2, 10, GRAY)
    piece.block(8, 3, 9, BASE)
    piece.block(11, 3, 9, BASE)

    piece.box(4, 1, 12, 6, 2, 13, "tuff_bricks")
    piece.box(4, 3, 13, 5, 3, 13, "chiseled_tuff_bricks")
    piece.box(4, 1, 14, 5, 1, 14, BASE)

    piece.box(12, 1, 14, 15, 1, 14, BASE)
    piece.box(12, 2, 14, 15, 2, 14, PANEL)
    piece.box(15, 1, 13, 15, 2, 13, TILES)
    piece.block(12, 2, 14, YELLOW)


def fire_alcove(piece):
    piece.box(1, 0, 9, 2, 0, 11, TILES)
    piece.block(1, 1, 10, "campfire", facing="east", lit="true")
    for z, connection in ((9, "south"), (11, "north")):
        piece.block(1, 1, z, BASE)
        piece.block(2, 1, z, "iron_bars", west="true", **{connection: "true"})
    piece.block(2, 1, 10, "iron_bars", north="true", south="true")


def lighting(piece):
    # High pendants wash the shell; the lower ones reach the floor behind the cover.
    perimeter = (
        (9, 6, 0), (1, 6, 2), (17, 6, 2), (17, 5, 7), (1, 6, 9),
        (18, 6, 14), (1, 6, 15), (17, 4, 16), (5, 5, 17), (12, 6, 18),
    )
    interior = ((4, 4, 2), (14, 4, 2), (9, 4, 6), (13, 4, 11), (9, 4, 14))
    for x, y, z in perimeter + interior:
        piece.block(x, CEILING_Y, z, TILES)
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "lantern", hanging="true")

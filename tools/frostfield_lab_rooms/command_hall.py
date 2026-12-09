"""South wing command hall, oriented with its entrance to the north."""

from frostfield_lab_materials import BASE, CEILING, CEILING_Y, CLEAR, GRAY
from frostfield_sentries import NORTH, SOUTH

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((8, CEILING_Y - 1, 6, SOUTH), (10, CEILING_Y - 1, 13, NORTH))

TIMBER = "dark_oak_planks"
POST = "stripped_dark_oak_wood"
FLOOR_RUNNER = "green_terracotta"
MAP_TILES = {
    ".": "black_concrete",
    "g": "waxed_oxidized_copper",
    "m": "waxed_oxidized_cut_copper",
    "s": "waxed_weathered_cut_copper",
    "+": "light_gray_concrete",
    "o": "yellow_terracotta",
}
TACTICAL_MAP = (
    "..gg...mm..",
    ".g+gg.m+s..",
    ".g+g+++o+s.",
    "..ggo...ms.",
    "...ggmm....",
)


def build(piece):
    piece.box(0, 0, 0, 18, 0, 18, CEILING)
    for x in (5, 13):
        piece.box(x, 0, 1, x, 0, 6, FLOOR_RUNNER)
    piece.box(5, 0, 1, 13, 0, 1, FLOOR_RUNNER)
    piece.box(5, 0, 6, 13, 0, 6, FLOOR_RUNNER)
    piece.box(8, 0, 0, 10, 0, 1, BASE)
    piece.box(6, 0, 12, 12, 0, 17, TIMBER)
    piece.box(7, 0, 13, 11, 0, 17, FLOOR_RUNNER)

    # A continuous screen blocks the three-wide doorway. Both ends lead into the hall.
    piece.box(6, 1, 3, 12, 1, 3, BASE)
    piece.box(6, 2, 3, 12, 3, 3, TIMBER)
    piece.box(7, 3, 3, 11, 3, 3, FLOOR_RUNNER)
    for x in (6, 12):
        piece.box(x, 2, 3, x, 4, 3, POST, axis="y")
    piece.box(7, 4, 3, 11, 4, 3, POST, axis="x")

    # The consoles and rear cabinets leave the commander's central route open.
    for left in (4, 12):
        right = left + 2
        piece.box(left, 1, 8, right, 2, 9, BASE)
        piece.box(left, 2, 8, right, 2, 8, "waxed_weathered_cut_copper")
        piece.block(left + 1, 3, 8, GRAY)
    for left in (3, 14):
        right = left + 1
        piece.box(left, 1, 11, right, 2, 13, TIMBER)
        piece.box(left, 2, 11, right, 2, 11, POST, axis="x")
        for x in (left, right):
            piece.block(x, 2, 13, "chiseled_bookshelf", facing=SOUTH)

    briefing_wall(piece)
    lighting(piece)
    return ((2, 1, 15), (16, 1, 15))


def briefing_wall(piece):
    piece.box(2, 1, 18, 16, 2, 18, TIMBER)
    piece.box(3, 2, 18, 15, 8, 18, POST, axis="y")
    for y, row in enumerate(reversed(TACTICAL_MAP), start=3):
        for x, tile in enumerate(row, start=4):
            piece.block(x, y, 18, MAP_TILES[tile])

    piece.box(7, 1, 15, 11, 1, 16, TIMBER)
    piece.box(8, 1, 15, 10, 1, 16, BASE)
    piece.box(7, 2, 15, 11, 2, 16, "dark_oak_slab", type="bottom")
    piece.block(9, 2, 15, "lectern", facing=NORTH)


def lighting(piece):
    # Retain ceiling lights at positions used by the command hall's alarm.
    for x in (2, 7, 11, 16):
        piece.block(x, CEILING_Y, 9, "sea_lantern")
    piece.block(9, CEILING_Y, 18, "sea_lantern")

    # Hang the fixtures at two heights to reach the wall tops and the floor.
    fixtures = (
        (1, 5, 2), (5, 5, 1), (9, 5, 1), (13, 5, 1), (17, 5, 2),
        (5, 4, 5), (13, 4, 5),
        (0, 4, 9), (9, 4, 9), (18, 4, 9),
        (4, 4, 13), (14, 4, 13),
        (0, 5, 17), (9, 4, 17), (18, 5, 17),
    )
    for x, y, z in fixtures:
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "lantern", hanging="true")

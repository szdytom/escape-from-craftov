"""Windowless 2×2 lecture room with twin entrances and three seating tiers."""

from frostfield_lab_materials import BLACK, CEILING, CEILING_Y, CLEAR, GRAY, QUARTZ, WHITE
from frostfield_sentries import NORTH, SOUTH

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((7, CEILING_Y - 1, 6, SOUTH), (11, CEILING_Y - 1, 16, NORTH))
OAK = "dark_oak_planks"
AISLE = "smooth_quartz_stairs"
TIER_FLOOR = "cyan_terracotta"
DIVIDER = 3


def build(piece):
    last = SIZE[0] - 1
    piece.box(0, 0, 0, last, 0, last, CEILING)
    entry_and_stage(piece, last)
    auditorium(piece, last)
    ceiling_lights(piece)
    return {"archive": ((7, 2, 4),), "general": ((14, 4, 17),)}


def entry_and_stage(piece, last):
    # The standard corridor opening leads into a vestibule. The two inner openings flank the stage.
    piece.box(1, 1, 0, last - 1, 1, DIVIDER - 1, "cyan_carpet")
    piece.box(0, 1, DIVIDER, last, CEILING_Y - 1, DIVIDER, WHITE)
    piece.box(0, 1, DIVIDER, last, 1, DIVIDER, GRAY)
    for left in (2, 15):
        piece.box(left, 1, DIVIDER, left + 1, 3, DIVIDER, "air")
        piece.box(left - 1, 1, DIVIDER, left - 1, 4, DIVIDER, GRAY)
        piece.box(left + 2, 1, DIVIDER, left + 2, 4, DIVIDER, GRAY)
        piece.box(left, 4, DIVIDER, left + 1, 4, DIVIDER, OAK)
        piece.box(left, 0, DIVIDER, left + 1, 0, 6, QUARTZ)

    piece.box(5, 3, DIVIDER, 13, 6, DIVIDER, OAK)
    piece.box(6, 4, DIVIDER, 12, 5, DIVIDER, "green_terracotta")
    piece.box(5, 1, 4, 13, 1, 6, OAK)
    piece.box(8, 1, 7, 10, 1, 7, AISLE, facing=NORTH)
    piece.block(9, 2, 5, "lectern", facing=NORTH)

    # Audio racks provide two full blocks of cover above the stage floor.
    for left in (5, 12):
        piece.box(left, 2, 5, left + 1, 2, 5, GRAY)
        piece.box(left, 3, 5, left + 1, 3, 5, BLACK)


def auditorium(piece, last):
    for level, front in enumerate((8, 11, 14), 1):
        end = last if level == 3 else front + 2
        piece.box(0, 1, front, last, level, end, TIER_FLOOR)
        for left, right in ((0, 2), (8, 10), (16, 18)):
            piece.box(left, level, front, right, level, end, QUARTZ)
            piece.box(left, level, front, right, level, front, AISLE, facing=SOUTH)

        for left in (3, 11):
            for x in (left, left + 4):
                piece.block(x, level + 1, front + 1, OAK)
            piece.box(left + 1, level + 1, front + 1, left + 3, level + 1, front + 1,
                      "dark_oak_trapdoor", facing=NORTH, half="top", open="false")
            for x in (left + 1, left + 3):
                piece.block(x, level + 1, front + 2, "dark_oak_stairs", facing=SOUTH)

    # Two rear equipment cabinets break up sightlines without occupying the aisles.
    for left in (5, 12):
        piece.box(left, 4, 18, left + 1, 4, 18, GRAY)
        piece.box(left, 5, 18, left + 1, 5, 18, BLACK)


def ceiling_lights(piece):
    # The high lamps reach the upper walls, and the pendants follow the rising floor.
    fixtures = (
        (1, 4, (3, 15)), (1, 5, (9,)), (1, 9, (5, 13)),
        (5, 5, (0, 18)), (5, 9, (9,)), (7, 4, (4, 9, 14)),
        (12, 5, (9,)), (12, 6, (0, 18)), (18, 7, (4, 14)),
    )
    for z, y, columns in fixtures:
        for x in columns:
            piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
            piece.block(x, y, z, "sea_lantern")

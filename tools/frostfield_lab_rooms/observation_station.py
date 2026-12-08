"""Window-side 1×1 observation station with two south-facing instruments."""

from frostfield_lab_materials import BLACK, CEILING, CEILING_Y, CLEAR, GRAY, QUARTZ, WHITE
from frostfield_sentries import EAST, NORTH, SOUTH

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 1, SOUTH),)
HOUSING = "waxed_weathered_cut_copper"


def build(piece):
    piece.box(0, 0, 0, 8, 0, 8, WHITE)
    piece.box(3, 0, 0, 5, 0, 2, CEILING)
    for left, front in ((2, 4), (5, 5)):
        piece.box(left, 0, front - 1, left + 1, 0, front + 2, GRAY)
        piece.box(left, 0, front - 1, left + 1, 0, front - 1, "cyan_concrete")
        piece.box(left, 1, front, left + 1, 1, front + 1, BLACK)
        piece.box(left, 2, front, left + 1, 2, front + 1, HOUSING)

    # Both optical axes fall within the three center window columns checked by the shell.
    piece.block(3, 3, 5, QUARTZ)
    piece.block(3, 4, 4, "polished_basalt", axis="z")
    piece.block(3, 4, 5, "quartz_pillar", axis="z")
    piece.block(3, 4, 6, HOUSING)
    piece.block(3, 4, 7, "observer", facing=SOUTH)
    piece.block(3, 4, 3, "lightning_rod", facing=NORTH)
    piece.block(2, 3, 4, "lever", face="floor", facing=NORTH)
    piece.block(2, 3, 5, "waxed_weathered_copper_grate")

    piece.block(5, 3, 5, HOUSING)
    piece.block(5, 3, 6, "quartz_pillar", axis="z")
    piece.block(5, 3, 7, "observer", facing=SOUTH)
    piece.block(5, 3, 4, "lightning_rod", facing=NORTH)
    piece.block(6, 3, 5, "comparator", facing=NORTH)
    piece.block(6, 3, 6, "waxed_weathered_copper_grate")

    # Raise the wall equipment above the two-block-high circulation space.
    for y in (3, 5):
        piece.box(0, y, 2, 0, y, 6, GRAY)
    piece.box(0, 4, 2, 0, 4, 6, BLACK)
    for z, display in enumerate(("cyan_terracotta", "cyan_concrete", "light_blue_concrete"), start=3):
        piece.block(0, 4, z, display)
    for z in (2, 6):
        piece.block(1, 3, z, "stone_button", face="wall", facing=EAST)

    piece.box(8, 3, 3, 8, 3, 5, HOUSING)
    piece.box(8, 4, 3, 8, 4, 5, "waxed_weathered_copper_grate")
    piece.block(8, 5, 4, "chain", axis="y")
    piece.box(8, 6, 2, 8, 6, 6, "chain", axis="z")
    for z in (2, 4, 6):
        piece.block(8, 6, z, HOUSING)

    for x, y, z in ((1, 4, 1), (7, 4, 1), (1, 4, 7), (7, 4, 7), (4, 7, 4)):
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "sea_lantern")

    return ((1, 1, 8),)

"""An interior supply warehouse with a centered north entrance."""

from frostfield_lab_materials import CEILING_Y, CLEAR, GRAY, YELLOW
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

from .warehouse_i import loot_barrel

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((8, CEILING_Y - 1, 6, NORTH), (10, CEILING_Y - 1, 2, SOUTH))


def build(piece, *, corner=False):
    piece.box(0, 0, 0, 18, 0, 8, "light_gray_concrete")
    piece.box(7, 0, 0, 11, 0, 7, GRAY)
    piece.box(1, 0, 1, 17, 0, 1, GRAY)
    piece.box(1, 0, 7, 17, 0, 7, GRAY)

    # Shorter front ends clear both offset approaches in the corner room.
    ends = ((6, 7),) if corner else ((2, 1), (6, 7))
    for x, facing in ((5, EAST), (13, WEST)):
        for z, stripe in ends:
            piece.box(x, 1, z, x, 2, z, "waxed_weathered_cut_copper")
            piece.block(x, 3, z, "yellow_terracotta")
            piece.block(x, 0, stripe, YELLOW)
        piece.box(x, 3, 3, x, 3, 5, "dark_oak_slab", type="bottom")
        for z in range(3, 6):
            loot_barrel(piece, x, 1, z, facing, "research_material")
            loot_barrel(piece, x, 2, z, facing, "research_general")

    if not corner:
        for x in (2, 16):
            piece.block(x, 1, 8, "polished_deepslate")
            piece.block(x, 2, 8, "stripped_spruce_wood")
    # Staggered pendants light the corners and both sides of each loaded rack.
    for x, z in ((1, 2), (17, 2), (1, 7), (17, 7), (4, 5), (14, 5),
                 (5, 1), (13, 1), (7, 7), (11, 7), (9, 2)):
        piece.block(x, CEILING_Y, z, GRAY)
        piece.box(x, 6, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, 5, z, "sea_lantern")

    return ((0, 1, 4), (18, 1, 4),
            (0, 1, 8), (4, 1, 8), (8, 1, 8), (10, 1, 8), (14, 1, 8), (18, 1, 8))

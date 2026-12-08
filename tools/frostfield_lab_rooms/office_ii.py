"""An interior office with staggered workstations and a rear filing station."""

from frostfield_lab_materials import CEILING_Y, CLEAR, GRAY
from frostfield_sentries import NORTH, SOUTH

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((5, CEILING_Y - 1, 7, NORTH),)


def build(piece):
    piece.box(0, 0, 0, 8, 0, 8, "light_gray_concrete")
    piece.box(1, 0, 2, 3, 0, 5, "gray_wool")
    piece.box(5, 0, 3, 7, 0, 6, "gray_wool")
    piece.box(1, 0, 8, 7, 0, 8, "stripped_spruce_wood", axis="x")

    # Stagger the solid privacy screens so both wall aisles stay open.
    for left, screen, desk, seat, facing in (
            (2, 3, 4, 5, NORTH), (5, 5, 4, 3, SOUTH)):
        piece.box(left, 1, screen, left + 1, 1, screen, "stripped_spruce_wood", axis="x")
        piece.box(left, 2, screen, left + 1, 2, screen, "green_terracotta")
        piece.block(left, 1, desk, "spruce_planks")
        piece.block(left + 1, 1, desk, "smooth_quartz_slab", type="top")
        piece.block(left + 1, 1, seat, "spruce_stairs", facing=facing)
    piece.block(2, 2, 4, "polished_blackstone_pressure_plate")
    piece.block(6, 2, 4, "potted_azalea_bush")

    # Filing cabinets and a print station share the back wall.
    piece.box(1, 1, 8, 3, 2, 8, GRAY)
    for y in (1, 2):
        piece.block(2, y, 8, "barrel", facing=NORTH)
    piece.box(1, 3, 8, 3, 3, 8, "smooth_stone_slab", type="bottom")
    piece.box(6, 1, 8, 7, 1, 8, "spruce_planks")
    piece.block(6, 2, 8, "observer", facing=NORTH)
    piece.block(7, 2, 8, "potted_fern")

    # The low pendants reach the floor; the central pendant fills the upper walls.
    for x, y, z in ((1, 4, 1), (7, 4, 1), (1, 4, 7), (7, 4, 7), (4, 7, 4)):
        piece.block(x, CEILING_Y, z, GRAY)
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "sea_lantern")

    return {"archive": ((4, 1, 8),), "general": ((8, 1, 2),)}

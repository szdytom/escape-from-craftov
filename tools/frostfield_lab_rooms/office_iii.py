"""A two-bay window-side office with eight workstations and a shared filing area."""

from frostfield_lab_materials import CEILING, CEILING_Y, CLEAR, GRAY
from frostfield_sentries import EAST, SOUTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, "light_gray_concrete")
    piece.box(8, 0, 0, 10, 0, 7, "stripped_spruce_wood", axis="z")
    piece.box(0, 0, 8, 18, 0, 8, "stripped_spruce_wood", axis="x")

    # Each solid two-block-high screen backs four desks and leaves an aisle at either end.
    for x in (5, 13):
        piece.box(x - 2, 0, 2, x + 2, 0, 6, "gray_wool")
        piece.box(x, 1, 2, x, 1, 6, "stripped_spruce_wood", axis="z")
        piece.box(x, 2, 2, x, 2, 6, "cyan_terracotta")
        for side, backrest in ((-1, WEST), (1, EAST)):
            desk = x + side
            piece.box(desk, 1, 2, desk, 1, 6, "spruce_slab", type="top")
            for z in (2, 6):
                piece.block(desk, 1, z, "spruce_planks")
            for z in (3, 5):
                piece.block(x + 2 * side, 1, z, "spruce_stairs", facing=backrest)
                piece.block(desk, 2, z, "polished_blackstone_pressure_plate")
            piece.block(desk, 2, 4, "flower_pot")

    # Filing banks flank the door. The low benches sit beneath the south glazing.
    for left in (1, 15):
        piece.box(left, 1, 0, left + 2, 2, 0, GRAY)
        for y in (1, 2):
            piece.block(left + 1, y, 0, "barrel", facing=SOUTH)
        piece.box(left, 3, 0, left + 2, 3, 0, "smooth_stone_slab", type="bottom")

    for left in (2, 14):
        piece.block(left, 1, 8, "spruce_planks")
        piece.block(left + 1, 1, 8, "spruce_slab", type="top")
        piece.block(left + 2, 1, 8, "spruce_planks")
    piece.block(2, 2, 8, "potted_fern")
    piece.block(16, 2, 8, "potted_azalea_bush")

    # Short-wall storage sits between the crate candidates and faces the side aisles.
    piece.box(0, 1, 2, 0, 1, 3, "stripped_spruce_wood", axis="z")
    piece.box(0, 2, 2, 0, 3, 3, "bookshelf")
    piece.box(0, 4, 2, 0, 4, 3, "spruce_slab", type="bottom")

    piece.block(18, 1, 5, "barrel", facing=WEST)
    piece.block(18, 1, 6, "spruce_planks")
    piece.block(18, 2, 5, "flower_pot")
    piece.block(18, 2, 6, "stripped_spruce_wood", axis="y")
    piece.box(18, 3, 5, 18, 3, 6, "spruce_slab", type="bottom")

    # Low pendants reach the floor around the desks, while shorter ones fill the upper walls.
    for x, y, z in ((1, 4, 1), (17, 4, 1), (1, 5, 7), (17, 5, 7),
                    (5, 4, 4), (13, 4, 4), (9, 4, 1), (9, 4, 7),
                    (4, 8, 3), (14, 8, 3), (9, 8, 5)):
        piece.block(x, CEILING_Y, z, CEILING)
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "sea_lantern")

    return ((0, 1, 1), (0, 1, 4), (0, 1, 7), (6, 1, 0), (7, 1, 8),
            (18, 1, 1), (18, 1, 4), (18, 1, 7), (12, 1, 0), (11, 1, 8))

"""A windowless two-bay office with a team table and four individual workstations."""

from frostfield_lab_materials import CEILING, CEILING_Y, CLEAR, GRAY, QUARTZ
from frostfield_sentries import NORTH, SOUTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
WOOD = "dark_oak_planks"
PAINTINGS = (
    {"pos": (3, 5, 8), "facing": NORTH, "variant": "minecraft:fern"},
    {"pos": (15, 5, 8), "facing": NORTH, "variant": "minecraft:cotan"},
)


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, "light_gray_concrete")
    piece.box(8, 0, 0, 10, 0, 6, "gray_wool")
    piece.box(2, 0, 3, 6, 0, 6, "green_terracotta")
    piece.box(12, 0, 2, 16, 0, 6, "green_terracotta")

    # The entrance screen spans the door opening. Two-block turns flank it.
    piece.box(6, 0, 1, 12, 0, 2, "gray_wool")
    piece.box(8, 1, 2, 10, 1, 2, GRAY)
    piece.box(8, 2, 2, 10, 2, 2, "green_terracotta")
    piece.box(8, 3, 2, 10, 3, 2, WOOD)

    # The team table has its own solid bank of filing cabinets.
    piece.box(2, 1, 1, 5, 2, 1, GRAY)
    for x in (3, 4):
        piece.block(x, 1, 1, "barrel", facing=SOUTH)
        piece.block(x, 2, 1, "barrel", facing=SOUTH)
    piece.box(2, 3, 1, 5, 3, 1, "smooth_stone_slab", type="bottom")

    for z in (4, 5):
        piece.block(3, 1, z, WOOD)
        piece.block(4, 1, z, "smooth_quartz_slab", type="top")
        piece.block(5, 1, z, WOOD)
    for x in (3, 5):
        piece.block(x, 1, 3, "dark_oak_stairs", facing=NORTH)
        piece.block(x, 1, 6, "dark_oak_stairs", facing=SOUTH)
    piece.block(3, 2, 4, "polished_blackstone_pressure_plate")
    piece.block(5, 2, 5, "potted_azalea_bush")

    # The solid green screen backs the four workstations. Both ends have a bypass.
    piece.box(12, 1, 4, 16, 1, 4, WOOD)
    piece.box(12, 2, 4, 16, 2, 4, "green_terracotta")
    for desk, seat, backrest in ((3, 2, NORTH), (5, 6, SOUTH)):
        piece.block(14, 1, desk, "smooth_quartz_slab", type="top")
        for x in (12, 16):
            piece.block(x, 1, desk, WOOD)
        for x in (13, 15):
            piece.block(x, 1, desk, QUARTZ)
            piece.block(x, 1, seat, "dark_oak_stairs", facing=backrest)
            piece.block(x, 2, desk, "polished_blackstone_pressure_plate")

    # The solid rear wall holds the planning board, printer, and shared counter.
    piece.box(6, 1, 8, 12, 1, 8, WOOD)
    piece.box(7, 2, 8, 11, 4, 8, WOOD)
    piece.box(8, 3, 8, 10, 4, 8, "green_concrete")
    piece.box(8, 2, 8, 10, 2, 8, QUARTZ)
    piece.box(7, 5, 8, 11, 5, 8, "dark_oak_slab", type="bottom")
    piece.block(6, 2, 8, "potted_fern")
    piece.block(12, 2, 8, "observer", facing=NORTH)

    piece.box(0, 1, 5, 0, 1, 6, WOOD)
    piece.box(0, 2, 5, 0, 2, 6, "bookshelf")
    piece.box(0, 3, 5, 0, 3, 6, "dark_oak_slab", type="bottom")
    piece.block(18, 1, 2, "barrel", facing=WEST)
    piece.block(18, 1, 3, WOOD)
    piece.block(18, 2, 3, "flower_pot")

    # Pendants light the floor around the cabinets, with three short drops for the upper walls.
    for x, y, z in ((1, 4, 2), (17, 4, 2), (3, 4, 7), (15, 4, 7),
                    (6, 5, 1), (12, 5, 1), (9, 4, 4), (2, 8, 4), (16, 8, 4), (9, 8, 6)):
        piece.block(x, CEILING_Y, z, CEILING)
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "sea_lantern")

    return ((0, 1, 1), (0, 1, 4), (0, 1, 7), (18, 1, 1), (18, 1, 4), (18, 1, 7),
            (7, 1, 0), (11, 1, 0), (2, 1, 8), (16, 1, 8))

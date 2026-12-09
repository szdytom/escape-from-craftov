"""Window-side 1×2 wetland exhibit with mangrove roots and a dry observation walk."""

from frostfield_lab_materials import CEILING_Y, CLEAR, GRAY
from frostfield_sentries import EAST, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((3, CEILING_Y - 1, 6, EAST), (15, CEILING_Y - 1, 2, WEST))

MUD_BRICKS = "mud_bricks"
PLANKS = "mangrove_planks"
COPPER = "waxed_weathered_cut_copper"
LOG = "mangrove_log"

WEST_POOL = ((2, 3), (2, 4), (3, 4), (2, 5), (3, 5), (4, 5))
EAST_POOL = ((12, 2), (13, 2), (14, 2), (15, 2), (13, 3), (14, 3), (15, 3), (16, 3))


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, GRAY)
    for x0, z0, x1, z1, material in (
        (1, 2, 5, 6, "coarse_dirt"), (2, 1, 4, 1, "rooted_dirt"),
        (0, 4, 1, 5, "mud"), (2, 5, 4, 6, "mud"),
        (1, 6, 1, 6, "moss_block"), (4, 2, 5, 3, "rooted_dirt"),
        (12, 1, 17, 5, "coarse_dirt"), (13, 2, 17, 4, "mud"),
        (14, 4, 15, 5, "rooted_dirt"), (16, 4, 17, 5, "moss_block"),
        (14, 6, 16, 6, "coarse_dirt"),
    ):
        piece.box(x0, 0, z0, x1, 0, z1, material)
    piece.box(0, 0, 7, 18, 0, 8, PLANKS)
    piece.box(8, 0, 0, 10, 0, 2, PLANKS)
    for x in (0, 6, 12, 18):
        piece.box(x, 0, 7, x, 0, 8, COPPER)

    pool(piece, WEST_POOL, lilies=((2, 3), (4, 5)))
    pool(piece, EAST_POOL, lilies=((12, 2), (14, 2), (16, 3)))
    mangrove(piece, 4, 3, -1)
    mangrove(piece, 14, 4, 1)

    # A mud bank interrupts the view from the entrance while leaving dry paths on both sides.
    piece.box(8, 0, 4, 9, 1, 5, "packed_mud")
    piece.box(8, 2, 4, 9, 2, 4, "muddy_mangrove_roots", axis="x")
    piece.block(8, 2, 5, "grass_block", snowy="false")
    piece.block(8, 3, 5, "blue_orchid")
    piece.block(9, 2, 5, "moss_carpet")

    for x, y, z, plant in (
        (1, 1, 5, "blue_orchid"), (3, 1, 6, "fern"), (5, 0, 1, "blue_orchid"),
        (11, 1, 2, "fern"), (14, 1, 1, "blue_orchid"), (16, 0, 5, "blue_orchid"),
        (15, 0, 6, "short_grass"), (17, 1, 3, "fern"),
    ):
        piece.block(x, y, z, "grass_block", snowy="false")
        piece.block(x, y + 1, z, plant)
    for x, z in ((2, 6), (16, 2)):
        piece.block(x, 1, z, "mud")
        piece.box(x, 2, z, x, 3, z, "sugar_cane", age="0")

    lighting(piece)
    return ((3, 1, 8), (11, 1, 8), (15, 1, 8))


def pool(piece, cells, lilies):
    wet = set(cells)
    banks = {(x + dx, z + dz) for x, z in wet for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))} - wet
    for x, z in sorted(banks):
        piece.block(x, 0, z, MUD_BRICKS)
        piece.block(x, 1, z, "packed_mud")
    for x, z in cells:
        piece.block(x, 0, z, "mud")
        piece.block(x, 1, z, "water", level="0")
    for x, z in lilies:
        piece.block(x, 2, z, "lily_pad")


def mangrove(piece, x, z, lean):
    # Two adjacent full-block trunks form cover through player eye height.
    piece.box(x, 1, z, x, 5, z, LOG, axis="y")
    piece.box(x + 1, 1, z, x + 1, 3, z, LOG, axis="y")
    piece.block(x + lean, 5, z, LOG, axis="x")
    piece.block(x, 4, z + 1, LOG, axis="z")
    for dx, height, dz in ((-1, 1, 0), (1, 1, 1), (0, 1, -1), (0, 1, 1), (0, 2, 1)):
        root = (x + dx, height, z + dz)
        if piece.blocks.get(root, ("air",))[0] == "water":
            piece.block(*root, "mangrove_roots", waterlogged="true")
        else:
            piece.block(*root, "muddy_mangrove_roots", axis="x" if dx else "z")

    for dx, y, dz in ((-2, 6, 0), (-1, 6, -1), (-1, 6, 0), (0, 6, -1), (0, 6, 0),
                      (0, 6, 1), (1, 6, 0), (0, 7, 0), (1, 7, 0), (-2, 5, 0),
                      (-1, 5, 1), (0, 5, 1), (1, 5, 1)):
        piece.block(x + lean * dx, y, z + dz, "mangrove_leaves", persistent="true")
    piece.block(x - lean, 4, z + 1, "mangrove_propagule", hanging="true", age="4")
    piece.block(x, 3, z + 1, "vine", north="true")


def lighting(piece):
    # Lower the pendants at the entrance and walk, with an upper light above the canopy line.
    for x, y, z in ((1, 5, 1), (6, 5, 1), (8, 4, 1), (13, 5, 1), (17, 5, 2),
                    (2, 5, 4), (11, 8, 5),
                    (1, 5, 7), (6, 5, 7), (11, 4, 7), (17, 5, 7)):
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "lantern", hanging="true")

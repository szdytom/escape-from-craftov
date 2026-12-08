"""Windowless 1×2 laboratory for a working conduit in a sealed tank."""

from frostfield_lab_materials import CEILING_Y, CLEAR, GRAY, WHITE
from frostfield_sentries import NORTH, SOUTH

SIZE = (CLEAR, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((2, CEILING_Y - 1, 2, SOUTH), (6, CEILING_Y - 1, 10, NORTH))

TANK_X = CLEAR // 2
TANK_Y = 4
TANK_Z = 14
CASING = "waxed_weathered_cut_copper"


def build(piece):
    last = SIZE[2] - 1
    piece.box(0, 0, 0, CLEAR - 1, 0, last, WHITE)
    piece.box(2, 0, 1, 6, 0, last - 1, GRAY)
    for x in (1, 7):
        piece.box(x, 0, 1, x, 0, last - 1, "cyan_concrete")

    conduit_tank(piece)
    equipment(piece)
    entry_wall(piece)
    room_lighting(piece)

    return {"archive": ((0, 1, 3),), "material": ((8, 1, 10),)}


def conduit_tank(piece):
    x, y, z = TANK_X, TANK_Y, TANK_Z
    piece.box(x - 2, 1, z - 2, x + 2, 1, z + 2, GRAY)
    piece.box(x - 2, y - 2, z - 2, x + 2, y + 2, z + 2, "glass")
    for side_x in (x - 2, x + 2):
        piece.box(side_x, y - 2, z + 2, side_x, y + 2, z + 2, CASING)
        for lip in (y - 2, y + 2):
            piece.block(side_x, lip, z - 2, CASING)

    piece.box(x - 1, y - 1, z - 1, x + 1, y + 1, z + 1, "water", level="0")
    piece.block(x, y, z, "conduit", {"id": (8, "minecraft:conduit")}, waterlogged="true")

    # Twelve prismarine blocks around the vertical section and four cross braces complete the frame.
    for side in (-2, 2):
        piece.box(x - 1, y + side, z, x + 1, y + side, z, "prismarine_bricks")
        piece.box(x + side, y - 1, z, x + side, y + 1, z, "prismarine_bricks")
        for offset in (-1, 1):
            piece.block(x, y + side, z + offset, "sea_lantern")


def equipment(piece):
    # The console and pump housing both provide solid, two-block-high cover.
    piece.box(2, 1, 4, 3, 1, 6, GRAY)
    piece.box(2, 2, 4, 3, 2, 6, "smooth_quartz")
    piece.block(2, 2, 5, "black_concrete")
    piece.block(3, 2, 5, "observer", facing="east")
    piece.block(3, 3, 4, "comparator", facing="west")
    piece.block(3, 3, 6, "lever", face="floor", facing="west")

    piece.box(5, 1, 7, 6, 1, 9, GRAY)
    piece.box(5, 2, 7, 6, 2, 9, CASING)
    piece.block(5, 2, 8, "piston", facing="west")
    piece.block(6, 2, 8, "lodestone")
    piece.block(5, 3, 7, "lightning_rod", facing="up")
    piece.block(6, 3, 9, "waxed_weathered_copper_grate")

    piece.box(8, 1, 4, 8, 1, 6, "smooth_quartz")
    piece.block(8, 2, 4, "stonecutter", facing="west")
    piece.block(8, 2, 6, "amethyst_cluster", facing="up")


def entry_wall(piece):
    # Open trapdoors put the panel covers flat against the north partition.
    for y in (3, 5):
        piece.box(1, y, 0, 2, y, 0, "iron_trapdoor", facing=SOUTH, open="true")
        piece.box(6, y, 0, 7, y, 0, "waxed_weathered_copper_trapdoor", facing=SOUTH, open="true")

    piece.block(1, 4, 0, "cyan_stained_glass")
    piece.block(2, 4, 0, "light_blue_stained_glass")
    piece.box(6, 4, 0, 7, 4, 0, "waxed_weathered_copper_grate")
    piece.box(3, 4, 0, 5, 4, 0, "waxed_oxidized_copper_trapdoor", facing=SOUTH, open="true")


def room_lighting(piece):
    for x, y, z in ((3, 5, 0), (1, 5, 3), (7, 5, 2), (4, 5, 6),
                    (0, 6, 8), (8, 6, 8), (1, 5, 16), (7, 5, 16)):
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "lantern", hanging="true")

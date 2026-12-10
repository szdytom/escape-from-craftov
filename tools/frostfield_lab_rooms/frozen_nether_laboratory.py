"""Interior 1×2 laboratory comparing a frozen Nether with its present-day heat."""

from frostfield_lab_materials import BASE, CEILING, CEILING_Y, CLEAR, GRAY, QUARTZ
from frostfield_sentries import NORTH, SOUTH

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 2, SOUTH), (14, CEILING_Y - 1, 2, SOUTH))

COLD_TRIM = "cyan_concrete"
HOT_TRIM = "orange_terracotta"
BASALT = "polished_basalt"


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, CEILING)
    piece.box(0, 0, 3, 8, 0, 8, "light_blue_terracotta")
    piece.box(10, 0, 3, 18, 0, 8, BASE)
    piece.box(6, 0, 0, 12, 0, 1, GRAY)
    for x, trim in ((7, COLD_TRIM), (11, HOT_TRIM)):
        piece.box(x, 0, 1, x, 0, 4, trim)
    piece.box(8, 0, 0, 10, 0, 0, QUARTZ)

    entry_partition(piece)
    cold_exhibits(piece)
    hot_exhibits(piece)
    lighting(piece)
    # The ice core and lava trough screen the rear crate bays from the entrance.
    return ((3, 1, 7), (16, 1, 8))


def entry_partition(piece):
    # The screen spans the north door, with two clear rows before the turn.
    piece.box(8, 1, 2, 10, 3, 2, GRAY)
    piece.box(8, 4, 2, 10, 4, 2, QUARTZ)
    piece.block(8, 2, 2, COLD_TRIM)
    piece.block(10, 2, 2, HOT_TRIM)
    piece.sign(9, 2, 1, "<-----", "  ----->", facing=NORTH)

    piece.box(9, 1, 3, 9, 2, 8, GRAY)
    piece.box(9, 3, 3, 9, 4, 8, QUARTZ)
    piece.box(9, 5, 3, 9, 5, 8, "chiseled_quartz_block")


def cold_exhibits(piece):
    # The layered core has solid cover at player height and a clear aisle around it.
    piece.box(2, 0, 3, 5, 0, 5, "packed_ice")
    piece.box(2, 1, 3, 5, 1, 5, "packed_ice")
    piece.box(3, 2, 3, 5, 2, 5, "blue_ice")
    piece.box(3, 3, 4, 4, 3, 5, "packed_ice")
    for x, y, z in ((2, 2, 3), (2, 2, 5), (3, 4, 5), (4, 4, 4), (5, 3, 3)):
        piece.block(x, y, z, "snow_block")
    piece.box(1, 0, 4, 1, 0, 6, "packed_ice")
    piece.box(5, 0, 6, 6, 0, 6, "blue_ice")
    piece.block(2, 0, 6, "snow_block")

    # The valley sample pairs Soul Sand Valley material with the ice striations.
    piece.box(0, 1, 4, 0, 1, 7, QUARTZ)
    for z, sample in enumerate(("blue_ice", "packed_ice", "soul_soil", "soul_sand"), start=4):
        piece.block(0, 2, z, sample)
    piece.sign(1, 1, 6, "kes dara", "rai tala", facing="east", font="minecraft:alt")

    # Wall relief of a ghast head and tentacles above its specimen counter.
    piece.box(2, 1, 8, 6, 2, 8, GRAY)
    piece.box(2, 5, 8, 6, 7, 8, "snow_block")
    piece.box(2, 4, 8, 6, 4, 8, "calcite")
    for x in (2, 4, 6):
        piece.block(x, 3, 8, "calcite")
    for x in (3, 5):
        piece.block(x, 6, 8, GRAY)
    piece.block(4, 5, 8, GRAY)
    piece.sign(4, 2, 7, "sul vosh", "tor sai", facing=NORTH, font="minecraft:alt")


def hot_exhibits(piece):
    # The analyzer shields the approach to the observation aisle.
    piece.box(13, 1, 3, 15, 2, 4, BASALT, axis="y")
    piece.box(13, 3, 4, 15, 3, 4, "smooth_basalt")
    piece.block(14, 3, 3, "observer", facing=NORTH)
    piece.block(15, 3, 3, "lever", face="floor", facing="west")

    # A raised basalt trough keeps the lava within this floor's template.
    piece.box(12, 1, 5, 17, 1, 7, "smooth_basalt")
    piece.box(13, 1, 6, 16, 1, 6, "lava", level="0")
    piece.box(13, 2, 6, 16, 2, 6, "glass")

    # Soul soil supports the flames. The screen and roof enclose the samples.
    piece.box(12, 1, 8, 15, 1, 8, "soul_soil")
    piece.box(13, 2, 8, 14, 2, 8, "soul_fire")
    piece.box(12, 3, 8, 15, 3, 8, "glass")
    for x in (12, 15):
        piece.block(x, 2, 8, BASALT, axis="y")
    piece.box(12, 2, 7, 15, 2, 7, "glass")
    piece.box(12, 1, 7, 15, 1, 7, BASALT, axis="y")
    piece.sign(17, 1, 4, "nor ven", "mer tala", facing=NORTH, font="minecraft:alt")


def lighting(piece):
    # Drop the lowest pendant beside the ice core to reach its floor-level shadow.
    fixtures = ((1, 4, 0), (1, 6, 7), (5, 8, 3), (6, 3, 5),
                (11, 4, 0), (11, 8, 6), (16, 5, 1), (17, 6, 5))
    for x, y, z in fixtures:
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "lantern", hanging="true")

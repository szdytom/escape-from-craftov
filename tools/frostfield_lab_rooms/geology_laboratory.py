"""Windowless 1×2 laboratory for comparing strata from the three dimensions."""

from frostfield_lab_materials import BLACK, CEILING, CEILING_Y, CLEAR, GRAY, QUARTZ
from frostfield_sentries import NORTH, SOUTH

SIZE = (CLEAR, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 2, SOUTH), (4, CEILING_Y - 1, 15, NORTH))

TEAL = "cyan_terracotta"
BRASS = "yellow_terracotta"
FRAME = "waxed_oxidized_cut_copper"
GRATE = "waxed_oxidized_copper_grate"
STEEL = "polished_deepslate"


def build(piece):
    piece.box(0, 0, 0, 8, 0, 18, CEILING)
    piece.box(3, 0, 0, 5, 0, 2, GRAY)
    piece.box(4, 0, 0, 4, 0, 2, QUARTZ)
    for x, z, trim in ((2, 4, TEAL), (4, 10, BRASS)):
        piece.box(x - 1, 0, z - 1, x + 3, 0, z + 3, trim)
        piece.box(x, 0, z, x + 2, 0, z + 2, GRAY)
        for edge in (x - 1, x + 3):
            piece.block(edge, 0, z + 1, BLACK)

    core_press(piece)
    resonance_scanner(piece)
    specimen_archive(piece)
    lighting(piece)
    return ((2, 1, 8), (6, 1, 14))


def core_press(piece):
    # The two-block plinth screens a crate bay while leaving both side aisles open.
    piece.box(2, 1, 4, 4, 1, 6, STEEL)
    piece.box(2, 2, 4, 4, 2, 6, QUARTZ)
    piece.block(2, 1, 4, GRATE)
    piece.block(4, 1, 4, GRATE)
    piece.sign(3, 2, 3, "vel dara", "tor mera", facing=NORTH, font="minecraft:alt")

    # The overhead press head is supported by two copper uprights.
    for x in (2, 4):
        piece.box(x, 3, 6, x, 5, 6, FRAME)
    piece.box(2, 5, 5, 4, 5, 5, FRAME)
    piece.box(2, 5, 6, 4, 5, 6, FRAME)
    piece.block(3, 4, 5, "piston", facing="down")
    piece.block(3, 3, 5, "deepslate_copper_ore")
    piece.block(3, 3, 4, "calcite")
    piece.block(2, 3, 4, "lever", face="floor", facing=NORTH)
    piece.block(4, 3, 4, "comparator", facing=SOUTH)


def resonance_scanner(piece):
    # A staggered second plinth creates another solid break in the sightline.
    frame = "waxed_exposed_cut_copper"
    piece.box(4, 1, 10, 6, 1, 12, STEEL)
    piece.box(4, 2, 10, 6, 2, 12, GRAY)
    piece.box(4, 2, 10, 6, 2, 10, frame)
    for x, facing in ((4, "east"), (6, "west")):
        piece.block(x, 3, 11, "observer", facing=facing)
        piece.block(x, 4, 11, "waxed_exposed_copper_grate")
        piece.block(x, 5, 11, frame)
    piece.block(5, 3, 11, "end_stone")
    piece.box(5, 4, 10, 5, 4, 11, "purple_stained_glass")
    piece.block(5, 5, 10, frame)
    piece.block(5, 5, 11, "lodestone")
    piece.block(4, 3, 10, "repeater", facing=NORTH)
    piece.sign(
        5, 2, 9, "darven voltak en", "kerval narvek tu", facing=NORTH, font="minecraft:alt",
        top="veltora darven", bottom="vortan merok tel",
    )


def specimen_archive(piece):
    # Three columns repeat the same pale seam in otherwise unrelated material.
    for x, label, trim, layers in (
        (1, "mer ven", TEAL, ("tuff", "deepslate_iron_ore", "dripstone_block")),
        (4, "nor tala", BRASS, ("blackstone", "nether_quartz_ore", "smooth_basalt")),
        (7, "rai orin", "purple_terracotta", ("end_stone_bricks", "end_stone", "purpur_block")),
    ):
        piece.block(x, 0, 16, trim)
        piece.block(x, 1, 18, STEEL)
        piece.block(x, 2, 18, trim)
        for y, rock in zip((3, 5, 6), layers):
            piece.block(x, y, 18, rock)
        piece.block(x, 4, 18, "calcite")
        piece.block(x, 7, 18, QUARTZ)
        piece.sign(x, 2, 17, label, "sul mera", facing=NORTH, font="minecraft:alt")
    for x in (0, 2, 3, 5, 6, 8):
        piece.box(x, 3, 18, x, 6, 18, GRAY)
    piece.box(0, 7, 18, 8, 7, 18, QUARTZ)


def lighting(piece):
    # Short drops fill the upper corners while long drops reach around the equipment.
    fixtures = ((1, 1, (4,)), (6, 2, (3,)), (6, 3, (8,)),
                (1, 9, (3, 8)), (7, 9, (4,)), (6, 15, (3, 8)), (1, 17, (4,)))
    for x, z, heights in fixtures:
        piece.box(x, min(heights) + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        for y in heights:
            piece.block(x, y, z, "sea_lantern")

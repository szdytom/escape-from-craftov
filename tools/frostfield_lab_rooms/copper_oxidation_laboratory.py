"""Basement 1×1 laboratory comparing the four stages of copper oxidation."""

from frostfield_lab_materials import CEILING, CEILING_Y, CLEAR, GRAY, QUARTZ, WHITE
from frostfield_sentries import EAST, NORTH, SOUTH

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((6, CEILING_Y - 1, 5, NORTH),)
COPPER_TRIM = "waxed_weathered_cut_copper"
REFERENCE_SAMPLES = (
    ("waxed_copper_block", "vek dar"),
    ("waxed_exposed_copper", "vek vesh"),
    ("waxed_weathered_copper", "vek rai"),
    ("waxed_oxidized_copper", "vek tera"),
)


def build(piece):
    last = CLEAR - 1
    piece.box(0, 0, 0, last, 0, last, CEILING)
    piece.box(3, 0, 0, 5, 0, 1, WHITE)
    piece.box(3, 0, 2, 5, 0, 4, GRAY)
    for x in (2, 6):
        piece.box(x, 0, 2, x, 0, 5, "orange_terracotta")
    piece.box(1, 0, 7, 7, 0, 8, WHITE)

    # The solid island screens the three-wide door while leaving two clear entry rows.
    piece.box(3, 1, 2, 5, 1, 4, GRAY)
    piece.box(3, 2, 2, 5, 2, 4, QUARTZ)
    piece.box(3, 2, 2, 5, 2, 2, COPPER_TRIM)
    piece.block(4, 3, 3, "copper_block")
    piece.block(5, 3, 3, "observer", facing="west")
    piece.sign(
        4, 2, 1, "torven nekta sul", "darev morak vel", facing=NORTH, font="minecraft:alt",
        top="karven talor dor", bottom="vekta norven ak",
    )

    # A two-block-high cabinet doubles as the sample preparation bench.
    piece.box(0, 1, 3, 0, 1, 5, COPPER_TRIM)
    piece.box(0, 2, 3, 0, 2, 5, QUARTZ)
    piece.block(0, 3, 4, "water_cauldron", level="3")

    piece.box(1, 1, 8, 7, 1, 8, GRAY)
    piece.box(1, 2, 8, 7, 2, 8, QUARTZ)
    for x, (sample, label) in zip((1, 3, 5, 7), REFERENCE_SAMPLES, strict=True):
        piece.block(x, 3, 8, sample)
        piece.sign(x, 2, 7, label, "kes orin", facing=NORTH, font="minecraft:alt")

    room_lighting(piece)
    return ((4, 1, 6),)


def room_lighting(piece):
    y = 4
    first, last = 2, CLEAR - 3
    for edge in (first, last):
        piece.box(first + 1, y, edge, last - 1, y, edge, "end_rod", facing=EAST)
        piece.box(edge, y, first + 1, edge, y, last - 1, "end_rod", facing=SOUTH)
        for z in (first, last):
            piece.block(edge, y, z, "cut_copper")
            piece.box(edge, y + 1, z, edge, CEILING_Y - 1, z, "chain", axis="y")

    # High corner pendants reach the wall and floor beyond the smaller square.
    for x in (0, CLEAR - 1):
        for z in (0, CLEAR - 1):
            piece.box(x, 8, z, x, CEILING_Y - 1, z, "chain", axis="y")
            piece.block(x, 7, z, "lantern", hanging="true")

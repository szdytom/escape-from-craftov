"""Basement 1×1 laboratory comparing two working activator-rail duplicators."""

from frostfield_lab_materials import BASE, CEILING, CEILING_Y, CLEAR, GRAY, WHITE, YELLOW
from frostfield_sentries import NORTH

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 4, NORTH),)


def build(piece):
    last = CLEAR - 1
    piece.box(0, 0, 0, last, 0, last, CEILING)
    piece.box(3, 0, 0, 5, 0, 1, WHITE)
    for left in (1, 5):
        piece.box(left, 0, 3, left + 2, 0, 6, GRAY)
        for x in (left, left + 2):
            piece.block(x, 0, 3, YELLOW)
            piece.block(x, 0, 6, YELLOW)

    # A blast screen breaks up the entrance sightline, with a three-wide route on each side.
    piece.box(3, 1, 2, 5, 1, 2, BASE)
    piece.box(3, 2, 2, 5, 2, 2, WHITE)
    piece.sign(4, 2, 1, "nor tera", "mer dara", facing=NORTH, font="minecraft:alt")

    for x, casing, latch, label, reference in (
        (2, "waxed_cut_copper", "iron_trapdoor", "vel mera", "tor vosh"),
        (6, "waxed_oxidized_cut_copper", "note_block", "vel tera", "tor ven"),
    ):
        duplicator(piece, x, latch)
        outside = 1 if x == 2 else 7
        piece.block(outside, 1, 4, BASE)
        piece.block(outside, 2, 4, casing)
        piece.sign(outside, 2, 3, label, reference, facing=NORTH, font="minecraft:alt")
        piece.block(outside, 1, 8, BASE)
        piece.block(outside, 2, 8, casing)

    room_lighting(piece)
    return ((4, 1, 8),)


def duplicator(piece, x, latch):
    # P1's opposing pistons use an iron trapdoor to order the feedback
    # updates on 1.21.1. P2 uses the note block from the reference.
    piece.block(x, 1, 4, "piston", facing="up")
    piece.block(x, 2, 4, "observer", facing="down")
    piece.block(x, 3, 4, "activator_rail", shape="north_south", powered="false")
    piece.block(x, 5, 4, "piston", facing="down")
    piece.block(x, 5, 5, "iron_block")
    piece.block(x, 4, 5, "observer", facing="down")
    piece.block(x, 3, 5, "observer", facing="north")
    piece.block(x, 2, 5, "observer", facing="south")

    # The lever faces the rear aisle and strongly powers its iron mounting block.
    # The feedback block holds its state until the lever releases it.
    if latch == "iron_trapdoor":
        piece.block(x, 2, 6, latch, facing="north", half="top", open="true", powered="true")
    else:
        piece.block(x, 2, 6, latch, instrument="basedrum", powered="true")
    piece.block(x, 3, 6, "iron_block")
    piece.block(x, 3, 7, "lever", face="wall", facing="south", powered="true")


def room_lighting(piece):
    # Two rows of pendants cover both the floor and the upper wall faces.
    for z in (2, 6):
        for x in (1, 4, 7):
            piece.box(x, 6, z, x, CEILING_Y - 1, z, "chain", axis="y")
            piece.block(x, 5, z, "sea_lantern")

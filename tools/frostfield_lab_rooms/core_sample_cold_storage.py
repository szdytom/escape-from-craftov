"""North wing core sample cold store, authored with the door facing north."""

from frostfield_lab_materials import BASE, CEILING, CEILING_Y, CLEAR, GRAY, QUARTZ
from frostfield_sentries import NORTH, SOUTH

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((2, CEILING_Y - 1, 7, SOUTH), (16, CEILING_Y - 1, 11, NORTH))

TRACK = "light_blue_terracotta"
INSULATION = "cyan_concrete"
FRAME = "waxed_oxidized_cut_copper"
GRATE = "waxed_oxidized_copper_grate"


def build(piece):
    flooring(piece)
    for left in (3, 12):
        transfer_station(piece, left)
        freezer_bank(piece, left)
    rear_manifold(piece)
    lighting(piece)
    return ((4, 1, 17), (14, 1, 17))


def flooring(piece):
    piece.box(0, 0, 0, 18, 0, 18, CEILING)
    piece.box(1, 0, 1, 17, 0, 17, GRAY)
    piece.box(7, 0, 0, 11, 0, 17, TRACK)
    piece.box(1, 0, 8, 17, 0, 10, TRACK)

    # Flush with the aisles so the mission can place its lodestone at (9, 1, 9).
    piece.box(7, 0, 7, 11, 0, 11, QUARTZ)
    piece.box(8, 0, 8, 10, 0, 10, INSULATION)
    piece.block(9, 0, 9, "chiseled_quartz_block")
    for x in (7, 11):
        for z in (7, 11):
            piece.block(x, 0, z, FRAME)

    for x in (3, 12):
        piece.box(x, 0, 16, x + 3, 0, 17, TRACK)


def transfer_station(piece, left):
    right = left + 3
    piece.box(left, 1, 4, right, 1, 5, BASE)
    piece.box(left, 2, 4, right, 2, 5, QUARTZ)
    piece.box(left, 2, 4, right, 2, 4, FRAME)
    piece.block(left + 1, 3, 5, "observer", facing=SOUTH)
    piece.block(left + 2, 3, 5, "heavy_weighted_pressure_plate")


def freezer_bank(piece, left):
    right = left + 3
    piece.box(left, 1, 12, right, 1, 15, BASE)
    piece.box(left, 2, 12, right, 2, 15, INSULATION)
    piece.box(left, 3, 12, right, 3, 15, QUARTZ)
    piece.box(left + 1, 3, 12, right - 1, 3, 15, "packed_ice")
    piece.box(left + 1, 3, 12, right - 1, 3, 12, "light_blue_stained_glass")
    piece.box(left + 1, 3, 15, right - 1, 3, 15, GRATE)
    piece.box(left, 4, 12, right, 4, 15, QUARTZ)
    for x in (left, right):
        piece.box(x, 2, 12, x, 3, 12, FRAME)
        piece.box(x, 2, 15, x, 3, 15, FRAME)
    piece.box(left + 1, 5, 13, right - 1, 5, 14, GRATE)


def rear_manifold(piece):
    piece.box(6, 1, 18, 12, 1, 18, BASE)
    piece.box(6, 2, 18, 12, 2, 18, INSULATION)
    piece.box(6, 3, 18, 12, 3, 18, GRATE)
    piece.box(6, 4, 18, 12, 4, 18, QUARTZ)
    for x in (6, 9, 12):
        piece.block(x, 3, 18, "observer", facing=NORTH)


def lighting(piece):
    for x, z in ((9, 10), (4, 16), (14, 16)):
        piece.block(x, CEILING_Y, z, "sea_lantern")

    # High fixtures wash the upper walls while the long drops light the equipment aisles.
    for x, y, z in (
        (6, 5, 0), (12, 5, 0),
        (1, 4, 3), (17, 4, 3), (2, 8, 4), (9, 5, 4), (16, 8, 4),
        (5, 4, 7), (13, 4, 7), (0, 4, 11), (18, 4, 11), (9, 4, 12),
        (9, 4, 16), (2, 4, 17), (16, 4, 17),
    ):
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "sea_lantern")

"""One-bay portal laboratory for either an interior or windowed slot."""

from frostfield_lab_materials import BASE, CEILING_Y, CLEAR, GRAY, WHITE, YELLOW
from frostfield_sentries import SOUTH, WEST

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 1, SOUTH), (7, CEILING_Y - 1, 5, WEST))


def build(piece):
    piece.box(0, 0, 0, 8, 0, 8, WHITE)
    piece.box(1, 0, 1, 7, 0, 7, GRAY)
    piece.box(0, 0, 3, 2, 0, 6, BASE)
    piece.box(7, 0, 1, 7, 0, 4, BASE)
    piece.box(4, 0, 7, 7, 0, 7, BASE)
    piece.box(6, 0, 2, 6, 0, 3, "cyan_concrete")
    piece.box(5, 0, 6, 6, 0, 6, YELLOW)

    water_portal(piece)
    dry_portals(piece)
    controls(piece)
    lights(piece)
    return ((1, 1, 1), (8, 1, 6))


def water_portal(piece):
    # The existing west partition at x=-1 closes the back of the open portal.
    for y in (1, 5):
        piece.box(0, y, 3, 0, y, 6, "glowstone")
    for z in (3, 6):
        piece.box(0, 2, z, 0, 4, z, "glowstone")

    # The frame is the back of the catch basin; bottom slabs retain the spill on its three open sides.
    for x, z in ((1, 3), (1, 6), (2, 4), (2, 5)):
        piece.block(x, 1, z, "smooth_stone_slab", type="bottom", waterlogged="false")
    # Seed the settled waterfall and pool so the saved template and preview match the live portal.
    piece.block(0, 2, 5, "water", level="0")
    piece.block(1, 2, 5, "water", level="1")
    piece.block(1, 1, 5, "water", level="8")
    piece.block(1, 1, 4, "water", level="1")


def dry_portals(piece):
    for z in (1, 4):
        piece.box(7, 1, z, 7, 5, z, "diamond_block")
    for y in (1, 5):
        piece.box(7, y, 2, 7, y, 3, "diamond_block")
    piece.box(7, 2, 2, 7, 4, 3, "purple_stained_glass")

    for x in (4, 7):
        piece.box(x, 1, 7, x, 4, 7, "soul_sand")
    for y in (1, 4):
        piece.box(5, y, 7, 6, y, 7, "soul_sand")
    piece.box(5, 2, 7, 6, 2, 7, "soul_fire")


def controls(piece):
    # A solid two-block-wide console breaks the sightline from the entry.
    piece.box(4, 1, 3, 5, 1, 3, BASE)
    piece.block(4, 2, 3, "waxed_weathered_cut_copper")
    piece.block(5, 2, 3, "observer", facing="north")
    piece.block(4, 3, 3, "lever", face="floor", facing="north")
    piece.block(5, 3, 3, "heavy_weighted_pressure_plate")


def lights(piece):
    piece.block(4, CEILING_Y - 1, 4, "sea_lantern")
    for x, y, z in ((1, 4, 0), (7, 4, 0), (8, 5, 7)):
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "lantern", hanging="true")

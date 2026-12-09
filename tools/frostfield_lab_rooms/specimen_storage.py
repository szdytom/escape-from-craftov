"""Windowless 1×2 specimen storage room with staggered cabinets."""

from frostfield_lab_materials import BASE, CEILING, CEILING_Y, CLEAR, GRAY, QUARTZ
from frostfield_sentries import NORTH, SOUTH

SIZE = (CLEAR, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((6, CEILING_Y - 1, 3, SOUTH), (2, CEILING_Y - 1, 14, NORTH))

FRAME = "waxed_oxidized_cut_copper"
GRATE = "waxed_oxidized_copper_grate"
TRIM = "cyan_terracotta"


def build(piece):
    piece.box(0, 0, 0, 8, 0, 18, CEILING)
    for x in (0, 8):
        piece.box(x, 0, 0, x, 0, 18, GRAY)
    piece.box(3, 0, 0, 5, 0, 1, QUARTZ)

    intake_console(piece)
    sample_cabinet(piece, 2, 4, "deepslate_diamond_ore", "vek nera")
    sample_cabinet(piece, 4, 10, "basalt", "tor vash")
    refrigeration_bank(piece)

    for x in (1, 7):
        piece.box(x, 0, 15, x, 0, 17, TRIM)
    lighting(piece)
    return ((1, 1, 16), (7, 1, 16))


def intake_console(piece):
    piece.box(0, 1, 1, 1, 1, 2, BASE)
    piece.box(0, 2, 1, 1, 2, 2, "smooth_quartz_slab", type="bottom")
    piece.block(0, 2, 2, "observer", facing="east")
    piece.sign(2, 1, 2, "kes mura", "ral vesh", facing="east", font="minecraft:alt")


def sample_cabinet(piece, x, z, sample, label):
    piece.box(x, 0, z - 1, x + 2, 0, z + 3, TRIM)
    # The opaque lower two courses provide cover through the whole footprint.
    piece.box(x, 1, z, x + 2, 1, z + 2, BASE)
    piece.box(x, 2, z, x + 2, 2, z + 2, QUARTZ)
    for side in (x, x + 2):
        for end in (z, z + 2):
            piece.box(side, 2, end, side, 3, end, FRAME)
        piece.block(side, 3, z + 1, "light_blue_stained_glass")
    for end in (z, z + 2):
        piece.block(x + 1, 3, end, "light_blue_stained_glass")
    piece.block(x + 1, 3, z + 1, sample)
    piece.box(x, 4, z, x + 2, 4, z + 2, QUARTZ)
    piece.box(x, 4, z + 1, x + 2, 4, z + 1, FRAME)
    piece.sign(x + 1, 2, z - 1, label, facing=NORTH, font="minecraft:alt")


def refrigeration_bank(piece):
    piece.box(2, 1, 18, 6, 2, 18, BASE)
    piece.box(2, 3, 18, 6, 4, 18, FRAME)
    piece.box(2, 5, 18, 6, 5, 18, QUARTZ)
    for x in (3, 5):
        piece.block(x, 3, 18, GRATE)
        piece.block(x, 4, 18, GRATE)
    piece.block(4, 3, 18, "observer", facing=NORTH)
    piece.sign(4, 2, 17, "mer sova", "vel kor", facing=NORTH, font="minecraft:alt")


def lighting(piece):
    # Recessed lights reach the upper walls. Pendants reach the floor around the cabinets.
    for z in (1, 10):
        piece.block(4, CEILING_Y, z, "sea_lantern")
    for x, y, z in (
        (4, 4, 0), (1, 5, 5), (8, 4, 5), (3, 4, 9),
        (7, 4, 13), (1, 4, 14), (2, 5, 17), (7, 5, 17),
    ):
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "sea_lantern")

"""Basement observation booth and sealed Herobrine summoning chamber."""

from frostfield_lab_materials import BASE, BLACK, CLEAR, GRAY, WHITE
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

CEILING_Y = 7
SEAT_Z = 4
GLASS_Z = 10
RITUAL_Z = 15
SIZE = (CLEAR, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, GLASS_Z - 2, NORTH),)

COPPER = "waxed_weathered_cut_copper"
PANEL = "smooth_stone"


def build(piece):
    piece.box(0, 0, 0, 8, 0, SIZE[2] - 1, BASE)
    piece.box(1, 0, 0, 7, 0, GLASS_Z - 1, GRAY)
    piece.box(3, 0, 0, 5, 0, GLASS_Z - 1, PANEL)
    piece.box(2, 0, RITUAL_Z - 2, 6, 0, RITUAL_Z + 2, "deepslate_tiles")

    shell(piece)
    observation_booth(piece)
    summoning_altar(piece)
    lighting(piece)
    return ((1, 1, 7), (7, 1, 7))


def shell(piece):
    rear = SIZE[2] - 1
    top = CEILING_Y - 1
    for x in (0, 8):
        piece.box(x, 1, 0, x, top, rear, PANEL)
        piece.box(x, 1, 0, x, 1, rear, BASE)
    piece.box(1, 1, rear, 7, top, rear, PANEL)
    piece.box(1, 1, rear, 7, 1, rear, BASE)
    for left, right in ((1, 2), (6, 7)):
        piece.box(left, 1, 0, right, 3, 0, PANEL)
    piece.box(1, 4, 0, 7, top, 0, WHITE)
    piece.box(0, CEILING_Y, 0, 8, CEILING_Y, rear, "light_gray_concrete")

    piece.box(1, 1, GLASS_Z, 7, top, GLASS_Z, WHITE)
    piece.box(1, 1, GLASS_Z, 7, 1, GLASS_Z, BASE)
    piece.box(3, 1, GLASS_Z, 5, 1, GLASS_Z, BLACK)
    piece.box(2, 2, GLASS_Z, 6, 4, GLASS_Z, COPPER)
    piece.box(3, 2, GLASS_Z, 5, 3, GLASS_Z, "glass")


def observation_booth(piece):
    for x in (3, 5):
        piece.block(x, 1, SEAT_Z, "dark_oak_stairs", facing=NORTH, half="bottom")

    # Leave the three-block approach and both outer bypasses open around the cabinets.
    for x, facing in ((2, EAST), (6, WEST)):
        piece.box(x, 1, 2, x, 1, 3, BASE)
        piece.box(x, 2, 2, x, 2, 3, COPPER)
        piece.block(x, 2, 2, "observer", facing=facing)

    for x in (2, 6):
        piece.sign(x, 2, GLASS_Z - 1, "Herobine", facing=NORTH, preserve_text=True)


def summoning_altar(piece):
    piece.box(3, 1, RITUAL_Z - 1, 5, 1, RITUAL_Z + 1, "gold_block")
    piece.block(4, 1, RITUAL_Z, "mossy_cobblestone")
    piece.block(4, 2, RITUAL_Z, "netherrack")
    for x, z in ((3, RITUAL_Z), (5, RITUAL_Z), (4, RITUAL_Z - 1), (4, RITUAL_Z + 1)):
        piece.block(x, 2, z, "redstone_torch", lit="true")


def lighting(piece):
    piece.block(4, 4, 1, "wall_torch", facing=SOUTH)
    piece.block(4, 4, GLASS_Z - 1, "wall_torch", facing=NORTH)
    piece.block(4, 3, SIZE[2] - 2, "wall_torch", facing=NORTH)
    for x, facing in ((1, EAST), (7, WEST)):
        piece.block(x, 3, SEAT_Z + 1, "wall_torch", facing=facing)
        piece.block(x, 4, GLASS_Z + 2, "wall_torch", facing=facing)

"""Windowless 2×2 laboratory for a shielded beacon."""

from random import Random

from frostfield_lab_materials import BLACK, CEILING, CEILING_Y, CLEAR, COPPER_LIGHT, GRAY, WHITE, WHITE_SLAB, YELLOW
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((3, CEILING_Y - 1, 3, SOUTH), (15, CEILING_Y - 1, 15, WEST))
BASE_METALS = ("iron_block", "gold_block", "emerald_block")
COOLING_CASING = "waxed_weathered_cut_copper"


def build(piece):
    last = SIZE[0] - 1
    piece.box(0, 0, 0, last, 0, last, WHITE)
    piece.box(4, 0, 4, 14, 0, 14, GRAY)
    for offset in range(4, 15, 2):
        for x, z in ((offset, 4), (offset, 14), (4, offset), (14, offset)):
            piece.block(x, 0, z, YELLOW)

    beacon_assembly(piece)
    monitoring_console(piece)
    for z, sample in ((4, "amethyst_block"), (10, "waxed_oxidized_copper")):
        sample_chamber(piece, z, sample)
    cooling_manifold(piece)
    room_lighting(piece)

    return {"archive": ((0, 1, 13),), "material": ((18, 1, 15),)}


def room_lighting(piece):
    # The crop-room light strip forms a square around the beacon's vertical axis.
    for edge in (4, 14):
        piece.box(5, 6, edge, 13, 6, edge, "end_rod", facing=EAST)
        piece.box(edge, 6, 5, edge, 6, 13, "end_rod", facing=SOUTH)
        for z in (4, 14):
            piece.block(edge, 6, z, COPPER_LIGHT, lit="true")
            piece.box(edge, 7, z, edge, CEILING_Y - 1, z, "chain", axis="y")

    # High torches light the perimeter above the frame. Low torches fill the aisles around the equipment.
    last = SIZE[0] - 1
    for x, facing, low in ((0, EAST, (2, 11, 14, 18)), (last, WEST, (2, 9, 17))):
        for z in low:
            piece.block(x, 2, z, "wall_torch", facing=facing)
        for z in (6, 12):
            piece.block(x, 8, z, "wall_torch", facing=facing)
    for z, facing in ((0, SOUTH), (last, NORTH)):
        for x in (3, CLEAR, 15):
            piece.block(x, 8, z, "wall_torch", facing=facing)
    for x in (7, 11):
        piece.block(x, 1, 0, "wall_torch", facing=SOUTH)
    piece.block(CLEAR, 2, last, "wall_torch", facing=NORTH)

    # A recessed bulb lights the space above the frame's center.
    piece.block(CLEAR - 1, CEILING_Y, CLEAR, COPPER_LIGHT, lit="true")


def beacon_assembly(piece):
    center = CLEAR
    piece.box(center - 4, 1, center - 4, center + 4, 1, center + 4, "netherite_block")
    piece.box(center - 3, 2, center - 3, center + 3, 2, center + 3, "netherite_block")

    # Keep the shuffled material pattern reproducible in the generated template.
    random = Random("beacon_laboratory")
    for y, radius in ((3, 2), (4, 1)):
        axis = range(center - radius, center + radius + 1)
        metals = [BASE_METALS[index % len(BASE_METALS)] for index in range(len(axis) ** 2)]
        random.shuffle(metals)
        blocks = iter(metals)
        for z in axis:
            for x in axis:
                piece.block(x, y, z, next(blocks))

    piece.block(center, 5, center, "beacon", {"id": (8, "minecraft:beacon")})
    piece.box(center - 1, CEILING_Y, center - 1, center + 1, CEILING_Y, center + 1, CEILING)
    piece.block(center, CEILING_Y, center, BLACK)


def monitoring_console(piece):
    piece.box(0, 1, 4, 0, 1, 10, WHITE)
    piece.box(1, 1, 4, 1, 1, 10, WHITE_SLAB, type="top")
    piece.box(0, 2, 4, 0, 3, 10, GRAY)
    piece.box(0, 4, 4, 0, 4, 10, WHITE_SLAB, type="bottom")
    for z in (5, 7, 9):
        piece.block(0, 3, z, "cyan_stained_glass")
        piece.block(1, 2, z, "repeater", facing="west")
    piece.block(0, 2, 7, COPPER_LIGHT, lit="true")
    piece.block(1, 2, 8, "lever", face="floor", facing="east")


def sample_chamber(piece, z, sample):
    piece.box(16, 1, z, 18, 1, z + 2, GRAY)
    piece.box(16, 2, z, 18, 3, z + 2, "light_blue_stained_glass")
    piece.box(18, 2, z, 18, 3, z + 2, WHITE)
    piece.box(16, 2, z + 1, 16, 3, z + 1, "glass")
    piece.block(17, 2, z + 1, sample)
    piece.block(17, 3, z + 1, "air")
    piece.box(16, 4, z, 18, 4, z + 2, WHITE)
    piece.block(16, 4, z + 1, COPPER_LIGHT, lit="true")


def cooling_manifold(piece):
    for x in (5, 11):
        piece.box(x, 1, 17, x + 2, 1, 18, GRAY)
        piece.box(x, 2, 17, x + 2, 3, 18, COOLING_CASING)
        piece.block(x + 1, 2, 17, COPPER_LIGHT, lit="true")
        piece.block(x + 1, 3, 17, "observer", facing="north")
        piece.block(x + 1, 4, 18, COOLING_CASING)
    piece.box(6, 5, 18, 12, 5, 18, COOLING_CASING)
    piece.box(8, 5, 18, 10, 5, 18, "waxed_weathered_copper_grate")

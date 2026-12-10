"""1×2 laboratory comparing how slime and honey interact with the same load."""

from frostfield_lab_materials import BASE, BLACK, CEILING, CEILING_Y, CLEAR, GRAY, WHITE
from frostfield_sentries import EAST, NORTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((6, CEILING_Y - 1, 2, EAST), (12, CEILING_Y - 1, 6, WEST))

SLIME_TRIM = "lime_concrete"
HONEY_TRIM = "orange_concrete"
FRAME = "smooth_quartz"
VENT = "waxed_weathered_copper_grate"


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, CEILING)
    piece.box(0, 0, 0, 18, 0, 1, WHITE)
    piece.box(0, 0, 7, 18, 0, 8, WHITE)
    for x, driver, trim, side, title, result in (
        (4, "slime_block", SLIME_TRIM, 1, "sul dara", "vel tala"),
        (14, "honey_block", HONEY_TRIM, -1, "rai vosh", "nor sai"),
    ):
        test_rig(piece, x, driver, trim, side, title, result)

    piston_display(piece)
    room_lighting(piece)
    return ((1, 1, 8), (17, 1, 8))


def test_rig(piece, x, driver, trim, control_side, title, result):
    piece.box(x - 2, 0, 2, x + 2, 0, 6, GRAY)
    for z in (3, 4):
        piece.box(x - 1, 0, z, x + 1, 0, z, BLACK)
        piece.block(x - 2, 0, z, trim)
        piece.block(x + 2, 0, z, trim)
    piece.block(x, 0, 2, trim)

    # The solid cabinet shields the rear aisle. Keep the two stroke cells clear below and around the load.
    piece.box(x - 1, 1, 5, x + 1, 1, 6, BASE)
    piece.box(x - 1, 2, 5, x + 1, 2, 6, FRAME)
    piece.block(x, 2, 6, GRAY)
    for offset in (-1, 1):
        piece.block(x + offset, 2, 6, VENT)
    piece.block(x - control_side, 3, 5, FRAME)
    piece.block(x, 3, 5, "sticky_piston", facing=NORTH, extended="false")
    piece.block(x + control_side, 3, 5, "lever", face="floor", facing=NORTH, powered="false")

    # Both loads use the same slime coupler. The honey actuator slides past it without bonding.
    piece.block(x, 3, 4, driver)
    piece.block(x, 4, 4, "slime_block")
    for offset in (-1, 1):
        piece.block(x + offset, 4, 4, "chiseled_quartz_block")
    piece.sign(x, 2, 4, title, result, facing="north", font="minecraft:alt")


def piston_display(piece):
    # The upright piston has slid off its cradle, leaving one foot up on the rear step.
    piece.box(8, 0, 2, 10, 0, 6, GRAY)
    piece.block(9, 0, 2, WHITE)
    piece.box(8, 0, 3, 10, 0, 3, WHITE)
    piece.block(9, 0, 4, WHITE)
    piece.box(8, 1, 5, 10, 1, 5, BASE)
    piece.block(9, 1, 6, "polished_deepslate_stairs", facing="north")
    piece.block(9, 2, 5, "waxed_cut_copper")
    piece.block(9, 3, 5, "piston", facing="up", extended="false")
    piece.block(8, 3, 5, "lightning_rod", facing=WEST)
    piece.block(8, 2, 5, "polished_deepslate_stairs", facing=EAST)
    piece.block(10, 2, 5, "polished_deepslate_stairs", facing=WEST, half="top")
    piece.sign(9, 2, 4, "mer orin", "tor tala", facing="north", font="minecraft:alt")


def room_lighting(piece):
    # Low suspended lights reach the floor on either side of the opaque cabinets.
    for z, columns in ((2, (1, 5, 9, 13, 17)), (7, (1, 6, 12, 17))):
        for x in columns:
            piece.box(x, 5, z, x, CEILING_Y - 1, z, "chain", axis="y")
            piece.block(x, 4, z, "lantern", hanging="true")

    # Recessed ceiling lights fill the upper wall band and the space above the rigs.
    for x, z in ((0, 4), (4, 4), (9, 3), (14, 4), (18, 4)):
        piece.block(x, CEILING_Y, z, "sea_lantern")

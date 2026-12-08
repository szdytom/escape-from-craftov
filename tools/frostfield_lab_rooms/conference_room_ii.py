"""Windowless 2×2 conference room with a screened foyer and a square table."""

from frostfield_lab_materials import BLACK, CEILING, CEILING_Y, CLEAR, GRAY, QUARTZ
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((7, CEILING_Y - 1, 15, NORTH),)
PAINTINGS = (
    {"pos": (1, 4, 9), "facing": EAST, "variant": "minecraft:fern"},
    {"pos": (17, 4, 9), "facing": WEST, "variant": "minecraft:cotan"},
)

ACOUSTIC = "cyan_terracotta"
TRIM = "stripped_spruce_wood"


def build(piece):
    piece.box(0, 0, 0, 18, 0, 18, CEILING)
    piece.box(6, 0, 0, 12, 0, 4, GRAY)
    piece.box(4, 0, 5, 14, 0, 15, ACOUSTIC)
    piece.box(5, 0, 6, 13, 0, 14, "gray_wool")

    # The screen hides the table from the north door and leaves a turn at each end.
    piece.box(7, 1, 3, 11, 2, 3, GRAY)
    piece.box(8, 2, 3, 10, 2, 3, ACOUSTIC)
    piece.box(7, 3, 3, 11, 3, 3, TRIM, axis="x")

    conference_table(piece)
    furnish_walls(piece)

    # Low filing cabinets provide cover with a passage on both sides.
    for x, facing in ((2, EAST), (16, WEST)):
        piece.box(x, 1, 8, x, 2, 11, GRAY)
        for z in (9, 10):
            piece.block(x, 2, z, "chiseled_bookshelf", facing=facing)
        piece.box(x, 3, 8, x, 3, 11, "spruce_slab", type="bottom")

    lighting(piece)
    return ((2, 1, 15), (16, 1, 15))


def conference_table(piece):
    # A solid central plinth supports the overhanging edge of the tabletop.
    piece.box(6, 1, 7, 12, 1, 13, "dark_oak_slab", type="top")
    piece.box(7, 1, 8, 11, 1, 12, "spruce_planks")
    piece.box(9, 1, 9, 9, 1, 11, ACOUSTIC)
    for x in (7, 9, 11):
        piece.block(x, 1, 6, "dark_oak_stairs", facing=NORTH)
        piece.block(x, 1, 14, "dark_oak_stairs", facing=SOUTH)
        for z in (7, 13):
            piece.block(x, 2, z, "polished_blackstone_pressure_plate")
    for z in (8, 10, 12):
        piece.block(5, 1, z, "dark_oak_stairs", facing=WEST)
        piece.block(13, 1, z, "dark_oak_stairs", facing=EAST)
        for x in (6, 12):
            piece.block(x, 2, z, "polished_blackstone_pressure_plate")
    piece.block(9, 2, 10, "end_rod", facing="up")
    piece.block(9, 2, 8, "potted_azalea_bush")
    piece.block(9, 2, 12, "potted_fern")
    piece.block(10, 2, 10, "white_candle", candles="2", lit="true")


def furnish_walls(piece):
    # Framed acoustic panels back the art on the two long walls.
    for x in (0, 18):
        piece.box(x, 1, 5, x, 6, 13, GRAY)
        piece.box(x, 2, 6, x, 5, 12, ACOUSTIC)
        for z in (5, 13):
            piece.box(x, 2, z, x, 5, z, TRIM, axis="y")
        piece.box(x, 6, 5, x, 6, 13, TRIM, axis="z")

    # The rear presentation wall combines a framed display and a shallow credenza.
    piece.box(5, 1, 18, 13, 6, 18, TRIM, axis="y")
    piece.box(6, 3, 18, 12, 5, 18, BLACK)
    piece.box(6, 2, 18, 12, 2, 18, ACOUSTIC)
    piece.box(5, 1, 17, 13, 1, 17, GRAY)
    piece.box(6, 2, 17, 12, 2, 17, "smooth_quartz_slab", type="bottom")
    for x in (5, 13):
        piece.block(x, 1, 17, "chiseled_bookshelf", facing=NORTH)
        piece.block(x, 2, 17, "potted_fern")
    piece.box(8, 6, 18, 10, 6, 18, QUARTZ)


def lighting(piece):
    # Dining-hall-style oak arms carry lanterns over the foyer and the side aisles.
    for wall, inward in ((0, 1), (18, -1)):
        crossbar = {wall + inward * offset for offset in range(2, 8)}
        inner, outer = wall + inward * 7, wall + inward * 2

        front_arm = wall + inward * 4
        front = {(x, 2) for x in crossbar} | {(front_arm, z) for z in range(3, 8)}
        chandelier(piece, 5, (front_arm, 3), front, ((outer, 2), (inner, 2), (front_arm, 7)))

        rear_arm = wall + inward * 3
        rear = {(x, 16) for x in crossbar} | {(rear_arm, z) for z in range(11, 16)}
        chandelier(piece, 5, (rear_arm, 15), rear, ((outer, 16), (inner, 16), (rear_arm, 11)))

    chandelier(piece, 6, (9, 10), {(9, z) for z in range(6, 15)}, ((9, 6), (9, 14)))

    # Recessed lights reach the upper wall faces above the suspended lanterns.
    for x, z in ((0, 4), (18, 4), (1, 12), (17, 12), (3, 18), (15, 18), (9, 0), (9, 8)):
        piece.block(x, CEILING_Y, z, "sea_lantern")


def chandelier(piece, beam_y, mount, beams, lanterns):
    x, z = mount
    piece.box(x, beam_y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
    for x, z in sorted(beams):
        piece.block(x, beam_y, z, "dark_oak_fence",
                    north=str((x, z - 1) in beams).lower(), east=str((x + 1, z) in beams).lower(),
                    south=str((x, z + 1) in beams).lower(), west=str((x - 1, z) in beams).lower())
    for x, z in lanterns:
        piece.block(x, beam_y - 1, z, "lantern", hanging="true")

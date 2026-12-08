"""Basement 2×2 dining hall with a lower copper ceiling."""

from frostfield_lab_materials import (
    BASE, CEILING, CEILING_Y, CLEAR, COPPER_LIGHT, GRAY, PANE, QUARTZ, WHITE, WHITE_SLAB, YELLOW,
)
from frostfield_sentries import EAST, NORTH, WEST

DINING_CEILING_Y = CEILING_Y - 1
SIZE = (2 * CLEAR + 1, DINING_CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = (
    (6, DINING_CEILING_Y - 1, 3, EAST),
    (13, DINING_CEILING_Y - 1, 8, WEST),
    (5, DINING_CEILING_Y - 1, 16, NORTH),
)
CUT_COPPER = "waxed_weathered_cut_copper"
COPPER_GRATE = "waxed_weathered_copper_grate"
PAINTINGS = (
    {"pos": (0, 5, 6), "facing": EAST, "variant": "minecraft:cotan"},
    {"pos": (18, 5, 10), "facing": WEST, "variant": "minecraft:bouquet"},
)


def build(piece):
    # From the north door, the entry screen and tray return split traffic between the two aisles.
    piece.box(0, 0, 0, 18, 0, 18, WHITE)
    piece.box(1, 0, 0, 17, 0, 2, CEILING)
    piece.box(0, 0, 16, 18, 0, 18, CEILING)
    piece.box(7, 1, 2, 11, 2, 2, WHITE)
    piece.box(8, 2, 2, 10, 2, 2, GRAY)
    piece.box(7, 3, 2, 11, 3, 2, COPPER_GRATE)
    for x in (7, 11):
        piece.block(x, 3, 2, WHITE)
    piece.box(7, 4, 2, 11, 4, 2, WHITE_SLAB, type="bottom")

    piece.box(1, 1, 0, 3, 2, 0, WHITE)
    piece.box(1, 1, 1, 3, 1, 1, "oak_stairs", facing="north")
    piece.box(15, 1, 0, 17, 2, 0, WHITE)
    piece.box(15, 1, 1, 17, 1, 1, QUARTZ)
    piece.block(16, 1, 1, "cauldron")

    for first, rows in ((2, (4, 10)), (11, (5, 11))):
        last = first + 5
        piece.box(first, 0, 3, last, 0, 12, CEILING)
        piece.box(first, 0, 13, last, 0, 13, YELLOW)
        for z in rows:
            piece.block(first + 1, 1, z, "spruce_stairs", facing="west", half="top")
            piece.block(last - 1, 1, z, "spruce_stairs", facing="east", half="top")
            piece.box(first + 2, 1, z, last - 2, 1, z, "spruce_slab", type="top")
            for x in (first + 2, last - 2):
                piece.block(x, 1, z - 1, "oak_stairs", facing="north")
                piece.block(x, 1, z + 1, "oak_stairs", facing="south")

        divider = (rows[0] + rows[1]) // 2
        divider_start = first + (1 if first == 2 else 2)
        piece.box(divider_start, 1, divider, divider_start + 2, 1, divider, WHITE)
        piece.box(divider_start, 2, divider, divider_start + 2, 2, divider, GRAY)
        piece.box(divider_start, 3, divider, divider_start + 2, 3, divider, WHITE_SLAB, type="bottom")
        piece.box(first, 1, 15, last, 1, 15, QUARTZ)
        piece.box(first + 1, 2, 15, last - 1, 2, 15, PANE, east="true", west="true")
        outer, inner = (first, last) if first == 2 else (last, first)
        piece.box(outer, 1, 14, outer, 2, 15, WHITE)
        piece.box(outer, 2, 14, outer, 2, 15, GRAY)
        piece.block(outer, 3, 15, "lantern")
        piece.block(inner, 2, 15, "heavy_weighted_pressure_plate")

    piece.block(4, 2, 4, "white_candle", candles="2", lit="true")
    piece.block(14, 2, 5, "potted_flowering_azalea_bush")
    piece.block(5, 2, 10, "potted_azalea_bush")
    piece.block(13, 2, 11, "orange_candle", lit="true")

    piece.box(8, 1, 6, 10, 1, 7, WHITE)
    piece.box(8, 2, 6, 10, 2, 7, GRAY)
    piece.box(8, 3, 6, 10, 3, 7, WHITE_SLAB, type="bottom")
    piece.box(8, 1, 5, 10, 1, 5, QUARTZ)
    piece.box(8, 2, 5, 10, 2, 5, "heavy_weighted_pressure_plate")

    for x, z in ((0, 11), (18, 10)):
        piece.box(x, 1, z, x, 3, z + 2, WHITE)
        piece.box(x, 2, z, x, 2, z + 2, GRAY)

    piece.box(2, 1, 18, 16, 4, 18, WHITE)
    piece.box(2, 2, 18, 16, 2, 18, CEILING)
    piece.box(2, 4, 18, 16, 4, 18, WHITE_SLAB, type="top")
    for x, appliance in ((3, "smoker"), (4, "smoker"), (6, "furnace")):
        piece.block(x, 1, 18, appliance, facing="north")
    piece.block(5, 0, 18, BASE)
    piece.block(5, 1, 18, "campfire", facing="north", lit="true")
    piece.box(5, 2, 18, 5, 3, 18, "air")
    piece.block(5, 1, 17, "iron_bars", east="true", west="true")
    piece.box(3, 4, 17, 7, 4, 17, "smooth_quartz_stairs", facing="south", half="top")
    piece.box(12, 3, 17, 15, 3, 17, "smooth_quartz_slab", type="top")
    piece.box(13, 1, 18, 14, 1, 18, "cauldron")
    piece.block(14, 3, 18, COPPER_LIGHT, lit="true")

    ceiling = DINING_CEILING_Y
    piece.box(0, ceiling, 0, 18, ceiling, 18, "waxed_oxidized_cut_copper")
    piece.box(1, ceiling, 1, 17, ceiling, 17, CUT_COPPER)
    for x in (8, 10):
        piece.box(x, ceiling, 1, x, ceiling, 17, "waxed_exposed_cut_copper")
    piece.box(9, ceiling, 1, 9, ceiling, 17, COPPER_GRATE)
    for z in (2, 7, 12, 17):
        for x in (1, 6, 11, 16):
            piece.box(x, ceiling, z, x + 1, ceiling, z, "sea_lantern")
    for z in (5, 13):
        dining_chandelier(piece, z)

    return {"food": ((1, 1, 18),), "general": ((17, 1, 18),),
            "material": ((17, 1, 12),), "tactical": ((2, 1, 12),)}


def dining_chandelier(piece, z):
    piece.block(9, DINING_CEILING_Y, z, CUT_COPPER)
    piece.block(9, 8, z, "dark_oak_fence")
    for offset in range(-3, 4):
        backward = str(offset > -3).lower()
        forward = str(offset < 3).lower()
        piece.block(9 + offset, 7, z, "dark_oak_fence", east=forward, west=backward)
        piece.block(9, 7, z + offset, "dark_oak_fence", south=forward, north=backward)
    piece.block(9, 7, z, "dark_oak_fence", north="true", east="true", south="true", west="true")
    for dx, dz in ((-3, 0), (3, 0), (0, -3), (0, 3)):
        piece.block(9 + dx, 6, z + dz, "lantern", hanging="true")

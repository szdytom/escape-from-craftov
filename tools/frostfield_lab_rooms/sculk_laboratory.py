"""Windowless 1×2 laboratory with a baffled north entrance and a sculk assay alcove."""

from frostfield_lab_materials import CEILING_Y, CLEAR, GRAY
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (CLEAR, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 7, SOUTH), (5, CEILING_Y - 1, 14, NORTH))

TILES = "deepslate_tiles"
BRICKS = "deepslate_bricks"
POLISHED = "polished_deepslate"
CHISELED = "chiseled_deepslate"


def build(piece):
    piece.box(0, 0, 0, 8, 0, 18, GRAY)
    piece.box(3, 0, 0, 5, 0, 14, TILES)
    piece.box(4, 0, 4, 4, 0, 14, "cyan_wool")
    for z in (5, 10, 14):
        piece.box(2, 0, z, 6, 0, z, POLISHED)
    for x, z in ((1, 5), (7, 6), (1, 11), (7, 9), (1, 15), (7, 16)):
        piece.box(x, 0, z, x, 0, z + 1, "sculk")

    lining(piece)
    vestibule(piece)
    workbench(piece, 1, 7, "sculk_sensor")
    workbench(piece, 6, 11, "calibrated_sculk_sensor")
    assay_alcove(piece)
    lighting(piece)

    for kind, x, z, facing in (("tactical", 1, 9, EAST), ("material", 7, 14, WEST)):
        piece.block(x, 1, z, f"searchable_crates:{kind}_crate", {
            "id": (8, "searchable_crates:loot_crate"),
            "LootTable": (8, f"craftov:snow/research_{kind}"),
        }, facing=facing)

    return {"archive": ((2, 1, 16),)}


def lining(piece):
    # The liner meets the existing three-wide, three-high door at its inside edge.
    for x in (0, 8):
        piece.box(x, 1, 0, x, 9, 18, BRICKS)
        piece.box(x, 1, 0, x, 1, 18, POLISHED)
        piece.box(x, 5, 0, x, 5, 18, TILES)
        piece.box(x, 8, 0, x, 8, 18, POLISHED)
    piece.box(1, 1, 0, 2, 9, 0, BRICKS)
    piece.box(6, 1, 0, 7, 9, 0, BRICKS)
    piece.box(3, 4, 0, 5, 9, 0, BRICKS)
    piece.box(2, 4, 0, 6, 4, 0, CHISELED)
    piece.box(1, 1, 18, 7, 9, 18, BRICKS)
    piece.box(0, CEILING_Y, 0, 8, CEILING_Y, 18, GRAY)

    for z in (5, 10, 15):
        for wall, shoulder, facing in ((0, 1, "west"), (8, 7, "east")):
            piece.box(wall, 1, z, wall, 8, z, POLISHED)
            piece.block(wall, 3, z, CHISELED)
            piece.box(shoulder, 8, z, shoulder, 9, z, POLISHED)
            piece.block(shoulder, 7, z, "polished_deepslate_stairs", facing=facing, half="top")
        piece.box(2, 9, z, 6, 9, z, POLISHED)
        piece.block(4, 9, z, CHISELED)


def vestibule(piece):
    piece.box(3, 1, 2, 5, 3, 2, BRICKS)
    piece.box(3, 1, 2, 5, 1, 2, POLISHED)
    piece.block(4, 2, 2, "sculk")
    piece.block(4, 3, 2, CHISELED)
    piece.box(3, 4, 2, 5, 4, 2, "deepslate_tile_slab", type="bottom")
    piece.box(4, 1, 3, 4, 3, 3, "cracked_deepslate_bricks")


def workbench(piece, x, z, sensor):
    # The instrument shelf faces the aisle, with full-height masonry behind it.
    outer, inner, attached = (1, 2, "west") if x == 1 else (7, 6, "east")
    piece.box(x, 1, z, x + 1, 2, z + 1, POLISHED)
    piece.box(x, 3, z + 1, x + 1, 3, z + 1, TILES)
    piece.block(inner, 2, z + 1, CHISELED)
    piece.block(inner, 2, z, "cyan_wool")
    piece.block(inner, 3, z, sensor, sculk_sensor_phase="inactive")
    piece.block(outer, 4, z + 1, "waxed_oxidized_copper_grate")
    piece.block(outer, 3, z, "sculk_vein", **{attached: "true"})


def assay_alcove(piece):
    piece.box(3, 0, 15, 5, 0, 17, "sculk")
    piece.box(3, 1, 17, 5, 1, 17, TILES)
    piece.block(3, 2, 17, "sculk_sensor", sculk_sensor_phase="inactive")
    piece.block(5, 2, 17, "sculk_shrieker", can_summon="false")
    piece.block(4, 1, 16, CHISELED)
    piece.block(4, 2, 16, "sculk_catalyst")
    piece.box(3, 2, 18, 5, 5, 18, "sculk")
    for x in (2, 6):
        piece.box(x, 1, 18, x, 5, 18, POLISHED)
        piece.block(x, 2, 18, CHISELED)
    piece.box(2, 6, 18, 6, 6, 18, TILES)
    piece.block(4, 5, 18, "waxed_oxidized_copper_grate")
    piece.block(4, 6, 18, CHISELED)
    for x in (3, 5):
        piece.block(x, 4, 17, "sculk_vein", south="true")


def lighting(piece):
    # The two aisle pendants reach across the room. Soul lanterns light the bays and ends.
    for z, top in ((5, 8), (12, 9)):
        piece.box(4, 6, z, 4, top, z, "chain", axis="y")
        piece.block(4, 5, z, "lantern", hanging="true")
    for left, y, z in ((2, 3, 1), (1, 5, 9), (2, 5, 16)):
        for x in (left, 8 - left):
            piece.box(x, y + 1, z, x, 9, z, "chain", axis="y")
            piece.block(x, y, z, "soul_lantern", hanging="true")

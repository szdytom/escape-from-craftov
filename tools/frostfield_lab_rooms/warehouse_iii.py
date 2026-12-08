"""An interior supply warehouse with a centered north entrance."""

from frostfield_lab_materials import CEILING_Y, CLEAR, GRAY, YELLOW
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

from .warehouse_i import container

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((8, CEILING_Y - 1, 6, NORTH), (10, CEILING_Y - 1, 2, SOUTH))


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, "light_gray_concrete")
    piece.box(7, 0, 0, 11, 0, 7, GRAY)
    piece.box(1, 0, 1, 17, 0, 1, GRAY)
    piece.box(1, 0, 7, 17, 0, 7, GRAY)

    # Loaded racks provide five-block-long cover with a two-block bypass at each end.
    for x, facing in ((5, EAST), (13, WEST)):
        for z, stripe in ((2, 1), (6, 7)):
            piece.box(x, 1, z, x, 2, z, "waxed_weathered_cut_copper")
            piece.block(x, 3, z, "yellow_terracotta")
            piece.block(x, 0, stripe, YELLOW)
        piece.box(x, 3, 3, x, 3, 5, "dark_oak_slab", type="bottom")
        for z in range(3, 6):
            container(piece, x, 1, z, "loot_barrel", facing, "research_material")
            container(piece, x, 2, z, "loot_barrel", facing, "research_general")

    for x in (2, 16):
        piece.block(x, 1, 8, "polished_deepslate")
        piece.block(x, 2, 8, "stripped_spruce_wood")
    for x, block, table in (
        (0, "loot_crate", "research_general"),
        (4, "material_crate", "research_material"),
        (8, "archive_crate", "archive_crate"),
        (10, "tactical_crate", "research_tactical"),
        (14, "material_crate", "research_material"),
        (18, "loot_crate", "research_general"),
    ):
        container(piece, x, 1, 8, block, NORTH, table)

    # Staggered pendants light the corners and both sides of each loaded rack.
    for x, z in ((1, 2), (17, 2), (1, 7), (17, 7), (4, 5), (14, 5),
                 (5, 1), (13, 1), (7, 7), (11, 7), (9, 2)):
        piece.block(x, CEILING_Y, z, GRAY)
        piece.box(x, 6, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, 5, z, "sea_lantern")

    return {"ammo": ((0, 1, 4),), "food": ((18, 1, 4),)}

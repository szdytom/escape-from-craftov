"""An interior warehouse with staggered transverse racks and a rear sample station."""

from functools import partial

from frostfield_lab_materials import BASE, CEILING_Y, CLEAR, GRAY
from frostfield_sentries import EAST, NORTH, WEST

from .warehouse_i import container

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 7, NORTH),)

DRESSINGS = {
    "receiving": ("cyan_stained_glass", "observer", "dropper"),
    "screening": ("orange_stained_glass", "dispenser", "observer"),
    "sorting": ("light_blue_stained_glass", "dropper", "dispenser"),
}


def build(piece, dressing="receiving"):
    piece.box(0, 0, 0, 8, 0, 8, "light_gray_concrete")
    for x0, z0, x1, z1 in ((3, 0, 5, 1), (5, 1, 7, 1), (6, 2, 7, 4),
                           (1, 4, 7, 5), (1, 6, 2, 7), (2, 7, 6, 7)):
        piece.box(x0, 0, z0, x1, 0, z1, GRAY)

    # The wider end of each transverse rack opens onto the next leg of the aisle.
    for left, z in ((1, 2), (3, 6)):
        for x in (left, left + 4):
            piece.box(x, 1, z, x, 2, z, "waxed_cut_copper")
            piece.block(x, 3, z, "orange_terracotta")
        piece.block(left, 0, z - 1, "yellow_concrete")
        piece.block(left + 4, 0, z + 1, "yellow_concrete")
        piece.box(left + 2, 1, z, left + 2, 2, z, "stripped_spruce_wood")
        piece.box(left + 1, 3, z, left + 3, 3, z, "spruce_slab", type="bottom")
        for x in (left + 1, left + 3):
            container(piece, x, 1, z, "loot_barrel", NORTH, "research_general")
            container(piece, x, 2, z, "loot_barrel", NORTH, "research_material")

    container(piece, 1, 1, 8, "archive_crate", NORTH, "archive_crate")
    container(piece, 8, 1, 4, "material_crate", WEST, "research_material")

    # The receiving panel and sample chamber sit against separate solid interior walls.
    glass, scanner, receiver = DRESSINGS[dressing]
    piece.block(0, 1, 4, BASE)
    piece.block(0, 2, 4, receiver, facing=EAST)
    piece.block(0, 3, 4, "waxed_exposed_copper_grate")
    piece.box(3, 1, 8, 5, 1, 8, BASE)
    piece.block(3, 2, 8, scanner, facing=NORTH)
    piece.box(4, 2, 8, 4, 3, 8, glass)
    piece.block(4, 4, 8, "iron_block")
    piece.block(5, 2, 8, "waxed_cut_copper")
    piece.block(5, 3, 8, "lever", face="floor", facing=NORTH)

    # The four lower pendants light the pockets behind the racks.
    for x, y, z in ((1, 4, 1), (1, 4, 7), (4, 7, 4), (7, 4, 1), (7, 4, 7)):
        piece.block(x, CEILING_Y, z, GRAY)
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "sea_lantern")

    return {"general": ((0, 1, 1),), "material": ((6, 1, 8),)}


ALTERNATE_PALETTES = (partial(build, dressing="screening"), partial(build, dressing="sorting"))

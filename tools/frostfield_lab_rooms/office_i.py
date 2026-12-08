"""A window-side office with a screened workstation and filing cabinets."""

from frostfield_lab_materials import CEILING_Y, CLEAR, GRAY
from frostfield_sentries import EAST, NORTH

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 7, NORTH),)


def build(piece):
    piece.box(0, 0, 0, 8, 0, 8, "light_gray_concrete")
    piece.box(2, 0, 3, 6, 0, 5, "cyan_terracotta")
    piece.box(2, 0, 7, 6, 0, 8, "stripped_spruce_wood", axis="x")

    # A two-block-high privacy screen leaves an aisle on either end of the workstation.
    piece.box(3, 1, 3, 5, 1, 3, "stripped_dark_oak_wood", axis="x")
    piece.box(3, 2, 3, 5, 2, 3, "cyan_terracotta")
    piece.box(3, 1, 4, 5, 1, 4, "dark_oak_planks")
    piece.block(4, 2, 4, "black_stained_glass_pane", east="true")
    piece.block(5, 2, 4, "black_stained_glass_pane", west="true")
    piece.block(4, 1, 5, "spruce_stairs", facing="south")

    # Filing cabinets form a second two-block-high barrier.
    piece.box(8, 1, 3, 8, 2, 5, GRAY)
    piece.block(8, 1, 4, "barrel", facing="west")
    piece.block(8, 2, 4, "barrel", facing="west")
    piece.box(8, 3, 3, 8, 3, 5, "smooth_stone_slab", type="bottom")

    piece.box(0, 1, 4, 0, 1, 6, "stripped_dark_oak_wood", axis="z")
    piece.block(0, 2, 5, "potted_fern")
    piece.block(0, 2, 6, "lectern", facing=EAST)

    # The south desk sits below the glazing, leaving the window face clear.
    piece.block(2, 1, 8, "dark_oak_planks")
    piece.box(3, 1, 8, 5, 1, 8, "dark_oak_slab", type="top")
    piece.block(6, 1, 8, "dark_oak_planks")
    piece.block(4, 1, 7, "spruce_stairs", facing=NORTH)

    # Low corner pendants reach the floor behind the furniture. The high center light fills the upper walls.
    for x, y, z in ((1, 4, 1), (7, 4, 1), (1, 4, 7), (7, 4, 7), (4, 7, 4)):
        piece.block(x, CEILING_Y, z, GRAY)
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "sea_lantern")

    return {"archive": ((8, 1, 6),), "general": ((0, 1, 2),)}

"""Conference Room I, with a window-side table and a short-wall presentation area."""

from frostfield_lab_materials import BLACK, CEILING, CEILING_Y, CLEAR, GRAY, QUARTZ
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((9, CEILING_Y - 1, 7, NORTH),)


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, CEILING)
    piece.box(3, 0, 3, 15, 0, 6, "cyan_terracotta")

    # The two seating rows leave a two-block aisle along the south windows.
    piece.box(4, 1, 4, 14, 1, 5, "dark_oak_slab", type="top")
    for x in (4, 9, 14):
        piece.box(x, 1, 4, x, 1, 5, "stripped_dark_oak_wood", axis="y")
    for x in (5, 7, 9, 11, 13):
        piece.block(x, 1, 3, "spruce_stairs", facing=NORTH)
        piece.block(x, 1, 6, "spruce_stairs", facing=SOUTH)

    # The recessed display and lectern face both seating rows from the east end.
    piece.box(17, 1, 2, 18, 1, 6, QUARTZ)
    piece.box(16, 1, 3, 16, 1, 5, "smooth_quartz_stairs", facing=EAST)
    piece.box(18, 2, 2, 18, 6, 6, "stripped_spruce_wood", axis="y")
    piece.box(18, 3, 3, 18, 5, 5, BLACK)
    piece.box(18, 3, 3, 18, 3, 5, "gray_concrete")
    piece.block(17, 2, 4, "lectern", facing=WEST)

    # A freestanding divider and a storage cabinet break up the entry-side sightlines.
    piece.box(2, 1, 2, 5, 1, 2, "spruce_planks")
    piece.box(2, 2, 2, 5, 2, 2, "cyan_terracotta")
    piece.box(13, 1, 0, 15, 2, 0, GRAY)
    for x in (13, 15):
        piece.block(x, 2, 0, "chiseled_bookshelf", facing=SOUTH)

    # Low pendants reach the floor on both sides of the table. High lights fill the upper walls.
    for x in (2, 7, 12, 17):
        for y, z in ((4, 2), (4, 6), (8, 4)):
            piece.block(x, CEILING_Y, z, GRAY)
            piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
            piece.block(x, y, z, "sea_lantern")

    return ((1, 1, 2), (17, 1, 1))

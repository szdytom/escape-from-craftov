"""Interior 1×1 library with tall shelves."""

from frostfield_lab_materials import CEILING_Y, CLEAR, WHITE, WHITE_SLAB
from frostfield_sentries import WEST

from ._lighting import library_chandelier

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((6, CEILING_Y - 1, 2, WEST),)


def build(piece):
    # The centered entrance is north. The shared shell supplies the walls and ceiling.
    shelf_start = 2
    piece.box(0, 0, 0, 8, 0, 8, WHITE)
    piece.box(2, 0, 2, 6, 0, 6, "oak_planks")
    piece.box(3, 0, 3, 5, 0, 6, "green_wool")

    for x in (0, 4, 8):
        piece.box(x, 1, 8, x, 7, 8, WHITE if x != 4 else "spruce_planks")
    for start in (1, 5):
        piece.box(start, 1, 8, start + 2, 1, 8, "stripped_spruce_wood", axis="x")
        piece.box(start, shelf_start, 8, start + 2, 7, 8, "bookshelf")
        piece.block(start + 1, shelf_start, 8, "chiseled_bookshelf", facing="north")
        piece.block(start + 1, 6, 8, "chiseled_bookshelf", facing="north")
    piece.box(0, 8, 8, 8, 8, 8, WHITE_SLAB, type="bottom")
    piece.box(4, 1, 7, 4, 7, 7, "ladder", facing="north")

    piece.box(8, 1, 2, 8, 1, 7, "spruce_planks")
    piece.box(8, shelf_start, 3, 8, 4, 6, "bookshelf")
    piece.box(8, shelf_start, 3, 8, shelf_start, 4, "chiseled_bookshelf", facing="west")
    piece.box(8, 5, 3, 8, 5, 6, WHITE_SLAB, type="bottom")
    for z in (2, 7):
        piece.block(8, 2, z, WHITE)
    piece.block(8, 3, 2, "potted_azalea_bush")
    piece.block(8, 3, 7, "lantern")

    for x, end in ((3, "west"), (5, "east")):
        piece.block(x, 1, 4, "spruce_stairs", facing=end, half="top")
        piece.block(x, 1, 5, "dark_oak_stairs", facing="south")
    piece.block(4, 1, 4, "spruce_slab", type="top")
    piece.block(4, 2, 4, "lantern")
    piece.block(1, 1, 6, "lectern", facing="north")
    library_chandelier(piece)

    return {"food": ((0, 1, 3),), "archive": ((8, 1, 1),)}

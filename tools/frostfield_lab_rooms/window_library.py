"""Window-side 1×1 library with a reading desk."""

from frostfield_lab_materials import CEILING_Y, CLEAR, WHITE, WHITE_SLAB
from frostfield_sentries import SOUTH

from ._lighting import library_chandelier

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 2, SOUTH),)


def build(piece):
    # The north door opens onto an aisle between shelves, with the existing window to the south.
    piece.box(0, 0, 0, 8, 0, 8, WHITE)
    piece.box(1, 0, 6, 7, 0, 8, "oak_planks")
    piece.box(3, 0, 6, 5, 0, 7, "cyan_wool")

    for x, face in ((0, "east"), (8, "west")):
        piece.box(x, 1, 2, x, 5, 2, WHITE)
        piece.box(x, 1, 6, x, 5, 6, WHITE)
        piece.box(x, 1, 3, x, 1, 5, "stripped_oak_wood", axis="z")
        piece.box(x, 2, 3, x, 5, 5, "bookshelf")
        piece.block(x, 2, 4, "chiseled_bookshelf", facing=face)
        piece.box(x, 6, 2, x, 6, 6, WHITE_SLAB, type="bottom")

    for x, end in ((2, "west"), (6, "east")):
        piece.block(x, 1, 8, "oak_stairs", facing=end, half="top")
    piece.box(3, 1, 8, 5, 1, 8, "oak_slab", type="top")
    for x in (3, 5):
        piece.block(x, 1, 7, "spruce_stairs", facing="north")
    piece.block(2, 2, 8, "potted_fern")
    piece.block(6, 2, 8, "lantern")
    library_chandelier(piece)

    return {"food": ((0, 1, 1),), "archive": ((8, 1, 1),)}

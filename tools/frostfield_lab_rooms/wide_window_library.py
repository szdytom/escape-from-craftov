"""Library III, a two-bay window-side reading room."""

from frostfield_lab_materials import CEILING, CEILING_Y, CLEAR, WHITE, WHITE_SLAB
from frostfield_sentries import NORTH

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((9, CEILING_Y - 1, 6, NORTH),)


def build(piece):
    # The north door and the gap between the window desks share a three-block aisle.
    piece.box(0, 0, 0, 18, 0, 8, WHITE)
    piece.box(2, 0, 2, 16, 0, 8, "oak_planks")
    piece.box(8, 0, 0, 10, 0, 7, "cyan_wool")
    for left in (2, 11):
        piece.box(left, 0, 6, left + 5, 0, 7, "cyan_wool")

    for x, aisle_x, face in ((0, 1, "east"), (18, 17, "west")):
        piece.box(x, 1, 2, x, 6, 2, WHITE)
        piece.box(x, 1, 7, x, 6, 7, WHITE)
        piece.box(x, 1, 3, x, 1, 6, "stripped_spruce_wood", axis="z")
        piece.box(x, 2, 3, x, 6, 6, "bookshelf")
        piece.box(x, 1, 4, x, 6, 4, "stripped_spruce_wood", axis="y")
        piece.box(aisle_x, 1, 4, aisle_x, 6, 4, "ladder", facing=face)
        piece.block(x, 2, 6, "chiseled_bookshelf", facing=face)
        piece.box(x, 7, 2, x, 7, 7, WHITE_SLAB, type="bottom")

    # Short freestanding stacks leave two clear routes around each set of shelves.
    for left, outer, lamp in ((4, 4, 5), (12, 14, 13)):
        piece.box(left, 1, 3, left + 2, 1, 3, "spruce_planks")
        piece.box(left, 2, 3, left + 2, 3, 3, "bookshelf")
        piece.block(outer, 2, 3, "chiseled_bookshelf", facing="north")
        piece.box(left, 4, 3, left + 2, 4, 3, "spruce_slab", type="bottom")
        piece.block(lamp, CEILING_Y, 5, CEILING)
        piece.box(lamp, 7, 5, lamp, CEILING_Y - 1, 5, "chain", axis="y")
        piece.block(lamp, 6, 5, "lantern", hanging="true")

    # The shell supplies the south windows. Keep the furniture below the sightline.
    for left in (2, 11):
        right = left + 5
        piece.block(left, 1, 8, "stripped_oak_wood", axis="y")
        piece.box(left + 1, 1, 8, right - 1, 1, 8, "oak_slab", type="top")
        piece.block(right, 1, 8, "stripped_oak_wood", axis="y")
        for x in (left + 1, right - 1):
            piece.block(x, 1, 7, "spruce_stairs", facing="north")
    piece.block(2, 2, 8, "potted_fern")
    piece.block(7, 2, 8, "lantern")
    piece.block(11, 2, 8, "lantern")
    piece.block(16, 2, 8, "potted_azalea_bush")

    return {"archive": ((1, 1, 1), (17, 1, 7)), "food": ((17, 1, 1),)}

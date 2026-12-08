"""Window-side 1×1 bamboo cultivation room."""

from frostfield_lab_materials import CEILING_Y, CLEAR, GRAY, WHITE
from frostfield_sentries import NORTH

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 7, NORTH),)


def build(piece):
    piece.box(0, 0, 0, 8, 0, 8, WHITE)
    piece.box(3, 0, 0, 5, 0, 8, "smooth_stone")

    # The sample cabinet breaks the sightline from the door. Both ends have a three-wide bypass.
    piece.box(3, 1, 2, 5, 1, 2, GRAY)
    piece.block(4, 2, 2, "green_terracotta")
    for x in (3, 5):
        piece.block(x, 2, 2, "barrel", facing="south")
    piece.box(3, 3, 2, 5, 3, 2, "smooth_quartz_slab", type="bottom")

    # Two raised planters frame the view through the existing window.
    for left, stalks in ((1, ((0, 5, 3), (1, 6, 5), (0, 7, 4))),
                         (6, ((1, 5, 4), (0, 6, 5), (1, 7, 3)))):
        piece.box(left, 1, 5, left + 1, 1, 7, "rooted_dirt")
        for z in (4, 8):
            piece.box(left, 1, z, left + 1, 1, z, "smooth_quartz_slab", type="bottom")
        for offset, z, height in stalks:
            foliage = ("none",) * (height - 3) + ("large", "large", "small")
            for index, leaves in enumerate(foliage):
                piece.block(left + offset, index + 2, z, "bamboo", age="1", leaves=leaves,
                            stage="1" if index == height - 1 else "0")

    # Drop the fixtures below the high ceiling to reach both the floor and the upper walls.
    for x, y, z in ((1, 5, 1), (7, 5, 1), (4, 6, 2), (1, 5, 6), (4, 5, 6), (7, 5, 6)):
        piece.block(x, y, z, "lantern", hanging="true")
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")

    return {"general": ((0, 1, 1),), "material": ((8, 1, 1),)}

"""Interior basalt delta with clustered columns and a sealed lava fissure."""

from frostfield_lab_materials import GRAY
from frostfield_sentries import EAST, WEST
from ._ecology import EXHIBIT_SIZE, hang_lanterns


SIZE = EXHIBIT_SIZE
SENTRY_MOUNTS = ((2, 9, 6, EAST), (16, 9, 4, WEST))


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, "blackstone")
    piece.box(8, 0, 0, 10, 0, 1, GRAY)
    for x0, z0, x1, z1 in ((0, 2, 3, 4), (2, 5, 5, 6), (6, 2, 8, 3), (9, 5, 10, 6),
                           (12, 1, 15, 2), (13, 6, 17, 7)):
        piece.box(x0, 0, z0, x1, 0, z1, "smooth_basalt")

    # The two column clusters and a stepped blackstone shelf give solid cover beside the dry route.
    for x, z, height in ((2, 3, 3), (3, 3, 6), (3, 4, 7), (4, 4, 5), (4, 5, 3), (5, 4, 2),
                         (12, 3, 2), (13, 3, 5), (13, 4, 6), (14, 3, 7), (14, 4, 4), (15, 3, 3)):
        piece.box(x, 1, z, x, height, z, "basalt", axis="y")
    piece.box(8, 1, 4, 9, 2, 4, "blackstone")
    piece.block(8, 3, 4, "smooth_basalt")
    for x, z, facing in ((2, 4, "east"), (4, 6, "north"), (5, 3, "west"),
                         (7, 4, "east"), (12, 4, "east"), (14, 2, "south")):
        piece.block(x, 1, z, "blackstone_stairs", facing=facing)

    # Full blocks enclose the source lava on all six faces. The black rim reads as a sampling tray.
    lava = {(12, 6), (13, 6), (14, 6), (14, 5), (15, 5), (16, 5), (16, 4), (17, 4)}
    rim = {(x + dx, z + dz) for x, z in lava for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))} - lava
    for x, z in sorted(rim):
        if (x, 1, z) not in piece.blocks:
            piece.block(x, 1, z, "polished_blackstone")
    for x, z in sorted(lava):
        piece.block(x, 1, z, "lava", level="0")
        piece.block(x, 2, z, "glass")

    hang_lanterns(piece, ((0, 5, 6), (2, 5, 1), (5, 5, 5), (5, 5, 8), (6, 5, 2),
                          (9, 6, 7), (11, 5, 0), (11, 5, 3), (15, 6, 7), (17, 6, 2)))
    return ((2, 1, 7), (8, 1, 6), (16, 1, 7))

"""Window-side excavation of a sandstone gateway and its buried mosaic."""

from frostfield_lab_materials import GRAY
from frostfield_sentries import EAST, WEST
from ._ecology import EXHIBIT_SIZE, hang_lanterns


SIZE = EXHIBIT_SIZE
SENTRY_MOUNTS = ((2, 9, 4, EAST), (16, 9, 4, WEST))


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, "cut_sandstone")
    piece.box(8, 0, 0, 10, 0, 1, GRAY)
    piece.box(0, 0, 8, 18, 0, 8, GRAY)
    for x0, z0, x1, z1 in ((0, 1, 2, 5), (0, 6, 3, 7), (4, 4, 5, 6), (7, 1, 7, 2),
                           (10, 5, 12, 7), (12, 1, 15, 3), (16, 2, 18, 7)):
        piece.box(x0, 0, z0, x1, 0, z1, "smooth_sandstone")

    # The western gate has a three-wide passage and sandstone piers that break the entrance sightline.
    for x in (2, 6):
        piece.box(x, 1, 3, x, 4, 4, "cut_sandstone")
        piece.box(x, 1, 3, x, 1, 4, "smooth_sandstone")
        piece.box(x, 3, 3, x, 3, 4, "chiseled_sandstone")
    piece.box(2, 5, 4, 6, 5, 4, "cut_sandstone")
    piece.box(2, 6, 4, 6, 6, 4, "smooth_sandstone_slab", type="bottom")
    piece.block(3, 4, 4, "sandstone_stairs", facing="west", half="top")
    piece.block(5, 4, 4, "sandstone_stairs", facing="east", half="top")
    piece.block(4, 5, 4, "chiseled_sandstone")

    # A broken wall and low dune frame the second excavation, with the mosaic flush to the path.
    piece.box(13, 1, 4, 16, 2, 4, "cut_sandstone")
    piece.box(14, 3, 4, 16, 3, 4, "smooth_sandstone")
    piece.box(15, 4, 4, 16, 4, 4, "chiseled_sandstone")
    piece.block(16, 5, 4, "cut_sandstone")
    piece.block(13, 2, 5, "sandstone_stairs", facing="north")
    piece.block(13, 1, 5, "sandstone")
    piece.block(16, 1, 5, "sand")
    piece.block(17, 1, 3, "smooth_sandstone_slab", type="bottom")
    piece.block(1, 1, 5, "sandstone_slab", type="bottom")
    for x in (3, 17):
        piece.block(x, 1, 6, "sand")
        piece.block(x, 2, 6, "dead_bush")
    for x, z in ((9, 3), (8, 4), (10, 4), (9, 5), (3, 4), (5, 4), (14, 6)):
        piece.block(x, 0, z, "orange_terracotta")
    for x, z in ((9, 4), (4, 4), (15, 6)):
        piece.block(x, 0, z, "blue_terracotta")
    for x, z in ((8, 3), (10, 3), (8, 5), (10, 5), (3, 5), (5, 5), (15, 7)):
        piece.block(x, 0, z, "smooth_sandstone")

    hang_lanterns(piece, ((0, 5, 6), (2, 5, 1), (3, 4, 7), (5, 6, 2), (6, 5, 8), (9, 4, 5),
                          (10, 4, 0), (11, 5, 8), (14, 6, 3), (15, 5, 7), (17, 5, 1), (18, 5, 6)))
    return ((2, 1, 7), (8, 1, 6), (14, 1, 7))

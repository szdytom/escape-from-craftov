"""Window-side snowfield with packed ice pinnacles and blue ice cores."""

from frostfield_lab_materials import GRAY
from frostfield_sentries import EAST, WEST
from ._ecology import EXHIBIT_SIZE, hang_lanterns


SIZE = EXHIBIT_SIZE
SENTRY_MOUNTS = ((2, 9, 4, EAST), (16, 9, 4, WEST))


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, "snow_block")
    piece.box(7, 0, 0, 11, 0, 1, GRAY)
    piece.box(0, 0, 8, 18, 0, 8, GRAY)
    for x0, z0, x1, z1 in ((1, 1, 3, 2), (2, 2, 6, 5), (9, 3, 10, 5),
                           (12, 3, 16, 6), (15, 5, 17, 6)):
        piece.box(x0, 0, z0, x1, 0, z1, "packed_ice")

    # Each cluster has a solid core and a few offset blades that taper at different heights.
    for x, z, height, block in (
        (3, 3, 3, "packed_ice"), (4, 2, 4, "blue_ice"), (4, 3, 7, "packed_ice"),
        (4, 4, 4, "packed_ice"), (5, 3, 5, "blue_ice"), (5, 4, 2, "blue_ice"),
        (5, 5, 1, "packed_ice"), (8, 4, 2, "blue_ice"), (9, 4, 3, "packed_ice"),
        (9, 5, 2, "blue_ice"), (13, 5, 3, "packed_ice"), (14, 4, 6, "blue_ice"),
        (14, 5, 7, "packed_ice"), (14, 6, 2, "packed_ice"), (15, 5, 4, "blue_ice"),
        (15, 6, 1, "packed_ice"), (16, 5, 2, "packed_ice"),
    ):
        piece.box(x, 1, z, x, height, z, block)
    for x, y, z, layers in ((1, 1, 2, 2), (2, 1, 5, 3), (6, 1, 2, 2), (6, 1, 5, 2),
                            (10, 1, 5, 2), (12, 1, 4, 3),
                            (14, 3, 6, 1), (15, 2, 6, 3), (17, 1, 3, 2), (17, 1, 6, 3)):
        piece.block(x, y, z, "snow", layers=str(layers))

    hang_lanterns(piece, ((1, 5, 2), (1, 5, 6), (3, 5, 1), (5, 4, 8), (6, 5, 4), (9, 5, 0),
                          (10, 5, 7), (13, 5, 3), (15, 5, 7), (16, 5, 1), (18, 5, 6)))
    return ((2, 1, 7), (8, 1, 6), (14, 1, 7))

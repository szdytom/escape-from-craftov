"""Interior dripstone cavern with tall calcified ridges and hanging stalactites."""

from frostfield_lab_materials import GRAY
from frostfield_sentries import EAST, WEST
from ._ecology import EXHIBIT_SIZE, hang_lanterns


SIZE = EXHIBIT_SIZE
SENTRY_MOUNTS = ((2, 9, 6, EAST), (16, 9, 2, WEST))


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, "tuff")
    piece.box(8, 0, 0, 10, 0, 2, GRAY)
    for x0, z0, x1, z1 in ((0, 2, 4, 5), (3, 3, 6, 6), (8, 4, 10, 5),
                           (12, 2, 14, 3), (13, 3, 18, 6)):
        piece.box(x0, 0, z0, x1, 0, z1, "dripstone_block")

    # Two ridges and a lower central boulder screen the gallery. The middle aisle forks around it.
    for x, z, height, block in (
        (2, 3, 2, "stone"), (3, 3, 3, "dripstone_block"), (3, 4, 6, "dripstone_block"),
        (4, 4, 7, "dripstone_block"), (4, 5, 3, "calcite"), (5, 4, 4, "stone"),
        (5, 5, 2, "dripstone_block"), (8, 4, 2, "dripstone_block"), (9, 4, 3, "stone"),
        (9, 5, 2, "calcite"), (13, 4, 2, "stone"), (14, 4, 5, "dripstone_block"),
        (14, 5, 3, "calcite"), (15, 4, 4, "dripstone_block"), (15, 5, 2, "stone"),
        (16, 5, 2, "dripstone_block"), (17, 5, 1, "dripstone_block"),
    ):
        piece.box(x, 1, z, x, height, z, block)

    for x0, z0, x1, z1 in ((2, 3, 5, 5), (8, 3, 9, 4), (13, 3, 16, 5)):
        piece.box(x0, 9, z0, x1, 9, z1, "tuff")
    for x, z, length in ((2, 3, 4), (3, 4, 2), (4, 4, 1), (5, 3, 3),
                         (8, 3, 3), (9, 4, 4), (13, 3, 2), (14, 5, 3), (15, 4, 4), (16, 5, 2)):
        piece.block(x, 9, z, "dripstone_block")
        pointed_dripstone(piece, x, 8, z, "down", length)
    for x, y, z, length in ((3, 4, 3, 1), (5, 3, 5, 2), (6, 1, 5, 2), (8, 3, 4, 1),
                            (13, 1, 2, 2), (14, 6, 4, 2), (17, 2, 5, 3), (17, 1, 6, 2)):
        piece.block(x, y - 1, z, "dripstone_block")
        pointed_dripstone(piece, x, y, z, "up", length)

    hang_lanterns(piece, ((0, 5, 2), (2, 5, 7), (4, 6, 0), (6, 4, 2), (7, 5, 7),
                          (10, 6, 3), (12, 5, 7), (13, 4, 0), (17, 5, 2), (17, 5, 7)))
    return ((3, 1, 7), (9, 1, 6), (14, 1, 7))


def pointed_dripstone(piece, x, y, z, direction, length):
    step = 1 if direction == "up" else -1
    thicknesses = ("base", "middle", "frustum", "tip")[-length:]
    for i, thickness in enumerate(thicknesses):
        piece.block(x, y + i * step, z, "pointed_dripstone", vertical_direction=direction,
                    thickness=thickness, waterlogged="false")

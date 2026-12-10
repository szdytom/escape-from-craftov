"""A two-door merchant workshop with a counter against the west wall."""

from ._woodwork import opening, pendant, shell

SIZE = (9, 7, 7)


def build(piece):
    shell(piece)
    opening(piece, 3, 6, "x")
    opening(piece, 8, 2, "z")

    # The trader stands at (1, 1, 2), behind the service counter.
    piece.block(2, 1, 1, "stripped_spruce_wood", axis="y")
    piece.block(2, 1, 2, "cartography_table")
    piece.block(2, 1, 3, "stripped_spruce_wood", axis="y")
    piece.block(2, 2, 1, "potted_azalea_bush")
    piece.sign(1, 3, 2, "mer ven", "rai tera", facing="east", font="minecraft:alt",
               previous_title="shop.craftov.title")
    piece.box(1, 3, 3, 1, 3, 4, "spruce_slab", type="top", waterlogged="false")
    piece.block(1, 4, 4, "flower_pot")

    piece.box(3, 1, 1, 7, 1, 1, "spruce_stairs", facing="north", half="bottom", shape="straight", waterlogged="false")
    piece.box(4, 1, 3, 6, 1, 4, "brown_carpet")
    piece.box(4, 1, 3, 6, 1, 3, "light_gray_carpet")
    for x in (2, 6):
        pendant(piece, x, 3, 3)

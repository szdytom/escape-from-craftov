"""The compact warehouse with a masonry cooking station on its south wall."""

from ._woodwork import opening, pendant, shell

SIZE = (9, 7, 9)


def build(piece):
    shell(piece)
    opening(piece, 3, 0, "x")
    opening(piece, 8, 3, "z")

    # Refined Storage rotates these blocks clockwise even at template rotation NONE.
    piece.box(1, 1, 1, 1, 2, 2, "refinedstorage:disk_drive", direction="north")
    piece.block(1, 1, 3, "refinedstorage:grid", direction="north", active="true")
    piece.block(1, 1, 4, "crafting_table")
    piece.block(1, 1, 5, "anvil", facing="north")
    piece.box(1, 3, 1, 1, 3, 5, "spruce_slab", type="top", waterlogged="false")
    piece.block(1, 4, 4, "potted_fern")

    piece.box(3, 0, 6, 7, 0, 7, "stone_bricks")
    piece.box(3, 1, 8, 7, 5, 8, "stone_bricks")
    piece.box(3, 1, 7, 7, 1, 7, "stone_bricks")
    piece.block(5, 1, 7, "smoker", facing="north", lit="false")
    for x in (4, 6):
        piece.block(x, 2, 7, "campfire", facing="north", lit="true", signal_fire="false", waterlogged="false")
    piece.box(3, 4, 7, 7, 4, 7, "stone_brick_stairs", facing="south", half="top", shape="straight", waterlogged="false")

    for x, z in ((2, 2), (6, 2), (4, 5)):
        pendant(piece, x, 4, z)

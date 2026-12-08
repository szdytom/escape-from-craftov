"""Fixtures shared by the two libraries."""

from frostfield_lab_materials import CEILING, CEILING_Y


def library_chandelier(piece):
    piece.block(4, CEILING_Y, 4, CEILING)
    piece.box(4, 8, 4, 4, 9, 4, "dark_oak_fence")
    for x in range(2, 7):
        piece.block(x, 7, 4, "dark_oak_fence", east=str(x < 6).lower(), west=str(x > 2).lower())
    for x in (2, 4, 6):
        piece.block(x, 6, 4, "lantern", hanging="true")

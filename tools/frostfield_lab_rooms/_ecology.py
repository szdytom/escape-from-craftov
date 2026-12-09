"""Ceiling-mounted exhibit lights for the 1×2 ecology chambers."""

from frostfield_lab_materials import CEILING_Y, CLEAR


EXHIBIT_SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)


def hang_lanterns(piece, positions):
    for x, y, z in positions:
        for support_y in range(y + 1, CEILING_Y):
            piece.block(x, support_y, z, "chain", axis="y")
        piece.block(x, y, z, "lantern", hanging="true")

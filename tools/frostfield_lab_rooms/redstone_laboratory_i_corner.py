"""Offset-entry version of the slime and honey laboratory for either east corner."""

from frostfield_lab_materials import CEILING_Y
from frostfield_sentries import SOUTH, WEST
from .redstone_laboratory_i import HONEY_TRIM, SIZE, SLIME_TRIM, build as build_laboratory

SENTRY_MOUNTS = ((8, CEILING_Y - 1, 3, SOUTH), (12, CEILING_Y - 1, 6, WEST))


def build(piece):
    candidates = build_laboratory(piece)

    # Mark both possible approaches so the same layout fits the mirrored corner slots.
    for x, inner, trim in ((6, 8, SLIME_TRIM), (12, 10, HONEY_TRIM)):
        piece.box(x, 0, 0, x, 0, 2, trim)
        piece.box(min(x, inner), 0, 2, max(x, inner), 0, 2, trim)
    return candidates

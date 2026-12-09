"""Aboveground version of Warehouse III for the offset-entry east corners."""

from frostfield_lab_materials import YELLOW
from .warehouse_iii import SIZE, SENTRY_MOUNTS, build as build_warehouse


def build(piece):
    build_warehouse(piece, corner=True)
    for x in (6, 12):
        piece.box(x, 0, 0, x, 0, 2, YELLOW)
    return ((0, 1, 7), (4, 1, 8), (14, 1, 8), (18, 1, 7))

"""Loaded racks and suspended aisle lighting for the 2×2 warehouses."""

from frostfield_lab_materials import CEILING_Y
from frostfield_sentries import EAST, WEST

from .warehouse_i import loot_barrel


def loaded_rack(piece, slots, facing, frame, beam, cap):
    """Place a continuous two-block-high load between the taller end posts."""
    for x, z in (slots[0], slots[-1]):
        piece.box(x, 1, z, x, 2, z, frame)
        piece.block(x, 3, z, cap)
    for x, z in slots[1:-1]:
        loot_barrel(piece, x, 1, z, facing, "research_material")
        loot_barrel(piece, x, 2, z, facing, "research_general")
        piece.block(x, 3, z, beam, type="bottom")


def hanging_aisle_lights(piece, fixtures):
    for x, y, z in fixtures:
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "sea_lantern")


def wall_panel(piece, x, bottom, z, facing, rows, finishes):
    """Lay out a thin panel against the building partition."""
    side_wall = facing in (EAST, WEST)
    for y, row in enumerate(reversed(rows), bottom):
        for offset, symbol in enumerate(row):
            at_x, at_z = (x, z + offset) if side_wall else (x + offset, z)
            piece.block(at_x, y, at_z, finishes[symbol], facing=facing, open="true")

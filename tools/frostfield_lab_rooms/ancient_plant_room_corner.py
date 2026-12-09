"""Offset-entry cultivation room with clear windows on both exterior walls."""

from frostfield_lab_materials import GRAY
from frostfield_sentries import SOUTH
from .ancient_plant_room import SIZE, SENTRY_MOUNTS, build as build_cultivation

PAINTINGS = (
    {"pos": (1, 4, 0), "facing": SOUTH, "variant": "minecraft:plant"},
    {"pos": (3, 4, 0), "facing": SOUTH, "variant": "minecraft:sunflowers"},
    {"pos": (15, 4, 0), "facing": SOUTH, "variant": "minecraft:fern"},
    {"pos": (17, 4, 0), "facing": SOUTH, "variant": "minecraft:plant"},
)


def build(piece):
    candidates = build_cultivation(piece, corner=True)
    for x, inner in ((6, 8), (12, 10)):
        piece.box(x, 0, 0, x, 0, 1, GRAY)
        piece.box(min(x, inner), 0, 1, max(x, inner), 0, 1, GRAY)
    return candidates

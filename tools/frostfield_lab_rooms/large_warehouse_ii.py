"""Windowless 2×2 sorting warehouse with staggered transverse aisles."""

from frostfield_lab_materials import CEILING_Y, CLEAR, GRAY
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

from ._warehouse_racks import hanging_aisle_lights, loaded_rack, wall_panel

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((5, CEILING_Y - 1, 6, EAST), (14, CEILING_Y - 1, 13, WEST))

# Lower fixtures follow the staggered aisles; the higher ones light the wall tops.
FIXTURES = (
    (4, 5, 0), (10, 5, 0), (17, 6, 1),
    (0, 5, 3), (15, 4, 3), (7, 4, 5),
    (1, 4, 8), (18, 5, 8), (5, 4, 9), (12, 4, 9),
    (7, 4, 13), (17, 4, 13), (0, 6, 14),
    (2, 4, 17), (7, 6, 17), (12, 4, 17), (17, 6, 17),
)
WALL_FINISHES = {
    "B": "dark_oak_trapdoor",
    "C": "waxed_copper_trapdoor",
    "E": "waxed_exposed_copper_trapdoor",
}


def build(piece):
    piece.box(0, 0, 0, 18, 0, 18, "light_gray_concrete")
    piece.box(7, 0, 0, 11, 0, 2, GRAY)
    for z in (2, 6, 10, 17):
        piece.box(2, 0, z, 16, 0, z, GRAY)
    for x in (1, 17):
        for z in range(2, 18, 2):
            piece.block(x, 0, z, "orange_concrete")

    # Cross aisles alternate around the end posts of the longer rack in each row.
    for z, gate, facing in ((4, 7, NORTH), (8, 10, SOUTH), (12, 7, NORTH), (15, 10, SOUTH)):
        piece.box(gate, 0, z - 1, gate + 1, 0, z + 1, "yellow_concrete")
        for left, right in ((2, gate - 1), (gate + 2, 16)):
            piece.box(left, 0, z, right, 0, z, "brown_terracotta")
            loaded_rack(piece, [(x, z) for x in range(left, right + 1)], facing,
                        "polished_deepslate", "dark_oak_slab", "orange_terracotta")

    dress_walls(piece)
    hanging_aisle_lights(piece, FIXTURES)
    candidates = (
        *((x, 1, z) for z in (0, 18) for x in (1, 4, 6, 12, 14, 17)),
        *((x, 1, z) for x in (0, 18) for z in (2, 6, 10, 16)),
    )
    for x, _, z in candidates:
        piece.block(x, 0, z, "orange_terracotta")
    return candidates


def dress_walls(piece):
    # Orange chevrons identify the sorting rows and the far partition carries the bay number.
    chevron = ("CBBBC", "BCBCB", "BBCBB", "EEEEE")
    for x, facing, starts in ((0, EAST, (4, 9)), (18, WEST, (3, 9))):
        for z in starts:
            wall_panel(piece, x, 4, z, facing, chevron, WALL_FINISHES)
    for x in (1, 15):
        wall_panel(piece, x, 4, 0, SOUTH, ("EEC", "BBB", "CEE"), WALL_FINISHES)
    for x in (1, 13):
        wall_panel(piece, x, 4, 18, NORTH, chevron, WALL_FINISHES)

    wall_panel(piece, 6, 3, 18, NORTH, (
        "EEEEEEE",
        "EBCBCBE",
        "EBCBCBE",
        "EBCBCBE",
        "EBCBCBE",
        "EEEEEEE",
    ), WALL_FINISHES)

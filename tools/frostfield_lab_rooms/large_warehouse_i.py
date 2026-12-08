"""Windowless 2×2 bulk warehouse with a straight central aisle."""

from frostfield_lab_materials import CEILING_Y, CLEAR, GRAY, YELLOW
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

from ._warehouse_racks import hanging_aisle_lights, loaded_rack, wall_panel

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((9, CEILING_Y - 1, 4, SOUTH), (9, CEILING_Y - 1, 14, NORTH))

# Short and long suspensions light the upper walls and the floor beside the racks.
FIXTURES = (
    (4, 6, 0), (14, 6, 0),
    (1, 4, 2), (9, 4, 2), (17, 4, 2),
    (1, 6, 7), (5, 4, 7), (13, 4, 7), (17, 6, 7),
    (1, 4, 12), (9, 4, 12), (17, 4, 12),
    (1, 6, 17), (5, 4, 17), (9, 5, 17), (13, 4, 17), (17, 6, 17),
)
WALL_FINISHES = {
    "W": "waxed_weathered_copper_trapdoor",
    "T": "waxed_oxidized_copper_trapdoor",
    "I": "iron_trapdoor",
}


def build(piece):
    piece.box(0, 0, 0, 18, 0, 18, "light_gray_concrete")
    piece.box(8, 0, 0, 10, 0, 17, GRAY)
    piece.box(1, 0, 9, 17, 0, 10, GRAY)
    for x in (8, 10):
        for z in (0, 1, 2, 6, 7, 12, 13, 16, 17):
            piece.block(x, 0, z, YELLOW)

    # Two banks of longitudinal racks leave a cross aisle between the banks.
    for x, facing in ((3, WEST), (7, EAST), (11, WEST), (15, EAST)):
        for front, rear in ((3, 8), (11, 15)):
            piece.box(x, 0, front, x, 0, rear, "cyan_terracotta")
            loaded_rack(piece, [(x, z) for z in range(front, rear + 1)], facing,
                        "waxed_weathered_cut_copper", "spruce_slab", "yellow_terracotta")

    dress_walls(piece)
    hanging_aisle_lights(piece, FIXTURES)
    candidates = (
        *((x, 1, z) for z in (0, 18) for x in (1, 4, 6, 12, 14, 17)),
        *((x, 1, z) for x in (0, 18) for z in (4, 8, 12, 15)),
    )
    for x, _, z in candidates:
        piece.block(x, 0, z, "cyan_concrete")
    return candidates


def dress_walls(piece):
    # Repeated service panels and a large bay number mark the bulk storage area.
    service_panel = ("WTTTW", "WIIIW", "WTTTW")
    for x, facing in ((0, EAST), (18, WEST)):
        for z in (3, 11):
            wall_panel(piece, x, 4, z, facing, service_panel, WALL_FINISHES)
        wall_panel(piece, x, 5, 8, facing, ("TTT",), WALL_FINISHES)
    for x in (1, 15):
        wall_panel(piece, x, 4, 0, SOUTH, ("TTT", "WIW", "TTT"), WALL_FINISHES)
    for x in (1, 13):
        wall_panel(piece, x, 4, 18, NORTH, service_panel, WALL_FINISHES)

    wall_panel(piece, 6, 3, 18, NORTH, (
        "WWWWWWW",
        "WTIIITW",
        "WTTITTW",
        "WTTITTW",
        "WTIIITW",
        "WWWWWWW",
    ), WALL_FINISHES)

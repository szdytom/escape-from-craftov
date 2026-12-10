"""A 1×2 item logistics lab for four water-stream experiments."""

from frostfield_lab_materials import CEILING, CEILING_Y, CLEAR, GRAY, WHITE, YELLOW
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((1, CEILING_Y - 1, 3, EAST), (17, CEILING_Y - 1, 5, WEST))

STEEL = "polished_deepslate"
TEAL = "waxed_oxidized_cut_copper"
AMBER = "waxed_cut_copper"


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, CEILING)
    piece.box(0, 0, 4, 18, 0, 4, GRAY)
    piece.box(8, 0, 0, 10, 0, 4, WHITE)
    for z in (0, 1, 3, 4):
        piece.block(9, 0, z, YELLOW)

    comparison_lane(piece, 1, "smooth_stone", GRAY, "rai ven", "vek orin")
    comparison_lane(piece, 12, "blue_ice", "light_blue_concrete", "rai tera", "nor vosh")
    relay_lane(piece)
    batching_lane(piece)
    room_lighting(piece)

    return ((0, 1, 8), (18, 1, 8))


def trough(piece, first, last, z, casing):
    # The solid back and end caps provide two-block-high cover. The glass
    # side exposes the flow from the shared observation aisle.
    piece.box(first - 1, 1, z - 1, last + 1, 1, z + 1, STEEL)
    solid_side = z - 1 if z < 4 else z + 1
    glass_side = z + 1 if z < 4 else z - 1
    piece.box(first - 1, 2, solid_side, last + 1, 2, solid_side, casing)
    piece.box(first, 2, glass_side, last, 2, glass_side, "light_blue_stained_glass")
    for x in (first - 1, last + 1):
        piece.box(x, 2, z - 1, x, 2, z + 1, casing)


def current(piece, first, last, z):
    for x in range(first, last + 1):
        piece.block(x, 2, z, "water", level=str(x - first))


def inlet(piece, x, z):
    facing, side = (SOUTH, 1) if z < 4 else (NORTH, -1)
    piece.block(x, 2, z, "dropper", facing=EAST)
    piece.block(x, 3, z, "hopper", facing="down", enabled="true")
    piece.block(x, 2, z + 2 * side, "stone_button", face="wall", facing=facing)


def collector(piece, x, z, facing):
    piece.block(x, 1, z, "hopper", facing=facing, enabled="true")
    dz = -1 if facing == NORTH else 1
    piece.block(x, 1, z + dz, "barrel", facing=facing)


def comparison_lane(piece, first, bed, casing, title, subtitle):
    last = first + 5
    trough(piece, first, last, 1, casing)
    inlet(piece, first - 1, 1)
    piece.box(first, 1, 1, last - 1, 1, 1, bed)
    current(piece, first, first + 3, 1)
    # Stop both currents at the same point so the dry run isolates bed friction.
    piece.block(first + 4, 2, 1, "oak_wall_sign", facing=SOUTH, waterlogged="false")
    collector(piece, last, 1, SOUTH)
    piece.sign(first + 1, 1, 3, title, subtitle, facing=SOUTH, font="minecraft:alt")


def relay_lane(piece):
    trough(piece, 2, 9, 6, TEAL)
    inlet(piece, 1, 6)
    piece.box(2, 1, 6, 8, 1, 6, "packed_ice")
    current(piece, 2, 5, 6)
    current(piece, 7, 9, 6)
    # A dry wall sign blocks the streams from joining while items coast across the ice.
    piece.block(6, 2, 6, "oak_wall_sign", facing=NORTH, waterlogged="false")
    collector(piece, 9, 6, NORTH)
    piece.sign(
        6, 1, 4, "talvek doren kal", "marvek vatora en", facing=NORTH, font="minecraft:alt",
        top="vartel raunek va", bottom="korvak neralt om",
    )


def batching_lane(piece):
    trough(piece, 14, 17, 6, AMBER)
    inlet(piece, 13, 6)
    piece.box(14, 1, 6, 16, 1, 6, "blue_ice")
    current(piece, 14, 15, 6)
    # The waterlogged cluster sits at the inlet, where loose items pause and merge.
    piece.block(14, 2, 6, "sea_pickle", pickles="4", waterlogged="true")
    # The upstream face of the door holds items inside the current even when shut.
    for y, half in ((2, "lower"), (3, "upper")):
        piece.block(16, y, 6, "waxed_copper_door", facing=EAST, half=half)
    piece.block(16, 2, 5, AMBER)
    piece.block(16, 2, 4, "lever", face="wall", facing=NORTH)
    collector(piece, 17, 6, NORTH)
    piece.sign(15, 1, 4, "tor tera", "vel vosh", facing=NORTH, font="minecraft:alt")
    piece.sign(13, 1, 4, "kes ven", facing=NORTH, font="minecraft:alt")


def room_lighting(piece):
    # Low pendants reach the aisles; flush fixtures light the upper walls.
    for z, columns in ((1, (1, 9, 17)), (4, (5, 13)), (7, (1, 8, 10, 17))):
        for x in columns:
            piece.box(x, 5, z, x, CEILING_Y - 1, z, "chain", axis="y")
            piece.block(x, 4, z, "lantern", hanging="true")
    for x in (5, 13):
        piece.block(x, CEILING_Y, 4, "sea_lantern")

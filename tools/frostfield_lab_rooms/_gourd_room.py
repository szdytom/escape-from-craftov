"""Shared plan for the two window-side gourd rooms."""

from functools import partial
from itertools import permutations

from frostfield_lab_materials import BASE, CEILING_Y, CLEAR, COPPER_LIGHT, GRAY, QUARTZ, WHITE_SLAB
from frostfield_sentries import EAST, NORTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((9, CEILING_Y - 1, 7, NORTH),)
WALL_DEVICES = (
    ("observer", "observer"),
    ("tinted_glass", "lodestone"),
    ("cyan_concrete", "target"),
)


def gourd_room_builders(fruit, stripe):
    return tuple(partial(build_gourd_room, fruit=fruit, stripe=stripe, devices=devices)
                 for devices in permutations(WALL_DEVICES, 2))


def build_gourd_room(piece, fruit, stripe, devices):
    piece.box(0, 0, 0, 18, 0, 8, "light_gray_concrete")
    piece.box(8, 0, 0, 10, 0, 8, GRAY)
    piece.box(9, 0, 0, 9, 0, 8, stripe)
    for x in (2, 7, 9, 11, 16):
        piece.block(x, 0, 1, "glowstone")
    for x in (0, 18):
        piece.box(x, 0, 7, x, 0, 8, "glowstone")
    piece.block(9, 0, 7, "glowstone")

    for x in (1, 6, 11, 16):
        piece.box(x, CEILING_Y, 4, x + 1, CEILING_Y, 4, "sea_lantern")
    for x in (3, 9, 15):
        piece.block(x, CEILING_Y, 0, "sea_lantern")
    piece.block(9, CEILING_Y, 8, "sea_lantern")

    for left in (2, 12):
        right = left + 4
        # Storage islands leave clear cross aisles on both sides and behind them.
        piece.box(left + 1, 1, 2, right - 1, 1, 2, GRAY)
        for x in (left + 1, right - 1):
            piece.block(x, 2, 2, "barrel", facing="north")
        piece.block(left + 2, 2, 2, stripe)
        piece.box(left + 1, 3, 2, right - 1, 3, 2, WHITE_SLAB, type="bottom")

        # Fruit occupies the outer rows. Leave an irrigated row for each set of stems.
        piece.box(left, 1, 5, right, 1, 8, "dirt")
        piece.box(left, 1, 6, right, 1, 7, "farmland", moisture="7")
        for x in (left + 1, right - 1):
            piece.block(x, 1, 6, "waxed_copper_grate", waterlogged="true")
        for x in (left, left + 2, right):
            piece.block(x, 2, 5, fruit)
            piece.block(x, 2, 6, f"attached_{fruit}_stem", facing="north")
        for x in (left + 1, right - 1):
            piece.block(x, 2, 7, f"attached_{fruit}_stem", facing="south")
            piece.block(x, 2, 8, fruit)
        for x in (left - 1, right + 1):
            piece.box(x, 1, 5, x, 1, 8, WHITE_SLAB, type="bottom")
        piece.box(left, 1, 4, right, 1, 4, WHITE_SLAB, type="bottom")

        # Two ceiling-hung grow lights keep the beds lit through the night.
        piece.box(left + 1, 4, 6, right - 1, 4, 6, "end_rod", facing="east")
        for x in (left, right):
            piece.block(x, 4, 6, "waxed_cut_copper")
            piece.box(x, 5, 6, x, CEILING_Y - 1, 6, "chain", axis="y")

    piece.block(0, 1, 0, QUARTZ)
    piece.block(1, 1, 0, "water_cauldron", level="3")
    piece.block(17, 1, 0, QUARTZ)
    piece.block(17, 2, 0, "flower_pot")
    piece.block(18, 1, 0, "barrel", facing="south")

    # The short-wall fixtures face the side aisles and share a footprint across palettes.
    for (x, facing, ends), instruments in zip(((0, EAST, (5, 3)), (18, WEST, (3, 5))), devices, strict=True):
        piece.box(x, 3, 3, x, 3, 5, WHITE_SLAB, type="top")
        for z, instrument in zip(ends, instruments, strict=True):
            properties = {"facing": facing} if instrument == "observer" else {}
            piece.block(x, 4, z, instrument, **properties)
        piece.block(x, 4, 4, BASE)
        piece.block(x, 5, 4, COPPER_LIGHT, lit="true")

    return ((1, 1, 1), (17, 1, 1))

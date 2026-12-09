"""Window-side 1×2 cultivation room for torchflowers and pitcher crops."""

from frostfield_lab_materials import BASE, CEILING_Y, CLEAR, GRAY, QUARTZ
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((7, CEILING_Y - 1, 6, NORTH), (11, CEILING_Y - 1, 6, NORTH))
PAINTINGS = (
    {"pos": (0, 4, 2), "facing": EAST, "variant": "minecraft:plant"},
    {"pos": (0, 4, 6), "facing": EAST, "variant": "minecraft:sunflowers"},
    {"pos": (18, 4, 2), "facing": WEST, "variant": "minecraft:plant"},
    {"pos": (18, 4, 6), "facing": WEST, "variant": "minecraft:fern"},
)


def build(piece, *, corner=False):
    piece.box(0, 0, 0, 18, 0, 8, "light_gray_concrete")
    piece.box(8, 0, 0, 10, 0, 7, GRAY)
    piece.box(0, 0, 8, 18, 0, 8, GRAY)

    for left, stripe, copper, cabinet_left, cabinet_right in (
        (2, "orange_terracotta", "waxed_chiseled_copper", 3, 4 if corner else 5),
        (12, "cyan_terracotta", "waxed_weathered_chiseled_copper", 14 if corner else 13, 15),
    ):
        right = left + 4
        # Two solid courses give cover while leaving both ends of each cabinet open.
        piece.box(cabinet_left, 1, 2, cabinet_right, 1, 2, BASE)
        piece.box(cabinet_left, 2, 2, cabinet_right, 2, 2, copper)
        piece.block(left + 2, 2, 2, QUARTZ)

        # The recessed colors identify the beds from the dry service and window aisles.
        for z in (3, 7):
            piece.box(left, 0, z, right, 0, z, stripe)
        for x in (left - 1, right + 1):
            piece.box(x, 0, 4, x, 0, 6, stripe)
        for z in (4, 6):
            piece.box(left, 1, z, right, 1, z, "farmland", moisture="7")
        piece.box(left, 1, 5, right, 1, 5, "waxed_weathered_copper_grate", waterlogged="true")

    for x, z in ((2, 4), (3, 4), (5, 4), (3, 6), (4, 6), (6, 6)):
        piece.block(x, 2, z, "torchflower")
    for x, z, age in ((4, 4, 0), (6, 4, 1), (2, 6, 1), (5, 6, 0)):
        piece.block(x, 2, z, "torchflower_crop", age=str(age))

    for x, z, age in ((12, 4, 3), (13, 4, 4), (14, 4, 1), (15, 4, 4), (16, 4, 2),
                      (12, 6, 4), (13, 6, 1), (14, 6, 4), (15, 6, 2), (16, 6, 3)):
        piece.block(x, 2, z, "pitcher_crop", age=str(age), half="lower")
        if age >= 3:
            piece.block(x, 3, z, "pitcher_crop", age=str(age), half="upper")

    instruments(piece, 15 if corner else 13)

    # Lower the fixtures to reach the floor and the upper walls from the same light source.
    for x, z in (
        (2, 1), (6, 1), (9, 1), (12, 1), (16, 1),
        (2, 4), (9, 5), (16, 4),
        (2, 7), (6, 7), (12, 7), (16, 7),
    ):
        piece.block(x, 5, z, "lantern", hanging="true")
        piece.box(x, 6, z, x, CEILING_Y - 1, z, "chain", axis="y")

    return ((4, 1, 7), (14, 1, 7))


def instruments(piece, repeater_x):
    piece.block(3, 3, 2, "stone_button", face="floor", facing=SOUTH)
    piece.block(4, 3, 2, "comparator", facing=SOUTH)
    piece.block(repeater_x, 3, 2, "repeater", facing=SOUTH)
    piece.block(14, 3, 2, "lever", face="floor", facing=SOUTH)

    # Stagger the equipment along the bed edges so the main aisle and both outer aisles stay open.
    piece.box(7, 1, 3, 7, 1, 4, BASE)
    piece.block(7, 2, 3, "waxed_cut_copper")
    piece.block(7, 2, 4, "observer", facing=WEST)
    piece.block(7, 3, 3, "lightning_rod", facing="up")
    piece.block(7, 3, 4, "orange_stained_glass")

    piece.box(11, 1, 5, 11, 1, 6, BASE)
    piece.block(11, 2, 5, "waxed_weathered_cut_copper")
    piece.block(11, 2, 6, "observer", facing=EAST)
    piece.block(11, 3, 5, "cyan_stained_glass")
    piece.block(11, 3, 6, "lever", face="floor", facing=WEST)

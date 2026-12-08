"""Shared layout for the window-side crop rooms."""

from frostfield_lab_materials import CEILING_Y, CLEAR, COPPER_LIGHT, GRAY, PANE, QUARTZ, WHITE_SLAB
from frostfield_sentries import NORTH

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((9, CEILING_Y - 1, 7, NORTH),)


def build_crop_room(piece, crop, stripe):
    piece.box(0, 0, 0, 18, 0, 8, "light_gray_concrete")
    piece.box(8, 0, 0, 10, 0, 8, GRAY)
    piece.box(9, 0, 0, 9, 0, 8, stripe)

    # A shallow glazed vestibule extends the three-wide doorway into the room.
    for x in (7, 11):
        piece.box(x, 1, 1, x, 3, 1, QUARTZ)
        piece.block(x, 1, 0, QUARTZ)
        piece.box(x, 2, 0, x, 3, 0, PANE, north="true", south="true")
    piece.box(7, 4, 0, 11, 4, 1, QUARTZ)
    piece.block(9, 4, 1, COPPER_LIGHT, lit="true")

    for left in (2, 12):
        right = left + 4

        # Waterlogged grates irrigate both halves of each bed at soil height.
        piece.box(left, 1, 3, right, 1, 7, "farmland", moisture="7")
        piece.box(left, 1, 5, right, 1, 5, "waxed_copper_grate", waterlogged="true")
        for near, far in ((3, 4), (6, 7)):
            piece.box(left, 2, near, right, 2, far, crop, age="7")
        for edge in (left - 1, right + 1):
            piece.box(edge, 1, 3, edge, 1, 7, WHITE_SLAB, type="bottom")
            piece.block(edge, 1, 5, "waxed_cut_copper")
            piece.block(edge, 2, 5, "torch")
        for rim in (2, 8):
            piece.box(left, 1, rim, right, 1, rim, WHITE_SLAB, type="bottom")

    # One continuous strip lights both crop rows from directly above the irrigation line.
    piece.box(1, 5, 5, 17, 5, 5, "end_rod", facing="east")
    for x in (0, 18):
        piece.block(x, 5, 5, "waxed_cut_copper")
        piece.box(x, 6, 5, x, CEILING_Y - 1, 5, "chain", axis="y")

    # Washing and sample preparation stations sit along the entry wall.
    for x in (2, 12):
        piece.block(x, 1, 0, stripe)
        piece.block(x + 1, 1, 0, "smooth_quartz_slab", type="top")
        piece.block(x + 2, 1, 0, QUARTZ)
        piece.block(x + 3, 1, 0, "barrel", facing="south")
    piece.block(4, 1, 0, "water_cauldron", level="3")
    piece.block(5, 2, 0, "flower_pot")
    piece.block(14, 2, 0, "flower_pot")
    piece.block(15, 2, 0, "lantern", hanging="false")

    return {"food": ((0, 1, 1),), "material": ((18, 1, 1),)}

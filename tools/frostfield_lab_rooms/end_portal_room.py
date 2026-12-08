"""One-bay End portal room with clearance for windows on any exterior wall."""

from frostfield_lab_materials import BASE, CEILING_Y, CLEAR, GRAY, WHITE
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 1, SOUTH), (4, CEILING_Y - 1, 7, NORTH))


def build(piece):
    piece.box(0, 0, 0, 8, 0, 8, WHITE)
    piece.box(1, 0, 1, 7, 0, 7, GRAY)
    piece.box(2, 0, 2, 6, 0, 6, BASE)
    piece.box(3, 0, 3, 5, 0, 5, "obsidian")
    for x in (2, 6):
        for z in (2, 6):
            piece.block(x, 0, z, "purpur_pillar", axis="y")
    for x in (3, 5):
        for z in (1, 7):
            piece.block(x, 0, z, "purple_concrete")

    portal_frame(piece)

    # The freestanding console sits below the window sill and faces the entry aisle.
    piece.block(7, 1, 1, "waxed_weathered_cut_copper")
    piece.block(7, 2, 1, "lever", face="floor", facing=WEST)
    piece.block(8, 1, 1, "observer", facing=WEST)

    for x in (2, 6):
        # The front pendants also reach the doorway threshold beyond the floor template.
        for z in (1, 6):
            piece.box(x, 5, z, x, CEILING_Y - 1, z, "chain", axis="y")
            piece.block(x, 4, z, "lantern", hanging="true")
        piece.block(x, CEILING_Y - 1, 4, "sea_lantern")

    return {"archive": ((0, 1, 2),), "material": ((8, 1, 6),)}


def portal_frame(piece):
    # Frame blocks face inward. Leave the socket nearest the entrance for the final eye.
    for offset in range(3, 6):
        piece.block(offset, 1, 2, "end_portal_frame", facing=SOUTH,
                    eye="false" if offset == 4 else "true")
        piece.block(offset, 1, 6, "end_portal_frame", facing=NORTH, eye="true")
        piece.block(2, 1, offset, "end_portal_frame", facing=EAST, eye="true")
        piece.block(6, 1, offset, "end_portal_frame", facing=WEST, eye="true")

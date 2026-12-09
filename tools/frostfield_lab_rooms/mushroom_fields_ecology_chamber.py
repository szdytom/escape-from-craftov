"""Window-side mycelium beds with mature red and brown giant mushrooms."""

from frostfield_lab_materials import GRAY
from frostfield_sentries import EAST, WEST
from ._ecology import EXHIBIT_SIZE, hang_lanterns


SIZE = EXHIBIT_SIZE
SENTRY_MOUNTS = ((6, 9, 3, EAST), (16, 9, 7, WEST))


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, "mycelium", snowy="false")
    piece.box(8, 0, 0, 10, 0, 2, GRAY)
    piece.box(0, 0, 8, 18, 0, 8, GRAY)
    for x0, z0, x1, z1 in ((0, 3, 1, 6), (3, 1, 5, 3), (6, 6, 8, 7),
                           (9, 2, 12, 2), (12, 4, 14, 5), (15, 6, 17, 7)):
        piece.box(x0, 0, z0, x1, 0, z1, "podzol", snowy="false")

    # Mycelium banks and stems give cover at ground level. The caps leave headroom under their rims.
    piece.box(3, 1, 3, 5, 1, 4, "dirt")
    piece.box(3, 2, 3, 5, 2, 4, "mycelium", snowy="false")
    piece.box(13, 1, 4, 15, 1, 5, "dirt")
    piece.box(13, 2, 4, 15, 2, 5, "mycelium", snowy="false")
    piece.box(9, 1, 4, 10, 1, 4, "coarse_dirt")
    piece.box(9, 2, 4, 10, 2, 4, "mycelium", snowy="false")
    stem_faces = dict(north="true", east="true", south="true", west="true", down="false", up="false")
    piece.box(4, 3, 4, 4, 7, 4, "mushroom_stem", **stem_faces)
    piece.box(14, 3, 4, 14, 6, 4, "mushroom_stem", **stem_faces)

    for y in (5, 6, 7):
        for dx, dz in ((-1, -1), (0, -1), (1, -1), (-1, 0), (1, 0), (-1, 1), (0, 1), (1, 1)):
            piece.block(4 + dx, y, 4 + dz, "red_mushroom_block", down="false",
                        up=str(y == 7 and abs(dx) + abs(dz) == 2).lower(),
                        west=str(dx == -1).lower(), east=str(dx == 1).lower(),
                        north=str(dz == -1).lower(), south=str(dz == 1).lower())
    cap_faces = {**stem_faces, "up": "true"}
    piece.box(3, 8, 4, 5, 8, 4, "red_mushroom_block", **cap_faces)
    piece.block(4, 8, 3, "red_mushroom_block", **cap_faces)
    piece.block(4, 8, 5, "red_mushroom_block", **cap_faces)
    for x in range(12, 17):
        for z in range(2, 7):
            if abs(x - 14) + abs(z - 4) < 4:
                piece.block(x, 7, z, "brown_mushroom_block", **cap_faces)

    for x, y, z, color in ((1, 1, 3, "brown"), (2, 1, 5, "red"), (3, 3, 3, "red"),
                           (5, 1, 6, "brown"), (6, 1, 4, "red"), (9, 3, 4, "brown"),
                           (11, 1, 5, "red"), (12, 1, 2, "brown"), (13, 3, 5, "brown"),
                           (15, 3, 4, "red"), (16, 1, 6, "brown"), (17, 1, 4, "red")):
        piece.block(x, y, z, f"{color}_mushroom")

    hang_lanterns(piece, ((0, 5, 6), (2, 5, 1), (3, 5, 7), (6, 5, 4), (8, 5, 0), (9, 5, 8),
                          (11, 5, 3), (14, 4, 8), (15, 5, 0), (15, 6, 7), (18, 4, 3)))
    return ((3, 1, 7), (9, 1, 6), (14, 1, 7))

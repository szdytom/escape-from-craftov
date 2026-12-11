"""Window-side 1×2 classroom with a teaching wall and rear equipment cabinets."""

from frostfield_lab_materials import BLACK, CEILING_Y, CLEAR, GRAY
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((9, CEILING_Y - 1, 4, NORTH), (16, CEILING_Y - 1, 2, WEST))

WOOD = "stripped_spruce_wood"
DESK = "dark_oak_planks"
CHAIR = "dark_oak_stairs"


def build(piece):
    floor(piece)
    teaching_wall(piece)
    desks(piece)
    storage(piece)
    window_side(piece)
    ceiling_lights(piece)
    return ((18, 1, 0), (14, 1, 0), (17, 1, 7))


def floor(piece):
    # The entrance lane turns west into the central aisle. The teaching end gets its own field.
    piece.box(0, 0, 0, 18, 0, 8, "light_gray_concrete")
    piece.box(0, 0, 1, 3, 0, 7, "cyan_terracotta")
    piece.box(3, 0, 3, 15, 0, 5, GRAY)
    piece.box(8, 0, 0, 10, 0, 2, GRAY)
    piece.box(0, 0, 8, 18, 0, 8, GRAY)


def teaching_wall(piece):
    # The board stays on the short west wall, opposite the window wall, so every seat faces it.
    piece.box(0, 1, 1, 0, 1, 7, WOOD, axis="z")
    for z in (1, 7):
        piece.box(0, 2, z, 0, 5, z, WOOD, axis="y")
    piece.box(0, 6, 1, 0, 6, 7, WOOD, axis="z")
    piece.box(0, 2, 2, 0, 5, 6, BLACK)

    piece.box(2, 1, 3, 2, 1, 5, DESK)
    piece.block(3, 1, 4, CHAIR, facing=WEST)
    piece.block(2, 2, 4, "lectern", facing=EAST)
    piece.block(2, 2, 3, "potted_azalea_bush")


def desks(piece):
    # Two columns of paired desks leave the door lane and the central aisle open.
    for x in (6, 12):
        for z in (1, 6):
            piece.box(x, 1, z, x, 1, z + 1, DESK)
            for seat in (z, z + 1):
                piece.block(x + 1, 1, seat, CHAIR, facing=EAST)
            piece.block(x, 2, z, "polished_blackstone_pressure_plate")
            piece.block(x, 2, z + 1, "white_candle", candles="1")


def storage(piece):
    # A class library backs the teaching wall, and two cupboard banks close off the rear corners.
    piece.box(0, 1, 0, 3, 1, 0, WOOD, axis="x")
    piece.box(0, 2, 0, 3, 2, 0, "bookshelf")
    piece.block(1, 2, 0, "chiseled_bookshelf", facing=SOUTH)
    piece.block(3, 2, 0, "chiseled_bookshelf", facing=SOUTH)
    piece.box(0, 3, 0, 3, 3, 0, "smooth_stone_slab", type="bottom")

    piece.box(15, 1, 0, 17, 1, 1, GRAY)
    piece.box(15, 2, 0, 17, 2, 1, BLACK)
    piece.block(16, 1, 1, "barrel", facing=SOUTH)
    piece.block(16, 2, 1, "chiseled_bookshelf", facing=SOUTH)
    piece.box(15, 3, 0, 17, 3, 1, "smooth_stone_slab", type="bottom")

    piece.box(15, 1, 5, 16, 1, 6, GRAY)
    piece.box(15, 2, 5, 16, 2, 6, BLACK)
    piece.block(16, 2, 6, "chiseled_bookshelf", facing=SOUTH)
    piece.box(15, 3, 5, 16, 3, 6, "smooth_stone_slab", type="bottom")


def window_side(piece):
    # A knee-high sill counter keeps the full glazing readable from inside the room.
    piece.box(3, 1, 8, 15, 1, 8, WOOD, axis="x")
    piece.box(8, 1, 8, 10, 1, 8, DESK)
    piece.block(4, 2, 8, "potted_fern")
    piece.block(9, 2, 8, "potted_azalea_bush")
    piece.block(13, 2, 8, "potted_fern")


def ceiling_lights(piece):
    # Three suspension lines at headroom height reach the floor, the walls and the window walkway.
    for z in (1, 4, 7):
        for x in (2, 7, 12, 17):
            piece.box(x, 6, z, x, CEILING_Y - 1, z, "chain", axis="y")
            piece.block(x, 5, z, "lantern", hanging="true")

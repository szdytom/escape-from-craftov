"""Corner break room for either offset entrance in the east wing."""

from frostfield_lab_materials import CEILING, CEILING_Y, CLEAR, QUARTZ
from frostfield_sentries import NORTH, SOUTH

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((9, CEILING_Y - 1, 7, NORTH),)
PAINTINGS = (
    {"pos": (9, 2, 3), "facing": NORTH, "variant": "minecraft:plant"},
    {"pos": (15, 2, 4), "facing": SOUTH, "variant": "minecraft:meditative"},
)

UPHOLSTERY = "cyan_terracotta"
WOOD = "stripped_spruce_wood"


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, CEILING)
    for first, last, front in ((1, 6, 5), (12, 17, 3)):
        piece.box(first, 0, front, last, 0, 7, UPHOLSTERY)
        piece.box(first + 1, 0, front + 1, last - 1, 0, 7, "spruce_planks")

    # The two offset approaches stay clear at x=5–7 and x=11–13.
    tea_counter(piece)
    piece.box(8, 1, 4, 10, 2, 4, UPHOLSTERY)
    for x in range(8, 11):
        piece.block(x, 2, 4, "chiseled_bookshelf", facing=SOUTH)
    piece.box(8, 3, 4, 10, 3, 4, "spruce_slab", type="bottom")

    # Two solid rows behind the right-hand sofa provide cover without using the window wall.
    piece.box(14, 1, 3, 16, 2, 3, UPHOLSTERY)
    piece.box(14, 3, 3, 16, 3, 3, "spruce_slab", type="bottom")
    sofa(piece, 2, 7, SOUTH)
    sofa(piece, 14, 4, NORTH)
    for x, z in ((3, 5), (15, 6)):
        piece.block(x, 1, z, QUARTZ)
        piece.block(x + 1, 1, z, "smooth_quartz_slab", type="top")
        piece.block(x, 2, z, "potted_fern")
        piece.block(x + 1, 2, z, "flower_pot")

    lighting(piece)
    return ((9, 1, 8), (15, 1, 8))


def tea_counter(piece):
    # Keep the tall pantry beside the inner partition, leaving either exterior side clear.
    piece.block(1, 1, 1, "barrel", facing=SOUTH)
    piece.block(1, 2, 1, "chiseled_bookshelf", facing=SOUTH)
    piece.box(2, 1, 1, 4, 1, 1, QUARTZ)
    piece.block(2, 2, 1, "flower_pot")
    piece.block(3, 1, 1, "water_cauldron", level="2")
    piece.block(4, 2, 1, "polished_blackstone_stairs", facing=NORTH)


def sofa(piece, x, z, facing):
    piece.box(x, 1, z, x + 2, 1, z, "spruce_stairs", facing=facing)
    for end in (x - 1, x + 3):
        piece.block(end, 1, z, WOOD, axis="y")


def lighting(piece):
    # The lower pendants reach the floor. The raised pendant and flush pair light the upper walls.
    for x, y, z in ((5, 4, 0), (15, 4, 0), (0, 4, 4), (10, 4, 4),
                    (5, 4, 8), (15, 4, 8), (18, 6, 4)):
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "sea_lantern")
    for x in (0, 10):
        piece.block(x, CEILING_Y, 4, "sea_lantern")

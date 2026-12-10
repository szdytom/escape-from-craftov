"""A 1×2 timing laboratory with a two-channel race and a repeater lock bench."""

from frostfield_lab_materials import BASE, CEILING, CEILING_Y, CLEAR, GRAY, QUARTZ, WHITE
from frostfield_sentries import EAST, NORTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((2, CEILING_Y - 1, 4, EAST), (16, CEILING_Y - 1, 4, WEST))

def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, CEILING)
    piece.box(0, 0, 0, 18, 0, 0, WHITE)
    piece.box(0, 0, 8, 18, 0, 8, WHITE)
    comparator_frame(piece)
    timing_comparator(piece)
    lock_bench(piece)
    room_lighting(piece)
    return ((18, 1, 7),)


def comparator_frame(piece):
    # The two-block-high benches carry the circuit and shield the aisles on either side.
    runs = ((1, 3, 7, 3), (1, 5, 7, 5), (1, 4, 1, 4),
            (7, 1, 14, 1), (7, 2, 7, 2), (7, 6, 7, 6), (7, 7, 14, 7),
            (10, 3, 13, 3), (10, 4, 10, 7), (13, 2, 13, 2), (13, 5, 13, 6))
    for x1, z1, x2, z2 in runs:
        piece.box(x1, 1, z1, x2, 1, z2, BASE)
        piece.box(x1, 2, z1, x2, 2, z2, QUARTZ)

    piece.block(9, 1, 2, GRAY)
    piece.block(12, 1, 5, GRAY)
    piece.box(9, 0, 3, 9, 0, 5, GRAY)
    piece.box(10, 0, 5, 11, 0, 5, GRAY)
    # An open span separates the underside of the bridge from the lower blue wire.
    piece.block(10, 1, 5, "air")

    for z in (1, 7):
        # Lift the channel marker over a two-block-high service opening.
        piece.box(8, 1, z, 8, 2, z, "air")
        piece.box(15, 1, z, 16, 2, z, BASE)
        piece.block(16, 3, z, GRAY)
        piece.box(15, 4, z, 16, 4, z, "waxed_cut_copper")
    piece.box(6, 1, 2, 6, 2, 2, "ladder", facing=NORTH, waterlogged="false")
    piece.sign(4, 2, 2, "tor orin", "kes tala", facing="north", font="minecraft:alt")
    piece.sign(4, 2, 6, "tor orin", "sul ven", facing="south", font="minecraft:alt")


def timing_comparator(piece):
    # Figure 1-9: the two delay lines branch into a pair of cross-locking repeaters.
    # The blue crossover runs at y=1 beneath the green bridge. Its floor is y=0.
    piece.block(1, 3, 4, "lever", face="floor", facing="north", powered="false")
    for row, output_row, color, flank in ((3, 1, "blue", -1), (5, 7, "lime", 1)):
        for x in (3, 4, 5):
            piece.block(x, 2, row, "white_wool")
        piece.block(8, 3, output_row, color + "_wool")
        wire(piece, 1, 3, row, "east", "south" if flank == -1 else "north")
        wire(piece, 2, 3, row, "east", "west")
        repeater(piece, 3, 3, row, WEST)
        wire(piece, 6, 3, row, "east", "west")
        wire(piece, 7, 3, row, "west", "north" if flank == -1 else "south")
        wire(piece, 7, 3, row + flank, "north", "south")
        wire(piece, 7, 3, output_row, "south" if flank == -1 else "north", up=("east",))
        wire(piece, 8, 4, output_row, "east", "west")
        wire(piece, 9, 3, output_row, "east", up=("west",))
        for x in range(10, 13):
            wire(piece, x, 3, output_row, "east", "west")
        repeater(piece, 13, 3, output_row, WEST)
        piece.block(14, 3, output_row, "redstone_lamp", lit="false")
        piece.block(15, 3, output_row, color + "_wool")

    for x in (4, 5):
        piece.block(x, 3, 3, "comparator", facing=WEST, mode="compare", powered="false")
    wire(piece, 4, 3, 5, "east", "west")
    repeater(piece, 5, 3, 5, WEST)

    wire(piece, 9, 3, 1, "east", "south", up=("west",))
    wire(piece, 9, 2, 2, "south", up=("north",))
    wire(piece, 9, 1, 3, "south", up=("north",))
    wire(piece, 9, 1, 4, "north", "south")
    wire(piece, 9, 1, 5, "north", "east")
    wire(piece, 10, 1, 5, "east", "west")
    wire(piece, 11, 1, 5, "west", up=("east",))
    wire(piece, 12, 2, 5, "west", up=("east",))
    wire(piece, 13, 3, 5, "west", "south")
    repeater(piece, 13, 3, 6, "north")

    wire(piece, 10, 3, 7, "east", "west", "north")
    for z in range(4, 7):
        wire(piece, 10, 3, z, "north", "south")
    wire(piece, 10, 3, 3, "south", "east")
    for x in (11, 12):
        wire(piece, x, 3, 3, "east", "west")
    wire(piece, 13, 3, 3, "west", "north")
    repeater(piece, 13, 3, 2, "south")


def lock_bench(piece):
    # Figure 1-7: one lever powers the input and the side lock together.
    piece.box(15, 1, 3, 18, 1, 5, GRAY)
    piece.block(15, 2, 5, "lever", face="floor", facing="north", powered="false")
    wire(piece, 15, 2, 4, "north", "south")
    wire(piece, 15, 2, 3, "east", "south")
    repeater(piece, 16, 2, 3, WEST)
    wire(piece, 17, 2, 3, "east", "west")
    piece.block(18, 2, 3, "redstone_lamp", lit="false")
    wire(piece, 16, 2, 5, "west", "north")
    repeater(piece, 16, 2, 4, "south")
    piece.sign(16, 3, 2, "tor vek", "vel sai", facing="south", font="minecraft:alt")


def wire(piece, x, y, z, *sides, up=()):
    connections = dict.fromkeys(("north", "south", "east", "west"), "none")
    connections.update(dict.fromkeys(sides, "side"))
    connections.update(dict.fromkeys(up, "up"))
    piece.block(x, y, z, "redstone_wire", power="0", **connections)


def repeater(piece, x, y, z, input_side):
    piece.block(x, y, z, "repeater", facing=input_side, delay="1", locked="false", powered="false")


def room_lighting(piece):
    # The lower pendants light the aisles beside the solid benches, including under the crossings.
    for x, y in ((7, 4), (15, 6)):
        pendant(piece, x, y, 4)
    for z in (1, 7):
        for x, y in ((1, 4), (7, 5), (12, 5), (17, 5)):
            pendant(piece, x, y, z)
    piece.block(5, CEILING_Y, 4, "sea_lantern")


def pendant(piece, x, y, z):
    piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
    piece.block(x, y, z, "sea_lantern")

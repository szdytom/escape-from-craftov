"""1×1 TNT duplication laboratory with a submerged blast chamber."""

from frostfield_lab_materials import BASE, CEILING, CEILING_Y, CLEAR, GRAY, QUARTZ, WHITE, YELLOW
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 4, NORTH),)
FRAME = "waxed_cut_copper"


def build(piece):
    piece.box(0, 0, 0, 8, 0, 8, CEILING)
    piece.box(0, 0, 0, 8, 0, 1, WHITE)
    piece.box(0, 0, 7, 8, 0, 8, WHITE)
    piece.box(1, 0, 3, 7, 0, 5, GRAY)
    for x in (1, 3, 5, 7):
        piece.block(x, 0, 2, YELLOW)

    # The catch tank spans both piston positions of the TNT. Its glass rim keeps
    # the upper source layer separated from the wiring in front of the machine.
    piece.box(4, 1, 2, 7, 1, 6, BASE)
    piece.box(4, 2, 2, 7, 3, 6, "glass")
    piece.box(5, 1, 3, 6, 3, 5, "water", level="0")
    piece.block(5, 0, 4, "glowstone")
    for x in (4, 7):
        for z in (2, 6):
            piece.block(x, 2, z, FRAME)
            piece.block(x, 3, z, FRAME)

    # Keep the drop cell wet after each piston stroke. The capped side source
    # contains TNT knocked upward by another charge during repeated activations.
    for x, y, z in ((5, 4, 5), (7, 4, 5), (6, 4, 6), (6, 5, 5)):
        piece.block(x, y, z, "glass")
    piece.block(6, 4, 5, "water", level="0")
    piece.block(6, 4, 4, "water", level="1")

    # The control cabinet and tank piers support the rig and screen the aisles.
    piece.block(7, 3, 4, FRAME)
    piece.box(2, 1, 4, 3, 3, 4, BASE)
    piece.block(1, 3, 4, BASE)
    piece.box(2, 2, 4, 3, 2, 4, FRAME)
    piece.box(2, 1, 5, 3, 2, 5, GRAY)
    piece.block(3, 2, 5, "waxed_copper_grate")
    piece.block(1, 1, 2, "smooth_quartz_stairs", facing=SOUTH, half="bottom", shape="straight")
    piece.block(1, 1, 3, QUARTZ)
    piece.sign(3, 2, 3, "sul tera", "kes vosh", facing=NORTH, font="minecraft:alt")

    duplication_circuit(piece)
    room_lighting(piece)
    return ((3, 1, 7),)


def duplication_circuit(piece):
    # 水星嗷's coral-free circuit: https://www.bilibili.com/video/BV1cg41157mW
    # The laboratory's known-shape paste keeps the observers idle during assembly.
    # The moving observer powers the lower dust after the first piston stroke.
    piece.block(1, 4, 4, "note_block", instrument="basedrum", note="0", powered="false")
    piece.block(2, 4, 4, "observer", facing=WEST, powered="false")
    piece.block(3, 4, 4, "piston", facing=EAST, extended="false")
    piece.block(4, 4, 4, "observer", facing=SOUTH, powered="false")
    piece.block(5, 4, 4, "tnt", unstable="false")
    piece.block(7, 4, 4, "piston", facing=WEST, extended="false")

    for x in (4, 5, 7):
        piece.block(x, 5, 4, QUARTZ)
    piece.block(6, 5, 4, "smooth_quartz_slab", type="top")
    piece.block(4, 4, 3, QUARTZ)
    piece.block(6, 4, 3, QUARTZ)
    piece.block(5, 3, 3, "smooth_quartz_slab", type="top", waterlogged="true")

    for x in (5, 6, 7):
        piece.block(x, 6, 4, "redstone_wire", east="side", west="side", power="0")
    piece.block(4, 6, 4, "redstone_wire", east="side", north="side", power="0")
    piece.block(4, 5, 3, "redstone_wire", south="up", east="side", power="0")
    piece.block(5, 4, 3, "redstone_wire", west="up", east="side", power="0")


def room_lighting(piece):
    first, last, y = 1, CLEAR - 2, 5
    for edge in (first, last):
        piece.box(first + 1, y, edge, last - 1, y, edge, "end_rod", facing=EAST)
        # Leave the space above the note block and the return wiring clear.
        for z in (2, 3, 5, 6):
            piece.block(edge, y, z, "end_rod", facing=SOUTH)
        for z in (first, last):
            piece.block(edge, y, z, FRAME)
            piece.box(edge, y + 1, z, edge, CEILING_Y - 1, z, "chain", axis="y")

    # The rear sill is solid at y=1, and the front torches flank the doorway.
    for x in (1, 7):
        piece.block(x, 2, 0, "wall_torch", facing=SOUTH)
        piece.block(x, 1, 8, "wall_torch", facing=NORTH)
        for z in (1, 7):
            piece.block(x, CEILING_Y, z, "sea_lantern")

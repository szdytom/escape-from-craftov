"""Window-side 1×2 laboratory for testing track, wheelsets and brakes."""

from frostfield_lab_materials import BASE, BLACK, CEILING, CEILING_Y, CLEAR, GRAY, WHITE, YELLOW
from frostfield_sentries import EAST, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((3, CEILING_Y - 1, 5, EAST), (15, CEILING_Y - 1, 3, WEST))
COPPER = "waxed_cut_copper"
PANEL = "waxed_weathered_cut_copper"
GRILLE = "waxed_weathered_copper_grate"


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, CEILING)
    piece.box(1, 0, 3, 17, 0, 5, GRAY)
    piece.box(1, 0, 4, 17, 0, 4, BASE)
    for z in (3, 5):
        for x in range(1, 18, 2):
            piece.block(x, 0, z, YELLOW)
    for z in (0, 1, 7, 8):
        piece.box(8, 0, z, 10, 0, z, WHITE)

    track(piece)
    test_stands(piece)
    control_wall(piece)
    side_walls(piece)
    window_benches(piece)
    room_lighting(piece)

    return ((7, 1, 0), (16, 1, 8))


def track(piece):
    # Detector sections flank the measuring gate, with powered sections farther out.
    piece.box(1, 1, 4, 17, 1, 4, "rail", shape="east_west")
    for x in (4, 14):
        piece.block(x, 0, 4, "redstone_block")
        piece.block(x, 1, 4, "powered_rail", shape="east_west", powered="true")
    for x in (7, 11):
        piece.block(x, 1, 4, "detector_rail", shape="east_west", powered="false")

    # The center of the optical gauge has two blocks of clearance over the track.
    for z, facing in ((3, "south"), (5, "north")):
        piece.block(9, 1, z, BLACK)
        piece.block(9, 2, z, "observer", facing=facing)
        piece.block(9, 3, z, PANEL)
    piece.block(9, 3, 4, GRILLE)


def test_stands(piece):
    # Two solid machine housings give players cover while leaving both ends open to traffic.
    piece.box(4, 1, 2, 6, 1, 2, BASE)
    piece.box(4, 2, 2, 6, 2, 2, COPPER)
    piece.block(5, 2, 2, "observer", facing="south")
    for x in (4, 6):
        piece.block(x, 3, 2, "grindstone", face="floor", facing="south")
    piece.block(5, 3, 2, "lightning_rod", facing="up")

    piece.box(12, 1, 6, 14, 1, 6, BASE)
    piece.box(12, 2, 6, 14, 2, 6, PANEL)
    piece.block(12, 2, 6, "sticky_piston", facing="north")
    piece.block(14, 2, 6, "observer", facing="north")
    piece.block(12, 3, 6, "lever", face="floor", facing="north")
    piece.block(13, 3, 6, "cyan_stained_glass")
    piece.block(14, 3, 6, "lightning_rod", facing="up")


def control_wall(piece):
    # The two banks pair readout panels with a strip of controls at counter height.
    for left, casing, screen in ((1, PANEL, "cyan_stained_glass"), (12, COPPER, "orange_stained_glass")):
        right = left + 5
        piece.box(left, 1, 0, right, 1, 0, GRAY)
        for x in (left, right):
            piece.block(x, 1, 0, "barrel", facing="south")
            piece.box(x, 2, 0, x, 5, 0, casing)
        piece.box(left + 1, 3, 0, right - 1, 4, 0, BLACK)
        piece.box(left + 1, 5, 0, right - 1, 5, 0, GRILLE)
        for x in range(left + 1, right - 1):
            piece.block(x, 4, 0, screen)
        piece.block(right - 1, 4, 0, "observer", facing="south")
        piece.block(left + 1, 2, 0, "comparator", facing="north")
        piece.block(left + 2, 2, 0, "repeater", facing="north")
        piece.block(left + 4, 2, 0, "lever", face="floor", facing="south")

    piece.sign(4, 6, 0, "sul tala", facing="south", font="minecraft:alt")
    piece.sign(14, 6, 0, "vek mera", facing="south", font="minecraft:alt")
    piece.sign(CLEAR, 5, 0, "nor tera", facing="south", font="minecraft:alt")


def side_walls(piece):
    # A buffer assembly at the west end and a signal calibration mast at the east end.
    piece.box(0, 1, 3, 0, 1, 5, BASE)
    piece.box(0, 2, 3, 0, 3, 5, COPPER)
    piece.block(0, 1, 4, "piston", facing=EAST)
    piece.block(0, 2, 4, "observer", facing=EAST)
    piece.block(0, 3, 4, GRILLE)
    piece.box(0, 4, 4, 0, 6, 4, "waxed_copper_block")
    piece.box(0, 4, 2, 0, 4, 6, COPPER)
    for z in (2, 6):
        piece.block(0, 5, z, PANEL)
        piece.block(0, 6, z, GRILLE)
    for z in (3, 5):
        piece.block(0, 5, z, "lightning_rod", facing=EAST)

    piece.box(18, 1, 3, 18, 1, 5, BASE)
    piece.box(18, 2, 4, 18, 6, 4, BLACK)
    for y, color in ((3, "lime"), (4, "yellow"), (5, "red")):
        piece.block(18, y, 4, f"{color}_stained_glass")
    for z in (3, 5):
        piece.box(18, 2, z, 18, 6, z, PANEL)
        piece.block(18, 4, z, GRILLE)
    piece.block(18, 2, 4, "target")
    piece.sign(18, 7, 4, "vek vosh", facing=WEST, font="minecraft:alt")


def window_benches(piece):
    # One-block-high worktops keep the sill and the panes clear.
    for x in (1, 5, 13, 15):
        piece.block(x, 1, 8, "polished_deepslate_wall")
    for left, right in ((2, 4), (14, 14)):
        piece.box(left, 1, 8, right, 1, 8, "smooth_stone_slab", type="top")


def room_lighting(piece):
    # Low pendants reach the floor beside the opaque test stands. High pendants
    # over the rail pick up the upper wall faces without adding ground lights.
    for y, columns, rows in ((4, (3, 9, 15), (1, 7)), (7, (1, 6, 12, 17), (4,))):
        for x in columns:
            for z in rows:
                piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
                piece.block(x, y, z, "lantern", hanging="true")

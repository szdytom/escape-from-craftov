"""Window-side 1×2 laboratory for testing amethyst optics."""

from frostfield_lab_materials import BLACK, CEILING, CEILING_Y, CLEAR, GRAY, QUARTZ, WHITE
from frostfield_sentries import EAST, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((7, CEILING_Y - 1, 2, EAST), (13, CEILING_Y - 1, 6, WEST))
PANEL = "waxed_oxidized_cut_copper"
VENT = "waxed_oxidized_copper_grate"


def build(piece):
    width, _, depth = SIZE
    piece.box(0, 0, 0, width - 1, 0, depth - 1, WHITE)
    for left in (2, 12):
        piece.box(left, 0, 2, left + 4, 0, 6, CEILING)
        for x in (left, left + 4):
            piece.box(x, 0, 2, x, 0, 6, "purple_concrete")
        for z in (2, 6):
            piece.box(left + 1, 0, z, left + 3, 0, z, GRAY)
            piece.block(left + 2, 0, z, QUARTZ)
    for x in (8, 10):
        for z in (1, 3, 5, 7):
            piece.block(x, 0, z, CEILING)

    # Both instruments have solid two-block-high bases and aisles on all sides.
    piece.box(3, 1, 3, 5, 1, 5, GRAY)
    piece.box(3, 2, 3, 5, 2, 5, BLACK)
    piece.box(3, 3, 4, 5, 3, 4, "purpur_pillar", axis="x")
    piece.block(4, 3, 4, "amethyst_block")
    piece.block(4, 4, 4, "amethyst_cluster", facing="up")
    for x, facing in ((3, WEST), (5, EAST)):
        piece.block(x, 3, 4, "observer", facing=facing)
    piece.block(4, 3, 3, "lever", face="floor", facing="north")

    piece.box(13, 1, 3, 15, 1, 5, GRAY)
    piece.box(13, 2, 3, 15, 2, 5, QUARTZ)
    piece.box(13, 3, 3, 15, 3, 5, "purple_stained_glass")
    for x, z in ((14, 3), (14, 5), (13, 4), (15, 4)):
        piece.block(x, 3, z, "glass")
    piece.block(14, 3, 4, "amethyst_block")
    piece.box(13, 4, 3, 15, 4, 5, "quartz_slab", type="bottom")
    for x in (13, 15):
        for z in (3, 5):
            piece.block(x, 2, z, "chiseled_quartz_block")

    # Sample preparation and readout benches flank the north entrance.
    for left in (1, 15):
        piece.box(left, 1, 0, left + 2, 1, 0, QUARTZ)
        piece.block(left + 1, 1, 0, "chiseled_quartz_block")
    piece.block(1, 2, 0, "amethyst_cluster", facing="up")
    piece.block(3, 2, 0, "medium_amethyst_bud", facing="up")
    piece.block(15, 2, 0, "comparator", facing="south")
    piece.block(17, 2, 0, "lectern", facing="south")

    entry_screen(piece, width // 2)
    sample_wall(piece)
    instrument_wall(piece, width - 1)
    room_lighting(piece)
    return {"archive": ((16, 1, 1),), "material": ((2, 1, 2),)}


def entry_screen(piece, center):
    # The screen spans the three-block door. Two clear rows inside the door let players turn either way.
    piece.box(center - 3, 0, 0, center + 3, 0, 1, CEILING)
    for x in (center - 3, center + 3):
        piece.box(x, 0, 0, x, 0, 2, "purple_concrete")

    left, right = center - 1, center + 1
    piece.box(left, 1, 2, right, 1, 2, GRAY)
    piece.box(left, 2, 2, right, 3, 2, QUARTZ)
    piece.block(center, 2, 2, "amethyst_block")
    piece.block(center, 3, 2, "chiseled_quartz_block")
    piece.box(left, 4, 2, right, 4, 2, "quartz_slab", type="bottom")


def sample_wall(piece):
    # A full-depth counter supports a sequence of crystal growth samples.
    piece.box(0, 1, 2, 0, 1, 6, GRAY)
    piece.box(0, 2, 2, 0, 2, 6, QUARTZ)
    for z in (2, 6):
        piece.block(0, 1, z, PANEL)
        piece.box(0, 3, z, 0, 4, z, "purpur_pillar", axis="y")
        piece.block(0, 5, z, "chiseled_quartz_block")
    for z, crystal in ((3, "small_amethyst_bud"), (4, "amethyst_cluster"), (5, "large_amethyst_bud")):
        piece.block(0, 3, z, crystal, facing="up")

    # Paired filter racks flank the pendant above the counter.
    for z, sample, filter_glass in ((2, "calcite", "light_blue_stained_glass"),
                                    (5, "amethyst_block", "magenta_stained_glass")):
        piece.block(0, 6, z, sample)
        piece.block(0, 6, z + 1, filter_glass)
        piece.box(0, 7, z, 0, 7, z + 1, "quartz_slab", type="bottom")


def instrument_wall(piece, x):
    # Cooling grilles, two control banks and their overhead copper ducts.
    piece.box(x, 1, 2, x, 1, 7, PANEL)
    piece.box(x, 2, 2, x, 2, 7, QUARTZ)
    for z in (2, 4, 6):
        piece.block(x, 1, z, VENT)
    for outer, inner, glass in ((2, 3, "cyan_stained_glass"), (6, 5, "purple_stained_glass")):
        piece.block(x, 3, outer, "comparator", facing=EAST)
        piece.block(x, 3, inner, "lever", face="floor", facing=WEST)
        piece.block(x, 4, outer, "observer", facing=WEST)
        piece.block(x, 4, inner, glass)
        piece.block(x, 5, outer, PANEL)
        piece.block(x, 5, inner, VENT)
        piece.box(x, 6, outer, x, 7, outer, PANEL)
        piece.block(x, 7, inner, VENT)


def room_lighting(piece):
    # Lower the two west end lamps to reach the floor beyond the display counter.
    fixtures = ((1, 7, 4), (3, 4, 0), (3, 4, 8), (6, 6, 4), (9, 5, 1),
                (9, 5, 7), (12, 4, 4), (15, 6, 0), (15, 6, 8), (18, 4, 4))
    for x, y, z in fixtures:
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "lantern", hanging="true")

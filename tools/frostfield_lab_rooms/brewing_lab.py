"""Two-bay brewing laboratory with a north entrance and south windows."""

from functools import partial

from frostfield_lab_materials import BLACK, CEILING_Y, CLEAR, GRAY, QUARTZ
from frostfield_sentries import EAST, NORTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((9, CEILING_Y - 1, 7, NORTH),)


def build(piece, dressing="assay"):
    piece.box(0, 0, 0, 18, 0, 8, "light_gray_concrete")
    piece.box(0, 0, 2, 18, 0, 2, "cyan_terracotta")
    piece.box(0, 0, 5, 18, 0, 5, "cyan_terracotta")
    piece.box(8, 0, 0, 10, 0, 8, GRAY)

    # Recessed lights on both sides of the workstations also light the aisles behind cover.
    for z in (1, 4, 7):
        for x in (1, 5, 9, 13, 17):
            piece.block(x, 0, z, "sea_lantern")

    # A solid screen faces the door, with a two-deep vestibule and exits at both ends.
    piece.box(7, 1, 2, 11, 1, 2, "polished_deepslate")
    piece.box(7, 2, 2, 11, 3, 2, QUARTZ)
    piece.box(8, 2, 2, 10, 2, 2, "waxed_weathered_cut_copper")

    for left in (2, 11):
        right = left + 5
        piece.box(left + 1, 1, 5, right - 1, 1, 5, "smooth_quartz_slab", type="top")
        for x in (left, right):
            piece.block(x, 1, 5, QUARTZ)
            piece.block(x, 5, 5, "waxed_weathered_cut_copper")
            piece.box(x, 6, 5, x, CEILING_Y - 1, 5, "chain", axis="y")
        piece.box(left + 1, 5, 5, right - 1, 5, 5, "end_rod", facing=EAST)
        piece.box(left, 2, 5, right, 2, 5, "brewing_stand")

    # The wash counters are below the south window sills.
    for left, sink in ((3, 5), (12, 13)):
        piece.box(left, 1, 8, left + 3, 1, 8, "smooth_quartz_slab", type="top")
        piece.block(left, 1, 8, QUARTZ)
        piece.block(left + 3, 1, 8, QUARTZ)
        piece.block(sink, 1, 8, "water_cauldron", level="3")

    for x, facing, supplies in ((0, EAST, "material"), (18, WEST, "general")):
        piece.block(x, 1, 2, "searchable_crates:loot_barrel", {
            "id": (8, "searchable_crates:loot_crate"),
            "LootTable": (8, f"craftov:snow/research_{supplies}"),
        }, facing=facing)

    for (x, facing), (display, sensor, control, properties) in zip(
        ((0, EAST), (18, WEST)), DRESSINGS[dressing], strict=True
    ):
        piece.box(x, 1, 3, x, 1, 6, GRAY)
        piece.box(x, 2, 3, x, 2, 6, QUARTZ)
        piece.box(x, 3, 3, x, 4, 6, BLACK)
        piece.box(x, 3, 4, x, 3, 5, display)
        piece.block(x, 3, 3, sensor, facing=facing)
        piece.block(x, 3, 6, control, facing=facing, **properties)

    return {
        "material": ((1, 1, 0), (17, 1, 0), (0, 1, 7), (16, 1, 8)),
        "general": ((13, 1, 0), (18, 1, 7), (2, 1, 8)),
        "archive": ((5, 1, 0),),
    }


DRESSINGS = {
    "assay": (
        ("light_blue_stained_glass", "observer", "comparator", {}),
        ("lime_stained_glass", "dispenser", "lever", {"face": "floor"}),
    ),
    "filtration": (
        ("cyan_stained_glass", "dropper", "lever", {"face": "floor"}),
        ("orange_stained_glass", "observer", "repeater", {}),
    ),
    "calibration": (
        ("green_stained_glass", "dispenser", "repeater", {}),
        ("blue_stained_glass", "dropper", "comparator", {}),
    ),
}
ALTERNATE_PALETTES = (partial(build, dressing="filtration"), partial(build, dressing="calibration"))

"""A supply warehouse with a north entrance and room for optional south glazing."""

from functools import partial

from frostfield_lab_materials import BASE, CEILING_Y, CLEAR, GRAY
from frostfield_sentries import EAST, NORTH, WEST

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 7, NORTH),)
RACK_FRAME = "waxed_weathered_cut_copper"

DRESSINGS = {
    "assay": (("light_blue_stained_glass", "observer"), ("lime_stained_glass", "dispenser")),
    "filtration": (("cyan_stained_glass", "dropper"), ("orange_stained_glass", "observer")),
    "calibration": (("green_stained_glass", "dispenser"), ("blue_stained_glass", "dropper")),
}


def container(piece, x, y, z, block, facing, loot_table):
    piece.block(x, y, z, f"searchable_crates:{block}", {
        "id": (8, "searchable_crates:loot_crate"),
        "LootTable": (8, f"craftov:snow/{loot_table}"),
    }, facing=facing)


def build(piece, dressing="assay"):
    piece.box(0, 0, 0, 8, 0, 8, "light_gray_concrete")
    piece.box(3, 0, 0, 5, 0, 7, GRAY)
    for x in (2, 6):
        for z in (1, 7):
            piece.block(x, 0, z, "yellow_concrete")

    # Loaded racks form continuous two-block-high cover. Both ends are open to traffic.
    for x, facing in ((2, EAST), (6, WEST)):
        for z in (2, 6):
            piece.box(x, 1, z, x, 2, z, RACK_FRAME)
            piece.block(x, 3, z, "yellow_terracotta")
        piece.box(x, 1, 4, x, 2, 4, "stripped_spruce_wood")
        piece.box(x, 3, 3, x, 3, 5, "dark_oak_slab", type="bottom")
        for z in (3, 5):
            container(piece, x, 1, z, "loot_barrel", facing, "research_material")
            container(piece, x, 2, z, "loot_barrel", facing, "research_general")

    container(piece, 3, 1, 8, "archive_crate", NORTH, "archive_crate")
    container(piece, 5, 1, 8, "material_crate", NORTH, "research_material")

    # Wall-mounted sample columns and control panels share the same footprints in every palette.
    for (x, z, facing), (glass, instrument) in zip(
        ((0, 3, EAST), (8, 4, WEST)), DRESSINGS[dressing], strict=True
    ):
        piece.box(x, 1, z, x, 1, z + 1, BASE)
        piece.block(x, 2, z, glass)
        piece.block(x, 3, z, glass)
        piece.block(x, 4, z, "waxed_exposed_cut_copper")
        piece.block(x, 2, z + 1, instrument, facing=facing)
        piece.block(x, 3, z + 1, "waxed_exposed_copper_grate")

    # Low pendants light both sides of the loaded racks. The higher center lamp fills the upper room.
    for x, y, z in ((1, 4, 1), (1, 4, 7), (4, 7, 4), (7, 4, 1), (7, 4, 7)):
        piece.block(x, CEILING_Y, z, GRAY)
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "sea_lantern")

    return {"general": ((0, 1, 7),), "material": ((8, 1, 2),)}


ALTERNATE_PALETTES = (partial(build, dressing="filtration"), partial(build, dressing="calibration"))

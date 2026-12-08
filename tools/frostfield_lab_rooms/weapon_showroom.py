"""A two-bay weapons gallery, with a north entrance and south glazing."""

from functools import partial

from frostfield_lab_materials import BLACK, CEILING_Y, CLEAR, COPPER_LIGHT, GRAY, WHITE
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = (
    (2, CEILING_Y - 1, 2, SOUTH),
    (16, CEILING_Y - 1, 2, SOUTH),
    (3, CEILING_Y - 1, 7, NORTH),
    (15, CEILING_Y - 1, 7, NORTH),
    (9, CEILING_Y - 1, 7, NORTH),
)


def statue(piece, x, z, gun, fire_mode):
    item = {
        "id": (8, "tacz:modern_kinetic_gun"),
        "count": (3, 1),
        "components": (10, {"minecraft:custom_data": (10, {
            "GunId": (8, "tacz:" + gun),
            "GunFireMode": (8, fire_mode),
            "GunCurrentAmmoCount": (3, 0),
        })}),
    }
    # The lower half owns the item. TaCZ handles taking it from either half.
    piece.block(x, 1, z, "tacz:statue", {
        "id": (8, "tacz:statue"),
        "Item": (10, item),
    }, half="lower", facing=NORTH)
    piece.block(x, 2, z, "tacz:statue", half="upper", facing=NORTH)


def barrel(piece, x, z, facing, supplies):
    piece.block(x, 1, z, "searchable_crates:loot_barrel", {
        "id": (8, "searchable_crates:loot_crate"),
        "LootTable": (8, f"craftov:snow/research_{supplies}"),
    }, facing=facing)


def build(piece, decor="catalog"):
    piece.box(0, 0, 0, 18, 0, 8, WHITE)
    piece.box(1, 0, 1, 17, 0, 7, GRAY)
    piece.box(8, 0, 0, 10, 0, 8, "light_gray_concrete")
    for z in (2, 7):
        piece.box(1, 0, z, 17, 0, z, "cyan_concrete")

    # The entry vestibule opens into the gallery through a three-block aisle.
    piece.box(7, 0, 0, 11, 0, 1, "light_gray_concrete")
    piece.box(7, 0, 2, 11, 0, 2, "waxed_cut_copper")
    for x in (6, 12):
        piece.box(x, 1, 0, x, 1, 2, GRAY)
        piece.box(x, 2, 0, x, 2, 2, "waxed_exposed_copper_grate")
        piece.box(x, 3, 0, x, 4, 2, "waxed_weathered_cut_copper")
    piece.box(7, 4, 2, 11, 4, 2, "waxed_weathered_cut_copper")
    for x, side, facing in ((7, 1, EAST), (11, 17, WEST)):
        barrel(piece, x, 2, facing, "material")
        barrel(piece, side, 7, facing, "general")

    # Recessed floor lighting draws visitors around each display.
    for x, z, gun, fire_mode in (
        (4, 5, "m1911", "SEMI"),
        (14, 5, "hk_mp5a5", "AUTO"),
        (9, 6, "m870", "SEMI"),
    ):
        piece.box(x - 1, 0, z - 1, x + 1, 0, z + 1, BLACK)
        piece.block(x, 0, z - 1, "sea_lantern")
        statue(piece, x, z, gun, fire_mode)

    # Two solid copper stacks interrupt sightlines between the displays.
    # The cross aisle in front and the strip by the windows stay open.
    for x, base, top in ((6, "waxed_cut_copper", "waxed_exposed_cut_copper"),
                         (12, "waxed_weathered_cut_copper", "waxed_oxidized_cut_copper")):
        piece.box(x, 1, 5, x, 1, 6, base)
        piece.box(x, 2, 5, x, 2, 6, top)
        piece.block(x, 3, 6, "waxed_exposed_copper_grate")
        piece.block(x, 3, 5, "lightning_rod", facing="up")

    # Low perimeter fixtures leave the center of the rear glazing open.
    for x, inside, facing in ((0, 1, "east"), (18, 17, "west")):
        piece.block(x, 1, 1, "smooth_quartz")
        piece.block(x, 1, 7, "smooth_quartz")
        piece.box(x, 1, 3, x, 1, 5, "polished_deepslate")
        piece.box(x, 2, 3, x, 2, 5, "polished_deepslate_slab", type="top")
        piece.block(x, 1, 8, "smooth_quartz")
        piece.block(inside, 1, 8, "smooth_quartz_stairs", facing=facing, half="top")

    for x, z in ((9, 1), (4, 2), (14, 2), (7, 3), (11, 3), (5, 7), (13, 7)):
        piece.block(x, CEILING_Y, z, GRAY)
        piece.block(x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, CEILING_Y - 2, z, COPPER_LIGHT, lit="true", powered="false")

    # Dress the same shelves in each variant so the crates and firing lanes stay clear.
    for (x, y, z), block, properties in DRESSINGS[decor]:
        piece.block(x, y, z, block, **properties)

    return {
        "general": ((2, 1, 0), (18, 1, 6)),
        "material": ((16, 1, 0), (0, 1, 6)),
        "ammo": ((0, 1, 2), (11, 1, 0)),
        "tactical": ((18, 1, 2), (7, 1, 0)),
    }


DRESSINGS = {
    "catalog": (
        ((0, 2, 1), "heavy_weighted_pressure_plate", {}),
        ((18, 2, 1), "potted_fern", {}),
        ((0, 3, 4), "waxed_exposed_copper_grate", {}),
        ((18, 3, 4), "lantern", {}),
        ((0, 2, 7), "comparator", {"facing": "east"}),
        ((18, 2, 7), "lever", {"face": "floor", "facing": "west"}),
        ((0, 2, 8), "potted_azure_bluet", {}),
        ((18, 2, 8), "potted_blue_orchid", {}),
    ),
    "workbench": (
        ((0, 2, 1), "stonecutter", {"facing": "east"}),
        ((18, 2, 1), "redstone_torch", {"lit": "false"}),
        ((0, 3, 4), "light_weighted_pressure_plate", {}),
        ((18, 3, 4), "waxed_copper_grate", {}),
        ((0, 2, 7), "grindstone", {"face": "floor", "facing": "east"}),
        ((18, 2, 7), "comparator", {"facing": "west"}),
        ((0, 2, 8), "lantern", {}),
        ((18, 2, 8), "potted_dead_bush", {}),
    ),
    "archive": (
        ((0, 2, 1), "potted_azalea_bush", {}),
        ((18, 2, 1), "cartography_table", {}),
        ((0, 3, 4), "lantern", {}),
        ((18, 3, 4), "potted_cactus", {}),
        ((0, 2, 7), "bookshelf", {}),
        ((18, 2, 7), "heavy_weighted_pressure_plate", {}),
        ((0, 2, 8), "flower_pot", {}),
        ((18, 2, 8), "potted_red_tulip", {}),
    ),
}
ALTERNATE_PALETTES = tuple(partial(build, decor=name) for name in ("workbench", "archive"))

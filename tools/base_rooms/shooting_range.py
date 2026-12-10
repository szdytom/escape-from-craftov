"""Three independently switched minecart targets beyond the practice line."""

from ._woodwork import opening, pendant, shell

SIZE = (13, 8, 25)
TRACKS = (
    (4, 4, "far", "green_wool", "|-------(+)"),
    (9, 10, "middle", "yellow_wool", "|----(+)"),
    (14, 4, "near", "orange_wool", "|-(+)"),
)


def build(piece):
    shell(piece, floor="stone_bricks")
    piece.box(1, 0, 1, 2, 0, 23, "oak_planks")
    piece.box(3, 0, 1, 11, 0, 17, "polished_andesite")
    piece.box(3, 0, 18, 11, 0, 23, "smooth_stone")
    opening(piece, 0, 18, "z")
    piece.box(3, 0, 18, 11, 0, 18, "stripped_spruce_wood", axis="x")
    for x in (5, 7, 9):
        piece.block(x, 0, 19, "chiseled_stone_bricks")

    piece.box(3, 1, 0, 11, 3, 0, "deepslate_tiles")
    for z in (2, 7, 12, 17, 22):
        for x in (0, 12):
            piece.box(x, 3, z, x, 5, z, "stripped_spruce_wood", axis="y")
    piece.box(6, 1, 23, 10, 1, 23, "spruce_stairs", facing="south", half="bottom", shape="straight")

    for z, parked_at, name, stripe, symbol in TRACKS:
        track(piece, z, parked_at, name, stripe, symbol)
    for z, x, y in ((2, 4, 4), (7, 3, 3), (12, 4, 4), (17, 3, 3), (22, 3, 3)):
        piece.box(1, 7, z, 11, 7, z, "stripped_spruce_wood", axis="x")
        for lamp_x in (x, 12 - x):
            pendant(piece, lamp_x, y, z)


def track(piece, z, parked_at, name, stripe, symbol):
    piece.box(4, 0, z, 10, 0, z, stripe)
    piece.box(4, 1, z, 10, 1, z, "powered_rail", shape="east_west", powered="false", waterlogged="false")
    for x in (3, 11):
        piece.block(x, 1, z, "chiseled_stone_bricks")
    piece.block(3, 2, z, "lever", face="floor", facing="west", powered="false")
    piece.sign(1, 2, z, symbol, facing="east", preserve_text=True, previous_title=f"block.craftov.range.{name}")

    piece.entity((parked_at + 0.5, 1.0625, z + 0.5), {
        "id": (8, "tacz:target_minecart"),
        "Invulnerable": (1, 1),
        "Tags": (9, (8, ("craftov_range_cart", f"craftov_range_{name}"))),
    })

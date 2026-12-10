"""Four-person base bedroom with a three-wide opening toward the hall."""

SIZE = (9, 7, 11)  # Includes the one-block shell around the 7×9 clear footprint.


def build(piece):
    piece.box(0, 0, 0, 8, 0, 10, "oak_log", axis="y")
    piece.box(3, 1, 3, 5, 1, 7, "brown_carpet")
    piece.box(4, 1, 4, 4, 1, 6, "white_carpet")
    piece.box(0, 6, 0, 8, 6, 10, "birch_planks")

    for y, material in enumerate(
        ("spruce_planks", "spruce_planks", "birch_planks", "birch_planks", "birch_planks"),
        start=1,
    ):
        for x in (0, 8):
            piece.box(x, y, 0, x, y, 10, material)
        for z in (0, 10):
            piece.box(1, y, z, 7, y, z, material)

    for x in (0, 8):
        piece.box(x, 5, 0, x, 5, 10, "stripped_spruce_wood", axis="z")
    for z in (0, 10):
        piece.box(1, 5, z, 7, 5, z, "stripped_spruce_wood", axis="x")

    for z in (2, 8):
        for head, foot, facing in ((1, 2, "west"), (7, 6, "east")):
            piece.block(head, 1, z, "green_bed", part="head", facing=facing, occupied="false")
            piece.block(foot, 1, z, "green_bed", part="foot", facing=facing, occupied="false")
        for x in (0, 8):
            piece.box(x, 2, z - 1, x, 3, z + 1, "green_wool")

    # East doorway aligns with the opening in the floor plan.
    piece.box(8, 0, 4, 8, 0, 6, "stone_bricks")
    piece.box(8, 1, 4, 8, 3, 6, "air")
    piece.box(8, 4, 3, 8, 4, 7, "stripped_spruce_wood", axis="z")
    for z in (3, 7):
        piece.box(8, 1, z, 8, 3, z, "stripped_spruce_wood", axis="y")

    piece.block(4, 1, 1, "ender_chest", facing="south", waterlogged="false")
    piece.painting(4, 3, 1, "minecraft:sunflowers", facing="south")
    furniture = (10, {"craftov:bedroom_furniture": (1, 1)})
    piece.block(1, 1, 5, "jukebox", {"id": (8, "minecraft:jukebox"), "NeoForgeData": furniture}, has_record="false")
    piece.block(1, 2, 5, "chest", {"id": (8, "minecraft:chest"), "NeoForgeData": furniture},
                facing="east", type="single", waterlogged="false")
    for x, pot in ((2, "potted_flowering_azalea_bush"), (6, "potted_dandelion")):
        piece.box(x, 2, 0, x, 4, 0, "stripped_spruce_wood", axis="y")
        piece.block(x, 1, 1, "bookshelf")
        piece.block(x, 2, 1, "spruce_slab", type="top", waterlogged="false")
        piece.block(x, 3, 1, pot)
    piece.box(3, 1, 9, 5, 1, 9, "spruce_stairs", facing="south", half="bottom", shape="straight", waterlogged="false")

    for z in (3, 7):
        piece.box(1, 6, z, 7, 6, z, "stripped_spruce_wood", axis="x")
        for x in (2, 6):
            piece.block(x, 5, z, "chain", axis="y", waterlogged="false")
            piece.block(x, 4, z, "lantern", hanging="true", waterlogged="false")

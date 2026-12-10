"""The squad hall, with a stone floor and a hearth between the two stations."""

from ._woodwork import opening, pendant, shell

SIZE = (21, 8, 25)


def build(piece):
    shell(piece, floor="stone_bricks")
    piece.box(1, 0, 1, 19, 0, 23, "polished_andesite")
    piece.box(2, 0, 2, 18, 0, 22, "smooth_stone")
    for z in (4, 12, 19):
        opening(piece, 0, z, "z")
    opening(piece, 20, 18, "z")
    for x in (0, 20):
        for z in (2, 9, 16, 23):
            piece.box(x, 3, z, x, 5, z, "stripped_spruce_wood", axis="y")

    fireplace(piece)
    for x, flower in ((1, "potted_flowering_azalea_bush"), (16, "potted_dandelion")):
        bookcase(piece, x, flower)
    for x, station in ((5, "lectern"), (15, "lodestone")):
        piece.box(x - 2, 1, 4, x + 2, 1, 4, "stripped_spruce_wood", axis="x")
        piece.box(x - 2, 2, 4, x + 2, 2, 4, "spruce_slab", type="bottom")
        properties = {"facing": "south", "has_book": "false", "powered": "false"} if station == "lectern" else {}
        piece.block(x, 2, 4, station, **properties)
        if station == "lectern":
            piece.sign(x, 1, 5, "[x] ----", "[ ] ----", preserve_text=True, previous_title="quest.craftov.board")
        else:
            piece.sign(x, 1, 5, "+------+", "--->   |", preserve_text=True, previous_title="deployment.craftov.title")

    piece.box(7, 1, 8, 13, 1, 16, "brown_carpet")
    piece.box(8, 1, 9, 12, 1, 15, "red_carpet")
    for z in (10, 14):
        piece.box(9, 1, z, 11, 1, z, "orange_carpet")
    piece.block(10, 1, 12, "orange_carpet")

    seating(piece, 1, 8, 10, "west", "green_carpet")
    seating(piece, 19, 8, 12, "east", "green_carpet")
    seating(piece, 19, 14, 16, "east", "brown_carpet")
    piece.block(19, 1, 13, "stripped_spruce_wood", axis="y")
    piece.block(19, 2, 13, "potted_fern")
    for x in (5, 15):
        piece.block(x, 1, 23, "chiseled_stone_bricks")
        piece.block(x, 2, 23, "potted_azalea_bush")
    piece.block(10, 0, 20, "chiseled_stone_bricks")

    for z, fixtures in (
        (2, ((5, 4), (15, 4))),
        (7, ((2, 3), (10, 3), (18, 3))),
        (12, ((4, 3), (16, 3))),
        (17, ((2, 3), (10, 3), (18, 3))),
        (22, ((4, 3), (10, 4), (16, 3))),
    ):
        piece.box(1, 7, z, 19, 7, z, "stripped_spruce_wood", axis="x")
        for x, y in fixtures:
            pendant(piece, x, y, z)


def fireplace(piece):
    piece.box(8, 1, 0, 12, 5, 0, "stone_bricks")
    piece.box(8, 0, 1, 12, 0, 3, "stone_bricks")
    for x in (8, 12):
        piece.box(x, 1, 1, x, 3, 2, "stone_bricks")
        piece.block(x, 2, 2, "chiseled_stone_bricks")
    piece.block(10, 1, 1, "campfire", facing="south", lit="true", signal_fire="false", waterlogged="false")
    for x in (9, 11):
        piece.block(x, 1, 1, "dark_oak_log", axis="x")
    piece.box(9, 1, 2, 11, 2, 2, "iron_bars", east="true", west="true", waterlogged="false")
    piece.box(8, 3, 2, 12, 3, 2, "stone_brick_stairs", facing="north", half="top", shape="straight")
    piece.box(9, 3, 1, 11, 6, 1, "stone_bricks")
    piece.block(10, 5, 1, "chiseled_stone_bricks")


def bookcase(piece, x, flower):
    piece.box(x, 1, 1, x + 3, 1, 1, "spruce_planks")
    for post in (x, x + 3):
        piece.box(post, 2, 1, post, 4, 1, "stripped_spruce_wood", axis="y")
    piece.box(x + 1, 2, 1, x + 2, 4, 1, "bookshelf")
    piece.box(x + 1, 5, 1, x + 2, 5, 1, "spruce_slab", type="bottom")
    piece.block(x + 1, 4, 1, "spruce_planks")
    piece.block(x + 1, 5, 1, flower)


def seating(piece, x, z1, z2, facing, carpet):
    step = 1 if facing == "west" else -1
    piece.box(x, 1, z1, x, 1, z2, "spruce_stairs", facing=facing, half="bottom", shape="straight")
    piece.box(x + step, 1, z1, x + step, 1, z2, carpet)

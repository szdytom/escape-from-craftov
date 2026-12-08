"""Basement dungeon exhibit with a glass-separated observation gallery."""

from frostfield_lab_materials import BASE, CEILING_Y, CLEAR

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)

BRICKS = "stone_bricks"
MOSSY_BRICKS = "mossy_stone_bricks"
COBBLE = "cobblestone"
MOSSY_COBBLE = "mossy_cobblestone"


def build(piece):
    piece.box(0, 0, 0, 8, 0, 3, "smooth_stone")
    piece.box(0, 0, 3, 8, 0, 3, BASE)
    piece.box(0, 0, 4, 8, 0, 8, MOSSY_COBBLE)
    for x, z in ((1, 4), (2, 5), (3, 4), (3, 6), (4, 5), (4, 6),
                 (5, 5), (6, 4), (6, 7), (7, 6)):
        piece.block(x, 0, z, COBBLE)

    for x in (0, 8):
        piece.box(x, 1, 0, x, CEILING_Y - 1, 3, "deepslate_bricks")
        piece.box(x, 1, 4, x, CEILING_Y - 1, 8, MOSSY_BRICKS)
    piece.box(1, 1, 0, 2, CEILING_Y - 1, 0, "deepslate_bricks")
    piece.box(6, 1, 0, 7, CEILING_Y - 1, 0, "deepslate_bricks")
    piece.box(3, 4, 0, 5, CEILING_Y - 1, 0, BASE)
    piece.box(1, 1, 8, 7, CEILING_Y - 1, 8, MOSSY_BRICKS)
    piece.box(0, CEILING_Y, 0, 8, CEILING_Y, 3, "deepslate_tiles")
    piece.box(0, CEILING_Y, 4, 8, CEILING_Y, 8, BRICKS)

    observation_gallery(piece)
    dungeon(piece)

    for x, z in ((3, 1), (6, 1), (2, 6), (6, 5)):
        piece.box(x, 6, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, 5, z, "lantern", hanging="true")

    return ((6, 1, 1),)


def observation_gallery(piece):
    piece.box(1, 1, 3, 7, 5, 3, BASE)
    piece.box(1, 6, 3, 7, CEILING_Y - 1, 3, "deepslate_bricks")
    piece.box(2, 2, 3, 6, 4, 3, "glass")

    # The east pier contains the service door, with a release on each side.
    for y, half in ((1, "lower"), (2, "upper")):
        piece.block(7, y, 3, "iron_door", facing="north", hinge="right", half=half)
    for z in (2, 4):
        piece.block(7, 2, z, "stone_button", face="wall", facing="west")

    # Both covers leave the one-block-wide east aisle clear to the service door.
    for x, facing in ((1, "east"), (6, "west")):
        piece.block(x, 1, 2, "deepslate_tiles")
        piece.block(x, 2, 2, "observer", facing=facing)
    for x in (2, 5):
        piece.block(x, 1, 1, "polished_deepslate_stairs", facing="north", half="bottom")


def dungeon(piece):
    for x, y, z in ((0, 2, 4), (0, 4, 5), (0, 3, 6), (0, 2, 7), (8, 3, 4),
                    (8, 2, 5), (8, 4, 7), (1, 2, 8), (2, 3, 8), (3, 1, 8),
                    (4, 3, 8), (4, 4, 8), (6, 2, 8), (7, 4, 8),
                    (0, 6, 5), (0, 8, 7), (8, 6, 6), (8, 8, 4), (2, 7, 8), (5, 8, 8)):
        piece.block(x, y, z, BRICKS)
    for x, y, z in ((0, 3, 5), (8, 2, 6), (2, 2, 8), (5, 3, 8), (7, 2, 8), (6, 6, 8)):
        piece.block(x, y, z, "cracked_stone_bricks")

    piece.block(4, 1, 5, "spawner", {
        "id": (8, "minecraft:mob_spawner"),
        "SpawnData": (10, {"entity": (10, {"id": (8, "minecraft:zombie")})}),
    })
    piece.block(6, 1, 7, "chest", facing="north", type="single")
    for x, y, z in ((1, 1, 7), (1, 2, 7), (2, 3, 7), (2, 4, 7),
                    (7, 3, 5), (7, 2, 7), (7, 3, 6)):
        piece.block(x, y, z, "cobweb")

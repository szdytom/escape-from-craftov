"""Windowless 1×2 ritual chamber with a north entrance and a raised altar."""

from frostfield_lab_materials import BLACK, CEILING_Y, CLEAR
from frostfield_sentries import SOUTH

SIZE = (CLEAR, CEILING_Y + 1, 2 * CLEAR + 1)
SENTRY_MOUNTS = ((6, CEILING_Y - 1, 2, SOUTH),)

TILES = "deepslate_tiles"
TRIM = "polished_blackstone"
WALL = "polished_blackstone_bricks"
BONE = "bone_block"


def build(piece):
    piece.box(0, 0, 0, 8, 0, 18, BLACK)
    piece.box(1, 0, 0, 7, 0, 17, TILES)
    piece.box(3, 0, 0, 5, 0, 15, "purple_terracotta")
    for z in (3, 8, 13):
        piece.box(1, 0, z, 7, 0, z, TRIM)
        for x in (2, 6):
            piece.block(x, 0, z, "chiseled_polished_blackstone")
        piece.block(4, 0, z, "purple_glazed_terracotta", facing="north")
    for x in (1, 7):
        piece.box(x, 0, 15, x, 0, 18, "soul_soil")

    wall_lining(piece)
    for z in (5, 10):
        piece.box(3, 1, z, 5, 2, z, TILES)
        for x in (3, 5):
            piece.block(x, 1, z, TRIM)
            piece.box(x, 2, z, x, 3, z, BONE, axis="y")
        piece.block(4, 2, z, "chiseled_polished_blackstone")
        piece.block(4, 3, z, BONE, axis="x")
    piece.box(5, 1, 11, 5, 2, 11, TILES)

    altar(piece)
    ceiling_lighting(piece)
    return ((7, 1, 9), (1, 1, 12))


def wall_lining(piece):
    for x in (0, 8):
        piece.box(x, 1, 0, x, 9, 18, WALL)
        piece.box(x, 1, 1, x, 1, 17, TRIM)
        piece.box(x, 6, 1, x, 6, 17, "red_nether_bricks")
        piece.box(x, 9, 1, x, 9, 17, "nether_bricks")
        for z in (3, 8, 13, 17):
            piece.box(x, 2, z, x, 5, z, "sculk")
            piece.box(x, 1, z - 1, x, 9, z - 1, "polished_basalt", axis="y")
            piece.block(x, 6, z - 1, "chiseled_polished_blackstone")

    piece.box(1, 1, 0, 2, 9, 0, WALL)
    piece.box(6, 1, 0, 7, 9, 0, WALL)
    piece.box(3, 4, 0, 5, 9, 0, WALL)
    piece.box(2, 4, 0, 6, 4, 0, "red_nether_bricks")
    piece.block(4, 4, 0, "chiseled_polished_blackstone")
    piece.box(1, 1, 18, 7, 9, 18, WALL)
    piece.box(1, 7, 18, 7, 7, 18, "red_nether_bricks")
    piece.box(3, 8, 18, 5, 8, 18, "sculk")


def altar(piece):
    piece.box(2, 1, 15, 6, 1, 18, TRIM)
    piece.box(3, 1, 14, 5, 1, 14, "polished_blackstone_stairs", facing=SOUTH, half="bottom")
    piece.box(3, 2, 16, 5, 2, 17, TILES)
    piece.block(4, 2, 16, "chiseled_polished_blackstone")
    piece.block(4, 2, 17, "soul_soil")
    piece.block(4, 3, 17, "soul_campfire", {"id": (8, "minecraft:campfire")}, facing="north", lit="true")

    piece.box(3, 6, 18, 5, 6, 18, BONE, axis="x")
    for x, rotation in ((2, "1"), (6, "15")):
        piece.box(x, 3, 18, x, 5, 18, BONE, axis="y")
        piece.block(x, 2, 16, "chiseled_polished_blackstone")
        piece.block(x, 3, 16, "skeleton_skull", {"id": (8, "minecraft:skull")}, rotation=rotation)

    piece.box(3, 4, 18, 5, 5, 18, "amethyst_block")
    piece.block(4, 5, 18, "gold_block")
    piece.block(4, 5, 17, "amethyst_cluster", facing="north")


def ceiling_lighting(piece):
    # Lower the pendants to reach the floor and keep the upper walls lit.
    for z in (2, 7, 12, 16):
        piece.box(4, 6, z, 4, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(4, 5, z, "lantern", hanging="true")
    for x in (1, 7):
        piece.box(x, 5, 17, x, CEILING_Y - 1, 17, "chain", axis="y")
        piece.block(x, 4, 17, "soul_lantern", hanging="true")

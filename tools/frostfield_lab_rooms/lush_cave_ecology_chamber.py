"""Window-side 1×2 section of a lush cave with stepped clay pools."""

from frostfield_lab_materials import BASE, CEILING_Y, CLEAR, GRAY, PAVE
from frostfield_sentries import EAST, WEST

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((2, CEILING_Y - 1, 6, EAST), (16, CEILING_Y - 1, 7, WEST))

MOSS = "moss_block"
CLAY = "clay"
TUFF = "tuff"
ROOTS = "rooted_dirt"
COPPER = "waxed_oxidized_cut_copper"

# Each shelf alternates exposed clay with shallow, irregular pockets of water.
WEST_LOW = ((5, 4), (4, 5), (5, 5), (6, 5))
WEST_HIGH = ((2, 2), (3, 2), (2, 3), (3, 3), (4, 3), (2, 4), (3, 4))
EAST_LOW = ((14, 3), (15, 3), (16, 3), (13, 4), (14, 4), (15, 4), (16, 4),
            (12, 5), (13, 5), (14, 5), (15, 5))


def build(piece):
    piece.box(0, 0, 0, 18, 0, 8, "andesite")
    for x0, z0, x1, z1, material in (
        (0, 0, 5, 6, TUFF), (1, 1, 5, 4, MOSS), (2, 6, 6, 6, MOSS),
        (6, 1, 11, 2, "gravel"), (6, 3, 9, 4, TUFF), (8, 4, 10, 5, MOSS),
        (10, 3, 13, 6, TUFF), (11, 2, 12, 4, "gravel"),
        (13, 0, 18, 6, TUFF), (14, 2, 18, 5, MOSS), (16, 6, 18, 6, MOSS),
    ):
        piece.box(x0, 0, z0, x1, 0, z1, material)

    rock_faces(piece)
    clay_pool(piece, 1, WEST_LOW)
    clay_pool(piece, 1, EAST_LOW)
    clay_pool(piece, 2, WEST_HIGH)
    pool_vegetation(piece)
    cave_roof(piece)
    observation_walk(piece)
    lighting(piece)

    return tuple((x, 1, 8) for x in (1, 4, 7, 11, 14, 17))


def rock_faces(piece):
    # Thick stone against the lab shell anchors the cave. The center outcrop screens the windows
    # from the threshold and leaves dry routes around both ends.
    for x0, z0, x1, z1, height, material in (
        (0, 0, 4, 0, 9, TUFF), (5, 0, 6, 0, 6, TUFF),
        (0, 1, 0, 4, 8, TUFF), (0, 5, 0, 6, 3, TUFF),
        (1, 0, 1, 2, 5, "stone"), (1, 3, 1, 4, 3, TUFF),
        (2, 1, 3, 1, 3, "stone"), (4, 1, 4, 1, 3, TUFF), (5, 1, 5, 1, 2, ROOTS),
        (8, 2, 10, 2, 3, TUFF), (9, 3, 9, 3, 2, "mossy_cobblestone"),
        (9, 2, 9, 2, 4, "stone"),
        (13, 0, 18, 0, 9, TUFF), (18, 1, 18, 3, 8, TUFF),
        (18, 4, 18, 5, 4, "stone"), (18, 6, 18, 6, 2, TUFF),
        (17, 1, 17, 3, 5, "stone"), (17, 4, 17, 5, 2, TUFF),
        (14, 1, 16, 1, 5, "stone"), (14, 2, 15, 2, 3, TUFF),
        (13, 1, 13, 2, 2, MOSS), (16, 2, 16, 2, 2, MOSS),
    ):
        piece.box(x0, 1, z0, x1, height, z1, material)

    for x, y, z, material in (
        (0, 5, 3, MOSS), (0, 5, 4, MOSS), (0, 4, 5, MOSS), (1, 4, 3, MOSS),
        (2, 4, 1, MOSS), (3, 3, 1, MOSS), (4, 3, 1, ROOTS), (5, 3, 1, MOSS),
        (1, 5, 2, MOSS), (9, 2, 3, MOSS), (8, 3, 2, MOSS), (9, 4, 2, MOSS), (10, 3, 2, ROOTS),
        (14, 3, 2, MOSS), (15, 3, 2, MOSS), (16, 4, 1, ROOTS), (17, 4, 2, MOSS),
        (17, 4, 3, MOSS), (17, 2, 4, MOSS), (18, 4, 5, MOSS),
    ):
        piece.block(x, y, z, material)
    for x, y, z, plant in (
        (1, 5, 3, "fern"), (2, 5, 1, "flowering_azalea"), (8, 4, 2, "fern"),
        (10, 4, 2, "moss_carpet"), (9, 5, 2, "flowering_azalea"),
        (13, 3, 1, "azalea"), (14, 4, 2, "fern"), (17, 3, 4, "flowering_azalea"),
        (18, 5, 5, "moss_carpet"),
    ):
        piece.block(x, y, z, plant)


def clay_pool(piece, level, cells):
    wet = set(cells)
    banks = {(x + dx, z + dz) for x, z in wet for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))} - wet
    for x, z in sorted(banks):
        # Keep existing ledges and vegetation where a solid rock face already holds water.
        if (x, level, z) not in piece.blocks:
            piece.box(x, 1, z, x, level - 1, z, TUFF)
            piece.block(x, level, z, CLAY)
    for x, z in cells:
        piece.block(x, level - 1, z, CLAY)
        piece.block(x, level, z, "water", level="0")


def pool_vegetation(piece):
    for x, y, z, facing in ((2, 2, 2, EAST), (6, 1, 5, WEST), (16, 1, 4, "south")):
        piece.block(x, y, z, "small_dripleaf", facing=facing, half="lower", waterlogged="true")
        piece.block(x, y + 1, z, "small_dripleaf", facing=facing, half="upper")
    for x, y, z, height, facing in (
        (4, 2, 3, 2, "south"), (3, 2, 4, 1, EAST), (5, 1, 4, 2, WEST),
        (14, 1, 3, 3, "south"), (13, 1, 4, 2, WEST), (15, 1, 5, 2, EAST),
    ):
        tip = y + height - 1
        for stem_y in range(y, tip):
            piece.block(x, stem_y, z, "big_dripleaf_stem", facing=facing,
                        waterlogged="true" if stem_y == y else "false")
        piece.block(x, tip, z, "big_dripleaf", facing=facing, waterlogged="true" if height == 1 else "false")

    for x, y, z, block, plant in (
        (2, 2, 5, MOSS, "azalea"), (3, 2, 5, MOSS, "moss_carpet"), (1, 2, 4, TUFF, None),
        (5, 2, 3, CLAY, "moss_carpet"), (6, 1, 6, MOSS, "moss_carpet"),
        (4, 1, 6, MOSS, "moss_carpet"), (7, 1, 5, MOSS, "fern"),
        (12, 1, 4, MOSS, "moss_carpet"), (13, 1, 6, MOSS, "azalea"),
        (15, 1, 6, MOSS, "moss_carpet"), (16, 1, 5, MOSS, "fern"),
        (16, 0, 6, MOSS, "short_grass"), (17, 0, 6, MOSS, "moss_carpet"),
        (1, 0, 6, MOSS, "short_grass"), (11, 0, 2, MOSS, "moss_carpet"),
    ):
        piece.block(x, y, z, block)
        if plant:
            piece.block(x, y + 1, z, plant)


def cave_roof(piece):
    # Overhangs grow out of the side walls and step back to the main ceiling.
    for x0, z0, x1, z1, bottom in (
        (0, 0, 6, 1, 8), (0, 1, 2, 3, 7), (1, 2, 4, 2, 8), (3, 3, 4, 3, 8),
        (6, 0, 12, 0, 7), (7, 1, 11, 1, 8), (8, 2, 10, 2, 8), (9, 3, 9, 4, 9),
        (12, 0, 18, 1, 8), (15, 1, 18, 3, 7), (14, 2, 14, 3, 8),
        (16, 4, 18, 4, 8), (17, 5, 18, 5, 9),
    ):
        piece.box(x0, bottom, z0, x1, CEILING_Y - 1, z1, TUFF)

    for x, y, z, length in (
        (0, 7, 5, 3), (2, 7, 3, 3), (4, 8, 3, 3), (5, 8, 1, 4),
        (7, 8, 1, 3), (8, 8, 2, 2), (9, 9, 4, 4), (11, 8, 1, 3),
        (14, 8, 3, 3), (16, 8, 4, 4), (17, 9, 5, 4), (18, 8, 4, 2),
    ):
        piece.box(x, y, z, x, CEILING_Y - 1, z, TUFF)
        piece.block(x, y, z, MOSS)
        for i in range(1, length + 1):
            tip = i == length
            piece.block(x, y - i, z, "cave_vines" if tip else "cave_vines_plant",
                        berries="true" if tip else "false", **({"age": "25"} if tip else {}))

    for x, y, z, block in (
        (1, 6, 3, "spore_blossom"), (3, 7, 2, "hanging_roots"),
        (6, 6, 0, "hanging_roots"), (9, 7, 2, "spore_blossom"),
        (12, 7, 1, "hanging_roots"), (15, 6, 3, "spore_blossom"),
        (18, 8, 5, "hanging_roots"),
    ):
        piece.block(x, y + 1, z, ROOTS if block == "hanging_roots" else MOSS)
        piece.block(x, y, z, block)


def observation_walk(piece):
    # A two-block-deep window walk keeps the crate bays and glass clear of the cave footprint.
    piece.box(0, 0, 7, 18, 0, 7, PAVE)
    piece.box(0, 0, 8, 18, 0, 8, GRAY)
    for x in (1, 4, 7, 11, 14, 17):
        piece.block(x, 0, 8, BASE)
    for x in (0, 8, 10, 18):
        piece.block(x, 0, 7, COPPER)
    piece.box(8, 0, 0, 10, 0, 0, BASE)
    piece.box(8, 0, 7, 10, 0, 8, PAVE)
    piece.block(9, 0, 7, COPPER)


def lighting(piece):
    # The vines bring light down to the pool edges. Pendants cover the dry walk and the high recess.
    for x, y, z, top in ((2, 5, 7, 9), (7, 5, 7, 9), (12, 5, 7, 9), (17, 5, 7, 9),
                         (9, 4, 0, 6), (5, 7, 4, 9)):
        piece.box(x, y + 1, z, x, top, z, "chain", axis="y")
        piece.block(x, y, z, "lantern", hanging="true")

"""Wooden shell and shared thresholds for adjoining base rooms."""


def shell(piece, floor="oak_planks"):
    width, height, depth = piece.size
    right, back = width - 1, depth - 1
    ceiling = height - 1
    piece.box(0, 0, 0, right, 0, back, floor)
    piece.box(0, ceiling, 0, right, ceiling, back, "birch_planks")
    for y in range(1, ceiling):
        boards = "spruce_planks" if y <= 2 else "birch_planks"
        trim = y == ceiling - 1
        block = "stripped_spruce_wood" if trim else boards
        for x in (0, right):
            piece.box(x, y, 0, x, y, back, block, **({"axis": "z"} if trim else {}))
        for z in (0, back):
            piece.box(1, y, z, right - 1, y, z, block, **({"axis": "x"} if trim else {}))


def opening(piece, x, z, axis):
    dx, dz = (1, 0) if axis == "x" else (0, 1)
    for offset in range(3):
        col, row = x + offset * dx, z + offset * dz
        piece.block(col, 0, row, "stone_bricks")
        piece.box(col, 1, row, col, 3, row, "air")
    for offset in (-1, 3):
        col, row = x + offset * dx, z + offset * dz
        piece.box(col, 1, row, col, 3, row, "stripped_spruce_wood", axis="y")
    piece.box(x - dx, 4, z - dz, x + 3 * dx, 4, z + 3 * dz, "stripped_spruce_wood", axis=axis)


def pendant(piece, x, y, z):
    piece.box(x, y + 1, z, x, piece.size[1] - 2, z, "chain", axis="y", waterlogged="false")
    piece.block(x, y, z, "lantern", hanging="true", waterlogged="false")

"""Reusable empty laboratory construction pieces, with panels facing north."""

from frostfield_lab_materials import (
    BASE, BLACK, CEILING, CEILING_Y, CLEAR, COPPER_LIGHT, GRAY, PANE, PAVE, PITCH,
    QUARTZ, WHITE, WHITE_SLAB, WHITE_STAIRS, YELLOW,
)


def build_laboratory_pieces(world, structure):
    def save(name, piece):
        world[f"data/craftov/structure/snow/facility/lab/{name}.nbt"] = piece.encode()

    for width in (1, 2, 4, 8, 16):
        for depth in (1, 2, 4, 8, 16):
            suffix = f"_{width}_{depth}"
            for name, cap in (("deck", WHITE), ("roof_deck", QUARTZ)):
                piece = structure(width, PITCH + 1, depth)
                piece.box(0, 0, 0, width - 1, 0, depth - 1, WHITE)
                piece.box(0, 1, 0, width - 1, CLEAR, depth - 1, "air")
                piece.box(0, CEILING_Y, 0, width - 1, CEILING_Y, depth - 1, CEILING)
                piece.box(0, PITCH, 0, width - 1, PITCH, depth - 1, cap)
                save(name + suffix, piece)

            for name, material in (("snow", "snow_block"), ("paving", PAVE)):
                piece = structure(width, 4 if name == "paving" else 1, depth)
                piece.box(0, 0, 0, width - 1, 0, depth - 1, material)
                if name == "paving":
                    piece.box(0, 1, 0, width - 1, 3, depth - 1, "air")
                save(name + suffix, piece)

    for length in (1, 9, 19):
        piece = structure(length, PITCH, 1)
        piece.box(0, 1, 0, length - 1, CLEAR, 0, WHITE)
        piece.box(0, 1, 0, length - 1, 1, 0, BLACK)
        piece.box(0, 2, 0, length - 1, 2, 0, YELLOW)
        save(f"partition_{length}", piece)

    piece = structure(3, 5, 1)
    piece.box(0, 0, 0, 2, 0, 0, WHITE)
    piece.box(0, 1, 0, 2, 3, 0, "air")
    piece.box(0, 4, 0, 2, 4, 0, YELLOW)
    save("door", piece)

    for length in range(1, 17):
        for floor in ("ground", "upper", "pavilion"):
            for style in (("glass", "slots", "fins") if length >= 5 else ("solid",)):
                piece = structure(length, PITCH + 1, 3)
                facade(piece, length, floor, style)
                save(f"{floor}_{style}_{length}", piece)
        for special in ("bridge", "bridge_solid", "entry", "retaining"):
            piece = structure(length, PITCH + 1, 3)
            facade(piece, length, "bridge" if special == "bridge_solid" else special,
                   "solid" if special == "bridge_solid" else "glass")
            save(f"{special}_{length}", piece)

    for name, rise in (("column", PITCH * 2), ("pavilion_column", PITCH)):
        ground = name == "column"
        front = 1 if ground else 0
        piece = structure(1, rise + 1, front + 3)
        piece.box(0, 0, front, 0, 1, front + 2, WHITE if ground else BLACK)
        piece.box(0, 2, front, 0, rise - 1, front + 2, WHITE)
        piece.box(0, rise, front, 0, rise, front + 2, QUARTZ)
        if ground:
            plinth(piece, 0, 0)
        save(name, piece)

    for name, rise, material in (("corner", PITCH, WHITE),
                                 ("corner_double", PITCH * 2, WHITE), ("retaining_corner", CEILING_Y, BASE)):
        piece = structure(1, rise + 1, 1)
        piece.box(0, 0, 0, 0, rise, 0, material)
        save(name, piece)

    piece = structure(1, 2, 1)
    plinth(piece, 0, 0)
    save("plinth", piece)

    for name, material, states in (
        ("glowstone", "glowstone", {}),
        ("copper_light", COPPER_LIGHT, {"lit": "true"}),
    ):
        piece = structure(1, 1, 1)
        piece.block(0, 0, 0, material, **states)
        save(name, piece)

    piece = structure(2, 1, 1)
    piece.box(0, 0, 0, 1, 0, 0, "sea_lantern")
    save("ceiling_pair", piece)

    for length in (1, 2, 4, 8, 16):
        piece = structure(length, 3, 1)
        piece.box(0, 0, 0, length - 1, 0, 0, QUARTZ)
        piece.box(0, 1, 0, length - 1, 1, 0, WHITE)
        piece.box(0, 2, 0, length - 1, 2, 0, "smooth_quartz_slab")
        save(f"roof_edge_{length}", piece)

    piece = structure(11, 1, 7)
    piece.box(0, 0, 0, 10, 0, 6, BASE)
    piece.box(1, 0, 1, 9, 0, 5, "snow_block")
    piece.box(4, 0, 2, 6, 0, 4, "dirt")
    save("planter", piece)

    piece = structure(9, PITCH + 4, 9)
    stairs(piece)
    save("stair", piece)
    piece = structure(9, PITCH + 4, 9)
    spiral(piece)
    save("spiral", piece)

    def save_stair_lights(name, width, depth, *, ceiling, floor, under_tread=()):
        piece = structure(width, CEILING_Y + 1, depth)
        for x, z in ceiling:
            piece.block(x, CEILING_Y, z, "sea_lantern")
        for x, y, z in under_tread:
            piece.block(x, y, z, "sea_lantern")
        for x, z in floor:
            piece.block(x, 0, z, "glowstone")
        save(name + "_lights", piece)

    # Use the room corner as the origin, including the space beside the centered flight.
    # Ceiling and soffit lights reach the high walls and steps. Floor lights cover their shadows.
    save_stair_lights("main_stair", 9, 19,
                      ceiling=((0, 1), (0, 18), (4, 7), (8, 1), (8, 18)),
                      under_tread=((2, 8, 11), (7, 4, 6), (7, 4, 11)),
                      floor=((0, 6), (0, 13), (4, 0), (5, 18)))
    save_stair_lights("main_landing", 9, 19,
                      ceiling=((0, 1), (0, 11), (0, 15), (5, 18), (8, 1), (8, 11)),
                      floor=((0, 6), (2, 18), (3, 13), (4, 0), (8, 6), (8, 16)))
    save_stair_lights("upper_stair", 19, 9,
                      ceiling=((0, 8), (2, 0), (10, 5), (18, 0), (18, 8)),
                      under_tread=((8, 2, 1), (8, 7, 5), (11, 4, 1), (12, 4, 6)),
                      floor=((0, 3), (4, 8), (17, 4)))
    save_stair_lights("upper_landing", 19, 9,
                      ceiling=((0, 6), (4, 0), (7, 8), (8, 0), (16, 8), (18, 0)),
                      floor=((0, 1), (3, 8), (8, 1), (11, 8), (13, 0), (18, 5)))
    save_stair_lights("spiral_stair", 9, 9,
                      ceiling=((0, 2), (5, 5), (6, 0)),
                      under_tread=((3, 2, 2), (6, 8, 8)),
                      floor=((0, 7), (8, 3)))
    save_stair_lights("spiral_landing", 9, 9,
                      ceiling=((0, 4), (0, 6), (6, 0), (8, 8)),
                      floor=((1, 0), (3, 8), (8, 3)))


def plinth(piece, end, z):
    piece.box(0, 0, z, end, 0, z, BASE)
    piece.box(0, 1, z, end, 1, z, "polished_deepslate_slab")


def sill(piece, start, end):
    piece.box(start, 2, 1, end, 2, 1, WHITE_SLAB, type="bottom")


def soffit(piece, end, y, z):
    piece.box(0, y, z, end, y, z, WHITE_STAIRS, facing="south", half="top")


def facade(piece, length, floor, style):
    end = length - 1
    if floor == "retaining":
        piece.box(0, 0, 2, end, CEILING_Y, 2, BASE)
        return
    piece.box(0, PITCH, 1, end, PITCH, 2, QUARTZ)
    if floor in ("upper", "pavilion"):
        soffit(piece, end, PITCH, 1)
    if floor == "entry":
        piece.box(0, 0, 2, end, 0, 2, WHITE)
        piece.box(0, 1, 2, end, 4, 2, "air")
        piece.box(0, 5, 0, end, 6, 2, WHITE)
        soffit(piece, end, 5, 0)
        piece.box(0, 6, 0, end, 6, 0, GRAY)
        piece.box(0, 7, 0, end, 7, 1, WHITE_SLAB, type="bottom")
        piece.box(0, 7, 2, end, CEILING_Y, 2, WHITE)
        return
    piece.box(0, 0, 2, end, 1, 2, WHITE)
    if floor == "ground":
        plinth(piece, end, 1)
    piece.box(0, 2, 2, end, CEILING_Y, 2, WHITE)
    if style == "glass":
        piece.box(0, 2, 2, end, 7, 2, PANE, east="true", west="true")
        piece.box(0, 8, 2, end, 8, 2, BLACK)
        if floor != "bridge":
            sill(piece, 0, end)
            soffit(piece, end, 8, 1)
    elif style == "slots":
        if length < 7:
            piece.box(1, 2, 2, end - 1, 8, 2, PANE, east="true", west="true")
            sill(piece, 1, end - 1)
        else:
            window = max(2, (length - 2) // 3)
            for x in (1, end - window):
                piece.box(x, 2, 2, x + window - 1, 8, 2, PANE, east="true", west="true")
                sill(piece, x, x + window - 1)
    elif style == "fins":
        if floor != "ground":
            piece.box(0, 1, 2, end, 1, 2, BLACK)
        piece.box(0, 2, 2, end, 8, 2, BLACK)
        piece.box(1, 2, 2, end - 1, 7, 2, PANE, east="true", west="true")
        piece.box(1, 8, 2, end - 1, 8, 2, GRAY)
        sill(piece, 1, end - 1)
        ribs = (0, end) if length < 7 else range(end // 2, length // 2 + 1)
        for x in ribs:
            piece.block(x, 1, 1, BASE if floor == "ground" else WHITE)
            piece.box(x, 2, 1, x, CEILING_Y, 2, WHITE)


def tread(piece, x, y, z, direction=None):
    if direction is None:
        piece.block(x, y, z, QUARTZ)
    else:
        piece.block(x, y, z, "quartz_stairs", facing=direction)
    piece.box(x, y + 1, z, x, y + 3, z, "air")
    piece.block(x, y - 1, z, BLACK)


def landing_rail(piece, positions):
    for x, z in sorted(positions):
        connections = {
            facing: str((x + dx, z + dz) in positions).lower()
            for facing, dx, dz in (("north", 0, -1), ("east", 1, 0), ("south", 0, 1), ("west", -1, 0))
        }
        piece.block(x, PITCH + 1, z, "iron_bars", **connections)


def stairs(piece):
    for step in range(1, 6):
        for z in (1, 2):
            tread(piece, step, step, z, "east")
    for x in (6, 7):
        for z in range(1, 7):
            tread(piece, x, 5, z)
    for step in range(1, PITCH - 5 + 1):
        for z in (5, 6):
            tread(piece, 6 - step, 5 + step, z, "west")
    piece.box(2, 1, 3, 4, PITCH, 4, YELLOW)
    # The landing is at the west end. Guard both sides and the deep end of the opening.
    landing_rail(piece, {(x, z) for x in range(1, 5) for z in (4, 7)} | {(4, 5), (4, 6)})


def spiral(piece):
    for x in (1, 2):
        tread(piece, x, 1, 3, "north")
        tread(piece, x, 2, 2, "north")
        tread(piece, x, 2, 1)
    for x in range(3, 6):
        for z in (1, 2):
            tread(piece, x, x, z, "east")
    for x in (6, 7):
        for z in (1, 2):
            tread(piece, x, 5, z)
        for z in range(3, 7):
            tread(piece, x, z + 3, z, "south")
        for z in (7, 8):
            tread(piece, x, 9, z)
    for step in range(1, PITCH - 9 + 1):
        for z in (7, 8):
            tread(piece, 6 - step, 9 + step, z, "west")
    piece.box(3, 1, 3, 4, PITCH, 4, YELLOW)
    landing_rail(piece, {(x, 4) for x in range(5, 9)} | {(5, 5), (5, 6)} | {(8, z) for z in range(5, 9)})

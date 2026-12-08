"""Reusable empty laboratory construction pieces, with panels facing north."""

from frostfield_sentries import EAST, NORTH, SOUTH, WEST, sentry_mounts

CLEAR = 9
CEILING_Y = CLEAR + 1
DINING_CEILING_Y = CEILING_Y - 1
PITCH = CEILING_Y + 1
WHITE = "white_concrete"
WHITE_SLAB = "craftov:white_concrete_slab"
WHITE_STAIRS = "craftov:white_concrete_stairs"
BLACK = "black_concrete"
GRAY = "gray_concrete"
CEILING = "light_gray_concrete"
YELLOW = "yellow_concrete"
BASE = "polished_deepslate"
QUARTZ = "smooth_quartz"
PAVE = "polished_andesite"
PANE = "light_gray_stained_glass_pane"
COPPER_LIGHT = "waxed_copper_bulb"
CUT_COPPER = "waxed_weathered_cut_copper"
COPPER_GRATE = "waxed_weathered_copper_grate"
DINING_PAINTINGS = (
    {"pos": (0, 5, 6), "facing": EAST, "variant": "minecraft:cotan"},
    {"pos": (18, 5, 10), "facing": WEST, "variant": "minecraft:bouquet"},
)


def build_laboratory_pieces(world, structure, encode_json):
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

    loot, sentries = {}, {}
    rooms = (
        ("small_library", CLEAR, CEILING_Y + 1, small_library, ((6, CEILING_Y - 1, 2, WEST),)),
        ("window_library", CLEAR, CEILING_Y + 1, window_library, ((4, CEILING_Y - 1, 2, SOUTH),)),
        ("dining_hall", 2 * CLEAR + 1, DINING_CEILING_Y + 1, dining_hall, (
            (6, DINING_CEILING_Y - 1, 3, EAST), (13, DINING_CEILING_Y - 1, 8, WEST),
            (5, DINING_CEILING_Y - 1, 16, NORTH),
        )),
    )
    for name, width, height, furnish, mounts in rooms:
        piece = structure(width, height, width)
        loot[name] = furnish(piece)
        sentries[name] = sentry_mounts(piece, name, mounts, shared_ceiling={CEILING_Y: CEILING})
        save(f"rooms/{name}", piece)
    world["data/craftov/craftov/snow_lab_loot.json"] = encode_json(loot)
    world["data/craftov/craftov/snow_lab_paintings.json"] = encode_json({"dining_hall": DINING_PAINTINGS})
    return sentries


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


def small_library(piece):
    # The centered entrance is north. The shared shell supplies the walls and ceiling.
    shelf_start = 2
    piece.box(0, 0, 0, 8, 0, 8, WHITE)
    piece.box(2, 0, 2, 6, 0, 6, "oak_planks")
    piece.box(3, 0, 3, 5, 0, 6, "green_wool")

    for x in (0, 4, 8):
        piece.box(x, 1, 8, x, 7, 8, WHITE if x != 4 else "spruce_planks")
    for start in (1, 5):
        piece.box(start, 1, 8, start + 2, 1, 8, "stripped_spruce_wood", axis="x")
        piece.box(start, shelf_start, 8, start + 2, 7, 8, "bookshelf")
        piece.block(start + 1, shelf_start, 8, "chiseled_bookshelf", facing="north")
        piece.block(start + 1, 6, 8, "chiseled_bookshelf", facing="north")
    piece.box(0, 8, 8, 8, 8, 8, WHITE_SLAB, type="bottom")
    piece.box(4, 1, 7, 4, 7, 7, "ladder", facing="north")

    piece.box(8, 1, 2, 8, 1, 7, "spruce_planks")
    piece.box(8, shelf_start, 3, 8, 4, 6, "bookshelf")
    piece.box(8, shelf_start, 3, 8, shelf_start, 4, "chiseled_bookshelf", facing="west")
    piece.box(8, 5, 3, 8, 5, 6, WHITE_SLAB, type="bottom")
    for z in (2, 7):
        piece.block(8, 2, z, WHITE)
    piece.block(8, 3, 2, "potted_azalea_bush")
    piece.block(8, 3, 7, "lantern")

    for x, end in ((3, "west"), (5, "east")):
        piece.block(x, 1, 4, "spruce_stairs", facing=end, half="top")
        piece.block(x, 1, 5, "dark_oak_stairs", facing="south")
    piece.block(4, 1, 4, "spruce_slab", type="top")
    piece.block(4, 2, 4, "lantern")
    piece.block(1, 1, 6, "lectern", facing="north")
    library_chandelier(piece)

    return {"food": ((0, 1, 3),), "archive": ((8, 1, 1),)}


def library_chandelier(piece):
    piece.block(4, CEILING_Y, 4, CEILING)
    piece.box(4, 8, 4, 4, 9, 4, "dark_oak_fence")
    for x in range(2, 7):
        piece.block(x, 7, 4, "dark_oak_fence", east=str(x < 6).lower(), west=str(x > 2).lower())
    for x in (2, 4, 6):
        piece.block(x, 6, 4, "lantern", hanging="true")


def window_library(piece):
    # The north door opens onto an aisle between shelves, with the existing window to the south.
    piece.box(0, 0, 0, 8, 0, 8, WHITE)
    piece.box(1, 0, 6, 7, 0, 8, "oak_planks")
    piece.box(3, 0, 6, 5, 0, 7, "cyan_wool")

    for x, face in ((0, "east"), (8, "west")):
        piece.box(x, 1, 2, x, 5, 2, WHITE)
        piece.box(x, 1, 6, x, 5, 6, WHITE)
        piece.box(x, 1, 3, x, 1, 5, "stripped_oak_wood", axis="z")
        piece.box(x, 2, 3, x, 5, 5, "bookshelf")
        piece.block(x, 2, 4, "chiseled_bookshelf", facing=face)
        piece.box(x, 6, 2, x, 6, 6, WHITE_SLAB, type="bottom")

    for x, end in ((2, "west"), (6, "east")):
        piece.block(x, 1, 8, "oak_stairs", facing=end, half="top")
    piece.box(3, 1, 8, 5, 1, 8, "oak_slab", type="top")
    for x in (3, 5):
        piece.block(x, 1, 7, "spruce_stairs", facing="north")
    piece.block(2, 2, 8, "potted_fern")
    piece.block(6, 2, 8, "lantern")
    library_chandelier(piece)

    return {"food": ((0, 1, 1),), "archive": ((8, 1, 1),)}


def dining_hall(piece):
    # From the north door, the entry screen and tray return split traffic between the two aisles.
    piece.box(0, 0, 0, 18, 0, 18, WHITE)
    piece.box(1, 0, 0, 17, 0, 2, CEILING)
    piece.box(0, 0, 16, 18, 0, 18, CEILING)
    piece.box(7, 1, 2, 11, 2, 2, WHITE)
    piece.box(8, 2, 2, 10, 2, 2, GRAY)
    piece.box(7, 3, 2, 11, 3, 2, COPPER_GRATE)
    for x in (7, 11):
        piece.block(x, 3, 2, WHITE)
    piece.box(7, 4, 2, 11, 4, 2, WHITE_SLAB, type="bottom")

    piece.box(1, 1, 0, 3, 2, 0, WHITE)
    piece.box(1, 1, 1, 3, 1, 1, "oak_stairs", facing="north")
    piece.box(15, 1, 0, 17, 2, 0, WHITE)
    piece.box(15, 1, 1, 17, 1, 1, QUARTZ)
    piece.block(16, 1, 1, "cauldron")

    for first, rows in ((2, (4, 10)), (11, (5, 11))):
        last = first + 5
        piece.box(first, 0, 3, last, 0, 12, CEILING)
        piece.box(first, 0, 13, last, 0, 13, YELLOW)
        for z in rows:
            piece.block(first + 1, 1, z, "spruce_stairs", facing="west", half="top")
            piece.block(last - 1, 1, z, "spruce_stairs", facing="east", half="top")
            piece.box(first + 2, 1, z, last - 2, 1, z, "spruce_slab", type="top")
            for x in (first + 2, last - 2):
                piece.block(x, 1, z - 1, "oak_stairs", facing="north")
                piece.block(x, 1, z + 1, "oak_stairs", facing="south")

        divider = (rows[0] + rows[1]) // 2
        divider_start = first + (1 if first == 2 else 2)
        piece.box(divider_start, 1, divider, divider_start + 2, 1, divider, WHITE)
        piece.box(divider_start, 2, divider, divider_start + 2, 2, divider, GRAY)
        piece.box(divider_start, 3, divider, divider_start + 2, 3, divider, WHITE_SLAB, type="bottom")
        piece.box(first, 1, 15, last, 1, 15, QUARTZ)
        piece.box(first + 1, 2, 15, last - 1, 2, 15, PANE, east="true", west="true")
        outer, inner = (first, last) if first == 2 else (last, first)
        piece.box(outer, 1, 14, outer, 2, 15, WHITE)
        piece.box(outer, 2, 14, outer, 2, 15, GRAY)
        piece.block(outer, 3, 15, "lantern")
        piece.block(inner, 2, 15, "heavy_weighted_pressure_plate")

    piece.block(4, 2, 4, "white_candle", candles="2", lit="true")
    piece.block(14, 2, 5, "potted_flowering_azalea_bush")
    piece.block(5, 2, 10, "potted_azalea_bush")
    piece.block(13, 2, 11, "orange_candle", lit="true")

    piece.box(8, 1, 6, 10, 1, 7, WHITE)
    piece.box(8, 2, 6, 10, 2, 7, GRAY)
    piece.box(8, 3, 6, 10, 3, 7, WHITE_SLAB, type="bottom")
    piece.box(8, 1, 5, 10, 1, 5, QUARTZ)
    piece.box(8, 2, 5, 10, 2, 5, "heavy_weighted_pressure_plate")

    for x, z in ((0, 11), (18, 10)):
        piece.box(x, 1, z, x, 3, z + 2, WHITE)
        piece.box(x, 2, z, x, 2, z + 2, GRAY)

    piece.box(2, 1, 18, 16, 4, 18, WHITE)
    piece.box(2, 2, 18, 16, 2, 18, CEILING)
    piece.box(2, 4, 18, 16, 4, 18, WHITE_SLAB, type="top")
    for x, appliance in ((3, "smoker"), (4, "smoker"), (6, "furnace")):
        piece.block(x, 1, 18, appliance, facing="north")
    piece.block(5, 0, 18, BASE)
    piece.block(5, 1, 18, "campfire", facing="north", lit="true")
    piece.box(5, 2, 18, 5, 3, 18, "air")
    piece.block(5, 1, 17, "iron_bars", east="true", west="true")
    piece.box(3, 4, 17, 7, 4, 17, "smooth_quartz_stairs", facing="south", half="top")
    piece.box(12, 3, 17, 15, 3, 17, "smooth_quartz_slab", type="top")
    piece.box(13, 1, 18, 14, 1, 18, "cauldron")
    piece.block(14, 3, 18, COPPER_LIGHT, lit="true")

    ceiling = DINING_CEILING_Y
    piece.box(0, ceiling, 0, 18, ceiling, 18, "waxed_oxidized_cut_copper")
    piece.box(1, ceiling, 1, 17, ceiling, 17, CUT_COPPER)
    for x in (8, 10):
        piece.box(x, ceiling, 1, x, ceiling, 17, "waxed_exposed_cut_copper")
    piece.box(9, ceiling, 1, 9, ceiling, 17, COPPER_GRATE)
    for z in (2, 7, 12, 17):
        for x in (1, 6, 11, 16):
            piece.box(x, ceiling, z, x + 1, ceiling, z, "sea_lantern")
    for z in (5, 13):
        dining_chandelier(piece, z)

    return {"food": ((1, 1, 18),), "general": ((17, 1, 18),),
            "material": ((17, 1, 12),), "tactical": ((2, 1, 12),)}


def dining_chandelier(piece, z):
    piece.block(9, DINING_CEILING_Y, z, CUT_COPPER)
    piece.block(9, 8, z, "dark_oak_fence")
    for offset in range(-3, 4):
        backward = str(offset > -3).lower()
        forward = str(offset < 3).lower()
        piece.block(9 + offset, 7, z, "dark_oak_fence", east=forward, west=backward)
        piece.block(9, 7, z + offset, "dark_oak_fence", south=forward, north=backward)
    piece.block(9, 7, z, "dark_oak_fence", north="true", east="true", south="true", west="true")
    for dx, dz in ((-3, 0), (3, 0), (0, -3), (0, 3)):
        piece.block(9 + dx, 6, z + dz, "lantern", hanging="true")

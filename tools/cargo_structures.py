"""Architecture for the Cargo Yard structure templates."""


def hanging_lantern(s, x, y, z):
    s.block(x, y, z, "lantern", hanging="true", waterlogged="false")


def floor_light(s, x, z):
    s.block(x, 0, z, "sea_lantern")


def landmark(s, name, label, color, design, width, depth):
    center = width // 2
    doorways = {
        "cottage": (center - 2, 1),
        "garage": (center - 5, 0),
        "fuel": (width - 3, 12),
        "shed": (center - 2, 1),
        "garden": (center - 2, 1),
        "hall": (center - 4, 0),
        "crane": (2, 1),
        "cold": (center - 3, 0),
        "barracks": (center - 2, 2),
        "depot": (1, 3),
        "relay": (center - 2, 2),
    }
    if design in doorways:
        x, z = doorways[design]
        s.sign(x, 1 if design == "fuel" else 2, z, name, label, facing="north")
    else:
        s.block(center - 3, 1, 1, color)
        s.sign(center - 3, 1, 0, name, label, facing="north")
        s.block(center - 3, 2, 1, "lantern")


def west_checkpoint(s, width, depth):
    right, rear = width - 1, depth - 1
    stone, dark = "stone_bricks", "deepslate_bricks"
    booth = right - 6
    s.box(0, 0, 0, right, 0, rear, "smooth_stone")
    for x in (4, booth - 1):
        for z in (3, 7, 11):
            s.box(x, 0, z, x, 0, z + 2, "polished_andesite")

    # The envelope sits inside the column line. Shoulder courses wrap the buttresses.
    for wall, pier, toe, inward in ((2, 1, 0, "east"), (right - 2, right - 1, right, "west")):
        s.box(wall, 1, 2, wall, 7, rear - 2, stone)
        s.box(wall, 4, 2, wall, 4, rear - 2, "blue_concrete")
        for z in (2, 7, 12, rear - 2):
            s.box(pier, 1, z, pier, 7, z + 1, dark)
            s.box(toe, 1, z, toe, 1, z + 1, dark)
            s.box(toe, 2, z, toe, 2, z + 1, "deepslate_brick_stairs", facing=inward)
            s.box(pier, 4, z, pier, 4, z + 1, "blue_concrete")
            s.box(toe, 7, z, toe, 7, z + 1, "stone_brick_stairs", facing=inward, half="top")
        for z in (4, 9):
            s.box(wall, 5, z, wall, 5, z + 2, "iron_bars", north="true", south="true")
            s.box(pier, 6, z, pier, 6, z + 2, "stone_brick_slab", type="bottom")
        s.box(pier, 1, 1, pier, 1, rear - 1, stone)

    s.box(2, 1, rear - 1, right - 2, 7, rear - 1, stone)
    for x in (2, 6, 11, right - 2):
        s.box(x, 1, rear - 2, x, 7, rear - 2, dark)
        s.box(x, 1, rear, x, 6, rear, dark)
        s.block(x, 7, rear, "mossy_stone_brick_stairs", facing="north", half="top")
    for x in (3, 7, 12):
        s.box(x, 5, rear - 1, x + 1, 5, rear - 1, "iron_bars", east="true", west="true")
        s.box(x, 6, rear, x + 1, 6, rear, "stone_brick_slab", type="bottom")
        s.box(x, 4, rear - 2, x + 1, 4, rear - 2, "stone_brick_slab", type="top")
    s.box(7, 1, rear - 2, 8, 2, rear - 2, "furnace", facing="north")
    for x in (3, 4, 12, 13):
        s.box(x, 1, rear - 2, x, 2 if x % 2 else 1, rear - 2, "barrel", facing="north")
    for z in (7, 11):
        s.box(3, 1, z, 3, 1, z + 2, "barrel", facing="east")
        s.box(3, 3, z, 3, 3, z + 2, "spruce_slab", type="top")

    # Flared foot, shaft, corbel and coping are four distinct profiles in section.
    for x in (1, booth, right - 1):
        s.box(x if x == booth else x - 1, 1, 0, x + 1, 1, 2, dark)
        s.box(x, 2, 1, x, 7, 2, dark)
        s.block(x, 2, 0, "deepslate_brick_stairs", facing="south")
        s.block(x, 4, 1, "blue_concrete")
        s.block(x, 4, 0, "blue_wall_banner", facing="north")
        s.box(x - 1, 7, 1, x + 1, 7, 2, "mossy_stone_brick_stairs", facing="south", half="top")
        s.box(x - 1, 8, 0, x + 1, 8, 2, "mossy_stone_bricks")
    # Forward teller window and deep counter. The booth has a staff opening on the yard side.
    s.box(booth + 1, 1, 2, right - 2, 7, 2, stone)
    s.box(booth + 1, 3, 2, right - 2, 4, 2, "glass_pane", east="true", west="true")
    s.box(booth + 1, 2, 1, right - 2, 2, 1, "spruce_planks")
    s.box(booth + 1, 2, 0, right - 2, 2, 0, "spruce_trapdoor", facing="north", open="true")
    s.box(booth + 1, 1, 0, right - 2, 1, 1, "stone_bricks")
    s.box(booth + 1, 5, 1, right - 2, 5, 2, "stone_bricks")
    s.box(booth + 1, 5, 0, right - 2, 5, 0, "stone_brick_slab", type="top")
    s.box(booth + 1, 6, 1, right - 2, 6, 1, "oak_trapdoor", facing="north", open="true")
    s.block(booth + 2, 4, 1, "lantern", hanging="true")
    s.box(booth, 1, 2, booth, 5, 5, stone)
    s.box(booth, 3, 3, booth, 4, 4, "glass_pane", north="true", south="true")
    s.box(booth + 1, 5, 3, right - 2, 5, 6, "spruce_planks")
    s.box(booth + 3, 1, 6, right - 2, 4, 6, stone)
    s.block(right - 3, 1, 3, "cartography_table")
    s.block(right - 3, 1, 4, "spruce_stairs", facing="north")
    hanging_lantern(s, booth + 2, 4, 3)

    s.box(1, 8, 1, right - 1, 8, rear - 1, stone)
    for z in (0, rear):
        s.box(0, 8, z, right, 8, z, "mossy_stone_brick_slab", type="top")
        s.box(0, 9, z, right, 9, z, stone)
    for x in (0, right):
        s.box(x, 8, 1, x, 8, rear - 1, "mossy_stone_brick_slab", type="top")
        s.box(x, 9, 1, x, 9, rear - 1, stone)
    for x, z in ((1, 1), (booth, 1), (right - 1, 1), (1, rear - 1), (right - 1, rear - 1)):
        s.box(x - 1, 9, z - 1, x + 1, 9, z + 1, "mossy_stone_bricks")
        s.box(x, 10, z, x + 1, 10, z + 1, "stone_brick_slab", type="bottom")
    s.box(2, 7, 1, booth - 1, 7, 2, stone)
    for x in (3, booth - 2):
        s.block(x, 7, 0, "mossy_stone_brick_stairs", facing="south", half="top")
        s.block(x, 6, 1, "chain", axis="y")
        hanging_lantern(s, x, 5, 1)
    # Suspended downlights along the deployment lane and over the rear equipment.
    for z in (5, 10, 14):
        s.box(2, 7, z, right - 2, 7, z, "polished_deepslate")
        for x in (5, 9, 13):
            if z == 5 and x == 13:
                continue
            s.box(x, 5, z, x, 6, z, "chain", axis="y")
            hanging_lantern(s, x, 4, z)
    s.sign(booth, 5, 0, "West Checkpoint", "STAGING", facing="north")


def dispatch_bay(s, width, depth):
    c, end, rear = width // 2, width - 1, depth - 1
    brick, dark, metal = "stone_bricks", "deepslate_bricks", "polished_andesite"
    s.box(1, 0, 0, end - 1, 0, rear, "stone_bricks")
    for x in (c - 3, c + 3):
        s.box(x, 0, 1, x, 0, rear - 7, "yellow_concrete")
    # Broad masonry piers stand in front of two tall, recessed window bays.
    for x, pier, toe, facing in ((2, 1, 0, "east"), (end - 2, end - 1, end, "west")):
        s.box(x, 1, 2, x, 7, rear - 1, metal)
        for z in (2, c, rear - 3):
            s.box(pier, 1, z, pier, 8, z + 1, brick)
            s.box(toe, 1, z, toe, 1, z + 1, dark)
            s.box(toe, 2, z, toe, 2, z + 1, "deepslate_brick_stairs", facing=facing)
            for y, band in ((3, "blue_concrete"), (4, "smooth_quartz"), (5, "blue_concrete")):
                s.box(pier, y, z, pier, y, z + 1, band)
            s.box(toe, 7, z, toe, 7, z + 1, "stone_brick_stairs", facing=facing, half="top")
        for start, stop in ((4, c - 1), (c + 2, rear - 4)):
            s.box(x, 3, start, x, 5, stop, "glass_pane", north="true", south="true")
            s.box(pier, 2, start, pier, 2, stop, "polished_andesite_slab", type="top")
            s.box(pier, 6, start, pier, 6, stop, "stone_brick_slab", type="bottom")
        s.box(pier, 1, 1, pier, 1, rear - 1, dark)
    # The rear service door opens between the pigeonholes and the desk.
    s.box(2, 1, rear - 1, end - 2, 7, rear - 1, "smooth_stone")
    for y in (3, 5):
        s.box(2, y, rear - 1, end - 2, y, rear - 1, "blue_concrete")
    for x in (2, c + 1, end - 2):
        s.box(x, 1, rear, x, 7, rear, dark)
    for y, half in ((1, "lower"), (2, "upper")):
        s.block(c + 3, y, rear - 1, "birch_door", facing="north", half=half)
    for x in (4, 6, 8):
        s.box(x, 1, rear - 2, x, 3, rear - 2, "stripped_spruce_log")
    for x in (5, 7):
        for y in (1, 3):
            s.block(x, y, rear - 2, "barrel", facing="north")
        s.block(x, 2, rear - 2, "smooth_stone_slab", type="top")
    for z in range(7, 12):
        s.block(3, 1, z, "spruce_stairs", facing="west")
    s.block(3, 1, 13, "composter")
    s.block(3, 2, 13, "azalea_leaves", persistent="true")
    s.box(end - 6, 1, 10, end - 3, 1, 10, "spruce_planks")
    s.block(end - 6, 2, 10, "lectern", facing="south")
    s.block(end - 4, 1, 12, "spruce_stairs", facing="north")
    s.box(end - 3, 1, rear - 2, end - 3, 3, rear - 2, "bookshelf")
    for x in (2, end - 2):
        s.box(x - 1, 1, 0, x + 1, 1, 3, dark)
        s.box(x, 2, 1, x, 8, 3, dark)
        s.block(x, 2, 0, "deepslate_brick_stairs", facing="south")
        for y, band in ((3, "blue_concrete"), (4, "smooth_quartz"), (5, "blue_concrete")):
            s.block(x, y, 1, band)
        s.block(x, 7, 0, "stone_brick_stairs", facing="south", half="top")
    s.box(2, 7, 1, end - 2, 7, 3, dark)
    s.box(2, 8, 0, end - 2, 8, 2, brick)
    for z in (3, 8, 13, 16):
        s.box(2, 7, z, end - 2, 7, z, dark)
        for x in (5, c, end - 5):
            s.box(x, 5, z, x, 6, z, "chain", axis="y")
            hanging_lantern(s, x, 4, z)
    s.box(1, 8, 1, end - 1, 8, rear, brick)
    for x in (0, end):
        s.box(x, 8, 1, x, 8, rear, "stone_brick_slab", type="top")
    # Both glazed monitors open through the roof to the deployment floor.
    for x in (3, end - 7):
        s.box(x, 8, 7, x + 3, 8, 12, "air")
        for side in (x - 1, x + 4):
            s.box(side, 9, 6, side, 9, 13, "gray_stained_glass")
        for z in (6, 13):
            s.box(x - 1, 9, z, x + 4, 9, z, "glass")
            for side in (x - 1, x + 4):
                s.block(side, 9, z, dark)
        s.box(x - 1, 10, 5, x + 4, 10, 14, "deepslate_brick_slab", type="bottom")
    s.sign(2, 5, 0, "Dispatch Bay", "STAGING", facing="north")


def extraction_controls(s, center, floor=0, depth=6):
    s.block(center, floor + 1, depth, "lodestone")
    s.block(center, floor + 2, depth, "lever", face="floor", facing="north", powered="false")
    s.block(center - 1, floor + 1, depth, "redstone_lamp", lit="false")


def road_gate(s, width, depth):
    c, end, rear = width // 2, width - 1, depth - 1
    trim, wall, dark = "polished_andesite", "smooth_stone", "polished_deepslate"
    s.box(1, 0, 0, end - 1, 0, rear, trim)
    s.box(c - 2, 0, 0, c + 2, 0, rear - 5, "gray_concrete")
    for z in range(1, rear - 5, 4):
        s.box(c, 0, z, c, 0, z + 1, "white_concrete")
    # Traffic islands taper to a low nose facing approaching vehicles.
    for x in (c - 3, c + 3):
        s.block(x, 1, 0, "polished_andesite_slab", type="bottom")
        s.block(x, 1, 1, "polished_andesite_stairs", facing="south")
        for z in range(2, 7):
            s.block(x, 1, z, "green_terracotta" if z % 2 else "lime_terracotta")
            s.block(x, 2, z, "smooth_stone_slab", type="bottom")
    for x, pier in ((1, 0), (end - 1, end)):
        s.box(x, 1, 4, x, 6, rear - 1, "green_terracotta")
        s.box(x, 2, 8, x, 4, rear - 3, "glass_pane", north="true", south="true")
        for z in (4, 9, rear - 1):
            s.box(pier, 1, z, pier, 6, z, trim)
            s.block(pier, 1, z, dark)
        s.box(pier, 5, 5, pier, 5, rear - 2, "polished_andesite_slab", type="bottom")
    s.box(1, 1, rear - 1, end - 1, 6, rear - 1, wall)
    for x in (2, c - 2, c + 2, end - 2):
        s.box(x, 1, rear, x, 6, rear, trim)
    for x in range(c - 1, c + 2):
        s.box(x, 3, rear - 1, x, 4, rear - 1, "lime_terracotta" if x == c else "green_terracotta")
    for x in (2, end - 2):
        s.box(x, 1, 4, x, 5, 5, trim)
        s.block(x, 1, 3, "polished_andesite_stairs", facing="south")
    # The booth has its own staff door and a window overlooking the stop line.
    s.box(1, 1, 2, 4, 4, 2, trim)
    s.box(2, 2, 2, 3, 3, 2, "glass_pane", east="true", west="true")
    s.box(4, 1, 3, 4, 4, 7, trim)
    s.box(4, 2, 3, 4, 3, 5, "glass_pane", north="true", south="true")
    for y, half in ((1, "lower"), (2, "upper")):
        s.block(4, y, 6, "oak_door", half=half, facing="west")
    s.box(2, 1, 1, 3, 1, 1, "smooth_stone_slab", type="top")
    s.box(1, 5, 1, 5, 5, 7, wall)
    s.box(1, 1, 7, 4, 4, 7, trim)
    s.box(2, 2, 7, 3, 3, 7, "glass_pane", east="true", west="true")
    s.block(2, 1, 4, "cartography_table")
    hanging_lantern(s, 3, 4, 4)
    for x in (3, end - 3):
        s.box(x, 1, rear - 2, x + 1, 2, rear - 2, "barrel", facing="north")
    s.block(end - 2, 1, 10, "crafting_table")
    for z in (4, 8, 12, rear - 2):
        s.box(1, 6, z, end - 1, 6, z, trim)
        for x in (c - 3, c + 3):
            s.block(x, 5, z, "chain", axis="y")
            hanging_lantern(s, x, 4, z)
        s.block(c, 6, z, "ochre_froglight")
    # Successive green courses form one weather-tight folded canopy.
    s.box(0, 7, 3, end, 7, rear, wall)
    for inset in range(3):
        y = 8 + inset
        for x in range(1, end):
            s.box(
                x, y, 4 + inset, x, y, rear - inset, "green_terracotta" if (x + inset) // 2 % 2 else "lime_concrete"
            )
        s.box(1 + inset, y, rear - inset, end - inset - 1, y, rear - inset, trim)
    s.box(1, 11, 6, end - 1, 11, rear - 2, "smooth_stone_slab", type="bottom")
    s.sign(2, 4, 1, "Road Gate", "EXTRACTION", facing="north")


def rail_ramp(s, width, depth):
    c, end, rear = width // 2, width - 1, depth - 1
    trim, dark = "polished_andesite", "deepslate_bricks"
    s.box(0, 0, 0, end, 0, rear, trim)
    s.box(0, 0, 0, 2, 0, rear, "gravel")
    s.box(1, 1, 0, 1, 1, rear, "rail", shape="north_south")
    s.box(3, 1, 3, end - 1, 1, rear - 1, "smooth_stone")
    s.box(c - 2, 1, 2, c + 2, 1, 2, "polished_andesite_stairs", facing="south")
    for z in range(3, rear):
        s.block(3, 1, z, "polished_basalt", axis="y")
        s.block(5, 1, z, "white_concrete")
    # Track-side colonnade and clerestory over an enclosed, glazed waiting room.
    for z in (3, 8, 14, 20, rear - 1):
        s.box(4, 2, z, 4, 5, z, "green_terracotta")
        s.block(4, 2, z, dark)
        s.block(4, 6, z, dark)
        s.block(3, 6, z, "deepslate_brick_stairs", facing="east", half="top")
        s.box(end - 2, 2, z, end - 1, 9, z, dark)
    s.box(end - 2, 2, 3, end - 2, 8, rear - 1, "green_terracotta")
    for a, b in ((4, 7), (9, 13), (15, 19), (21, 22)):
        s.box(end - 2, 4, a, end - 2, 6, b, "glass_pane", north="true", south="true")
        s.box(end - 1, 3, a, end - 1, 3, b, "stone_brick_slab", type="top")
        s.box(end - 1, 7, a, end - 1, 7, b, "stone_brick_slab", type="bottom")
        s.box(end - 3, 2, a, end - 3, 2, b - 1, "spruce_stairs", facing="east")
    s.box(6, 2, rear - 1, end - 2, 8, rear - 1, "stone_bricks")
    s.box(7, 4, rear - 1, 10, 5, rear - 1, "glass_pane", east="true", west="true")
    # The front doors open from the stair landing into the waiting aisle.
    s.box(c + 2, 2, 3, end - 2, 7, 3, trim)
    for x, hinge in ((c + 2, "left"), (c + 3, "right")):
        for y, half in ((2, "lower"), (3, "upper")):
            s.block(x, y, 3, "oak_door", facing="south", half=half, hinge=hinge)
    s.box(c + 2, 5, 2, end - 2, 5, 2, "stone_brick_slab", type="top")
    s.box(3, 7, 2, 9, 7, rear, "green_terracotta")
    s.box(3, 8, 2, 9, 8, rear, "smooth_stone_slab", type="bottom")
    for x in (9, end - 2):
        s.box(x, 8, 3, x, 9, rear - 1, "glass")
    for z in (3, rear - 1):
        s.box(9, 8, z, end - 2, 9, z, "glass")
    s.box(8, 10, 2, end, 10, rear, "deepslate_brick_slab", type="bottom")
    for x in (9, end - 2):
        for z in (3, 9, 15, rear - 1):
            s.box(x, 8, z, x, 9, z, dark)
    s.box(c + 2, 6, 3, end - 2, 6, 3, "glass_pane", east="true", west="true")
    s.box(c + 2, 7, 2, end - 2, 7, 2, "green_terracotta")
    for z in (4, 10, 16, 22):
        s.block(3, 7, z, "polished_andesite")
        s.block(3, 6, z, "stone_brick_stairs", facing="east", half="top")
    for z in (4, 9, 14, 18, 22):
        s.box(4, 7, z, end - 2, 7, z, dark)
        for x in (6, 10):
            s.block(x, 6, z, "chain", axis="y")
            hanging_lantern(s, x, 5, z)
        s.block(5, 1, z, "ochre_froglight")
    s.sign(end - 2, 4, 2, "Rail Ramp", "EXTRACTION", facing="north")


# Height of the timber operating deck above the paved quay.
CANAL_DECK = 2


def canal_gate(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 1
    stone, timber = "stone_bricks", "stripped_dark_oak_log"
    deck = CANAL_DECK
    s.box(0, 0, 0, right, 0, rear, "dark_prismarine")
    # One stone-lined headrace down the side. The whole road frontage is a dry quay.
    s.box(1, 0, 4, 2, 0, rear - 2, "water", level="0")
    for x in (0, 3):
        s.box(x, 0, 3, x, 0, rear - 1, stone)
        s.box(x, 1, 4, x, 1, rear - 2, "stone_brick_wall")
    for z in (3, rear - 1):
        s.box(0, 0, z, 3, 0, z, stone)
        for x in (0, 3):
            s.block(x, 1, z, stone)
        s.box(1, 1, z, 2, 1, z, "iron_bars", east="true", west="true")
        s.box(0, 2, z, 3, 2, z, "stone_brick_slab", type="bottom")
    for x in (2, right - 1):
        s.block(x, 0, 1, "polished_andesite")
        s.block(x, 1, 1, "anvil", facing="east")
    for left, end in ((0, c - 4), (c + 4, right)):
        s.box(left, 0, 0, end, 0, 0, stone)
    s.box(c - 3, 0, 0, c + 3, 0, 0, "polished_andesite")
    s.box(4, 0, 3, right, 0, 3, "polished_andesite")
    # Footing, undercroft and raised operating deck. The front rail stops at the stairs.
    s.box(4, 1, 9, right - 1, deck, rear - 1, stone)
    s.box(4, deck, 5, right - 1, deck, 9, "spruce_planks")
    s.box(4, deck, 5, right - 1, deck, 5, timber, axis="x")
    for x in (4, 8, 12, right - 1):
        s.block(x, 1, 5, stone)
        s.block(x, 1, 8, timber)
    s.box(4, deck + 1, 5, 11, deck + 1, 5, "spruce_fence")
    s.box(4, deck + 1, 6, 4, deck + 1, 8, "spruce_fence")
    s.box(12, 1, 4, 15, 1, 4, "spruce_stairs", facing="south")
    s.box(12, 1, 5, 15, 1, 5, "spruce_planks")
    s.box(12, 2, 5, 15, 2, 5, "spruce_stairs", facing="south")
    for x in (11, 16):
        for z, h in ((4, 1), (5, 2)):
            s.box(x, 1, z, x, h, z, stone)
            s.block(x, h + 1, z, "spruce_fence")
    # Solid masonry sill, terracotta infill, timber posts standing proud of the plaster.
    for x, outer, inward in ((4, 3, "east"), (right - 2, right - 1, "west")):
        s.box(x, 3, 9, x, 8, rear - 1, "terracotta")
        s.box(x, 3, 9, x, 3, rear - 1, stone)
        s.box(x, 4, 11, x, 6, rear - 3, "glass_pane")
        s.box(outer, 3, 10, outer, 3, rear - 2, "stone_brick_slab", type="top")
        s.box(outer, 7, 10, outer, 7, rear - 2, "stone_brick_slab", type="bottom")
        for z in (9, rear - 1):
            s.box(outer, 1, z, outer, 3, z, stone)
            s.box(outer, 4, z, outer, 8, z, timber)
            s.block(outer, 7, z - 1, "dark_oak_stairs", facing="south", half="top")
        s.box(outer, 8, 8, outer, 8, rear, timber, axis="z")
    s.box(right - 1, 1, 9, right - 1, 2, rear - 1, stone)
    s.box(right, 2, 9, right, 2, rear - 1, "stone_brick_slab", type="top")
    s.box(4, 3, rear - 1, right - 2, 8, rear - 1, "terracotta")
    for x in (4, 10, right - 2):
        s.box(x, 1, rear, x, 3, rear, stone)
        s.box(x, 4, rear, x, 8, rear, timber)
    s.box(4, 8, rear, right - 2, 8, rear, timber, axis="x")
    for x in (10, 15):
        s.box(x, 3, rear - 2, x, 7, rear - 2, timber)
    s.box(5, 8, rear - 2, 15, 8, rear - 2, timber, axis="x")
    # Enclosed greenhouse on the left of the porch. A double door opens onto a dry aisle.
    s.box(11, 3, 9, right - 2, 8, 9, "terracotta")
    for x in (11, right - 2):
        s.box(x, 3, 8, x, 4, 8, stone)
        s.box(x, 5, 8, x, 8, 8, timber)
    for x, hinge in ((13, "left"), (14, "right")):
        for y, half in ((3, "lower"), (4, "upper")):
            s.block(x, y, 9, "spruce_door", facing="south", hinge=hinge, half=half)
    s.box(12, 6, 8, 15, 6, 8, stone)
    for x in (12, 15):
        s.block(x, 5, 8, "stone_brick_stairs", half="top", facing="east" if x == 12 else "west")
    hanging_lantern(s, 13, 5, 8)
    s.box(14, deck, 11, 14, deck, rear - 3, "water", level="0")
    s.box(15, deck, 11, 15, deck, rear - 3, "dirt")
    for z in range(11, rear - 2):
        s.box(15, 3, z, 15, 4 + z % 2, z, "sugar_cane")
    s.box(13, 3, 11, 13, 3, rear - 3, "stone_brick_wall")
    s.box(14, 3, 10, 15, 3, 10, "stone_brick_wall")
    s.box(14, 3, rear - 2, 15, 3, rear - 2, "stone_brick_wall")
    # Pump bench and supplies on the rear wall, facing the working floor.
    for x in (6, 7, 8):
        s.block(x, 3, rear - 2, "barrel", facing="north")
        s.block(x, 4, rear - 2, "hopper", facing="down")
    for x in (5, 9):
        s.box(x, 3, rear - 2, x, 5, rear - 2, stone)
    s.box(5, 6, rear - 2, 9, 6, rear - 2, stone)
    s.block(7, 5, rear - 2, "ochre_froglight", axis="x")
    for x, z in ((5, 11), (5, 12), (10, 16)):
        s.block(x, 3, z, "barrel", facing="up")
    s.block(5, 4, 12, "barrel", facing="north")
    # Tie beams and braces carry the porch roof.
    for x in (4, 11, right - 1):
        s.block(x, 1, 5, stone)
        s.box(x, 3, 5, x, 6, 5, timber)
        s.block(x, 6, 4, "dark_oak_stairs", facing="south", half="top")
    s.box(4, 7, 5, right - 1, 7, 5, timber, axis="x")
    # The eastern corner returns one bay to the road-facing nameplate.
    s.box(right - 1, 1, 4, right - 1, 2, 4, stone)
    s.box(right - 1, 3, 4, right - 1, 6, 4, timber)
    for x in (6, 10, 15):
        s.block(x, 6, 5, "chain", axis="y")
        hanging_lantern(s, x, 5, 5)
    for z in (10, 14, 17):
        s.box(4, 8, z, right - 2, 8, z, timber, axis="x")
        for x in (7, 12):
            s.box(x, 6, z, x, 7, z, "chain", axis="y")
            hanging_lantern(s, x, 5, z)
    # Stepped lean-to meets the glazed monitor without an open seam under the roof.
    for z in range(3, 10):
        y = 7 + (z - 3) // 3
        s.box(3, y, z, right, y, z, "deepslate_tiles")
        if z in (3, 6, 9):
            s.box(3, y, z, right, y, z, "deepslate_tile_stairs", facing="south")
    s.box(3, 7, 2, right, 7, 2, "polished_andesite_slab", type="top")
    for x in (3, right):
        for z in (4, 7):
            s.box(x, 7 + (z - 4) // 3, z, x, 7 + (z - 4) // 3, z + 1, "polished_andesite")
    for x in (4, 11, right - 1):
        s.block(x, 6, 3, "stone_brick_stairs", facing="south", half="top")
    s.box(3, 9, 10, right, 9, rear, "deepslate_tiles")
    s.box(5, 9, 11, 15, 9, rear - 4, "air")
    for x in (4, 16):
        s.box(x, 10, 10, x, 10, rear - 3, "glass")
    for z in (10, rear - 3):
        s.box(4, 10, z, 16, 10, z, "glass")
        for x in (4, 5, 15, 16):
            s.block(x, 10, z, timber)
            s.block(x, 10, z + (-1 if z == 10 else 1), "spruce_trapdoor",
                    open="true", facing="north" if z == 10 else "south")
    s.box(3, 11, 9, 17, 11, rear - 2, "polished_andesite_slab", type="bottom")


EXTRACTIONS = {"gate": road_gate, "rail": rail_ramp, "canal": canal_gate}


def walls(s, left, right, front, rear, height, material):
    for x in (left, right):
        s.box(x, 1, front, x, height, rear, material)
    for z in (front, rear):
        s.box(left, 1, z, right, height, z, material)


def paired_doors(s, left, floor, z, wood, facing="south"):
    for x, hinge in ((left, "left"), (left + 1, "right")):
        for dy, half in ((1, "lower"), (2, "upper")):
            s.block(x, floor + dy, z, wood + "_door", facing=facing, hinge=hinge, half=half, open="true")


def pitched_roof(
    s, left, right, front, rear, eave, infill, boards="spruce_planks", stairs="spruce_stairs", slab="spruce_slab"
):
    """A closed pitched roof with deep rakes in front of the gable end walls."""
    for x in range(left - 1, right + 2):
        rise = min(x - left + 1, right + 1 - x)
        y = eave + (2 * rise + 1) // 3
        if rise:
            s.box(x, y - 1, front - 1, x, y - 1, rear + 1, boards)
            for z in (front, rear):
                s.box(x, eave, z, x, y - 1, z, infill)
        if x * 2 == left + right:
            s.box(x, y, front - 1, x, y, rear + 1, slab, type="bottom")
        else:
            s.box(x, y, front - 1, x, y, rear + 1, stairs, facing="east" if x * 2 < left + right else "west")


def break_room(s, width, depth):
    c, right, rear = width // 2, width - 3, depth - 3
    front = 3
    s.box(c - 2, 0, 0, c + 2, 0, 2, "polished_andesite")
    s.box(1, 0, 2, right + 1, 0, rear + 1, "stone_bricks")
    s.box(2, 0, front, right, 0, rear, "spruce_planks")
    walls(s, 2, right, front, rear, 6, "bricks")
    for wall, pier in ((2, 1), (right, right + 1)):
        s.box(pier, 1, front, pier, 1, rear, "stone_bricks")
        for z in (front, 8, 13, rear):
            s.box(pier, 1, z, pier, 6, z, "bricks")
            s.block(pier, 1, z, "stone_bricks")
        for z in (5, 10, 15):
            s.box(wall, 2, z, wall, 4, z + 1, "glass_pane", north="true", south="true")
            for y in (1, 5):
                s.box(pier, y, z, pier, y, z + 1, "polished_andesite_slab", type="top" if y == 1 else "bottom")
    for z, lip in ((front, front - 1), (rear, rear + 1)):
        for x in (2, c - 2, c + 2, right):
            s.box(x, 1, lip, x, 6, lip, "bricks")
            s.block(x, 1, lip, "stone_bricks")
        for x in (3, right - 2):
            s.box(x, 2, z, x + 1, 4, z, "glass_pane", east="true", west="true")
            s.box(x, 1, lip, x + 1, 1, lip, "polished_andesite_slab", type="top")
            s.box(x, 5, lip, x + 1, 5, lip, "polished_andesite_slab", type="bottom")
    pitched_roof(s, 1, right + 1, front, rear, 6, "bricks")
    paired_doors(s, c - 1, 0, front, "dark_oak")
    s.box(c - 2, 4, front - 1, c + 2, 4, front - 1, "polished_andesite")
    for x in (c - 2, c + 2):
        hanging_lantern(s, x, 3, front - 1)
    s.box(c - 1, 8, front, c + 1, 9, front, "glass")
    s.box(c - 1, 8, front - 1, c + 1, 8, front - 1, "spruce_trapdoor", open="true", facing="north")
    s.box(c - 2, 10, front - 1, c + 2, 10, front - 1, "stone_brick_slab", type="bottom")
    # Dining table and four seats opposite two facing settees and a low coffee table.
    s.box(c - 4, 1, 8, c - 3, 1, 9, "stripped_oak_log", axis="y")
    s.box(c - 5, 2, 8, c - 3, 2, 9, "oak_slab", type="bottom")
    for x in (c - 5, c - 3):
        s.block(x, 1, 7, "spruce_stairs", facing="north")
        s.block(x, 1, 10, "spruce_stairs", facing="south")
    for z, facing in ((8, "north"), (12, "south")):
        s.box(c + 2, 1, z, c + 4, 1, z, "crimson_stairs", facing=facing)
    s.block(c + 3, 1, 10, "oak_slab", type="top")
    s.block(c + 3, 2, 10, "lantern")
    s.box(c - 1, 0, 6, c, 0, 13, "red_terracotta")
    for x in (3, 7):
        s.box(x, 1, rear - 1, x, 4, rear - 1, "stripped_spruce_log")
    for y in (1, 3):
        s.box(4, y, rear - 1, 6, y, rear - 1, "barrel", facing="north")
    s.box(4, 2, rear - 1, 6, 2, rear - 1, "oak_slab", type="top")
    s.box(c + 1, 1, rear - 1, c + 2, 1, rear - 1, "barrel", facing="north")
    s.box(right - 3, 3, rear, right - 1, 4, rear, "stripped_oak_log", axis="x")
    for z in (5, 9, 13, 16):
        s.box(2, 6, z, right, 6, z, "stripped_spruce_log", axis="x")
        for x in (c - 3, c + 2):
            s.box(x, 4, z, x, 5, z, "chain", axis="y")
            hanging_lantern(s, x, 3, z)
    s.block(right - 1, 1, 14, "composter")
    s.block(right - 1, 2, 14, "azalea_leaves", persistent="true")


def motor_workshop(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 1
    trim, steel = "polished_andesite", "polished_deepslate"
    s.box(1, 0, 1, right - 1, 0, rear, "smooth_stone")
    walls(s, 2, right - 2, 2, rear - 1, 8, "gray_concrete")
    # Continuous black duct behind the louvres. The daylight glazing is set farther in.
    for wall, post, foot, inside, inward in ((2, 1, 0, 3, "east"), (right - 2, right - 1, right, right - 3, "west")):
        s.box(wall, 2, 4, wall, 5, rear - 3, "glass_pane", north="true", south="true")
        for z in (4, 10, rear - 3):
            s.box(wall, 2, z, wall, 5, z, steel)
        s.box(inside, 7, 3, inside, 8, rear - 2, "black_concrete")
        for y in (7, 8):
            s.box(wall, y, 3, wall, y, rear - 2, "deepslate_tile_slab", type="top")
        s.box(post, 1, 2, post, 1, rear - 1, steel)
        s.box(post, 6, 2, post, 6, rear - 1, trim)
        for z in (2, 10, rear - 2):
            s.box(post, 1, z, post, 9, z + 1, "polished_basalt", axis="y")
            for y in (1, 5, 8):
                s.box(foot, y, z, foot, y, z + 1, "polished_andesite_slab", type="top")
        s.box(wall, 9, 1, wall, 9, rear, trim)
    # Wrapped parapet and solid corner returns; the upper grille is framed on all four sides.
    s.box(1, 9, 1, right - 1, 9, rear - 1, trim)
    for z in (1, rear):
        s.box(0, 9, z, right, 9, z, "smooth_stone_slab", type="bottom")
    for x in (0, right):
        s.box(x, 9, 2, x, 9, rear - 1, "smooth_stone_slab", type="bottom")
    for wall, outer in ((2, 1), (rear - 1, rear)):
        for x in (2, right - 2):
            s.box(x, 1, outer, x, 9, outer, trim)
            s.block(x, 1, outer, steel)
        back = wall + (1 if wall == 2 else -1)
        for y in (7, 8):
            s.box(3, y, wall, right - 3, y, wall, "deepslate_tile_slab", type="top")
            s.box(3, y, back, right - 3, y, back, "black_concrete")
            for x in (6, 10, 14):
                s.block(x, y, wall, "polished_deepslate_wall", east="none", west="none")
    s.box(c - 4, 1, 2, c + 4, 4, 2, "air")
    for x in (c - 5, c + 5):
        s.box(x, 1, 1, x, 5, 2, "polished_diorite")
        s.block(x, 5, 0, steel)
        hanging_lantern(s, x, 4, 0)
    s.box(c - 5, 5, 1, c + 5, 5, 2, trim)
    s.box(2, 6, 1, right - 2, 6, 2, "cyan_concrete")
    s.box(2, 6, 0, right - 2, 6, 0, "oxidized_cut_copper_slab", type="top")
    for x in (3, 7, 11, 15):
        s.block(x, 5, 1, "polished_blackstone_brick_stairs", facing="south", half="top")
    s.box(c - 2, 10, 7, c + 2, 11, 10, steel)
    for y in (10, 11):
        s.box(c - 1, y, 7, c + 1, y, 7, "polished_blackstone_brick_slab", type="top")
    s.box(c - 2, 12, 7, c + 2, 12, 10, "smooth_stone_slab", type="bottom")

    for x in (c - 3, c + 3):
        s.box(x, 0, 4, x, 0, 10, "yellow_concrete")
        s.block(x, 1, 10, "polished_blackstone")
        s.box(x, 2, 10, x, 5, 10, "cyan_concrete")
        s.block(x, 6, 10, "smooth_stone_slab", type="bottom")
    for z in range(5, 13):
        s.block(c, 0, z, "iron_trapdoor", half="top", open="false")
    for z in (11, 13, 15):
        s.box(3, 1, z, 3, 3, z + 1, "yellow_terracotta")
        for y in (1, 3):
            s.block(4, y, z, "stone_button", face="wall", facing="east")
    for x in (4, 5, 6):
        s.block(x, 1, rear - 2, "furnace", facing="north")
    for x in (right - 6, right - 3):
        s.box(x, 1, rear - 3, x, 4, rear - 2, "stripped_spruce_log")
    for y in (1, 3):
        s.box(right - 5, y, rear - 3, right - 4, y, rear - 2, "spruce_slab", type="top")
        s.block(right - 4, y + 1, rear - 2, "barrel", facing="north")
    for z, block in ((5, "barrel"), (7, "anvil"), (9, "crafting_table"), (12, "blast_furnace")):
        s.block(right - 3, 1, z, block)
    for x in range(3, right - 2):
        s.block(x, 4, rear - 2, "smooth_stone_slab", type="top")
        s.block(x, 7, rear - 2, "black_concrete")
    s.box(3, 1, 4, 3, 1, 7, "barrel", facing="east")
    s.block(3, 2, 5, "grindstone", face="floor", facing="east")
    # Twin strips are centred between the hydraulic columns. Narrow chains and
    # shallow end caps leave the lift, the pit and the mechanic's sightline clear.
    for z in (5, 9, 13, 16):
        s.box(2, 7, z, right - 2, 7, z, trim)
        for x in (6, 12):
            s.box(x, 5, z, x, 6, z, "chain", axis="y")
            s.block(x, 4, z, "polished_andesite_slab", type="top")
            s.block(x - 1, 4, z, "end_rod", facing="west")
            s.block(x + 1, 4, z, "end_rod", facing="east")
    for z in (4, 13):
        s.block(c, 0, z, "ochre_froglight", axis="y")
    for x in (c - 2, c + 2):
        s.box(x, 1, 9, x, 1, 10, "smooth_stone_slab", type="bottom")
    for z in (11, 13, 15):
        s.block(3, 2, z, "blackstone")
        s.block(4, 2, z, "birch_trapdoor", open="true", facing="east")
    s.block(7, 1, rear - 2, "smithing_table")
    s.block(11, 1, rear - 2, "barrel", facing="north")
    s.box(7, 2, rear - 2, 11, 2, rear - 2, "smooth_stone_slab", type="top")
    s.block(8, 3, rear - 2, "grindstone", facing="east", face="floor")
    for x in (5, 10):
        s.box(x, 4, rear - 2, x + 1, 4, rear - 2, "ochre_froglight", axis="x")
    for z in (7, 13):
        for wall, fixture in ((2, 3), (right - 2, right - 3)):
            s.block(wall, 4, z, "ochre_froglight", axis="y")
            s.block(fixture, 4, z, "iron_trapdoor", open="true",
                    facing="east" if wall == 2 else "west")


def fuel_island(s, width, depth):
    c, end, rear = width // 2, width - 1, depth - 1
    s.box(0, 0, 0, end, 0, rear, "gray_concrete")
    for x in (0, end):
        s.box(x, 1, 1, x, 1, rear, "smooth_stone_slab", type="bottom")
    for x in (c - 4, c + 4):
        for z in (1, 5, 9):
            s.box(x, 0, z, x, 0, z + 1, "white_concrete")
    # Twin pumps sit on a low island, between the real load-bearing columns.
    s.box(2, 1, 6, end - 2, 1, 7, "polished_andesite_slab", type="bottom")
    for x in (2, end - 2):
        s.box(x, 1, 6, x, 7, 7, "quartz_pillar", axis="y")
        for y, band in ((1, "polished_andesite"), (3, "cyan_concrete")):
            s.box(x, y, 6, x, y, 7, band)
    for x in (c - 3, c + 3):
        s.block(x, 1, 6, "polished_andesite")
        s.box(x, 2, 6, x, 3, 6, "yellow_concrete")
        s.block(x, 4, 6, "polished_blackstone_slab", type="bottom")
        s.block(x, 3, 5, "stone_button", face="wall", facing="north")
        s.block(x + 1, 2, 6, "polished_blackstone_wall")
    # Recess the cyan fascia beneath two proud white bands; inset four downlights.
    s.box(0, 7, 2, end, 7, 10, "smooth_quartz")
    s.box(0, 8, 2, end, 8, 10, "cyan_concrete")
    for x in (0, end):
        for z in (2, 10):
            s.block(x, 8, z, "smooth_quartz")
    s.box(0, 9, 2, end, 9, 10, "smooth_quartz_slab", type="bottom")
    s.box(1, 9, 3, end - 1, 9, 9, "polished_andesite")
    for x in (c - 4, c + 4):
        for z in (4, 8):
            s.block(x, 7, z, "ochre_froglight")
    for x in (c - 3, c + 3):
        s.block(x, 3, 6, "ochre_froglight")
        s.block(x, 3, 5, "iron_trapdoor", facing="north", open="true")
    front = 13
    walls(s, 2, end - 2, front, rear - 1, 5, "smooth_quartz")
    for x in (2, end - 2):
        outer = 1 if x == 2 else end - 1
        s.box(outer, 1, front, outer, 1, rear - 1, "polished_andesite")
        s.box(x, 3, front + 2, x, 4, rear - 3, "glass_pane", north="true", south="true")
        for z in (front, rear - 1):
            s.box(outer, 1, z, outer, 6, z, "quartz_pillar", axis="y")
            s.block(outer, 3, z, "cyan_concrete")
    for x in (3, c + 3):
        s.box(x, 2, front, x + 2, 4, front, "glass_pane", east="true", west="true")
        s.box(x, 1, front - 1, x + 2, 1, front - 1, "polished_andesite_slab", type="top")
    paired_doors(s, c - 1, 0, front, "birch")
    s.box(c - 2, 4, front - 1, c + 1, 4, front - 1, "polished_andesite")
    hanging_lantern(s, c + 1, 3, front - 1)
    s.box(1, 6, front - 1, end - 1, 6, rear, "smooth_stone")
    for x in (3, end - 3):
        s.box(x, 1, front + 2, x, 1, rear - 2, "barrel", facing="up")
        s.block(x, 2, rear - 2, "barrel", facing="north")
    s.box(c - 2, 1, rear - 2, c - 1, 1, rear - 2, "furnace", facing="north")
    s.block(c, 1, rear - 2, "crafting_table")
    for x in (c - 3, c + 2):
        s.block(x, 5, front + 3, "chain", axis="y")
        hanging_lantern(s, x, 4, front + 3)


def pipe_garden(s, width, depth):
    c, end, rear = width // 2, width - 1, depth - 1
    mud, base = "mud_bricks", "stone_bricks"
    s.box(1, 0, 1, end - 1, 0, rear - 1, base)
    for x, outer in ((2, 1), (end - 2, end - 1)):
        s.box(x, 1, 3, x, 4, rear - 2, mud)
        s.box(outer, 1, 3, outer, 1, rear - 2, base)
        for z in (3, 8, 13, rear - 2):
            s.box(outer, 1, z, outer, 5, z, mud)
            s.block(outer, 1, z, base)
            s.block(outer, 5, z, "mud_brick_slab", type="bottom")
        for z in (5, 10, 15):
            s.box(x, 2, z, x, 3, z + 1, "oak_trapdoor", open="true", facing="east" if x == 2 else "west")
    for z, lip in ((3, 2), (rear - 2, rear - 1)):
        s.box(2, 1, z, end - 2, 4, z, mud)
        for x in (2, c - 2, c + 2, end - 2):
            s.box(x, 1, lip, x, 4, lip, mud)
            s.block(x, 1, lip, base)
        for x in (3, end - 4):
            s.box(x, 2, z, x + 1, 3, z, "oak_trapdoor", open="true", facing="north" if z == 3 else "south")
    s.box(c - 1, 1, 3, c + 1, 3, 3, "air")
    s.box(c - 2, 5, 2, c + 2, 5, 3, base)
    for x in (c - 2, c + 2):
        s.block(x, 4, 1, "stone_bricks")
        hanging_lantern(s, x, 3, 1)
    # Four separate beds around a paved cross; the pipes bridge it above head height.
    for x in (3, c + 2):
        stop = c - 2 if x == 3 else end - 3
        for z, back in ((5, 9), (12, rear - 5)):
            s.box(x, 0, z, stop, 0, back, "moss_block")
            for side in (x, stop):
                s.box(side, 1, z, side, 1, back, "stone_brick_slab", type="bottom")
            for edge in (z, back):
                s.box(x, 1, edge, stop, 1, edge, "stone_brick_slab", type="bottom")
            s.box(
                x + 1,
                1,
                z + 1,
                stop - 1,
                1,
                back - 1,
                "flowering_azalea_leaves" if x == 3 else "azalea_leaves",
                persistent="true",
            )
    for z in (7, 14):
        for x in (3, end - 3):
            s.box(x, 1, z, x, 2, z, base)
            s.box(x, 3, z, x, 4, z, "waxed_weathered_cut_copper")
        s.box(3, 4, z, end - 3, 4, z, "waxed_weathered_cut_copper")
        s.block(c, 4, z, "waxed_weathered_copper_grate")
        for x in (c - 1, c + 1):
            s.block(x, 4, z, "waxed_exposed_cut_copper")
    for x in (4, 6):
        s.box(x, 1, rear - 3, x, 6, rear - 3, "waxed_weathered_cut_copper")
        s.block(x, 7, rear - 3, "waxed_cut_copper_slab", type="bottom")
    s.box(c - 1, 5, rear - 4, end - 3, 5, rear - 2, "spruce_slab", type="top")
    for x in (c - 1, end - 3):
        s.box(x, 1, rear - 4, x, 4, rear - 4, "stripped_spruce_log")
    for x in (c, c + 1):
        s.box(x, 1, rear - 3, x, 2, rear - 3, "barrel", facing="north")
    hanging_lantern(s, c + 2, 4, rear - 3)
    for z in (6, 11, rear - 6):
        s.block(c, 0, z, "ochre_froglight")


def tool_shed(s, width, depth):
    c, right, rear = width // 2, width - 3, depth - 3
    front = 3
    s.box(c - 2, 0, 0, c + 2, 0, 2, "stone_bricks")
    s.box(1, 0, 2, right + 1, 0, rear + 1, "stone_bricks")
    walls(s, 2, right, front, rear, 5, "spruce_planks")
    # Thick oak corner posts and exposed rails surround the recessed plank infill.
    for wall, outer in ((2, 1), (right, right + 1)):
        for z in (front, 8, rear):
            s.box(outer, 1, z, outer, 6, z, "spruce_log")
            s.block(outer, 1, z, "stone_bricks")
        s.box(outer, 1, front, outer, 1, rear, "stone_bricks")
        s.box(outer, 5, front, outer, 5, rear, "spruce_log", axis="z")
        for z in (5, 10):
            s.box(wall, 2, z, wall, 3, z + 1, "glass_pane", north="true", south="true")
            for shutter in (z - 1, z + 2):
                s.box(
                    outer,
                    2,
                    shutter,
                    outer,
                    3,
                    shutter,
                    "oak_trapdoor",
                    open="true",
                    facing="east" if wall == 2 else "west",
                )
    for z, lip in ((front, front - 1), (rear, rear + 1)):
        for x in (2, c - 2, c + 2, right):
            s.box(x, 1, lip, x, 5, lip, "spruce_log")
            s.block(x, 1, lip, "stone_bricks")
        s.box(2, 5, lip, right, 5, lip, "spruce_log", axis="x")
    pitched_roof(s, 1, right + 1, front, rear, 6, "spruce_planks")
    for z in (front, rear):
        s.box(c - 1, 7, z, c, 8, z, "glass_pane", east="true", west="true")
    paired_doors(s, c - 1, 0, front, "spruce")
    s.block(c, 5, front - 2, "spruce_stairs", facing="south", half="top")
    hanging_lantern(s, c, 4, front - 2)
    for z in (6, 9, 12):
        s.block(3, 1, z, "barrel", facing="up")
        s.block(2, 3, z, "tripwire_hook", facing="east")
        s.box(right - 1, 1, z, right - 1, 1, z + 1, "barrel", facing="west")
    s.block(3, 1, 7, "crafting_table")
    s.block(3, 1, 8, "anvil", facing="north")
    s.box(c - 2, 1, rear - 1, c, 2, rear - 1, "barrel", facing="north")
    for z in (6, 11):
        s.box(2, 6, z, right, 6, z, "spruce_log", axis="x")
        for x in (c - 2, c + 2):
            s.block(x, 5, z, "chain", axis="y")
            hanging_lantern(s, x, 4, z)


SERVICE_BUILDINGS = {
    "cottage": break_room, "garage": motor_workshop, "fuel": fuel_island,
    "garden": pipe_garden, "shed": tool_shed,
}


def rail_siding(s, width, depth):
    c, end, rear = width // 2, width - 1, depth - 1
    brick, stone, steel = "bricks", "stone_bricks", "polished_andesite"
    s.box(0, 0, 0, end, 0, rear, "gravel")
    for x in (2, 6):
        for z in range(depth):
            if z % 2 == 0:
                s.box(x - 1, 0, z, x + 1, 0, z, "spruce_log", axis="x")
            s.block(x, 1, z, "rail", shape="north_south")
    # Ribbed freight wagon with underframe, bogies and a sliding side door.
    s.box(5, 2, 10, 7, 2, 20, "polished_blackstone")
    for z in (11, 12, 18, 19):
        for x in (5, 7):
            s.block(x, 2, z, "polished_blackstone_brick_stairs", facing="east" if x == 5 else "west")
    s.box(5, 3, 10, 7, 5, 20, "green_terracotta")
    for x, outer in ((5, 4), (7, 8)):
        for z in (10, 12, 14, 16, 18, 20):
            s.box(outer, 3, z, outer, 5, z, "green_concrete")
        s.box(outer, 3, 14, outer, 4, 16, "green_terracotta")
    s.box(4, 6, 10, 8, 6, 20, "green_terracotta")
    for z in (10, 20):
        for x in (5, 7):
            s.box(
                x,
                3,
                z - 1 if z == 10 else z + 1,
                x,
                5,
                z - 1 if z == 10 else z + 1,
                "spruce_trapdoor",
                facing="north" if z == 10 else "south",
                open="true",
            )
    for z in (10, 13, 16, 19):
        s.box(5, 6, z, 7, 6, z, "waxed_weathered_cut_copper_slab", type="bottom")
    # One-block-high platform reached directly from the road by the broad front stair.
    s.box(c - 2, 0, 0, end - 1, 0, rear, "polished_andesite")
    s.box(c - 2, 1, 3, end - 1, 1, rear - 1, "smooth_stone")
    s.box(c - 2, 1, 2, c + 2, 1, 2, "polished_andesite_stairs", facing="south")
    for z in range(3, rear):
        s.block(c - 2, 1, z, "polished_basalt", axis="y")
    left, right = 14, end - 2
    walls(s, left, right, 4, rear - 2, 7, brick)
    for x in (left, right):
        outer = x - 1 if x == left else x + 1
        for z in (4, 11, 18, rear - 2):
            s.box(outer, 2, z, outer, 7, z, "stripped_dark_oak_log")
            s.block(outer, 2, z, stone)
        for z in (6, 14, 20):
            s.box(x, 4, z, x, 5, z + 2, "glass_pane", north="true", south="true")
            s.box(outer, 3, z, outer, 3, z + 2, "stone_brick_slab", type="top")
    # Broad side bays give the workroom direct access to the loading deck.
    for z in (7, 15):
        s.box(left, 2, z, left, 4, z + 2, "air")
    for z in (4, rear - 2):
        s.box(left, 7, z, right, 7, z, "dark_oak_log", axis="x")
        s.box(left + 1, 4, z, right - 1, 5, z, "glass_pane", east="true", west="true")
    for x in range(left - 1, right + 2):
        rise = min(x - left + 1, right + 1 - x)
        y = 8 + rise
        s.box(x, y - 1, 3, x, y - 1, rear - 1, "deepslate_tiles")
        if rise:
            for z in (4, rear - 2):
                s.box(x, 8, z, x, y - 1, z, brick)
        s.box(x, y, 3, x, y, rear - 1, "deepslate_tile_stairs", facing="east" if x < (left + right) / 2 else "west")
    for z in (7, 15, 20):
        s.block(left, 9, z, "glass")
        s.block(left - 1, 9, z, "polished_andesite_slab", type="bottom")
    s.box(c - 3, 7, 2, left, 7, rear, "polished_andesite_slab", type="top")
    for z in (4, 10, 17, rear - 2):
        s.box(c - 2, 2, z, c - 2, 6, z, "stone_brick_wall")
        s.box(c - 2, 7, z, right, 7, z, steel)
        for x in (c, left + 2):
            s.block(x, 6, z, "chain", axis="y")
            hanging_lantern(s, x, 5, z)
    s.box(left + 1, 2, 6, left + 3, 2, 6, "spruce_planks")
    s.block(left + 2, 3, 6, "lectern", facing="south")
    for z in (11, 18):
        s.box(right - 1, 2, z, right - 1, 3, z + 1, "barrel", facing="west")
    for z in (11, 19):
        s.box(c + 1, 2, z, c + 1, 2, z + 1, "polished_blackstone_brick_slab", type="bottom")
        s.block(c + 1, 3, z, "barrel", facing="north")
    s.sign(c - 2, 4, 3, "Rail Siding", "FREIGHT", facing="north")


def container_row(s, width, depth):
    c, end, rear = width // 2, width - 1, depth - 1
    steel = "polished_andesite"
    s.box(1, 0, 1, end - 1, 0, rear - 1, "smooth_stone")
    for x in (c - 1, c + 1):
        s.block(x, 0, 1, "yellow_concrete")
    # Each stack contains two full-height rooms. The elevated link has doors at both ends.
    for left, right, lower, upper, shutter in (
        (2, 7, "gray_concrete", "light_gray_concrete", "iron_trapdoor"),
        (end - 7, end - 2, "orange_terracotta", "light_blue_concrete", "acacia_trapdoor"),
    ):
        inner = right if left == 2 else left
        outer = left if left == 2 else right
        for floor, body in ((0, lower), (5, upper)):
            walls_front, back = 3, rear - 2
            s.box(left, floor, walls_front, right, floor, back, steel)
            s.box(left, floor + 5, walls_front, right, floor + 5, back, steel)
            for x in (left, right):
                s.box(x, floor + 1, walls_front, x, floor + 4, back, body)
                for z in range(4, back, 3):
                    lip = x + (-1 if x == left else 1)
                    s.box(
                        lip,
                        floor + 1,
                        z,
                        lip,
                        floor + 4,
                        z,
                        ("warped_trapdoor" if inner != right else "iron_trapdoor") if floor else shutter,
                        open="true",
                        facing="east" if x == left else "west",
                    )
            for z in (walls_front, back):
                s.box(left, floor + 1, z, right, floor + 4, z, body)
                for x in (left, right):
                    s.box(x, floor + 1, z, x, floor + 4, z, "polished_deepslate")
                    s.block(x, floor + 1, z, steel)
                    s.block(x, floor + 4, z, steel)
                for x in range(left + 1, right):
                    s.block(x, floor + 4, z - 1 if z == 3 else z + 1, "polished_andesite_slab", type="top")
            for z in (6, 12, 18):
                s.box(outer, floor + 2, z, outer, floor + 3, z + 2, "glass_pane", north="true", south="true")
            for z in (8, 15, rear - 4):
                s.box(left, floor + 4, z, right, floor + 4, z, "polished_deepslate")
                hanging_lantern(s, left + 2, floor + 3, z)
            s.box(inner, floor + 1, 12, inner, floor + 3, 14, "air")
            for z in (6, 17):
                x = left + 1 if inner == right else right - 1
                s.box(x, floor + 1, z, x, floor + 2, z + 1, "barrel", facing="east" if inner == right else "west")
        s.box(inner, 1, 5, inner, 3, 7, "air")
        s.box(left + 1, 2, 3, right - 1, 3, 3, "glass_pane", east="true", west="true")
        # End doors of the gray stack and an inspection window on the orange stack.
        if left == 2:
            paired_doors(s, left + 2, 0, 3, "birch")
            s.box(left + 2, 7, 3, left + 3, 8, 3, "iron_trapdoor", open="true", facing="north")
        else:
            s.block(right - 1, 1, 9, "crafting_table")
            s.block(right - 1, 1, 10, "anvil")
        # A fixed ladder in the rear corner serves the upper room through a real hatch.
        ladder_x = left + 2
        s.block(ladder_x, 5, rear - 3, "air")
        for y in range(1, 7):
            s.block(ladder_x, y, rear - 3, "ladder", facing="north")
        for z in (6, 12, 18):
            s.box(left + 1, 10, z, right - 1, 10, z, "iron_trapdoor", half="top")
    s.box(8, 1, rear - 2, end - 8, 5, rear - 2, "gray_concrete")
    s.box(8, 5, rear - 3, end - 8, 5, rear - 1, "polished_andesite_slab", type="top")
    for x in (c - 1, c, c + 1):
        s.block(x, 1, rear - 3, "furnace", facing="north")
    hanging_lantern(s, c, 4, rear - 3)
    for x in (end - 6, end - 4):
        s.box(x, 6, 3, x, 9, 3, "warped_trapdoor", open="true", facing="north")
    s.box(7, 5, 12, end - 7, 5, 14, "polished_deepslate")
    for z in (12, 14):
        s.box(8, 6, z, end - 8, 6, z, "iron_bars", east="true", west="true")
    hanging_lantern(s, c, 4, 13)
    for z in (5, 19):
        for x in (7, end - 7):
            lip = x + (1 if x == 7 else -1)
            s.block(lip, 4, z, steel)
            hanging_lantern(s, lip, 3, z)
    s.sign(end - 2, 3, 2, "Container Row", "FREIGHT", facing="north")


def sorting_hall(s, width, depth):
    center, right, rear = width // 2, width - 1, depth - 1
    stone, white = "stone_bricks", "white_concrete"
    s.box(1, 0, 0, right - 1, 0, rear, "polished_andesite")
    s.box(center - 2, 0, 0, center + 2, 0, rear - 2, "smooth_stone")
    ribs = (2, 9, 16, rear - 2)
    for wall, rib, toe, inside, inward in ((2, 1, 0, 3, "east"), (right - 2, right - 1, right, right - 3, "west")):
        s.box(wall, 1, 2, wall, 7, rear - 1, white)
        s.box(wall, 2, 2, wall, 2, rear - 1, "orange_concrete")
        s.box(rib, 1, 1, rib, 1, rear, stone)
        for z in ribs:
            s.box(rib, 1, z, rib, 8, z + 1, stone)
            s.box(toe, 1, z, toe, 2, z + 1, stone)
            s.box(toe, 3, z, toe, 3, z + 1, "stone_brick_stairs", facing=inward)
            s.box(toe, 7, z, toe, 7, z + 1, "stone_brick_stairs", facing=inward, half="top")
        for z in ribs[:-1]:
            # A small high window cut through a white panel, with a full block reveal.
            s.box(wall, 4, z + 3, wall, 4, z + 5, "air")
            s.box(inside, 4, z + 3, inside, 4, z + 5, "glass_pane", north="true", south="true")
            s.box(rib, 6, z + 2, rib, 6, z + 6, "quartz_stairs", facing=inward, half="top")
            s.box(rib, 7, z + 2, rib, 7, z + 6, white)
    # Independent gable ends; the front canopy has returns into the two masonry jambs.
    for z, lip in ((2, 1), (rear - 1, rear)):
        s.box(2, 1, z, right - 2, 7, z, white)
        s.box(2, 1, z, right - 2, 1, z, stone)
        s.box(2, 2, z, right - 2, 2, z, "orange_concrete")
        for x in (2, right - 2):
            s.box(x, 1, lip, x, 8, lip, stone)
        for x in range(1, right):
            rise = min(3, min(x - 1, right - 1 - x) // 2)
            crown = 8 + rise
            s.box(x, 7, z, x, crown, z, white)
            s.block(x, crown, lip, stone)
            # Close the vertical joint between the stepped coping stones.
            if 0 < rise < 4 and min(x - 1, right - 1 - x) in (2, 4, 6):
                s.block(x, crown - 1, lip, stone)
        for x in (center - 5, center + 5):
            s.box(x, 1, lip, x, 5, lip, white)
            s.block(x, 2, lip, "orange_concrete")
        s.box(center - 4, 7, z, center + 4, 8, z, "glass_pane", east="true", west="true")
        s.box(center - 4, 9, lip, center + 4, 9, lip, "quartz_slab", type="top")
        for x in (center - 5, center + 5):
            s.block(x, 8, lip, "quartz_stairs", half="top", facing="east" if x < center else "west")
    s.box(center - 3, 1, 2, center + 3, 4, 2, "air")
    for x in (center - 4, center + 4):
        s.box(x, 1, 1, x, 5, 2, "stripped_oak_log")
        s.box(x, 1, 0, x, 4, 0, "oak_trapdoor", facing="north", open="true")
    s.box(center - 5, 6, 0, center + 5, 6, 2, stone)
    s.box(center - 5, 5, 0, center + 5, 5, 0, "stone_brick_stairs", facing="south", half="top")
    for x in (center - 5, center + 5):
        s.block(x, 5, 0, stone)
        hanging_lantern(s, x, 4, 0)
    for x in (4, right - 6):
        s.box(x, 6, 1, x + 2, 6, 1, white)
        s.block(x + 1, 7, 1, white)
    # Low aisle roofs rise toward a narrower, continuously glazed ridge monitor.
    for x in range(right + 1):
        taper = min(x, right - x)
        if taper >= 6:
            continue
        y = 8 + taper // 2
        s.box(x, y, 2, x, y, rear - 1, stone if taper % 2 == 0 else "smooth_stone")
    for x in (5, right - 5):
        s.box(x, 11, 3, x, 11, rear - 2, "glass")
        for z in (3, 8, 13, 18, rear - 2):
            s.block(x, 11, z, "stripped_dark_oak_log")
    for z in (3, rear - 2):
        s.box(5, 11, z, right - 5, 11, z, white)
    s.box(4, 12, 2, right - 4, 12, rear - 1, "stone_brick_slab", type="bottom")
    # Dropped fittings serve the aisle, the receiving pallets and the hopper stations.
    for z in (5, 10, 15, 20):
        s.box(2, 7, z, right - 2, 7, z, "polished_andesite")
        for x in (6, center, right - 4):
            s.box(x, 5, z, x, 6, z, "chain", axis="y")
            hanging_lantern(s, x, 4, z)
    # Four independent sorting cells. Each pairs a receiving chest with hoppers.
    for z in (5, 10, 15, 20):
        s.box(center + 3, 1, z - 1, right - 3, 1, z - 1, "smooth_stone_slab", type="top")
        s.box(center + 3, 1, z - 1, center + 3, 1, z + 2, "smooth_stone")
        s.block(center + 3, 2, z - 1, "orange_concrete")
        for x, facing in ((center + 4, "east"), (center + 7, "west")):
            s.block(x, 1, z + 1, "hopper", facing=facing)
        for x, side in ((center + 5, "left"), (center + 6, "right")):
            s.block(x, 1, z + 1, "chest", facing="north", type=side)
        s.box(center + 3, 5, z - 1, right - 2, 5, z - 1, stone)
        hanging_lantern(s, center + 5, 4, z - 1)
    # Pallet storage and a receiving desk face the clear transport aisle.
    for x, z in ((4, 9), (6, 14), (4, 20)):
        s.box(x, 1, z, x + 1, 1, z + 2, "spruce_slab", type="top")
        s.box(x, 2, z, x + 1, 2, z + 1, "barrel", facing="up")
        s.block(x, 3, z + 1, "barrel", facing="north")
    s.box(4, 1, 4, 7, 1, 4, "polished_andesite")
    s.block(4, 2, 4, "lectern", facing="south")
    s.box(3, 1, rear - 2, center - 3, 1, rear - 2, "barrel", facing="north")
    for x in (6, 7):
        s.block(x, 2, rear - 2, "barrel", facing="north")
    for x in (center - 2, center + 2):
        s.box(x, 1, rear - 2, x, 4, rear - 2, "stripped_spruce_log")
    # The rear personnel doors connect the transport aisle to the outside apron.
    for x, hinge in ((center - 1, "left"), (center, "right")):
        for y, half in ((1, "lower"), (2, "upper")):
            s.block(x, y, rear - 1, "oak_door", facing="north", hinge=hinge, half=half)
    s.box(center - 2, 4, rear - 2, center + 2, 4, rear - 2, "stripped_spruce_log", axis="x")


def crane_bay(s, width, depth):
    c, end, rear = width // 2, width - 1, depth - 1
    dark, steel = "deepslate_bricks", "polished_andesite"
    s.box(1, 0, 0, end - 1, 0, rear, "smooth_stone")
    for x in range(2, end - 1):
        s.block(x, 0, 2, "yellow_concrete" if x % 2 else "black_concrete")
    walls(s, 2, end - 2, 3, rear - 1, 9, "bricks")
    s.box(3, 1, 3, end - 3, 8, 3, "air")
    for wall, outer in ((2, 1), (end - 2, end - 1)):
        for z in (3, 9, 15, rear - 2):
            s.box(outer, 1, z, outer, 9, z + 1, "yellow_concrete")
            s.box(outer, 1, z, outer, 2, z + 1, dark)
            s.box(outer, 9, z, outer, 9, z + 1, steel)
            for y in (4, 7):
                s.box(
                    outer,
                    y,
                    z,
                    outer,
                    y,
                    z + 1,
                    "spruce_trapdoor",
                    open="true",
                    facing="east" if wall == 2 else "west",
                )
        for z in (5, 11, 17):
            s.box(wall, 4, z, wall, 6, z + 2, "glass_pane", north="true", south="true")
            s.box(outer, 3, z, outer, 3, z + 2, "polished_andesite_slab", type="top")
            s.box(outer, 7, z, outer, 7, z + 2, "stone_brick_slab", type="bottom")
            s.block(outer, 6, z - 1, "dark_oak_stairs", half="top", facing="south")
            s.block(outer, 5, z, "dark_oak_stairs", half="top", facing="south")
    for z in (2, rear):
        for x in (2, end - 2):
            s.box(x, 1, z, x, 9, z, steel)
            s.block(x, 1, z, dark)
        s.box(1, 9, z, end - 1, 9, z, steel)
        s.box(0, 10, z, end, 10, z, "stone_brick_slab", type="top")
    s.box(0, 10, 2, end, 10, rear, "deepslate_tiles")
    s.box(5, 10, 6, end - 5, 10, rear - 4, "air")
    for x in (4, end - 4):
        s.box(x, 11, 5, x, 12, rear - 3, "glass")
        for z in (5, 11, rear - 3):
            s.box(x, 11, z, x, 12, z, steel)
    for z in (5, rear - 3):
        s.box(4, 11, z, end - 4, 12, z, "glass")
    s.box(3, 13, 4, end - 3, 13, rear - 2, "deepslate_tile_slab", type="bottom")
    # The gantry is independent of the building frame. Its trolley hangs above a clear timber deck.
    s.box(c - 3, 0, 6, c + 3, 0, 16, "spruce_planks")
    for x in (4, end - 4):
        s.box(x, 1, 6, x, 2, 7, dark)
        s.box(x, 3, 6, x, 7, 7, "yellow_concrete")
        s.box(x, 7, 5, x, 7, 8, "orange_terracotta")
        s.block(x, 4, 5, "oak_trapdoor", open="true", facing="north")
    s.box(4, 8, 6, end - 4, 8, 7, "yellow_concrete")
    s.box(c - 1, 8, 6, c + 1, 9, 7, steel)
    s.box(c, 4, 7, c, 7, 7, "chain", axis="y")
    s.block(c, 3, 7, "grindstone", face="ceiling", facing="north")
    # Operator's cab and two rear pallet racks; the cab has a climbable ladder.
    for x in (3, 7):
        s.box(x, 1, rear - 5, x, 6, rear - 5, "stripped_dark_oak_log")
    s.box(3, 4, rear - 5, 7, 4, rear - 2, "spruce_planks")
    s.box(3, 5, rear - 5, 6, 5, rear - 5, "spruce_fence")
    s.block(4, 5, rear - 3, "cartography_table")
    for y in range(1, 6):
        s.block(7, y, rear - 6, "ladder", facing="north")
    for x in (c, c + 4):
        for side in (x, x + 3):
            s.box(side, 1, rear - 3, side, 5, rear - 3, "stripped_dark_oak_log")
        for y in (1, 4):
            s.box(x + 1, y, rear - 3, x + 2, y, rear - 2, "spruce_slab", type="top")
            s.box(x + 1, y + 1, rear - 3, x + 2, y + 1, rear - 3, "barrel", facing="north")
    for z in (4, 9, 14, 19, rear - 2):
        s.box(2, 9, z, end - 2, 9, z, steel)
        for x in (5, c, c + 5):
            s.box(x, 5, z, x, 8, z, "chain", axis="y")
            hanging_lantern(s, x, 4, z)


def cold_store(s, width, depth):
    c, end, rear = width // 2, width - 1, depth - 1
    shell, steel = "clay", "polished_andesite"
    s.box(1, 0, 1, end - 1, 0, rear, "smooth_stone")
    walls(s, 2, end - 2, 3, rear - 1, 8, shell)
    for wall, pier, inset in ((2, 1, 3), (end - 2, end - 1, end - 3)):
        s.box(pier, 1, 3, pier, 1, rear - 1, steel)
        for z in (3, 9, 15, rear - 2):
            s.box(pier, 1, z, pier, 8, z + 1, shell)
            for y in (1, 7):
                s.box(pier, y, z, pier, y, z + 1, steel)
        for z in (5, 11, 17):
            s.box(wall, 3, z, wall, 4, z + 2, "air")
            s.box(inset, 3, z, inset, 4, z + 2, "light_blue_stained_glass_pane", north="true", south="true")
            s.box(pier, 2, z, pier, 2, z + 2, "polished_andesite_slab", type="top")
    # The roller shutter is partly raised. Its heavy jambs, bumpers and head project in front of it.
    s.box(c - 2, 1, 3, c + 2, 5, 3, "air")
    for x in (c - 3, c + 3):
        s.box(x, 1, 1, x, 6, 3, "polished_deepslate")
        s.block(x, 2, 1, "yellow_concrete")
    s.box(c - 3, 6, 1, c + 3, 6, 3, "polished_deepslate")
    s.box(c - 2, 5, 3, c + 2, 6, 3, "iron_block")
    s.box(c - 2, 4, 3, c + 2, 4, 3, "light_gray_stained_glass_pane", east="true", west="true")
    for x in (3, end - 3):
        s.box(x, 3, 2, x, 5, 2, steel)
        for y in (3, 4):
            s.block(x, y, 1, "iron_trapdoor", open="true", facing="north")
    s.box(c - 3, 8, 3, c + 3, 8, 3, "light_blue_stained_glass_pane", east="true", west="true")
    s.box(0, 9, 2, end, 9, rear, "smooth_stone")
    s.box(2, 10, 3, end - 2, 10, rear - 1, steel)
    for x in (4, end - 6):
        s.box(x, 11, 8, x + 2, 12, 12, "polished_deepslate")
        for y in (11, 12):
            s.box(x, y, 7, x + 2, y, 7, "deepslate_tile_slab", type="top")
        s.box(x - 1, 13, 7, x + 3, 13, 13, "polished_andesite_slab", type="bottom")
    for z in (6, 10, 15, 19):
        s.box(2, 8, z, end - 2, 8, z, steel)
        for x in (4, end - 4):
            s.box(x, 5, z, x, 7, z, "chain", axis="y")
            s.block(x, 4, z, "sea_lantern")
        s.block(c - 2, 0, z, "sea_lantern")
    s.box(3, 1, rear - 2, end - 3, 5, rear - 2, "packed_ice")
    paired_doors(s, c - 1, 0, rear - 1, "birch")
    s.box(c - 1, 1, rear - 2, c, 2, rear - 2, "air")
    for x in (c - 2, c + 2):
        for z in range(4, rear - 2):
            if s.blocks.get((x, 0, z), ("air",))[0] != "sea_lantern":
                s.block(x, 0, z, "yellow_terracotta")
    # A roller conveyor and transfer pallets leave a lane down either side.
    s.box(c, 1, 8, c, 1, 15, "polished_andesite")
    s.box(c, 2, 8, c, 2, 15, "iron_trapdoor", half="bottom")
    s.block(c, 2, 13, "white_concrete")
    for z in (7, 13, 18):
        s.box(3, 1, z, 4, 1, z + 1, "spruce_slab", type="top")
        s.box(3, 2, z, 4, 2, z + 1, "white_concrete")
        s.box(end - 4, 1, z, end - 3, 2, z, "barrel", facing="west")
    for x in (c - 2, c + 2):
        s.block(x, 5, 2, steel)
        hanging_lantern(s, x, 4, 2)


FREIGHT_BUILDINGS = {
    "siding": rail_siding, "containers": container_row, "hall": sorting_hall,
    "crane": crane_bay, "cold": cold_store,
}


def masonry_office(s, width, depth, relay):
    c, right, rear = width // 2, width - 3, depth - 3
    stone, dark = "stone_bricks", "deepslate_bricks"
    s.box(c - 2, 0, 0, c + 2, 0, 2, stone)
    s.box(1, 0, 2, right + 1, 0, rear + 1, stone)
    walls(s, 2, right, 3, rear, 6, "bricks")
    for wall, pier, side in ((2, 1, "east"), (right, right + 1, "west")):
        s.box(pier, 1, 3, pier, 1, rear, dark)
        for z in (3, 9, 15, rear):
            s.box(pier, 1, z, pier, 7, z, dark if relay else "nether_bricks")
            s.block(pier, 1, z, dark)
            s.block(pier, 6, z, "deepslate_brick_stairs", facing=side, half="top")
        for z in (5, 11, 17):
            if z + 1 >= rear:
                continue
            s.box(wall, 2, z, wall, 4, z + 1, "gray_stained_glass_pane", north="true", south="true")
            for y in (1, 5):
                s.box(pier, y, z, pier, y, z + 1, "polished_andesite_slab", type="top" if y == 1 else "bottom")
    for z, edge in ((3, 2), (rear, rear + 1)):
        for x in (2, right):
            s.box(x, 1, edge, x, 7, edge, dark if relay else "nether_bricks")
            s.block(x, 1, edge, dark)
        for x in (c - 2, c + 2):
            s.box(x, 1, edge, x, 4, edge, dark)
        s.box(c - 2, 4, edge, c + 2, 4, edge, dark)
    paired_doors(s, c - 1, 0, 3, "birch" if relay else "oak")
    s.box(c - 2, 4, 1, c + 2, 4, 1, "deepslate_bricks")
    for x in (c - 2, c + 2):
        hanging_lantern(s, x, 3, 1)
    if relay:
        s.box(0, 7, 2, right + 2, 7, rear + 1, stone)
        s.box(1, 8, 2, right + 1, 8, rear + 1, "deepslate_tiles")
        s.box(2, 9, 3, right, 9, rear, "deepslate_tiles")
        s.box(4, 10, 5, right - 2, 10, rear - 2, "deepslate_tile_slab", type="bottom")
        s.box(c - 2, 9, 3, c + 2, 9, 3, "deepslate_brick_slab", type="top")
        s.block(c + 2, 10, rear - 4, "polished_andesite")
        s.box(c + 2, 11, rear - 4, c + 2, 13, rear - 4, "iron_bars")
        s.block(c + 2, 14, rear - 4, "redstone_torch")
    else:
        pitched_roof(
            s, 1, right + 1, 3, rear, 7, "bricks", "deepslate_tiles", "deepslate_tile_stairs", "deepslate_tile_slab"
        )
        for z in (3, rear):
            s.box(c - 1, 7, z, c + 1, 8, z, "gray_stained_glass_pane", east="true", west="true")
    for z in (5, 9, 13, rear - 2):
        s.box(2, 6, z, right, 6, z, "dark_oak_log", axis="x")
        for x in (c - 3, c + 2):
            s.block(x, 5, z, "chain", axis="y")
            hanging_lantern(s, x, 4, z)


def guard_barracks(s, width, depth):
    masonry_office(s, width, depth, False)
    c, right, rear = width // 2, width - 3, depth - 3
    # Two bunk rooms along one wall; short partition returns keep the aisle open.
    for z in (6, 12):
        s.box(3, 1, z - 1, c - 2, 3, z - 1, "bricks")
        s.box(3, 4, z - 1, c - 2, 4, z - 1, "deepslate_brick_slab", type="bottom")
        for x in (3, 6):
            s.box(x, 1, z + 1, x, 4, z + 1, "stripped_spruce_log")
        for y in (1, 3):
            s.box(4, y, z + 1, 5, y, z + 2, "red_wool")
            s.box(3, y, z + 2, 3, y, z + 2, "white_wool")
        s.box(6, 1, z, 6, 3, z, "ladder", facing="north")
        s.block(3, 1, z + 3, "barrel", facing="east")
    for z in (6, 12):
        s.block(4, 3, z - 1, "ochre_froglight")
    s.box(right - 2, 1, 7, right - 1, 1, 10, "oak_planks")
    for z in (7, 10):
        s.block(right - 3, 1, z, "spruce_stairs", facing="west")
    s.block(right - 1, 1, 14, "cartography_table")
    for x in range(c - 3, c + 2):
        s.box(x, 1, rear - 1, x, 3, rear - 1, "barrel", facing="north")
        s.block(x, 4, rear - 1, "spruce_slab", type="bottom")


def security_relay(s, width, depth):
    masonry_office(s, width, depth, True)
    c, right, rear = width // 2, width - 3, depth - 3
    for z in (6, 7, 10, 11):
        s.block(3, 1, z, "polished_andesite")
        s.block(3, 2, z, "comparator", facing="east", mode="compare")
        s.block(2, 3, z, "ochre_froglight")
    for z in (7, 11):
        s.block(5, 1, z, "spruce_stairs", facing="east")
    for x in (3, c):
        s.box(x, 1, rear - 1, x, 4, rear - 1, "polished_blackstone")
        for y in (1, 2, 3):
            s.block(x, y, rear - 2, "iron_trapdoor", open="true", facing="north")
        s.block(x, 3, rear - 1, "ochre_froglight")
    for z in (8, 13):
        s.block(right, 3, z, "redstone_lamp")
        s.block(right + 1, 3, z, "redstone_wall_torch", facing="east")
    s.box(right - 1, 1, 7, right - 1, 2, 8, "barrel", facing="west")
    s.block(right - 1, 1, 12, "cartography_table")
    s.block(right - 2, 1, 12, "spruce_stairs", facing="west")


def scanner_court(s, width, depth):
    c, end, rear = width // 2, width - 1, depth - 1
    dark, steel = "deepslate_bricks", "polished_andesite"
    s.box(1, 0, 1, end - 1, 0, rear - 1, steel)
    for x in (c - 2, c + 2):
        s.box(x, 0, 1, x, 0, rear, "smooth_quartz")
    for wall, pier in ((2, 1), (end - 2, end - 1)):
        s.box(wall, 1, 3, wall, 6, rear - 2, "smooth_stone")
        for z in (3, 9, 15, rear - 2):
            s.box(pier, 1, z, pier, 7, z, dark)
            s.block(pier, 1, z, steel)
        for z in (5, 11, 17):
            s.box(wall, 3, z, wall, 5, z + 2, "glass_pane", north="true", south="true")
            s.box(pier, 2, z, pier, 2, z + 2, "polished_andesite_slab", type="top")
    for z in (3, rear - 2):
        for x in (2, end - 2):
            s.box(x, 1, z - 1, x, 7, z, dark)
        s.box(2, 7, z, end - 2, 7, z, dark)
    # Pedestrians can take the straight screening lane or pass through the queuing pen.
    for z in (6, 16):
        for x in (c - 2, c + 2):
            s.box(x, 1, z, x, 4, z + 1, "red_nether_bricks")
            s.box(x, 2, z - 1, x, 3, z - 1, "red_stained_glass_pane", east="true", west="true")
        s.box(c - 2, 5, z, c + 2, 5, z + 1, "red_nether_bricks")
        s.box(c - 1, 4, z, c + 1, 4, z, "redstone_block")
        s.box(c - 1, 4, z - 1, c + 1, 4, z - 1, "red_stained_glass_pane", east="true", west="true")
    s.box(c + 3, 1, 5, c + 3, 1, 12, "oak_fence")
    s.box(c + 3, 1, 14, c + 3, 1, 19, "oak_fence")
    s.box(c + 4, 1, 12, end - 3, 1, 12, "oak_fence")
    s.box(3, 1, 10, 3, 1, 15, "spruce_planks")
    s.box(4, 1, 15, 5, 1, 15, "spruce_planks")
    s.block(3, 2, 12, "lectern", facing="east")
    s.block(4, 1, 13, "spruce_stairs", facing="east")
    for z in (6, 7, 8):
        s.block(3, 1, z, "hopper", facing="down")
    for x in (4, end - 4):
        s.box(x, 1, rear - 3, x + 1, 2, rear - 3, "barrel", facing="north")
    s.box(0, 8, 2, end, 8, rear - 1, dark)
    s.box(3, 9, 4, end - 3, 9, rear - 3, steel)
    s.box(c - 2, 8, 6, c + 2, 9, rear - 5, "glass")
    for z in (4, 9, 14, 19):
        s.box(2, 7, z, end - 2, 7, z, steel)
        for x in (4, c, end - 4):
            s.box(x, 5, z, x, 6, z, "chain", axis="y")
            hanging_lantern(s, x, 4, z)


def watch_platform(s, width, depth):
    c, end, rear = width // 2, width - 1, depth - 2
    left, right, front = 5, end - 2, 5
    dark, stone = "deepslate_bricks", "stone_bricks"
    s.box(1, 0, 1, end - 1, 0, rear + 1, stone)
    walls(s, left, right, front, rear, 3, "smooth_stone")
    s.box(c - 1, 1, front, c + 1, 2, front, "air")
    for x, pier in ((left, left - 1), (right, right + 1)):
        for z in (front, front + 5, rear):
            s.box(pier, 1, z, pier, 4, z, dark)
        s.box(x, 2, front + 2, x, 3, front + 4, "glass_pane", north="true", south="true")
    s.box(right - 3, 2, front, right - 1, 3, front, "glass_pane", east="true", west="true")
    s.box(right - 3, 1, front - 1, right - 1, 1, front - 1, "polished_andesite_slab", type="top")
    for x in (left, right):
        for z in (front, rear):
            s.box(x, 1, z, x, 9, z, dark)
            s.box(x, 6, z, x, 9, z, "dark_oak_log")
    s.box(left - 1, 4, front - 1, right + 1, 4, rear + 1, dark)
    s.box(left, 4, front, right, 4, rear, "spruce_planks")
    for z in (front - 1, rear + 1):
        s.box(left, 5, z, right, 5, z, "spruce_fence")
    for x in (left - 1, right + 1):
        s.box(x, 5, front, x, 5, rear, "spruce_fence")
    # Four continuous risers and a return landing open onto the lookout deck.
    for i in range(4):
        z = 3 + i
        if i:
            s.box(1, 1, z, 3, i, z, stone)
        s.box(1, 1 + i, z, 3, 1 + i, z, "stone_brick_stairs", facing="south")
        s.block(0, 1 + i, z, "stone_brick_wall")
    s.box(1, 1, 7, left, 4, 9, stone)
    s.box(left - 1, 5, 7, left - 1, 6, 9, "air")
    s.box(1, 5, 9, 3, 5, 9, "stone_brick_wall")
    s.box(1, 5, 7, 1, 5, 8, "stone_brick_wall")
    for x in (left - 1, right + 1):
        for z in (front - 1, rear + 1):
            s.box(x, 6, z, x, 9, z, "dark_oak_log")
    s.box(left - 2, 10, front - 2, right + 2, 10, rear + 1, "red_concrete")
    s.box(left - 1, 11, front - 1, right + 1, 11, rear, "red_wool")
    s.box(left + 1, 12, front + 1, right - 1, 12, rear - 2, "red_concrete")
    s.box(left + 1, 5, rear - 1, right - 1, 5, rear - 1, "spruce_stairs", facing="south")
    s.block(right - 1, 5, front + 1, "cartography_table")
    s.box(right - 1, 1, rear - 2, right - 1, 2, rear - 1, "barrel", facing="north")
    s.box(left + 1, 1, front + 2, left + 1, 1, front + 4, "spruce_planks")
    for z in (front + 2, rear - 2):
        s.box(left, 9, z, right, 9, z, "dark_oak_log", axis="x")
        for x in (left + 1, right - 1):
            s.block(x, 8, z, "chain", axis="y")
            hanging_lantern(s, x, 7, z)
            s.block(x, 3, z, "lantern", hanging="true")
    for z in (front + 1, front + 5, rear - 1):
        s.block(c + 1, 4, z, "ochre_froglight")
    for x in (2, 3):
        s.block(x, 1, 2, "polished_andesite_slab", type="bottom")
    s.block(3, 2, 3, "stone_brick_wall")
    s.block(3, 3, 3, "lantern")
    for x, z in ((4, 11), (right, 4)):
        s.block(x, 3, z, dark)
        hanging_lantern(s, x, 2, z)
    s.sign(right, 2, front - 1, "Watch Platform", "BONDED", facing="north")


def walled_depot(s, width, depth):
    c, end, rear = width // 2, width - 1, depth - 1
    dark = "deepslate_bricks"
    s.box(1, 0, 1, end - 1, 0, rear, "stone_bricks")
    walls(s, 2, end - 2, 3, rear - 1, 7, "red_terracotta")
    s.box(3, 1, 3, end - 3, 6, 3, "air")
    for wall, pier in ((2, 1), (end - 2, end - 1)):
        for z in (3, 9, 15, rear - 1):
            s.box(pier, 1, z, pier, 7, z + 1, dark)
            s.box(wall, 1, z, wall, 7, z, dark)
            s.block(pier, 2, z, "polished_deepslate_stairs", facing="east" if pier == 1 else "west")
        for z in (5, 11, 17):
            s.box(wall, 3, z, wall, 5, z + 2, "glass_pane", north="true", south="true")
            s.box(pier, 2, z, pier, 2, z + 2, "deepslate_brick_slab", type="top")
    pitched_roof(
        s,
        1,
        end - 1,
        3,
        rear - 1,
        7,
        "red_terracotta",
        "deepslate_tiles",
        "deepslate_tile_stairs",
        "deepslate_tile_slab",
    )
    s.box(c - 1, 8, 3, c + 1, 9, 3, "glass_pane", east="true", west="true")
    # Open-topped aggregate bins line one wall, and a timber inspection shelter occupies the other.
    for z, load in ((5, "cobblestone"), (10, "coal_block"), (15, "raw_copper_block")):
        s.box(end - 6, 1, z, end - 3, 2, z + 3, "red_terracotta")
        s.box(end - 5, 2, z + 1, end - 4, 2, z + 2, load)
        s.box(end - 6, 1, z, end - 3, 1, z, "spruce_trapdoor", open="true", facing="north")
    for x in (3, 7):
        s.box(x, 1, 4, x, 4, 4, "stripped_oak_log")
        s.box(x, 1, 9, x, 4, 9, "stripped_oak_log")
    s.box(3, 5, 4, 7, 5, 9, "oak_trapdoor", half="top")
    s.box(3, 1, 6, 3, 1, 8, "cartography_table")
    s.block(5, 5, 6, "ochre_froglight")
    for z in (7, 12, 17):
        s.block(end - 6, 3, z, "lantern")
    for x, z in ((4, 12), (5, 17), (c, 18)):
        s.box(x, 1, z, x + 1, 1, z + 1, "spruce_slab", type="top")
        s.box(x, 2, z, x + 1, 2, z + 1, "barrel", facing="north")
    s.block(6, 3, 17, "lantern")
    s.box(4, 1, rear - 2, end - 4, 1, rear - 2, "barrel", facing="north")
    s.box(4, 3, rear - 2, end - 4, 3, rear - 2, "spruce_slab", type="top")
    for z in (5, 10, 15, 20):
        s.box(2, 7, z, end - 2, 7, z, "spruce_log", axis="x")
        for x in (4, c, end - 4):
            s.box(x, 5, z, x, 6, z, "chain", axis="y")
            hanging_lantern(s, x, 4, z)


BONDED_BUILDINGS = {
    "barracks": guard_barracks, "scanners": scanner_court, "tower": watch_platform,
    "depot": walled_depot, "relay": security_relay,
}


def bonded_shell(s, width, depth, design):
    c, end, rear = width // 2, width - 1, depth - 1
    brick, steel, dark = "deepslate_bricks", "polished_andesite", "polished_deepslate"
    s.box(1, 0, 0, end - 1, 0, rear, "stone_bricks")
    s.box(1, 1, 3, end - 1, 1, rear - 3, "stone_bricks")
    s.box(3, 1, 4, end - 3, 1, rear - 4, "polished_andesite")
    for z, step in ((2, "south"), (rear - 2, "north")):
        s.box(c - 2, 1, z, c + 2, 1, z, "polished_andesite_stairs", facing=step)
    walls(s, 2, end - 2, 4, rear - 4, 8, brick)
    for x, pier, foot, direction in ((2, 1, 0, "east"), (end - 2, end - 1, end, "west")):
        s.box(x, 6, 4, x, 6, rear - 4, "red_terracotta")
        for z in (4, 10, 16, rear - 5):
            s.box(pier, 1, z, pier, 8, z + 1, dark)
            s.box(foot, 1, z, foot, 2, z + 1, brick)
            s.box(foot, 3, z, foot, 3, z + 1, "deepslate_brick_stairs", facing=direction)
            s.box(foot, 8, z, foot, 8, z + 1, "deepslate_brick_stairs", facing=direction, half="top")
            if design == "vault":
                s.box(pier, 6, z, pier, 6, z + 1, "red_terracotta")
        for z in (7, 13, 19):
            s.box(
                x,
                3,
                z,
                x,
                5,
                z + 1,
                "iron_bars" if design == "vault" else "gray_stained_glass_pane",
                north="true",
                south="true",
            )
            s.box(pier, 2, z, pier, 2, z + 1, "polished_deepslate_slab", type="top")
    for z, lip, outward in ((4, 3, "north"), (rear - 4, rear - 3, "south")):
        s.box(2, 6, z, end - 2, 6, z, "red_terracotta")
        for x in (2, c - 3, c + 3, end - 2):
            s.box(x, 1, lip, x, 8, lip, dark)
            s.block(x, 1, lip, steel)
        for x in (3, end - 4):
            s.box(
                x,
                3,
                z,
                x + 1,
                5,
                z,
                "iron_bars" if design == "vault" else "gray_stained_glass_pane",
                east="true",
                west="true",
            )
            s.box(x, 2, lip, x + 1, 2, lip, "deepslate_brick_slab", type="top")
            s.box(x, 6, lip, x + 1, 6, lip, "deepslate_brick_slab", type="bottom")
        for x in (c - 2, c + 2):
            s.box(x, 2, lip, x, 6, lip, steel if design == "vault" else "red_nether_bricks")
        s.box(c - 2, 6, lip, c + 2, 6, lip, steel if design == "vault" else "red_nether_bricks")
        s.box(c - 3, 7, lip, c + 3, 7, lip, brick)
        s.box(c - 1, 2, z, c + 1, 4, z, "air")
        if design == "vault":
            s.box(c - 1, 1, z, c, 1, z, "redstone_block")
        paired_doors(
            s,
            c - 1,
            1,
            z,
            "iron" if design == "vault" else "crimson",
            facing="south" if outward == "north" else "north",
        )
        for x in (c - 3, c + 3):
            edge = lip + (-1 if outward == "north" else 1)
            s.block(x, 5, edge, dark)
            hanging_lantern(s, x, 4, edge)
    s.box(0, 9, 3, end, 9, rear - 3, "deepslate_tiles")
    s.box(1, 10, 4, end - 1, 10, rear - 4, brick)
    for z in (6, 11, 16, rear - 6):
        s.box(2, 8, z, end - 2, 8, z, dark)
        for x in (4, c, end - 4):
            s.box(x, 6, z, x, 7, z, "chain", axis="y")
            hanging_lantern(s, x, 5, z)
    s.sign(
        c - 3,
        3,
        2,
        {
            "translate": "map.craftov.site."
            + {"vault": "bonded_vault", "sealed": "sealed_freight", "archive": "customs_archive"}[design]
        },
        "BONDED",
        facing="north",
    )
    s.sign(c - 3, 3, rear - 2, "BONDED", "EXIT", facing="south")


def bonded_vault(s, width, depth):
    bonded_shell(s, width, depth, "vault")
    c, end, rear = width // 2, width - 1, depth - 1
    for x in (3, c - 3, c + 2, end - 4):
        s.box(x, 11, 5, x + 1, 11, rear - 5, "deepslate_tile_slab", type="bottom")
    # Raised armoured lintel: a deep vent grille between two full-height returns.
    for z, lip in ((4, 3), (rear - 4, rear - 3)):
        s.box(c - 5, 9, z, c + 5, 12, z, "polished_deepslate")
        for x in (c - 5, c + 5):
            s.box(x, 2, lip, x, 12, lip, "deepslate_tiles")
            s.block(x, 6, lip, "red_terracotta")
        for y in (10, 11):
            s.box(c - 4, y, lip, c + 4, y, lip, "deepslate_tile_slab", type="top")
        s.box(c - 5, 12, lip, c + 5, 12, lip, "stone_brick_slab", type="top")
    for x in (c - 5, c + 5):
        s.box(x, 11, 4, x, 12, rear - 4, "deepslate_tiles")
    s.box(c - 5, 13, 4, c + 5, 13, rear - 4, "deepslate_brick_slab", type="bottom")
    for z in (7, 11, 15, 19):
        s.box(c - 2, 13, z, c + 2, 13, z, "polished_andesite")
    for wall in (3, end - 5):
        for z in (7, 12, 17):
            s.box(wall, 2, z, wall + 2, 4, z, "red_terracotta")
            s.box(wall + 1, 2, z, wall + 1, 3, z, "iron_bars", east="true", west="true")
            s.block(wall + 1, 3, z + 1, "ochre_froglight")
    # Two lockable cages with a one-block inspection opening looking onto the bypass aisle.
    for z in (8, 15):
        for x in (c - 2, c + 2):
            s.box(x, 2, z, x, 4, z + 3, "iron_bars", north="true", south="true")
        for face in (z, z + 3):
            s.box(c - 2, 2, face, c + 2, 4, face, "iron_bars", east="true", west="true")
            s.box(c - 3, 5, face, c + 3, 5, face, "polished_andesite_slab", type="bottom")
        s.box(c - 2, 2, z + 1, c - 2, 3, z + 1, "air")
        s.box(c - 1, 2, z + 1, c + 1, 2, z + 1, "barrel", facing="south")
    s.box(c - 1, 1, 12, c + 1, 1, 14, "red_terracotta")
    for x in (c - 3, c + 3):
        for z in (8, 14, 20):
            s.block(x, 1, z, "ochre_froglight")


def sealed_freight(s, width, depth):
    bonded_shell(s, width, depth, "sealed")
    c, end, rear = width // 2, width - 1, depth - 1
    for x in (c - 4, c + 4):
        for z in range(6, rear - 5):
            s.block(x, 9, z, "glass")
            s.block(x, 10, z, "glass")
        for lip in (x - 1, x + 1):
            s.box(lip, 11, 5, lip, 11, rear - 5, "deepslate_tile_slab", type="bottom")
    for wall, pier in ((2, 1), (end - 2, end - 1)):
        for z in (6, 12, 18):
            s.box(wall, 3, z, wall, 5, z + 2, "glass_pane", north="true", south="true")
            s.box(pier, 2, z, pier, 2, z + 2, "polished_andesite_slab", type="top")
            s.box(pier, 6, z, pier, 6, z + 2, "red_nether_brick_slab", type="top")
    for z in (3, rear - 3):
        for x in (3, end - 5):
            s.box(x, 3, z, x + 2, 4, z, "glass_pane", east="true", west="true")
            s.box(x, 5, z, x + 2, 5, z, "polished_deepslate")
    # Four separately framed shipping crates on pallets. Their doors all face a working aisle.
    for left, body, shutter in (
        (3, "green_terracotta", "spruce_trapdoor"),
        (end - 7, "orange_terracotta", "acacia_trapdoor"),
    ):
        for z in (7, 15):
            s.box(left, 2, z, left + 4, 2, z + 5, "spruce_slab", type="top")
            s.box(left + 1, 3, z, left + 3, 5, z + 4, body)
            for x in (left, left + 4):
                for edge in (z, z + 4):
                    s.box(x, 2, edge, x, 5, edge, "polished_andesite")
                s.box(x, 6, z, x, 6, z + 4, "polished_andesite_slab", type="bottom")
            s.box(left + 1, 3, z - 1, left + 3, 4, z - 1, shutter, open="true", facing="north")
    for x in (c - 2, c + 2):
        for z in range(5, rear - 4):
            s.block(x, 1, z, "yellow_concrete" if z % 2 else "gray_concrete")
    for x in (5, end - 5):
        s.block(x, 2, 13, "polished_andesite")
        s.block(x, 3, 13, "lantern")
    for x in (4, end - 4):
        s.box(x, 2, rear - 6, x + 1, 3, rear - 6, "barrel", facing="north")


def customs_archive(s, width, depth):
    bonded_shell(s, width, depth, "archive")
    c, end, rear = width // 2, width - 1, depth - 1
    for x in (2, end - 2):
        s.box(x, 10, 3, x, 10, rear - 3, "deepslate_tiles")
        s.box(x, 6, 2, x, 7, 2, "red_wall_banner", facing="north")
    s.box(4, 11, 4, end - 4, 11, rear - 4, "deepslate_tiles")
    s.box(5, 12, 5, end - 5, 12, rear - 5, "deepslate_tile_slab", type="bottom")
    for z in (3, rear - 3):
        s.box(c - 4, 10, z, c + 4, 10, z, "red_nether_bricks")
        s.box(c - 3, 11, z, c + 3, 11, z, "deepslate_bricks")
        s.box(c - 2, 12, z, c + 2, 12, z, "deepslate_brick_slab", type="bottom")
    for wall in (2, end - 2):
        for z in (7, 13, 19):
            s.box(wall, 3, z, wall, 6, z + 1, "gray_stained_glass_pane", north="true", south="true")
    for x in (3, end - 6):
        for z in (9, 15):
            s.box(x, 2, z, x + 3, 4, z + 2, "bookshelf")
            s.box(x, 5, z, x + 3, 5, z + 2, "spruce_slab", type="bottom")
            s.box(x, 2, z - 1, x + 3, 3, z - 1, "crimson_trapdoor", open="true", facing="north")
            s.block(x + 1, 5, z + 1, "lectern", facing="south")
        s.block(x + 1, 2, rear - 6, "barrel", facing="north")
    s.box(3, 2, 6, c - 2, 2, 6, "spruce_planks")
    s.block(4, 3, 6, "lectern", facing="north")
    s.block(c - 2, 3, 6, "lantern")
    s.block(c - 2, 2, 7, "spruce_stairs", facing="south")


HIGH_BUILDINGS = {"vault": bonded_vault, "sealed": sealed_freight, "archive": customs_archive}

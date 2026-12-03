"""Frostfield templates and their local gameplay markers."""

STONE = "stone_bricks"
FRAME = "polished_deepslate"
PANEL = "light_gray_concrete"
TRIM = "smooth_stone"
LAMP = "sea_lantern"
SNOW = "snow"

SIZES = {
    "cabin": (17, 13, 13), "weather": (25, 15, 17), "pump": (25, 13, 17),
    "depot": (39, 17, 25), "grid": (39, 15, 25),
    "station": (35, 12, 27), "entry": (17, 13, 13),
}
ROOMS = ("cold", "archive", "clean", "power", "workshop", "observation", "armory", "containment")
ROOM_NAMES = ("Cold Storage", "Archive", "Cleanroom", "Power", "Workshop", "Observation", "Armory", "Containment")


def trim_roof(s, w, d, base, steps, block):
    for step in range(steps):
        x, z = 1 + step * 2, step * 2
        s.box(x, base + step, z, w - 1 - x, base + step, d - 1 - z, block)
        for px in range(x, w - x):
            for pz in range(z, d - z):
                s.block(px, base + step + 1, pz, SNOW, layers=str(1 + (px + pz * 3) % 3))


def shell(s, w, d, h, wall, trim, stripe, glazed="gray_stained_glass"):
    c = w // 2
    s.box(0, 0, 0, w - 1, 0, d - 1, TRIM)
    for z in (2, d - 2):
        s.box(1, 1, z, w - 2, 2, z, STONE)
        s.box(1, 3, z, w - 2, h, z, wall)
        s.box(1, 3, z, w - 2, 3, z, stripe)
        for x in range(5, w - 5, 7):
            if abs(x - c) <= 3 and z == 2:
                continue
            s.box(x, 4, z, x + 2, min(h - 1, 5), z, "air")
            backing = z + 1 if z == 2 else z - 1
            s.box(x, 4, backing, x + 2, min(h - 1, 5), backing, glazed)
    for x in (1, w - 2):
        s.box(x, 1, 3, x, 2, d - 3, STONE)
        s.box(x, 3, 3, x, h, d - 3, wall)
        s.box(x, 3, 3, x, 3, d - 3, stripe)
        for z in range(5, d - 4, 6):
            s.box(x, 4, z, x, min(h - 1, 5), z + 1, "air")
            s.box(x + (1 if x == 1 else -1), 4, z, x + (1 if x == 1 else -1),
                  min(h - 1, 5), z + 1, glazed)
    for x in sorted({2, c - 4, c + 4, w - 3, *(range(7, w - 6, 10))}):
        if abs(x - c) <= 3:
            continue
        s.box(x, 1, 0, x + 1, h + 1, 2, trim)
        s.box(x, 1, 0, x + 1, 2, 2, FRAME)
    for x in (2, w - 3):
        s.box(x, 1, d - 3, x, h, d - 1, trim)
    s.box(c - 2, 1, 2, c + 2, 3, 2, "air")
    s.box(c - 3, 4, 0, c + 3, 4, 2, "polished_andesite_slab", type="top")
    for x in (c - 3, c + 3):
        s.block(x, 3, 1, LAMP)
        s.block(x, 2, 1, "iron_bars")


def gable(s, w, d, base):
    for x in range(w):
        rise = min(4, min(x, w - 1 - x) // 2)
        s.box(x, base + rise, 0, x, base + rise, d - 1, "spruce_planks")
        s.box(x, base + rise + 1, 0, x, base + rise + 1, d - 1, SNOW, layers="2")
        for z in (2, d - 2):
            s.box(x, base, z, x, base + rise, z, "spruce_planks")


def rack_sites(s, columns, rows, max_count):
    sites = []
    for z in rows:
        for x in columns:
            # The lit floor marks the ends of loading racks and leaves a walkable aisle on either side.
            s.block(x, 0, z, "polished_andesite")
            sites.extend([(x, 1, z), (x, 2, z)])
    return sites[:max_count]


def exterior(name, s):
    w, _, d = SIZES[name]
    c = w // 2
    if name in ("cabin", "entry"):
        shell(s, w, d, 5, "spruce_planks", "stripped_spruce_log", "dark_oak_planks")
        gable(s, w, d, 6)
        s.box(w - 5, 6, d - 4, w - 4, 11, d - 3, STONE)
        s.box(2, 0, 0, w - 3, 0, 1, "spruce_planks")
        s.box(2, 4, 0, w - 3, 4, 1, "spruce_slab", type="top")
        if name == "entry":
            s.box(c - 2, 1, d - 2, c + 2, 3, d - 2, "air")
        else:
            for x in (4, w - 5):
                s.box(x, 1, 9, x + 1, 1, 10, "spruce_planks")
                s.block(x, 2, 10, "flower_pot")
        sites = rack_sites(s, (4, w - 5), (5, 8), 8) if name == "cabin" else []
    elif name in ("weather", "pump"):
        pump = name == "pump"
        shell(s, w, d, 6, "light_blue_concrete" if pump else PANEL,
              FRAME if pump else "polished_andesite", "cyan_terracotta" if pump else "blue_terracotta")
        trim_roof(s, w, d, 7, 2, "polished_andesite")
        if pump:
            for x in (4, 8, 16, 20):
                s.box(x, 2, d - 3, x, 2, d - 1, "polished_basalt", axis="z")
                s.box(x, 3, d - 1, x, 5, d - 1, "polished_basalt", axis="y")
            for x in (6, 18):
                s.box(x, 1, 8, x + 1, 3, 9, "oxidized_copper")
                s.block(x, 3, 9, LAMP)
        else:
            s.box(5, 9, 5, 10, 9, 10, "polished_andesite")
            s.box(6, 10, 6, 9, 11, 9, "quartz_block")
            s.box(7, 12, 7, 8, 12, 8, "quartz_block")
            s.box(18, 9, 7, 18, 13, 7, "iron_bars")
            s.box(16, 12, 7, 20, 12, 7, "iron_bars")
            s.block(18, 14, 7, "redstone_torch")
            s.box(8, 1, 11, 16, 1, 12, "polished_andesite")
            for x in (9, 13, 15):
                s.block(x, 2, 12, "light_blue_stained_glass")
        sites = rack_sites(s, (4, 9, 15, 20), (5, 8, 13), 16)
    elif name in ("depot", "grid"):
        depot = name == "depot"
        shell(s, w, d, 8, "gray_concrete" if depot else "blue_terracotta",
              "stripped_spruce_log" if depot else FRAME, "yellow_terracotta")
        trim_roof(s, w, d, 9, 3, TRIM)
        for x in range(7, w - 8, 4):
            s.box(x, 10, 7, x + 2, 10, 7, "yellow_stained_glass")
        for x in (8, c, w - 9):
            s.box(x - 2, 1, 2, x + 2, 4, 2, "air")
            s.box(x - 3, 5, 0, x + 3, 5, 1, "polished_andesite_slab", type="top")
        if depot:
            for x in (9, 16, 22, 29):
                s.box(x, 1, d - 5, x + 1, 2, d - 4, "spruce_planks")
                s.block(x, 3, d - 4, LAMP)
        else:
            for x in (9, 16, 22, 29):
                s.box(x, 1, d - 7, x + 2, 2, d - 4, FRAME)
                s.box(x + 1, 3, d - 6, x + 1, 5, d - 6, "lightning_rod", facing="up")
                s.block(x, 2, d - 4, LAMP)
        sites = rack_sites(s, (5, 12, 26, 33), range(6, 18, 2), 46)
    else:
        shell(s, w, d, 6, PANEL, "stripped_spruce_log", "yellow_concrete")
        trim_roof(s, w, d, 7, 2, TRIM)
        for x in (7, c, w - 8):
            s.box(x - 1, 9, 11, x + 1, 9, 13, FRAME)
        for x in (5, w - 7):
            s.box(x, 1, 6, x + 2, 1, 7, "spruce_slab", type="bottom")
        sites = []
    for z in range(4, d - 2, 5):
        for x in range(4, w - 2, 6):
            s.block(x, 4, z, LAMP)
    return sites


def room(name, s):
    w, d = 25, 22
    c = w // 2
    color = "orange_terracotta" if name in ("power", "workshop", "armory", "containment") else "blue_terracotta"
    s.box(0, 0, 0, w - 1, 0, d - 1, TRIM)
    s.box(0, 7, 0, w - 1, 7, d - 1, "polished_andesite")
    s.box(2, 7, 2, w - 3, 7, d - 3, PANEL)
    for x in (0, w - 1):
        s.box(x, 1, 0, x, 1, d - 1, FRAME)
        s.box(x, 2, 0, x, 6, d - 1, PANEL)
        s.box(x, 3, 2, x, 3, d - 3, color)
    for z in (0, d - 1):
        s.box(0, 1, z, w - 1, 1, z, FRAME)
        s.box(0, 2, z, w - 1, 6, z, PANEL)
        s.box(2, 3, z, w - 3, 3, z, color)
        for x in (2, 7, 16, 21):
            s.box(x, 1, z, x + 1, 6, z, "polished_andesite")
    # The rear elevation faces the open yard. A continuous base carries the darker pilasters,
    # and the glazing sits a block behind the wall face indicated by the reference.
    for x in (2, 10, 18):
        s.box(x, 3, d - 1, x + 4, 5, d - 1, "air")
        s.box(x, 3, d - 2, x + 4, 5, d - 2, "gray_stained_glass")
        s.box(x, 2, d - 1, x + 4, 2, d - 1, "polished_andesite")
    for x in (0, 8, 16, 23):
        s.box(x, 1, d - 1, min(w - 1, x + 1), 6, d - 1, FRAME)
    s.box(0, 6, d - 1, w - 1, 6, d - 1, TRIM)
    s.box(c - 2, 1, 0, c + 2, 4, 0, "air")
    s.sign(9, 4, 1, ROOM_NAMES[ROOMS.index(name)])
    for z in (4, 9, 14, 19):
        for x in (3, 8, 13, 18, 22):
            s.block(x, 5, z, LAMP)
            s.block(x, 6, z, "polished_andesite_wall")
    for x in (3, 10, 14, 21):
        for z in range(2, d - 2, 3):
            s.block(x, 0, z, LAMP)
    equipment = {
        "cold": ("cyan_stained_glass", "packed_ice"), "archive": ("bookshelf", "dark_oak_planks"),
        "clean": ("quartz_block", "cyan_stained_glass"), "power": ("copper_block", FRAME),
        "workshop": ("polished_andesite", "smithing_table"), "observation": ("gray_stained_glass", "quartz_block"),
        "armory": ("iron_bars", "gray_concrete"), "containment": ("cyan_stained_glass", FRAME),
    }
    finish, base = equipment[name]
    for x in (6, 16):
        for z in (8, 14):
            s.box(x, 1, z, x + 2, 1, z + 2, base)
            s.box(x, 2, z + 1, x + 2, 2, z + 1, finish)
            s.block(x + 1, 1, z, LAMP)
            s.box(x - 1, 0, z - 1, x + 3, 0, z - 1, color)
    if name in ("observation", "containment"):
        s.box(4, 3, 19, 20, 4, 19, "cyan_stained_glass")
        s.box(4, 2, 19, 20, 2, 19, FRAME)
    return rack_sites(s, (2, 22), (3, 6, 9, 12, 15, 18), 12)


def build_snow(world, structure, encode_json):
    models = {}
    for name in (*SIZES, *ROOMS):
        size = SIZES.get(name, (25, 8, 22))
        model = structure(*size)
        crates = exterior(name, model) if name in SIZES else room(name, model)
        world[f"data/craftov/structure/snow/{name}.nbt"] = model.encode()
        models[name] = {"crates": crates}
    world["data/craftov/craftov/snow_layout.json"] = encode_json(models)
    dimension = {
        "type": "minecraft:overworld",
        "generator": {"type": "minecraft:flat", "settings": {
            "biome": "minecraft:snowy_plains", "layers": [{"height": 1, "block": "minecraft:air"}],
            "features": False, "lakes": False, "structure_overrides": [],
        }},
    }
    world["data/craftov/dimension/snow.json"] = dimension
    return dimension

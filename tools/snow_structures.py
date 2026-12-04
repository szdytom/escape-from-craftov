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


def perimeter(s, height, gate_z, gate_width, service_opening=None):
    left, front = 2, 2
    right, rear = s.size[0] - 3, s.size[2] - 3

    def column(x, z, offset, dx, dz):
        pier = offset % 14 < 2
        window = service_opening is not None and 5 <= offset % 14 < 10
        for y in range(1, height + 1):
            if window and 4 <= y <= 6:
                s.block(x - dx, y, z - dz, "cyan_stained_glass")
            else:
                s.block(x, y, z, FRAME if pier else STONE if y < 3 else PANEL)
            if pier and y < height:
                s.block(x + dx, y, z + dz, FRAME)
                if y < height - 1:
                    s.block(x + 2 * dx, y, z + 2 * dz, FRAME)
        if pier:
            s.block(x, height + 1, z, LAMP)
            s.block(x + dx, 3, z + dz, LAMP)
        else:
            s.block(x, height + 1, z, SNOW, layers="2")

    for x in range(left, right + 1):
        column(x, front, x - left, 0, -1)
        column(x, rear, x - left, 0, 1)
    for z in range(front + 1, rear):
        for x, dx in ((left, -1), (right, 1)):
            if abs(z - front - gate_z) <= gate_width:
                lintel = 4 if service_opening is not None else 6
                s.box(x, lintel, z, x, height, z, FRAME)
                s.block(x, height + 1, z, SNOW, layers="2")
                for step in (1, 2):
                    s.block(x + step * dx, lintel, z, TRIM)
            elif service_opening is not None and z - front in service_opening:
                s.box(x, 4, z, x, height, z, FRAME)
                s.block(x, 4, z, LAMP)
            else:
                column(x, z, z - front, dx, 0)


def sliding_gate(s):
    guide = "gray_glazed_terracotta"
    for z in range(11):
        s.block(3, 1, z, guide)
        s.block(3, 5, z, guide)
        s.box(3, 2, z, 3, 4, z, "air")
        for x in (2, 4):
            s.box(x, 2, z, x, 4, z, "air" if 2 <= z <= 4 else guide)
    for z in (2, 3, 4):
        s.box(3, 2, z, 3, 4, z, "slime_block" if z == 3 else PANEL)
    s.block(3, 0, 0, "copper_bulb")
    for side in (-1, 1):
        for offset in (1, 2, 3):
            s.block(3 + side * offset, 0, 0, "redstone_wire")
        x = 3 + side * 3
        s.block(x, 1, 0, FRAME)
        s.block(x, 2, 0, "stone_button", face="floor")
        s.block(x, 5, 0, "copper_bulb")


def lab_hall(s, open_passage=False):
    length, _, width = s.size
    s.box(0, 0, 0, length - 1, 0, width - 1, TRIM)
    s.box(0, 6, 1, length - 1, 6, width - 2, LAMP)
    s.box(0, 7, 1, length - 1, 7, width - 2, PANEL)
    s.box(0, 8, 0, length - 1, 8, width - 1, SNOW, layers="2")
    for z in (0, width - 1):
        s.box(0, 1, z, length - 1, 6, z, PANEL)
        s.box(0, 3, z, length - 1, 3, z, "blue_terracotta")
        s.box(0, 7, z, length - 1, 7, z, FRAME)
    if open_passage:
        s.box(0, 1, 1, length - 1, 3, width - 2, "air")


def lab_stairs(s):
    for x in range(8):
        for z in range(2):
            s.block(x, x, z, STONE)
            s.block(x, x + 1, z, "smooth_quartz_stairs", facing="east")
            s.box(x, x + 2, z, x, x + 5, z, "air")
    s.block(8, 9, 0, LAMP)
    s.block(8, 9, 1, TRIM)


def room_roof(s):
    width, _, depth = s.size
    for x in range(width):
        for z in range(depth):
            margin = min(x, width - 1 - x, z, depth - 1 - z)
            if margin >= 3:
                s.block(x, 0, z, "snow_block")
                s.block(x, 1, z, SNOW, layers="2")
            elif margin:
                s.block(x, 0, z, SNOW, layers="2")
            else:
                s.block(x, 0, z, "polished_andesite_slab")


def metro_platform(s):
    # Along the track is east and the platform is south before rotation or mirroring.
    rail = 2
    floor = 41

    def block(along, y, side, name, **properties):
        s.block(along + 14, y, side - 1, name, **properties)

    def stair(along, y, side, ascending):
        for width in range(3):
            block(along, y - 1, side + width, TRIM)
            block(along, y, side + width, "polished_andesite_stairs", facing="east" if ascending else "west")
            for dy in range(1, 5):
                block(along, y + dy, side + width, "air")
        if along % 3 == 0:
            block(along, y + 2, side - 1 if ascending else side + 3, LAMP)
        block(along, y + 1, side + 3 if ascending else side - 1, "iron_bars")

    for along in range(-14, 15):
        for side in range(1, 24):
            shell = side == 23 or abs(along) == 14 and side >= 4
            beam = along % 7 == 0
            block(along, rail - 1, side,
                  "yellow_concrete" if side == 1 else LAMP if along % 4 == 0 and side % 4 == 0 else TRIM)
            for y in range(rail, rail + 5):
                block(along, y, side, ("stripped_spruce_log" if beam else STONE) if shell or y == rail + 4 else "air")
            if not shell and along % 6 == 0 and side % 5 == 0:
                block(along, rail + 3, side, LAMP)
    for along in range(-10, 11):
        for side in range(14, 24):
            for y in range(rail, floor + 1):
                block(along, y, side, STONE if side in (14, 23) else "air")
    for offset in range(20):
        stair(-10 + offset, rail - 1 + offset, 15, True)
        stair(9 - offset, rail + 19 + offset, 20, False)
    for along in (10, 11):
        for side in range(15, 23):
            block(along, rail + 18, side, LAMP if along == 10 and side in (17, 21) else TRIM)
            for y in range(rail + 19, rail + 24):
                block(along, y, side, "air")
    for along in range(-11, 12):
        for side in (14, 23):
            block(along, floor + 1, side, "iron_bars")
    for side in range(15, 23):
        block(11, floor + 1, side, "iron_bars")
        if side < 20:
            block(-11, floor + 1, side, "iron_bars")
        else:
            block(-11, floor, side, TRIM)
            for y in range(floor + 1, floor + 4):
                block(-11, y, side, "air")

    block(1, rail, 4, "chest")
    block(-3, rail, 3, "stripped_spruce_log")
    block(-3, rail + 1, 3, "stone_button", face="floor")
    for along in (-10, 8):
        block(along, rail + 1, 2, LAMP)
        block(along, rail, 2, "stripped_spruce_log")


def build_facilities(world, structure):
    templates = (
        ("outer_wall", (252, 9, 228), lambda s: perimeter(s, 7, 112, 3)),
        ("inner_wall", (170, 11, 148), lambda s: perimeter(s, 9, 72, 7, range(99, 102))),
        ("sliding_gate", (7, 6, 11), sliding_gate),
        ("main_hall", (160, 9, 11), lab_hall),
        ("room_connector", (40, 9, 7), lab_hall),
        ("side_passage", (4, 9, 5), lambda s: lab_hall(s, open_passage=True)),
        ("hall_doorway", (5, 4, 1), lambda s: s.box(0, 0, 0, 4, 3, 0, "air")),
        ("lab_stairs", (9, 13, 2), lab_stairs),
        ("room_roof", (25, 2, 22), room_roof),
        ("metro_platform", (29, 45, 23), metro_platform),
    )
    for name, size, builder in templates:
        facility = structure(*size)
        builder(facility)
        world[f"data/craftov/structure/snow/facility/{name}.nbt"] = facility.encode()


def build_snow(world, structure, encode_json):
    build_facilities(world, structure)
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

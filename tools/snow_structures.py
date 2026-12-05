"""Frostfield templates and their local gameplay markers."""

STONE = "stone_bricks"
FRAME = "polished_deepslate"
PANEL = "light_gray_concrete"
TRIM = "smooth_stone"
LAMP = "sea_lantern"
SNOW = "snow"

SIZES = {
    "cabin": (17, 13, 13), "weather": (25, 15, 17), "pump": (25, 13, 17),
    "depot": (39, 17, 25), "grid": (39, 16, 25),
    "station": (35, 13, 27), "entry": (17, 13, 13),
}
ROOMS = ("cold", "archive", "clean", "power", "workshop", "observation", "armory", "containment")
ROOM_NAMES = ("Cold Storage", "Archive", "Cleanroom", "Power", "Workshop", "Observation", "Armory", "Containment")


def snowcap(s, x1, y, z1, x2, z2):
    for z in range(z1, z2 + 1):
        for x in range(x1, x2 + 1):
            s.block(x, y, z, SNOW, layers=str(1 + (x + z * 3) % 3))


def flat_roof(s, w, d, y, cap, deck):
    s.box(0, y, 0, w - 1, y, d - 1, cap)
    s.box(2, y + 1, 2, w - 3, y + 1, d - 3, deck)
    snowcap(s, 2, y + 2, 2, w - 3, d - 3)


def window(s, start, end, face, depth, glass, mullion, *, side=False, bottom=3, top=5):
    def band(u1, y1, v, u2, y2, material, **properties):
        if side:
            s.box(v, y1, u1, v, y2, u2, material, **properties)
        else:
            s.box(u1, y1, v, u2, y2, v, material, **properties)

    band(start, bottom, face, end, top, "air")
    band(start, bottom, face + depth, end, top, glass)
    band(start, bottom - 1, face - depth, end, bottom - 1, "polished_andesite_slab", type="top")
    band(start, top + 1, face - depth, end, top + 1, "polished_andesite_slab", type="bottom")
    if end - start >= 4:
        mid = (start + end) // 2
        band(mid, bottom, face, mid, top, mullion)


def shell(s, w, d, h, wall, pier, accent, doors, glass, *, timber=False):
    # The paved footprint includes space for the outboard piers and covered thresholds.
    c = w // 2
    lo, hi = 2, w - 3
    front, rear = 2, d - 3
    base = "cobbled_deepslate" if timber else STONE
    s.box(0, 0, 0, w - 1, 0, d - 1, TRIM)
    for z, direction in ((front, 1), (rear, -1)):
        s.box(lo, 1, z, hi, h, z, wall)
        s.box(lo, 1, z, hi, 2, z, base)
        s.box(lo - 1, 1, z - direction, hi + 1, 1, z - direction, "polished_andesite_slab")
        s.box(lo, h, z - direction, hi, h, z - direction, pier)
        s.box(lo + 1, 3, z, hi - 1, 3, z, accent)
        for x in range(4, w - 5, 7):
            end = min(x + 4, w - 5)
            if end - x < 1 or (z == front and any(x <= b + 1 and end >= a - 1 for a, b, _ in doors)):
                continue
            window(s, x, end, z, direction, glass, pier, bottom=3 if timber else 4, top=min(5, h - 1))
        for x in (lo, hi):
            s.box(x, 1, z - direction, x, h, z - direction, pier)
            s.block(x, 1, z - direction, FRAME)
    for x, direction in ((lo, 1), (hi, -1)):
        s.box(x, 1, front + 1, x, h, rear - 1, wall)
        s.box(x, 1, front + 1, x, 2, rear - 1, base)
        s.box(x, 3, front + 1, x, 3, rear - 1, accent)
        s.box(x - direction, 1, front + 1, x - direction, 1, rear - 1, "polished_andesite_slab")
        s.box(x - direction, h, front, x - direction, h, rear, pier)
        for z in range(3, rear, 6):
            s.box(x - direction, 1, z, x - direction, h, z, pier)
            s.box(x - 2 * direction, 1, z, x - 2 * direction, 2, z, FRAME)
            if not timber:
                facing = "east" if direction > 0 else "west"
                s.block(x - 2 * direction, 3, z, "polished_andesite_stairs", facing=facing)
            if z + 3 < rear:
                window(s, z + 2, z + 3, x, direction, glass, pier, side=True,
                       bottom=3 if timber else 4, top=min(5, h - 1))
    for left, right, height in doors:
        for x in (left - 1, right + 1):
            s.box(x, 1, 1, x, height + 1, front, pier)
            s.block(x, 4, 0, LAMP)
            s.block(x, 5, 0, "polished_deepslate_slab")
        s.box(left, height + 1, 1, right, height + 1, front, pier)
        s.box(left, 1, 1, right, height, front, "air")
        for x in (left, right):
            s.block(x, 0, 1, accent)
    if len(doors) == 1:
        s.block(c, doors[0][2] + 1, 1, LAMP)


def porch(s, w, z, wall, reverse=False):
    c = w // 2
    eave = z + 2 if reverse else z
    for x in (c - 4, c + 4):
        s.box(x, 1, eave, x, 4, eave, wall)
        s.block(x, 1, eave, STONE)
    s.box(c - 5, 4, z, c + 5, 4, z + 2, "spruce_slab", type="top")
    s.box(c - 4, 5, z, c + 4, 5, z + 1, "spruce_planks")
    snowcap(s, c - 4, 6, z, c + 4, z + 1)
    for x in (c - 2, c + 2):
        s.block(x, 3, eave, "lantern", hanging="true")


def timber_roof(s, w, d):
    roof = "deepslate_tiles"
    for x in range(w):
        distance = min(x, w - 1 - x)
        y = 6 + min(4, distance // 2)
        s.box(x, y, 0, x, y, d - 1, roof)
        snowcap(s, x, y + 1, 1, x, d - 2)
        for z in (2, d - 3):
            s.box(x, 6, z, x, y - 1, z, "spruce_planks")
        for z in (0, d - 1):
            s.block(x, y, z, "dark_oak_planks")
        if y < 10 and distance % 2 == 1:
            facing = "east" if x < w // 2 else "west"
            s.box(x, y + 1, 0, x, y + 1, d - 1, "deepslate_tile_stairs", facing=facing)


def timber_building(s, w, d, entry):
    c = w // 2
    posts = "stripped_dark_oak_log" if entry else "stripped_spruce_log"
    shell(s, w, d, 5, "spruce_planks", posts, "dark_oak_planks", [(c - 2, c + 2, 3)],
          "gray_stained_glass", timber=True)
    timber_roof(s, w, d)
    chimney = "cracked_stone_bricks" if entry else "bricks"
    s.box(w - 5, 5, d - 5, w - 4, 11, d - 4, chimney)
    s.box(w - 5, 12, d - 5, w - 4, 12, d - 4, "polished_andesite_slab")
    s.box(c - 5, 0, 0, c + 5, 0, 2, "spruce_planks")
    porch(s, w, 0, posts)
    if entry:
        s.box(c - 2, 1, d - 3, c + 2, 3, d - 3, "air")
        s.box(c - 2, 1, d - 2, c + 2, 3, d - 2, "air")
        s.box(c - 5, 0, d - 3, c + 5, 0, d - 1, "spruce_planks")
        porch(s, w, d - 3, posts, reverse=True)
        s.box(3, 1, 4, 3, 1, 8, "spruce_slab")
        return []
    for x in (4, w - 6):
        s.box(x, 1, 9, x + 1, 1, 10, "spruce_planks")
        s.block(x, 2, 10, "flower_pot")
    return rack_sites(s, (4, w - 5), (5, 8), 8)


def utility_building(s, w, d, pump):
    c = w // 2
    shell(s, w, d, 6, "cyan_terracotta" if pump else PANEL, FRAME,
          "light_blue_concrete" if pump else "blue_terracotta", [(c - 2, c + 2, 3)],
          "light_blue_stained_glass")
    flat_roof(s, w, d, 7, FRAME, "polished_andesite")
    s.box(c - 4, 5, 0, c + 4, 5, 2, "polished_andesite")
    s.box(c - 3, 6, 0, c + 3, 6, 2, "polished_andesite_slab", type="bottom")
    if pump:
        s.box(13, 9, 5, 22, 10, 13, FRAME)
        s.box(14, 10, 5, 21, 10, 5, "waxed_oxidized_copper_grate")
        s.box(12, 11, 4, 23, 11, 14, "polished_andesite")
        snowcap(s, 13, 12, 5, 22, 13)
        for x in (5, 9, 15, 19):
            s.box(x, 2, d - 4, x, 2, d - 1, "polished_basalt", axis="z")
            s.box(x, 2, d - 1, x, 5, d - 1, "waxed_exposed_copper")
            s.block(x, 6, d - 1, "polished_andesite_wall")
        s.box(4, 5, d - 1, 20, 5, d - 1, "waxed_weathered_copper")
        for x in (6, 18):
            s.box(x, 1, 8, x + 1, 3, 9, "waxed_oxidized_copper")
            s.block(x, 3, 9, LAMP)
        s.box(4, 0, d - 1, 20, 0, d - 1, FRAME)
        s.block(12, 6, d - 2, LAMP)
    else:
        s.box(3, 9, 5, 12, 10, 12, FRAME)
        s.box(4, 10, 5, 11, 10, 5, "light_blue_stained_glass")
        s.box(2, 11, 4, 13, 11, 13, "smooth_quartz")
        snowcap(s, 3, 12, 5, 12, 12)
        s.box(6, 12, 7, 9, 12, 9, "polished_andesite")
        s.box(7, 13, 7, 8, 13, 8, "quartz_block")
        s.box(18, 9, 7, 18, 13, 7, "iron_bars")
        s.box(16, 12, 7, 20, 12, 7, "iron_bars")
        s.block(18, 14, 7, "redstone_torch")
        s.box(8, 1, 11, 16, 1, 12, "polished_andesite")
        for x in (9, 13, 15):
            s.block(x, 2, 12, "light_blue_stained_glass")
    return rack_sites(s, (4, 9, 15, 20), (5, 8, 13), 16)


def loading_building(s, w, d, depot):
    c = w // 2
    bays = (8, c, w - 9)
    accent = "yellow_terracotta" if depot else "orange_terracotta"
    shell(s, w, d, 8, "gray_concrete" if depot else "light_gray_terracotta",
          "stripped_spruce_log" if depot else FRAME, accent,
          [(x - 2, x + 2, 4) for x in bays], "gray_stained_glass")
    flat_roof(s, w, d, 9, FRAME, "polished_andesite")
    for x in bays:
        s.box(x - 3, 6, 0, x + 3, 6, 2, FRAME)
        s.box(x - 2, 7, 0, x + 2, 7, 2, "polished_andesite_slab")
        s.box(x - 2, 5, 0, x + 2, 5, 0, "polished_deepslate_slab", type="top")
        s.box(x - 1, 5, 1, x + 1, 5, 1, LAMP)
        s.box(x - 2, 0, 0, x + 2, 0, 0, accent)
    if depot:
        # Three stepped roof monitors bring daylight down into the loading aisle.
        for left in (4, 15, 26):
            s.box(left + 1, 9, 9, left + 7, 11, 14, "air")
            for offset in range(9):
                x = left + offset
                top = 12 + offset // 3
                s.box(x, top, 7, x, top, 16, "polished_andesite")
                snowcap(s, x, top + 1, 8, x, 15)
                for z in (8, 15):
                    s.box(x, 10, z, x, top - 1, z,
                          FRAME if offset in (0, 3, 6, 8) else "light_blue_stained_glass")
            s.box(left, 10, 9, left, 11, 14, FRAME)
            s.box(left + 8, 10, 9, left + 8, 13, 14, FRAME)
        for x in (9, 16, 22, 29):
            s.box(x, 1, d - 6, x + 1, 2, d - 5, "spruce_planks")
            s.block(x, 3, d - 5, LAMP)
    else:
        for x in (4, 25):
            s.box(x, 10, 11, x + 9, 12, 19, FRAME)
            s.box(x + 1, 11, 11, x + 8, 11, 11, "waxed_exposed_copper_grate")
            s.box(x - 1, 13, 10, x + 10, 13, 20, "polished_andesite")
            s.box(x + 2, 14, 15, x + 7, 14, 15, "waxed_exposed_cut_copper")
            for px in (x + 3, x + 6):
                s.block(px, 15, 15, "lightning_rod", facing="up")
            snowcap(s, x, 14, 17, x + 9, 19)
        for x in (9, 16, 22, 29):
            s.box(x, 1, d - 7, x + 2, 2, d - 4, FRAME)
            s.box(x + 1, 3, d - 6, x + 1, 5, d - 6, "lightning_rod", facing="up")
            s.block(x, 2, d - 4, LAMP)
    return rack_sites(s, (5, 12, 26, 33), range(6, 18, 2), 46)


def station_building(s, w, d):
    c = w // 2
    accent = "yellow_terracotta"
    shell(s, w, d, 6, PANEL, FRAME, accent, [(c - 3, c + 3, 4)], "light_blue_stained_glass")
    flat_roof(s, w, d, 7, FRAME, "polished_andesite")
    for x in (c - 5, c + 5):
        s.box(x, 1, 0, x + 1, 8, 2, STONE)
        s.box(x, 1, 0, x + 1, 2, 0, FRAME)
    s.box(c - 6, 7, 0, c + 6, 7, 3, FRAME)
    s.box(c - 6, 8, 0, c + 6, 8, 1, accent)
    s.box(c - 5, 9, 0, c + 5, 9, 12, "smooth_quartz")
    for x in (c - 5, c + 5):
        s.box(x, 9, 5, x, 10, 12, FRAME)
        s.box(x, 9, 6, x, 10, 11, "light_blue_stained_glass")
    s.box(c - 5, 10, 12, c + 5, 10, 12, FRAME)
    s.box(c - 5, 10, 3, c + 5, 10, 3, FRAME)
    s.box(c - 4, 10, 3, c + 4, 10, 3, "light_blue_stained_glass")
    s.box(c - 6, 11, 1, c + 6, 11, 13, FRAME)
    snowcap(s, c - 5, 12, 2, c + 5, 12)
    s.box(c - 4, 7, 4, c + 4, 9, 11, "air")
    s.box(c - 3, 6, 0, c + 3, 6, 1, LAMP)
    for x in (5, w - 7):
        s.box(x, 1, 6, x + 2, 1, 7, "spruce_slab")
    return []


def rack_sites(s, columns, rows, max_count):
    sites = []
    for z in rows:
        for x in columns:
            s.block(x, 0, z, "polished_andesite")
            sites.extend([(x, 1, z), (x, 2, z)])
    return sites[:max_count]


def exterior(name, s):
    w, _, d = SIZES[name]
    if name in ("cabin", "entry"):
        sites = timber_building(s, w, d, name == "entry")
    elif name in ("weather", "pump"):
        sites = utility_building(s, w, d, name == "pump")
    elif name in ("depot", "grid"):
        sites = loading_building(s, w, d, name == "depot")
    else:
        sites = station_building(s, w, d)
    ceiling = 5 if name in ("cabin", "entry") else 6
    for z in range(4, d - 3, 5):
        for x in range(4, w - 3, 5):
            s.block(x, ceiling, z, LAMP)
    if name == "station":
        # The station template later opens the stairs through this floor.
        for z in (4, 10, d - 4):
            for x in (4, w // 2, w - 5):
                s.block(x, 0, z, LAMP)
    return sites


def room(name, s):
    w, d = 25, 22
    c = w // 2
    color, glazed, bays = {
        "cold": ("light_blue_terracotta", "light_blue_stained_glass", ((3, 7), (11, 13), (17, 21))),
        "archive": ("blue_terracotta", "gray_stained_glass", ((4, 6), (11, 13), (18, 20))),
        "clean": ("cyan_terracotta", "white_stained_glass", ((3, 9), (15, 21))),
        "power": ("orange_terracotta", "gray_stained_glass", ((4, 6), (18, 20))),
        "workshop": ("yellow_terracotta", "light_blue_stained_glass", ((3, 7), (17, 21))),
        "observation": ("blue_terracotta", "light_blue_stained_glass", ((3, 10), (14, 21))),
        "armory": ("brown_terracotta", "gray_stained_glass", ((4, 5), (12, 13), (19, 20))),
        "containment": ("orange_terracotta", "cyan_stained_glass", ((4, 8), (16, 20))),
    }[name]
    s.box(0, 0, 0, w - 1, 0, d - 1, TRIM)
    s.box(0, 7, 0, w - 1, 7, d - 1, "polished_andesite")
    s.box(2, 7, 2, w - 3, 7, d - 3, PANEL)
    for x in (0, w - 1):
        s.box(x, 1, 0, x, 1, d - 1, FRAME)
        s.box(x, 2, 0, x, 6, d - 1, PANEL)
        s.box(x, 3, 2, x, 3, d - 3, color)
        for z in (2, 7, 14, d - 3):
            s.box(x, 1, z, x, 6, z, FRAME)
        s.box(x, 6, 1, x, 6, d - 2, "polished_andesite")
    s.box(0, 1, 0, w - 1, 6, 0, PANEL)
    s.box(0, 1, 0, w - 1, 1, 0, FRAME)
    s.box(2, 3, 0, w - 3, 3, 0, color)
    for x in (1, 6, 9, 15, 18, 23):
        s.box(x, 1, 0, x, 6, 0, FRAME)
    for x in (4, 20):
        s.box(x - 1, 4, 0, x + 1, 5, 0, "air")
        s.box(x - 1, 4, 1, x + 1, 5, 1, glazed)
    s.box(c - 3, 5, 0, c + 3, 5, 0, "polished_andesite")
    s.box(c - 1, 5, 0, c + 1, 5, 0, LAMP)

    # Set the garden elevation behind its foundation and exposed structural piers.
    s.box(0, 1, d - 2, w - 1, 6, d - 2, PANEL)
    s.box(0, 1, d - 1, w - 1, 1, d - 1, FRAME)
    s.box(0, 2, d - 1, w - 1, 2, d - 1, "polished_andesite_slab", type="top")
    s.box(0, 6, d - 1, w - 1, 6, d - 1, TRIM)
    s.box(1, 3, d - 2, w - 2, 3, d - 2, color)
    for left, right in bays:
        s.box(left, 3, d - 2, right, 5, d - 2, "air")
        s.box(left, 3, d - 3, right, 5, d - 3, glazed)
        for x in (left - 1, right + 1):
            s.box(x, 2, d - 1, x, 3, d - 1, FRAME)
            s.box(x, 3, d - 2, x, 6, d - 2, FRAME)
            s.block(x, 4, d - 1, "polished_andesite_stairs", facing="north")
            s.block(x, 1, d - 1, "polished_andesite")
        s.box(left, 5, d - 1, right, 5, d - 1, "polished_andesite_slab", type="top")
        s.block((left + right) // 2, 6, d - 1, LAMP)
    if name in ("power", "workshop", "containment"):
        s.box(10, 3, d - 1, 14, 5, d - 1, FRAME)
        vent = "waxed_exposed_copper_grate" if name == "power" else "iron_bars"
        s.box(11, 4, d - 1, 13, 4, d - 1, vent)
        s.box(11, 4, d - 2, 13, 4, d - 2, color)
    s.box(c - 2, 1, 0, c + 2, 4, 0, "air")
    s.block(9, 4, 0, FRAME)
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
        bay = offset % 14
        pier = bay < 2
        glazed = service_opening is not None and 5 <= bay < 10
        s.block(x + dx, 1, z + dz, "polished_andesite_slab")
        s.block(x + dx, 3, z + dz, "polished_andesite_slab", type="top")
        s.block(x + dx, height - 1, z + dz, "polished_deepslate_slab", type="top")
        for y in range(1, height + 1):
            if glazed and 4 <= y <= 6:
                s.block(x - dx, y, z - dz, "cyan_stained_glass")
            else:
                material = FRAME if pier or y == height else STONE if y < 3 else PANEL
                if not pier and y == height - 2:
                    material = "polished_andesite"
                s.block(x, y, z, material)
            if pier:
                s.block(x + dx, y, z + dz, FRAME)
                if y <= height - 3:
                    s.block(x + 2 * dx, y, z + 2 * dz, "polished_andesite")
        if pier:
            s.block(x + dx, height + 1, z + dz, LAMP)
            s.block(x + 2 * dx, 3, z + 2 * dz, LAMP)
        else:
            s.block(x, height + 1, z, "polished_deepslate_slab")
            if bay in (4, 11):
                s.block(x, height - 1, z, LAMP)

    for x in range(left, right + 1):
        column(x, front, x - left, 0, -1)
        column(x, rear, x - left, 0, 1)
    for z in range(front + 1, rear):
        for x, dx in ((left, -1), (right, 1)):
            if abs(z - front - gate_z) <= gate_width:
                lintel = 4 if service_opening is not None else 6
                s.box(x, lintel, z, x, height, z, FRAME)
                s.block(x, height + 1, z, "polished_deepslate_slab")
                for step in (1, 2):
                    cap = LAMP if step == 1 and (z - front - gate_z) % 4 == 0 else TRIM
                    s.block(x + step * dx, lintel, z, cap)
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
    s.box(0, 0, width // 2, length - 1, 0, width // 2, LAMP)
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
                s.block(x, 0, z, "polished_andesite")
            else:
                s.block(x, 0, z, "polished_deepslate_slab")


def metro_platform(s):
    # Along the track is east and the platform is south before rotation or mirroring.
    rail = 2
    floor = 41
    guide_light = "waxed_exposed_copper_bulb"

    def block(along, y, side, name, **properties):
        s.block(along + 14, y, side - 1, name, **properties)

    def stair(along, y, side, ascending):
        for width in range(3):
            block(along, y - 1, side + width, TRIM)
            block(along, y, side + width, "polished_andesite_stairs", facing="east" if ascending else "west")
            for dy in range(1, 5):
                block(along, y + dy, side + width, "air")
        block(along, y + 1, side - 1 if ascending else side + 3, guide_light, lit="true")
        block(along, y + 1, side + 3 if ascending else side - 1, "iron_bars")

    for along in range(-14, 15):
        for side in range(1, 24):
            shell = side == 23 or abs(along) == 14 and side >= 4
            beam = along % 7 == 0
            tread = "yellow_concrete" if side == 1 else LAMP if side in (5, 12, 19) and not shell else TRIM
            block(along, rail - 1, side, tread)
            for y in range(rail, rail + 5):
                if shell:
                    block(along, y, side, FRAME if beam or y == rail else STONE)
                elif y == rail + 4:
                    block(along, y, side, FRAME if beam else TRIM)
                else:
                    block(along, y, side, "air")
    for along in range(-10, 11):
        for side in range(14, 24):
            for y in range(rail, floor + 1):
                block(along, y, side, STONE if side in (14, 23) else "air")
    for offset in range(20):
        stair(-10 + offset, rail - 1 + offset, 15, True)
        stair(9 - offset, rail + 19 + offset, 20, False)
    for along in (10, 11):
        for side in range(15, 23):
            block(along, rail + 18, side, LAMP if along == 10 else TRIM)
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
        block(along, rail + 1, 2, FRAME)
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


def build_snow(world, structure, encode_json, check_access):
    build_facilities(world, structure)
    models = {}
    for name in (*SIZES, *ROOMS):
        size = SIZES.get(name, (25, 8, 22))
        model = structure(*size)
        crates = exterior(name, model) if name in SIZES else room(name, model)
        width, _, depth = size
        center = width // 2
        reached = check_access(model, name, "SERVICE", center, width, depth, crates)
        if name == "entry":
            if (center, depth - 1) not in reached:
                raise ValueError((name, "blocked rear exit"))
            if any((x, z) not in reached for x in (center, center + 1) for z in (6, 7)):
                raise ValueError((name, "blocked deployment position"))
        if not all((center, z) in reached for z in (2, 5, 8)):
            raise ValueError((name, "blocked building center aisle"))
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

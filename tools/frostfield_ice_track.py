"""Modular ice-boat course for the eastern ice shelf of Frostfield's lake."""

SIZE = 19
MID = SIZE // 2
FRAME = "polished_deepslate"
DECK = "smooth_stone"
PANEL = "white_concrete"
ORANGE = "orange_concrete"
LAMP = "sea_lantern"


def straight(x, z):
    return abs(z - MID) <= 4


def right_bend(x, z):
    # The socket stays nine wide at each seam. The racing line opens up at the apex.
    if x <= 2:
        return abs(z - MID) <= 4
    if z >= SIZE - 3:
        return abs(x - MID) <= 4
    radius_squared = x * x + (SIZE - 1 - z) ** 2
    return 4.25 ** 2 <= radius_squared <= 14.25 ** 2


def course(s, lane, *, bend=False, boost=False, snowbank=True):
    for z in range(SIZE):
        for x in range(SIZE):
            if lane(x, z):
                fast = boost and 3 <= x <= 10 and abs(z - MID) <= 2
                s.block(x, 0, z, "blue_ice" if fast else "packed_ice")
                s.block(x, 1, z, "air")
                continue
            if any(lane(x + dx, z + dz) for dz in (-1, 0, 1) for dx in (-1, 0, 1)):
                s.block(x, 0, z, FRAME)
                if bend:
                    curb = (x + z) // 2 % 2 == 0
                    rail = "red_concrete" if curb else PANEL
                else:
                    rail = LAMP if x in (3, 15) else ORANGE if x in (4, 14) else FRAME
                s.block(x, 1, z, rail)
            elif any(lane(x + dx, z + dz) for dz in range(-2, 3) for dx in range(-2, 3)):
                s.block(x, 0, z, DECK)
            elif snowbank and any(lane(x + dx, z + dz) for dz in range(-3, 4) for dx in range(-3, 4)):
                # Cleared snow sits beyond the service strip, below the sightline through the turn.
                s.block(x, 0, z, "snow_block")
                if (x // 3 + z // 3) % 5 != 0:
                    s.block(x, 1, z, "snow", layers=str(1 + (x + z) % 3))


def curve(s, left=False):
    def lane(x, z):
        return right_bend(x, SIZE - 1 - z if left else z)

    course(s, lane, bend=True)
    # A low warning beacon at the outside of each turn leaves the apex visible.
    z = 2 if left else SIZE - 3
    s.block(SIZE - 3, 0, z, FRAME)
    s.block(SIZE - 3, 1, z, "iron_block")
    s.block(SIZE - 3, 2, z, ORANGE)
    s.block(SIZE - 3, 3, z, "lightning_rod", facing="up", powered="false", waterlogged="false")


def start(s):
    course(s, straight, snowbank=False)
    s.box(2, 0, 0, 16, 0, 3, DECK)
    s.box(6, 0, 14, 12, 0, 16, DECK)
    for z in (3, 15):
        s.box(10, 0, z, 12, 0, z, FRAME)
        s.box(11, 1, z, 11, 5, z, FRAME)
        s.block(11, 2, z, ORANGE)
        s.block(11, 3, z, ORANGE)
        s.block(11, 6, z, LAMP)
    for z in range(3, 16):
        for y in (5, 6):
            s.block(11, y, z, PANEL if (z + y) % 2 else "black_concrete")
        s.block(12, 6, z, FRAME)
    for z in range(6, 13):
        s.block(11, 4, z, "iron_trapdoor", facing="east", half="top", open="false", powered="false", waterlogged="false")
    for x0 in (3, 7):
        for z0 in (6, 11):
            s.box(x0 - 1, 0, z0 - 1, x0, 0, z0 - 1, "blue_ice")
            s.box(x0 - 1, 0, z0 + 1, x0, 0, z0 + 1, "blue_ice")
    # Steps on the pit side give pedestrians a clear way over the one-block curb.
    for x in (4, 5, 15, 16):
        s.block(x, 1, 3, "smooth_stone_slab", type="bottom", waterlogged="false")


def paddock(s):
    s.box(2, 0, 2, 16, 0, 18, FRAME)
    s.box(3, 0, 3, 15, 0, 18, DECK)
    s.box(7, 0, 0, 11, 0, 2, DECK)
    for x in (6, 12):
        s.box(x, 0, 1, x, 0, 3, ORANGE)
        s.block(x, 1, 1, "lantern", hanging="false", waterlogged="false")

    # The glass timing booth overlooks a three-bay service canopy and the starting grid.
    s.box(3, 1, 5, 9, 1, 11, FRAME)
    s.box(4, 1, 6, 8, 1, 10, DECK)
    for x in (3, 9):
        s.box(x, 2, 5, x, 4, 11, "light_blue_stained_glass")
        for z in (5, 11):
            s.box(x, 1, z, x, 4, z, PANEL)
    s.box(4, 2, 11, 8, 4, 11, "light_blue_stained_glass")
    s.box(4, 4, 5, 8, 4, 5, PANEL)
    s.box(4, 2, 5, 5, 3, 5, PANEL)
    s.box(7, 2, 5, 8, 3, 5, PANEL)
    s.block(6, 1, 5, "polished_deepslate_stairs", facing="south", half="bottom", shape="straight", waterlogged="false")
    s.box(2, 5, 4, 10, 5, 12, FRAME)
    s.box(3, 5, 5, 9, 5, 11, PANEL)
    s.box(3, 6, 5, 5, 6, 11, "snow", layers="2")
    s.box(8, 6, 5, 8, 6, 11, "snow", layers="2")
    s.block(4, 6, 6, "iron_block")
    s.block(4, 7, 6, "lightning_rod", facing="up", powered="false", waterlogged="false")
    s.box(4, 2, 10, 8, 2, 10, "gray_concrete")
    s.block(5, 3, 10, "heavy_weighted_pressure_plate", power="0")

    s.box(10, 4, 6, 16, 4, 12, FRAME)
    s.box(11, 4, 7, 15, 4, 11, "light_gray_concrete")
    for x in (10, 16):
        for z in (6, 12):
            s.box(x, 1, z, x, 3, z, FRAME)
            s.block(x, 2, z, ORANGE)
    for z in (7, 9, 11):
        s.block(13, 4, z, LAMP)
        s.box(11, 0, z, 15, 0, z, "polished_andesite")
    s.box(11, 4, 12, 15, 4, 12, ORANGE)
    for x in (4, 8, 12):
        s.box(x, 0, 14, x, 0, 16, PANEL)
    s.box(3, 1, 15, 3, 1, 17, "polished_andesite_slab", type="bottom", waterlogged="false")
    s.box(15, 1, 15, 15, 1, 17, "polished_andesite_slab", type="bottom", waterlogged="false")


def build_ice_track(world, structure):
    templates = {
        "start": start,
        "paddock": paddock,
        "straight": lambda s: course(s, straight),
        "boost": lambda s: course(s, straight, boost=True),
        "right_bend": curve,
        "left_bend": lambda s: curve(s, left=True),
    }
    for name, build in templates.items():
        piece = structure(SIZE, 8, SIZE)
        build(piece)
        world[f"data/craftov/structure/snow/ice_track/{name}.nbt"] = piece.encode()

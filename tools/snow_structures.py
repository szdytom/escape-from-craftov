"""Frostfield templates and their local gameplay markers."""

from dataclasses import replace

from frostfield_buildings import BUILDERS, DIMENSIONS, validate_interior
from frostfield_ice_track import build_ice_track
from frostfield_industrial import INDUSTRIAL
from frostfield_lab_elevator import build_laboratory_elevator
from frostfield_lab_pieces import build_laboratory_pieces
from frostfield_lab_rooms import build_laboratory_rooms
from frostfield_research import RESEARCH
from frostfield_sentries import CEILINGS, SENTRY_MOUNTS, sentry_mounts
from frostfield_sites import INNER_SITES, OUTER_SITES, SUPPLY_SITES
from frostfield_transport import EXTRACTIONS, SPAWNS, TRANSPORT

STONE = "stone_bricks"
FRAME = "polished_deepslate"
PANEL = "light_gray_concrete"
TRIM = "smooth_stone"
LAMP = "sea_lantern"

# General and material crate markers use template coordinates, before the floor offset.
EXTRA_GENERAL = {
    "south_weather": ((11, 1, 3),), "lake_rescue": ((23, 1, 10),),
    "dormitory": ((16, 1, 10),), "field_infirmary": ((15, 1, 3),),
    "north_warehouse": ((16, 1, 3),), "loading_shed": ((3, 1, 3),), "crawler_shop": ((16, 3, 3),),
    "cold_trial": ((16, 1, 3),), "quarantine_shop": ((12, 1, 3),),
    "sample_yard": ((15, 1, 3),), "ice_drill": ((23, 7, 4),),
}
EXTRA_MATERIAL = {
    "snowplow": ((5, 1, 3),),
    "north_warehouse": ((7, 1, 3), (25, 1, 3)), "loading_shed": ((33, 1, 9), (3, 1, 21)),
    "crawler_shop": ((22, 3, 3), (16, 3, 28)),
    "cold_trial": ((16, 1, 24),), "sample_yard": ((21, 1, 3),), "ice_drill": ((12, 7, 8),),
}

# One indoor archive candidate per selected building, in template coordinates.
ARCHIVE_POINTS = {
    "lake_patrol": (3, 1, 13), "south_weather": (21, 1, 15), "north_patrol": (4, 1, 13),
    "east_supply": (3, 1, 13), "dormitory": (3, 1, 6), "field_infirmary": (4, 1, 18),
    "grid_station": (4, 1, 22), "north_warehouse": (32, 1, 23), "east_pump": (23, 1, 17),
    "loading_shed": (3, 1, 23), "service_station": (21, 1, 15), "heating_plant": (12, 1, 6),
    "cold_trial": (4, 1, 23), "hill_observatory": (26, 1, 19), "quarantine_shop": (4, 1, 19),
    "sample_yard": (24, 1, 23), "crop_greenhouse": (12, 1, 23), "ice_drill": (24, 7, 12),
}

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


def metro_platform(s):
    # Along the track is east and the platform is south before rotation or mirroring.
    rail = 2
    floor = 41

    def block(along, y, side, name, **properties):
        s.block(along + 14, y, side - 1, name, **properties)

    def tread(along, y, lo, hi, material, **properties):
        for side in range(lo, hi + 1):
            block(along, y, side, material, **properties)

    def passage(along, y, lo, hi, material, **properties):
        tread(along, y - 1, lo, hi, FRAME)
        tread(along, y, lo, hi, material, **properties)
        for height in range(y + 1, min(y + 5, floor + 1)):
            tread(along, height, lo, hi, "air")

    def stripe(along, y, side, lit):
        block(along, y + 1, side, FRAME)
        block(along, y + 2, side, LAMP if lit else "cyan_terracotta")

    def flight(columns, y, lo, hi, wall, facing, landing):
        for along in columns:
            if along in landing:
                passage(along, y, lo, hi, "cyan_terracotta" if along == landing[0] else TRIM)
            else:
                passage(along, y, lo, hi, "polished_andesite_stairs", facing=facing)
            stripe(along, y, wall, along % 3 == 0)
            if along not in landing:
                y -= 1

    for along in range(-14, 15):
        for side in range(1, 24):
            shell = side == 23 or abs(along) == 14 and side >= 4
            beam = along % 7 == 0
            platform_material = "yellow_concrete" if side == 1 else LAMP if side in (5, 12, 19) and not shell else TRIM
            block(along, rail - 1, side, platform_material)
            for y in range(rail, rail + 5):
                if shell:
                    block(along, y, side, FRAME if beam or y == rail else STONE)
                elif y == rail + 4:
                    block(along, y, side, FRAME if beam else TRIM)
                else:
                    block(along, y, side, "air")
    # Carve the flights into a solid stairwell so that the space between
    # adjacent runs and below the landings cannot become a drop shaft.
    s.box(3, rail, 13, 25, floor - 1, 22, PANEL)
    s.box(3, floor, 13, 25, floor, 22, TRIM)

    # Half-block steps at the entrance, then a covered flight into the first turn.
    for offset in range(12):
        along = -10 + offset
        y = floor - (offset + 1) // 2
        if offset % 2:
            passage(along, y, 18, 22, TRIM)
        else:
            passage(along, y, 18, 22, "smooth_quartz_stairs", facing="west")
        if along < 0:
            for height in range(y + 1, floor + 1):
                tread(along, height, 18, 22, "air")
        for side in (17, 23):
            stripe(along, y, side, along % 3 == 0)

    # The three closed edges of the opening have a solid curb and glazing.
    for along in range(-10, 1):
        for side in (17, 23):
            block(along, floor + 1, side, FRAME)
            block(along, floor + 2, side, "light_blue_stained_glass")
    tread(0, floor + 1, 18, 22, FRAME)
    tread(0, floor + 2, 18, 22, "light_blue_stained_glass")

    upper_turn = floor - 10
    lower_turn = rail + 16
    for along in range(2, 6):
        y = upper_turn + 6 - along
        passage(along, y, 19, 22, "smooth_quartz_stairs", facing="west")
        stripe(along, y, 23, along == 3)
    for along in range(6, 9):
        passage(along, upper_turn, 15, 22, "cyan_terracotta" if along == 8 else TRIM)
        stripe(along, upper_turn, 14, along == 7)
        stripe(along, upper_turn, 23, along == 7)
    for side in range(15, 23):
        stripe(9, upper_turn, side, side in (16, 21))

    # Wide level landings break up both long runs. The enclosed turns force
    # players to change direction on level ground before reaching the next flight.
    flight(range(5, -10, -1), upper_turn, 15, 17, 14, "east", (-2, -3))
    for along in (-11, -10):
        passage(along, lower_turn, 15, 22, "cyan_terracotta" if along == -11 else TRIM)
        stripe(along, lower_turn, 14, along == -11)
        stripe(along, lower_turn, 23, along == -11)
    s.box(2, lower_turn + 3, 14, 2, lower_turn + 4, 21, PANEL)
    for side in range(15, 23):
        stripe(-12, lower_turn, side, side in (16, 21))

    flight(range(-9, 10), lower_turn, 19, 22, 23, "west", (-1, 0))
    for along in (10, 11):
        tread(along, rail - 1, 13, 22, TRIM)
        for height in range(rail, rail + 4):
            tread(along, height, 14, 22, "air")
        tread(along, rail + 4, 13, 22, LAMP if along == 10 else TRIM)
    # Return wall: the platform-side opening is the only way into the bottom landing.
    s.box(26, rail, 13, 27, rail + 4, 22, PANEL)

    block(1, rail, 4, "chest")
    for along in (-10, 8):
        block(along, rail + 1, 2, FRAME)
        block(along, rail, 2, "stripped_spruce_log")


def build_facilities(world, structure):
    templates = {
        "outer_wall": ((252, 9, 228), lambda s: perimeter(s, 7, 112, 3)),
        "inner_wall": ((170, 11, 148), lambda s: perimeter(s, 9, 72, 7, range(99, 102))),
        "metro_platform": ((29, 45, 23), metro_platform),
    }
    for name, (size, builder) in templates.items():
        facility = structure(*size)
        builder(facility)
        world[f"data/craftov/structure/snow/facility/{name}.nbt"] = facility.encode()


def build_snow(world, structure, encode_json):
    build_facilities(world, structure)
    build_ice_track(world, structure)
    build_laboratory_pieces(world, structure)
    build_laboratory_elevator(world, structure)
    mounts_by_model = build_laboratory_rooms(world, structure, encode_json)
    models = {}
    archives = {}
    ground = BUILDERS | INDUSTRIAL | RESEARCH | TRANSPORT | OUTER_SITES | SUPPLY_SITES | INNER_SITES
    if ground.keys() != DIMENSIONS["ground"].keys():
        raise ValueError("Frostfield blueprint catalogue and templates have different entries")
    if SENTRY_MOUNTS.keys() != ground.keys() - TRANSPORT.keys():
        raise ValueError("Frostfield sentry catalogue must cover all buildings except deployment, exits and stations")
    for name, builder in ground.items():
        spec = DIMENSIONS["ground"][name]
        model = structure(*spec["size"])
        interior = builder(model)
        general = EXTRA_GENERAL.get(name, ())
        material = EXTRA_MATERIAL.get(name, ())
        grade = spec["floor"]
        crates = interior.crates + general + material
        if name in ARCHIVE_POINTS:
            x, y, z = point = ARCHIVE_POINTS[name]
            floor = model.blocks.get((x, y - 1, z), ("air",))[0]
            above = model.blocks.get((x, y + 1, z), ("air",))[0]
            roof = any(model.blocks.get((x, h, z), ("air",))[0] in CEILINGS for h in range(y + 2, y + 11))
            if floor == "air" or above != "air" or not roof:
                raise ValueError((name, "invalid indoor archive position", point))
            archives[name] = [(x, y - grade, z)]
            crates += (point,)
        validate_interior(model, name, replace(interior, crates=crates))
        world[f"data/craftov/structure/snow/{name}.nbt"] = model.encode()
        markers = {"crates": interior.crates, "general_crates": general, "material_crates": material,
                   "posts": interior.posts,
                   "light_samples": interior.lights, "route": interior.route}
        if name == "deployment":
            markers["spawns"] = SPAWNS
        if name in EXTRACTIONS:
            markers["controls"] = EXTRACTIONS[name]
        models[name] = {"floor": grade, **{
            key: [(x, y - grade, z) for x, y, z in points] for key, points in markers.items()
        }}
        mounts = sentry_mounts(model, name)
        if mounts:
            mounts_by_model[name] = mounts
    world["data/craftov/craftov/snow_layout.json"] = encode_json(models)
    world["data/craftov/craftov/snow_archives.json"] = encode_json(archives)
    world["data/craftov/craftov/snow_sentry_mounts.json"] = encode_json(mounts_by_model)
    dimension = {
        "type": "minecraft:overworld",
        "generator": {"type": "minecraft:flat", "settings": {
            "biome": "minecraft:snowy_plains", "layers": [{"height": 1, "block": "minecraft:air"}],
            "features": False, "lakes": False, "structure_overrides": [],
        }},
    }
    world["data/craftov/dimension/snow.json"] = dimension
    return dimension

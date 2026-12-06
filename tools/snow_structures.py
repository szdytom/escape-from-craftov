"""Frostfield templates and their local gameplay markers."""

from dataclasses import replace

from frostfield_buildings import BUILDERS, DIMENSIONS, validate_interior
from frostfield_industrial import INDUSTRIAL
from frostfield_lab import FACILITIES, ROOMS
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
    "reception": ((10, 2, 4),), "sorting": ((1, 1, 10),), "triage": ((11, 2, 4),),
    "data": ((1, 1, 8),), "office": ((1, 1, 9),),
}
EXTRA_MATERIAL = {
    "snowplow": ((5, 1, 3),),
    "north_warehouse": ((7, 1, 3), (25, 1, 3)), "loading_shed": ((33, 1, 9), (3, 1, 21)),
    "crawler_shop": ((22, 3, 3), (16, 3, 28)),
    "cold_trial": ((16, 1, 24),), "sample_yard": ((21, 1, 3),), "ice_drill": ((12, 7, 8),),
    "workshop": ((10, 2, 4),), "materials": ((1, 1, 12),), "power": ((13, 1, 6),),
}

# One indoor archive candidate per selected building, in template coordinates.
ARCHIVE_POINTS = {
    "lake_patrol": (3, 1, 13), "south_weather": (21, 1, 15), "north_patrol": (4, 1, 13),
    "east_supply": (3, 1, 13), "dormitory": (3, 1, 6), "field_infirmary": (4, 1, 18),
    "grid_station": (4, 1, 22), "north_warehouse": (32, 1, 23), "east_pump": (23, 1, 17),
    "loading_shed": (3, 1, 23), "service_station": (21, 1, 15), "heating_plant": (12, 1, 6),
    "cold_trial": (4, 1, 23), "hill_observatory": (26, 1, 19), "quarantine_shop": (4, 1, 19),
    "sample_yard": (24, 1, 23), "crop_greenhouse": (12, 1, 23), "ice_drill": (24, 7, 12),
    "archive": (15, 1, 8), "data": (1, 1, 12), "office": (15, 1, 12),
    "materials": (15, 1, 12), "reception": (1, 1, 12), "workshop": (1, 1, 12),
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


def metro_platform(s):
    # Along the track is east and the platform is south before rotation or mirroring.
    rail = 2
    floor = 41
    def block(along, y, side, name, **properties):
        s.block(along + 14, y, side - 1, name, **properties)

    def tread(along, y, lo, hi, material, **properties):
        for side in range(lo, hi + 1):
            block(along, y, side, material, **properties)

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
    for along in range(-11, 12):
        for side in range(14, 24):
            wall = side in (14, 23)
            for y in range(rail, floor):
                block(along, y, side, STONE if wall else "air")
            opening = -10 <= along <= -1 and 18 <= side <= 22
            block(along, floor, side, "air" if opening else TRIM)
        if -10 <= along <= -1:
            for side in (17, 23):
                block(along, floor + 1, side, "glass_pane")
    # At street level, broad limestone treads descend one block in two.
    # The first landing runs into a lit transverse passage under the headhouse.
    for offset in range(12):
        along = -10 + offset
        y = floor - (offset + 1) // 2
        if offset % 2:
            tread(along, y, 18, 22, "smooth_stone")
        else:
            tread(along, y, 18, 22, "smooth_quartz_stairs", facing="west")
        for side in (17, 23):
            for wy in range(y, floor + 1):
                block(along, wy, side, LAMP if wy == y + 2 else TRIM)
    for side in range(17, 24):
        block(0, floor + 1, side, "glass_pane")
    for along in range(0, 9):
        for side in range(18, 23):
            block(along, floor, side, FRAME)
            block(along, floor - 1, side, LAMP if along == 0 or along == 6 else TRIM)
            if along >= 2:
                block(along, floor - 6, side, "smooth_stone")
        for side in (17, 23):
            block(along, floor - 4, side, LAMP)
    for along in (6, 7, 8):
        tread(along, floor - 6, 15, 22, "smooth_stone")
        block(along, floor - 4, 17, "air")
    # Two parallel reversing flights finish the 39-block descent. The bottom
    # concourse opens across the full width of the platform beyond the last step.
    for along in range(-9, 6):
        y = floor - 6 - (5 - along)
        tread(along, y, 15, 17, "polished_andesite_stairs", facing="east")
        block(along, y + 2, 14, LAMP if along % 3 == 0 else STONE)
    for along in (-11, -10):
        tread(along, rail + 18, 15, 22, TRIM)
    for along in range(-9, 10):
        y = rail + 18 - (along + 9)
        tread(along, y, 19, 22, "polished_andesite_stairs", facing="west")
        block(along, y + 2, 23, LAMP if along % 3 == 0 else STONE)
    for along in (10, 11):
        tread(along, rail - 1, 13, 22, TRIM)
        for y in range(rail, rail + 4):
            block(along, y, 14, "air")
        tread(along, rail + 4, 13, 22, LAMP if along == 10 else TRIM)

    block(1, rail, 4, "chest")
    block(-3, rail, 3, "stripped_spruce_log")
    block(-3, rail + 1, 3, "stone_button", face="floor")
    for along in (-10, 8):
        block(along, rail + 1, 2, FRAME)
        block(along, rail, 2, "stripped_spruce_log")


def build_facilities(world, structure):
    templates = {
        "outer_wall": ((252, 9, 228), lambda s: perimeter(s, 7, 112, 3)),
        "inner_wall": ((170, 11, 148), lambda s: perimeter(s, 9, 72, 7, range(99, 102))),
        "sliding_gate": ((7, 6, 11), sliding_gate),
        "metro_platform": ((29, 45, 23), metro_platform),
    }
    for name, (size, builder) in (templates | FACILITIES).items():
        facility = structure(*size)
        builder(facility)
        world[f"data/craftov/structure/snow/facility/{name}.nbt"] = facility.encode()


def build_snow(world, structure, encode_json):
    build_facilities(world, structure)
    models = {}
    archives = {}
    mounts_by_model = {}
    ground = BUILDERS | INDUSTRIAL | RESEARCH | TRANSPORT | OUTER_SITES | SUPPLY_SITES | INNER_SITES
    if ground.keys() != DIMENSIONS["ground"].keys() or ROOMS.keys() != DIMENSIONS["laboratory"]["rooms"].keys():
        raise ValueError("Frostfield blueprint catalogue and templates have different entries")
    if SENTRY_MOUNTS.keys() != (ground.keys() - TRANSPORT.keys()) | ROOMS.keys():
        raise ValueError("Frostfield sentry catalogue must cover all buildings except deployment, exits and stations")
    for name, builder in (ground | ROOMS).items():
        is_room = name in ROOMS
        spec = DIMENSIONS["laboratory"]["rooms"][name] if is_room else DIMENSIONS["ground"][name]
        model = structure(*spec["size"])
        interior = builder(model)
        general = EXTRA_GENERAL.get(name, ())
        material = EXTRA_MATERIAL.get(name, ())
        grade = 0 if is_room else spec["floor"]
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
        if is_room:
            model.block(6, 4, 1, PANEL)
            model.sign(6, 4, 0, {"translate": "room.craftov." + name}, facing="north")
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

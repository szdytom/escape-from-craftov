"""Alternate ceiling mounts for each Frostfield site in template coordinates."""

NORTH, EAST, SOUTH, WEST = "north", "east", "south", "west"

SENTRY_MOUNTS = {
    # Lakeside and outer shelters. Cover the covered approaches, service bays and rear aisles.
    "lake_patrol": [(3, 6, 5, EAST), (14, 6, 7, WEST), (14, 6, 13, NORTH)],
    "south_patrol": [(8, 3, 4, SOUTH), (15, 6, 9, WEST), (7, 6, 13, NORTH)],
    "south_weather": [(11, 3, 3, SOUTH), (5, 6, 10, EAST), (19, 6, 15, WEST)],
    "north_patrol": [(8, 3, 3, SOUTH), (4, 3, 10, EAST), (6, 3, 13, NORTH)],
    "east_supply": [(10, 4, 1, SOUTH), (3, 5, 10, EAST), (19, 5, 10, WEST), (12, 4, 16, NORTH)],
    "lake_rescue": [(29, 5, 7, WEST), (11, 6, 15, EAST), (16, 4, 20, NORTH)],
    "fishing_shed": [(4, 5, 2, EAST), (11, 6, 2, WEST)],
    "forestry": [(10, 3, 3, SOUTH), (6, 4, 11, EAST), (17, 4, 6, WEST), (10, 4, 15, NORTH)],
    "dormitory": [(19, 4, 5, SOUTH), (10, 4, 14, EAST), (28, 4, 10, WEST), (13, 4, 22, NORTH)],
    "grit_shelter": [(5, 5, 1, EAST), (17, 5, 1, WEST), (15, 5, 9, NORTH)],
    "snowplow": [(17, 5, 2, SOUTH), (12, 6, 13, EAST), (26, 3, 16, WEST), (15, 5, 24, NORTH)],
    "avalanche": [(3, 5, 4, EAST), (15, 5, 8, WEST), (10, 5, 12, NORTH)],
    "radio_relay": [(13, 3, 2, SOUTH), (7, 6, 12, EAST), (17, 5, 10, WEST), (14, 3, 18, NORTH)],
    "field_infirmary": [(14, 4, 3, SOUTH), (9, 5, 12, EAST), (21, 5, 12, WEST), (16, 4, 20, NORTH)],

    # Logistics. Favor equipment aisles, vehicle doors and the dry side of each working bay.
    "grid_station": [(18, 4, 3, SOUTH), (21, 4, 23, NORTH), (18, 4, 23, NORTH)],
    "north_warehouse": [(17, 5, 3, SOUTH), (20, 5, 3, SOUTH), (16, 5, 24, NORTH), (20, 5, 24, NORTH)],
    "east_pump": [(12, 4, 3, SOUTH), (5, 6, 10, EAST), (21, 6, 14, WEST)],
    "loading_shed": [(15, 6, 4, SOUTH), (4, 6, 10, EAST), (32, 6, 16, WEST), (21, 6, 22, NORTH)],
    "service_station": [(6, 6, 5, EAST), (21, 6, 9, WEST), (11, 6, 15, NORTH)],
    "storage_yard": [(6, 5, 15, EAST), (32, 5, 15, WEST), (29, 5, 20, WEST)],
    "heating_plant": [(17, 4, 7, SOUTH), (19, 10, 19, EAST), (36, 3, 20, WEST), (27, 4, 27, NORTH)],
    "crawler_shop": [(16, 8, 3, SOUTH), (22, 8, 3, SOUTH), (16, 8, 28, NORTH), (20, 8, 28, NORTH)],
    "fuel_farm": [(19, 4, 20, NORTH), (24, 4, 20, NORTH), (27, 5, 29, NORTH)],

    # Research grounds. The two rocket sites use long interior lanes with cover off-axis.
    "cold_trial": [(17, 4, 3, SOUTH), (20, 4, 24, NORTH)],
    "hill_observatory": [(14, 3, 3, SOUTH), (6, 6, 10, EAST), (25, 6, 15, WEST), (15, 6, 19, NORTH)],
    "quarantine_shop": [(13, 4, 3, SOUTH), (9, 6, 9, EAST), (20, 6, 13, WEST), (16, 4, 20, NORTH)],
    "sample_yard": [(7, 5, 8, EAST), (29, 5, 8, WEST), (32, 6, 20, WEST)],
    "crop_greenhouse": [(8, 6, 8, SOUTH), (22, 4, 3, SOUTH), (36, 6, 9, WEST), (18, 4, 24, NORTH)],
    "ice_drill": [(32, 12, 7, WEST), (22, 12, 14, NORTH)],

    # Laboratory. Face across the rooms or down their own aisles, with each mount below its storey's ceiling.
    "reception": [(2, 6, 4, EAST), (14, 6, 8, WEST), (7, 6, 12, NORTH)],
    "sorting": [(11, 6, 2, SOUTH), (2, 6, 8, EAST), (14, 6, 11, WEST)],
    "airlock": [(2, 6, 5, EAST), (14, 6, 5, WEST), (3, 6, 11, EAST)],
    "changing": [(7, 6, 4, SOUTH), (14, 6, 9, WEST), (7, 6, 12, NORTH)],
    "triage": [(2, 6, 8, EAST), (9, 6, 12, NORTH)],
    "pretreatment": [(11, 6, 2, SOUTH), (7, 6, 9, NORTH), (11, 6, 12, NORTH)],
    "cold": [(7, 6, 2, SOUTH), (10, 6, 12, NORTH)],
    "workshop": [(9, 6, 2, SOUTH), (14, 6, 8, WEST), (7, 6, 12, NORTH)],
    "security": [(14, 6, 4, WEST), (2, 6, 8, EAST), (14, 6, 10, WEST)],
    "containment": [(5, 6, 2, SOUTH), (11, 6, 2, SOUTH)],
    "observation": [(2, 6, 2, EAST), (14, 6, 4, WEST)],
    "archive": [(5, 6, 2, SOUTH), (9, 4, 9, NORTH), (7, 4, 13, NORTH)],
    "data": [(7, 6, 2, SOUTH), (10, 6, 12, NORTH)],
    "microscopy": [(14, 6, 4, WEST), (2, 6, 8, EAST), (14, 6, 10, WEST)],
    "chemistry": [(3, 6, 2, SOUTH), (14, 6, 9, WEST), (7, 6, 12, NORTH)],
    "thermal": [(2, 6, 4, EAST), (14, 6, 6, WEST)],
    "materials": [(14, 6, 4, WEST), (2, 6, 8, EAST), (5, 6, 12, NORTH)],
    "growth": [(7, 6, 2, SOUTH), (4, 6, 8, EAST), (14, 6, 9, WEST)],
    "office": [(11, 6, 2, SOUTH), (2, 6, 8, EAST), (14, 6, 10, WEST)],
    "power": [(7, 6, 1, SOUTH), (13, 6, 9, WEST), (7, 6, 13, NORTH)],
    "exchanger": [(9, 6, 1, SOUTH), (11, 6, 7, WEST), (7, 6, 13, NORTH)],
    "refrigeration": [(5, 6, 1, SOUTH), (12, 6, 8, WEST), (11, 6, 13, NORTH)],
    "effluent": [(13, 6, 6, WEST), (6, 6, 13, EAST)],
    "sealed_storage": [(5, 6, 1, SOUTH), (3, 6, 8, EAST), (13, 6, 10, WEST)],
}

CEILINGS = {
    "cyan_terracotta", "dark_oak_planks", "deepslate_bricks", "gray_concrete", "light_gray_concrete",
    "oak_planks", "polished_andesite", "polished_deepslate", "red_terracotta", "sea_lantern",
    "shroomlight", "smooth_quartz", "smooth_stone", "spruce_log", "spruce_planks",
    "stone_bricks", "stripped_spruce_log", "waxed_copper_block", "white_concrete",
    "yellow_terracotta",
}


def sentry_mounts(model, name):
    mounts = SENTRY_MOUNTS.get(name, ())
    positions = {(x, y, z) for x, y, z, _ in mounts}
    if len(positions) != len(mounts):
        raise ValueError((name, "duplicate sentry mount"))
    w, h, d = model.size
    for x, y, z in positions:
        if not (0 <= x < w and 3 <= y < h - 1 and 0 <= z < d):
            raise ValueError((name, (x, y, z), "sentry mount outside template"))
        ceiling = model.blocks.get((x, y + 1, z), ("air",))[0]
        if any(model.blocks.get((x, height, z), ("air",))[0] != "air" for height in (y, y - 1)):
            raise ValueError((name, (x, y, z), "blocked sentry mount"))
        if ceiling not in CEILINGS:
            raise ValueError((name, (x, y, z), "unsupported sentry mount", ceiling))
    return [{"pos": [x, y, z], "facing": facing} for x, y, z, facing in mounts]

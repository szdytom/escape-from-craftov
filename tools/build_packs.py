#!/usr/bin/env python3
"""Build the two server packs, including the original structure templates."""
import argparse
import gzip
import json
import math
import struct
import zipfile
from pathlib import Path

from base_rooms import layout as base_layout
from cargo_structures import (CANAL_DECK, BONDED_BUILDINGS, EXTRACTIONS, FREIGHT_BUILDINGS, HIGH_BUILDINGS,
                              SERVICE_BUILDINGS, extraction_controls, landmark, dispatch_bay, west_checkpoint)
import cinder_structures
import development_structures
from snow_structures import build_snow
from structure_nbt import PAINTING_FACINGS

NAMESPACE = "craftov"
PACK_FORMAT = 48
DATA_VERSION = 3955
HEALING_POTION = "minecraft:strong_healing"
EXPERIENCE_BOTTLE_LOOT = ("experience_bottle", 1, 1)
FOOD_CRATE_POTIONS = (
    "minecraft:healing",
    "minecraft:strong_healing",
    "minecraft:regeneration",
    "minecraft:long_regeneration",
    "minecraft:strong_regeneration",
)


def string(value):
    data = value.encode("utf-8")
    return struct.pack(">H", len(data)) + data


def nbt(kind, value):
    if kind == 1:
        return struct.pack(">b", value)
    if kind == 3:
        return struct.pack(">i", value)
    if kind == 6:
        return struct.pack(">d", value)
    if kind == 8:
        return string(value)
    if kind == 9:
        element, values = value
        return struct.pack(">bi", element, len(values)) + b"".join(nbt(element, v) for v in values)
    if kind == 10:
        return b"".join(bytes([tag]) + string(key) + nbt(tag, item)
                        for key, (tag, item) in value.items()) + b"\0"
    raise ValueError(kind)


class Structure:
    def __init__(self, width, height, depth):
        self.size = (width, height, depth)
        self.blocks = {}
        self.entities = []

    def block(self, x, y, z, block, nbt_data=None, **properties):
        self.blocks[(x, y, z)] = (block, properties, nbt_data)

    def box(self, x1, y1, z1, x2, y2, z2, block, **properties):
        for y in range(y1, y2 + 1):
            for z in range(z1, z2 + 1):
                for x in range(x1, x2 + 1):
                    self.block(x, y, z, block, **properties)

    def sign(self, x, y, z, title, subtitle="", facing="south", *, preserve_text=False, font=None,
             top="", bottom="", previous_title=None):
        messages = [json.dumps({"text": text, "font": font} if font and text else text)
                    for text in (top, title, subtitle, bottom)]
        data = {
            "id": (8, "minecraft:sign"),
            "front_text": (10, {
                "messages": (9, (8, messages)),
                "color": (8, "black"),
                "has_glowing_text": (1, 1),
            }),
            "is_waxed": (1, 1),
        }
        if preserve_text:
            data["craftov:preserve_sign_text"] = (1, 1)
        if previous_title:
            data["craftov:previous_sign_title"] = (8, previous_title)
        self.block(x, y, z, "oak_wall_sign", data, facing=facing, waterlogged="false")

    def entity(self, position, data):
        anchor = tuple(math.floor(p) for p in position)
        assert all(0 <= p < bound for p, bound in zip(anchor, self.size)), anchor
        self.entities.append({
            "pos": (9, (6, position)),
            "blockPos": (9, (3, anchor)),
            "nbt": (10, data),
        })

    def painting(self, x, y, z, variant, facing):
        self.entity((x + 0.5, y + 0.5, z + 0.5), {
            "id": (8, "minecraft:painting"),
            "variant": (8, variant),
            "facing": (1, PAINTING_FACINGS.index(facing)),
            "TileX": (3, x),
            "TileY": (3, y),
            "TileZ": (3, z),
        })

    def encode(self, *alternatives):
        for alternate in alternatives:
            if alternate.size != self.size or alternate.blocks.keys() != self.blocks.keys():
                raise ValueError("Structure palettes must share their dimensions and block positions")
            if alternate.entities != self.entities:
                raise ValueError("Structure palettes must share their entities")
        palettes = [[] for _ in range(1 + len(alternatives))]
        indexes = {}
        blocks = []
        for pos, (block, properties, nbt_data) in self.blocks.items():
            assert all(0 <= p < bound for p, bound in zip(pos, self.size)), pos
            states = [(block, properties)]
            for alternate in alternatives:
                alt_block, alt_properties, alt_nbt = alternate.blocks[pos]
                if alt_nbt != nbt_data:
                    raise ValueError(f"Structure palettes must share block entity data at {pos}")
                states.append((alt_block, alt_properties))
            key = tuple((name, tuple(sorted(props.items()))) for name, props in states)
            if key not in indexes:
                indexes[key] = len(indexes)
                for palette, (name, props) in zip(palettes, states):
                    state = {"Name": (8, name if ":" in name else "minecraft:" + name)}
                    if props:
                        state["Properties"] = (10, {name: (8, value) for name, value in props.items()})
                    palette.append(state)
            entry = {"pos": (9, (3, pos)), "state": (3, indexes[key])}
            if nbt_data is not None:
                entry["nbt"] = (10, nbt_data)
            blocks.append(entry)
        root = {"DataVersion": (3, DATA_VERSION), "size": (9, (3, self.size))}
        if alternatives:
            root["palettes"] = (9, (9, [(10, palette) for palette in palettes]))
        else:
            root["palette"] = (9, (10, palettes[0]))
        root.update(blocks=(9, (10, blocks)), entities=(9, (10, self.entities)))
        return gzip.compress(b"\x0a\x00\x00" + nbt(10, root), mtime=0)


def lobby():
    s = Structure(33, 9, 25)
    s.box(0, 0, 0, 32, 7, 24, "air")
    s.box(0, 0, 0, 32, 0, 24, "polished_andesite")
    s.box(0, 7, 0, 32, 7, 24, "oak_planks")
    for z in (0, 24):
        s.box(0, 1, z, 32, 6, z, "oak_planks")
        s.box(0, 1, z, 32, 1, z, "polished_andesite")
        for x in (1, 6, 11, 16, 21, 26, 31):
            s.box(x, 1, z, x, 6, z, "stripped_spruce_log")
    for x in (0, 32):
        s.box(x, 1, 1, x, 6, 23, "oak_planks")
        s.box(x, 1, 1, x, 1, 23, "polished_andesite")
        for z in (1, 6, 12, 18, 23):
            s.box(x, 1, z, x, 6, z, "stripped_spruce_log")
    for z in (3, 8, 13, 18, 23):
        s.box(1, 6, z, 31, 6, z, "stripped_spruce_log", axis="x")
        for x in (3, 8, 13, 19, 25, 30):
            s.block(x, 5, z, "lantern", hanging="true", waterlogged="false")

    s.box(12, 0, 8, 23, 0, 20, "polished_andesite")
    s.box(13, 0, 9, 22, 0, 19, "smooth_stone")
    s.box(14, 0, 10, 21, 0, 18, "polished_andesite")
    for x in (13, 22):
        for z in (9, 19):
            s.block(x, 0, z, "sea_lantern")
    for x in (16, 19):
        s.block(x, 7, 11, "shroomlight")
        s.block(x, 7, 16, "shroomlight")
    for x in (4, 9, 16, 22, 28):
        s.block(x, 0, 6, "sea_lantern")

    lobby_warehouse(s)
    for x in (2, 4, 6, 8):
        s.box(x, 1, 3, x, 3, 3, "stripped_spruce_log")
        s.block(x, 0, 4, "spruce_planks")
    stations = [
        (None, 10, "spruce_slab", None, ""),
        (None, 16, "air", "mer ven", "rai tera"),
        ("tasks", 22, "lectern", "tor dara", "kes orin"),
        ("departure", 28, "lodestone", "vel sai", "nor tera"),
    ]
    for _, x, block, title, subtitle in stations:
        s.box(x - 1, 1, 3, x + 1, 4, 3, "oak_planks")
        s.box(x - 1, 1, 3, x - 1, 4, 3, "stripped_spruce_log")
        s.box(x + 1, 1, 3, x + 1, 4, 3, "stripped_spruce_log")
        if block == "spruce_slab":
            s.block(x, 1, 4, block, type="top")
        else:
            s.block(x, 1, 4, block)
        s.block(x + 1, 1, 4, "spruce_slab", type="top")
        s.block(x - 1, 1, 4, "spruce_trapdoor", facing="south", half="top", open="true")
        if title is not None:
            s.sign(x, 3, 4, title, subtitle, font="minecraft:alt")
        s.block(x, 5, 3, "lantern", hanging="true", waterlogged="false")

    for z in (10, 16, 21):
        s.box(26, 1, z, 30, 1, z, "spruce_slab", type="top")
        s.block(30, 2, z, "lantern")
    s.box(29, 1, 11, 29, 1, 14, "spruce_stairs", facing="east")
    s.box(29, 1, 17, 29, 1, 19, "spruce_stairs", facing="east")
    lobby_back_wall(s)
    return s, {name: [x, 1, 4] for name, x, _, _, _ in stations if name is not None}


def lobby_warehouse(s):
    s.box(1, 0, 7, 9, 0, 22, "spruce_planks")
    s.box(2, 0, 9, 3, 0, 20, "cyan_concrete")
    s.box(7, 0, 9, 8, 0, 20, "cyan_concrete")
    s.box(1, 1, 7, 10, 6, 7, "oak_planks")
    s.box(10, 1, 7, 10, 6, 23, "oak_planks")
    s.box(10, 1, 10, 10, 3, 12, "air")
    s.box(10, 4, 10, 10, 4, 12, "stripped_spruce_log", axis="z")
    s.box(10, 0, 10, 10, 0, 12, "spruce_planks")
    for z in (7, 9, 13, 18, 23):
        s.box(10, 1, z, 10, 6, z, "stripped_spruce_log")
    for x in (1, 4, 7, 10):
        s.box(x, 1, 7, x, 6, 7, "stripped_spruce_log")
    s.sign(11, 4, 11, "vek tala", "mer orin", facing="east", font="minecraft:alt")
    for z in (9, 15, 21):
        for x in (2, 8):
            s.block(x, 0, z, "sea_lantern")
        s.block(5, 7, z, "shroomlight")
    s.box(2, 1, 21, 3, 1, 21, "spruce_slab", type="top")
    s.box(3, 3, 23, 7, 3, 23, "spruce_slab", type="top")


def lobby_back_wall(s):
    s.box(11, 2, 23, 31, 5, 23, "oak_planks")
    for x in (12, 26):
        s.box(x, 2, 23, x + 4, 4, 23, "bookshelf")

    s.box(18, 0, 21, 24, 0, 23, "bricks")
    s.block(21, 0, 20, "sea_lantern")
    s.box(18, 1, 22, 24, 1, 23, "bricks")
    s.box(18, 2, 22, 19, 3, 23, "bricks")
    s.box(23, 2, 22, 24, 3, 23, "bricks")
    s.box(18, 2, 24, 24, 4, 24, "bricks")
    s.box(18, 4, 22, 24, 4, 23, "bricks")
    s.box(20, 5, 23, 22, 6, 24, "bricks")
    # Close off the firebox so players cannot walk onto the lit campfire.
    s.box(20, 2, 22, 22, 3, 22, "glass")
    s.block(21, 2, 23, "campfire", facing="north", lit="true", signal_fire="false", waterlogged="false")


def lobby_cookyard(s):
    before = Structure(*s.size)
    after = Structure(*s.size)
    after.box(18, 2, 21, 24, 7, 24, "air")
    after.box(18, 0, 21, 24, 0, 24, "stone_bricks")
    after.box(18, 1, 22, 24, 1, 23, "air")
    after.box(18, 1, 24, 24, 2, 24, "stone_bricks")
    after.box(19, 1, 23, 23, 1, 23, "polished_andesite")
    for x in (20, 22):
        after.block(x, 2, 23, "campfire", facing="north", lit="true", signal_fire="false", waterlogged="false")
    for x in (18, 24):
        after.block(x, 1, 22, "stone_bricks")
        after.block(x, 2, 22, "lantern", hanging="false", waterlogged="false")
    after.block(21, 1, 23, "smoker", facing="north", lit="false")
    after.sign(21, 2, 23, "sul dara", "vel orin", facing="north", font="minecraft:alt")
    for position, new in list(after.blocks.items()):
        old = s.blocks[position]
        if old == new:
            del after.blocks[position]
        else:
            before.blocks[position] = old
            s.blocks[position] = new
    return before, after


def lobby_repairs(s):
    repair = Structure(*s.size)
    repair.box(18, 3, 24, 24, 6, 24, "stone_bricks")
    repair.box(18, 7, 21, 24, 7, 24, "oak_planks")
    repair.box(18, 6, 23, 24, 6, 23, "stripped_spruce_log", axis="x")
    for x in (12, 26):
        repair.box(x, 1, 23, x + 4, 1, 23, "polished_andesite")
    assert all(s.blocks[pos][0] == "air" for pos in repair.blocks)
    s.blocks.update(repair.blocks)
    return repair


MODULES = {
    "START": (("West Checkpoint", 17, 18, "checkpoint"), ("Dispatch Bay", 19, 20, "dispatch")),
    "EXIT": (("Road Gate", 17, 18, "gate"), ("Rail Ramp", 15, 25, "rail"), ("Canal Gate", 19, 20, "canal")),
    "SERVICE": (("Break Room", 17, 21, "cottage"), ("Motor Workshop", 19, 20, "garage"),
                ("Fuel Island", 17, 23, "fuel"), ("Pipe Garden", 19, 22, "garden"),
                ("Tool Shed", 13, 17, "shed")),
    "FREIGHT": (("Rail Siding", 23, 27, "siding"), ("Container Row", 21, 25, "containers"),
                ("Sorting Hall", 23, 26, "hall"), ("Crane Bay", 21, 25, "crane"),
                ("Cold Store", 17, 23, "cold")),
    "BONDED": (("Guard Barracks", 17, 23, "barracks"), ("Scanner Court", 19, 25, "scanners"),
               ("Watch Platform", 17, 18, "tower"), ("Walled Depot", 21, 24, "depot"),
               ("Security Relay", 15, 20, "relay")),
    "HIGH": (("Bonded Vault", 23, 26, "vault"), ("Sealed Freight", 23, 27, "sealed"),
             ("Customs Archive", 19, 27, "archive")),
}

DISTRICTS = {
    "START": ("blue_concrete", "polished_andesite", "STAGING"),
    "EXIT": ("lime_concrete", "smooth_stone", "EXTRACTION"),
    "SERVICE": ("cyan_concrete", "mud_bricks", "LOW RISK"),
    "FREIGHT": ("orange_concrete", "smooth_stone", "MEDIUM RISK"),
    "BONDED": ("red_concrete", "polished_deepslate", "HIGH RISK"),
    "HIGH": ("red_concrete", "deepslate_tiles", "HIGH RISK"),
}

CRATE_LAYOUTS = {
    "checkpoint": ("ammo",), "dispatch": ("ammo",),
    "cottage": ("food", "material"), "garage": ("food", "tactical"),
    "fuel": ("food", "material"), "garden": ("food", "ammo"), "shed": ("material", "tactical"),
    "siding": ("ammo", "food"), "containers": ("tactical", "food"), "hall": ("tactical", "food"),
    "crane": ("material", "ammo"), "cold": ("food", "tactical"),
    "barracks": ("tactical", "food"), "scanners": ("tactical", "material"), "tower": ("ammo", "tactical"),
    "depot": ("tactical", "ammo"), "relay": ("food", "material"),
    "vault": ("tactical", "ammo", "material"), "sealed": ("tactical", "loot", "ammo"),
    "archive": ("tactical", "material", "loot"),
}

# Additional crates sit in work areas and along storage aisles.
YARD_EXTRA_CRATES = {
    "cottage": ((3, 6), (13, 8)),
    "garage": ((5, 13), (12, 9)),
    "fuel": ((4, 5), (12, 8)),
    "garden": ((6, 11), (15, 10)),
    "shed": ((4, 12), (8, 4)),
    "siding": ((9, 6), (9, 20), (13, 13)),
    "containers": ((16, 9), (4, 18), (13, 12)),
    "hall": ((19, 18), (19, 8), (8, 13)),
    "crane": ((16, 8), (3, 6), (7, 12)),
    "cold": ((5, 11), (3, 15), (13, 10)),
    "barracks": ((11, 8), (13, 11), (13, 17), (3, 16)),
    "scanners": ((4, 6), (13, 8), (4, 12), (11, 18)),
    "tower": ((13, 6), (4, 4), (11, 9), (4, 12)),
    "depot": ((16, 9), (4, 17), (13, 12), (7, 12)),
    "relay": ((4, 11), (4, 6), (3, 14), (10, 11)),
    "vault": ((3, 6), (17, 8), (3, 20), (14, 13), (16, 20)),
    "sealed": ((3, 5), (19, 5), (7, 13), (15, 13), (8, 18)),
    "archive": ((15, 7), (12, 13), (6, 13), (4, 5), (3, 18)),
}

# The front and rear lintels cover the approaches; a crossbeam covers the interior aisle.
ARMORY_SENTRY_MOUNTS = {
    "vault": ((11, 5, 3, "north"), (11, 5, 22, "south"), (8, 7, 11, "east")),
    "sealed": ((11, 5, 3, "north"), (11, 5, 23, "south"), (14, 7, 16, "west")),
    "archive": ((9, 5, 3, "north"), (9, 5, 23, "south"), (6, 7, 16, "east")),
}

CINDER_EXTRA_CRATES = {
    "nursery": ((3, 5), (12, 5)),
    "shrine": ((13, 8), (4, 15)),
    "watch": ((12, 13), (5, 4)),
    "ossuary": ((4, 17), (12, 7)),
    "kilns": ((6, 4), (17, 10)),
    "survey": ((11, 8), (4, 12)),
    "forge": ((18, 20), (3, 6), (8, 12)),
    "exchange": ((17, 9), (4, 6), (4, 18)),
    "quartz": ((15, 10), (19, 8), (4, 17)),
    "slag": ((13, 3), (8, 9), (10, 16)),
    "reservoir": ((14, 8), (8, 18), (13, 12)),
    "pilgrim": ((12, 8), (3, 20), (6, 13)),
    "docks": ((4, 6), (15, 19), (7, 12)),
    "battery": ((13, 11), (19, 8), (3, 16), (8, 12)),
    "bastion": ((3, 18), (18, 8), (15, 12), (8, 12)),
    "reliquary": ((4, 16), (14, 7), (13, 11), (6, 11)),
    "belfry": ((17, 18), (13, 15), (3, 18), (4, 5)),
    "redoubt": ((19, 8), (3, 18), (13, 12), (8, 12)),
    "tribunal": ((3, 6), (17, 8), (7, 12), (12, 13)),
    "citadel": ((4, 21), (17, 14), (7, 5), (9, 14), (22, 21)),
}

CINDER_ARCHIVE_POINTS = {
    "nursery": (13, 1, 4), "shrine": (3, 1, 4), "watch": (13, 1, 4),
    "ossuary": (5, 1, 9), "kilns": (8, 1, 3), "survey": (13, 1, 7),
    "forge": (3, 1, 12), "exchange": (3, 1, 3), "quartz": (3, 1, 5),
    "slag": (4, 1, 3), "reservoir": (3, 1, 3), "pilgrim": (4, 1, 13),
    "docks": (15, 1, 13), "battery": (3, 1, 9), "bastion": (3, 1, 10),
    "reliquary": (3, 1, 11), "belfry": (16, 1, 5), "redoubt": (2, 1, 7),
    "tribunal": (3, 1, 12), "citadel": (19, 1, 25),
}

EXTRA_CRATE_TYPES = {
    "SERVICE": ("material", "ammo"),
    "FREIGHT": ("material", "ammo", "loot"),
    "BONDED": ("material", "ammo", "tactical", "loot"),
    "HIGH": ("loot", "ammo", "material", "tactical", "food"),
}


def add_extra_crates(s, role, design, positions, y, loot):
    if role not in EXTRA_CRATE_TYPES:
        return
    for (x, z), kind in zip(positions[design], EXTRA_CRATE_TYPES[role], strict=True):
        if (s.blocks.get((x, y - 1, z), ("air",))[0] in ("air", "water", "lava")
                or any(s.blocks.get((x, height, z), ("air",))[0] != "air" for height in (y, y + 1))):
            raise ValueError((design, (x, y, z), "no clear, supported space for crate"))
        s.block(x, y, z, f"searchable_crates:{kind}_crate", facing="north")
        loot.append((x, y, z))


def searchable_barrels(s):
    positions = []
    for pos, (block, properties, _) in s.blocks.items():
        if block == "barrel":
            s.block(*pos, "searchable_crates:loot_barrel", facing=properties.get("facing", "north"))
            positions.append(pos)
    return positions


def clear_at(s, x, y, z):
    return s.blocks.get((x, y, z), ("air",))[0] in ("air", "rail")


def passable_at(s, x, y, z):
    block, props, _ = s.blocks.get((x, y, z), ("air", {}, None))
    return block in ("air", "rail") or (block.endswith("_door") and props.get("open") == "true")


def control_floor(design):
    return {"canal": CANAL_DECK, "rail": 1}.get(design, 0)


def control_depth(design, depth):
    return depth - 5 if design == "gate" else 6


def check_access(s, name, role, c, w, d, loot, control_floor=0, console_z=6, walk_floor=0, console_x=None):
    if walk_floor:
        for x in range(c - 1, c + 2):
            stair, props, _ = s.blocks[x, walk_floor, 1]
            if not stair.endswith("_stairs") or props.get("facing") != "south":
                raise ValueError((name, "missing entry step", x))
            if any(not clear_at(s, x, y, z) for y in (walk_floor + 1, walk_floor + 2) for z in (1, 2)):
                raise ValueError((name, "blocked entry step", x))
    queue = [(c, 2 if walk_floor else 0)]
    reached = set(queue)
    for x, z in queue:
        for dx, dz in ((0, 1), (1, 0), (0, -1), (-1, 0)):
            tx, tz = x + dx, z + dz
            if (
                0 <= tx < w
                and 0 <= tz < d
                and (tx, tz) not in reached
                and (not walk_floor or (tz >= 2 and not clear_at(s, tx, walk_floor, tz)))
                and all(passable_at(s, tx, y, tz) for y in (walk_floor + 1, walk_floor + 2))
            ):
                reached.add((tx, tz))
                queue.append((tx, tz))
    if role == "HIGH" and (c, d - 1) not in reached:
        raise ValueError((name, "rear entrance cannot be reached"))
    if walk_floor:
        if role == "EXIT" and (console_x, console_z - 1) not in reached:
            raise ValueError((name, "extraction controls cannot be approached across platform"))
    elif control_floor == 1:
        if (c, 1) not in reached or s.blocks[c, 1, 2][:2] != ("polished_andesite_stairs", {"facing": "south"}):
            raise ValueError((name, "missing platform approach"))
        for z in range(2, console_z):
            if not all(clear_at(s, c, y, z) for y in (2, 3)) or clear_at(s, c, 1, z):
                raise ValueError((name, "blocked boarding lane", z))
    elif control_floor:
        # Follow the paved landing, each riser and the deck up to the console.
        stair_x = c + 4
        quay = [(c, z) for z in range(4)] + [(x, 3) for x in range(c + 1, stair_x + 1)]
        if any(
            (x, z) not in reached
            or s.blocks.get((x, 0, z), ("air",))[0] not in ("dark_prismarine", "polished_andesite", "stone_bricks")
            for x, z in quay
        ):
            raise ValueError((name, "missing dry route to stair foot"))
        route = [(stair_x, y, 3 + y) for y in range(1, control_floor + 1)]
        route += [(stair_x, control_floor, z) for z in (6, 7)]
        route += [(x, control_floor, 7) for x in range(c, stair_x)]
        for x, y, z in route:
            floor = s.blocks.get((x, y, z), ("air",))[0]
            stairs = z in range(4, 4 + control_floor)
            if (
                (stairs and (floor != "spruce_stairs" or s.blocks[x, y, z][1].get("facing") != "south"))
                or (not stairs and floor != "spruce_planks")
                or not all(clear_at(s, x, y + dy, z) for dy in (1, 2))
            ):
                raise ValueError((name, "broken deck approach", x, y, z))
    elif role == "EXIT" and (c, console_z - 1) not in reached:
        raise ValueError((name, "extraction lever cannot be reached"))
    if role == "START" and not all((x, z) in reached for x in range(c - 1, c + 2) for z in range(4, 7)):
        raise ValueError((name, "deployment area cannot be reached"))
    for x, y, z in loot:
        if not any((x + dx, z + dz) in reached for dx, dz in ((0, 1), (1, 0), (0, -1), (-1, 0))):
            raise ValueError((name, (x, y, z), "loot cannot be reached"))
    return reached


def module(role, name, w, d, design):
    s = Structure(w, 16, d)
    c = w // 2
    color, floor, label = DISTRICTS[role]
    s.box(1, 0, 2, w - 2, 0, d - 3, floor)
    s.box(2, 0, 1, w - 3, 0, d - 2, floor)
    s.box(c - 1, 0, 0, c + 1, 0, 2, floor)
    s.block(c, 0, 0, color)
    if role == "HIGH":
        s.box(c - 1, 0, d - 3, c + 1, 0, d - 1, floor)
        s.block(c, 0, d - 1, color)
    if role == "START":
        if design == "checkpoint":
            west_checkpoint(s, w, d)
        else:
            dispatch_bay(s, w, d)
    elif role == "EXIT":
        EXTRACTIONS[design](s, w, d)
        extraction_controls(s, c, control_floor(design), control_depth(design, d))
        if design == "canal":
            s.sign(w - 2, 3, 3, name, label, facing="north")
    elif role == "SERVICE":
        SERVICE_BUILDINGS[design](s, w, d)
    elif role == "FREIGHT":
        FREIGHT_BUILDINGS[design](s, w, d)
    elif role == "BONDED":
        BONDED_BUILDINGS[design](s, w, d)
    else:
        HIGH_BUILDINGS[design](s, w, d)
    if role not in ("START", "EXIT", "HIGH") and design not in ("siding", "containers", "tower"):
        landmark(s, name, label, color, design, w, d)

    loot = {
        "START": [(c + 3, 1, 6)],
        "EXIT": [],
        "SERVICE": [(c + 2, 1, d - 3), (c - 1, 1, d // 2)],
        "FREIGHT": [(c + 2, 1, d - 4), (c - 2, 1, d // 2)],
        "BONDED": [(c + 1, 1, d - 5), (c - 2, 1, d // 2)],
        "HIGH": [(c, 1, d // 2), (c - 2, 1, d // 2 - 2), (c + 2, 1, d // 2 + 2)],
    }[role]
    # These furnished templates reserve actual shelf and receiving-desk positions.
    if design == "checkpoint":
        loot = [(4, 1, d - 4)]
    elif design == "dispatch":
        loot = [(w - 4, 1, 10)]
    elif design == "cottage":
        loot = [(5, 1, d - 4), (c + 1, 1, d - 4)]
    elif design == "fuel":
        loot = [(3, 1, d - 5), (w - 4, 1, d - 6)]
    elif design == "garden":
        loot = [(c + 1, 1, d - 4), (c + 3, 1, d - 4)]
    elif design == "shed":
        loot = [(3, 1, 6), (w - 4, 1, 10)]
    elif design == "garage":
        loot = [(w - 4, 1, 4), (3, 1, 8)]
    elif design == "siding":
        loot = [(w - 4, 2, 12), (w - 4, 2, 19)]
    elif design == "containers":
        loot = [(3, 1, 11), (w - 4, 1, 17)]
    elif design == "crane":
        loot = [(4, 1, d - 5), (c + 1, 1, d - 4)]
    elif design == "cold":
        loot = [(w - 5, 1, 7), (w - 5, 1, 18)]
    elif design == "barracks":
        loot = [(c - 2, 1, d - 4), (3, 1, 9)]
    elif design == "scanners":
        loot = [(4, 1, d - 4), (w - 5, 1, d - 4)]
    elif design == "tower":
        loot = [(6, 1, 9), (w - 4, 1, d - 4)]
    elif design == "depot":
        loot = [(4, 1, 7), (c + 2, 1, d - 3)]
    elif design == "relay":
        loot = [(w - 4, 1, 7), (c + 2, 1, d - 4)]
    elif design == "vault":
        loot = [(c - 1, 2, 16), (c - 1, 2, 9), (w - 5, 2, d - 7)]
    elif design == "sealed":
        loot = [(4, 2, d - 7), (w - 5, 2, d - 7), (c + 2, 2, 12)]
    elif design == "archive":
        loot = [(w - 6, 2, d - 7), (4, 2, d - 7), (c - 3, 2, 6)]
    elif design == "hall":
        loot = [(7, 1, 5), (6, 1, d - 3)]
    crate_types = CRATE_LAYOUTS.get(design, ())
    if len(crate_types) != len(loot):
        raise ValueError((name, "crate types do not match loot positions"))
    for (x, y, z), kind in zip(loot, crate_types):
        s.block(x, y, z, f"searchable_crates:{kind}_crate", facing="north")
        if role != "HIGH" and not clear_at(s, x, y + 1, z):
            s.block(x, y + 1, z, "air")

    raised = design == "siding" or role == "HIGH"
    add_extra_crates(s, role, design, YARD_EXTRA_CRATES, 2 if raised else 1, loot)
    if raised:
        # The roadway is at grade; crates and patrols stand on the raised floor.
        if s.blocks[c, 1, 2][0] != "polished_andesite_stairs" or any(
            not clear_at(s, c, y, z) for z in (0, 1, 2) for y in (2, 3)
        ):
            raise ValueError((name, "blocked loading stair"))
        reached = {(c, 3)}
        queue = [(c, 3)]
        for x, z in queue:
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                tx, tz = x + dx, z + dz
                if (
                    (tx, tz) not in reached
                    and not clear_at(s, tx, 1, tz)
                    and all(passable_at(s, tx, y, tz) for y in (2, 3))
                ):
                    reached.add((tx, tz))
                    queue.append((tx, tz))
        if role == "HIGH" and ((c, d - 4) not in reached or s.blocks[c, 1, d - 3][1].get("facing") != "north"):
            raise ValueError((name, "blocked rear stair"))
        if not all(
            any((x + dx, z + dz) in reached for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))) for x, y, z in loot
        ):
            raise ValueError((name, "inaccessible loading shelf"))
    else:
        reached = check_access(s, name, role, c, w, d, loot, control_floor(design), control_depth(design, d))
    posts = []
    if role not in ("START", "EXIT"):
        if design == "tower":
            posts.append((c, 5, d - 4))
        options = [
            (c + 2, 1, d - 4),
            (c - 2, 1, 5),
            (c, 1, d - 6 if role == "HIGH" else d - 3),
            (c + 1, 1, 4),
            (c - 1, 1, d // 2 + 1),
            (c, 1, 3),
            (c, 1, d // 2 - 1),
            (w - 3, 1, d - 4),
        ]
        for x, y, z in options:
            if raised:
                y = 2
            if (
                (x, z) in reached
                and s.blocks.get((x, y, z), ("air",))[0] == "air"
                and all(abs(x - a) + abs(y - b) + abs(z - c) >= 4 for a, b, c in posts)
            ):
                posts.append((x, y, z))
            if len(posts) == 3:
                break
        if len(posts) < 3 or any(
            not clear_at(s, x, y, z) or not clear_at(s, x, y + 1, z) or clear_at(s, x, y - 1, z)
            for x, y, z in posts
        ):
            raise ValueError((name, "invalid enemy posts", posts))
    return s, loot + searchable_barrels(s), posts


def armory_sentry_mounts(template, design):
    anchors = {"polished_andesite", "polished_deepslate", "red_nether_bricks"}
    mounts = []
    for x, y, z, facing in ARMORY_SENTRY_MOUNTS[design]:
        pos = (x, y, z)
        support = template.blocks.get((x, y + 1, z), ("air",))[0]
        if template.blocks.get(pos, ("air",))[0] != "air" or support not in anchors:
            raise ValueError((design, pos, "blocked or unsupported armory sentry mount"))
        mounts.append({"pos": pos, "facing": facing})
    return mounts


CINDER_MODULES = {
    "START": [("Ember Gate", 19, 17, "gate")],
    "EXIT": [("Ash Lift", 15, 17, "lift"), ("Iron Sluice", 17, 21, "sluice")],
    "SERVICE": [("Spore Station", 17, 21, "nursery"), ("Cinder Shrine", 19, 21, "shrine"),
                ("Ash Watch", 17, 19, "watch"), ("Broken Ossuary", 15, 23, "ossuary"),
                ("Ash Kilns", 21, 23, "kilns"), ("Basalt Survey", 17, 19, "survey")],
    "FREIGHT": [("Magma Foundry", 23, 25, "forge"), ("Chain Exchange", 21, 25, "exchange"),
                ("Quartz Works", 23, 23, "quartz"), ("Slag Sluice", 19, 25, "slag"),
                ("Ember Reservoir", 23, 25, "reservoir"), ("Pilgrim Vault", 17, 27, "pilgrim"),
                ("Obsidian Docks", 21, 25, "docks")],
    "BONDED": [("Obsidian Battery", 23, 23, "battery"), ("Blackstone Bastion", 23, 25, "bastion"),
               ("Soul Reliquary", 19, 23, "reliquary"), ("Cracked Belfry", 21, 25, "belfry"),
               ("Iron Redoubt", 23, 25, "redoubt"), ("Ash Tribunal", 21, 25, "tribunal")],
    "HIGH": [("Cinder Citadel", 27, 29, "citadel")],
}


def cinder_sign(s, name, x, y, z):
    s.sign(x, y, z, {"translate": "map.craftov.site." + name.lower().replace(" ", "_"), "fallback": name},
           facing="north")


def cinder_module(role, name, w, d, design):
    height = {"citadel": 24, "belfry": 17}.get(design, 16)
    s = Structure(w, height, d)
    c = w // 2
    if role in ("START", "EXIT"):
        loot = cinder_structures.terminal(s, role, design, w, d)
    elif role == "HIGH":
        loot = cinder_structures.cinder_citadel(s, w, d)
    else:
        builder = {
            "SERVICE": cinder_structures.service,
            "FREIGHT": cinder_structures.freight,
            "BONDED": cinder_structures.bonded,
        }
        loot = builder[role](s, design, w, d)
    # North-facing plaques sit on the gatehouse, jamb or corner pier actually present in each design.
    sign = {
        "gate": (c - 4, 2, 1),
        "lift": (c - 3, 2, 1),
        "sluice": (c - 5, 2, 0),
        "nursery": (c - 3, 2, 1),
        "shrine": (c - 3, 2, 1),
        "watch": (c - 2, 2, 1),
        "ossuary": (3, 2, 2),
        "kilns": (c - 3, 2, 1),
        "survey": (c - 3, 2, 1),
        "forge": (c - 3, 2, 1),
        "quartz": (c - 3, 2, 1),
        "exchange": (2, 2, 3),
        "slag": (2, 2, 2),
        "reservoir": (c - 2, 2, 2),
        "pilgrim": (2, 1, 1),
        "docks": (2, 2, 2),
        "battery": (2, 2, 1),
        "bastion": (c - 3, 2, 1),
        "reliquary": (c - 3, 2, 1),
        "belfry": (2, 2, 2),
        "redoubt": (c - 3, 2, 1),
        "tribunal": (c - 3, 2, 1),
        "citadel": (c - 3, 2, 1),
    }[design]
    cinder_sign(s, name, *sign)
    cinder_structures.add_sentry_anchors(s, design)
    return finish_cinder_module(s, name, role, c, w, d, loot, design)


def finish_cinder_module(s, name, role, c, w, d, loot, design):
    for index, (x, y, z) in enumerate(loot):
        kind = "loot"
        if index == 0 and role in ("SERVICE", "FREIGHT"):
            kind = "tactical"
        elif index == 1 and role in ("SERVICE", "FREIGHT", "BONDED"):
            kind = "food"
        s.block(x, y, z, f"searchable_crates:{kind}_crate")
        s.block(x, y + 1, z, "air")
    add_extra_crates(s, role, design, CINDER_EXTRA_CRATES, 1, loot)
    console_x, floor, console_z = (
        cinder_structures.terminal_controls(design, w, d) if role in ("START", "EXIT") else (c, 0, 6)
    )
    reached = check_access(s, name, role, c, w, d, loot, floor, console_z, walk_floor=floor, console_x=console_x)
    if role == "START" and not all((x, z) in reached for x in (c, c + 1) for z in (6, 7)):
        raise ValueError((name, "deployment slots cannot be reached"))
    posts = []
    if role not in ("START", "EXIT"):
        candidates = [(c, 4), (c + 3, d // 2), (c - 3, d - 5), (c, d - 3), (c - 3, 4), (c + 3, d - 4)]
        fallback = [
            (c, d // 2),
            (c - 1, d // 2),
            (c + 1, d // 2),
            (c, 2),
            (c, d - 6),
            (c, d - 2),
            (c - 2, d // 2 + 3),
            (c + 2, 7),
        ]
        for index, (x, z) in enumerate(candidates + fallback):
            if index >= len(candidates) and len(posts) >= 3:
                break
            if (
                (x, z) in reached
                and not clear_at(s, x, 0, z)
                and all(clear_at(s, x, y, z) for y in (1, 2))
                and all(abs(x - px) + abs(z - pz) >= 4 for px, _, pz in posts)
            ):
                posts.append((x, 1, z))
        if len(posts) < 3:
            raise ValueError((name, "missing enemy posts", posts))
    return s, loot + searchable_barrels(s), posts


def item(kind, name, count=1):
    return {"kind": kind, "id": name, "count": count}


def trade(kind, name, count, buy, sell, unlock=0, gate=None):
    offer = {"stack": item(kind, name, count), "buy": buy, "sell": sell, "unlock": unlock}
    if gate is not None:
        offer["gate"] = gate
    return offer


def gun(name):
    return item("GUN", "tacz:" + name)


def npc_gun(name, weight=1, **options):
    return {"gun": "tacz:" + name, "weight": weight, **options}


def ammo(name, count):
    return item("AMMO", "tacz:" + name, count)


def ordinary(name, count=1):
    return item("ITEM", "minecraft:" + name, count)


def loot_table(entries, rolls, extra_pools):
    items = []
    for name, weight, quantity in entries:
        minimum, maximum = (1, quantity) if isinstance(quantity, int) else quantity
        items.append({
            "type": "minecraft:item", "name": "minecraft:" + name, "weight": weight,
            "functions": [{"function": "minecraft:set_count",
                           "count": {"type": "minecraft:uniform", "min": minimum, "max": maximum}}],
        })
    pools = [{"rolls": rolls, "entries": items}]
    for chance, items in extra_pools:
        pools.append({
            "rolls": 1,
            "conditions": [{"condition": "minecraft:random_chance", "chance": chance}],
            "entries": [{"type": "minecraft:item", "name": "minecraft:" + name} for name in items],
        })
    return {"type": "minecraft:chest", "pools": pools}


def food_crate_table(entries):
    table = loot_table(entries, 1, ())
    table["pools"][0]["entries"].extend({
        "type": "minecraft:item", "name": "minecraft:potion", "weight": 1,
        "functions": [{"function": "minecraft:set_components",
                       "components": {"minecraft:potion_contents": {"potion": potion}}}],
    } for potion in FOOD_CRATE_POTIONS)
    return table


def sentry_loot(gameplay):
    clock = loot_table([("clock", 1, 1)], 1, ())["pools"][0]
    for name, materials in (
        ("salvage", (("iron_ingot", 2), ("redstone", 2), ("copper_ingot", 1))),
        ("blast_salvage", (("iron_ingot", 1), ("redstone", 1))),
    ):
        gameplay[f"data/craftov/loot_table/sentry/{name}.json"] = {
            "type": "minecraft:entity",
            "pools": [loot_table([(material, 1, count)], 1, ())["pools"][0]
                      for material, count in materials] + [clock],
        }
    gameplay["data/craftov/loot_table/sentry/snow_wall.json"] = {
        "type": "minecraft:entity",
        "pools": [loot_table([("iron_nugget", 1, 4), ("redstone", 1, 1)], 1, ())["pools"][0], clock],
    }


def sentry_loadouts(gameplay):
    presets = {
        "bridge_uzi": ("uzi", 70),
        "bridge_vector": ("vector45", 70),
        "building_uzi": ("uzi", 24),
        "building_mp5": ("hk_mp5a5", 24),
        "building_vector": ("vector45", 30),
        "building_g36k": ("g36k", 30),
        "building_m4": ("m4a1", 30),
        "snow_mp5": ("hk_mp5a5", 24),
        "snow_mk18": ("mk18", 30),
        "snow_qbz": ("qbz_191", 30),
        "snow_pkm": ("pkm", 30),
        "snow_wall": ("hk_mp5a5", 25),
        "snow_stair": ("vector45", 32),
        "snow_gate": ("mk18", 24),
        "snow_rpg": ("rpg7", 24),
    }
    for name, (gun_id, distance) in presets.items():
        gameplay[f"data/craftov/sentry_loadouts/{name}.json"] = {
            "types": ["tactical"], "hostile": True, "guns": [{"gun": f"tacz:{gun_id}"}],
            "range": distance, "gun_drop_chance": 0,
        }


def snow_supply_loot(gameplay):
    common = [("paper", 3, (2, 4)), ("leather", 3, (2, 3)), ("glass_bottle", 2, (2, 4)),
              ("coal", 2, (2, 5)), ("iron_nugget", 2, (3, 8))]
    valuables = [(), ((0.35, ("quartz", "amethyst_shard", "gold_ingot")),),
                 ((0.65, ("amethyst_shard", "gold_ingot", "emerald")),)]
    outer_healing = {
        "rolls": 1,
        "conditions": [{"condition": "minecraft:random_chance", "chance": 0.25}],
        "entries": [{"type": "minecraft:item", "name": "minecraft:potion", "functions": [
            {"function": "minecraft:set_components",
             "components": {"minecraft:potion_contents": {"potion": "minecraft:healing"}}},
        ]}],
    }
    for tier, name in enumerate(("outer", "supply", "research")):
        general = loot_table([*common, EXPERIENCE_BOTTLE_LOOT], 2, valuables[tier])
        if tier == 0:
            general["pools"].append(outer_healing)
        materials = [("iron_ingot", 4, (1 + tier, 2 + tier)), ("copper_ingot", 4, (2, 4 + tier)),
                     ("redstone", 3, (2, 4 + tier)), ("gunpowder", 3, (2, 4 + tier))]
        if tier == 2:
            materials.extend([("quartz", 2, (2, 4)), ("amethyst_shard", 2, (1, 2))])
        gameplay[f"data/craftov/loot_table/snow/{name}_general.json"] = general
        gameplay[f"data/craftov/loot_table/snow/{name}_material.json"] = loot_table(materials, 2, ())

    gameplay["data/craftov/loot_table/snow/research_tactical.json"] = loot_table(
        common, 1, ((1.0, ("iron_boots", "iron_helmet")),),
    )
    snow_crate_loot(gameplay, outer_healing)


def snow_crate_loot(gameplay, outer_healing):
    # Room templates use the supply tables above for their searchable barrels.
    # Ground and metro crates have their own loot budgets.
    profiles = (
        ("outer", 3, 4, 2, 0.1283,
         [("paper", 3, (4, 6)), ("leather", 3, (4, 7)), ("coal", 2, (6, 10)),
          ("copper_ingot", 3, (3, 6)), ("iron_ingot", 3, (2, 4))],
         [("iron_ingot", 4, (2, 4)), ("copper_ingot", 4, (3, 5)),
          ("redstone", 3, (4, 6)), ("gunpowder", 3, (6, 10))],
         ((0.3697, ("gold_ingot",)),)),
        ("supply", 4, 4, 2, 0.3031,
         [("copper_ingot", 3, (4, 6)), ("iron_ingot", 4, (3, 5)), ("quartz", 3, (4, 6)),
          ("gold_ingot", 2, (1, 2)), ("amethyst_shard", 2, (2, 3))],
         [("iron_ingot", 4, (5, 7)), ("copper_ingot", 4, (7, 10)), ("redstone", 3, (7, 11)),
          ("gunpowder", 3, (12, 20)), ("quartz", 2, (4, 6))],
         ((0.35, ("quartz", "amethyst_shard", "gold_ingot")), (0.8981, ("gold_ingot",)))),
        ("research", 4, 5, 3, 0.4858,
         [("amethyst_shard", 4, (3, 5)), ("gold_ingot", 4, (2, 3)), ("emerald", 3, (1, 2)),
          ("diamond", 2, 1), ("iron_block", 2, 1)],
         [("iron_block", 4, (1, 2)), ("copper_ingot", 3, (8, 14)), ("redstone", 3, (12, 18)),
          ("gunpowder", 3, (20, 28)), ("quartz", 2, (8, 12)), ("amethyst_shard", 3, (3, 5))],
         ((0.65, ("amethyst_shard", "gold_ingot", "emerald")), (0.3988, ("diamond",)))),
    )
    for name, general_rolls, material_rolls, ammo_rolls, iron_block_chance, goods, materials, valuables in profiles:
        path = f"data/craftov/loot_table/snow/crates/{name}"
        general = loot_table([*goods, EXPERIENCE_BOTTLE_LOOT], general_rolls, valuables)
        if name == "outer":
            general["pools"].append(outer_healing)
        gameplay[f"{path}_general.json"] = general
        gameplay[f"{path}_material.json"] = loot_table(
            materials, material_rolls, ((iron_block_chance, ("iron_block",)),))
        ammo_bonus = ((0.25, ("iron_ingot",)),) if name == "supply" else ()
        gameplay[f"{path}_ammo.json"] = loot_table(materials, ammo_rolls, ammo_bonus)

    directory = "data/craftov/loot_table/snow/crates/"
    gameplay[directory + "outer_tactical.json"] = loot_table(
        [("gold_ingot", 1, 1)], 1, ((0.7297, ("gold_ingot",)),))
    gameplay[directory + "supply_tactical.json"] = loot_table(
        [("emerald", 832, 1), ("gold_ingot", 168, 1)], 1, ())
    gameplay[directory + "research_tactical.json"] = loot_table(
        [("diamond", 1, (2, 2)), ("gold_ingot", 1, (4, 6)), ("emerald", 1, (2, 4)),
         ("amethyst_shard", 2, (7, 11))], 1, ((1.0, ("emerald",)),))

    for kind, chance, reward, extra in (
        ("general", 0.9859, ("diamond", 1, 1), ()),
        ("material", 0.7554, ("iron_block", 1, (1, 2)), ()),
        ("ammo", 0.4249, ("diamond", 1, 1), ()),
        ("tactical", 1.0, ("diamond", 1, 1), ((0.2119, ("gold_ingot",)),)),
    ):
        bonus = loot_table([reward], 1, extra)["pools"]
        if chance < 1:
            bonus[0]["conditions"] = [{"condition": "minecraft:random_chance", "chance": chance}]
        research = gameplay[f"{directory}research_{kind}.json"]
        gameplay[f"{directory}laboratory_{kind}.json"] = {**research, "pools": [*research["pools"], *bonus]}


def barrel_loot(gameplay, district):
    profiles = {
        "yard": [
            ("staging", [("stick", 4, 3), ("string", 4, 2), ("glass_bottle", 3, 2), ("bread", 1, 2)]),
            ("service", [("iron_nugget", 5, 3), ("paper", 4, 3), ("leather", 3, 2), ("coal", 4, 3),
                         ("feather", 3, 2), ("baked_potato", 2, 2)]),
            ("freight", [("copper_ingot", 4, 2), ("redstone", 4, 2), ("gunpowder", 4, 2), ("leather", 3, 2),
                         ("glass", 3, 3), ("iron_nugget", 5, 4)]),
            ("security", [("iron_nugget", 4, 4), ("quartz", 3, 2), ("amethyst_shard", 2, 1),
                          ("gold_nugget", 4, 3), ("redstone", 4, 2), ("gunpowder", 3, 3)]),
        ],
        "cinder": [
            ("staging", [("stick", 4, 3), ("glass_bottle", 4, 2), ("charcoal", 3, 2), ("bread", 1, 2)]),
            ("service", [("gold_nugget", 3, 2), ("quartz", 1, 1), ("charcoal", 4, 3), ("glass_bottle", 4, 3),
                         ("glowstone_dust", 4, 3), ("magma_cream", 3, 2)]),
            ("freight", [("gold_nugget", 4, 3), ("quartz", 2, 2), ("glowstone_dust", 5, 3),
                         ("charcoal", 3, 3), ("magma_cream", 4, 2), ("gunpowder", 3, 2)]),
            ("security", [("gold_nugget", 4, 4), ("quartz", 4, 2), ("glowstone_dust", 4, 3),
                          ("magma_cream", 3, 2), ("blaze_powder", 3, 2), ("amethyst_shard", 2, 1)]),
        ],
    }[district]
    result = {}
    for name, entries in profiles:
        path = f"{district}/{name}_barrel"
        extra = [(0.30, ("glass_bottle", "string", "bread"))] if name != "staging" else []
        gameplay[f"data/craftov/loot_table/{path}.json"] = {
            "type": "minecraft:chest",
            "pools": [{
                "rolls": 1,
                "conditions": [{"condition": "minecraft:random_chance", "chance": 0.50}],
                "entries": [{"type": "minecraft:loot_table", "value": loot_table(entries, 1, extra)}],
            }],
        }
        result[name] = {"table": "craftov:" + path}
    return {
        "START": result["staging"], "EXIT": result["staging"], "SERVICE": result["service"],
        "FREIGHT": result["freight"], "BONDED": result["security"],
    }


ARCHIVE_POINTS = {
    "cottage": ((4, 1, 10), (11, 1, 2)),
    "garage": ((4, 1, 16), (15, 1, 8)),
    "fuel": ((15, 1, 12), (1, 1, 7)),
    "garden": ((3, 1, 4), (15, 1, 4)),
    "shed": ((9, 1, 2), (3, 1, 4)),
    "siding": ((9, 2, 25), (21, 2, 3)),
    "containers": ((1, 1, 3), (19, 1, 3)),
    "hall": ((15, 1, 10), (19, 1, 3)),
    "crane": ((1, 1, 2), (19, 1, 2)),
    "cold": ((5, 1, 19), (3, 1, 4)),
    "barracks": ((3, 1, 4), (13, 1, 2)),
    "scanners": ((1, 1, 2), (1, 1, 23)),
    "tower": ((1, 1, 2), (15, 1, 4)),
    "depot": ((17, 1, 14), (3, 1, 5)),
    "relay": ((3, 1, 2), (11, 1, 2)),
}


def archive_loot(gameplay):
    table = loot_table([
        ("book", 25, 1), ("writable_book", 10, 1), ("ink_sac", 20, 2),
        ("glow_ink_sac", 5, 1), ("leather", 25, 2), ("oak_sign", 15, 2),
    ], 1, [])
    table["pools"].insert(0, loot_table([("paper", 1, (2, 4))], 1, [])["pools"][0])
    for district in ("yard", "cinder", "snow"):
        gameplay[f"data/craftov/loot_table/{district}/archive_crate.json"] = table


def ammo_box_loot(gameplay):
    for kind, chances in (("ammo", (0.03, 0.05, 0.06)), ("tactical", (0.01, 0.02, 0.02))):
        for tier, chance in enumerate(chances):
            gameplay[f"data/craftov/loot_table/ammo_box/{kind}_{tier}.json"] = {
                "type": "minecraft:chest",
                "pools": [{"rolls": 1, "conditions": [{"condition": "minecraft:random_chance", "chance": chance}],
                           "entries": [{"type": "minecraft:item", "name": "tacz:ammo_box"}]}],
            }


def crate_loot(gameplay, pistol_sights):
    armor = {
        "freight": [(0.12, ("leather_helmet", "leather_leggings", "leather_boots"))],
        "security": [(0.15, ("iron_boots", "iron_helmet"))],
        "vault": [(0.20, ("iron_leggings", "iron_boots"))],
    }
    for name, entries, rolls in [
        ("staging", [("iron_nugget", 5, 4), ("copper_ingot", 4, 3), ("redstone", 1, 2)], 1),
        ("service", [("iron_nugget", 6, 5), ("copper_ingot", 6, 3), ("redstone", 3, 3), ("paper", 4, 4),
                     ("leather", 3, 3)], 3),
        ("freight", [("iron_ingot", 5, 3), ("copper_ingot", 4, 4), ("redstone", 3, 5),
                     ("quartz", 3, 4), ("gold_ingot", 2, 1), ("amethyst_shard", 2, 2)], 4),
        ("security", [("gold_ingot", 5, 2), ("amethyst_shard", 5, 3), ("emerald", 3, 1),
                      ("iron_ingot", 2, 4), ("diamond", 1, 1), ("netherite_scrap", 1, 1)], 4),
        ("vault", [("diamond", 5, 1), ("emerald", 5, 1), ("gold_ingot", 3, 2),
                   ("amethyst_shard", 2, 4), ("netherite_scrap", 2, 1), ("heart_of_the_sea", 1, 1)], 4),
    ]:
        gear = armor.get(name, [])
        path = f"data/craftov/loot_table/yard/{name}"
        regional = name in ("service", "freight", "security")
        general = [*entries, EXPERIENCE_BOTTLE_LOOT] if regional else entries
        gameplay[f"{path}.json"] = loot_table(general, rolls, gear)
        if regional:
            gameplay[f"{path}_material.json"] = loot_table(entries, rolls + 1, [])
            gameplay[f"{path}_tactical.json"] = loot_table(entries, rolls - 1, gear)
            gameplay[f"{path}_ammo.json"] = loot_table(entries, 2, [])

    common_material = ("minecraft:glass_bottle", "minecraft:coal", "minecraft:feather", "minecraft:flint",
                       "minecraft:string", "minecraft:stick", "minecraft:gunpowder", "minecraft:sand")
    for name in ("service", "freight", "security"):
        supplies = common_material + {
            "service": ("minecraft:glass", "minecraft:wheat", "minecraft:sugar", "minecraft:glistering_melon_slice"),
            "freight": ("minecraft:glass", "minecraft:leather", "minecraft:gunpowder"),
            "security": ("craftov:refined_alloy", "minecraft:leather", "minecraft:gunpowder"),
        }[name]
        add_manufacturing_loot(gameplay[f"data/craftov/loot_table/yard/{name}_material.json"], 0.75, supplies)

    def profile(table, *pools, bonus=None, chance=100, **variants):
        result = {"table": "craftov:yard/" + table}
        if pools:
            result["pools"] = pools
        if bonus:
            result.update(bonus=bonus, chance=chance)
        if variants:
            result["variants"] = {f"searchable_crates:{kind}_crate": loot for kind, loot in variants.items()}
        return result

    def pool(items, rolls=0, extra_chance=0):
        return {"items": items, "rolls": rolls, "extra_chance": extra_chance}

    pistol = tuple(item("ATTACHMENT", sight) for sight in pistol_sights)
    attachments = {name: item("ATTACHMENT", "tacz:" + name) for name in (
        "sight_t2", "sight_552", "sight_okp7", "grip_magpul_afg_2", "grip_vertical_ranger",
        "light_extended_mag_1", "extended_mag_1", "muzzle_brake_cyclone_d2",
        "muzzle_silencer_socom_rc1", "scope_acog_ta31", "scope_elcan_4x", "stock_moe",
    )}
    early = (*pistol, attachments["light_extended_mag_1"], attachments["sight_t2"])
    freight = (*early, *(attachments[name] for name in (
        "sight_552", "sight_okp7", "grip_magpul_afg_2", "grip_vertical_ranger", "muzzle_brake_cyclone_d2", "stock_moe",
    )))
    bonded = (*freight[len(pistol):], *(attachments[name] for name in (
        "extended_mag_1", "muzzle_silencer_socom_rc1", "scope_acog_ta31", "scope_elcan_4x",
    )))
    armory = tuple(attachments[name] for name in (
        "sight_t2", "grip_magpul_afg_2", "extended_mag_1", "muzzle_silencer_socom_rc1", "scope_acog_ta31", "scope_elcan_4x",
    ))
    healing = item("POTION", HEALING_POTION)
    healing_pair = item("POTION", HEALING_POTION, 2)
    rifle_ammo = (ammo("762x39", 28), ammo("556x45", 30), ammo("9mm", 36))
    pistol_ammo = (ammo("9mm", 24), ammo("9mm", 36))
    return {
        "START": profile("staging", bonus=[ammo("9mm", 12), healing],
                         ammo=profile("staging", pool([ammo("9mm", 12)], rolls=1), pool([healing], extra_chance=40))),
        "SERVICE": profile("service", pool(early, extra_chance=45), chance=65,
                           bonus=[ammo("9mm", 18), healing, ordinary("tnt"), gun("glock_17")],
                           material=profile("service_material"),
                           ammo=profile("service_ammo", pool(pistol_ammo, rolls=1), pool([healing], extra_chance=35)),
                           tactical=profile("service_tactical", pool(early, rolls=1, extra_chance=40),
                                            bonus=[gun("glock_17"), healing], chance=45)),
        "FREIGHT": profile("freight", pool(freight, extra_chance=65), chance=80,
                           bonus=[ammo("9mm", 36), ammo("762x39", 24), healing_pair, ordinary("tnt", 2),
                                  gun("hk_mp5a5"), ordinary("leather_chestplate")],
                           material=profile("freight_material"),
                           ammo=profile("freight_ammo", pool(rifle_ammo, rolls=1, extra_chance=65),
                                        pool([ammo("45acp", 12)], extra_chance=35),
                                        pool([healing], extra_chance=25)),
                           tactical=profile("freight_tactical", pool(freight, rolls=1, extra_chance=80),
                                            bonus=[gun("hk_mp5a5"), ordinary("leather_chestplate"), healing_pair], chance=60)),
        "BONDED": profile("security", pool(bonded, extra_chance=75), chance=65,
                           bonus=[ammo("762x39", 32), ammo("556x45", 36), item("POTION", HEALING_POTION, 3),
                                  ordinary("iron_helmet"), gun("sks_tactical")],
                           material=profile("security_material"),
                           ammo=profile("security_ammo", pool(rifle_ammo, rolls=2, extra_chance=40),
                                        pool([healing_pair], extra_chance=30)),
                           tactical=profile("security_tactical", pool(bonded, rolls=2, extra_chance=65),
                                            bonus=[gun("sks_tactical"), ordinary("iron_helmet"), healing_pair], chance=75)),
        "HIGH": profile("vault", pool(armory, rolls=2, extra_chance=90),
                        bonus=[gun("ak47"), gun("m4a1"), ordinary("iron_chestplate")]),
    }


def encode_json(value):
    return json.dumps(value, ensure_ascii=False, indent=2).encode("utf-8") + b"\n"


def add_manufacturing_loot(table, chance, items):
    table["pools"].append({
        "rolls": 1,
        "conditions": [{"condition": "minecraft:random_chance", "chance": chance}],
        "entries": [
            {"type": "minecraft:item", "name": name, "functions": [{"function": "minecraft:set_count",
                "count": {"type": "minecraft:uniform", "min": 1, "max": 3}}]} for name in items
        ],
    })


def pack(name, description, files, destination):
    files["pack.mcmeta"] = {"pack": {"pack_format": PACK_FORMAT, "description": description}}
    files["LICENSE"] = (Path(__file__).resolve().parents[1] / "LICENSE").read_bytes()
    with zipfile.ZipFile(destination / name, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as output:
        for path, value in sorted(files.items()):
            info = zipfile.ZipInfo(path)
            info.compress_type = zipfile.ZIP_DEFLATED
            output.writestr(info, value if isinstance(value, bytes) else encode_json(value))


def write_world_preset(path, yard, cinder, snow):
    dimensions = {"minecraft:overworld": {
        "type": "minecraft:overworld",
        "generator": {"type": "minecraft:flat", "settings": {"biome": "minecraft:the_void",
            "layers": [], "features": False, "lakes": False, "structure_overrides": []}},
    }}
    for name, settings, biome in [
        ("the_nether", "nether", {"type": "minecraft:multi_noise", "preset": "minecraft:nether"}),
        ("the_end", "end", {"type": "minecraft:the_end"}),
    ]:
        dimensions["minecraft:" + name] = {
            "type": "minecraft:" + name,
            "generator": {"type": "minecraft:noise", "settings": "minecraft:" + settings, "biome_source": biome},
        }
    dimensions["craftov:yard"] = yard
    dimensions["craftov:cinder"] = cinder
    dimensions["craftov:snow"] = snow
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(encode_json({"dimensions": dimensions}))


def cinder_biomes(world):
    for name, fog_color, particle, probability in (
        ("nether_wastes", 0x563532, None, 0),
        ("crimson_forest", 0x562525, "crimson_spore", 0.025),
        ("warped_forest", 0x294344, "warped_spore", 0.01428),
        ("basalt_deltas", 0x686570, "white_ash", 0.118093334),
        ("soul_sand_valley", 0x33424A, "ash", 0.00625),
    ):
        effects = {
            "sky_color": 0x9F7667, "fog_color": fog_color,
            "water_color": 4159204, "water_fog_color": 329011,
            "ambient_sound": f"minecraft:ambient.{name}.loop",
            "additions_sound": {"sound": f"minecraft:ambient.{name}.additions", "tick_chance": 0.0111},
            "mood_sound": {"sound": f"minecraft:ambient.{name}.mood", "tick_delay": 6000,
                           "block_search_extent": 8, "offset": 2.0},
            "music": {"sound": f"minecraft:music.nether.{name}", "min_delay": 12000,
                      "max_delay": 24000, "replace_current_music": False},
        }
        if particle is not None:
            effects["particle"] = {"options": {"type": f"minecraft:{particle}"}, "probability": probability}
        world[f"data/craftov/worldgen/biome/cinder/{name}.json"] = {
            "has_precipitation": False, "temperature": 2.0, "downfall": 0.4, "effects": effects,
            "spawners": {}, "spawn_costs": {}, "carvers": {}, "features": [],
        }


def build(destination, world_preset=None):
    world = {}
    gameplay = {
        "data/minecraft/recipe/jukebox.json": {"neoforge:conditions": [{"type": "neoforge:false"}]},
    }
    sentry_loot(gameplay)
    gameplay["data/craftov/sentry_loadouts/elite.json"] = {
        "types": ["tactical"], "hostile": True, "guns": [{"gun": "tacz:m4a1"}],
        "range": 24, "ammo": {"min": 48, "max": 48}, "gun_drop_chance": 0,
    }
    sentry_loadouts(gameplay)
    cover_templates = Path(__file__).with_name("cover_templates")
    for template in cover_templates.glob("*/*/*.nbt"):
        path = template.relative_to(cover_templates).as_posix()
        world[f"data/craftov/structure/cover/{path}"] = template.read_bytes()
    manufacturing = json.loads(Path(__file__).with_name("manufacturing.json").read_text(encoding="utf-8"))
    gameplay["data/craftov/craftov/manufacturing.json"] = manufacturing
    snow = build_snow(world, Structure, encode_json)
    base, _ = lobby()
    old_cookyard, cookyard = lobby_cookyard(base)
    repairs = lobby_repairs(base)
    world["data/craftov/structure/base.nbt"] = base.encode()
    world["data/craftov/structure/base_cookyard_before.nbt"] = old_cookyard.encode()
    world["data/craftov/structure/base_cookyard.nbt"] = cookyard.encode()
    world["data/craftov/structure/base_repairs.nbt"] = repairs.encode()
    rooms = {}
    for name, room, _ in base_layout.ROOMS:
        piece = Structure(*room.SIZE)
        room.build(piece)
        rooms[name] = piece
        world[f"data/craftov/structure/base/rooms/{name}.nbt"] = piece.encode()
    world["data/craftov/structure/base/redesigned.nbt"] = base_layout.build(Structure, rooms).encode()
    for name, (size, builder) in development_structures.PARCELS.items():
        parcel = Structure(*size)
        builder(parcel)
        searchable_barrels(parcel)
        world[f"data/craftov/structure/development/{name}.nbt"] = parcel.encode()
    yard = {
        "type": "minecraft:overworld",
        "generator": {"type": "minecraft:flat", "settings": {"biome": "minecraft:the_void",
            "layers": [{"height": 1, "block": "minecraft:air"}],
            "features": False, "lakes": False, "structure_overrides": []}},
    }
    world["data/craftov/dimension/yard.json"] = yard
    cinder = {
        "type": "craftov:cinder",
        "generator": {"type": "minecraft:flat", "settings": {"biome": "craftov:cinder/nether_wastes",
            "layers": [{"height": 1, "block": "minecraft:air"}],
            "features": False, "lakes": False, "structure_overrides": []}},
    }
    world["data/craftov/dimension/cinder.json"] = cinder
    world["data/craftov/dimension_type/cinder.json"] = {
        "effects": "minecraft:overworld", "infiniburn": "#minecraft:infiniburn_nether",
        "ultrawarm": True, "natural": False, "coordinate_scale": 1.0,
        "bed_works": False, "respawn_anchor_works": False, "has_raids": False,
        "has_skylight": True, "has_ceiling": False, "piglin_safe": True, "ambient_light": 0.36,
        "min_y": 0, "height": 192, "logical_height": 192, "monster_spawn_light_level": 0,
        "monster_spawn_block_light_limit": 0,
    }
    cinder_biomes(world)
    modules = []
    archives = {}
    for role, names in MODULES.items():
        for name, width, depth, design in names:
            key = name.lower().replace(" ", "_")
            template, loot, posts = module(role, name, width, depth, design)
            world[f"data/craftov/structure/settlement/{key}.nbt"] = template.encode()
            modules.append({"id": f"craftov:settlement/{key}", "role": role, "size": template.size,
                            "loot": loot, "posts": posts})
            if role in ("SERVICE", "FREIGHT", "BONDED"):
                points = ARCHIVE_POINTS[design]
                for x, y, z in points:
                    if (x, y, z) in loot or (x, y, z) in posts or clear_at(template, x, y - 1, z) or not all(
                            clear_at(template, x, h, z) for h in (y, y + 1)):
                        raise ValueError((name, "obstructed archives position", (x, y, z)))
                archives[f"craftov:settlement/{key}"] = points
            if role == "EXIT":
                modules[-1]["control_floor"] = control_floor(design)
                modules[-1]["control_depth"] = control_depth(design, depth)
            if role == "HIGH":
                modules[-1]["sentry_mounts"] = armory_sentry_mounts(template, design)
    world["data/craftov/craftov/settlement_layout.json"] = {
        "base": {"structure": "craftov:base/redesigned", "origin": [-16, 180, -12],
                 "spawn": base_layout.SPAWN, "trader": base_layout.TRADER, "stations": base_layout.STATIONS},
        "modules": modules,
    }

    world["data/craftov/craftov/yard_archives.json"] = archives
    archive_loot(gameplay)
    ammo_box_loot(gameplay)
    protected_blocks = ["bedrock", "light", "chest", "trapped_chest", "ender_chest", "barrel",
                        "hopper", "dispenser", "dropper", "furnace", "blast_furnace", "smoker", "brewing_stand"]
    gameplay["data/craftov/tags/block/unbreachable.json"] = {
        "values": ["minecraft:" + block for block in protected_blocks] + ["#minecraft:shulker_boxes", "tacz:statue"]
    }
    breach_objective_blocks = ["oak_planks", "spruce_planks", "birch_planks", "glass", "bricks",
                               "yellow_concrete", "blue_concrete", "green_concrete", "gray_concrete",
                               "orange_concrete", "brown_concrete", "red_concrete", "white_concrete", "stripped_spruce_wood",
                               "cyan_concrete", "light_blue_concrete", "black_concrete", "bookshelf",
                               "crimson_planks", "warped_planks"]
    gameplay["data/craftov/tags/block/breachable.json"] = {
        "values": ["minecraft:" + block for block in breach_objective_blocks]
    }
    gameplay["data/craftov/tags/block/allotment_crops.json"] = {
        "values": ["minecraft:wheat", "minecraft:carrots", "minecraft:potatoes", "minecraft:beetroots"]
    }
    pistol_sights = ("tacz:sight_rmr_dot", "tacz:sight_sro_dot")

    def npc_attachments(chance, *names, rare=()):
        items = [item("ATTACHMENT", "tacz:" + name) for name in names]
        if rare:
            for entry in items:
                entry["weight"] = 3
            items.extend(item("ATTACHMENT", "tacz:" + name) for name in rare)
        return {"chance": chance, "items": items}

    def cinder_guard(name, weight, sights, equipment, rare, **options):
        return npc_gun(name, weight, attachment_pool=npc_attachments(40, *sights),
                       secondary_attachment_pool=npc_attachments(25, *equipment, rare=rare), **options)

    def cinder_marksman(name, weight, sight, *equipment, style="SEMI_RIFLE"):
        options = {"attachment_pool": npc_attachments(35, sight)}
        if equipment:
            options["secondary_attachment_pool"] = npc_attachments(20, *equipment, rare=("muzzle_silencer_socom_rc1",))
        return npc_gun(name, weight, style=style, **options)

    ta31, hamr, elcan = "scope_acog_ta31", "scope_hamr", "scope_elcan_4x"
    ctr, cyclone, socom = "stock_heavy_ctr", "muzzle_brake_cyclone_d2", "muzzle_silencer_socom_rc1"

    fire_resistance = item("POTION", "minecraft:fire_resistance")
    cinder_modules = []
    cinder_archives = {}
    for role, entries in CINDER_MODULES.items():
        for name, width, depth, design in entries:
            key = name.lower().replace(" ", "_")
            template, loot, posts = cinder_module(role, name, width, depth, design)
            if role not in ("START", "EXIT"):
                pos = CINDER_ARCHIVE_POINTS[design]
                x, y, z = pos
                roof = any(template.blocks.get((x, h, z), ("air",))[0].endswith(
                    ("_bricks", "_planks", "_slab", "_stairs")) for h in range(y + 2, y + 11))
                if (not roof or pos in loot or pos in posts or clear_at(template, x, y - 1, z)
                        or not all(clear_at(template, x, h, z) for h in (y, y + 1))):
                    raise ValueError((name, "invalid indoor archive position", pos))
                # Verify routes with the archive in place, then restore the template for the raid roll.
                previous = template.blocks.get(pos)
                template.block(*pos, "searchable_crates:archive_crate")
                crates = [point for point in loot if template.blocks[point][0] != "searchable_crates:loot_barrel"]
                reached = check_access(template, name, role, width // 2, width, depth, [*crates, pos])
                if any((px, pz) not in reached for px, _, pz in posts):
                    raise ValueError((name, "archive blocks enemy post", pos))
                if previous is None:
                    del template.blocks[pos]
                else:
                    template.blocks[pos] = previous
                cinder_archives[f"craftov:cinder/{key}"] = [pos]
            world[f"data/craftov/structure/cinder/{key}.nbt"] = template.encode()
            entry = {"id": f"craftov:cinder/{key}", "role": role, "size": template.size,
                     "loot": loot, "posts": posts}
            if role in ("FREIGHT", "BONDED", "HIGH"):
                entry["sentry_mounts"] = cinder_structures.sentry_mounts(template, design)
            if role == "START":
                entry["deployment_floor"] = 1
            if role == "EXIT":
                entry["control_x"], entry["control_floor"], entry["control_depth"] = cinder_structures.terminal_controls(
                    design, width, depth)
            cinder_modules.append(entry)
    world["data/craftov/craftov/cinder_archives.json"] = cinder_archives
    cinder_loot = {}
    for role, rolls, chance, bonus, entries in [
        ("START", 1, 100, [fire_resistance], [("quartz", 3, 2), ("gold_nugget", 2, 3)]),
        ("SERVICE", 3, 75, [fire_resistance, ammo("9mm", 24), item("POTION", HEALING_POTION)],
         [("quartz", 5, 4), ("gold_nugget", 4, 7), ("gold_ingot", 1, 2), ("glowstone_dust", 2, 4)]),
        ("FREIGHT", 4, 80, [fire_resistance, ammo("762x39", 24), ammo("556x45", 24), gun("hk_mp5a5")],
         [("quartz", 5, 5), ("gold_ingot", 4, 2), ("gold_nugget", 3, 6), ("magma_cream", 2, 4)]),
        ("BONDED", 4, 85, [ammo("762x39", 32), item("POTION", HEALING_POTION, 2), gun("sks_tactical")],
         [("gold_ingot", 5, 2), ("quartz", 3, 6), ("diamond", 2, 1), ("netherite_scrap", 2, 1)]),
        ("HIGH", 5, 100, [gun("ak47"), gun("m4a1"), ordinary("iron_chestplate")],
         [("gold_ingot", 5, 3), ("netherite_scrap", 3, 1), ("diamond", 3, 1), ("quartz", 3, 6)]),
    ]:
        key = role.lower()
        path = f"data/craftov/loot_table/cinder/{key}"
        rare = [(0.12, ("netherite_scrap",))] if role == "FREIGHT" else ()
        general = [*entries, EXPERIENCE_BOTTLE_LOOT] if role in ("SERVICE", "FREIGHT", "BONDED") else entries
        gameplay[f"{path}.json"] = loot_table(general, rolls, rare)
        if role in ("SERVICE", "FREIGHT", "BONDED", "HIGH"):
            supplies = ("minecraft:magma_cream", "minecraft:glowstone_dust", "minecraft:glass_bottle")
            if role != "SERVICE":
                supplies += ("craftov:heat_catalyst", "craftov:refined_alloy")
            add_manufacturing_loot(gameplay[f"{path}.json"], 0.65, supplies)
        cinder_loot[role] = {"table": f"craftov:cinder/{key}", "chance": chance, "bonus": bonus}
        if role in ("SERVICE", "FREIGHT", "BONDED"):
            variants = {}
            for kind, draws in (("material", rolls + 1), ("ammo", 2), ("tactical", rolls - 1)):
                gameplay[f"{path}_{kind}.json"] = loot_table(entries, draws, () if kind == "ammo" else rare)
                variants[f"searchable_crates:{kind}_crate"] = {"table": f"craftov:cinder/{key}_{kind}"}
            add_manufacturing_loot(gameplay[f"{path}_material.json"], 1.0, supplies)
            ammo_choices = {
                "SERVICE": [ammo("9mm", 24), ammo("9mm", 36), ammo("45acp", 20), ammo("50ae", 15)],
                "FREIGHT": [ammo("9mm", 36), ammo("762x39", 28), ammo("556x45", 30)],
                "BONDED": [ammo("762x39", 36), ammo("556x45", 42), ammo("30_06", 12)],
            }[role]
            variants["searchable_crates:ammo_crate"]["pools"] = [
                {"items": ammo_choices, "rolls": 1, "extra_chance": {"SERVICE": 0, "FREIGHT": 60, "BONDED": 85}[role]},
                {"items": [fire_resistance, item("POTION", HEALING_POTION)], "rolls": 0, "extra_chance": 35},
            ]
            attachments = {
                "SERVICE": [*pistol_sights, "tacz:light_extended_mag_1", "tacz:muzzle_silencer_ptilopsis"],
                "FREIGHT": ["tacz:sight_552", "tacz:grip_magpul_afg_2", "tacz:stock_moe",
                            "tacz:scope_acog_ta31", "tacz:grip_cobra", "tacz:laser_compact",
                            "tacz:shotgun_extended_mag_1", "tacz:muzzle_choke_sg",
                            "tacz:grip_rk0", "tacz:muzzle_brake_mastiff_sg"],
                "BONDED": ["tacz:scope_acog_ta31", "tacz:muzzle_silencer_socom_rc1", "tacz:extended_mag_1",
                           "tacz:scope_hamr", "tacz:stock_heavy_ctr", "tacz:extended_mag_2",
                           "tacz:light_extended_mag_2"],
            }[role]
            variants["searchable_crates:tactical_crate"].update(chance=chance, bonus=bonus, pools=[
                {"items": [item("ATTACHMENT", attachment) for attachment in attachments], "rolls": 1,
                 "extra_chance": 50 if role == "BONDED" else 0},
            ])
            cinder_loot[role]["variants"] = variants
    precision_ammo = [ammo("792x57", 6), ammo("762x54", 8), ammo("338", 5), ammo("308", 10)]
    cinder_loot["BONDED"]["pools"] = [
        {"items": [ammo("58x42", 12), ammo("545x39", 12), *precision_ammo], "rolls": 0, "extra_chance": 30},
    ]
    cinder_loot["HIGH"]["pools"] = [
        {"items": precision_ammo, "rolls": 0, "extra_chance": 75},
        {"items": [item("ATTACHMENT", attachment) for attachment in (
            "tacz:scope_acog_ta31", "tacz:muzzle_silencer_socom_rc1", "tacz:extended_mag_1",
            "tacz:scope_hamr", "tacz:stock_heavy_ctr", "tacz:extended_mag_2", "tacz:light_extended_mag_2",
        )], "rolls": 0, "extra_chance": 50},
    ]
    yard_loot = crate_loot(gameplay, pistol_sights)
    food_entries = [
        ("baked_potato", 12, 3), ("apple", 10, 3), ("cooked_chicken", 10, 3), ("sweet_berries", 8, 3),
        ("cooked_cod", 8, 3), ("cooked_beef", 6, 3), ("pumpkin_pie", 6, 3), ("golden_carrot", 3, 1),
    ]
    gameplay["data/craftov/loot_table/food_crate.json"] = food_crate_table(food_entries)
    gameplay["data/craftov/loot_table/late_food_crate.json"] = food_crate_table(
        [*food_entries, ("chorus_fruit", 3, 1), ("honey_bottle", 6, (2, 2))])
    snow_supply_loot(gameplay)
    for district, loot in (("yard", yard_loot), ("cinder", cinder_loot)):
        barrels = barrel_loot(gameplay, district)
        food_table = "craftov:food_crate" if district == "yard" else "craftov:late_food_crate"
        loot["EXIT"] = barrels["EXIT"]
        for role in ("START", "SERVICE", "FREIGHT", "BONDED"):
            variants = loot[role].setdefault("variants", {})
            variants["searchable_crates:loot_barrel"] = barrels[role]
            if role != "START":
                variants["searchable_crates:food_crate"] = {"table": food_table}
    world["data/craftov/craftov/cinder_layout.json"] = {"modules": cinder_modules, "loot": cinder_loot}

    npc_value_loot = json.loads(Path(__file__).with_name("npc_value_loot.json").read_text(encoding="utf-8"))
    gameplay["data/craftov/craftov/npc_value_loot.json"] = npc_value_loot
    gameplay["data/craftov/craftov/district_rules.json"] = {
        "starter": [gun("glock_17"), ammo("9mm", 24), ordinary("bread", 4)],
        "repeat_starter": [ammo("9mm", 12), item("POTION", HEALING_POTION), ordinary("bread")],
        "npc_value_loot": npc_value_loot,
        "cargo": "minecraft:echo_shard",
        "currency_scale": 100,
        "funds": 14000,
        "bullet_resistance": {"YARD": 0.60, "CINDER": 0.50, "SNOW": 0.40},
        "raid_exhaustion_per_minute": 4.0,
        "stack_limits": {
            "minecraft:echo_shard": 16, "minecraft:heart_of_the_sea": 4,
            "minecraft:diamond": 16, "minecraft:netherite_scrap": 4,
            "minecraft:emerald": 16, "minecraft:gold_ingot": 16,
        },
        "vendors": {
            "armorer": [
                trade("GUN", "tacz:glock_17", 1, 4200, 1200),
                trade("GUN", "tacz:hk_mp5a5", 1, 18000, 5000, gate="MP5A5"),
                trade("GUN", "tacz:ak47", 1, 41000, 11000, gate="AK47"),
                trade("GUN", "tacz:sks_tactical", 1, 30000, 8000, gate="SKS"),
                trade("GUN", "tacz:m4a1", 1, 54000, 14500, gate="M4A1"),
                *[trade("ATTACHMENT", sight, 1, 2500, 650) for sight in pistol_sights],
                trade("ITEM", "minecraft:leather_helmet", 1, 2100, 650),
                trade("ITEM", "minecraft:leather_chestplate", 1, 3700, 1150),
                trade("ITEM", "minecraft:leather_leggings", 1, 3100, 950),
                trade("ITEM", "minecraft:leather_boots", 1, 1850, 575),
                trade("ITEM", "minecraft:leather", 1, 780, 260, gate="LEATHER"),
                trade("ITEM", "minecraft:iron_helmet", 1, 12000, 3100, gate="IRON_HELMET"),
                trade("ITEM", "minecraft:iron_chestplate", 1, 20500, 5300, gate="IRON_CHESTPLATE"),
                trade("ITEM", "minecraft:iron_leggings", 1, 17500, 4600, gate="IRON_LEGGINGS"),
                trade("ITEM", "minecraft:iron_boots", 1, 11000, 2900, gate="IRON_BOOTS"),
                trade("GUN", "tacz:cz75", 1, 3600, 1050),
                trade("GUN", "tacz:uzi", 1, 15000, 4200, gate="UZI"),
                trade("GUN", "tacz:m870", 1, 21000, 5600, gate="M870"),
                trade("GUN", "tacz:type_81", 1, 34000, 9100, gate="TYPE81"),
                trade("GUN", "tacz:m700", 1, 39000, 10400, gate="M700"),
                trade("GUN", "tacz:m9a4", 1, 3000, 1050),
                trade("GUN", "tacz:m1897", 1, 12800, 4300, gate="M1897"),
                trade("GUN", "tacz:g36k", 1, 25000, 8400, gate="G36K"),
                trade("GUN", "tacz:deagle", 1, 10000, 2800, gate="DESERT_EAGLE_REPLICATION"),
                trade("ITEM", "minecraft:crossbow", 1, 3800, 1100),
                trade("ATTACHMENT", "tacz:scope_acog_ta31", 1, 9900, 0, gate="KILN_SUPPLIES"),
                trade("ATTACHMENT", "tacz:shotgun_extended_mag_1", 1, 3600, 0, gate="SENTRY_SALVAGE"),
                trade("ATTACHMENT", "tacz:light_extended_mag_2", 1, 5400, 0, gate="SENTRY_SALVAGE"),
                trade("ATTACHMENT", "tacz:muzzle_silencer_knight_qd", 1, 10800, 0, gate="SENTRY_BYPASS"),
            ],
            "quartermaster": [
                trade("AMMO", "tacz:9mm", 24, 1800, 35),
                trade("AMMO", "tacz:762x39", 16, 4000, 110, 2),
                trade("AMMO", "tacz:556x45", 18, 5400, 120, gate="AMMO_556"),
                trade("POTION", HEALING_POTION, 2, 1500, 325),
                trade("POTION", "minecraft:regeneration", 1, 1500, 330, gate="FISHING_REGEN"),
                trade("ITEM", "minecraft:tnt", 1, 3400, 800),
                trade("ITEM", "craftov:27_slot_storage_disk", 1, 14000, 0),
                trade("AMMO", "tacz:12g", 10, 2500, 100, 1),
                trade("AMMO", "tacz:30_06", 10, 6000, 180, gate="AMMO_30_06"),
                trade("AMMO", "tacz:45acp", 16, 2200, 45, gate="AMMO_45"),
                trade("AMMO", "tacz:50ae", 12, 2400, 80, gate="AMMO_REPLICATION"),
                trade("ITEM", "minecraft:arrow", 16, 950, 20),
                trade("ITEM", "minecraft:bread", 1, 900, 475),
                trade("POTION", "craftov_weight:load_boost", 1, 1800, 425, gate="DRAW_ORNAMENT"),
                trade("ITEM", "minecraft:experience_bottle", 1, 6000, 900, gate="DRAW_ORNAMENT"),
                trade("POTION", "craftov_weight:long_load_boost", 1, 3500, 850, gate="LONG_LOAD"),
                trade("POTION", "craftov_weight:strong_load_boost", 1, 5800, 1500, gate="STRONG_LOAD"),
                trade("ITEM", "minecraft:carrot", 1, 450, 250),
                trade("POTION", "minecraft:fire_resistance", 1, 1100, 400, gate="CINDER_UNLOCKED"),
                trade("AMMO", "tacz:308", 18, 6300, 170, gate="SNOW_EXTRACTED"),
                trade("AMMO", "tacz:762x54", 12, 4800, 160, gate="SNOW_EXTRACTED"),
                trade("AMMO", "tacz:338", 6, 4800, 260, gate="SNOW_EXTRACTED"),
                trade("AMMO", "tacz:58x42", 24, 5400, 125, gate="SNOW_SUPPLY"),
                trade("GUN", "tacz:spr15hb", 1, 34000, 10500, gate="SNOW_SUPPLY"),
                trade("ITEM", "craftov:ballistic_liner", 1, 8100, 2000, gate="SNOW_SUPPLY"),
            ],
        },
        "sell": {
            "minecraft:iron_nugget": 100, "minecraft:copper_ingot": 500, "minecraft:iron_ingot": 900,
            "minecraft:iron_block": 8100, "minecraft:gold_block": 24300,
            "minecraft:heavy_weighted_pressure_plate": 900, "minecraft:minecart": 4500,
            "minecraft:activator_rail": 320,
            "minecraft:redstone": 300, "minecraft:quartz": 650, "minecraft:gold_nugget": 300,
            "minecraft:leather": 260, "minecraft:gold_ingot": 2700, "minecraft:amethyst_shard": 1600,
            "minecraft:blaze_powder": 50, "minecraft:blaze_rod": 650, "craftov:fireball": 80,
            "minecraft:gunpowder": 100, "minecraft:wheat": 300,
            "minecraft:potato": 80, "minecraft:beetroot": 90,
            "craftov:refined_alloy": 500, "craftov:heat_catalyst": 650,
            "craftov:heat_load_plate": 1800,
            "minecraft:emerald": 4700, "minecraft:emerald_block": 42300,
            "minecraft:diamond": 8100, "minecraft:diamond_block": 72900, "minecraft:echo_shard": 1800,
            "minecraft:clock": 1800,
            "craftov:heavy_core": 243000, "minecraft:jukebox": 243000,
            "minecraft:music_disc_13": 10800, "minecraft:music_disc_cat": 8100,
            "minecraft:music_disc_blocks": 12000, "minecraft:music_disc_chirp": 12000,
            "minecraft:music_disc_far": 13500, "minecraft:music_disc_mall": 13500,
            "minecraft:music_disc_mellohi": 16200, "minecraft:music_disc_stal": 10800,
            "minecraft:music_disc_strad": 16200, "minecraft:music_disc_ward": 16200,
            "minecraft:music_disc_11": 16200, "minecraft:music_disc_wait": 18000,
            "minecraft:music_disc_otherside": 19800, "minecraft:music_disc_pigstep": 24300,
            "minecraft:music_disc_precipice": 20000, "minecraft:music_disc_creator": 32400,
            "minecraft:netherite_scrap": 14000, "minecraft:heart_of_the_sea": 24300,
            "minecraft:paper": 280, "minecraft:coal": 180, "minecraft:charcoal": 180,
            "minecraft:glass_bottle": 80, "minecraft:glass": 120, "minecraft:feather": 110,
            "minecraft:flint": 100, "minecraft:sand": 100, "minecraft:string": 150,
            "minecraft:stick": 45, "minecraft:sugar": 130, "minecraft:glistering_melon_slice": 480,
            "minecraft:glowstone_dust": 360, "minecraft:magma_cream": 650, "craftov:recipe_book": 900,
            "minecraft:sweet_berries": 100, "minecraft:apple": 275, "minecraft:baked_potato": 475,
            "minecraft:cooked_cod": 475, "minecraft:pumpkin_pie": 550, "minecraft:cooked_chicken": 575,
            "minecraft:cooked_beef": 900, "minecraft:golden_carrot": 2650,
            "minecraft:chorus_fruit": 600, "minecraft:honey_bottle": 600,
            "minecraft:beef": 250, "minecraft:chicken": 90,
            "minecraft:porkchop": 100, "minecraft:cooked_porkchop": 300,
            "minecraft:mutton": 110, "minecraft:cooked_mutton": 285,
            "minecraft:rabbit": 100, "minecraft:cooked_rabbit": 265,
            "minecraft:salmon": 110, "minecraft:cooked_salmon": 300, "minecraft:cod": 145,
            "minecraft:white_wool": 125, "minecraft:rabbit_hide": 90, "minecraft:rabbit_foot": 350,
            "minecraft:ink_sac": 90, "minecraft:glow_ink_sac": 450, "minecraft:oak_sign": 120,
            "minecraft:book": 800, "minecraft:writable_book": 300, "minecraft:chest": 3000, "minecraft:egg": 45,
            "tacz:ammo_box": 1000,
        },
        "ammo_sell": {"tacz:792x57": 145, "tacz:58x42": 125, "tacz:545x39": 80, "tacz:50ae": 80,
                      "tacz:rpg_rocket": 600},
        "potion_sell": {"minecraft:healing": 250, "minecraft:long_fire_resistance": 600,
                        "minecraft:swiftness": 250, "minecraft:long_swiftness": 600, "minecraft:regeneration": 330,
                        "minecraft:long_regeneration": 450, "minecraft:strong_regeneration": 550,
                        "minecraft:night_vision": 750, "minecraft:long_night_vision": 850},
        "arrow_sell": {"minecraft:poison": 35, "minecraft:harming": 45, "minecraft:long_poison": 55,
                       "minecraft:strong_poison": 70, "minecraft:strong_harming": 90, "craftov:levitation_arrow": 110},
        "attachment_sell": {
            "tacz:sight_t2": 950, "tacz:sight_552": 950, "tacz:sight_okp7": 800,
            "tacz:grip_magpul_afg_2": 850, "tacz:grip_vertical_ranger": 850, "tacz:stock_moe": 1100,
            "tacz:light_extended_mag_1": 850, "tacz:extended_mag_1": 1750,
            "tacz:muzzle_brake_cyclone_d2": 1200, "tacz:muzzle_silencer_socom_rc1": 3500,
            "tacz:scope_acog_ta31": 2800, "tacz:scope_elcan_4x": 3200,
            "tacz:scope_hamr": 3000, "tacz:grip_cobra": 900, "tacz:laser_compact": 1100,
            "tacz:stock_heavy_ctr": 1700, "tacz:extended_mag_2": 3000, "tacz:light_extended_mag_2": 1600,
            "tacz:shotgun_extended_mag_1": 900, "tacz:muzzle_choke_sg": 1100,
            "tacz:ammo_mod_i": 2400,
            "tacz:scope_lpvo_1_6": 3400, "tacz:muzzle_silencer_knight_qd": 3200,
            "tacz:muzzle_silencer_ptilopsis": 1600, "tacz:grip_rk0": 850, "tacz:muzzle_brake_mastiff_sg": 1100,
            "tacz:scope_mk4ert": 3500, "tacz:stock_psg": 2300, "tacz:muzzle_silencer_sg": 2400,
        },
        "gun_sell": {"tacz:" + name: price for name, price in {
            "m9a4": 1050, "p320": 1350, "m1911": 1250, "deagle": 2800, "timeless50": 3000,
            "db_short": 2150, "m1897": 4300, "m1014": 5200, "spas_12": 5600,
            "ump45": 4600, "b93r": 1700, "tec_9": 2750,
            "m16a1": 7000, "m16a4": 8100, "g36k": 8400, "hk416d": 9200,
            "aug": 8700, "qbz_95": 8100, "ak12": 8500,
            "kar98": 6300, "svd": 8500, "ai_awp": 10400, "mk14": 9100, "scar_mk20": 9800,
            "rpk": 8800, "m249": 10100, "fn_evolys": 10900,
            "mk18": 12000, "hk_mk23": 2600, "fn_fal": 13000, "aa12": 11000, "mrad": 17000,
            "pkm": 24300, "rpg7": 18000, "qbz_191": 11500, "spr15hb": 10500, "hk_g3": 14300, "hcar": 19500,
        }.items()},
        "loot": yard_loot,
        "enemies": [
            {"type": "LOOKOUT", "name": "Yard Lookout", "health": 16, "armor": 0,
             "weapons": [
                 {"gun": "tacz:glock_17", "weight": 35,
                  "attachment_pool": {"chance": 20, "items": [item("ATTACHMENT", sight) for sight in pistol_sights]}},
                 npc_gun("cz75", 25), npc_gun("m9a4", 25),
                 {"item": "minecraft:crossbow", "weight": 15},
             ]},
            {"type": "PATROL", "name": "Freight Patrol", "health": 22, "armor": 1,
             "weapons": [
                 npc_gun("hk_mp5a5", 30, style="SMG"), npc_gun("uzi", 20, style="SMG"),
                 npc_gun("ump45", 20, style="SMG"), npc_gun("m870", 20, style="SHOTGUN"),
                 {"item": "minecraft:crossbow", "weight": 10},
             ]},
            {"type": "WARDEN", "name": "Bonded Warden", "health": 26, "armor": 2,
             "weapons": [
                 npc_gun("ak47", 30), npc_gun("type_81", 25), npc_gun("m4a1", 15),
                 npc_gun("m16a1", 15), npc_gun("m16a4", 15, style="BURST_RIFLE", fire_mode="BURST"),
             ]},
            {"type": "MARKSMAN", "name": "Customs Marksman", "health": 22, "armor": 1,
             "weapons": [
                 npc_gun("sks_tactical", 65, style="SEMI_RIFLE"), npc_gun("m700", 35, style="BOLT_ACTION"),
             ]},
        ],
        "loadouts": {
            "INDOOR_SCAVENGER": {"type": "LOOKOUT", "name": "Indoor Lookout", "health": 16, "armor": 0,
                                 "weapons": [npc_gun("glock_17", 30), npc_gun("m9a4", 20),
                                             npc_gun("db_short", 20, style="SHOTGUN"), npc_gun("m1911", 15),
                                             {"item": "minecraft:crossbow", "weight": 15}]},
            "YARD_INDOOR": {"type": "PATROL", "name": "Freight Close Guard", "health": 22, "armor": 1,
                            "weapons": [npc_gun("m870", 35, style="SHOTGUN"), npc_gun("m1897", 25, style="SHOTGUN"),
                                        npc_gun("hk_mp5a5", 20, style="SMG"), npc_gun("ump45", 20, style="SMG")]},
            "CINDER_INDOOR": {"type": "PATROL", "name": "Cinder Close Guard", "health": 22, "armor": 1,
                              "weapons": [npc_gun("m870", 35, style="SHOTGUN"),
                                          npc_gun("m1014", 25, style="SHOTGUN", attachment_pool=npc_attachments(
                                              25, "muzzle_choke_sg", "shotgun_extended_mag_1")),
                                          npc_gun("hk_mp5a5", 25, style="SMG",
                                                  attachment_pool=npc_attachments(15, "laser_compact")),
                                          npc_gun("ump45", 15, style="SMG")]},
            "PISTOL_SENTRY": {"type": "LOOKOUT", "name": "Pistol Sentry", "health": 16, "armor": 0,
                             "weapons": [npc_gun("p320", 25), npc_gun("m1911", 25),
                                         npc_gun("timeless50", 15), npc_gun("deagle", 15),
                                         {"gun": "tacz:glock_17", "weight": 8,
                                          "attachment_pool": {"chance": 20,
                                                              "items": [item("ATTACHMENT", sight) for sight in pistol_sights]}},
                                         npc_gun("cz75", 6), npc_gun("m9a4", 6)]},
            "OUTDOOR_PATROL": {"type": "PATROL", "name": "Outdoor Patrol", "health": 22, "armor": 1,
                               "weapons": [npc_gun("hk_mp5a5", 40, style="SMG", attachment_pool=npc_attachments(
                                               15, "scope_acog_ta31", "laser_compact")),
                                           npc_gun("uzi", 20, style="SMG"), npc_gun("ump45", 20, style="SMG"),
                                           npc_gun("vector45", 20, style="SMG",
                                                   attachment_pool=npc_attachments(15, "scope_acog_ta31"))]},
            "SMG_ROAD_PATROL": {"type": "PATROL", "name": "Road Patrol", "health": 22, "armor": 1,
                                "weapons": [npc_gun("hk_mp5a5", 45, style="SMG"), npc_gun("uzi", 25, style="SMG"),
                                            npc_gun("ump45", 20, style="SMG"), npc_gun("p90", 10, style="SMG")]},
            "CINDER_ROAD": {"type": "PATROL", "name": "Cinder Road Patrol", "health": 22, "armor": 1,
                            "weapons": [npc_gun("sks_tactical", 30, style="SEMI_RIFLE"), npc_gun("g36k", 20),
                                        npc_gun("tec_9", 20, style="SMG"), npc_gun("uzi", 15, style="SMG"),
                                        npc_gun("m1014", 15, style="SHOTGUN")]},
            "CINDER_WARDEN": {"type": "WARDEN", "name": "Cinder Warden", "health": 26, "armor": 2,
                              "weapons": [cinder_guard("g36k", 25, (ta31,), (ctr, "extended_mag_1"), (socom,)),
                                          cinder_guard("aug", 25, (hamr,), (cyclone, "extended_mag_1"), (socom,)),
                                          cinder_guard("hk416d", 20, (ta31, hamr), (ctr, "extended_mag_1"), (socom,)),
                                          cinder_guard("qbz_95", 15, (ta31,), (cyclone, "extended_mag_1"),
                                                       ("extended_mag_2", socom), max_spare_ammo=24),
                                          cinder_guard("ak12", 15, (hamr,), (ctr, "extended_mag_1"),
                                                       ("extended_mag_2", socom), max_spare_ammo=24)]},
            "CINDER_MARKSMAN": {"type": "MARKSMAN", "name": "Cinder Marksman", "health": 22, "armor": 1,
                                "weapons": [cinder_marksman("svd", 20, hamr, cyclone),
                                            cinder_marksman("sks_tactical", 20, ta31, ctr),
                                            cinder_marksman("mk14", 15, hamr, ctr),
                                            cinder_marksman("scar_mk20", 15, ta31, ctr),
                                            cinder_marksman("m700", 10, elcan, cyclone, style="BOLT_ACTION"),
                                            cinder_marksman("kar98", 10, "scope_98k", style="BOLT_ACTION"),
                                            cinder_marksman("ai_awp", 10, elcan, "sniper_extended_mag_1",
                                                             style="BOLT_ACTION")]},
            "YARD_SUPPORT": {"type": "WARDEN", "name": "Armory Support Gunner", "health": 26, "armor": 2,
                             "weapons": [npc_gun("rpk", style="SUPPORT", fire_mode="AUTO", max_spare_ammo=40)]},
            "CINDER_SUPPORT": {"type": "WARDEN", "name": "Bridge Support Gunner", "health": 28, "armor": 2,
                               "weapons": [npc_gun("rpk", style="SUPPORT", fire_mode="AUTO", max_spare_ammo=40)]},
            "MERCENARY": {"type": "WARDEN", "name": "Mercenary", "health": 28, "armor": 2,
                          "weapons": [npc_gun("m4a1", 12), npc_gun("g36k", 12), npc_gun("hk416d", 10),
                                      npc_gun("aug", 10), npc_gun("m16a4", 10, style="BURST_RIFLE", fire_mode="BURST"),
                                      npc_gun("ak47", 10), npc_gun("type_81", 10), npc_gun("sks_tactical", 10, style="SEMI_RIFLE"),
                                      npc_gun("ump45", 8, style="SMG"), npc_gun("m1014", 8, style="SHOTGUN")]},
        },
    }

    gameplay["data/craftov/craftov/cinder_bridge_sentries.json"] = {
        "BRIDGE_SMG": {"type": "PATROL", "name": "Bridge Sentry", "health": 22, "armor": 1,
                       "weapons": [npc_gun("hk_mp5a5", 70, style="SMG", fire_mode="AUTO"),
                                   npc_gun("p90", 30, style="SMG", fire_mode="AUTO", max_spare_ammo=30)]},
        "BRIDGE_MG": {"type": "PATROL", "name": "Bridge Sentry", "health": 22, "armor": 1,
                      "weapons": [npc_gun("rpk", 50, style="SUPPORT", fire_mode="AUTO", max_spare_ammo=40),
                                  npc_gun("m249", 30, style="SUPPORT", fire_mode="AUTO", max_spare_ammo=40),
                                  npc_gun("fn_evolys", 20, style="SUPPORT", fire_mode="AUTO", max_spare_ammo=40)]},
    }

    cinder_red_dot = {"chance": 100, "items": [item("ATTACHMENT", "tacz:sight_t2")]}
    gameplay["data/craftov/craftov/cinder_enemies.json"] = {
        "PATROL": {"type": "PATROL", "name": "Cinder Patrol", "health": 22, "armor": 1,
                   "weapons": [npc_gun("sks_tactical", 30, style="SEMI_RIFLE"), npc_gun("hk_mp5a5", 25, style="SMG"),
                               npc_gun("m1014", 20, style="SHOTGUN"), npc_gun("tec_9", 15, style="SMG"),
                               npc_gun("uzi", 10, style="SMG")]},
        "BELL_SENTRY": {"type": "PATROL", "name": "Bell Sentry", "health": 18, "armor": 1,
                        "weapons": [npc_gun("hk_mp5a5", 30, style="SMG"), npc_gun("b93r", 30, style="SMG"),
                                    npc_gun("p320", 20), npc_gun("tec_9", 20, style="SMG")]},
        "BRIDGE_GUARD": {"type": "WARDEN", "name": "Bridge Guard", "health": 28, "armor": 2,
                         "weapons": [npc_gun("type_81", 35), npc_gun("ak47", 25), npc_gun("aug", 20),
                                     npc_gun("m4a1", 20, attachment_pool=cinder_red_dot)]},
        "FURNACE_WARDEN": {"type": "WARDEN", "name": "Furnace Warden", "health": 44, "armor": 2,
                           "weapons": [{"gun": "tacz:m4a1", "attachment_pool": cinder_red_dot}]},
        "BOMBER": {"type": "WARDEN", "name": "Bomber", "health": 30, "armor": 1,
                   "weapons": [{"gun": "tacz:rpg7", "style": "ROCKET"}]},
    }

    destination.mkdir(parents=True, exist_ok=True)
    pack("craftov_world.zip", "Craftov - Cargo Yard, Cinder Reach and base", world, destination)
    pack("craftov_gameplay.zip", "Craftov - Trading and loot", gameplay, destination)
    if world_preset is not None:
        write_world_preset(world_preset, yard, cinder, snow)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", nargs="?", default="dist", type=Path)
    parser.add_argument("--world-preset", type=Path)
    args = parser.parse_args()
    build(args.output, args.world_preset)

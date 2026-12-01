#!/usr/bin/env python3
"""Build the two server packs, including the original structure templates."""
import argparse
import gzip
import json
import struct
import zipfile
from pathlib import Path

NAMESPACE = "craftov"
PACK_FORMAT = 48
DATA_VERSION = 3955
HEALING_POTION = "minecraft:strong_healing"


def string(value):
    data = value.encode("utf-8")
    return struct.pack(">H", len(data)) + data


def nbt(kind, value):
    if kind == 1:
        return struct.pack(">b", value)
    if kind == 3:
        return struct.pack(">i", value)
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

    def block(self, x, y, z, block, nbt_data=None, **properties):
        self.blocks[(x, y, z)] = (block, properties, nbt_data)

    def box(self, x1, y1, z1, x2, y2, z2, block, **properties):
        for y in range(y1, y2 + 1):
            for z in range(z1, z2 + 1):
                for x in range(x1, x2 + 1):
                    self.block(x, y, z, block, **properties)

    def sign(self, x, y, z, title, subtitle="", facing="south"):
        self.block(x, y, z, "oak_wall_sign", {
            "id": (8, "minecraft:sign"),
            "front_text": (10, {
                "messages": (9, (8, [json.dumps(text) for text in ("", title, subtitle, "")])),
                "color": (8, "black"),
                "has_glowing_text": (1, 1),
            }),
            "is_waxed": (1, 1),
        }, facing=facing, waterlogged="false")

    def encode(self):
        palette = []
        indexes = {}
        blocks = []
        for pos, (block, properties, nbt_data) in self.blocks.items():
            assert all(0 <= p < bound for p, bound in zip(pos, self.size)), pos
            key = (block, tuple(sorted(properties.items())))
            if key not in indexes:
                indexes[key] = len(palette)
                state = {"Name": (8, block if ":" in block else "minecraft:" + block)}
                if properties:
                    state["Properties"] = (10, {name: (8, value) for name, value in properties.items()})
                palette.append(state)
            entry = {"pos": (9, (3, pos)), "state": (3, indexes[key])}
            if nbt_data:
                entry["nbt"] = (10, nbt_data)
            blocks.append(entry)
        root = {"DataVersion": (3, DATA_VERSION), "size": (9, (3, self.size)),
                "palette": (9, (10, palette)), "blocks": (9, (10, blocks)), "entities": (9, (10, []))}
        return gzip.compress(b"\x0a\x00\x00" + nbt(10, root), mtime=0)


def lobby():
    s = Structure(33, 9, 25)
    s.box(0, 0, 0, 32, 7, 24, "air")
    s.box(0, 0, 0, 32, 0, 24, "oak_log", axis="z")
    s.box(0, 1, 0, 32, 6, 0, "polished_andesite")
    s.box(0, 1, 24, 32, 6, 24, "polished_andesite")
    s.box(0, 1, 0, 0, 6, 24, "polished_andesite")
    s.box(32, 1, 0, 32, 6, 24, "polished_andesite")
    s.box(0, 7, 0, 32, 7, 24, "oak_planks")
    s.box(1, 1, 1, 31, 1, 1, "polished_andesite")
    s.box(1, 1, 23, 31, 1, 23, "polished_andesite")
    for x in (4, 10, 16, 22, 28):
        s.box(x, 6, 4, x, 6, 20, "spruce_planks")
        for z in (4, 8, 12, 16, 20):
            s.block(x, 5, z, "lantern", hanging="true", waterlogged="false")
        s.box(x, 1, 3, x, 3, 3, "polished_andesite")
    s.box(12, 0, 12, 20, 0, 20, "gray_concrete")
    for x in range(14, 19):
        s.block(x, 0, 13, "yellow_concrete")
    s.box(2, 0, 8, 11, 0, 21, "cyan_terracotta")
    # Offset the floor lights from the ceiling beams to cover the spaces between them.
    for x in (1, 7, 13, 19, 25, 31):
        for z in (3, 9, 15, 21):
            s.block(x, 0, z, "sea_lantern")
    for z in (10, 13):
        s.block(3, 1, z, "chest", facing="south", type="right", waterlogged="false")
        s.block(4, 1, z, "chest", facing="south", type="left", waterlogged="false")
    stations = [
        ("stash", 4, "cyan_terracotta", "STORAGE", "Cyan floor"),
        ("armorer", 10, "smithing_table", "ARMORY", "Weapons"),
        ("quartermaster", 16, "cartography_table", "SUPPLY", "Tools and ammo"),
        ("tasks", 22, "lectern", {"translate": "quest.craftov.board"}, ""),
        ("departure", 28, "lodestone", "DEPLOYMENT", "Squad ready"),
    ]
    for _, x, block, title, subtitle in stations:
        s.block(x, 1, 4, block)
        s.sign(x, 3, 4, title, subtitle)
    lobby_back_wall(s)
    return s, {name: [x, 1, 4] for name, x, _, _, _ in stations}


def lobby_back_wall(s):
    s.box(1, 2, 23, 17, 5, 23, "oak_planks")
    shelf_patterns = ((0, 1, 3, 5), (0, 2, 3, 4, 5), (0, 1, 2, 4), (1, 2, 3, 4))
    for y in range(2, 5):
        for x in range(2, 17):
            slots = shelf_patterns[(x + y) % len(shelf_patterns)]
            books = [{"Slot": (1, slot), "id": (8, "minecraft:book"), "count": (3, 1)} for slot in slots]
            s.block(x, y, 23, "chiseled_bookshelf", {
                "id": (8, "minecraft:chiseled_bookshelf"),
                "last_interacted_slot": (3, -1),
                "Items": (9, (10, books)),
            }, facing="north", **{f"slot_{slot}_occupied": "true" for slot in slots})

    s.box(22, 0, 21, 28, 0, 23, "bricks")
    s.block(25, 0, 20, "sea_lantern")
    s.box(22, 1, 22, 28, 1, 23, "bricks")
    s.box(22, 2, 22, 23, 3, 23, "bricks")
    s.box(27, 2, 22, 28, 3, 23, "bricks")
    s.box(22, 2, 24, 28, 4, 24, "bricks")
    s.box(22, 4, 22, 28, 4, 23, "bricks")
    s.box(24, 5, 23, 26, 6, 24, "bricks")
    # Close off the firebox so players cannot walk onto the lit campfire.
    s.box(24, 2, 22, 26, 3, 22, "glass")
    s.block(25, 2, 23, "campfire", facing="north", lit="true", signal_fire="false", waterlogged="false")


MODULES = {
    "START": (("West Checkpoint", 13, 11, "checkpoint"), ("Dispatch Bay", 15, 11, "dispatch")),
    "EXIT": (("Road Gate", 13, 11, "gate"), ("Rail Ramp", 17, 11, "rail"), ("Canal Gate", 11, 12, "canal")),
    "SERVICE": (("Break Room", 11, 13, "cottage"), ("Motor Workshop", 15, 12, "garage"),
                ("Fuel Island", 11, 15, "fuel"), ("Pipe Garden", 13, 16, "garden"),
                ("Tool Shed", 9, 12, "shed")),
    "FREIGHT": (("Rail Siding", 13, 17, "siding"), ("Container Row", 13, 19, "containers"),
                ("Sorting Hall", 17, 14, "hall"), ("Crane Bay", 15, 16, "crane"),
                ("Cold Store", 11, 14, "cold")),
    "BONDED": (("Guard Barracks", 13, 15, "barracks"), ("Scanner Court", 17, 13, "scanners"),
               ("Watch Platform", 11, 17, "tower"), ("Walled Depot", 15, 17, "depot"),
               ("Security Relay", 9, 15, "relay")),
    "HIGH": (("Bonded Vault", 19, 19, "vault"), ("Sealed Freight", 21, 17, "sealed"),
             ("Customs Archive", 17, 21, "archive")),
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


def clear_at(s, x, y, z):
    return s.blocks.get((x, y, z), ("air",))[0] in ("air", "rail")


def shell(s, x1, z1, x2, z2, center, wall, roof, height=4, gabled=False, rear=False):
    for y in range(1, height + 1):
        s.box(x1, y, z1, x2, y, z1, wall)
        s.box(x1, y, z2, x2, y, z2, wall)
        s.box(x1, y, z1, x1, y, z2, wall)
        s.box(x2, y, z1, x2, y, z2, wall)
    for z in (z1, z2) if rear else (z1,):
        s.box(center - 1, 1, z, center + 1, 3, z, "air")
    for z in range(z1 + 2, z2 - 1, 3):
        s.block(x1, 2, z, "glass")
        s.block(x2, 2, z, "glass")
    if gabled:
        for x in range(x1 - 1, x2 + 2):
            y = height + 1 + (min(x - x1 + 1, x2 + 1 - x) // 2)
            facing = "east" if x < center else "west"
            s.box(x, y, z1 - 1, x, y, z2 + 1, "spruce_stairs", facing=facing)
            if y > height + 1:
                s.box(x, height + 1, z1, x, y - 1, z1, wall)
                s.box(x, height + 1, z2, x, y - 1, z2, wall)
    else:
        s.box(x1 - 1, height + 1, z1, x2 + 1, height + 1, z2, roof)


def awning(s, x1, z1, x2, z2, height, material):
    for x in (x1, x2):
        for z in (z1, z2):
            s.box(x, 1, z, x, height - 1, z, "stripped_spruce_wood")
    s.box(x1, height, z1, x2, height, z2, material)
    s.block((x1 + x2) // 2, height - 1, (z1 + z2) // 2, "lantern", hanging="true")


def crates(s, x1, z1, x2, z2, height, material):
    s.box(x1, 1, z1, x2, height, z2, material)
    for x in (x1, x2):
        s.box(x, 1, z1, x, 1, z2, "stripped_spruce_wood", axis="z")


def build_service(s, design, c, w, d):
    if design == "cottage":
        shell(s, 1, 3, w - 2, d - 2, c, "bricks", "spruce_planks", gabled=True)
        s.box(2, 0, 4, w - 3, 0, d - 3, "spruce_planks")
        s.box(2, 1, 5, 2, 1, 8, "bookshelf")
        s.box(w - 4, 1, d - 4, w - 3, 1, d - 3, "white_concrete")
    elif design == "garage":
        shell(s, 1, 3, w - 3, d - 2, c, "gray_concrete", "stone_bricks")
        awning(s, 2, 1, w - 4, 4, 4, "cyan_concrete")
        crates(s, 2, 6, 4, d - 3, 2, "yellow_concrete")
        s.box(w - 3, 0, d - 5, w - 1, 0, d - 1, "andesite")
    elif design == "fuel":
        awning(s, 1, 3, w - 2, 9, 4, "white_concrete")
        for x in (c - 2, c + 2):
            s.block(x, 1, 6, "yellow_concrete")
            s.block(x, 2, 6, "polished_blackstone")
        crates(s, 1, d - 4, 3, d - 2, 2, "brown_concrete")
    elif design == "garden":
        for x, z, width in ((1, 4, 3), (w - 4, 8, 3), (2, d - 5, 4)):
            s.box(x, 1, z, x + width - 1, 1, z + 2, "moss_block")
            s.box(x + 1, 2, z, x + width - 1, 2, z + 1, "flowering_azalea_leaves", persistent="true")
        s.box(w - 3, 1, 2, w - 3, 1, 6, "copper_block")
    else:
        shell(s, 1, 4, w - 2, d - 2, c, "spruce_planks", "spruce_planks", 3, gabled=True)
        s.box(1, 0, 2, w - 2, 0, 3, "spruce_planks")
        s.block(2, 1, d - 3, "crafting_table")


def build_freight(s, design, c, w, d):
    if design == "siding":
        for x in (2, w - 3):
            s.box(x, 0, 2, x, 0, d - 2, "spruce_planks")
            s.box(x, 1, 2, x, 1, d - 2, "rail", shape="north_south")
        crates(s, w - 6, 7, w - 4, 12, 3, "green_concrete")
        awning(s, 1, d - 6, c - 1, d - 2, 4, "polished_andesite")
    elif design == "containers":
        crates(s, 1, 3, 3, 10, 3, "orange_concrete")
        crates(s, w - 4, 5, w - 2, 13, 4, "light_blue_concrete")
        crates(s, 2, 13, 4, d - 3, 2, "gray_concrete")
    elif design == "hall":
        shell(s, 1, 4, w - 2, d - 2, c, "white_concrete", "stone_bricks", 6)
        crates(s, 2, 7, 5, d - 3, 3, "orange_concrete")
        crates(s, w - 6, 8, w - 3, 10, 2, "brown_concrete")
        s.box(6, 4, d - 3, w - 7, 4, d - 3, "stripped_spruce_wood", axis="x")
    elif design == "crane":
        for x in (2, w - 3):
            s.box(x, 1, 6, x, 6, 6, "yellow_concrete")
        s.box(1, 7, 6, w - 2, 7, 6, "yellow_concrete")
        s.box(c - 2, 4, 6, c - 2, 6, 6, "chain")
        s.box(1, 0, 8, w - 2, 0, d - 2, "spruce_planks")
        crates(s, 2, 9, 5, d - 3, 3, "gray_concrete")
    else:
        shell(s, 1, 3, w - 2, d - 2, c, "light_blue_concrete", "polished_andesite", 5)
        crates(s, 2, d - 6, 3, d - 3, 2, "white_concrete")
        s.box(w - 3, 1, 6, w - 3, 3, 8, "packed_ice")


def build_bonded(s, design, c, w, d):
    if design in ("barracks", "relay"):
        shell(s, 1, 3, w - 2, d - 2, c, "bricks", "deepslate_tiles", 5)
        for z in range(6, d - 3, 3):
            s.box(2, 1, z, 3, 1, z, "gray_concrete")
        if design == "relay":
            s.box(c, 7, d - 4, c, 8, d - 4, "iron_block")
            s.block(c, 9, d - 4, "redstone_block")
    elif design == "scanners":
        for z in (4, d - 4):
            awning(s, c - 3, z, c + 3, z + 1, 4, "red_concrete")
        s.box(2, 1, 3, 2, 2, d - 3, "polished_deepslate")
        s.box(w - 3, 1, 5, w - 3, 2, d - 3, "polished_deepslate")
    elif design == "tower":
        for x in (1, w - 2):
            for z in (d - 8, d - 3):
                s.box(x, 1, z, x, 4, z, "polished_deepslate")
        s.box(1, 4, d - 8, w - 2, 4, d - 2, "deepslate_tiles")
        awning(s, 1, d - 8, w - 2, d - 2, 8, "red_concrete")
        for x in (1, w - 2):
            for z in (d - 8, d - 2):
                s.box(x, 1, z, x, 7, z, "polished_deepslate")
        for step in range(4):
            s.block(2, 1 + step, d - 12 + step, "stone_brick_stairs", facing="south")
            for y in range(1, step + 1):
                s.block(2, y, d - 12 + step, "stone_bricks")
    else:
        s.box(1, 1, 3, 1, 3, d - 2, "deepslate_bricks")
        s.box(w - 2, 1, 5, w - 2, 3, d - 2, "deepslate_bricks")
        s.box(1, 1, d - 2, w - 2, 3, d - 2, "deepslate_bricks")
        crates(s, 2, 7, 4, 10, 3, "red_concrete")
        awning(s, w - 6, 8, w - 3, d - 3, 5, "polished_deepslate")


def build_high(s, design, c, w, d):
    shell(s, 1, 2, w - 2, d - 3, c, "polished_deepslate", "deepslate_tiles",
          height=5 if design == "archive" else 6, rear=True)
    for z, opening in ((6, c - 3), (d - 6, c + 3)):
        for x in range(2, w - 2):
            if abs(x - opening) > 1 and abs(x - c) != 1:
                s.box(x, 1, z, x, 3, z, "red_concrete")
    if design == "archive":
        for x in (3, 5, w - 6, w - 4):
            s.box(x, 1, 8, x, 2, d - 9, "bookshelf")
    elif design == "sealed":
        crates(s, 2, 8, 5, d - 8, 3, "green_concrete")
        crates(s, w - 6, 8, w - 3, d - 8, 3, "orange_concrete")
    else:
        for x in (3, w - 4):
            s.box(x, 1, 8, x, 4, d - 8, "iron_bars")
    s.box(c - 2, 0, d // 2 - 2, c + 2, 0, d // 2 + 2, "red_concrete")


def terminal(s, role, design, c, w, d):
    if role == "START":
        s.box(1, 1, 1, 1, 4, d - 2, "stone_bricks")
        s.box(w - 2, 1, 1, w - 2, 4, d - 2, "stone_bricks")
        s.box(1, 1, d - 2, w - 2, 4, d - 2, "stone_bricks")
        s.box(1, 5, 1, w - 2, 5, d - 2, "mossy_stone_bricks")
        s.box(1, 1, 3, w - 5, 4, 3, "polished_deepslate")
        s.box(w - 4, 1, 5, w - 2, 4, 5, "polished_deepslate")
        s.box(c - 2, 0, 4, c + 2, 0, 8, "smooth_stone")
        s.block(c - 2, 4, 7, "lantern", hanging="true", waterlogged="false")
        s.block(c + 2, 4, 2, "lantern", hanging="true", waterlogged="false")
        return
    s.box(1, 0, 2, w - 2, 0, d - 2, "lime_concrete")
    awning(s, 1, 3, w - 2, d - 2, 4, "green_concrete")
    s.block(c, 1, 6, "lodestone")
    s.block(c, 2, 6, "lever", face="floor", facing="north", powered="false")
    s.block(c - 1, 1, 6, "redstone_lamp", lit="false")
    if design == "rail":
        s.box(2, 0, 1, 2, 0, d - 2, "spruce_planks")
        s.box(2, 1, 1, 2, 1, d - 2, "rail", shape="north_south")
    elif design == "canal":
        s.box(w - 4, 0, 3, w - 3, 0, d - 3, "cyan_terracotta")


def check_access(s, name, role, c, w, d, loot):
    queue = [(c, 0)]
    reached = set(queue)
    for x, z in queue:
        for dx, dz in ((0, 1), (1, 0), (0, -1), (-1, 0)):
            tx, tz = x + dx, z + dz
            if (0 <= tx < w and 0 <= tz < d and (tx, tz) not in reached
                    and clear_at(s, tx, 1, tz) and clear_at(s, tx, 2, tz)):
                reached.add((tx, tz))
                queue.append((tx, tz))
    if role == "HIGH" and (c, d - 1) not in reached:
        raise ValueError((name, "rear entrance cannot be reached"))
    if role == "EXIT" and (c, 5) not in reached:
        raise ValueError((name, "extraction lever cannot be reached"))
    if role == "START" and not all((x, z) in reached for x in range(c - 1, c + 2) for z in range(4, 7)):
        raise ValueError((name, "deployment area cannot be reached"))
    for x, y, z in loot:
        if not any((x + dx, z + dz) in reached for dx, dz in ((0, 1), (1, 0), (0, -1), (-1, 0))):
            raise ValueError((name, (x, y, z), "loot cannot be reached"))
    return reached


def module(role, name, w, d, design):
    s = Structure(w, 10, d)
    c = w // 2
    color, floor, label = DISTRICTS[role]
    s.box(1, 0, 2, w - 2, 0, d - 3, floor)
    s.box(2, 0, 1, w - 3, 0, d - 2, floor)
    s.box(c - 1, 0, 0, c + 1, 0, 2, color)
    for x in (c - 2, c + 2):
        s.box(x, 1, 1, x, 2, 1, color)
    s.sign(c - 2, 2, 0, name, label, facing="north")
    s.block(c + 2, 3, 1, "lantern")
    if role == "HIGH":
        s.box(c - 1, 0, d - 3, c + 1, 0, d - 1, color)
        s.box(c + 2, 1, d - 2, c + 2, 2, d - 2, color)
        s.sign(c + 2, 2, d - 1, name, label)
    if role in ("START", "EXIT"):
        terminal(s, role, design, c, w, d)
    else:
        {"SERVICE": build_service, "FREIGHT": build_freight,
         "BONDED": build_bonded, "HIGH": build_high}[role](s, design, c, w, d)

    loot = {
        "START": [(c + 3, 1, 6)], "EXIT": [],
        "SERVICE": [(c + 2, 1, d - 3), (c - 1, 1, d // 2)],
        "FREIGHT": [(c + 2, 1, d - 4), (c - 2, 1, d // 2)],
        "BONDED": [(c + 1, 1, d - 5), (c - 2, 1, d // 2)],
        "HIGH": [(c, 1, d // 2), (c - 2, 1, d // 2 - 2), (c + 2, 1, d // 2 + 2)],
    }[role]
    crate_types = CRATE_LAYOUTS.get(design, ())
    if len(crate_types) != len(loot):
        raise ValueError((name, "crate types do not match loot positions"))
    for (x, y, z), kind in zip(loot, crate_types):
        s.block(x, y, z, f"searchable_crates:{kind}_crate", facing="north")
        if role != "HIGH" and not clear_at(s, x, y + 1, z):
            s.block(x, y + 1, z, "air")

    reached = check_access(s, name, role, c, w, d, loot)
    posts = []
    if role not in ("START", "EXIT"):
        if design == "tower":
            posts.append((c, 5, d - 4))
        options = [(c + 2, 1, d - 4), (c - 2, 1, 5), (c, 1, d - 3), (c + 1, 1, 4),
                   (c - 1, 1, d // 2 + 1), (c, 1, 3), (c, 1, d // 2 - 1),
                   (w - 3, 1, d - 4)]
        for x, y, z in options:
            if ((x, z) in reached and s.blocks.get((x, y, z), ("air",))[0] == "air"
                    and all(abs(x - a) + abs(y - b) + abs(z - c) >= 4 for a, b, c in posts)):
                posts.append((x, y, z))
            if len(posts) == 3:
                break
        if len(posts) < 3 or any(not clear_at(s, x, y, z) or not clear_at(s, x, y + 1, z)
                                 or clear_at(s, x, y - 1, z) for x, y, z in posts):
            raise ValueError((name, "invalid enemy posts", posts))
    return s, loot, posts


CINDER_MODULES = {
    "START": [("Ember Gate", 15, 13, "gate")],
    "EXIT": [("Ash Lift", 15, 13, "lift"), ("Iron Sluice", 15, 13, "sluice")],
    "SERVICE": [("Spore Station", 15, 17, "nursery"), ("Cinder Shrine", 17, 15, "shrine"),
                ("Ash Watch", 15, 15, "watch"), ("Broken Ossuary", 15, 17, "ossuary"),
                ("Ash Kilns", 17, 15, "kilns"), ("Basalt Survey", 13, 17, "survey")],
    "FREIGHT": [("Magma Foundry", 19, 17, "forge"), ("Chain Exchange", 17, 19, "exchange"),
                ("Quartz Works", 19, 17, "quartz"), ("Slag Sluice", 17, 19, "slag"),
                ("Ember Reservoir", 19, 19, "reservoir"), ("Pilgrim Vault", 17, 19, "pilgrim"),
                ("Obsidian Docks", 19, 17, "docks")],
    "BONDED": [("Obsidian Battery", 19, 17, "battery"), ("Blackstone Bastion", 19, 19, "bastion"),
               ("Soul Reliquary", 17, 19, "reliquary"), ("Cracked Belfry", 17, 19, "belfry"),
               ("Iron Redoubt", 19, 17, "redoubt"), ("Ash Tribunal", 19, 19, "tribunal")],
    "HIGH": [("Cinder Citadel", 21, 21, "citadel")],
}


def cinder_sign(s, name, x, y, z):
    s.sign(x, y, z, {"translate": "map.craftov.site." + name.lower().replace(" ", "_"), "fallback": name},
           facing="north")


def cinder_annex(role, name, w, d, design):
    s = Structure(w, 16, d)
    c = w // 2
    brick = "polished_blackstone_bricks"
    trim = "cracked_nether_bricks"
    for z in range(d):
        for x in range(w):
            material = brick if 1 <= x < w - 1 and 1 <= z < d - 1 else "blackstone"
            if (x + 3 * z) % 13 == 0:
                material = trim
            s.block(x, 0, z, material)
    s.box(c - 1, 0, 0, c + 1, 0, d - 2, "polished_blackstone")
    for x in (c - 3, c + 3):
        s.box(x, 1, 1, x, 3, 1, brick)
        s.block(x, 4, 1, "soul_lantern")
    cinder_sign(s, name, c - 3, 2, 0)

    if design == "ossuary":
        for z in (5, 9, 13):
            for side in (-1, 1):
                x = c + side * 5
                s.box(x, 1, z, x, 3, z, "bone_block")
                s.box(x - side, 4, z, x - side, 5, z, "bone_block")
            s.box(c - 3, 6, z, c + 3, 6, z, "bone_block", axis="x")
        s.box(2, 1, d - 3, 4, 2, d - 2, "chiseled_polished_blackstone")
    elif design == "kilns":
        for x in (3, w - 4):
            for z in (6, 11):
                s.box(x - 1, 1, z - 1, x + 1, 3, z + 1, "nether_bricks")
                s.box(x, 4, z, x, 7 + (z % 2), z, "basalt")
                inward = x + (1 if x < c else -1)
                s.block(inward, 1, z, "blast_furnace", facing="east" if x < c else "west", lit="true")
    elif design == "survey":
        for x in (2, w - 3):
            for z in (4, d - 5):
                height = 5 + (x + z) % 4
                s.box(x, 1, z, x, height, z, "polished_basalt")
                s.block(x, height + 1, z, "amethyst_block")
        s.box(c - 2, 0, d - 7, c + 2, 0, d - 3, "quartz_bricks")
        for x in (c - 2, c + 2):
            s.block(x, 1, d - 6, "soul_lantern")
    elif design in ("slag", "reservoir"):
        depth = d - 5
        for x in (2, w - 5):
            s.box(x, 0, 5, x + 2, 0, depth, "magma_block")
            s.box(x, 1, 5, x + 2, 1, depth, "orange_stained_glass")
            for z in (5, 9, depth):
                s.box(x, 1, z, x + 2, 1, z, "nether_bricks")
            if design == "reservoir":
                for z in (6, depth - 1):
                    s.box(x, 2, z, x + 2, 5, z + 1, brick)
                s.box(x, 6, 5, x + 2, 6, depth, "red_nether_bricks")
            else:
                s.box(x, 2, depth, x + 2, 6, depth, "basalt")
                s.block(x + 1, 5, depth - 1, "shroomlight")
    elif design in ("pilgrim", "tribunal"):
        for z in (4, 8, 12, d - 3):
            for x in (2, w - 3):
                s.box(x, 1, z, x, 5, z, "quartz_pillar" if design == "pilgrim" else "polished_basalt")
                s.block(x, 6, z, "red_nether_bricks")
            s.box(3, 6, z, w - 4, 6, z, "nether_bricks")
            s.block(c, 5, z, "soul_lantern", hanging="true", waterlogged="false")
        if design == "pilgrim":
            s.box(4, 7, 3, w - 5, 7, d - 2, trim)
            s.box(c - 1, 8, 3, c + 1, 8, d - 2, "red_nether_bricks")
        else:
            for x in (3, w - 5):
                s.box(x, 1, 5, x + 1, 1, d - 5, brick)
    elif design == "docks":
        for z in (4, d - 4):
            for x in (2, w - 3):
                s.box(x, 1, z, x, 7, z, "obsidian")
            s.box(2, 7, z, w - 3, 7, z, brick)
            for x in (4, w - 5):
                s.box(x, 3, z, x, 6, z, "chain")
                s.block(x, 2, z, "lantern", hanging="true", waterlogged="false")
        s.box(2, 7, 5, 5, 7, d - 5, "warped_planks")
    elif design in ("belfry", "redoubt"):
        for x in (2, w - 4):
            s.box(x, 1, d - 6, x + 1, 7, d - 3, brick)
            s.box(x, 1, 5, x + 1, 2, 7, "cracked_polished_blackstone_bricks")
        s.box(2, 7, d - 6, w - 3, 7, d - 3, "nether_bricks")
        if design == "belfry":
            for x in (4, w - 5):
                s.box(x, 8, d - 6, x, 12, d - 3, "chiseled_polished_blackstone")
            s.box(4, 13, d - 7, w - 5, 13, d - 2, "red_nether_bricks")
            s.box(c, 10, d - 5, c, 12, d - 5, "chain")
            s.block(c, 9, d - 5, "gilded_blackstone")
        else:
            for x in range(2, w - 2, 2):
                s.block(x, 8, d - 6, "nether_bricks")
            for x in (2, w - 3):
                s.box(x, 1, 4, x, 3, d - 6, brick)
                s.block(x, 4, 5, "lantern")

    loot = [(c - 2, 1, d // 2), (c + 2, 1, d - 4)]
    return finish_cinder_module(s, name, role, c, w, d, loot)


def cinder_module(role, name, w, d, design):
    if design in ("ossuary", "kilns", "survey", "slag", "reservoir", "pilgrim", "docks", "belfry", "redoubt", "tribunal"):
        return cinder_annex(role, name, w, d, design)
    temple = design in ("shrine", "reliquary")
    fortress = design in ("battery", "bastion", "citadel")
    terminal_site = role in ("START", "EXIT")
    wall = "nether_bricks" if fortress or temple else "polished_blackstone_bricks"
    trim = "chiseled_polished_blackstone" if fortress else "polished_basalt"
    stripe = "warped_planks" if design in ("nursery", "lift", "sluice", "reliquary") else "red_nether_bricks"
    height = 7 if fortress else 6 if temple or terminal_site else 5
    s = Structure(w, 16, d)
    c = w // 2
    s.box(0, 0, 0, w - 1, 0, d - 1, "blackstone")
    s.box(1, 0, 1, w - 2, 0, d - 2, wall)
    for x in (c - 2, c + 2):
        s.box(x, 0, 0, x, 0, d - 1, stripe)
    for x in (1, w - 2):
        for z in range(2, d - 1, 4):
            s.box(x, 1, z, x, height, z, trim)
            s.block(x, height + 1, z, stripe)
    if design not in ("nursery", "exchange", "battery"):
        s.box(1, 1, 1, 1, height - 1, d - 2, wall)
        s.box(w - 2, 1, 1, w - 2, height - 1, d - 2, wall)
        for z in range(4, d - 3, 4):
            for x in (1, w - 2):
                s.box(x, 2, z, x, 3, z + 1, "air")
        s.box(1, height, 1, w - 2, height, d - 2, wall)
    else:
        for x in (1, w - 5):
            s.box(x, height, 1, x + 3, height, d - 2, stripe)
    for z in (1, d - 2) if role == "HIGH" else (1,):
        s.box(1, 1, z, w - 2, height - 1, z, wall)
        s.box(c - 2, 1, z, c + 2, 3, z, "air")
        s.box(c - 2, 4, z, c + 2, 4, z, stripe)
        for x in (c - 3, c + 3):
            s.box(x, 1, z, x, height, z, trim)
            s.block(x, 4, 0 if z == 1 else d - 1, "shroomlight")
    cinder_sign(s, name, c - 3, 2, 0)
    if role != "HIGH":
        s.box(1, 1, d - 2, w - 2, height - 1, d - 2, wall)
    for x in (3, w - 4):
        for z in (4, d - 5):
            s.block(x, 0, z, "shroomlight" if design in ("forge", "nursery") else "glowstone")

    if role == "START":
        s.box(2, 1, 4, 4, 3, 4, trim)
        s.box(w - 5, 1, 9, w - 3, 3, 9, trim)
        loot = [(c + 3, 1, 6)]
    elif role == "EXIT":
        terminal(s, role, "cinder", c, w, d)
        s.box(1, 0, 2, w - 2, 0, d - 2, "warped_planks")
        s.box(1, 4, 3, w - 2, 4, d - 2, wall)
        if design == "lift":
            for x in (3, w - 4):
                s.box(x, 1, 5, x, 9, 5, "chain")
        else:
            for x in (3, w - 4):
                s.box(x, 1, 7, x, 3, 8, "crying_obsidian")
        loot = []
    else:
        loot = [(c + 2, 1, d - 4), (c - 2, 1, d // 2)]
        if design == "nursery":
            for x, bed, plant in [(3, "crimson_nylium", "crimson_roots"), (w - 5, "warped_nylium", "warped_fungus")]:
                s.box(x, 0, 5, x + 1, 0, d - 5, bed)
                for z in range(5, d - 4, 2):
                    s.block(x, 1, z, plant)
        elif temple:
            for x in (3, w - 4):
                for z in (5, d - 5):
                    s.box(x, 1, z, x, 3, z, "quartz_pillar")
                    s.block(x, 4, z, "soul_lantern")
            s.box(c - 3, 1, d - 4, c - 1, 1, d - 3, "crying_obsidian")
        elif design in ("forge", "quartz", "exchange"):
            material = {"forge": "blast_furnace", "quartz": "quartz_bricks", "exchange": "warped_hyphae"}[design]
            for x in (3, w - 4):
                s.box(x, 1, 5, x + 1, 2, 7, material)
                s.box(x, 1, d - 6, x + 1, 3, d - 5, "chain" if design == "exchange" else trim)
            if design == "forge":
                s.box(3, 0, 8, 4, 0, d - 7, "magma_block")
                s.box(3, 1, 8, 4, 1, d - 7, "orange_stained_glass")
        else:
            for x in (3, w - 6):
                for z in (5, d - 6):
                    s.box(x, 1, z, x + 2, 2, z + 1, "blackstone" if fortress else "polished_basalt")
            if design in ("citadel", "watch", "bastion"):
                for x in (1, w - 4):
                    for z in (1, d - 4):
                        s.box(x, height, z, x + 2, height + 3, z + 2, wall)
                        s.block(x + 1, height + 4, z + 1, "shroomlight")
            if role == "HIGH":
                s.box(c - 3, 0, 7, c + 3, 0, d - 8, "gilded_blackstone")
                s.box(w - 6, 1, 8, w - 2, 4, 8, wall)
                s.box(w - 6, 1, d - 8, w - 2, 4, d - 8, wall)
                s.box(w - 6, 1, 8, w - 6, 4, d - 8, wall)
                s.box(w - 6, 1, d // 2, w - 6, 3, d // 2 + 1, "air")
                loot = [(c, 1, d // 2), (w - 4, 1, d // 2 + 1), (c + 2, 1, d // 2 + 2)]

    if temple:
        s.box(3, height + 1, 3, w - 4, height + 1, d - 4, stripe)
        s.box(5, height + 2, 5, w - 6, height + 2, d - 6, wall)
        s.box(c - 1, height + 3, d // 2 - 1, c + 1, height + 4, d // 2 + 1, "crying_obsidian")
        s.block(c, height + 5, d // 2, "shroomlight")
    elif design == "forge":
        for x in (4, w - 5):
            for z in (6, d - 6):
                s.box(x - 1, height, z - 1, x + 1, height + 2, z + 1, "blackstone")
                s.box(x, height + 3, z, x, height + 5, z, "polished_basalt")
                s.block(x, height + 6, z, "magma_block")
    elif design == "exchange":
        for z in (4, d - 5):
            s.box(2, height + 2, z, w - 3, height + 2, z, "polished_basalt")
            for x in (2, w - 3):
                s.box(x, height + 1, z, x, height + 2, z, "red_nether_bricks")
            s.box(c, height - 1, z, c, height + 1, z, "chain")
            s.block(c, height - 2, z, "lantern", hanging="true", waterlogged="false")
    elif design in ("bastion", "citadel"):
        for x in range(5, w - 5, 2):
            for z in (1, d - 2):
                s.block(x, height + 1, z, stripe)
        for z in range(5, d - 5, 2):
            for x in (1, w - 2):
                s.block(x, height + 1, z, stripe)
        if design == "citadel":
            s.box(c - 4, 8, 6, c + 4, 10, d - 7, "polished_blackstone_bricks")
            s.box(c - 3, 11, 7, c + 3, 12, d - 8, "nether_bricks")
            s.box(c - 2, 13, 8, c + 2, 13, d - 9, "red_nether_bricks")
            s.box(c, 14, 9, c, 14, d - 10, "chiseled_polished_blackstone")
            for z in (6, d - 7):
                s.box(c - 1, 9, z, c + 1, 9, z, "gilded_blackstone")
                s.block(c, 10, z, "shroomlight")
            for z in (2, d - 4):
                for x in (0, w - 2):
                    s.box(x, 1, z, x + 1, 3, z + 1, "blackstone")
                    s.box(x, 4, z, x + 1, 5, z, "chiseled_polished_blackstone")

    if design in ("watch", "quartz", "forge", "bastion"):
        door = d // 2 + 1
        s.box(w - 2, 1, door - 1, w - 2, 3, door + 1, "air")
        s.box(w - 2, 4, door - 1, w - 2, 4, door + 1, "red_nether_bricks")
        s.block(w - 1, 0, door, "chiseled_polished_blackstone")
    if not terminal_site:
        for x in (2, w - 3):
            for z in (3, d - 4):
                s.block(x, 1, z, "chiseled_polished_blackstone")
                s.block(x, 2, z, "soul_lantern" if temple else "lantern")

    return finish_cinder_module(s, name, role, c, w, d, loot)


def finish_cinder_module(s, name, role, c, w, d, loot):
    for index, (x, y, z) in enumerate(loot):
        kind = "food" if index == 1 and role in ("SERVICE", "FREIGHT", "BONDED") else "loot"
        s.block(x, y, z, f"searchable_crates:{kind}_crate")
        s.block(x, y + 1, z, "air")
    reached = check_access(s, name, role, c, w, d, loot)
    if role == "START" and not all((x, z) in reached for x in (c, c + 1) for z in (6, 7)):
        raise ValueError((name, "deployment slots cannot be reached"))
    posts = []
    if role not in ("START", "EXIT"):
        for x, z in [(c, 4), (c + 3, d // 2), (c - 3, d - 5), (c, d - 3), (c - 3, 4), (c + 3, d - 4)]:
            if (x, z) in reached and all(abs(x - px) + abs(z - pz) >= 4 for px, _, pz in posts):
                posts.append((x, 1, z))
        if len(posts) < 3:
            raise ValueError((name, "missing enemy posts", posts))
    return s, loot, posts


def item(kind, name, count=1):
    return {"kind": kind, "id": name, "count": count}


def trade(kind, name, count, buy, sell, unlock=0):
    return {"stack": item(kind, name, count), "buy": buy, "sell": sell, "unlock": unlock}


def gun(name):
    return item("GUN", "tacz:" + name)


def ammo(name, count):
    return item("AMMO", "tacz:" + name, count)


def ordinary(name, count=1):
    return item("ITEM", "minecraft:" + name, count)


def loot_table(entries, rolls, extra_pools):
    pools = [{
        "rolls": rolls,
        "entries": [{"type": "minecraft:item", "name": "minecraft:" + name, "weight": weight,
                     "functions": [{"function": "minecraft:set_count",
                                    "count": {"type": "minecraft:uniform", "min": 1, "max": quantity}}]}
                    for name, weight, quantity in entries]
    }]
    for chance, items in extra_pools:
        pools.append({
            "rolls": 1,
            "conditions": [{"condition": "minecraft:random_chance", "chance": chance}],
            "entries": [{"type": "minecraft:item", "name": "minecraft:" + name} for name in items],
        })
    return {"type": "minecraft:chest", "pools": pools}


def crate_loot(gameplay, pistol_sights):
    storage = {"service": [(0.01, ("chest",))], "freight": [(0.02, ("chest",))]}
    armor = {
        "freight": [(0.12, ("leather_helmet", "leather_leggings", "leather_boots"))],
        "security": [(0.15, ("iron_boots", "iron_helmet"))],
        "vault": [(0.20, ("iron_leggings", "iron_boots"))],
    }
    for name, entries, rolls in [
        ("staging", [("iron_nugget", 5, 4), ("copper_ingot", 4, 3), ("redstone", 1, 2)], 1),
        ("service", [("iron_nugget", 6, 4), ("copper_ingot", 6, 3), ("redstone", 3, 2), ("paper", 4, 3),
                     ("leather", 2, 2)], 2),
        ("freight", [("iron_ingot", 5, 2), ("copper_ingot", 4, 3), ("redstone", 3, 4),
                     ("quartz", 3, 4), ("gold_ingot", 2, 2), ("amethyst_shard", 2, 3)], 3),
        ("security", [("gold_ingot", 5, 3), ("amethyst_shard", 5, 4), ("emerald", 3, 2),
                      ("iron_ingot", 2, 4), ("diamond", 1, 1), ("netherite_scrap", 1, 1)], 3),
        ("vault", [("diamond", 5, 1), ("emerald", 5, 2), ("gold_ingot", 3, 3),
                   ("amethyst_shard", 2, 4), ("netherite_scrap", 2, 1), ("heart_of_the_sea", 1, 1)], 4),
    ]:
        extras = storage.get(name, [])
        gear = armor.get(name, [])
        path = f"data/craftov/loot_table/yard/{name}"
        gameplay[f"{path}.json"] = loot_table(entries, rolls, extras + gear)
        if name in ("service", "freight", "security"):
            gameplay[f"{path}_material.json"] = loot_table(entries, rolls + 1, extras)
            gameplay[f"{path}_tactical.json"] = loot_table(entries, rolls - 1, extras + gear)
            gameplay[f"{path}_ammo.json"] = loot_table(entries, 1, extras)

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
    rifle_ammo = (ammo("762x39", 24), ammo("556x45", 24), ammo("9mm", 28))
    return {
        "START": profile("staging", bonus=[ammo("9mm", 12), healing],
                         ammo=profile("staging", pool([ammo("9mm", 12)], rolls=1), pool([healing], extra_chance=40))),
        "SERVICE": profile("service", pool(early, extra_chance=40), chance=55,
                           bonus=[ammo("9mm", 12), healing, ordinary("tnt"), gun("glock_17")],
                           material=profile("service_material"),
                           ammo=profile("service_ammo", pool([ammo("9mm", 18), ammo("9mm", 24)], rolls=1),
                                        pool([healing], extra_chance=25)),
                           tactical=profile("service_tactical", pool(early, rolls=1, extra_chance=40),
                                            bonus=[gun("glock_17"), healing], chance=45)),
        "FREIGHT": profile("freight", pool(freight, extra_chance=60), chance=75,
                           bonus=[ammo("9mm", 24), ammo("762x39", 15), healing_pair, ordinary("tnt", 2),
                                  gun("hk_mp5a5"), ordinary("leather_chestplate")],
                           material=profile("freight_material"),
                           ammo=profile("freight_ammo", pool(rifle_ammo, rolls=1, extra_chance=50),
                                        pool([healing], extra_chance=25)),
                           tactical=profile("freight_tactical", pool(freight, rolls=1, extra_chance=80),
                                            bonus=[gun("hk_mp5a5"), ordinary("leather_chestplate"), healing_pair], chance=60)),
        "BONDED": profile("security", pool(bonded, extra_chance=75), chance=65,
                           bonus=[ammo("762x39", 24), ammo("556x45", 24), item("POTION", HEALING_POTION, 3),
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
    with zipfile.ZipFile(destination / name, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as output:
        for path, value in sorted(files.items()):
            info = zipfile.ZipInfo(path)
            info.compress_type = zipfile.ZIP_DEFLATED
            output.writestr(info, value if isinstance(value, bytes) else encode_json(value))


def write_world_preset(path, yard, cinder):
    dimensions = {}
    for name, settings, biome in [
        ("overworld", "overworld", {"type": "minecraft:multi_noise", "preset": "minecraft:overworld"}),
        ("the_nether", "nether", {"type": "minecraft:multi_noise", "preset": "minecraft:nether"}),
        ("the_end", "end", {"type": "minecraft:the_end"}),
    ]:
        dimensions["minecraft:" + name] = {
            "type": "minecraft:" + name,
            "generator": {"type": "minecraft:noise", "settings": "minecraft:" + settings, "biome_source": biome},
        }
    dimensions["craftov:yard"] = yard
    dimensions["craftov:cinder"] = cinder
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(encode_json({"dimensions": dimensions}))


def build(destination, world_preset=None):
    world = {}
    gameplay = {}
    gameplay["data/craftov/craftov/manufacturing.json"] = json.loads(
        Path(__file__).with_name("manufacturing.json").read_text(encoding="utf-8"))
    gameplay["data/craftov/recipe/gunpowder.json"] = {
        "type": "minecraft:crafting_shapeless", "category": "misc",
        "ingredients": [{"item": "minecraft:coal"}, {"item": "minecraft:redstone"}],
        "result": {"id": "minecraft:gunpowder", "count": 4},
    }
    base, stations = lobby()
    world["data/craftov/structure/base.nbt"] = base.encode()
    yard = {
        "type": "minecraft:overworld",
        "generator": {"type": "minecraft:flat", "settings": {"biome": "minecraft:the_void",
            "layers": [{"height": 1, "block": "minecraft:air"}],
            "features": False, "lakes": False, "structure_overrides": []}},
    }
    world["data/craftov/dimension/yard.json"] = yard
    cinder = {
        "type": "craftov:cinder",
        "generator": {"type": "minecraft:flat", "settings": {"biome": "minecraft:nether_wastes",
            "layers": [{"height": 1, "block": "minecraft:air"}],
            "features": False, "lakes": False, "structure_overrides": []}},
    }
    world["data/craftov/dimension/cinder.json"] = cinder
    world["data/craftov/dimension_type/cinder.json"] = {
        "effects": "minecraft:the_nether", "infiniburn": "#minecraft:infiniburn_nether",
        "fixed_time": 18000, "ultrawarm": True, "natural": False, "coordinate_scale": 1.0,
        "bed_works": False, "respawn_anchor_works": False, "has_raids": False,
        "has_skylight": False, "has_ceiling": False, "piglin_safe": True, "ambient_light": 0.24,
        "min_y": 0, "height": 192, "logical_height": 192, "monster_spawn_light_level": 0,
        "monster_spawn_block_light_limit": 0,
    }
    modules = []
    for role, names in MODULES.items():
        for name, width, depth, design in names:
            key = name.lower().replace(" ", "_")
            template, loot, posts = module(role, name, width, depth, design)
            world[f"data/craftov/structure/settlement/{key}.nbt"] = template.encode()
            modules.append({"id": f"craftov:settlement/{key}", "role": role, "size": template.size,
                            "loot": loot, "posts": posts})
    world["data/craftov/craftov/settlement_layout.json"] = {
        "base": {"structure": "craftov:base", "origin": [-16, 180, -12], "spawn": [16, 1, 17],
                 "stations": stations},
        "modules": modules,
    }

    block_values = ["oak_planks", "spruce_planks", "birch_planks", "glass", "bricks",
                    "yellow_concrete", "blue_concrete", "green_concrete", "gray_concrete",
                    "orange_concrete", "brown_concrete", "red_concrete", "white_concrete", "stripped_spruce_wood",
                    "cyan_concrete", "light_blue_concrete", "black_concrete", "bookshelf",
                    "crimson_planks", "warped_planks"]
    gameplay["data/craftov/tags/block/breachable.json"] = {
        "values": ["minecraft:" + block for block in block_values]
    }
    pistol_sights = ("tacz:sight_rmr_dot", "tacz:sight_sro_dot")
    fire_resistance = item("POTION", "minecraft:fire_resistance")
    cinder_modules = []
    for role, entries in CINDER_MODULES.items():
        for name, width, depth, design in entries:
            key = name.lower().replace(" ", "_")
            template, loot, posts = cinder_module(role, name, width, depth, design)
            world[f"data/craftov/structure/cinder/{key}.nbt"] = template.encode()
            cinder_modules.append({"id": f"craftov:cinder/{key}", "role": role, "size": template.size,
                                   "loot": loot, "posts": posts})
    cinder_loot = {}
    for role, rolls, chance, bonus, entries in [
        ("START", 1, 100, [fire_resistance], [("quartz", 3, 2), ("gold_nugget", 2, 3)]),
        ("SERVICE", 2, 66, [fire_resistance, ammo("9mm", 18), item("POTION", HEALING_POTION)],
         [("quartz", 5, 4), ("gold_nugget", 4, 6), ("gold_ingot", 1, 2)]),
        ("FREIGHT", 3, 75, [fire_resistance, ammo("762x39", 18), ammo("556x45", 18), gun("hk_mp5a5")],
         [("quartz", 5, 5), ("gold_ingot", 4, 3), ("gold_nugget", 3, 8), ("netherite_scrap", 1, 1)]),
        ("BONDED", 3, 80, [ammo("762x39", 24), item("POTION", HEALING_POTION, 2), gun("sks_tactical")],
         [("gold_ingot", 5, 3), ("quartz", 3, 6), ("diamond", 2, 1), ("netherite_scrap", 2, 1)]),
        ("HIGH", 4, 100, [gun("ak47"), gun("m4a1"), ordinary("iron_chestplate")],
         [("gold_ingot", 5, 4), ("netherite_scrap", 3, 2), ("diamond", 3, 1), ("quartz", 3, 6)]),
    ]:
        key = role.lower()
        gameplay[f"data/craftov/loot_table/cinder/{key}.json"] = loot_table(entries, rolls, ())
        if role in ("SERVICE", "FREIGHT", "BONDED", "HIGH"):
            supplies = ("minecraft:magma_cream", "minecraft:glowstone_dust", "minecraft:glass_bottle")
            if role != "SERVICE":
                supplies += ("craftov:heat_catalyst", "craftov:refined_alloy")
            add_manufacturing_loot(gameplay[f"data/craftov/loot_table/cinder/{key}.json"], 0.55, supplies)
        cinder_loot[role] = {"table": f"craftov:cinder/{key}", "chance": chance, "bonus": bonus}
    yard_loot = crate_loot(gameplay, pistol_sights)
    gameplay["data/craftov/loot_table/food_crate.json"] = loot_table([
        ("baked_potato", 6, 3), ("apple", 5, 3), ("cooked_chicken", 5, 3), ("sweet_berries", 4, 3),
        ("cooked_cod", 4, 3), ("cooked_beef", 3, 3), ("pumpkin_pie", 3, 3), ("golden_carrot", 3, 3),
    ], 2, ())
    food_variant = {"searchable_crates:food_crate": {"table": "craftov:food_crate"}}
    for role in ("SERVICE", "FREIGHT", "BONDED"):
        yard_loot[role]["variants"].update(food_variant)
        cinder_loot[role]["variants"] = food_variant
    world["data/craftov/craftov/cinder_layout.json"] = {"modules": cinder_modules, "loot": cinder_loot}

    gameplay["data/craftov/craftov/district_rules.json"] = {
        "starter": [gun("glock_17"), ammo("9mm", 24), ordinary("bread", 4)],
        "cargo": "minecraft:echo_shard",
        "currency_scale": 100,
        "funds": 10000,
        "chest_price_step": 3500,
        "bullet_resistance": 0.60,
        "raid_exhaustion_per_minute": 4.0,
        "stack_limits": {
            "minecraft:echo_shard": 1, "minecraft:heart_of_the_sea": 1,
            "minecraft:diamond": 2, "minecraft:netherite_scrap": 2,
            "minecraft:emerald": 3, "minecraft:gold_ingot": 4,
        },
        "vendors": {
            "armorer": [
                trade("GUN", "tacz:glock_17", 1, 3200, 1100),
                trade("GUN", "tacz:hk_mp5a5", 1, 12500, 4250, 1),
                trade("GUN", "tacz:ak47", 1, 23000, 7800, 3),
                trade("GUN", "tacz:sks_tactical", 1, 18000, 6100, 2),
                trade("GUN", "tacz:m4a1", 1, 28000, 9500, 4),
                *[trade("ATTACHMENT", sight, 1, 1800, 600) for sight in pistol_sights],
                trade("ITEM", "minecraft:leather_helmet", 1, 1600, 600),
                trade("ITEM", "minecraft:leather_chestplate", 1, 2800, 1050),
                trade("ITEM", "minecraft:leather_leggings", 1, 2400, 900),
                trade("ITEM", "minecraft:leather_boots", 1, 1400, 525),
                trade("ITEM", "minecraft:iron_helmet", 1, 6800, 2500, 2),
                trade("ITEM", "minecraft:iron_chestplate", 1, 11500, 4250, 2),
                trade("ITEM", "minecraft:iron_leggings", 1, 9800, 3650, 2),
                trade("ITEM", "minecraft:iron_boots", 1, 6200, 2300, 2),
                trade("GUN", "tacz:cz75", 1, 2700, 950),
                trade("GUN", "tacz:uzi", 1, 10500, 3600, 1),
                trade("GUN", "tacz:m870", 1, 14000, 4800, 1),
                trade("GUN", "tacz:type_81", 1, 19500, 6700, 3),
                trade("GUN", "tacz:m700", 1, 21000, 7200, 3),
                trade("ITEM", "minecraft:crossbow", 1, 3200, 1100),
            ],
            "quartermaster": [
                trade("AMMO", "tacz:9mm", 24, 1400, 20),
                trade("AMMO", "tacz:762x39", 16, 2400, 50, 2),
                trade("AMMO", "tacz:556x45", 18, 2800, 55, 4),
                trade("POTION", HEALING_POTION, 2, 1200, 210),
                trade("ITEM", "minecraft:tnt", 1, 1800, 625),
                trade("ITEM", "minecraft:chest", 1, 8000, 0),
                trade("AMMO", "tacz:12g", 10, 1800, 0, 1),
                trade("AMMO", "tacz:30_06", 10, 2500, 0, 3),
                trade("ITEM", "minecraft:arrow", 16, 600, 0),
                trade("ITEM", "minecraft:bread", 1, 400, 40),
                trade("POTION", "craftov_weight:load_boost", 1, 900, 300),
                trade("POTION", "craftov_weight:long_load_boost", 1, 1500, 500, 1),
                trade("POTION", "craftov_weight:strong_load_boost", 1, 1800, 600, 2),
            ],
        },
        "sell": {
            "minecraft:iron_nugget": 100, "minecraft:copper_ingot": 400, "minecraft:iron_ingot": 900,
            "minecraft:iron_block": 8100, "minecraft:gold_block": 10530,
            "minecraft:heavy_weighted_pressure_plate": 900,
            "minecraft:redstone": 300, "minecraft:quartz": 500, "minecraft:gold_nugget": 130,
            "minecraft:leather": 200, "minecraft:gold_ingot": 1170, "minecraft:amethyst_shard": 600,
            "minecraft:blaze_powder": 50, "minecraft:gunpowder": 40, "minecraft:wheat": 45,
            "craftov:refined_alloy": 300, "craftov:heat_catalyst": 350,
            "minecraft:emerald": 1600, "minecraft:echo_shard": 1200, "minecraft:diamond": 3000,
            "minecraft:netherite_scrap": 4800, "minecraft:heart_of_the_sea": 6500,
        },
        "attachment_sell": {
            "tacz:sight_t2": 750, "tacz:sight_552": 750, "tacz:sight_okp7": 650,
            "tacz:grip_magpul_afg_2": 650, "tacz:grip_vertical_ranger": 650, "tacz:stock_moe": 800,
            "tacz:light_extended_mag_1": 750, "tacz:extended_mag_1": 1000,
            "tacz:muzzle_brake_cyclone_d2": 800, "tacz:muzzle_silencer_socom_rc1": 1700,
            "tacz:scope_acog_ta31": 1500, "tacz:scope_elcan_4x": 1600,
        },
        "loot": yard_loot,
        "enemies": [
            {"type": "LOOKOUT", "name": "Yard Lookout", "health": 16, "armor": 0,
             "weapons": [
                 {"gun": "tacz:glock_17", "weight": 55,
                  "attachment_pool": {"chance": 20, "items": [item("ATTACHMENT", sight) for sight in pistol_sights]}},
                 {"gun": "tacz:cz75", "weight": 25},
                 {"item": "minecraft:crossbow", "weight": 20},
             ]},
            {"type": "PATROL", "name": "Freight Patrol", "health": 22, "armor": 1,
             "weapons": [
                 {"gun": "tacz:hk_mp5a5", "weight": 50},
                 {"gun": "tacz:uzi", "weight": 20},
                 {"gun": "tacz:m870", "weight": 15, "style": "SHOTGUN"},
                 {"item": "minecraft:crossbow", "weight": 15},
             ]},
            {"type": "WARDEN", "name": "Bonded Warden", "health": 26, "armor": 2,
             "weapons": [
                 {"gun": "tacz:ak47", "weight": 50},
                 {"gun": "tacz:m4a1", "weight": 30},
                 {"gun": "tacz:type_81", "weight": 20},
             ]},
            {"type": "MARKSMAN", "name": "Customs Marksman", "health": 22, "armor": 1,
             "weapons": [
                 {"gun": "tacz:sks_tactical", "weight": 65},
                 {"gun": "tacz:m700", "weight": 35, "style": "BOLT_ACTION"},
             ]},
        ],
    }

    cinder_red_dot = {"chance": 100, "items": [item("ATTACHMENT", "tacz:sight_t2")]}
    gameplay["data/craftov/craftov/cinder_enemies.json"] = {
        "PATROL": {"type": "PATROL", "name": "Cinder Patrol", "health": 22, "armor": 1,
                   "weapons": [{"gun": "tacz:hk_mp5a5", "weight": 50}, {"gun": "tacz:uzi", "weight": 15},
                               {"gun": "tacz:m870", "weight": 20, "style": "SHOTGUN"},
                               {"gun": "tacz:sks_tactical", "weight": 15}]},
        "BELL_SENTRY": {"type": "PATROL", "name": "Bell Sentry", "health": 18, "armor": 1,
                        "weapons": [{"gun": "tacz:hk_mp5a5", "weight": 55}, {"gun": "tacz:uzi", "weight": 45}]},
        "BRIDGE_GUARD": {"type": "WARDEN", "name": "Bridge Guard", "health": 28, "armor": 2,
                         "weapons": [{"gun": "tacz:type_81", "weight": 50}, {"gun": "tacz:ak47", "weight": 35},
                                     {"gun": "tacz:m4a1", "weight": 15, "attachment_pool": cinder_red_dot}]},
        "FURNACE_WARDEN": {"type": "WARDEN", "name": "Furnace Warden", "health": 44, "armor": 2,
                           "weapons": [{"gun": "tacz:m4a1", "attachment_pool": cinder_red_dot}]},
        "BOMBER": {"type": "WARDEN", "name": "Bomber", "health": 30, "armor": 1,
                   "weapons": [{"gun": "tacz:rpg7", "style": "ROCKET"}]},
    }

    destination.mkdir(parents=True, exist_ok=True)
    pack("craftov_world.zip", "Craftov - Cargo Yard, Cinder Reach and base", world, destination)
    pack("craftov_gameplay.zip", "Craftov - Trading and loot", gameplay, destination)
    if world_preset is not None:
        write_world_preset(world_preset, yard, cinder)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", nargs="?", default="dist", type=Path)
    parser.add_argument("--world-preset", type=Path)
    args = parser.parse_args()
    build(args.output, args.world_preset)

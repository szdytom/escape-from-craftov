"""Authored Cargo Yard parcels, in the parcel's north-facing coordinate system."""

from cargo_structures import paired_doors, pitched_roof, walls
from yard_architecture import distribution, security_yard, service_row

STONE = "polished_andesite"
BASE = "stone_bricks"
TILE = "deepslate_tiles"
WOOD = "stripped_spruce_log"


def room(s, left, front, right, rear, h, wall, floor):
    s.box(left, 0, front, right, 0, rear, floor)
    walls(s, left, right, front, rear, h, wall)


def window(s, x, z, end, along_x, sill, top, trim="polished_andesite_slab"):
    if along_x:
        s.box(x, sill + 1, z, end, top, z, "glass_pane", east="true", west="true")
        s.box(x, sill, z - 1, end, sill, z - 1, trim, type="top")
        s.box(x, top + 1, z - 1, end, top + 1, z - 1, trim, type="bottom")
    else:
        s.box(x, sill + 1, z, x, top, end, "glass_pane", north="true", south="true")
        s.box(x - 1, sill, z, x - 1, sill, end, trim, type="top")
        s.box(x - 1, top + 1, z, x - 1, top + 1, end, trim, type="bottom")


def downlight(s, x, z, roof, y):
    s.box(x, y + 1, z, x, roof - 1, z, "chain")
    s.block(x, y, z, "lantern", hanging="true")


def truck(s, x, z, body):
    for wheel in (x, x + 3):
        for axle in (z + 1, z + 5):
            s.block(wheel, 1, axle, "black_concrete")
    s.box(x + 1, 1, z, x + 2, 1, z + 6, "polished_deepslate")
    s.box(x, 2, z, x + 3, 2, z + 6, body)
    s.box(x, 3, z + 1, x + 3, 3, z + 2, "gray_stained_glass")
    s.box(x, 4, z + 1, x + 3, 4, z + 2, body)
    s.box(x, 3, z + 3, x + 3, 3, z + 6, body)
    for light in (x, x + 3):
        s.block(light, 2, z, "ochre_froglight", axis="z")


def motor_pool(s):
    # The repair bays, inspection pits and parked vehicles share three straight centerlines.
    s.box(2, 0, 2, 45, 0, 30, "smooth_stone")
    room(s, 4, 11, 43, 29, 7, "light_gray_concrete", "polished_andesite")
    for x, color in ((10, "green_terracotta"), (23, "sandstone"), (36, "gray_concrete")):
        s.box(x - 3, 1, 11, x + 3, 5, 11, "air")
        s.box(x - 3, 6, 10, x + 3, 6, 10, STONE)
        s.box(x - 2, 6, 9, x + 2, 6, 9, "oak_trapdoor", facing="north", open="true")
        for col in (x - 4, x + 4):
            s.box(col, 1, 10, col, 7, 10, STONE)
            s.block(col, 1, 9, "stone_brick_stairs", facing="south")
            s.block(col, 5, 9, "polished_andesite_stairs", half="top", facing="south")
            downlight(s, col, 9, 5, 3)
            s.box(col, 0, 2, col, 0, 23, "yellow_terracotta")
        # At ground level, removable grates and dark inset blocks read as the inspection channel.
        s.box(x - 1, 0, 14, x + 1, 0, 23, "polished_deepslate")
        for z in (15, 19, 23):
            s.block(x, 0, z, "sea_lantern")
            s.block(x, 1, z, "iron_trapdoor", half="bottom")
        for col in (x - 2, x + 2):
            s.block(col, 1, 24, "red_terracotta")
            s.block(col, 2, 24, "anvil", facing="east")
        s.box(x - 3, 1, 27, x + 3, 1, 27, WOOD, axis="x")
        s.block(x + 2, 2, 27, "grindstone", facing="north", face="floor")
        s.block(x - 2, 2, 27, "lantern")
        truck(s, x - 2, 2, color)
    for x in (4, 43):
        for z in (11, 18, 25, 29):
            s.box(x, 1, z, x, 7, z, STONE)
            s.box(x - 1, 1, z, x + 1, 1, z, BASE)
        for a, b in ((13, 16), (20, 23)):
            window(s, x, a, b, False, 2, 5)
    s.box(3, 8, 10, 44, 8, 30, TILE)
    # Three raised glazed roof monitors run back from the garage frontage.
    for x, color in ((10, "green_terracotta"), (23, "sandstone"), (36, "gray_concrete")):
        s.box(x - 3, 8, 14, x + 3, 8, 26, "air")
        s.box(x - 4, 9, 13, x + 4, 10, 27, "glass")
        s.box(x - 3, 9, 14, x + 3, 10, 26, "air")
        s.box(x - 5, 11, 12, x + 5, 11, 28, "deepslate_tile_slab", type="bottom")
        for z in (16, 24):
            s.box(x - 4, 10, z, x + 4, 10, z, STONE)
            downlight(s, x, z, 10, 5)
    for x in (4, 43):
        outer = x - 1 if x == 4 else x + 1
        for z in (11, 18, 25, 29):
            s.box(outer, 2, z, outer, 7, z, STONE)
            s.block(outer, 6, z - 1, "polished_andesite_stairs", half="top", facing="south")
        for z in (13, 20):
            s.box(outer, 1, z, outer, 1, z + 3, "polished_andesite_slab", type="top")
    for x in (4, 17, 30, 43):
        s.box(x, 1, 9, x, 7, 10, "stone_bricks")
        s.block(x, 1, 8, "stone_brick_stairs", facing="south")
    s.box(3, 8, 9, 44, 8, 10, "polished_andesite_slab", type="top")
    # Parts cage under the mezzanine, with a ladder and a clear landing by the bins.
    s.box(6, 4, 25, 40, 4, 28, "smooth_stone")
    s.box(7, 5, 25, 38, 5, 25, "iron_bars", east="true", west="true")
    s.box(38, 1, 28, 38, 4, 28, "ladder", facing="north")
    s.block(38, 4, 27, "air")
    for x in (8, 15, 26, 33):
        s.box(x, 5, 27, x + 2, 6, 28, "barrel", facing="north")


def allotments(s):
    s.box(3, 0, 3, 54, 0, 32, "coarse_dirt")
    walls(s, 3, 54, 3, 32, 3, "mud_bricks")
    for z in (3, 32):
        s.box(3, 1, z, 54, 1, z, BASE)
        s.box(3, 4, z, 54, 4, z, "mud_brick_slab", type="bottom")
        for x in range(4, 55, 7):
            s.box(x, 1, z - 1, x, 4, z, "packed_mud")
            s.block(x, 5, z, "mud_brick_slab", type="bottom")
            if x % 2 == 0:
                s.block(x, 3, z - 1, "lantern", hanging="true")
    for x in (3, 54):
        for z in (7, 13, 20, 26, 31):
            s.box(x, 1, z, x, 4, z, "packed_mud")
            s.block(x, 4, z - 1, "spruce_trapdoor", half="top")
            s.box(x + (1 if x == 3 else -1), 1, z, x + (1 if x == 3 else -1), 2, z, "oak_leaves", persistent="true")
    s.box(26, 1, 2, 32, 4, 3, "air")
    for x in (25, 33):
        s.box(x, 1, 2, x, 5, 3, WOOD, axis="y")
    s.box(25, 5, 2, 33, 5, 3, WOOD, axis="x")
    s.box(27, 0, 0, 31, 0, 30, "dirt_path")
    for x in (9, 17, 39, 47):
        s.box(x, 2, 3, x + 2, 2, 3, "oak_fence", east="true", west="true")
        s.box(x, 3, 2, x + 2, 3, 2, "mud_brick_slab", type="top")
    for x in (27, 31):
        s.block(x, 1, 3, "oak_fence_gate", facing="north", open="true")
    for x in (7, 16, 40, 48):
        s.box(x, 1, 31, x + 2, 2, 31, "oak_leaves", persistent="true")
    for x in (25, 33):
        downlight(s, x, 2, 5, 3)
    for front in (7, 15, 23):
        for left, right in ((7, 23), (35, 49)):
            if left > 30 and front >= 15:
                continue
            s.box(left, 0, front, right, 0, front + 4, "farmland", moisture="7")
            for z in (front - 1, front + 5):
                s.box(left - 1, 0, z, right + 1, 0, z, "bricks")
                for x in (left - 1, right + 1):
                    s.block(x, 1, z, "brick_slab", type="top")
                    s.block(x, 2, z, "lantern")
            s.box(left - 1, 0, front, left - 1, 0, front + 4, "bricks")
            s.box(right + 1, 0, front, right + 1, 0, front + 4, "bricks")
            s.box(left, 0, front + 2, right, 0, front + 2, "water", level="0")
            for x in range(left, right + 1):
                for z in (front, front + 1, front + 3, front + 4):
                    crop = "carrots" if left > 30 else {7: "potatoes", 15: "wheat", 23: "beetroots"}[front]
                    s.block(x, 1, z, crop)
    room(s, 35, 17, 51, 29, 5, "spruce_planks", "stripped_spruce_log")
    s.box(40, 1, 17, 43, 3, 17, "air")
    paired_doors(s, 41, 0, 17, "oak")
    for x in (35, 39, 45, 51):
        s.box(x, 1, 16, x, 5, 16, WOOD, axis="y")
    for x in (36, 46):
        window(s, x, 17, x + 2, True, 1, 3, "spruce_slab")
    pitched_roof(s, 35, 51, 17, 29, 6, "spruce_planks", boards="bricks", stairs="brick_stairs", slab="brick_slab")
    s.box(36, 1, 27, 49, 1, 28, WOOD, axis="x")
    s.block(38, 2, 27, "potted_fern")
    s.block(50, 1, 23, "composter")
    s.block(49, 1, 23, "crafting_table")
    s.box(36, 1, 20, 36, 2, 24, "barrel", facing="east")
    for x in (38, 47):
        downlight(s, x, 23, 8, 4)
    s.box(36, 5, 20, 50, 5, 20, WOOD, axis="x")
    downlight(s, 42, 20, 5, 3)
    s.box(37, 1, 14, 39, 2, 15, "hay_block")
    s.block(47, 1, 15, "barrel", facing="up")


def rail_terminal(s):
    s.box(2, 0, 3, 60, 0, 36, "smooth_stone")
    # The brick booking hall closes the west end of the shed. Its public side entrance meets the parcel gate.
    room(s, 4, 9, 15, 34, 7, "bricks", "stone_bricks")
    for z in (9, 15, 23, 29, 34):
        s.box(3, 1, z, 3, 7, z, STONE)
        s.block(2, 1, z, "polished_andesite_stairs", facing="east")
    for z in (12, 28):
        window(s, 4, z, z + 2, False, 1, 5)
    s.box(4, 1, 19, 4, 4, 23, "air")
    s.box(15, 1, 18, 15, 4, 23, "air")
    s.box(8, 1, 9, 11, 3, 9, "air")
    s.box(5, 1, 26, 7, 1, 31, "spruce_stairs", facing="east")
    s.box(9, 1, 13, 13, 1, 13, WOOD, axis="x")
    s.block(11, 2, 13, "lectern", facing="south")
    s.box(6, 2, 34, 12, 5, 34, "glass_pane", east="true", west="true")
    # The rails run lengthwise, with opposing platforms, two freight wagons and a raised monitor roof.
    for z in (18, 25):
        s.box(16, 0, z - 1, 58, 0, z + 1, "gravel")
        for x in range(17, 59):
            if x % 3 == 0:
                s.box(x, 0, z - 1, x, 0, z + 1, WOOD, axis="z")
            s.block(x, 1, z, "rail", shape="east_west")
        a = 23 if z == 18 else 40
        for x in (a + 1, a + 9):
            s.box(x, 1, z - 1, x, 1, z + 1, "polished_blackstone")
        s.box(a, 2, z - 1, a + 10, 2, z + 1, "iron_block")
        shell = "red_terracotta" if z == 18 else "gray_concrete"
        s.box(a, 3, z - 1, a + 10, 5, z + 1, shell)
        for x in (a, a + 3, a + 7, a + 10):
            for side in (z - 2, z + 2):
                s.box(x, 3, side, x, 5, side, "andesite_wall")
        s.box(a, 6, z - 1, a + 10, 6, z + 1, "deepslate_tile_slab", type="bottom")
    for z in (12, 30):
        s.box(16, 1, z, 59, 1, z + 2, "smooth_stone")
        s.box(16, 1, z + 2 if z == 12 else z, 59, 1, z + 2 if z == 12 else z, "yellow_terracotta")
        for x in (17, 26, 35, 44, 53, 59):
            s.box(x, 2, z + 1, x, 7, z + 1, WOOD, axis="y")
            s.block(x, 6, z, "spruce_stairs", half="top", facing="south")
        s.box(15, 7, z + 1, 60, 7, z + 1, WOOD, axis="x")
        s.box(18, 1, z - 1, 21, 1, z - 1, "stone_stairs", facing="south")
    for z in range(8, 36):
        y = 8 + min(z - 8, 35 - z) // 3
        s.box(3, y, z, 60, y, z, "deepslate_tile_slab", type="top")
        for x in (4, 59):
            s.box(x, 7, z, x, y - 1, z, "bricks")
    s.box(4, 1, 19, 4, 4, 23, "air")
    s.box(4, 5, 19, 4, 7, 23, "glass_pane", north="true", south="true")
    # Project the booking hall's window arch and trim around the western end door.
    for z in (16, 26):
        s.box(3, 1, z, 3, 6, z, STONE)
        s.block(2, 1, z, "stone_brick_stairs", facing="east")
        downlight(s, 3, z + 1, 6, 4)
    s.box(3, 7, 17, 3, 7, 25, STONE)
    s.box(4, 7, 19, 4, 9, 23, "glass_pane", north="true", south="true")
    s.box(3, 9, 19, 3, 9, 23, "polished_andesite_slab", type="bottom")
    for x in (20, 31, 48):
        s.box(x, 2, 31, x + 2, 2, 31, "spruce_stairs", facing="south")
        s.block(x, 3, 32, "spruce_trapdoor", open="true", facing="north")
    for z in (19, 24):
        s.box(7, 12, z, 57, 13, z, "glass_pane", east="true", west="true")
    s.box(6, 14, 18, 58, 14, 25, "deepslate_tile_slab", type="top")
    for x in (10, 22, 34, 46, 56):
        s.box(x, 8, 10, x, 8, 33, WOOD, axis="z")
        for z in (14, 28):
            downlight(s, x, z, 8, 5)
    for x, z in ((10, 19), (13, 23), (40, 7), (49, 7), (56, 7)):
        roof = 7 if x < 16 else 5
        downlight(s, x, z, roof, 3)
        s.block(x, roof, z, "stripped_spruce_log", axis="x")
    for x in (19, 31, 50):
        s.block(x, 7, 30, WOOD, axis="z")
        downlight(s, x, 30, 7, 4)
    # Store rooms along the public frontage leave the radio objective and gate approach clear.
    room(s, 37, 4, 58, 10, 4, "bricks", "polished_andesite")
    for x in (41, 49, 55):
        s.box(x, 1, 4, x + 1, 3, 4, "air")
        s.block(x, 1, 8, "barrel", facing="north")
        s.block(x + 1, 2, 8, "lantern")
    s.box(36, 5, 3, 59, 5, 11, "stone_brick_slab", type="top")
    for z in (10, 33):
        for x in (7, 12):
            downlight(s, x, z, 8, 4)
    s.block(58, 6, 6, "bricks")
    s.box(57, 6, 6, 58, 12, 7, "bricks")


def tank(s, x, z, radius, height):
    rim = set()
    for dx in range(-radius, radius + 1):
        for dz in range(-radius, radius + 1):
            distance = dx * dx + dz * dz
            if distance > radius * radius:
                continue
            edge = distance >= (radius - 1) * (radius - 1)
            s.block(x + dx, height, z + dz, "smooth_stone")
            if edge:
                s.box(x + dx, 1, z + dz, x + dx, height - 1, z + dz, "light_gray_concrete")
                for y in (1, height // 2, height - 1):
                    s.block(x + dx, y, z + dz, STONE)
                # Include diagonal bends in the ring so posts never hang disconnected.
                if any(
                    (dx + vx) ** 2 + (dz + vz) ** 2 > radius**2
                    for vx, vz in ((0, 1), (0, -1), (1, 0), (-1, 0), (1, 1), (1, -1), (-1, 1), (-1, -1))
                ):
                    rim.add((dx, dz))
                if dx == 0 or dz == 0 or abs(dx) == abs(dz):
                    for y in range(2, height):
                        s.block(x + dx, y, z + dz, "smooth_stone")
            else:
                s.box(x + dx, 1, z + dz, x + dx, height - 1, z + dz, STONE)
    for dx, dz in rim:
        links = {
            direction: "true"
            for direction, nx, nz in (("east", 1, 0), ("west", -1, 0), ("south", 0, 1), ("north", 0, -1))
            if (dx + nx, dz + nz) in rim
        }
        s.block(x + dx, height + 1, z + dz, "spruce_fence", **links)
    s.box(x, height + 1, z, x + 1, height + 1, z + 1, "weathered_cut_copper_slab", type="bottom")
    for y in range(1, height + 1):
        s.block(x + radius + 1, y, z, "ladder", facing="east")
    s.box(x + radius - 1, height + 1, z, x + radius, height + 1, z, "air")
    for pz in (-radius, radius):
        s.block(x, height + 2, z + pz, "lantern")


def tank_farm(s):
    s.box(1, 0, 1, 44, 0, 33, "polished_andesite")
    for center in ((12, 15, 6, 10), (32, 18, 8, 14), (19, 27, 4, 7)):
        tank(s, *center)
    for a, b, z, y in ((12, 32, 7, 4), (15, 32, 23, 6)):
        s.box(a, y, z, b, y, z, "weathered_cut_copper")
        for x in range(a, b + 1, 4):
            s.box(x, 1, z, x, y - 1, z, "andesite_wall")
            s.block(x, y, z, "cut_copper")
        for x in (a, b):
            s.box(x, y, z, x, y, z + 3, "weathered_cut_copper")
    s.box(18, 7, 23, 26, 7, 24, "copper_grate")
    s.box(18, 8, 23, 26, 8, 23, "iron_bars", east="true", west="true")
    s.box(26, 1, 24, 26, 7, 24, "polished_andesite")
    s.box(26, 1, 25, 26, 7, 25, "ladder", facing="south")
    for z in (2, 32):
        s.box(2, 1, z, 43, 3, z, BASE)
        s.box(2, 4, z, 43, 4, z, "polished_andesite_slab", type="top")
        for x in range(3, 44, 6):
            s.box(x, 1, z - 1, x, 4, z, STONE)
            s.block(x, 3, z - 1, "lantern", hanging="true")
    for x in (2, 43):
        s.box(x, 1, 3, x, 2, 31, BASE)
        s.box(x, 3, 3, x, 3, 31, "iron_bars", north="true", south="true")
    for x, z in ((12, 8), (23, 23), (32, 8)):
        s.box(x - 1, 1, z - 1, x + 1, 1, z + 1, "stone_bricks")
        s.block(x, 2, z, "waxed_exposed_copper_bulb", lit="true")
        s.block(x, 3, z, "redstone_wire")
        s.block(x + 1, 2, z, "lever", facing="east", face="wall")
    for x, z in ((19, 11), (23, 15), (18, 21), (38, 27)):
        s.block(x, 0, z, "ochre_froglight")
        s.block(x, 1, z, "iron_trapdoor", half="bottom")
    for x, z in ((21, 10), (40, 15), (24, 20)):
        s.box(x, 1, z, x, 4, z, "andesite_wall")
        s.block(x, 5, z, "sea_lantern")
        s.block(x, 6, z, "polished_andesite_slab", type="bottom")
    # Front control rooms share an open gate passage and a shallow copper canopy.
    for a, b in ((3, 20), (26, 42)):
        room(s, a, 3, b, 7, 4, "light_gray_concrete", "smooth_stone")
        for x in range(a + 2, b - 2, 6):
            window(s, x, 3, x + 2, True, 1, 3)
            s.box(x, 2, 2, x + 2, 3, 2, "glass_pane", east="true", west="true")
            s.box(x, 4, 1, x + 2, 4, 1, "waxed_weathered_cut_copper_slab", type="bottom")
        s.block(a + 3, 1, 5, "lectern", facing="north")
        s.block(a + 4, 4, 6, "chain")
        downlight(s, a + 4, 6, 4, 3)
        s.block(b - 3, 3, 5, "lantern", hanging="true")
        s.block(b - 3, 4, 5, "chain")
        s.box(a, 5, 2, b, 5, 8, "stone_brick_slab", type="bottom")
        s.box(a + 2, 1, 7, a + 3, 3, 7, "air")
        s.box(a + 5, 1, 6, b - 1, 1, 6, WOOD, axis="x")
        s.block(b - 2, 2, 6, "lantern")
    s.box(21, 1, 1, 25, 4, 3, "air")
    s.box(20, 5, 1, 26, 5, 4, "exposed_cut_copper_slab", type="bottom")
    for x in (20, 26):
        s.block(x, 3, 1, "lantern", hanging="true")
        s.block(x, 4, 1, "cut_copper")
    for x in (11, 25, 37):
        s.block(x, 0, 28, "ochre_froglight")


def utilities(s):
    s.box(1, 0, 1, 36, 0, 28, "polished_andesite")
    walls(s, 1, 36, 1, 28, 1, BASE)
    for z in (1, 28):
        s.box(1, 2, z, 36, 3, z, "iron_bars", east="true", west="true")
    for x in (1, 36):
        s.box(x, 2, 2, x, 3, 27, "iron_bars", north="true", south="true")
    for x in (1, 8, 15, 23, 30, 36):
        for z in (1, 28):
            s.box(x, 1, z, x, 3, z, STONE)
            s.block(x, 4, z, "lantern")
    s.box(17, 1, 1, 21, 3, 1, "air")
    room(s, 4, 7, 18, 24, 6, BASE, "smooth_stone")
    s.box(9, 1, 7, 12, 3, 7, "air")
    paired_doors(s, 10, 0, 7, "dark_oak")
    for x in (4, 8, 13, 18):
        s.box(x, 1, 6, x, 6, 6, STONE)
        s.block(x, 1, 5, "stone_brick_stairs", facing="south")
    for x in (5, 14):
        window(s, x, 7, x + 2, True, 1, 4)
    for x in (4, 18):
        for z in (8, 15, 23):
            s.box(x, 1, z, x, 6, z, STONE)
        window(s, x, 10, 13, False, 1, 4)
        window(s, x, 17, 21, False, 1, 4)
    pitched_roof(s, 4, 18, 7, 24, 7, BASE, boards=TILE, stairs="deepslate_tile_stairs", slab="deepslate_tile_slab")
    for z in (12, 18):
        s.box(8, 1, z, 13, 1, z + 1, STONE)
        s.block(9, 2, z, "lectern", facing="south")
        s.block(12, 2, z, "lantern")
        s.block(10, 1, z, "sea_lantern")
        downlight(s, 11, z, 9, 5)
    s.box(5, 1, 23, 16, 2, 23, "barrel", facing="north")
    for x in (23, 31):
        s.box(x - 2, 1, 11, x + 2, 1, 17, BASE)
        s.box(x - 1, 2, 12, x + 1, 6, 16, STONE)
        for z in (12, 14, 16):
            for edge in (x - 2, x + 2):
                s.box(edge, 3, z, edge, 6, z, "andesite_wall")
        s.box(x - 2, 7, 11, x + 2, 7, 17, "polished_andesite_slab", type="bottom")
        s.box(x - 1, 8, 12, x + 1, 8, 16, "chiseled_stone_bricks")
        s.box(x, 9, 13, x, 10, 15, "iron_bars", north="true", south="true")
        s.block(x, 11, 14, "lightning_rod", facing="up")
        s.box(x, 1, 9, x, 1, 11, "exposed_cut_copper")
        s.block(x, 2, 11, "copper_bulb", lit="true")
    for x, z in ((19, 8), (27, 16)):
        s.block(x, 0, z, "ochre_froglight")
        s.block(x, 1, z, "iron_trapdoor", half="bottom")
    s.box(23, 1, 9, 31, 1, 9, "exposed_cut_copper")
    s.box(17, 0, 4, 20, 0, 24, "stone_bricks")
    s.block(18, 0, 7, "ochre_froglight")
    s.block(15, 2, 23, "lantern")


def trader_camp(s):
    c = 6
    s.box(1, 0, 2, 11, 0, 10, BASE)
    s.box(2, 0, 3, 10, 0, 9, "spruce_planks")
    for x in (1, 11):
        for z in (2, 6, 10):
            s.block(x, 1, z, BASE)
            s.box(x, 2, z, x, 4, z, WOOD, axis="y")
    for z in range(2, 11):
        for x in range(1, 12):
            h = 4 + min(x - 1, 11 - x)
            cloth = "green_wool" if ((z - 2) // 2 + min(x - 1, 11 - x) // 2) % 2 == 0 else "white_wool"
            s.block(x, h, z, cloth)
            if z in (2, 10):
                s.block(x, h, z - 1, "spruce_stairs", facing="east" if x < c else "west")
    s.box(c, 10, 2, c, 10, 10, "spruce_fence", north="true", south="true")
    s.box(2, 1, 10, 10, 4, 10, "green_wool")
    s.box(5, 1, 10, 6, 4, 10, "white_wool")
    for x in (1, 11):
        s.box(x, 1, 3, x, 2, 9, "spruce_planks")
    s.box(2, 1, 5, 5, 1, 5, WOOD, axis="x")
    s.box(2, 1, 4, 5, 1, 4, "oak_trapdoor", open="true", facing="north")
    s.block(3, 2, 5, "lantern")
    s.box(2, 1, 8, 3, 2, 9, "barrel", facing="east")
    s.box(4, 1, 9, 7, 1, 9, WOOD, axis="x")
    for x, color in ((4, "red_wool"), (5, "yellow_wool"), (6, "blue_wool")):
        s.block(x, 2, 9, color)
    s.box(9, 1, 8, 10, 2, 9, "barrel", facing="north")
    s.block(10, 1, 6, "crafting_table")
    s.block(9, 3, 9, "lantern")
    for x in (2, 10):
        s.box(x, 4, 2, x, 4, 3, WOOD, axis="z")
        downlight(s, x, 2, 4, 3)
    for x, color in ((5, "green_carpet"), (6, "white_carpet"), (7, "green_carpet")):
        s.block(x, 1, 2, color)


PARCELS = {
    "service_row": ((48, 14, 32), service_row),
    "motor_pool": ((48, 14, 33), motor_pool),
    "allotments": ((58, 17, 36), allotments),
    "distribution": ((76, 15, 51), distribution),
    "rail_terminal": ((63, 16, 40), rail_terminal),
    "tank_farm": ((46, 17, 35), tank_farm),
    "security_yard": ((66, 17, 46), security_yard),
    "utilities": ((38, 17, 30), utilities),
    "trader_camp": ((13, 12, 11), trader_camp),
}

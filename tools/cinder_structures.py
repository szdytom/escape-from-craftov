"""Architecture for the Cinder Reach structure templates."""

from itertools import pairwise

from cargo_structures import extraction_controls, hanging_lantern, paired_doors, walls

BRICK = "polished_blackstone_bricks"
TRIM = "chiseled_polished_blackstone"
BASALT = "polished_basalt"
RED = "red_nether_bricks"


def soul_lantern(s, x, y, z, hanging=False):
    s.block(x, y, z, "soul_lantern", hanging="true" if hanging else "false", waterlogged="false")


def raised_threshold(s, width, depth, floor, stair, span):
    """One full rise from the road to the plinth, with a level landing inside."""
    c, right, rear = width // 2, width - 1, depth - 1
    s.box(1, 0, 2, right - 1, 1, rear, BRICK)
    s.box(2, 1, 3, right - 2, 1, rear - 1, floor)
    s.box(c - span, 0, 0, c + span, 0, 1, "polished_blackstone")
    s.box(c - span, 1, 1, c + span, 1, 1, stair, facing="south")
    s.box(c - span, 1, 2, c + span, 1, 3, floor)


def ember_gate(s, width, depth):
    # Broad single-storey muster hall. The entry and the paved assembly square share one axis.
    c, right, rear = width // 2, width - 1, depth - 1
    raised_threshold(s, width, depth, "smooth_stone", "stone_stairs", 3)
    for z in (3, rear - 1):
        s.box(2, 2, z, right - 2, 6, z, "nether_bricks")
        for x in (2, c - 4, c + 4, right - 2):
            s.box(x, 1, z - 1, x, 7, z, BRICK)
            s.block(x, 1, z - 2, "polished_blackstone_brick_stairs", facing="south")
            s.block(x, 5, z - 1, BASALT)
        for x in (c - 6, c + 6):
            s.box(x, 3, z, x + 1, 4, z, "shroomlight")
            s.box(x, 2, z - 1, x + 1, 2, z - 1, "crimson_trapdoor", facing="north", open="true")
            s.box(x, 5, z - 1, x + 1, 5, z - 1, "nether_brick_slab", type="top")
    for wall, outer in ((2, 1), (right - 2, right - 1)):
        s.box(wall, 2, 4, wall, 6, rear - 2, "nether_bricks")
        for z in (4, 9, rear - 1):
            s.box(outer, 1, z, outer, 6, z + 1, BRICK)
            s.box(outer, 1, z, outer, 2, z + 1, "polished_blackstone")
            s.box(outer, 6, z, outer, 6, z + 1, TRIM)
        for z in (6, 11):
            s.box(wall, 3, z, wall, 4, z + 1, "shroomlight")
            s.box(outer, 2, z, outer, 2, z + 1, "nether_brick_slab", type="top")
            s.box(outer, 5, z, outer, 5, z + 1, "nether_brick_slab", type="bottom")
    s.box(c - 3, 2, 3, c + 3, 5, 3, "air")
    for x, face in ((c - 3, "west"), (c + 3, "east")):
        s.block(x, 5, 3, "polished_blackstone_brick_stairs", half="top", facing=face)
        soul_lantern(s, x, 5, 2, hanging=True)
    s.box(c - 3, 6, 2, c + 3, 6, 3, "nether_bricks")
    # The roof steps inwards in three dark courses. The crimson fascia remains visible below it.
    s.box(1, 6, 2, right - 1, 6, rear, RED)
    s.box(0, 7, 1, right, 7, rear, "nether_brick_slab", type="bottom")
    s.box(2, 7, 3, right - 2, 7, rear - 1, "nether_bricks")
    s.box(2, 8, 3, right - 2, 8, rear - 1, "nether_brick_slab", type="bottom")
    s.box(4, 8, 5, right - 4, 8, rear - 3, "nether_bricks")
    s.box(4, 9, 5, right - 4, 9, rear - 3, "nether_brick_slab", type="bottom")
    # A continuous low rack, with the searchable starting crate in its first bay.
    s.box(3, 2, 5, 4, 2, rear - 3, "dark_oak_planks")
    for z in (7, 9, 11, 13):
        s.block(3, 3, z, "chest", facing="east", type="single")
    s.box(right - 4, 2, 6, right - 3, 2, rear - 3, "crimson_planks")
    s.box(right - 4, 3, 6, right - 4, 3, rear - 3, "polished_blackstone_slab", type="bottom")
    s.block(right - 3, 3, 8, "lectern", facing="west")
    s.block(right - 3, 3, rear - 3, "lantern")
    for x in (c - 3, c + 3):
        for z in (6, rear - 3):
            s.block(x, 5, z, "lantern", hanging="true")
    # The back wall continues the check-in desk with a recessed, illuminated duty board.
    s.box(c - 2, 2, rear - 2, c + 2, 2, rear - 2, "dark_oak_planks")
    s.box(c - 2, 3, rear - 1, c + 2, 4, rear - 1, "stripped_spruce_log", axis="x")
    for x in (c - 2, c + 2):
        s.block(x, 4, rear - 1, "shroomlight")
        s.block(x, 4, rear - 2, "oak_trapdoor", facing="north", open="true")
    s.block(c, 3, rear - 2, "lectern", facing="north")
    return [(4, 3, 5)]


def ash_lift(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 1
    raised_threshold(s, width, depth, "warped_planks", "warped_stairs", 2)
    for x, outer in ((2, 1), (right - 2, right - 1)):
        # Tall red window surrounds sit behind paired black corner pilasters.
        s.box(x, 2, 4, x, 11, rear - 1, "nether_bricks")
        for z in (4, 9, rear - 1):
            s.box(outer, 1, z, outer, 11, z, BASALT)
            s.box(outer - 1, 1, z, outer + 1, 2, z, BRICK)
            s.box(outer - 1, 10, z, outer + 1, 10, z, BRICK)
        for z in (6, 11):
            s.box(x, 3, z - 1, x, 9, z + 2, RED)
            for y in (3, 7):
                s.box(x, y, z, x, y + 1, z + 1, "cyan_stained_glass_pane", north="true", south="true")
                s.box(outer, y - 1, z, outer, y - 1, z + 1, "polished_blackstone_brick_slab", type="top")
    s.box(2, 2, rear - 1, right - 2, 11, rear - 1, "nether_bricks")
    s.box(c - 2, 3, rear - 1, c + 2, 9, rear - 1, "crimson_planks")
    for x, outer in ((c - 3, c - 4), (c + 3, c + 4)):
        s.box(x, 2, 4, x, 11, 5, BRICK)
        s.box(outer, 2, 4, outer, 9, 4, RED)
        s.box(min(x, outer), 1, 2, max(x, outer), 3, 3, BRICK)
        s.block(x, 9, 3, "polished_blackstone_brick_stairs", half="top", facing="south")
        s.box(x, 5, 2, x, 10, 2, "chain")
        soul_lantern(s, x, 4, 2, hanging=True)
        s.block(x, 11, 2, TRIM)
    s.box(c - 2, 9, 4, c + 2, 10, 4, BRICK)
    s.box(c - 2, 5, 4, c + 2, 8, 4, "light_gray_stained_glass")
    s.box(c - 2, 2, 4, c + 2, 4, 4, "air")
    # Open-bottom lift cage. Guides flank the tray, with a walk-in opening at the front.
    for x in (c - 2, c + 2):
        s.box(x, 2, 8, x, 2, 12, "cut_copper")
        s.box(x, 3, 8, x, 6, 12, "glass_pane", north="true", south="true")
        for z in (8, 12):
            s.box(x, 3, z, x, 10, z, "chain")
            s.block(x, 11, z, "stripped_dark_oak_log", axis="x")
    s.box(c - 1, 1, 8, c + 1, 1, 12, "smooth_stone")
    s.box(c - 1, 2, 12, c + 1, 2, 12, "cut_copper")
    s.box(c - 1, 3, 12, c + 1, 6, 12, "glass_pane", east="true", west="true")
    for z in (6, 10, rear - 2):
        s.block(3, 2, z, "barrel", facing="east")
        if z == 10:
            s.block(3, 3, z, "lantern")
        else:
            s.block(3, 3, z, "barrel", facing="east")
    s.block(right - 3, 2, rear - 2, "crafting_table")
    # Stepped gable, exposed transverse shaft and perforated copper sheave.
    for band in range(4):
        for x in {band, right - band}:
            s.box(x, 11 + band, 2, x, 11 + band, rear, BRICK)
            s.box(x, 11 + band, 1, x, 11 + band, 2, RED)
    s.box(1, 11, 3, right - 1, 11, rear, "nether_bricks")
    s.box(4, 15, 2, right - 4, 15, rear, BRICK)
    s.box(c - 4, 12, 3, c + 4, 12, 3, "stripped_spruce_log", axis="x")
    s.box(c - 4, 12, 2, c + 4, 12, 2, "stripped_spruce_log", axis="x")
    for x in (c - 4, c + 4):
        s.block(x, 12, 1, "barrel", facing="north")
    for dx, dy in ((-1, -1), (0, -2), (1, -1), (-2, 0), (2, 0), (-1, 1), (0, 2), (1, 1)):
        s.block(c + dx, 13 + dy, 1, "stripped_oak_log", axis="z")
    s.block(c, 13, 1, "stripped_dark_oak_log", axis="z")
    s.block(c, 13, 0, "oak_trapdoor", facing="north", open="true")
    for x in (c - 2, c + 2):
        s.block(x, 1, 3, "ochre_froglight", axis="y")
        s.block(x, 5, 5, "lantern", hanging="true")
        s.box(x, 6, 5, x, 8, 5, "chain")
    # Two low red kerbs transition from the warped stair to the bases of the piers.
    for x in (c - 3, c + 3):
        s.block(x, 1, 1, "red_nether_brick_stairs", facing="south")
        s.block(x, 2, 2, "red_nether_brick_slab", type="bottom")
    for x in (3, right - 3):
        for z in (5, rear - 3):
            s.block(x, 6, z, "chain")
            s.box(x, 7, z, x, 10, z, "chain")
            hanging_lantern(s, x, 5, z)


def iron_sluice(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 1
    raised_threshold(s, width, depth, "warped_planks", "polished_blackstone_brick_stairs", 3)
    for wall, outer, face in ((2, 1, "east"), (right - 2, right - 1, "west")):
        s.box(wall, 2, 4, wall, 8, rear - 1, "nether_bricks")
        s.box(wall, 6, 5, wall, 6, rear - 2, "cyan_stained_glass_pane", north="true", south="true")
        for z in (4, 9, 14, rear - 1):
            s.box(outer, 1, z, outer, 8, z + 1, BRICK)
            toe = outer + (-1 if outer == 1 else 1)
            s.box(toe, 1, z, toe, 3, z + 1, BRICK)
            s.box(toe, 4, z, toe, 4, z + 1, "polished_blackstone_brick_stairs", facing=face)
            s.box(outer, 5, z, outer, 5, z + 1, "polished_blackstone_brick_stairs", facing=face)
        for y in (5, 7):
            s.box(outer, y, 4, outer, y, rear, "polished_blackstone_brick_slab", type="top")
    s.box(2, 2, rear - 1, right - 2, 8, rear - 1, BRICK)
    s.box(2, 2, 4, right - 2, 9, 4, BRICK)
    s.box(c - 3, 2, 4, c + 3, 7, 4, "iron_bars", east="true", west="true")
    s.box(c - 1, 2, 4, c + 1, 5, 4, "air")
    for x in (c - 5, c + 5):
        s.box(x, 1, 2, x, 7, 3, BRICK)
        s.box(x, 3, 2, x, 6, 2, "crying_obsidian")
        s.block(x, 7, 1, "polished_blackstone_brick_stairs", facing="south", half="top")
        s.block(x, 6, 1, "chain")
        soul_lantern(s, x, 5, 1, hanging=True)
        s.block(x, 2, 1, TRIM)
        soul_lantern(s, x, 3, 1)
    s.box(c - 3, 8, 3, c + 3, 8, 3, BRICK)
    s.block(c, 8, 2, TRIM)
    # Lined side conduits: set the channel into stone, then guard the open top with grates.
    for x in (4, right - 4):
        s.box(x - 1, 2, 6, x + 1, 2, rear - 4, "polished_blackstone")
        s.box(x, 2, 6, x, 2, rear - 4, "lava", level="0")
        s.box(x, 3, 6, x, 3, rear - 4, "iron_trapdoor", half="bottom", open="false")
        for z in range(7, rear - 4, 3):
            s.box(x, 3, z, x, 3, z + 1, "orange_stained_glass")
        for z in (7, 12, rear - 4):
            s.block(x - 1, 3, z, "polished_blackstone_brick_slab", type="bottom")
            s.block(x + 1, 3, z, "polished_blackstone_brick_slab", type="bottom")
        # End caps contain the source blocks on the platform.
        for z in (5, rear - 3):
            s.box(x - 1, 2, z, x + 1, 2, z, BRICK)
        s.block(x, 2, rear - 2, "barrel", facing="north")
    s.box(3, 2, rear - 1, right - 3, 5, rear - 1, "nether_bricks")
    for x in (3, c, right - 3):
        s.box(x, 2, rear - 2, x, 7, rear - 2, BRICK)
        s.block(x, 5, rear - 3, "chiseled_polished_blackstone")
        s.block(x, 4, rear - 3, "soul_lantern", hanging="true")
    s.box(c + 1, 2, rear - 2, c + 3, 2, rear - 2, "crafting_table")
    s.box(c + 1, 4, rear - 2, c + 3, 4, rear - 2, "oak_trapdoor", half="top")
    s.box(4, 2, rear - 2, 5, 3, rear - 2, "barrel", facing="north")
    s.box(1, 9, 3, right - 1, 9, rear, BRICK)
    s.box(2, 10, 4, right - 2, 10, rear - 1, "polished_blackstone_brick_slab", type="bottom")
    for x in (4, right - 4):
        s.box(x, 10, 5, x, 10, rear - 2, BRICK)
    s.box(c - 2, 10, 9, c + 2, 10, 13, BRICK)
    s.box(c - 1, 11, 10, c + 1, 11, 12, "warped_trapdoor", open="false", half="top")
    for x in (c - 1, c + 1):
        for z in (10, 12):
            soul_lantern(s, x, 11, z)
    s.box(c - 2, 12, 9, c + 2, 12, 13, "polished_blackstone_brick_slab", type="bottom")
    for x in (4, right - 4):
        for z in (6, rear - 2):
            s.box(x, 7, z, x, 8, z, "chain")
            hanging_lantern(s, x, 6, z)


TERMINALS = {"gate": ember_gate, "lift": ash_lift, "sluice": iron_sluice}


def terminal_controls(design, width, depth):
    if design == "lift":
        return width - 4, 1, 8
    return width // 2, 1, depth // 2


def terminal(s, role, design, width, depth):
    loot = TERMINALS[design](s, width, depth)
    if role == "EXIT":
        extraction_controls(s, *terminal_controls(design, width, depth))
    return loot or []


def recessed_windows(s, x, front, rear, glass, trim):
    outer = x - 1 if x < s.size[0] // 2 else x + 1
    s.box(x, 2, front, x, 4, rear, glass, north="true", south="true")
    for y, half in ((1, "top"), (5, "bottom")):
        s.box(outer, y, front, outer, y, rear, trim, type=half)


def stone_pier(s, x, z, height, shaft=BASALT):
    """Buttress with a square foot, a narrower shaft, and a bracketed head."""
    face = "east" if x < s.size[0] // 2 else "west"
    outer = x - 1 if face == "east" else x + 1
    s.box(x, 1, z, x, height, z, shaft)
    s.box(min(x, outer), 1, z, max(x, outer), 1, z, BRICK)
    s.block(outer, 2, z, "polished_blackstone_brick_stairs", facing=face)
    s.block(outer, height - 1, z, "polished_blackstone_brick_stairs", facing=face, half="top")
    s.block(outer, height, z, TRIM)


def pendant(s, x, roof, z, lamp_y, soul=False):
    s.box(x, lamp_y + 1, z, x, roof - 1, z, "chain")
    if soul:
        soul_lantern(s, x, lamp_y, z, hanging=True)
    else:
        hanging_lantern(s, x, lamp_y, z)


def spore_station(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    s.box(1, 0, 2, right - 1, 0, rear + 1, BRICK)
    s.box(c - 1, 0, 0, c + 1, 0, rear, "stone_bricks")
    walls(s, 2, right - 2, 3, rear, 4, BRICK)
    s.box(c - 2, 1, 3, c + 2, 4, 3, "air")
    for wall, post in ((2, 1), (right - 2, right - 1)):
        for a, b in ((4, 9), (11, rear - 1)):
            recessed_windows(s, wall, a, b, "glass_pane", "warped_slab")
        for z in (3, 10, rear):
            stone_pier(s, post, z, 6)
            pendant(s, post, 5, z - 1, 3, True)
        # Each glazed bed has its own substrate and tending strip down the main aisle.
        left = 3 if wall == 2 else c + 3
        end = c - 3 if wall == 2 else right - 3
        soil, root, fungus = (
            ("crimson_nylium", "crimson_roots", "crimson_fungus")
            if wall == 2
            else ("warped_nylium", "warped_roots", "warped_fungus")
        )
        for a, b in ((6, 9), (12, rear - 5)):
            s.box(left, 0, a, end, 0, b, soil)
            for x in range(left, end + 1):
                for z in range(a, b + 1):
                    if (x + z) % 3 != 1:
                        s.block(x, 1, z, fungus if (x + 2 * z) % 4 == 1 else root)
            edge = end + 1 if wall == 2 else left - 1
            s.box(edge, 1, a, edge, 1, b, "polished_blackstone_brick_slab", type="bottom")
    for l, r in ((2, c - 3), (c + 3, right - 2)):
        s.box(l, 2, 3, r, 4, 3, "glass_pane", east="true", west="true")
        s.box(l, 1, 2, r, 1, 2, "warped_trapdoor", facing="north", open="true")
    for x in (c - 3, c + 3):
        s.box(x, 1, 2, x, 5, 2, BASALT)
        pendant(s, x, 5, 1, 3, True)
    paired_doors(s, c - 1, 0, 3, "warped")
    for y, inset, block in ((5, 0, "warped_planks"), (6, 0, BRICK), (7, 2, BRICK)):
        s.box(inset, y, 2 + inset, right - inset, y, rear + 1 - inset, block)
    # Open a real shaft under the clerestory and cap it with a separate overhanging roof.
    s.box(c - 3, 5, 7, c + 3, 7, rear - 4, "air")
    walls_at(s, c - 4, c + 4, 6, rear - 3, 8, 9, "glass")
    for x in (c - 4, c + 4):
        for z in (6, rear - 3):
            s.box(x, 7, z, x, 9, z, BRICK)
    s.box(c - 5, 10, 5, c + 5, 10, rear - 2, "warped_planks")
    s.box(c - 5, 11, 5, c + 5, 11, rear - 2, "polished_blackstone_brick_slab", type="bottom")
    s.box(c - 2, 1, rear - 2, c + 2, 1, rear - 2, "stripped_spruce_log", axis="x")
    s.block(c, 2, rear - 2, "potted_warped_fungus")
    for x in (3, right - 3):
        s.box(x, 1, rear - 1, x, 2, rear - 1, "barrel", facing="north")
        pendant(s, x + (1 if x < c else -1), 5, rear - 3, 3)
    for x in (c - 3, c + 3):
        for z in (5, 11):
            s.block(x, 0, z, "shroomlight")
            s.block(x, 1, z, "warped_trapdoor", half="bottom")
    return [(3, 1, rear - 3), (right - 3, 1, rear - 3)]


def walls_at(s, left, right, front, rear, bottom, top, material):
    for x in (left, right):
        s.box(x, bottom, front, x, top, rear, material)
    for z in (front, rear):
        s.box(left, bottom, z, right, top, z, material)


def cinder_shrine(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    s.box(1, 0, 2, right - 1, 0, rear, "red_nether_bricks")
    s.box(c - 1, 0, 0, c + 1, 0, rear - 2, "nether_bricks")
    walls(s, 2, right - 2, 3, rear, 6, "nether_bricks")
    s.box(c - 2, 1, 3, c + 2, 4, 3, "air")
    for x in (c - 3, c + 3):
        s.box(x, 1, 2, x, 5, 2, RED)
        s.block(x, 5, 1, "nether_brick_stairs", facing="south", half="top")
        pendant(s, x, 5, 1, 3, True)
    for x in (2, right - 2):
        for z in (3, 8, 13, rear):
            stone_pier(s, x + (-1 if x < c else 1), z, 7)
        for z in (5, 10, 15):
            s.box(x, 2, z, x, 4, z + 1, "red_stained_glass_pane", north="true", south="true")
            s.block(x, 1, z, "shroomlight")
    for x in (3, right - 3):
        s.box(x, 2, 3, x, 4, 3, "red_stained_glass")
        s.block(x, 2, 3, "shroomlight")
    for y, inset, mat in ((6, 0, "nether_bricks"), (7, 1, RED), (8, 3, "nether_bricks"), (9, 4, RED)):
        s.box(inset, y, 2 + inset, right - inset, y, rear + 1 - inset, mat)
    # Continuous clerestory with staggered brick mullions and its own deep cornice.
    walls_at(s, 4, right - 4, 6, rear - 3, 10, 10, "shroomlight")
    for x in range(4, right - 3, 3):
        for z in (6, rear - 3):
            s.block(x, 10, z, RED)
    for x in (4, right - 4):
        for z in range(6, rear - 2, 3):
            s.block(x, 10, z, RED)
    s.box(3, 11, 5, right - 3, 11, rear - 2, "nether_bricks")
    for x in (c - 2, c, c + 2):
        s.block(x, 12, depth // 2, "crying_obsidian")
    s.block(c, 13, depth // 2, "shroomlight")
    for x in (c - 4, c + 4):
        for z in (7, rear - 4):
            s.box(x, 1, z, x, 5, z, "quartz_pillar")
            s.block(x, 5, z - 1, "quartz_stairs", half="top", facing="south")
            soul_lantern(s, x, 4, z - 1, hanging=True)
    s.box(c - 2, 1, rear - 3, c + 2, 1, rear - 1, "nether_bricks")
    s.box(c - 1, 2, rear - 2, c + 1, 2, rear - 1, "crying_obsidian")
    s.block(c, 3, rear - 2, "soul_campfire", lit="true")
    for x in (c - 2, c + 2):
        s.box(x, 3, rear, x, 4, rear, "shroomlight")
    for x in (3, right - 3):
        s.block(x, 1, rear - 2, "brewing_stand")
        s.block(x, 0, rear - 2, "polished_blackstone")
        s.block(x, 1, 7, "barrel", facing="up")
        pendant(s, x, 6, 10, 3)
    return [(3, 1, 9), (right - 3, 1, rear - 4)]


def ash_watch(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    walls(s, 2, right - 2, 3, rear, 6, RED)
    s.box(c - 1, 1, 3, c + 1, 3, 3, "air")
    paired_doors(s, c - 1, 0, 3, "spruce")
    for x in (c - 2, c + 2):
        s.box(x, 1, 2, x, 4, 2, BRICK)
        s.block(x, 2, 1, "lantern", hanging="true")
        s.block(x, 3, 1, "polished_blackstone_brick_stairs", facing="south", half="top")
    s.box(c - 2, 4, 1, c + 2, 4, 2, BRICK)
    for x in (2, right - 2):
        for z in (3, depth // 2, rear):
            stone_pier(s, x + (-1 if x < c else 1), z, 6, BRICK)
        for a, b in ((5, depth // 2 - 2), (depth // 2 + 2, rear - 2)):
            recessed_windows(s, x, a, b, "glass_pane", "polished_blackstone_brick_slab")
    s.box(0, 6, 2, right, 6, rear + 1, BRICK)
    s.box(1, 7, 3, right - 1, 7, rear, "polished_blackstone_brick_slab", type="bottom")
    for x in range(2, right - 1, 3):
        for z in (3, rear):
            s.block(x, 7, z, BRICK)
    for z in range(4, rear, 3):
        for x in (1, right - 1):
            s.block(x, 7, z, BRICK)
    for x in (1, right - 1):
        for z in (3, rear):
            s.box(x, 7, z, x, 8, z, BRICK)
            s.block(x, 9, z, "shroomlight")
            s.block(x, 10, z, "polished_blackstone_brick_slab", type="bottom")
    s.box(4, 1, rear - 3, right - 4, 1, rear - 1, BRICK)
    s.box(c - 1, 1, rear - 4, c + 1, 1, rear - 4, "polished_blackstone_brick_stairs", facing="south")
    s.box(c - 2, 3, rear, c + 2, 4, rear, "glass_pane", east="true", west="true")
    s.block(c, 2, rear - 1, "lectern", facing="north")
    for x in (c - 3, c + 3):
        s.block(x, 2, rear - 3, "lantern")
    for z in (6, 10):
        # Render the bunks with solid pillows and trapdoor frames, safe to use in the Nether.
        for y in (1, 3):
            s.block(right - 3, y, z, "white_wool")
            s.block(right - 3, y, z + 1, "red_wool")
            s.box(right - 4, y, z, right - 4, y, z + 1, "spruce_trapdoor", open="true", facing="east")
        s.box(right - 3, 1, z - 1, right - 3, 3, z - 1, "stripped_spruce_log", axis="y")
        s.box(3, 1, z, 3, 2, z, "barrel", facing="east")
    s.block(right - 3, 1, 13, "crafting_table")
    for z in (6, 11):
        pendant(s, c, 6, z, 4)
    for x in (c - 5, c + 5):
        s.box(x - 1, 2, 3, x + 1, 4, 3, "glass_pane", east="true", west="true")
        s.box(x - 1, 1, 2, x + 1, 1, 2, "polished_blackstone_brick_slab", type="top")
        s.box(x - 1, 5, 2, x + 1, 5, 2, "polished_blackstone_brick_slab", type="bottom")
    return [(3, 1, 8), (3, 1, 12)]


def broken_ossuary(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    s.box(1, 0, 2, right - 1, 0, rear, BRICK)
    s.box(3, 0, 3, right - 3, 0, rear - 1, "polished_andesite")
    for x in (4, right - 4):
        s.box(x, 0, 3, x, 0, rear - 2, "smooth_quartz")
    # The long elevations have three open arcades. Transverse arches tie them together.
    bays = (3, 9, 15, 21)
    for x in (3, right - 3):
        for z in bays:
            s.box(x - 1, 1, z - 1, x + 1, 1, z + 1, "quartz_bricks")
            s.box(x - 1, 2, z, x + 1, 2, z, "quartz_slab", type="bottom")
            s.box(x, 2, z, x, 6, z, "quartz_pillar")
            s.block(x, 7, z, "chiseled_quartz_block")
        for front, back in pairwise(bays):
            for z in range(front, back + 1):
                step = min(z - front, back - z, 2)
                s.block(x, 6 + step, z, "smooth_quartz")
                s.block(x, 7 + step, z, "quartz_slab", type="bottom")
                if step == 1:
                    s.block(x, 6, z, "quartz_stairs", half="top", facing="north" if z < front + 3 else "south")
            pendant(s, x, 8, front + 3, 5, True)
    for z in (3, 9, 21):
        for x in range(3, c + 1):
            y = 6 + min(3, x - 3)
            for xp in {x, right - x}:
                s.box(xp, y, z, xp, y + 1, z, "smooth_quartz")
                if 3 < x < c:
                    s.block(xp, y - 1, z, "quartz_stairs", half="top", facing="west" if xp < c else "east")
        pendant(s, c, 9, z, 6, True)
    for x in (4, right - 4):
        for z in (5, 12, 18):
            s.block(x, 0, z, "pearlescent_froglight")
    for x in (1, right - 1):
        for z in (7, depth // 2 + 3):
            s.box(x, 1, z, x, 5, z + 2, "nether_bricks")
            s.block(x, 6, z + 1, "cracked_nether_bricks")
            s.block(x, 3, z + 1, "shroomlight")
            s.block(
                x + (1 if x == 1 else -1),
                3,
                z + 1,
                "crimson_trapdoor",
                facing="east" if x == 1 else "west",
                open="true",
            )
    s.box(2, 1, rear, right - 2, 6, rear, "nether_bricks")
    s.box(c - 2, 1, rear - 1, c + 2, 4, rear - 1, "quartz_bricks")
    s.box(c - 1, 1, rear - 1, c + 1, 3, rear - 1, "air")
    s.block(c, 1, rear - 1, TRIM)
    s.block(c, 2, rear - 1, "lantern")
    return [(3, 1, 7), (right - 3, 1, depth // 2 + 3)]


def ash_kilns(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    walls(s, 2, right - 2, 3, rear, 6, RED)
    s.box(3, 0, 3, right - 3, 0, rear - 1, "stone_bricks")
    s.box(c - 2, 1, 3, c + 2, 4, 3, "air")
    for x in (c - 3, c + 3):
        s.box(x, 1, 2, x, 6, 2, BRICK)
        pendant(s, x, 6, 1, 4, True)
    s.box(c - 2, 5, 2, c + 2, 5, 2, "oak_trapdoor", open="true", facing="north")
    paired_doors(s, c - 1, 0, 3, "oak")
    for x in (2, right - 2):
        for z in (3, depth // 2, rear):
            stone_pier(s, x + (-1 if x < c else 1), z, 7, BRICK)
        for a, b in ((5, 8), (depth // 2 + 2, rear - 2)):
            recessed_windows(s, x, a, b, "glass_pane", "polished_blackstone_brick_slab")
    s.box(0, 7, 2, right, 7, rear + 1, BRICK)
    s.box(1, 8, 3, right - 1, 8, rear, RED)
    s.box(3, 9, 4, right - 3, 9, rear - 1, "nether_bricks")
    for x, sign, face in ((5, 1, "east"), (right - 5, -1, "west")):
        for z in (7, 14):
            s.box(x - 2, 1, z - 2, x + 2, 1, z + 2, BRICK)
            s.box(x - 1, 2, z - 1, x + 1, 3, z + 1, "nether_bricks")
            s.box(x + 2 * sign, 1, z - 1, x + 2 * sign, 1, z + 1, "blast_furnace", lit="true", facing=face)
            s.block(x + sign, 2, z, "shroomlight")
            s.box(x - 1, 4, z - 1, x + 1, 4, z + 1, "nether_brick_slab", type="bottom")
            top = 12 + (z == 14)
            s.box(x, 4, z, x, top, z, "basalt", axis="y")
            s.block(x, top + 1, z, "polished_blackstone_brick_slab", type="bottom")
        for z in (6, 13):
            pendant(s, x + sign, 7, z, 5)
    s.box(3, 1, rear - 2, right - 3, 1, rear - 1, "stripped_spruce_log", axis="x")
    for x in (c - 2, c + 2):
        s.block(x, 2, rear - 1, "blast_furnace", lit="true", facing="north")
    s.block(c, 1, rear - 3, "spruce_stairs", facing="south")
    for z in (5, 10, 15):
        s.block(c, 0, z, "copper_grate")
    for x in (c - 6, c + 6):
        s.box(x - 1, 2, 3, x + 1, 4, 3, "glass_pane", east="true", west="true")
        s.box(x - 1, 1, 2, x + 1, 1, 2, "polished_blackstone_brick_slab", type="top")
        s.block(x, 2, 4, "shroomlight")
    for z in (5, 10, 15):
        s.block(c - 1, 0, z, "ochre_froglight")
    return [(3, 1, rear - 3), (right - 3, 1, rear - 3)]


def basalt_survey(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    walls(s, 2, right - 2, 3, rear, 6, BRICK)
    s.box(3, 0, 3, right - 3, 0, rear - 1, "smooth_quartz")
    s.box(c - 1, 0, 0, c + 1, 0, 3, "smooth_quartz")
    s.box(c - 1, 1, 3, c + 1, 4, 3, "air")
    paired_doors(s, c - 1, 0, 3, "oak")
    for x in (2, right - 2):
        recessed_windows(s, x, 5, rear - 2, "glass_pane", "polished_blackstone_brick_slab")
        for z in (3, rear):
            post = x + (-1 if x < c else 1)
            stone_pier(s, post, z, 10)
            s.block(post, 11, z, "polished_andesite_slab", type="top")
            s.block(post, 12, z, "amethyst_block")
            pendant(s, post, 6, z - 1, 4, True)
    for x in (c - 3, c + 3):
        s.box(x, 1, 2, x, 5, 2, BRICK)
        s.box(x, 2, 3, x, 4, 3, "glass")
    s.box(0, 6, 2, right, 6, rear + 1, BRICK)
    s.box(2, 7, 4, right - 2, 7, rear - 1, BRICK)
    s.box(3, 8, 5, right - 3, 8, rear - 2, "polished_blackstone_brick_slab", type="bottom")
    # Glazed lantern roof and the central map bench beneath it.
    s.box(c - 2, 6, 7, c + 2, 8, rear - 4, "air")
    s.box(c - 2, 8, 7, c + 2, 8, rear - 4, "purple_stained_glass")
    mid = depth // 2
    s.box(c - 2, 1, mid - 1, c + 2, 1, mid + 1, "smooth_quartz")
    for x in (c - 2, c + 2):
        s.block(x, 1, mid, "dark_oak_stairs", facing="east" if x < c else "west")
        soul_lantern(s, x, 2, mid + 1)
    s.block(c, 1, mid, "cartography_table")
    for x in (3, right - 3):
        s.block(x, 1, rear - 2, "barrel", facing="north")
        s.block(x, 1, 6, "cartography_table")
        s.block(x, 2, 6, "amethyst_cluster", facing="up")
        pendant(s, x, 6, rear - 3, 3)
    s.box(c - 2, 1, rear - 1, c + 2, 1, rear - 1, "barrel", facing="north")
    s.box(c - 2, 3, rear, c + 2, 4, rear, "chiseled_bookshelf", facing="north")
    s.block(c, 2, rear - 1, "lectern", facing="north")
    for x in (c - 4, c + 4):
        s.box(x - 1, 2, 3, x + 1, 4, 3, "glass_pane", east="true", west="true")
        for z in (5, mid + 1):
            pendant(s, x, 6, z, 3)
    s.block(c, 0, 2, "pearlescent_froglight")
    return [(3, 1, 8), (right - 3, 1, rear - 4)]


SERVICE_BUILDINGS = {
    "nursery": spore_station,
    "shrine": cinder_shrine,
    "watch": ash_watch,
    "ossuary": broken_ossuary,
    "kilns": ash_kilns,
    "survey": basalt_survey,
}


def service(s, name, width, depth):
    s.box(1, 0, 2, width - 2, 0, depth - 2, BRICK)
    s.box(width // 2 - 2, 0, 0, width // 2 + 2, 0, 3, "polished_blackstone")
    return SERVICE_BUILDINGS[name](s, width, depth)


def factory_walls(s, width, depth, quartz):
    c, right, rear = width // 2, width - 1, depth - 2
    material = "quartz_bricks" if quartz else BRICK
    slab = "quartz_slab" if quartz else "polished_blackstone_brick_slab"
    stairs = "quartz_stairs" if quartz else "polished_blackstone_brick_stairs"
    walls(s, 2, right - 2, 3, rear, 7, BRICK if quartz else "nether_bricks")
    for x in (2, right - 2):
        post = x + (-1 if x < c else 1)
        for z in (3, 9, 15, rear):
            s.box(post, 1, z, post, 7, z, material)
            s.box(post - 1, 1, z, post + 1, 1, z, material)
            s.block(post, 6, z - 1, stairs, half="top", facing="south")
            s.block(post, 7, z + 1, slab, type="top")
        for a, b in ((5, 7), (11, 13), (17, rear - 2)):
            recessed_windows(s, x, a, b, "glass_pane" if quartz else "orange_stained_glass_pane", slab)
            if not quartz:
                for z in range(a, b + 1):
                    s.block(x, 1, z, "shroomlight")
    for x in (3, c - 3, c + 3, right - 3):
        s.box(x, 1, 2, x, 7, 2, material)
        s.block(x, 1, 1, stairs, facing="south")
        s.block(x, 6, 1, stairs, facing="south", half="top")
    for x in (c - 6, c + 6):
        s.box(
            x - 1,
            2,
            3,
            x + 1,
            5,
            3,
            "glass_pane" if quartz else "orange_stained_glass_pane",
            east="true",
            west="true",
        )
        if not quartz:
            s.box(x - 1, 1, 3, x + 1, 1, 3, "shroomlight")
    s.box(c - 2, 1, 3, c + 2, 4, 3, "air")
    s.box(c - 2, 5, 2, c + 2, 5, 3, material)
    paired_doors(s, c - 1, 0, 3, "oak")
    for x in (c - 2, c + 2):
        s.block(x, 4, 2, stairs, facing="west" if x < c else "east", half="top")
        pendant(s, x, 5, 1, 3, True)
    side = rear - 5
    s.box(right - 2, 1, side, right - 1, 3, side + 2, "air")
    s.box(right - 1, 4, side, right - 1, 4, side + 2, material)
    s.box(0, 7, 2, right, 7, rear + 1, slab, type="top")
    s.box(2, 8, 3, right - 2, 8, rear, BRICK)
    return c, right, rear


def magma_foundry(s, width, depth):
    c, right, rear = factory_walls(s, width, depth, False)
    # A hot clerestory steps back from the main cornice. Each flue has a real shaft.
    walls_at(s, 3, right - 3, 5, rear - 2, 9, 9, "shroomlight")
    for x in (2, right - 2):
        s.box(x, 9, 5, x, 9, rear - 2, "iron_bars", north="true", south="true")
    for z in (4, rear - 1):
        s.box(3, 9, z, right - 3, 9, z, "iron_bars", east="true", west="true")
    s.box(2, 10, 4, right - 2, 10, rear - 1, BRICK)
    for x in (4, right - 4):
        for z in (6, rear - 4):
            s.box(x - 1, 10, z - 1, x + 1, 11, z + 1, BRICK)
            s.box(x - 1, 12, z - 1, x + 1, 14, z + 1, "basalt", axis="y")
            s.box(x - 1, 15, z - 1, x + 1, 15, z + 1, "polished_blackstone_brick_slab", type="bottom")
            s.box(x, 11, z, x, 15, z, "air")
            soul_lantern(s, x, 11, z)
    # Two furnace banks face the anvils. The single inspection trough occupies the opposite wall.
    for z in (7, 13):
        s.box(3, 1, z, 5, 1, z + 3, BRICK)
        s.box(4, 2, z, 5, 2, z + 3, "blast_furnace", facing="east", lit="true")
        s.box(4, 3, z, 5, 3, z + 3, "glass")
        s.box(3, 2, z, 3, 3, z + 3, "shroomlight")
    s.box(right - 7, 1, 6, right - 4, 1, rear - 4, BRICK)
    s.box(right - 6, 1, 7, right - 5, 1, rear - 5, "magma_block")
    for z in range(7, rear - 4, 4):
        s.block(right - 6, 1, z, "shroomlight")
    s.box(right - 6, 2, 7, right - 5, 2, rear - 5, "glass")
    for z in (6, 11, 16):
        s.block(c, 1, z, "anvil", facing="east")
        pendant(s, c - 2, 7, z, 4)
    s.box(c - 2, 1, rear - 1, c + 2, 1, rear - 1, "stripped_spruce_log", axis="x")
    s.block(c + 2, 2, rear - 1, "grindstone", face="floor", facing="west")
    s.block(3, 1, rear - 2, "barrel", facing="north")
    for x in (c - 2, c + 2):
        s.block(x, 3, rear - 1, "lantern", hanging="true")
        s.block(x, 4, rear - 1, "dark_oak_slab", type="bottom")
    for x in (4, right - 4):
        for z in (6, rear - 4):
            s.block(x, 14, z - 1, "sea_lantern")
            s.block(x, 14, z - 2, "iron_bars", east="true", west="true")
    return [(4, 1, rear - 3), (right - 3, 1, 5)]


def chain_exchange(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    for x in (2, right - 2):
        for z in (4, depth // 2, rear):
            stone_pier(s, x, z, 10, BRICK)
        s.box(x, 6, 4, x, 9, rear, RED)
        s.box(x, 7, 5, x, 7, rear - 1, "glass_pane", north="true", south="true")
        s.box(x, 9, 3, x, 9, rear + 1, "warped_planks")
        s.box(x, 10, 3, x, 10, rear + 1, BRICK)
        for z in (7, depth // 2 + 3):
            s.box(x, 1, z, x, 4, z + 2, "glass_pane", north="true", south="true")
    s.box(2, 1, rear, right - 2, 8, rear, RED)
    s.box(c - 2, 3, rear, c + 2, 6, rear, "air")
    # A full-height portal behind each canopy and a high transfer girder across the open hall.
    s.box(2, 9, depth // 2, right - 2, 9, depth // 2, BASALT, axis="x")
    for x in (2, c, right - 2):
        s.box(x, 1, 4, x, 10, 4, BRICK)
        s.block(x, 9, 3, TRIM)
    for left, end in ((2, c - 1), (c + 1, right - 2)):
        for z, y in ((1, 5), (2, 6), (3, 7)):
            s.box(left, y, z, end, y, z, "warped_stairs", facing="south")
        s.box(left, 5, 1, end, 5, 1, "warped_slab", type="bottom")
        s.box(left, 8, 4, end, 9, 4, RED)
        s.box(left, 10, 4, end, 10, 4, BRICK)
        s.box(left, 1, 2, end, 1, 2, "warped_fence", east="true", west="true")
        s.block(left, 3, 2, "soul_lantern", hanging="true")
        s.box(left, 4, 2, left, 5, 2, "chain")
    s.box(c - 1, 1, 2, c + 1, 2, 2, "air")
    for x in (c - 2, c + 2):
        s.box(x, 0, 3, x, 0, rear - 1, "stripped_oak_log", axis="z")
        s.box(x, 1, 5, x, 1, rear - 2, "rail", shape="north_south")
    for z in (8, rear - 5):
        s.box(2, 9, z, right - 2, 9, z, BASALT, axis="x")
        for x in (c - 3, c + 3):
            s.box(x, 3, z, x, 8, z, "chain")
            s.block(x, 2, z, "barrel", facing="up")
            s.block(x, 1, z, "stripped_spruce_log", axis="y")
    for x in (4, right - 4):
        for z in (7, depth // 2 + 2, rear - 2):
            s.box(x - 1, 1, z, x + 1, 1, z + 1, "warped_planks")
            s.block(x, 2, z, "lectern", facing="south")
            s.block(x, 2, z + 1, "lantern")
        s.box(x, 1, rear - 1, x + 1, 2, rear - 1, "barrel", facing="north")
    for z in (8, depth // 2, rear - 5):
        pendant(s, c, 9, z, 5, True)
    s.box(c - 2, 7, rear - 1, c + 2, 7, rear, "warped_planks")
    for x in (c - 2, c + 2):
        for z in (3, rear - 4):
            s.block(x, 0, z, "ochre_froglight")
    s.box(3, 4, rear - 1, c - 3, 4, rear - 1, "warped_slab", type="top")
    return [(4, 1, 10), (right - 4, 1, rear - 4)]


def quartz_works(s, width, depth):
    c, right, rear = factory_walls(s, width, depth, True)
    walls_at(s, 1, right - 1, 3, rear, 8, 8, "quartz_bricks")
    for z in range(3, rear + 1, 4):
        for x in (1, right - 1):
            s.block(x, 9, z, "quartz_bricks")
    for x in range(1, right, 4):
        for z in (3, rear):
            s.block(x, 9, z, "quartz_bricks")
    for x in (c - 3, c + 3):
        s.box(x, 8, rear - 3, x + 1, 12, rear - 2, BRICK)
    s.box(3, 0, 4, right - 3, 0, rear - 1, "polished_blackstone")
    s.box(c - 1, 0, 4, c, 0, rear - 1, "smooth_stone")
    # White stock is stacked on two-tier timber racks opposite the finishing bench.
    for z in (6, 12, rear - 3):
        s.box(3, 1, z, 5, 1, z + 2, "stripped_spruce_log", axis="z")
        s.box(3, 2, z, 5, 2, z + 1, "quartz_bricks")
        s.box(3, 3, z, 4, 3, z + 1, "quartz_slab", type="bottom")
    for z in (8, 13):
        s.box(c - 2, 1, z, c - 1, 1, z + 1, BRICK)
        s.block(c - 1, 2, z, "stonecutter", facing="east")
        s.box(right - 6, 1, z, right - 4, 1, z + 2, "stripped_oak_log", axis="x")
        s.block(right - 5, 2, z + 1, "smooth_quartz_slab", type="bottom")
    s.box(c - 3, 1, rear - 1, c + 3, 5, rear, BRICK)
    s.box(c - 2, 1, rear - 2, c + 2, 1, rear - 2, "blast_furnace", lit="true", facing="north")
    s.box(c - 2, 3, rear - 1, c + 2, 3, rear - 1, "shroomlight")
    s.box(c - 2, 3, rear - 2, c + 2, 3, rear - 2, "iron_bars", east="true", west="true")
    for x in (c - 4, c + 4):
        for z in (5, depth // 2, rear - 3):
            pendant(s, x, 7, z, 4)
    return [(3, 1, 10), (right - 4, 1, rear - 2)]


def magma_channels(s, width, depth, reservoir):
    c, right, rear = width // 2, width - 1, depth - 2
    # Slag runs near foot level in red-lined channels. The reservoir holds two raised, glazed tanks.
    inner = 3 if reservoir else 2
    for x in (4, right - 6):
        end = x + 2
        s.box(x - 1, 1, 4, end + 1, inner, rear - 2, BRICK if reservoir else RED)
        s.box(x, inner, 5, end, inner, rear - 3, "magma_block")
        for z in range(5, rear - 2, 3):
            s.block(x + (z % 2), inner, z, "shroomlight")
        s.box(x, inner + 1, 5, end, inner + 1, rear - 3, "orange_stained_glass")
        if reservoir:
            for edge in (x - 1, end + 1):
                s.box(edge, 2, 5, edge, 3, rear - 3, "orange_stained_glass")
            s.box(x + 1, inner + 2, 5, end - 1, inner + 2, rear - 3, "orange_stained_glass")
            for z in (4, rear - 2):
                s.box(x, 2, z, end, 3, z, "orange_stained_glass")
                s.box(x - 1, 4, z, end + 1, 4, z, "nether_brick_slab", type="top")
        else:
            for z in (4, rear - 2):
                s.box(x - 1, 1, z, end + 1, 1, z, "red_nether_brick_stairs", facing="south" if z == 4 else "north")
            s.box(x - 1, 1, rear - 1, end + 1, 4, rear, "polished_blackstone")
            s.block(x + 1, 4, rear - 2, "lever", face="wall", facing="north")
    for x in (2, right - 2):
        for z in (3, depth // 2, rear):
            stone_pier(s, x, z, 7 if reservoir else 8, BRICK if reservoir else BASALT)
        s.box(x, 1, 4, x, 2, rear - 1, "nether_bricks")
        s.box(x, 6, 3, x, 7, rear, RED if reservoir else BRICK)
        if not reservoir:
            for z in (6, depth // 2 + 3):
                s.box(x, 1, z, x, 5, z + 2, RED)
                s.box(x, 2, z, x, 3, z + 1, "orange_stained_glass")
        for z in (4, rear - 2):
            pendant(s, x, 6, z, 3, True)
    walls_at(s, 2, right - 2, rear - 1, rear, 1, 7, BRICK)
    if reservoir:
        for z in (3, depth // 2, rear - 1):
            s.box(1, 6, z, right - 1, 6, z, RED)
            s.box(2, 7, z, right - 2, 7, z, "nether_brick_slab", type="bottom")
            for x in (c - 3, c + 3):
                s.block(x, 5, z, "nether_brick_stairs", facing="west" if x < c else "east", half="top")
            pendant(s, c, 6, z, 4, True)
        s.box(c - 2, 1, 3, c + 2, 4, 3, BRICK)
        s.box(c - 1, 1, 3, c + 1, 3, 3, "air")
        paired_doors(s, c - 1, 0, 3, "dark_oak")
        s.box(c - 1, 2, rear - 1, c + 1, 3, rear - 1, "shroomlight")
        for x in (c - 2, c + 2):
            for z in (8, rear - 5):
                s.block(x, 1, z, "crafting_table")
    else:
        # The sluice frame spans the channel mouth, leaving the full trough length visible from the road.
        for x in (2, right - 2):
            s.box(x - 1, 1, 3, x + 1, 8, 4, BRICK)
            s.box(x, 2, 2, x, 6, 2, BASALT)
            s.block(x, 7, 2, TRIM)
        s.box(1, 9, 2, right - 1, 9, 4, "polished_blackstone_brick_slab", type="top")
        s.box(2, 8, 3, right - 2, 8, 3, BRICK)
        s.box(3, 7, 3, right - 3, 7, 3, RED)
        for x in (4, right - 4):
            s.box(x, 5, 3, x, 6, 3, "red_nether_brick_stairs", facing="west" if x < c else "east", half="top")
            pendant(s, x, 7, 2, 4, True)
        for x in (c - 1, c + 1):
            s.block(x, 1, rear - 3, "polished_blackstone_brick_stairs", facing="south")
    for z in (5, depth // 2, rear - 3):
        s.block(c, 0, z, "ochre_froglight")
        if reservoir:
            s.block(c, 1, z, "iron_trapdoor", half="bottom")
    return [(c - 2, 1, 3), (c + 2, 1, rear - 2)] if not reservoir else [(c - 3, 1, 6), (c + 3, 1, rear - 4)]


def slag_sluice(s, width, depth):
    return magma_channels(s, width, depth, False)


def ember_reservoir(s, width, depth):
    return magma_channels(s, width, depth, True)


def pilgrim_vault(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    s.box(1, 0, 2, right - 1, 0, rear, RED)
    s.box(c - 1, 0, 0, c + 1, 0, rear, "nether_bricks")
    # Deep red plinths, paired white colonnades, and two nested gables.
    for x in (2, right - 2):
        for z in (3, 8, 13, 18, rear):
            s.box(x - 1, 1, z - 1, x + 1, 1, z + 1, RED)
            s.box(x - 1, 2, z, x + 1, 2, z, "quartz_slab", type="top")
            s.box(x, 3, z, x, 6, z, "quartz_pillar")
            s.box(x - 1, 7, z, x + 1, 7, z, "quartz_bricks")
            s.block(x, 6, z + 1, "quartz_stairs", half="top", facing="north")
        s.box(x, 7, 3, x, 7, rear, "quartz_bricks")
        s.box(x, 8, 2, x, 8, rear + 1, "nether_bricks")
        for z in (6, 11, 16, 21):
            s.box(x, 1, z, x, 2, z + 1, "nether_bricks")
            s.block(x, 3, z, "candle", candles="3", lit="true")
            bench = x + (1 if x < c else -1)
            s.box(bench, 1, z, bench, 1, z + 1, "spruce_stairs", facing="west" if x < c else "east")
    for x in range(1, right):
        inset = min(x - 1, right - 1 - x)
        y = 8 + inset // 2
        s.box(x, y, 2, x, y, rear + 1, "nether_brick_stairs", facing="east" if x < c else "west")
        for z in (3, rear):
            s.box(x, 7 + inset // 2, z, x, y, z, "quartz_bricks")
            s.block(x, y + 1, z - 1, "nether_brick_slab", type="bottom")
    for z in (3, 8, 13, 18, rear):
        s.box(2, 8, z, right - 2, 8, z, "quartz_bricks")
        for x in (c - 3, c + 3):
            s.block(x, 7, z, "quartz_stairs", facing="west" if x < c else "east", half="top")
        pendant(s, c, 8, z, 5, True)
    for x in (3, right - 3):
        for z in (5, depth // 2, rear - 2):
            s.block(x, 0, z, "ochre_froglight")
    s.box(c - 2, 1, rear, c + 2, 2, rear, "nether_bricks")
    s.box(c - 1, 2, rear - 1, c + 1, 2, rear - 1, "spruce_slab", type="top")
    for x in (c - 1, c, c + 1):
        s.block(x, 3, rear - 1, "candle", candles="4", lit="true")
    for x in (c - 2, c + 2):
        for z in (6, 12, 18, rear - 2):
            s.block(x, 0, z, "ochre_froglight")
            s.block(x, 1, z, "crimson_trapdoor", half="bottom")
    # White gable infill sits below the overlapping red roof, enclosing the front rake.
    for x in range(2, right - 1):
        rise = min(x - 1, right - 1 - x) // 2
        s.block(x, 7 + rise, 3, "smooth_quartz")
        s.block(x, 8 + rise, 2, "nether_brick_stairs", facing="east" if x < c else "west")
    return [(4, 1, 7), (right - 4, 1, rear - 4)]


def obsidian_docks(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    s.box(1, 0, 2, right - 1, 0, rear, "polished_basalt", axis="y")
    s.box(3, 0, 3, right - 3, 0, rear - 1, "gravel")
    for x in (2, right - 2):
        for z in (3, 9, 15, rear):
            stone_pier(s, x, z, 9)
            s.box(x - 1, 1, z - 1, x + 1, 1, z + 1, BRICK)
            pendant(s, x, 8, z + 1, 5)
        s.box(x, 8, 2, x, 8, rear, "warped_planks")
    for z in (3, 9, 15, rear):
        s.box(2, 9, z, right - 2, 9, z, "warped_planks")
        for x in (4, right - 4):
            s.block(x, 8, z, "warped_stairs", facing="west" if x < c else "east", half="top")
        pendant(s, c, 9, z, 6)
    for x in range(right + 1):
        y = 9 + min(x, right - x) // 4
        s.box(x, y, 2, x, y, rear + 1, "polished_blackstone_brick_slab", type="top")
    for z, offset in ((7, -3), (14, 3)):
        for x in (c + offset - 2, c + offset + 2):
            s.block(x, 1, z, TRIM)
            s.box(x, 2, z, x, 5, z, "obsidian")
        s.box(c + offset - 2, 5, z, c + offset + 2, 5, z, "obsidian")
        s.box(c + offset, 3, z, c + offset, 4, z, "chain")
        hanging_lantern(s, c + offset, 2, z)
    s.box(2, 2, rear - 2, right - 2, 2, rear, "warped_planks")
    for x in (3, right - 3):
        s.box(x - 1, 1, rear - 1, x + 1, 1, rear - 1, "barrel", facing="north")
        s.box(x - 1, 3, rear - 2, x + 1, 3, rear - 2, "warped_fence", east="true", west="true")
        for z in (5, 11):
            s.block(x, 1, z, "anvil", facing="north")
            s.box(x, 1, z + 1, x, 1, z + 2, "spruce_trapdoor", half="bottom")
    for x, z in ((4, 8), (4, 15), (right - 4, 6), (right - 4, 15)):
        s.box(x, 1, z, x + 1, 1, z + 1, "barrel", facing="north")
        s.block(x, 2, z + 1, "stripped_jungle_log", axis="z")
    s.box(c - 1, 1, rear - 4, c + 1, 1, rear - 4, "warped_stairs", facing="south")
    s.box(c - 1, 2, rear - 3, c + 1, 2, rear - 3, "warped_stairs", facing="south")
    for x in (4, right - 4):
        for z in (7, rear - 4):
            s.block(x, 2, z, "lantern")
            s.block(x, 1, z, TRIM)
    return [(4, 1, rear - 5), (right - 4, 1, 9)]


FREIGHT_BUILDINGS = {
    "forge": magma_foundry,
    "exchange": chain_exchange,
    "quartz": quartz_works,
    "slag": slag_sluice,
    "reservoir": ember_reservoir,
    "pilgrim": pilgrim_vault,
    "docks": obsidian_docks,
}


def freight(s, name, width, depth):
    s.box(1, 0, 2, width - 2, 0, depth - 1, BRICK)
    s.box(width // 2 - 2, 0, 0, width // 2 + 2, 0, 3, "polished_blackstone")
    return FREIGHT_BUILDINGS[name](s, width, depth)


def merlons(s, left, right, front, rear, y):
    for x in range(left, right + 1, 3):
        for z in (front, rear):
            s.block(x, y, z, BRICK)
    for z in range(front + 2, rear, 3):
        for x in (left, right):
            s.block(x, y, z, BRICK)


def battlement_tower(s, x, z, top):
    s.box(x - 1, 1, z - 1, x + 1, top - 2, z + 1, BRICK)
    s.box(x - 2, 1, z - 2, x + 2, 2, z + 2, BRICK)
    for px in (x - 1, x + 1):
        for pz in (z - 1, z + 1):
            s.box(px, 3, pz, px, top - 3, pz, BASALT)
    s.box(x - 2, top - 2, z - 2, x + 2, top - 2, z + 2, "polished_blackstone_brick_slab", type="top")
    s.box(x - 2, top - 1, z - 2, x + 2, top - 1, z + 2, BRICK)
    for px in (x - 2, x + 2):
        for pz in (z - 2, z + 2):
            s.block(px, top, pz, BRICK)
    soul_lantern(s, x, top, z)
    s.block(x, top - 4, z - 2, TRIM)


def portico(s, c, z, height, material):
    for x in (c - 3, c + 3):
        s.box(x, 1, z, x, height, z + 1, material)
        s.block(x, 1, z - 1, "polished_blackstone_brick_stairs", facing="south")
        s.block(x, height - 1, z - 1, "polished_blackstone_brick_stairs", facing="south", half="top")
        pendant(s, x, height, z - 1, height - 3, True)
    s.box(c - 3, height, z - 1, c + 3, height, z + 1, material)
    s.box(c - 4, height + 1, z - 1, c + 4, height + 1, z + 1, "polished_blackstone_brick_slab", type="bottom")


def obsidian_battery(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    s.box(2, 0, 3, right - 2, 0, rear, "polished_andesite")
    for wall in (2, right - 2):
        s.box(wall, 1, 3, wall, 2, rear, RED)
        for z in (3, depth // 2, rear):
            s.box(wall - 1, 1, z - 1, wall + 1, 4, z + 1, "obsidian")
            s.box(wall, 5, z, wall, 6, z, "crying_obsidian")
            pendant(s, wall, 6, z - 2, 3, True)
            s.block(wall, 6, z - 1, "nether_bricks")
        for z in (6, depth // 2 + 3):
            s.box(wall, 1, z, wall, 1, z + 2, "polished_andesite")
            s.box(wall, 4, z, wall, 4, z + 2, "nether_bricks")
        x = 4 if wall < c else right - 6
        s.box(x, 1, 6, x + 2, 1, 8, "barrel", facing="north")
        s.box(x, 2, 7, x + 1, 2, 8, "stripped_spruce_log", axis="x")
        s.box(x, 1, rear - 3, x + 2, 2, rear - 2, "barrel", facing="north")
        # Long covered side galleries flank an open drill square.
        left, end = (0, c - 4) if wall < c else (c + 4, right)
        s.box(left, 6, 2, end, 6, rear + 1, RED)
        s.box(left + 1, 7, 3, end - 1, 7, rear, "polished_deepslate_slab", type="bottom")
        for z in (5, rear - 5):
            pendant(s, x + 1, 6, z, 3)
    for a, b in ((2, c - 2), (c + 2, right - 2)):
        s.box(a, 1, 3, b, 3, 3, RED)
        s.box(a, 2, 3, b, 2, 3, "polished_blackstone")
        s.box(a, 3, 2, b, 3, 2, "nether_brick_slab", type="top")
        x = (a + b) // 2
        s.block(x, 4, 3, "dispenser", facing="north")
        s.block(x, 4, 4, "nether_bricks")
    walls_at(s, 2, right - 2, rear - 1, rear, 1, 6, "nether_bricks")
    s.box(c - 3, 2, rear - 1, c + 3, 5, rear - 1, "glass")
    s.box(c - 2, 3, rear, c + 2, 3, rear, "shroomlight")
    s.box(c - 2, 1, rear - 2, c + 2, 1, rear - 2, "polished_andesite")
    s.box(c - 3, 7, rear - 2, c + 3, 7, rear + 1, RED)
    s.block(c, 8, rear, TRIM)
    soul_lantern(s, c, 9, rear)
    for x in (c - 3, c + 3):
        for z in (7, depth // 2, rear - 3):
            s.block(x, 0, z, "ochre_froglight")
            s.block(x, 1, z, "iron_trapdoor", half="bottom")
    s.box(c - 2, 5, rear - 2, c + 2, 5, rear - 2, "nether_brick_stairs", facing="south")
    return [(4, 1, 10), (right - 4, 1, rear - 5)]


def blackstone_bastion(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    walls(s, 2, right - 2, 3, rear, 7, RED)
    for wall in (2, right - 2):
        for z in (3, 8, 13, 18, rear):
            stone_pier(s, wall, z, 8, BRICK)
        for z in (5, 10, 15):
            s.box(
                wall, 2, z, wall, 5, z + 1, "crimson_trapdoor", open="true", facing="east" if wall < c else "west"
            )
    s.box(c - 2, 1, 3, c + 2, 4, 3, "air")
    portico(s, c, 2, 5, BRICK)
    paired_doors(s, c - 1, 0, 3, "crimson")
    for x in (c - 6, c + 6):
        s.box(x - 1, 2, 3, x + 1, 5, 3, "crimson_trapdoor", open="true", facing="north")
        s.box(x - 1, 6, 2, x + 1, 6, 2, "nether_brick_slab", type="bottom")
    s.box(1, 8, 2, right - 1, 8, rear + 1, "nether_bricks")
    merlons(s, 1, right - 1, 2, rear + 1, 9)
    s.box(4, 9, 5, right - 4, 9, rear - 3, RED)
    s.box(c - 3, 10, depth // 2 - 2, c + 3, 10, depth // 2 + 2, BRICK)
    for x in (3, right - 3):
        for z in (4, rear - 2):
            battlement_tower(s, x, z, 10)
    mid = depth // 2
    for x in (c - 2, c + 2):
        for a, b in ((5, mid - 3), (mid + 3, rear - 2)):
            s.box(x, 1, a, x, 3, b, RED)
            s.block(x, 3, (a + b) // 2, "chiseled_nether_bricks")
    for x0, x1 in ((3, c - 3), (c + 3, right - 3)):
        for z in (mid - 1, mid + 1):
            s.box(x0, 1, z, x1, 2, z, RED)
    # Four rooms open into the cross passage. Keep space beside each functional crate.
    for x in (5, right - 5):
        s.box(x, 1, 6, x + 1, 2, 7, "barrel", facing="south")
    s.box(4, 1, rear - 2, c - 3, 1, rear - 2, "blast_furnace", lit="true", facing="north")
    s.block(5, 1, rear - 4, "crafting_table")
    s.box(c + 4, 1, rear - 1, right - 4, 3, rear - 1, "bookshelf")
    s.block(right - 6, 1, rear - 4, "enchanting_table")
    s.block(right - 5, 1, 8, "brewing_stand")
    for x in (c - 4, c + 4):
        for z in (7, mid, rear - 4):
            pendant(s, x, 8, z, 4)
    for x in (c - 2, c + 2):
        for z in (5, mid, mid + 5):
            s.block(x, 3, z, "shroomlight")
            s.block(x, 3, z - 1, "crimson_trapdoor", facing="north", open="true")
    for x in (c - 5, c + 5):
        s.box(x, 2, 3, x, 5, 3, "red_stained_glass_pane", east="true", west="true")
        s.block(x, 1, 3, "shroomlight")
    return [(5, 1, 9), (right - 5, 1, mid + 4)]


def soul_reliquary(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    walls(s, 2, right - 2, 3, rear, 6, "nether_bricks")
    s.box(c - 1, 1, 3, c + 1, 3, 3, "air")
    paired_doors(s, c - 1, 0, 3, "crimson")
    for x in (2, right - 2):
        for z in (3, 9, 15, rear):
            s.box(x, 1, z, x, 6, z, "crying_obsidian")
            side = x + (-1 if x < c else 1)
            s.box(side, 1, z, side, 5, z, RED)
            s.block(side, 5, z - 1, "warped_stairs", half="top", facing="south")
        for z in (5, 11, 17):
            recessed_windows(s, x, z, min(z + 2, rear - 1), "blue_stained_glass_pane", "warped_slab")
            s.block(x, 1, z, "sea_lantern")
    for x in (c - 3, c + 3):
        s.box(x, 1, 2, x, 5, 2, RED)
        pendant(s, x, 5, 1, 3, True)
    for y, inset in ((6, 0), (8, 2), (10, 4), (12, 6)):
        s.box(inset, y, 2 + inset, right - inset, y, rear + 1 - inset, "warped_planks")
        s.box(inset + 1, y + 1, 3 + inset, right - 1 - inset, y + 1, rear - inset, RED)
        for x in (inset, right - inset):
            for z in (2 + inset, rear + 1 - inset):
                s.block(x, y + 1, z, "warped_fence")
    s.box(c - 1, 13, depth // 2, c + 1, 14, depth // 2 + 2, "crying_obsidian")
    s.block(c, 15, depth // 2 + 1, "warped_slab", type="bottom")
    # Blue recesses behind pale columns lead to a white niche and an obsidian reliquary.
    for x in (4, right - 4):
        for z in (6, depth // 2, rear - 4):
            s.box(x, 1, z, x, 5, z, "quartz_pillar")
            s.block(x, 5, z + 1, "quartz_stairs", half="top", facing="north")
            s.block(x, 1, z + 2, "dark_oak_slab", type="top")
            soul_lantern(s, x, 2, z + 2)
    s.box(c - 1, 0, 4, c + 1, 0, rear - 3, "polished_blackstone")
    s.box(c - 3, 1, rear - 3, c + 3, 1, rear - 1, RED)
    for x in (c - 3, c + 3):
        s.box(x, 2, rear - 1, x, 6, rear - 1, "quartz_pillar")
    s.box(c - 2, 6, rear - 1, c + 2, 6, rear - 1, "quartz_bricks")
    s.box(c - 1, 2, rear - 1, c + 1, 4, rear - 1, "crying_obsidian")
    for x in (c - 2, c + 2):
        s.block(x, 2, rear - 2, "candle", candles="4", lit="true")
        s.block(x, 0, 6, "pearlescent_froglight")
    for x in (c - 5, c + 5):
        s.box(x, 2, 3, x, 4, 3, "crying_obsidian")
        s.block(x, 1, 2, "warped_stairs", facing="south")
    for x in (c - 2, c + 2):
        s.block(x, 1, 4, "warped_trapdoor", half="bottom")
    return [(3, 1, 7), (right - 3, 1, rear - 5)]


def cracked_belfry(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    s.box(1, 0, 2, right - 1, 0, rear, "cracked_polished_blackstone_bricks")
    for z in range(4, rear):
        for x in (4 + (z * 3) % 5, right - 3 - z % 3):
            s.block(x, 0, z, "netherrack")
    for x in (2, right - 2):
        s.box(x, 1, 3, x, 2, rear, BRICK)
        for z in (3, 9, rear - 1):
            stone_pier(s, x, z, 5, BRICK)
        a, b = (1, c - 4) if x < c else (c + 4, right - 1)
        for post in (a + 1, b - 1):
            for z in (5, 12):
                s.box(post, 1, z, post, 5, z, BRICK)
        s.box(a, 6, 4, b, 6, 13, RED)
        s.box(a + 1, 7, 5, b - 1, 7, 12, "nether_brick_slab", type="bottom")
        s.block(x + (1 if x < c else -1), 1, 7, "barrel", facing="up")
        pendant(s, (a + b) // 2, 6, 9, 3)
    s.box(c - 4, 1, rear - 7, c + 4, 2, rear, BRICK)
    s.box(c - 2, 1, rear - 9, c + 2, 1, rear - 9, "polished_blackstone_brick_stairs", facing="south")
    s.box(c - 2, 2, rear - 8, c + 2, 2, rear - 8, "polished_blackstone_brick_stairs", facing="south")
    s.box(c - 2, 1, rear - 8, c + 2, 1, rear - 8, BRICK)
    for x in (c - 4, c + 4):
        for z in (rear - 7, rear - 1):
            s.box(x, 3, z, x, 13, z, BASALT)
            s.box(x - 1, 3, z, x + 1, 4, z, BRICK)
            s.box(x - 1, 12, z, x + 1, 13, z, BRICK)
            soul_lantern(s, x, 5, z - 1, hanging=True)
            s.block(x, 6, z - 1, "polished_blackstone_brick_stairs", half="top", facing="south")
    s.box(c - 4, 13, rear - 4, c + 4, 13, rear - 4, "stripped_dark_oak_log", axis="x")
    for x in (c - 4, c + 4):
        s.box(x, 13, rear - 7, x, 13, rear - 1, BRICK)
    s.box(c, 10, rear - 4, c, 12, rear - 4, "chain")
    # The cast bell hangs clear above the reachable stone landing.
    s.box(c - 1, 8, rear - 5, c + 1, 9, rear - 3, "gold_block")
    s.box(c - 2, 7, rear - 5, c + 2, 7, rear - 3, "polished_blackstone")
    s.box(c - 1, 6, rear - 5, c + 1, 6, rear - 3, "gold_block")
    s.block(c, 5, rear - 4, "bell", attachment="ceiling", facing="north")
    s.box(c - 5, 14, rear - 8, c + 5, 14, rear, "nether_bricks")
    s.box(c - 4, 15, rear - 7, c + 4, 15, rear - 1, RED)
    s.box(c - 3, 16, rear - 6, c + 3, 16, rear - 2, "nether_brick_slab", type="bottom")
    for x in (c - 2, c + 2):
        s.block(x, 0, 5, "ochre_froglight")
        s.block(x, 0, 13, "ochre_froglight")
    for x in (3, right - 3):
        for z in (5, rear - 6):
            s.block(x, 1, z, TRIM)
            soul_lantern(s, x, 2, z)
        s.block(x, 0, rear - 4, "ochre_froglight")
    for x in (c - 4, c + 4):
        s.block(x, 15, rear - 8, TRIM)
    return [(4, 1, 11), (right - 4, 1, 7)]


def iron_redoubt(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    walls(s, 2, right - 2, 4, rear, 6, RED)
    s.box(c - 2, 1, 4, c + 2, 4, 4, "air")
    portico(s, c, 2, 5, BRICK)
    for x in (c - 2, c + 1):
        # Redstone from beneath holds the double iron leaves open at the checkpoint.
        s.block(x, 0, 4, "redstone_block")
        for y, half in ((1, "lower"), (2, "upper")):
            s.block(
                x,
                y,
                4,
                "iron_door",
                half=half,
                facing="south",
                open="true",
                powered="true",
                hinge="left" if x < c else "right",
            )
    for x in (2, right - 2):
        for z in (4, depth // 2, rear):
            stone_pier(s, x, z, 7, BRICK)
        a, b = (1, 6) if x < c else (right - 6, right - 1)
        walls_at(s, a, b, 2, 7, 1, 3, BRICK)
        s.box(a + 1, 2, 2, b - 1, 3, 2, "iron_bars", east="true", west="true")
        s.box(a - 1, 4, 1, b + 1, 4, 8, "polished_andesite_slab", type="bottom")
        s.box(a + 1, 1, 7, b - 1, 2, 7, "air")
        s.box(a + 1, 1, 4, b - 1, 2, 4, "air")
        s.block(x + (1 if x < c else -1), 1, 5, "lantern")
    for x in (4, right - 4):
        battlement_tower(s, x, rear - 2, 13)
        s.block(x, 12, rear - 4, "polished_andesite_slab", type="top")
    s.box(2, 7, 4, right - 2, 7, rear, BRICK)
    s.box(1, 8, 3, right - 1, 8, rear + 1, "polished_andesite_slab", type="bottom")
    merlons(s, 2, right - 2, 4, rear, 9)
    s.box(c - 4, 8, rear - 7, c + 4, 10, rear - 1, RED)
    s.box(c - 2, 9, rear - 7, c + 2, 9, rear - 7, "glass_pane", east="true", west="true")
    s.box(c - 4, 11, rear - 7, c + 4, 11, rear - 1, BRICK)
    s.box(c - 1, 0, 5, c + 1, 0, rear - 4, "stone_bricks")
    s.box(3, 0, depth // 2, right - 3, 0, depth // 2, "polished_andesite")
    for x in (4, right - 4):
        s.box(x - 1, 1, rear - 4, x + 1, 1, rear - 3, "spruce_planks")
        s.box(x - 1, 2, rear - 4, x + 1, 2, rear - 4, "red_wool")
        for z in (9, 13):
            s.block(x, 1, z, "barrel", facing="up")
            pendant(s, x, 7, z, 4)
    s.box(c - 3, 1, rear - 1, c + 3, 1, rear - 1, "crafting_table")
    s.box(c + 1, 1, rear, c + 1, 7, rear, BRICK)
    s.box(c + 1, 1, rear - 1, c + 1, 8, rear - 1, "ladder", facing="north")
    s.box(c + 1, 7, rear - 2, c + 1, 7, rear - 1, "air")
    s.block(c + 1, 7, rear - 1, "ladder", facing="north")
    for x in (4, right - 4):
        for z in (8, depth // 2 + 2):
            s.block(x, 1, z, "polished_blackstone")
            s.block(x, 2, z, "lantern")
    s.box(c - 3, 3, rear - 1, c - 1, 4, rear - 1, "glass_pane", east="true", west="true")
    s.block(c, 0, depth // 2, "ochre_froglight")
    # The ladder opens into the rear guard room above the ground floor.
    s.box(c - 2, 8, rear - 5, c + 2, 10, rear - 2, "air")
    s.box(c + 1, 8, rear - 1, c + 1, 9, rear - 1, "ladder", facing="north")
    s.block(c - 2, 8, rear - 4, "lantern")
    return [(4, 1, 11), (right - 4, 1, 15)]


def ash_tribunal(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    walls(s, 2, right - 2, 3, rear, 8, RED)
    s.box(c - 2, 1, 3, c + 2, 5, 3, "air")
    paired_doors(s, c - 1, 0, 3, "dark_oak")
    for wall in (2, right - 2):
        for z in (3, 9, 15, rear):
            stone_pier(s, wall, z, 9, BASALT)
        for z in (6, 12, 18):
            s.box(wall, 2, z - 1, wall, 7, z + 1, "red_stained_glass_pane", north="true", south="true")
            outer = wall + (-1 if wall < c else 1)
            for dz in (-2, 2):
                s.box(outer, 2, z + dz, outer, 6, z + dz, "polished_basalt", axis="y")
                s.block(
                    outer,
                    7,
                    z + dz // 2,
                    "polished_blackstone_brick_stairs",
                    facing="north" if dz < 0 else "south",
                    half="top",
                )
            s.block(outer, 8, z, TRIM)
            s.block(wall, 1, z, "shroomlight")
    for x in (c - 3, c + 3):
        s.box(x, 1, 2, x, 6, 2, BASALT)
        s.block(x, 3, 1, "red_wall_banner", facing="north")
        for h in range(3):
            xp = x + (h if x < c else -h)
            s.block(
                xp, 6 + h, 2, "polished_blackstone_brick_stairs", half="top", facing="west" if x < c else "east"
            )
    s.box(c - 1, 9, 2, c + 1, 9, 2, BRICK)
    for x in (c - 5, c + 5):
        s.block(x, 1, 2, TRIM)
        soul_lantern(s, x, 2, 2)
    s.box(1, 9, 2, right - 1, 9, rear + 1, BRICK)
    merlons(s, 1, right - 1, 2, rear + 1, 10)
    s.box(c - 1, 0, 3, c + 1, 0, rear - 4, "polished_blackstone")
    for x0, x1 in ((3, c - 3), (c + 3, right - 3)):
        for z in (7, 10, 13, 16):
            s.box(x0, 1, z, x1, 1, z, "dark_oak_stairs", facing="south")
            s.block(x0 if x1 < c else x1, 2, z, "dark_oak_trapdoor", half="bottom")
    s.box(c - 4, 1, rear - 4, c + 4, 1, rear - 1, BRICK)
    s.box(c - 2, 1, rear - 5, c + 2, 1, rear - 5, "polished_blackstone_brick_stairs", facing="south")
    s.box(c - 2, 2, rear - 2, c + 2, 2, rear - 2, "dark_oak_planks")
    s.block(c, 2, rear - 1, "dark_oak_stairs", facing="south")
    s.block(c, 3, rear - 1, "dark_oak_trapdoor", open="true", facing="north")
    for x in (c - 4, c + 4):
        s.block(x, 5, rear - 1, "red_wall_banner", facing="north")
        for z in (6, depth // 2, rear - 4):
            pendant(s, x, 9, z, 4)
    for x in (c - 6, c + 6):
        s.box(x - 1, 2, 3, x + 1, 7, 3, "nether_bricks")
        s.block(x, 6, 2, "red_wall_banner", facing="north")
        s.block(x, 2, 2, TRIM)
        soul_lantern(s, x, 3, 2)
    for x in (c - 2, c + 2):
        for z in (5, 14, rear - 5):
            s.block(x, 0, z, "ochre_froglight")
            s.block(x, 1, z, "dark_oak_trapdoor", half="bottom")
    return [(3, 1, rear - 3), (right - 3, 1, rear - 3)]


BONDED_BUILDINGS = {
    "battery": obsidian_battery,
    "bastion": blackstone_bastion,
    "reliquary": soul_reliquary,
    "belfry": cracked_belfry,
    "redoubt": iron_redoubt,
    "tribunal": ash_tribunal,
}


def bonded(s, name, width, depth):
    s.box(1, 0, 2, width - 2, 0, depth - 1, BRICK)
    s.box(width // 2 - 2, 0, 0, width // 2 + 2, 0, 3, "polished_blackstone")
    return BONDED_BUILDINGS[name](s, width, depth)


def cinder_citadel(s, width, depth):
    c, right, rear = width // 2, width - 1, depth - 2
    s.box(1, 0, 2, right - 1, 0, rear, BRICK)
    s.box(c - 2, 0, 0, c + 2, 0, depth - 1, "polished_blackstone")
    walls(s, 3, right - 3, 4, rear - 1, 9, "nether_bricks")
    for x in (3, right - 3):
        for z in (4, depth // 2, rear - 1):
            stone_pier(s, x, z, 10, BRICK)
        for z in (7, 12, rear - 5):
            recessed_windows(s, x, z, z + 1, "orange_stained_glass_pane", "nether_brick_slab")
            s.box(x, 1, z, x, 1, z + 1, "shroomlight")
    for z in (4, rear - 1):
        s.box(c - 2, 1, z, c + 2, 4, z, "air")
        paired_doors(s, c - 1, 0, z, "dark_oak")
    portico(s, c, 2, 6, BRICK)
    for x in (c - 5, c + 5):
        s.box(x, 1, 3, x, 7, 3, BASALT)
        s.block(x, 5, 2, "red_wall_banner", facing="north")
    s.box(2, 10, 3, right - 2, 10, rear, BRICK)
    s.box(3, 11, 4, right - 3, 11, rear - 1, "nether_brick_slab", type="bottom")
    for x in (4, right - 4):
        for z in (5, rear - 3):
            battlement_tower(s, x, z, 14)
            for y in (3, 8):
                s.box(x, y, z - 1, x, y + 2, z - 1, "shroomlight")
                s.box(x, y, z - 2, x, y + 2, z - 2, "iron_bars", east="true", west="true")
    # Set back the central keep behind the lower gatehouse, giving each tier its own silhouette.
    for half, front, back, lo, hi in (
        (6, 7, rear - 4, 11, 13),
        (4, 10, rear - 5, 14, 17),
        (3, 12, rear - 6, 18, 20),
    ):
        s.box(c - half, lo, front, c + half, hi, back, "nether_bricks")
        for x in (c - half, c + half):
            for z in (front, back):
                s.box(x, lo, z, x, hi + 1, z, BRICK)
        s.box(
            c - half - 1,
            hi + 1,
            front - 1,
            c + half + 1,
            hi + 1,
            back + 1,
            "polished_blackstone_brick_slab",
            type="top",
        )
        s.box(c - 1, lo, front, c + 1, hi, front, "shroomlight")
        s.box(c - 1, lo, front - 1, c + 1, hi, front - 1, "iron_bars", east="true", west="true")
    for x in (c - 2, c + 2):
        s.block(x, 22, 12, BRICK)
        soul_lantern(s, x, 23, 12)
    mid = depth // 2
    # Four working chambers share a gilded processional aisle and an independent rear exit.
    for x in (c - 3, c + 3):
        for a, b in ((6, mid - 3), (mid + 3, rear - 3)):
            s.box(x, 1, a, x, 3, b, "nether_bricks")
            s.box(x, 4, a, x, 4, b, "red_nether_brick_slab", type="bottom")
    for a, b in ((4, c - 4), (c + 4, right - 4)):
        for z in (mid - 1, mid + 1):
            s.box(a, 1, z, b, 2, z, "nether_bricks")
    for x in (c - 2, c + 2):
        s.box(x, 0, 5, x, 0, rear - 2, "gilded_blackstone")
    for z in (7, mid, rear - 5):
        s.block(c, 0, z, "chiseled_tuff")
        s.block(c + 1, 0, z, "ochre_froglight")
    s.block(c, 1, mid, "chiseled_polished_blackstone")
    s.block(c, 2, mid, "soul_campfire", lit="true")
    for x in (5, 7):
        s.box(x, 1, 7, x, 2, 9, "barrel", facing="east")
    s.box(5, 1, rear - 3, c - 4, 1, rear - 3, "blast_furnace", facing="north", lit="true")
    s.block(6, 1, rear - 5, "anvil", facing="east")
    s.box(c + 5, 1, rear - 3, right - 5, 3, rear - 3, "bookshelf")
    s.block(right - 6, 1, rear - 5, "enchanting_table")
    s.box(c + 5, 1, 7, right - 5, 1, 7, "warped_planks")
    for x in (c + 5, right - 5):
        s.block(x, 2, 7, "brewing_stand")
    for x in (c - 5, c + 5):
        for z in (8, mid, rear - 5):
            pendant(s, x, 10, z, 5)
    for x in (c - 5, c + 5):
        s.box(x, 2, 3, x, 4, 3, "nether_bricks")
        s.block(x, 4, 2, "red_wall_banner", facing="north")
        s.block(x, 3, 4, "shroomlight")
    for x in (c - 6, c + 6):
        s.block(x, 9, 4, TRIM)
        soul_lantern(s, x, 10, 4)
    return [(6, 1, 11), (right - 6, 1, 10), (c + 5, 1, rear - 5)]


# Local coordinates and firing direction beneath the chosen canopies, roofs and beams.
SENTRY_MOUNTS = {
    "forge": [(10, 4, 2, "east"), (12, 4, 2, "west"), (4, 6, 5, "south"), (18, 6, 9, "west"),
              (5, 6, 14, "east"), (17, 6, 19, "north"), (21, 3, 19, "north")],
    "exchange": [(5, 8, 12, "east"), (15, 8, 12, "west"), (3, 8, 7, "south"), (17, 8, 11, "west"),
                 (3, 8, 17, "east"), (17, 8, 20, "north"), (5, 4, 1, "east"), (15, 4, 1, "west")],
    "quartz": [(10, 4, 2, "east"), (12, 4, 2, "west"), (4, 6, 5, "south"), (18, 6, 8, "west"),
               (6, 6, 12, "east"), (17, 6, 17, "north"), (21, 3, 17, "north")],
    "slag": [(5, 6, 3, "east"), (13, 6, 3, "west"), (4, 5, 8, "east"), (14, 5, 11, "west"),
             (7, 5, 15, "south"), (11, 5, 19, "north"), (6, 6, 3, "south")],
    "reservoir": [(6, 5, 3, "east"), (16, 5, 3, "west"), (6, 5, 12, "east"), (16, 5, 12, "west"),
                  (9, 5, 12, "south"), (13, 5, 12, "north"), (2, 5, 9, "south"), (20, 5, 16, "north")],
    "pilgrim": [(4, 7, 3, "south"), (12, 7, 3, "south"), (4, 7, 8, "east"), (12, 7, 13, "west"),
                (4, 7, 18, "east"), (12, 7, 25, "north"), (4, 7, 25, "north")],
    "docks": [(6, 8, 3, "south"), (14, 8, 3, "south"), (5, 8, 9, "east"), (15, 8, 9, "west"),
              (5, 8, 15, "east"), (15, 8, 15, "west"), (6, 4, 7, "south"), (14, 4, 14, "north")],
    "battery": [(6, 5, 2, "east"), (16, 5, 2, "west"), (7, 5, 8, "east"), (15, 5, 10, "west"),
                (6, 5, 15, "east"), (16, 5, 16, "west"), (7, 5, 18, "east"), (15, 5, 18, "west")],
    "bastion": [(9, 4, 2, "east"), (13, 4, 2, "west"), (5, 7, 7, "east"), (17, 7, 7, "west"),
                (8, 7, 12, "east"), (15, 7, 17, "north"), (8, 7, 19, "east"), (16, 7, 19, "north")],
    "reliquary": [(7, 5, 2, "east"), (11, 5, 2, "west"), (5, 5, 7, "east"), (13, 5, 8, "west"),
                  (5, 5, 13, "east"), (13, 5, 15, "west"), (8, 5, 18, "north")],
    "belfry": [(4, 5, 4, "east"), (16, 5, 4, "west"), (5, 5, 8, "east"), (15, 5, 8, "west"),
               (4, 5, 11, "east"), (16, 5, 11, "west"), (9, 5, 19, "north"), (11, 5, 19, "north")],
    "redoubt": [(9, 4, 2, "east"), (13, 4, 2, "west"), (6, 6, 6, "east"), (16, 6, 6, "west"),
                (6, 6, 12, "east"), (16, 6, 14, "west"), (8, 6, 19, "north"), (14, 6, 19, "north")],
    "tribunal": [(7, 8, 4, "east"), (13, 8, 4, "west"), (5, 8, 8, "east"), (15, 8, 8, "west"),
                 (5, 8, 14, "east"), (15, 8, 14, "west"), (8, 8, 20, "north"), (12, 8, 20, "north")],
    "citadel": [(11, 5, 2, "east"), (15, 5, 2, "west"), (9, 9, 9, "east"), (17, 9, 9, "west")],
}


def add_sentry_anchors(s, design):
    # Replace small sections of slab roofs with solid mounting surfaces.
    if design in ("forge", "quartz"):
        for x, y, z, _ in SENTRY_MOUNTS[design][2:6]:
            s.block(x, y + 1, z, BRICK if design == "forge" else "quartz_bricks")
    if design == "exchange":
        for x, y, z, _ in SENTRY_MOUNTS[design][2:]:
            s.block(x, y + 1, z, "warped_planks")
    if design == "slag":
        # Brackets reach from the side walls over the troughs to the dry aisle.
        for x, y, z, _ in SENTRY_MOUNTS[design][2:6]:
            wall = 3 if x < s.size[0] // 2 else s.size[0] - 4
            s.box(min(x, wall), y + 1, z, max(x, wall), y + 1, z, BRICK)


def sentry_mounts(s, design):
    mounts = SENTRY_MOUNTS[design]
    positions = [(x, y, z) for x, y, z, _ in mounts]
    expected = (4,) if design == "citadel" else (7, 8)
    if len(mounts) not in expected or len(set(positions)) != len(mounts):
        raise ValueError((design, "invalid sentry mount count"))
    anchors = {BRICK, RED, BASALT, "nether_bricks", "quartz_bricks", "smooth_quartz",
               "warped_planks", "obsidian", "gold_block"}
    for x, y, z in positions:
        local = s.blocks.get((x, y, z), ("air",))[0]
        support = s.blocks.get((x, y + 1, z), ("air",))[0]
        if local != "air" or support not in anchors:
            raise ValueError((design, (x, y, z), "blocked or unsupported sentry mount", local, support))
    return [{"pos": [x, y, z], "facing": facing} for x, y, z, facing in mounts]

"""1×1 redstone dice exhibit for both interior and window-side laboratory slots."""

from frostfield_lab_materials import BASE, CEILING, CEILING_Y, CLEAR, WHITE, YELLOW
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)

# CZM_TNT46 / Jim_Sama's 60-block dice, turned to face the north entrance.
# The bottom layer is flush with the floor. Rows run north to south, and columns run west to east.
# Use unpowered observers because structure NBT does not carry their scheduled reset ticks.
MACHINE_LAYERS = (
    ("111", "132", "263", "372", "184"),
    ("AFA", "1GB", "JHC", "KG4", "1IE"),
    ("FAF", "111", "212", "LJG", "ME6"),
    ("AFA", "KQ1", "JRN", "K8O", ".6P"),
)
MACHINE_STATES = {
    "1": (WHITE, {}),
    "2": ("observer", {"facing": SOUTH}),
    "3": ("note_block", {}),
    "4": ("observer", {"facing": WEST}),
    "6": ("hopper", {"facing": "down", "enabled": "false"}),
    "7": ("observer", {"facing": NORTH}),
    "8": ("observer", {"facing": EAST}),
    "A": ("redstone_lamp", {"lit": "true"}),
    "B": ("lantern", {"hanging": "true"}),
    "C": ("redstone_wire", {"east": "side", "west": "side"}),
    "E": ("dropper", {"facing": "up", "triggered": "true"}),
    "F": ("redstone_lamp", {}),
    "G": ("observer", {"facing": "down"}),
    "H": ("redstone_wire", {"east": "side", "west": "side", "power": "1"}),
    "I": ("comparator", {"facing": EAST, "powered": "true"}),
    "J": ("comparator", {"facing": SOUTH, "mode": "subtract", "powered": "true"}),
    "K": ("barrel", {"facing": "up"}),
    "L": ("redstone_wire", {"east": "side", "south": "side"}),
    "M": ("redstone_wire", {"north": "side", "south": "side", "power": "1"}),
    "N": ("potted_allium", {}),
    "O": ("note_block", {"instrument": "basedrum", "note": "2"}),
    "P": ("redstone_wall_torch", {"facing": SOUTH}),
    "Q": ("comparator", {"facing": WEST, "mode": "subtract", "powered": "true"}),
    "R": ("redstone_wire", {"north": "side", "west": "side", "power": "1"}),
}

SHOVEL = "wooden_shovel"
GLASS = "white_stained_glass"
THREE_SHOVELS = ((0, SHOVEL, 1), (1, SHOVEL, 1), (2, SHOVEL, 1), (3, GLASS, 55))
# The barrels, hoppers and droppers are circuit components. Their inventories set the analog signals.
MACHINE_ITEMS = {
    (4, 0, 4): (),
    (3, 1, 5): THREE_SHOVELS,
    (5, 1, 6): ((1, GLASS, 1),),
    (5, 2, 6): ((0, SHOVEL, 1),),
    (4, 2, 6): ((1, "snowball", 1), (2, GLASS, 18)),
    (3, 3, 3): THREE_SHOVELS,
    (3, 3, 5): ((0, SHOVEL, 1), (1, GLASS, 60)),
    (4, 3, 6): ((0, SHOVEL, 1),),
}
COMPARATOR_SIGNALS = {
    (3, 1, 4): 2,
    (4, 1, 6): 1,
    (4, 2, 5): 1,
    (4, 3, 3): 2,
    (3, 3, 4): 1,
}


def build(piece):
    last = CLEAR - 1
    piece.box(0, 0, 0, last, 0, last, CEILING)
    piece.box(3, 0, 0, 5, 0, 1, WHITE)
    for x in (2, 6):
        piece.box(x, 0, 2, x, 0, 6, BASE)
        for z in (2, 6):
            piece.block(x, 0, z, YELLOW)
    piece.box(3, 0, 7, 5, 0, 7, BASE)
    build_dice(piece)
    piece.sign(6, 3, 3, "vel tera", "sul orin", facing=EAST, font="minecraft:alt")
    entrance_panels(piece)
    room_lighting(piece)
    return ((1, 1, 7), (7, 1, 7))


def build_dice(piece):
    for y, layer in enumerate(MACHINE_LAYERS):
        for z, row in enumerate(layer, start=2):
            for x, symbol in enumerate(row, start=3):
                if symbol == ".":
                    continue
                block, properties = MACHINE_STATES[symbol]
                pos = (x, y, z)
                data = None
                if pos in MACHINE_ITEMS:
                    data = {
                        "id": (8, f"minecraft:{block}"),
                        "Items": (9, (10, [
                            {"Slot": (1, slot), "id": (8, f"minecraft:{item}"), "count": (3, count)}
                            for slot, item, count in MACHINE_ITEMS[pos]
                        ])),
                    }
                elif pos in COMPARATOR_SIGNALS:
                    data = {"id": (8, "minecraft:comparator"), "OutputSignal": (3, COMPARATOR_SIGNALS[pos])}
                elif block == "redstone_wire":
                    # Structure loading sorts tagged blocks by height after untagged ones.
                    # Place dust after its supporting barrel and hopper to keep it intact.
                    data = {}
                piece.block(*pos, block, data, **properties)
    # Activate the same note block from the side so the button is within standing reach.
    piece.block(6, 3, 5, "stone_button", face="wall", facing=EAST)


def entrance_panels(piece):
    # Like the optics lab's instrument wall, copper ducts sit between pale caps and a dark sill.
    # The entrance partition supports both panels and leaves the exterior window bays open.
    for left in (0, CLEAR - 3):
        right = left + 2
        piece.box(left, 3, 0, right, 3, 0, "polished_deepslate_slab", type="top")
        for x in (left, right):
            piece.block(x, 4, 0, "waxed_exposed_chiseled_copper")
            piece.block(x, 5, 0, "waxed_exposed_cut_copper")
        piece.box(left + 1, 4, 0, left + 1, 5, 0, "waxed_weathered_copper_grate")
        piece.box(left, 6, 0, right, 6, 0, "smooth_quartz_slab", type="bottom")


def room_lighting(piece):
    # Drop the corner lights to reach the two aisles beside the machine.
    for x, z in ((1, 1), (7, 1), (1, 7), (7, 7)):
        piece.box(x, 5, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, 4, z, "lantern", hanging="true")
    piece.block(4, CEILING_Y, 4, "sea_lantern")

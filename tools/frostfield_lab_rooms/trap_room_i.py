"""B1 1×1 restraint trial. The inside of each bend is sensitive to footsteps."""

from frostfield_lab_materials import BASE, CEILING, CEILING_Y, CLEAR, GRAY, WHITE, YELLOW
from frostfield_sentries import NORTH

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 7, NORTH),)


def build(piece):
    piece.box(0, 0, 0, 8, 0, 8, CEILING)
    piece.box(2, 0, 1, 6, 0, 6, GRAY)
    piece.box(3, 0, 7, 5, 0, 8, BASE)
    for x in (1, 7):
        piece.box(x, 0, 2, x, 0, 6, BASE)
        for z in (2, 6):
            piece.block(x, 0, z, YELLOW)

    test_rig(piece)
    # With the lab's known-shape paste the ore precedes the observer along +Z.
    # A pad of dust extends the run by one block so a runner doesn't pass
    # the potion spawn point in the six ticks before discharge. Both edges
    # fire, so eight bottles cover four full light/dark cycles.
    for x in (2, 6):
        piece.block(x, 0, 2, "deepslate_redstone_ore", lit="false")
        piece.block(x, 0, 3, "observer", facing=NORTH, powered="false")
        piece.block(x, 0, 4, BASE)
        piece.block(x, 1, 4, "redstone_wire", power="0",
                    north="side", south="side", east="side", west="side")
    spray(piece, 2, "levitation", 0, 40)
    spray(piece, 6, "slowness", 3, 100)

    # Just above walking height. Only a jump or a short lift catches the net.
    piece.box(1, 3, 2, 2, 3, 4, "cobweb")
    # The right lane also places snow in the bend and retrieves it on reset.
    dispenser(piece, 7, 0, 4, "up", [{"id": (8, "minecraft:powder_snow_bucket")}])
    lighting(piece)
    return ((4, 1, 8),)


def test_rig(piece):
    # A solid spine separates the two paths, flaring out at the discharge end.
    piece.box(3, 2, 2, 5, 2, 4, WHITE)
    piece.box(3, 1, 2, 5, 1, 4, BASE)
    piece.box(2, 1, 5, 6, 1, 5, BASE)
    piece.box(2, 2, 5, 6, 2, 5, WHITE)
    piece.box(4, 2, 2, 4, 3, 5, GRAY)
    piece.block(4, 2, 2, "waxed_chiseled_copper")
    piece.block(4, 3, 2, YELLOW)
    for x, wall, nozzle, sample, glass in (
        (3, 0, 2, "amethyst_block", "purple_stained_glass"),
        (5, 8, 6, "packed_ice", "light_blue_stained_glass"),
    ):
        piece.block(x, 2, 2, sample)
        piece.box(x, 3, 2, x, 3, 4, glass)
        piece.block(x, 3, 3, sample)
        piece.block(x, 2, 4, "waxed_exposed_chiseled_copper")
        piece.block(x, 3, 5, "waxed_exposed_copper_grate")
        piece.block(nozzle, 2, 5, YELLOW)

        # Wall returns leave two clear blocks around each end of the rig.
        piece.box(wall, 1, 2, wall, 3, 3, BASE)
        piece.box(wall, 2, 2, wall, 2, 3, sample)
        piece.block(wall, 4, 3, "waxed_exposed_copper_grate")
        piece.block(x, 4, 3, "waxed_exposed_copper_grate")
        piece.box(min(wall, x) + 1, 4, 3, max(wall, x) - 1, 4, 3, "chain", axis="x")

        # Reagent counters flank the recessed crate bay.
        piece.box(min(wall, nozzle), 1, 8, max(wall, nozzle), 1, 8, WHITE)
        piece.block(wall, 1, 8, BASE)
        piece.block(wall, 2, 8, sample)
        piece.block(wall, 3, 8, glass)
        piece.block(wall, 4, 8, "waxed_exposed_copper_grate")
        piece.block((wall + nozzle) // 2, 2, 8, "brewing_stand")
        piece.block(nozzle, 1, 8, "cauldron")


def dispenser(piece, x, y, z, facing, items):
    piece.block(x, y, z, "dispenser", {
        "id": (8, "minecraft:dispenser"),
        "Lock": (8, "craftov:trap_room_i"),
        "Items": (9, (10, [
            {"Slot": (1, slot), "count": (3, 1), **item} for slot, item in enumerate(items)
        ])),
    }, facing=facing, triggered="false")


def spray(piece, x, effect, amplifier, ticks):
    contents = {"custom_effects": (9, (10, [{
        "id": (8, "minecraft:" + effect), "amplifier": (1, amplifier), "duration": (3, ticks),
    }]))}
    potion = {
        "id": (8, "minecraft:splash_potion"),
        "components": (10, {"minecraft:potion_contents": (10, contents)}),
    }
    dispenser(piece, x, 1, 5, NORTH, [potion] * 8)


def lighting(piece):
    for x, y, z in ((2, 5, 1), (6, 5, 1), (1, 6, 4), (7, 6, 4), (2, 5, 7), (6, 5, 7)):
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "sea_lantern")

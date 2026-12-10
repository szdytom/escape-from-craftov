"""A 1×1 laboratory demonstrating sticky-piston timing on a two-tick pulse."""

from frostfield_lab_materials import BASE, CEILING, CEILING_Y, CLEAR, WHITE
from frostfield_sentries import EAST, NORTH, SOUTH, WEST

SIZE = (CLEAR, CEILING_Y + 1, CLEAR)
SENTRY_MOUNTS = ((4, CEILING_Y - 1, 7, NORTH),)


def build(piece):
    piece.box(0, 0, 0, 8, 0, 8, CEILING)
    piece.box(0, 0, 0, 8, 0, 0, WHITE)
    piece.box(0, 0, 8, 8, 0, 8, WHITE)
    experiment(piece)
    reset_control(piece)
    room_lighting(piece)
    return ((2, 1, 8),)


def experiment(piece):
    # The solid bench also supports both specimens at the end of their stroke.
    piece.box(2, 1, 4, 6, 1, 5, BASE)
    piece.box(2, 2, 4, 6, 2, 5, "smooth_stone")
    piece.box(2, 1, 4, 3, 1, 4, "waxed_cut_copper")
    piece.box(2, 1, 5, 3, 1, 5, "waxed_oxidized_cut_copper")
    piece.box(7, 1, 2, 7, 1, 3, BASE)
    piece.box(7, 2, 2, 7, 2, 3, "smooth_stone")
    piece.block(7, 3, 2, "smooth_stone")
    piece.block(6, 3, 2, "lever", face="wall", facing=WEST, powered="false")
    piece.sign(6, 2, 2, "tor dara", "nor mera", facing=WEST, font="minecraft:alt")
    piece.sign(
        4, 2, 3, "tervak keldor et", "mertak dorven va", facing=NORTH, font="minecraft:alt",
        top="nervol tareda", bottom="nalvek tarven om",
    )

    # Figure 3: stationary slime blocks cut off the step up from the powered wire.
    # Both slime blocks move together, briefly exposing that step to both outputs.
    piece.block(7, 3, 3, "sticky_piston", facing=SOUTH, extended="false")
    piece.box(7, 3, 4, 7, 3, 5, "slime_block")
    piece.block(7, 1, 5, "redstone_block")
    piece.block(7, 2, 5, "redstone_wire", power="15",
                north="none", south="none", east="none", west="none")
    piece.block(6, 3, 5, "redstone_wire", power="0",
                north="side", south="none", east="none", west="side")
    piece.block(6, 3, 4, "redstone_wire", power="0",
                north="none", south="side", east="none", west="side")
    piece.block(5, 3, 5, "redstone_wire", power="0",
                north="none", south="none", east="side", west="side")
    piece.block(5, 3, 4, "repeater", delay="1", facing=EAST, locked="false", powered="false")
    piece.box(4, 3, 4, 4, 3, 5, "sticky_piston", facing=WEST, extended="false")
    piece.block(3, 3, 4, "gold_block")
    piece.block(3, 3, 5, "diamond_block")


def reset_control(piece):
    # A separate push restores the dropped gold block after the trigger is switched off.
    piece.box(1, 1, 3, 1, 1, 4, BASE)
    piece.box(1, 2, 3, 1, 2, 4, "smooth_stone")
    piece.block(1, 3, 3, "waxed_cut_copper")
    piece.block(1, 3, 2, "stone_button", face="wall", facing=NORTH, powered="false")
    piece.block(1, 3, 4, "piston", facing=EAST, extended="false")
    piece.sign(1, 2, 2, "nor ven", "vek tala", facing=NORTH, font="minecraft:alt")


def room_lighting(piece):
    for x, y, z in ((1, 4, 1), (6, 4, 1), (1, 5, 7), (7, 4, 7)):
        piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
        piece.block(x, y, z, "sea_lantern")
    piece.block(5, CEILING_Y, 3, "sea_lantern")

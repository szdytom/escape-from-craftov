"""Three-stop laboratory shaft assembled from the supplied observation elevator."""

from pathlib import Path

from frostfield_lab_materials import BLACK, CEILING, PITCH, QUARTZ, WHITE, YELLOW
from structure_nbt import read_structure


MODULES = Path(__file__).with_name("frostfield_elevator")
LANDING = 7


def install_module(piece, name, base):
    # The original circuitry follows Jim_Sama's seamless observation elevator.
    # Wire connections are saved in the station NBTs for update-free placement.
    module = read_structure((MODULES / f"{name}.nbt").read_bytes())
    for entry in module["blocks"]:
        x, y, z = entry["pos"]
        state = module["palette"][entry["state"]]
        piece.block(x + 2, y + base, z, state["Name"], **state.get("Properties", {}))


def build_laboratory_elevator(world, structure):
    roof = LANDING + 3 * PITCH
    piece = structure(9, roof + 1, 9)
    piece.box(0, 0, 0, 8, roof, 8, "air")

    for x in (0, 8):
        piece.box(x, 0, 0, x, roof - 1, 8, WHITE)
    piece.box(0, roof - 1, 0, 8, roof - 1, 8, CEILING)
    piece.box(0, roof, 0, 8, roof, 8, QUARTZ)

    # The station facade sits against the car's travel path. Glazed terracotta
    # keeps the moving slime and honey from picking up the center of the wall.
    piece.box(0, 0, 8, 8, roof - 2, 8, WHITE)
    piece.box(3, 0, 8, 5, roof - 2, 8, "white_glazed_terracotta", facing="north")
    for stop in range(3):
        floor = LANDING + stop * PITCH
        for left, right in ((0, 1), (7, 8)):
            piece.box(left, floor - 1, 0, right, floor - 1, 8, CEILING)
            piece.box(left, floor, 0, right, floor, 8, WHITE)
            piece.box(left, floor + 1, 8, right, floor + 1, 8, BLACK)
        piece.box(3, floor + 1, 8, 5, floor + 3, 8, "air")
        piece.box(3, floor + 4, 8, 5, floor + 4, 8, "yellow_glazed_terracotta", facing="south")
        for x in (1, 7):
            piece.block(x, floor + 3, 8, "sea_lantern")
        for x in (2, 6):
            piece.block(x, floor + 4, 8, YELLOW)

    for stop, name in enumerate(("bottom", "middle", "top")):
        install_module(piece, name, stop * PITCH)
    install_module(piece, "car", PITCH)
    world["data/craftov/structure/snow/facility/lab/elevator.nbt"] = piece.encode()

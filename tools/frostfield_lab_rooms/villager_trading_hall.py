"""Windowless trading hall with two banks of independent redstone booths."""

from frostfield_lab_materials import BASE, CEILING, CEILING_Y, CLEAR, GRAY, WHITE

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, 2 * CLEAR + 1)
FRAME = "waxed_exposed_cut_copper"
TRIM = "waxed_oxidized_cut_copper"
GLASS = "cyan_stained_glass"
STATIONS = (3, 7, 11, 15)
WORKSTATIONS = (
    ("fletching_table", "cartography_table", "loom", "smithing_table"),
    ("smoker", "blast_furnace", "barrel", "fletching_table"),
)


def build(piece):
    piece.box(0, 0, 0, 18, 0, 18, CEILING)
    piece.box(2, 0, 1, 16, 0, 2, WHITE)
    piece.box(2, 0, 16, 16, 0, 17, WHITE)
    for x in (0, 18):
        piece.box(x, 0, 1, x, 0, 17, GRAY)

    loading_gallery(piece)
    for row, (front, step) in enumerate(((4, 1), (14, -1))):
        piece.box(2, 1, front - step, 16, 1, front - step, TRIM)
        for x in range(2, 17):
            piece.block(x, 1, front - 2 * step, "polished_andesite_stairs",
                        facing="south" if step > 0 else "north", half="bottom", shape="straight")
        for x, workstation in zip(STATIONS, WORKSTATIONS[row]):
            booth(piece, x, front, step, workstation)

    for x in (3, 14):
        piece.box(x, 1, 1, x + 1, 2, 1, BASE)
        piece.box(x, 3, 1, x + 1, 3, 1, FRAME)
    piece.sign(3, 2, 0, "mer sai", "rai mera", facing="north", font="minecraft:alt")
    piece.sign(
        14, 2, 0, "velmar vekora na", "nerkan vortel va", facing="north", font="minecraft:alt",
        top="turven melkor da", bottom="kalvan dorvek tu",
    )
    piece.box(7, 1, 17, 11, 2, 17, BASE)
    piece.box(7, 3, 17, 11, 3, 17, TRIM)
    room_lighting(piece)
    return ((4, 1, 18), (14, 1, 18))


def loading_gallery(piece):
    piece.box(2, 3, 7, 16, 3, 11, "waxed_oxidized_copper_grate")
    for z in (8, 9, 10):
        for offset in range(3):
            for x, facing in ((offset, "east"), (18 - offset, "west")):
                for y in range(1, offset + 1):
                    piece.block(x, y, z, BASE)
                piece.block(x, offset + 1, z, "polished_deepslate_stairs",
                            facing=facing, half="bottom", shape="straight")
    for x in (5, 9, 13):
        piece.box(x, 1, 8, x, 2, 10, BASE)
        piece.box(x, 3, 8, x, 3, 10, TRIM)


def booth(piece, x, front, step, workstation):
    cell = front + step
    rear = front + 2 * step
    gallery = front + 3 * step
    public = "north" if step > 0 else "south"
    inward = "south" if step > 0 else "north"

    # The job site is within reach of the villager and doubles as the public counter.
    piece.box(x, 1, front, x, 2, front, WHITE)
    piece.block(x, 3, front, workstation)
    # Keep the workspace over the job site open for pathfinding. The fireproof
    # sign beyond the counter stops lava at the public edge of the window.
    piece.block(x, 4, front - step, "warped_wall_sign", facing="west", waterlogged="false")
    piece.block(x, 5, front, FRAME)
    piece.box(x, 1, cell, x, 2, cell, "iron_block")
    piece.block(x, 3, cell, "stone_pressure_plate", powered="false")
    piece.block(x, 6, cell, GLASS)

    # An open fence gate leaves the full width clear for the villager's approach.
    # The plate inverts the torch below the sill and keeps the gate shut while occupied.
    piece.block(x, 1, rear, WHITE)
    piece.block(x, 2, rear, "redstone_wall_torch", facing=inward, lit="true")
    piece.block(x, 3, rear, "iron_block")
    piece.block(x, 4, rear, "warped_fence_gate", facing=inward, open="true",
                powered="true", in_wall="false")
    piece.block(x, 6, rear, FRAME)
    piece.sign(x, 6, gallery, "rai dara", "rai tera", facing=inward, font="minecraft:alt")

    piece.box(x - 1, 1, cell, x - 1, 5, cell, WHITE)
    piece.box(x - 1, 3, rear, x - 1, 5, rear, FRAME)
    loaded_dispenser(piece, x - 1, 4, cell, "east", "lava_bucket")
    piece.block(x - 1, 5, cell, "red_terracotta")
    piece.block(x - 1, 5, front, "stone_button", face="wall", facing=public, powered="false")
    piece.sign(x - 1, 4, front, "mer vosh", "mer ven", facing=public, font="minecraft:alt")
    zombie_lift(piece, x + 1, front, step, public, inward)


def zombie_lift(piece, x, front, step, public, inward):
    cell = front + step
    rear = front + 2 * step
    control = front - step
    piece.block(x, 0, cell, "soul_sand")
    piece.box(x + 1, 1, cell, x + 1, 5, cell, TRIM)
    piece.box(x, 1, rear, x, 5, rear, GLASS)
    for y in (4, 5):
        piece.block(x, y, rear + step, "ladder", facing=inward, waterlogged="false")
    piece.box(x, 3, front, x, 5, front, GLASS)
    # This narrow sill keeps the adults separated and leaves their eye line open.
    piece.block(x, 3, cell, "iron_trapdoor", facing="east", half="bottom",
                open="true", powered="false", waterlogged="false")
    piece.block(x, 4, cell, "warped_wall_sign", facing="west", waterlogged="false")
    piece.block(x, 5, cell, "warped_trapdoor", facing=public, half="bottom",
                open="false", powered="false", waterlogged="false")
    for y in (1, 2):
        loaded_dispenser(piece, x, y, front, inward, "water_bucket")
    # The floor button powers the upper dispenser directly and the lower one
    # through its solid support. Two source blocks form the soul-sand column.
    piece.block(x, 1, control, "cyan_terracotta")
    piece.block(x, 2, control, "stone_button", face="floor", facing=public, powered="false")
    piece.block(x, 4, control, GLASS)
    piece.sign(x, 5, control, "sul orin", "sul tala", facing=public, font="minecraft:alt")


def loaded_dispenser(piece, x, y, z, facing, bucket):
    piece.block(x, y, z, "dispenser", {
        "id": (8, "minecraft:dispenser"),
        "Items": (9, (10, [{"Slot": (1, 0), "id": (8, f"minecraft:{bucket}"), "count": (3, 1)}])),
    }, facing=facing, triggered="false")


def room_lighting(piece):
    for z, y, xs in ((1, 5, (2, 6, 11, 16)), (4, 7, (9,)),
                     (6, 5, (0, 18)), (7, 3, (5, 12)), (9, 10, (4, 14)),
                     (11, 3, (5, 12)), (12, 5, (0, 18)), (14, 7, (9,)),
                     (17, 5, (2, 6, 11, 16))):
        for x in xs:
            if y not in (3, CEILING_Y):
                piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
            piece.block(x, y, z, "sea_lantern")

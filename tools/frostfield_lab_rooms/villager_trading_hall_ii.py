"""Two-block-pitch piston booths under a shared zombie cart track per bank."""

from frostfield_lab_materials import BASE, CEILING, CEILING_Y, CLEAR, GRAY, WHITE

SIZE = (2 * CLEAR + 1, CEILING_Y + 1, 2 * CLEAR + 1)
GLASS = "light_blue_stained_glass"
RAIL = "dark_prismarine"
STATIONS = range(2, 17, 2)
BOOSTS = (4, 8, 12, 16)


def build(piece):
    piece.box(0, 0, 0, 18, 0, 18, CEILING)
    piece.box(0, 0, 10, 18, 0, 12, GRAY)
    for z in (5, 17):
        piece.box(1, 0, z, 17, 0, z, WHITE)
    for x in (4, 12):
        piece.box(x, 1, 2, x + 2, 2, 2, BASE)
        piece.box(x, 3, 2, x + 2, 3, 2, RAIL)
    for x in (1, 17):
        piece.box(x, 1, 3, x, 2, 5, BASE)
        piece.box(x, 3, 3, x, 3, 5, RAIL)
    piece.sign(5, 2, 1, "mer sai", "rai tala", facing="north", font="minecraft:alt")
    piece.sign(
        13, 2, 1, "tarven kelvak no", "tarem vorlak da", facing="north", font="minecraft:alt",
        top="kardel merovan", bottom="norvan vekter am",
    )

    service_walk(piece)
    for front, inward in ((6, "south"), (16, "north")):
        step = 1 if inward == "south" else -1
        outward = "north" if step > 0 else "south"
        for x in STATIONS:
            booth(piece, x, front, step, inward, outward)
        track(piece, front + 2 * step, step, inward)
    lighting(piece)
    return ((4, 1, 18), (14, 1, 18))


def service_walk(piece):
    deck = "waxed_oxidized_copper_grate"
    piece.box(2, 3, 10, 17, 3, 12, deck)
    piece.block(0, 3, 13, deck)
    # Leave a full landing after the north track beam so it clears the first step.
    for offset in range(3):
        z = 10 + offset
        if offset:
            piece.box(0, 1, z, 1, offset, z, BASE)
        piece.box(0, offset + 1, z, 1, offset + 1, z, "polished_deepslate_stairs",
                  facing="south", half="bottom", shape="straight")
    for x in (5, 9, 13):
        piece.box(x, 1, 11, x, 2, 11, BASE)
        piece.block(x, 3, 11, RAIL)


def booth(piece, x, front, step, inward, outward):
    cell = front + step
    rear = front + 2 * step
    # The rear piston is level with the loading floor when idle. The plate
    # strongly powers its own support and extends the piston behind the villager.
    piece.block(x, 0, front, "magma_block")
    piece.block(x, 1, front, "lectern", facing=outward, has_book="false", powered="false")
    piece.block(x, 0, cell, "iron_block")
    piece.block(x, 1, cell, "stone_pressure_plate", powered="false")
    piece.block(x, 0, rear, "piston", facing="up", extended="false")

    # The divider at each odd x points into just the booth on its west.
    for divider in (x - 1, x + 1):
        piece.block(divider, 2, rear, GLASS)
        piece.box(divider, 3, cell, divider, 4, cell, GLASS)
        piece.block(divider, 1, cell, WHITE)
    if x == STATIONS.start:
        piece.block(x - 1, 2, cell, GLASS)
    dispenser(piece, x + 1, 2, cell, "west", "lava_bucket")
    piece.block(x + 1, 2, front, "stone_button", face="wall", facing=outward, powered="false")
    piece.block(x + 1, 3, front, "red_terracotta")

    # The source sits below the track. The front and rear signs retain the
    # flowing water, leaving enough clearance for the villager to walk in.
    dispenser(piece, x, 3, front, inward, "water_bucket")
    piece.block(x, 3, front - step, "stone_button", face="wall", facing=outward, powered="false")
    piece.block(x, 4, front, "redstone_lamp", lit="false")
    piece.block(x, 2, front, "warped_hanging_sign", rotation="4", attached="false", waterlogged="false")
    piece.block(x, 2, rear, "warped_wall_sign", facing="west", waterlogged="false")
    # The slab limits swim height below the rail lip while leaving the eye
    # line clear in both directions across the upper opening.
    piece.box(x - 1, 5, cell, x + 1, 5, cell, "dark_prismarine_slab", type="top", waterlogged="false")


def dispenser(piece, x, y, z, direction, bucket):
    piece.block(x, y, z, "dispenser", {
        "id": (8, "minecraft:dispenser"),
        "Items": (9, (10, [{"Slot": (1, 0), "id": (8, f"minecraft:{bucket}"), "count": (3, 1)}])),
    }, facing=direction, triggered="false")


def track(piece, rear, step, inward):
    piece.box(0, 3, rear, 18, 3, rear, "waxed_cut_copper")
    for x in range(1, 18):
        if x in BOOSTS or x in (1, 17):
            piece.block(x, 4, rear, "powered_rail", shape="east_west", powered="true", waterlogged="false")
        else:
            piece.block(x, 4, rear, "rail", shape="east_west", waterlogged="false")
    for x in BOOSTS:
        piece.block(x, 3, rear, "redstone_block")
    for x in (0, 18):
        piece.block(x, 4, rear, "yellow_concrete")
    for x in (1, 17):
        stop = rear + step
        piece.block(x, 4, stop, "yellow_concrete")
        piece.block(x, 4, stop + step, "lever", face="wall", facing=inward, powered="true")
        piece.block(x, 5, stop, RAIL)
        piece.sign(x, 5, stop + step, "vek sai", "tor tera", facing=inward, font="minecraft:alt")
    piece.box(2, 5, rear + step, 16, 5, rear + step, GLASS)
    piece.box(1, 7, rear, 17, 7, rear, "dark_prismarine_slab", type="bottom", waterlogged="false")


def lighting(piece):
    fixtures = (
        (0, 4, (10,)), (1, 5, (2, 6, 17)), (2, CEILING_Y, (14,)),
        (3, 6, (3,)), (5, 4, (13,)), (5, 5, (7,)), (7, 4, (0, 18)),
        (11, 3, (4, 6, 10, 15)), (11, 7, (18,)), (11, CEILING_Y, (4, 11, 13)),
        (15, 4, (0,)), (17, 5, (7,)), (18, 4, (2, 11, 15, 18)),
        (18, CEILING_Y, (14,)),
    )
    for z, y, xs in fixtures:
        for x in xs:
            if y not in (3, CEILING_Y):
                piece.box(x, y + 1, z, x, CEILING_Y - 1, z, "chain", axis="y")
            piece.block(x, y, z, "sea_lantern")

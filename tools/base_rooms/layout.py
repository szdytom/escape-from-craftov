"""Join the five furnished rooms along their shared walls."""

from . import bedroom, hall, merchant, shooting_range, warehouse

SIZE = (41, 8, 25)
SPAWN = (18, 1, 20)
TRADER = (1, 1, 12)
STATIONS = {"tasks": (13, 2, 4), "departure": (23, 2, 4)}
ROOMS = (
    ("hall", hall, (8, 0, 0)),
    ("shooting_range", shooting_range, (28, 0, 0)),
    ("bedroom", bedroom, (0, 0, 0)),
    ("warehouse", warehouse, (0, 0, 16)),
    ("merchant", merchant, (0, 0, 10)),
)


def build(structure, pieces):
    base = structure(*SIZE)
    base.box(0, 0, 0, 40, 7, 24, "air")
    base.box(0, 7, 0, 40, 7, 24, "birch_planks")
    for name, _, (dx, dy, dz) in ROOMS:
        room = pieces[name]
        for (x, y, z), block in room.blocks.items():
            base.blocks[x + dx, y + dy, z + dz] = block
        for entity in room.entities:
            x, y, z = entity["pos"][1][1]
            data = entity["nbt"][1].copy()
            tags = data.get("Tags", (9, (8, ())))[1][1]
            data["Tags"] = (9, (8, (*tags, "craftov_base_furniture")))
            for axis, offset in zip(("TileX", "TileY", "TileZ"), (dx, dy, dz)):
                if axis in data:
                    data[axis] = (3, data[axis][1] + offset)
            base.entity((x + dx, y + dy, z + dz), data)
    return base

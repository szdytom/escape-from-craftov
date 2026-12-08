"""Build room templates and their markers from one module per room ID."""

from importlib import import_module
from pkgutil import iter_modules

from frostfield_lab_materials import CEILING, CEILING_Y
from frostfield_sentries import sentry_mounts
from ._gourd_room import build_crop_wall_devices


def build_laboratory_rooms(world, structure, encode_json):
    build_crop_wall_devices(world, structure)
    loot, sentries, paintings = {}, {}, {}
    names = sorted(entry.name for entry in iter_modules(__path__)
                   if not entry.ispkg and not entry.name.startswith("_"))
    for name in names:
        room = import_module(f".{name}", __name__)
        piece = structure(*room.SIZE)
        loot[name] = room.build(piece)
        mounts = getattr(room, "SENTRY_MOUNTS", ())
        sentries[name] = sentry_mounts(piece, name, mounts, shared_ceiling={CEILING_Y: CEILING})
        art = getattr(room, "PAINTINGS", ())
        if art:
            paintings[name] = art
        alternatives = []
        for build in getattr(room, "ALTERNATE_PALETTES", ()):
            variant = structure(*room.SIZE)
            if build(variant) != loot[name]:
                raise ValueError(f"{name} palettes must share their loot positions")
            sentry_mounts(variant, name, mounts, shared_ceiling={CEILING_Y: CEILING})
            alternatives.append(variant)
        world[f"data/craftov/structure/snow/facility/lab/rooms/{name}.nbt"] = piece.encode(*alternatives)

    world["data/craftov/craftov/snow_lab_loot.json"] = encode_json(loot)
    world["data/craftov/craftov/snow_lab_paintings.json"] = encode_json(paintings)
    return sentries

"""Build room templates and their markers from one module per room ID."""

from importlib import import_module
from pkgutil import iter_modules

from frostfield_lab_materials import CEILING, CEILING_Y
from frostfield_sentries import sentry_mounts
from ._gourd_room import build_crop_wall_devices


def build_laboratory_rooms(world, structure, encode_json):
    build_crop_wall_devices(world, structure)
    crate_candidates, sentries, paintings = {}, {}, {}
    names = sorted(entry.name for entry in iter_modules(__path__)
                   if not entry.ispkg and not entry.name.startswith("_"))
    for name in names:
        room = import_module(f".{name}", __name__)
        piece = structure(*room.SIZE)
        candidates = room.build(piece)
        validate_crate_candidates(piece, name, candidates)
        crate_candidates[name] = candidates
        mounts = getattr(room, "SENTRY_MOUNTS", ())
        sentries[name] = sentry_mounts(piece, name, mounts, shared_ceiling={CEILING_Y: CEILING})
        art = getattr(room, "PAINTINGS", ())
        if art:
            paintings[name] = art
        alternatives = []
        for build in getattr(room, "ALTERNATE_PALETTES", ()):
            variant = structure(*room.SIZE)
            if build(variant) != candidates:
                raise ValueError(f"{name} palettes must share their crate candidates")
            validate_crate_candidates(variant, name, candidates)
            sentry_mounts(variant, name, mounts, shared_ceiling={CEILING_Y: CEILING})
            alternatives.append(variant)
        world[f"data/craftov/structure/snow/facility/lab/rooms/{name}.nbt"] = piece.encode(*alternatives)

    world["data/craftov/craftov/snow_lab_crate_candidates.json"] = encode_json(crate_candidates)
    world["data/craftov/craftov/snow_lab_paintings.json"] = encode_json(paintings)
    return sentries


def validate_crate_candidates(piece, name, candidates):
    for pos, (block, _, _) in piece.blocks.items():
        if block.startswith("searchable_crates:") and block.endswith("_crate"):
            raise ValueError(f"{name} must mark {pos} as a crate candidate instead of placing {block}")
    if len(candidates) != len(set(candidates)):
        raise ValueError(f"{name} has duplicate crate candidates")
    for pos in candidates:
        x, y, z = pos
        if not all(type(coord) is int and 0 <= coord < bound for coord, bound in zip(pos, piece.size)):
            raise ValueError(f"{name} has a crate candidate outside the room at {pos}")
        for space in (pos, (x, y + 1, z)):
            block = piece.blocks.get(space, ("air",))[0]
            if block not in ("air", "minecraft:air"):
                raise ValueError(f"{name} has a blocked crate candidate at {pos}: {block} at {space}")

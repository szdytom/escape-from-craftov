"""Blender entry point used by render_lab_room.py."""

import json
import math
import sys
from contextlib import ExitStack
from functools import cache
from itertools import chain, product
from pathlib import Path
from zipfile import ZipFile

import bpy
from bpy_extras.object_utils import world_to_camera_view
from mathutils import Euler, Matrix, Vector

sys.path.insert(0, str(Path(__file__).resolve().parent))
from structure_nbt import PAINTING_FACINGS, read_structure


DIRECTIONS = {"north": (0, -1), "east": (1, 0), "south": (0, 1), "west": (-1, 0)}
FACE_OFFSETS = {direction: (dx, 0, dz) for direction, (dx, dz) in DIRECTIONS.items()}
FACE_OFFSETS.update(up=(0, 1, 0), down=(0, -1, 0))
DEFAULT_STATES = {"axis": "y", "facing": "north", "half": "bottom", "shape": "straight", "type": "bottom"}
BLOCK_CENTER = Vector((8, 8, 8))
WATER_TEXTURE = "minecraft:block/water_still"
LAVA_TEXTURE = "minecraft:block/lava_still"


def qualified(resource):
    return resource if ":" in resource else f"minecraft:{resource}"


class Assets:
    def __init__(self, project, client, temporary, mod_jars):
        self.client = client
        self.temporary = temporary
        self.mod_jars = mod_jars
        self.mod_sources = {
            "craftov": project / "src/main/resources",
            "searchable_crates": project / "searchable-crates/src/main/resources",
        }

    def read(self, category, resource, suffix):
        namespace, path = qualified(resource).split(":", 1)
        asset = f"assets/{namespace}/{category}/{path}.{suffix}"
        if namespace == "minecraft":
            return self.client.read(asset)
        if namespace in self.mod_jars:
            return self.mod_jars[namespace].read(asset)
        return (self.mod_sources[namespace] / asset).read_bytes()

    @cache
    def model(self, resource):
        child = json.loads(self.read("models", resource, "json"))
        if "parent" not in child:
            return child
        parent = self.model(qualified(child["parent"]))
        return {**parent, **child, "textures": {**parent.get("textures", {}), **child.get("textures", {})}}

    @cache
    def variants(self, resource, properties):
        explicit = dict(properties)
        if resource in ("refinedstorage:disk_drive", "refinedstorage:grid"):
            # Match Refined Storage's rotation when a room template is placed.
            directions = tuple(DIRECTIONS)
            direction = explicit.get("direction", "north")
            if direction in directions:
                explicit["direction"] = directions[(directions.index(direction) + 1) % len(directions)]
        if resource == "refinedstorage:disk_drive":
            # The game assembles disk and status overlays over the base model at run time.
            angle = {"north": 0, "east": 90, "south": 180, "west": 270}[explicit.get("direction", "north")]
            return [{"model": "refinedstorage:block/disk_drive/base", "y": angle}]
        values = {**DEFAULT_STATES, **explicit}
        state = json.loads(self.read("blockstates", resource, "json"))
        if "multipart" in state:
            return [first_model(part["apply"]) for part in state["multipart"] if matches(part.get("when", {}), values)]
        candidates = []
        for conditions, variant in state["variants"].items():
            requirements = dict(part.split("=") for part in conditions.split(",") if part)
            if matches(requirements, values):
                return [first_model(variant)]
            if matches({key: val for key, val in requirements.items() if key in explicit}, values):
                candidates.append(variant)
        if candidates:
            return [first_model(candidates[0])]
        raise ValueError(f"No block model variant for {resource} {dict(properties)}")

    @cache
    def material(self, texture):
        texture = qualified(texture)
        namespace, resource = texture.split(":", 1)
        path = self.temporary / "textures" / namespace / (resource + ".png")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(self.read("textures", texture, "png"))
        material = bpy.data.materials.new(texture)
        material.use_nodes = True
        nodes, links = material.node_tree.nodes, material.node_tree.links
        image = nodes.new("ShaderNodeTexImage")
        image.image = bpy.data.images.load(str(path))
        image.interpolation = "Closest"
        frame = self.animation_frame(texture, *image.image.size)
        if frame is not None:
            coords = nodes.new("ShaderNodeTexCoord")
            mapping = nodes.new("ShaderNodeVectorMath")
            mapping.operation = "MULTIPLY_ADD"
            mapping.inputs[1].default_value, mapping.inputs[2].default_value = frame
            links.new(coords.outputs["UV"], mapping.inputs[0])
            links.new(mapping.outputs["Vector"], image.inputs["Vector"])
        shader = nodes.get("Principled BSDF")
        shader.inputs["Roughness"].default_value = 0.94
        shader.inputs["Specular IOR Level"].default_value = 0.17
        links.new(image.outputs["Color"], shader.inputs["Base Color"])
        links.new(image.outputs["Alpha"], shader.inputs["Alpha"])
        if texture == WATER_TEXTURE:
            tint = nodes.new("ShaderNodeMixRGB")
            tint.blend_type = "MULTIPLY"
            tint.inputs[0].default_value = 1
            tint.inputs[2].default_value = (0.055, 0.27, 0.65, 1)
            links.new(image.outputs["Color"], tint.inputs[1])
            links.new(tint.outputs[0], shader.inputs["Base Color"])
            shader.inputs["Alpha"].default_value = 0.22
            links.remove(shader.inputs["Alpha"].links[0])
        if texture == LAVA_TEXTURE or texture.endswith(("/lantern", "/sea_lantern", "/campfire_fire",
                                                        "copper_bulb_lit", "/conduit/closed_eye", "/conduit/open_eye")):
            links.new(image.outputs["Color"], shader.inputs["Emission Color"])
            shader.inputs["Emission Strength"].default_value = 0.22
        return material

    def animation_frame(self, texture, width, height):
        try:
            animation = json.loads(self.read("textures", texture, "png.mcmeta")).get("animation")
        except (KeyError, FileNotFoundError):
            return None
        if animation is None:
            return None
        side = min(width, height)
        frame_width = animation.get("width", width if "height" in animation else side)
        frame_height = animation.get("height", height if "width" in animation else side)
        frame = (animation.get("frames") or [0])[0]
        index = frame["index"] if isinstance(frame, dict) else frame
        columns = width // frame_width
        row, column = divmod(index, columns)
        return ((frame_width / width, frame_height / height, 1),
                (column * frame_width / width, 1 - (row + 1) * frame_height / height, 0))


def first_model(variants):
    return variants[0] if isinstance(variants, list) else variants


def matches(requirements, values):
    if "OR" in requirements:
        return any(matches(part, values) for part in requirements["OR"])
    if "AND" in requirements:
        return all(matches(part, values) for part in requirements["AND"])
    return all(values.get(key, "false") in choices.split("|") for key, choices in requirements.items())


def face_geometry(direction, low, high):
    x, y, z = low
    X, Y, Z = high
    return {
        "north": ([(X, Y, z), (x, Y, z), (x, y, z), (X, y, z)], (16 - X, 16 - Y, 16 - x, 16 - y)),
        "south": ([(x, Y, Z), (X, Y, Z), (X, y, Z), (x, y, Z)], (x, 16 - Y, X, 16 - y)),
        "west": ([(x, Y, z), (x, Y, Z), (x, y, Z), (x, y, z)], (z, 16 - Y, Z, 16 - y)),
        "east": ([(X, Y, Z), (X, Y, z), (X, y, z), (X, y, Z)], (16 - Z, 16 - Y, 16 - z, 16 - y)),
        "up": ([(x, Y, z), (X, Y, z), (X, Y, Z), (x, Y, Z)], (x, z, X, Z)),
        "down": ([(x, y, Z), (X, y, Z), (X, y, z), (x, y, z)], (x, 16 - Z, X, 16 - z)),
    }[direction]


def texture_name(reference, textures):
    while reference.startswith("#"):
        reference = textures[reference[1:]]
    return qualified(reference)


def offset(position, displacement):
    return tuple(a + b for a, b in zip(position, displacement))


def has_water(state):
    return state.get("Name") == "minecraft:water" or state.get("Properties", {}).get("waterlogged") == "true"


def preview_quad(position, direction, low, high):
    corners, _ = face_geometry(direction, low, high)
    x, y, z = position
    return [(x + u / 16, z + w / 16, y + v / 16) for u, v, w in corners]


def face_uv(rect, width=16, height=16):
    u, v, right, bottom = rect
    return [(u / width, 1 - v / height), (right / width, 1 - v / height),
            (right / width, 1 - bottom / height), (u / width, 1 - bottom / height)]


def fluid_height(position, placed, contains_fluid):
    state = placed.get(position, {})
    if not contains_fluid(state):
        return -1.0 if state else 0.0
    if contains_fluid(placed.get(offset(position, (0, 1, 0)), {})):
        return 1.0
    level = int(state.get("Properties", {}).get("level", "0"))
    return (8 - level if level < 8 else 8) / 9


def fluid_faces(position, placed, contains_fluid, texture):
    center = fluid_height(position, placed, contains_fluid)
    corners = {}
    for dx, dz in product((-1, 1), repeat=2):
        sides = (fluid_height(offset(position, (dx, 0, 0)), placed, contains_fluid),
                 fluid_height(offset(position, (0, 0, dz)), placed, contains_fluid))
        heights = [center, *sides]
        if max(sides) > 0:
            heights.append(fluid_height(offset(position, (dx, 0, dz)), placed, contains_fluid))
        weights = [10 if height >= 0.8 else int(height >= 0) for height in heights]
        corners[dx, dz] = 1.0 if 1.0 in heights else sum(
            height * weight for height, weight in zip(heights, weights)) / sum(weights)

    x, y, z = position
    for direction, displacement in FACE_OFFSETS.items():
        if not contains_fluid(placed.get(offset(position, displacement), {})):
            quad, _ = face_geometry(direction, (0.03,) * 3, (15.97,) * 3)
            points = []
            for u, v, w in quad:
                if v > 8:
                    corner = (1 if u > 8 else -1, 1 if w > 8 else -1)
                    v = 15.97 * corners[corner]
                points.append((x + u / 16, z + w / 16, y + v / 16))
            yield texture, points, face_uv((0, 0, 16, 16))


def skeleton_skull_faces(position, properties):
    # Standing skulls use the skeleton entity texture instead of a block model.
    x, y, z = position
    center = Vector((x + 0.5, z + 0.5, y))
    rotation = Matrix.Rotation(int(properties.get("rotation", "0")) * math.tau / 16, 3, "Z")
    atlas = {
        "north": (8, 8, 16, 16), "east": (0, 8, 8, 16),
        "south": (24, 8, 32, 16), "west": (16, 8, 24, 16),
        "up": (8, 0, 16, 8), "down": (16, 0, 24, 8),
    }
    for direction, rect in atlas.items():
        corners = preview_quad(position, direction, (4, 0, 4), (12, 8, 12))
        points = [tuple(center + rotation @ (Vector(point) - center)) for point in corners]
        yield "minecraft:entity/skeleton/skeleton", points, face_uv(rect, 64, 32)


def single_chest_faces(position, facing, texture):
    x, y, z = position
    center = Vector((x + 0.5, z + 0.5, y))
    dx, dz = DIRECTIONS[facing]
    rotation = Matrix.Rotation(math.atan2(dx, -dz), 3, "Z")
    # The closed chest model shares one texture atlas across the box, lid, and latch.
    parts = (
        ((1, 0, 1), (15, 9, 15), {
            "north": (42, 34, 56, 43), "east": (0, 34, 14, 43),
            "south": (14, 34, 28, 43), "west": (28, 34, 42, 43),
            "down": (14, 19, 28, 33),
        }),
        ((1, 9, 1), (15, 14, 15), {
            "north": (42, 14, 56, 19), "east": (0, 14, 14, 19),
            "south": (14, 14, 28, 19), "west": (28, 14, 42, 19),
            "up": (28, 0, 42, 14),
        }),
        ((7, 7, 0), (9, 11, 1), {
            "north": (4, 1, 6, 5), "east": (0, 1, 1, 5),
            "west": (3, 1, 4, 5), "up": (3, 0, 5, 1), "down": (1, 0, 3, 1),
        }),
    )
    for low, high, atlas in parts:
        for direction, rect in atlas.items():
            corners = preview_quad(position, direction, low, high)
            points = [tuple(center + rotation @ (Vector(point) - center)) for point in corners]
            yield texture, points, face_uv(rect, 64, 64)


def entity_box_faces(origin, size, atlas_origin):
    width, height, depth = size
    u, v = atlas_origin
    end = tuple(start + length for start, length in zip(origin, size))
    side, bottom = v + depth, v + depth + height
    atlas = {
        "up": (u + depth + width, side, u + depth + 2 * width, v),
        "down": (u + depth, v, u + depth + width, side),
        "west": (u, side, u + depth, bottom),
        "north": (u + depth, side, u + depth + width, bottom),
        "east": (u + depth + width, side, u + 2 * depth + width, bottom),
        "south": (u + 2 * depth + width, side, u + 2 * depth + 2 * width, bottom),
    }
    for direction, rect in atlas.items():
        points, _ = face_geometry(direction, origin, end)
        uv = face_uv(rect, 64, 64)
        yield points, uv if direction in ("up", "down") else uv[2:] + uv[:2]


def bed_faces(position, properties, color):
    # Beds use a block entity model with a separate atlas for each color.
    head = properties["part"] == "head"
    length = 0 if head else -16
    parts = (
        ((0, 0, 0), (16, 16, 6), (0, 0 if head else 22), None),
        ((0, 6, length), (3, 3, 3), (50, 6 if head else 0), 90 if head else 0),
        ((-16, 6, length), (3, 3, 3), (50, 18 if head else 12), 180 if head else 270),
    )
    dx, dz = DIRECTIONS[properties["facing"]]
    yaw = Matrix.Rotation(math.atan2(dx, -dz), 3, "Z")
    pitch = Matrix.Rotation(math.pi / 2, 3, "X")
    for origin, size, atlas, leg_angle in parts:
        leg = Matrix.Identity(3) if leg_angle is None else Matrix.Rotation(math.radians(leg_angle), 3, "Z") @ pitch
        for corners, uv in entity_box_faces(origin, size, atlas):
            points = []
            for point in corners:
                rotated = pitch @ (BLOCK_CENTER + yaw @ (leg @ Vector(point) - BLOCK_CENTER))
                x, y, z = Vector(position) + (rotated + Vector((0, 9, 0))) / 16
                points.append((x, z, y))
            yield f"minecraft:entity/bed/{color}", points, uv


def conduit_faces(position, placed, view, elevation):
    frame_blocks = ("minecraft:prismarine", "minecraft:prismarine_bricks",
                    "minecraft:dark_prismarine", "minecraft:sea_lantern")
    frame_size = sum(placed.get(offset(position, delta), {}).get("Name") in frame_blocks
                     for delta in product(range(-2, 3), repeat=3)
                     if 0 in delta and max(map(abs, delta)) == 2)
    active = frame_size >= 16 and all(has_water(placed.get(offset(position, delta), {}))
                                      for delta in product(range(-1, 2), repeat=3))
    size = 8 if active else 6
    shell = "cage" if active else "base"
    low, high = ((8 - size / 2,) * 3, (8 + size / 2,) * 3)
    atlas = {
        "west": (0, size, size, 2 * size), "north": (size, size, 2 * size, 2 * size),
        "east": (2 * size, size, 3 * size, 2 * size), "south": (3 * size, size, 4 * size, 2 * size),
        "up": (size, 0, 2 * size, size), "down": (2 * size, 0, 3 * size, size),
    }
    for direction, rect in atlas.items():
        yield f"minecraft:entity/conduit/{shell}", preview_quad(position, direction, low, high), face_uv(rect, 32, 16)

    if active:
        toward = Vector((-1 if view.endswith("w") else 1, -1 if view.startswith("n") else 1,
                         math.sqrt(2) * math.tan(math.radians(elevation)))).normalized()
        right = Vector((0, 0, 1)).cross(toward).normalized() / 6
        up = toward.cross(right)
        x, y, z = position
        center = Vector((x + 0.5, z + 0.5, y + 0.5))
        points = [tuple(center + horizontal * right + vertical * up)
                  for horizontal, vertical in ((-1, 1), (1, 1), (1, -1), (-1, -1))]
        eye = "open_eye" if frame_size == 42 else "closed_eye"
        yield f"minecraft:entity/conduit/{eye}", points, face_uv((0, 0, 8, 8))


def faces(assets, position, state, placed, view, elevation):
    name = state["Name"]
    state_properties = state.get("Properties", {})
    if name == "minecraft:water":
        yield from fluid_faces(position, placed, has_water, WATER_TEXTURE)
        return
    if name == "minecraft:lava":
        yield from fluid_faces(position, placed, lambda neighbor: neighbor.get("Name") == name, LAVA_TEXTURE)
        return
    if name == "minecraft:conduit":
        yield from conduit_faces(position, placed, view, elevation)
        return
    if name == "minecraft:skeleton_skull":
        yield from skeleton_skull_faces(position, state_properties)
        return
    if name == "minecraft:ender_chest":
        yield from single_chest_faces(position, state_properties.get("facing", "north"), "minecraft:entity/chest/ender")
        return
    if name == "minecraft:chest" and state_properties.get("type", "single") == "single":
        yield from single_chest_faces(position, state_properties.get("facing", "north"), "minecraft:entity/chest/normal")
        return
    if name.startswith("minecraft:") and name.endswith("_bed"):
        yield from bed_faces(position, state_properties, name.removeprefix("minecraft:").removesuffix("_bed"))
        return
    properties = tuple(sorted(state_properties.items()))
    for variant in assets.variants(name, properties):
        model = assets.model(qualified(variant["model"]))
        yaw = Matrix.Rotation(-math.radians(variant.get("y", 0)), 3, "Y")
        pitch = Matrix.Rotation(-math.radians(variant.get("x", 0)), 3, "X")
        matrix = yaw @ pitch
        for element in model.get("elements", []):
            rotation = element.get("rotation")
            if rotation:
                center = Vector(rotation["origin"])
                angle, axis = math.radians(rotation["angle"]), rotation["axis"]
                rotate = Matrix.Rotation(angle, 3, axis.upper())
                scale = Vector([1 if axis == direction else 1 / math.cos(angle) for direction in "xyz"])
            for direction, face in element["faces"].items():
                if name.endswith((":glass", "_glass")):
                    neighbor = placed.get(offset(position, FACE_OFFSETS[direction]), {})
                    if neighbor.get("Name") == name:
                        continue
                corners, default_uv = face_geometry(direction, element["from"], element["to"])
                corners = [Vector(corner) for corner in corners]
                if rotation:
                    corners = [center + rotate @ (point - center) for point in corners]
                    if rotation.get("rescale"):
                        corners = [center + (point - center) * scale for point in corners]
                corners = [(matrix @ (point - BLOCK_CENTER) + BLOCK_CENTER) / 16 + Vector(position)
                           for point in corners]
                # Minecraft is Y-up. Blender is Z-up.
                points = [(point.x, point.z, point.y) for point in corners]
                uv = face_uv(face.get("uv", default_uv))
                turns = (face.get("rotation", 0) // 90) % 4
                yield texture_name(face["texture"], model.get("textures", {})), points, uv[-turns:] + uv[:-turns]


def painting_faces(assets, paintings):
    for painting in paintings:
        namespace, variant = qualified(painting["variant"]).split(":", 1)
        art = json.loads(assets.client.read(f"data/{namespace}/painting_variant/{variant}.json"))
        namespace, texture = qualified(art["asset_id"]).split(":", 1)
        width, height = art["width"], art["height"]
        dx, dz = DIRECTIONS[painting["facing"]]
        x, y, z = (coordinate + 0.5 for coordinate in painting["pos"])
        x -= dx * 7 / 16
        z -= dz * 7 / 16
        x += dz * (0.5 if width % 2 == 0 else 0)
        z -= dx * (0.5 if width % 2 == 0 else 0)
        y += 0.5 if height % 2 == 0 else 0
        points = [(x + dz * horizontal * width, z - dx * horizontal * width, y + vertical * height)
                  for horizontal, vertical in ((-0.5, 0.5), (0.5, 0.5), (0.5, -0.5), (-0.5, -0.5))]
        yield f"{namespace}:painting/{texture}", points, [(0, 1), (1, 1), (1, 0), (0, 0)]


def target_minecart_faces(assets, minecarts):
    if not minecarts:
        return
    model = json.loads(assets.read("models", "tacz:bedrock/target_minecart", "json"))["minecraft:geometry"][0]
    size = model["description"]
    scale = 0.75 * 1.5 / 16
    for cart in minecarts:
        x, y, z = cart["pos"]
        for bone in model["bones"]:
            # TaCZ hides the optional player-skin heads on unnamed targets.
            if bone["name"] in ("head", "head2"):
                continue
            for cube in bone.get("cubes", ()):
                low = Vector(cube["origin"])
                high = low + Vector(cube["size"])
                pivot = Vector(cube.get("pivot", (0, 0, 0)))
                rotation = Euler(tuple(math.radians(angle) for angle in cube.get("rotation", (0, 0, 0)))).to_matrix()
                for side, face in cube["uv"].items():
                    corners, _ = face_geometry(side, low, high)
                    points = [pivot + rotation @ (Vector(point) - pivot) for point in corners]
                    u, v = face["uv"]
                    du, dv = face["uv_size"]
                    yield "tacz:entity/target_minecart", [
                        (x + mx * scale, z + mz * scale, y + my * scale) for mx, my, mz in points
                    ], face_uv((u, v, u + du, v + dv), size["texture_width"], size["texture_height"])


def add_geometry(scene, assets, placed, paintings, minecarts, view, elevation):
    batches = {}
    for position, state in placed.items():
        unique_faces = set()
        for texture, points, uv in faces(assets, position, state, placed, view, elevation):
            # Some vanilla plants model both sides of a flat leaf as coincident faces.
            key = texture, tuple(sorted(points))
            if key in unique_faces:
                continue
            unique_faces.add(key)
            vertices, polygons, uvs = batches.setdefault(texture, ([], [], []))
            polygons.append(tuple(range(len(vertices), len(vertices) + 4)))
            vertices.extend(points)
            uvs.extend(uv)

    cart_faces = target_minecart_faces(assets, minecarts)
    for texture, points, uv in chain(painting_faces(assets, paintings), cart_faces):
        vertices, polygons, uvs = batches.setdefault(texture, ([], [], []))
        polygons.append(tuple(range(len(vertices), len(vertices) + 4)))
        vertices.extend(points)
        uvs.extend(uv)

    for texture, (vertices, polygons, uvs) in batches.items():
        mesh = bpy.data.meshes.new(texture)
        mesh.from_pydata(vertices, [], polygons)
        uv_layer = mesh.uv_layers.new()
        for loop, uv in zip(uv_layer.data, uvs):
            loop.uv = uv
        obj = bpy.data.objects.new(texture, mesh)
        scene.collection.objects.link(obj)
        mesh.materials.append(assets.material(texture))
    return [point for vertices, _, _ in batches.values() for point in vertices]


def candidate_markers(room, placed, crate_candidates, mounts):
    markers = []

    def empty(pos):
        return placed.get(pos, {}).get("Name", "minecraft:air") == "minecraft:air"

    for x, y, z in crate_candidates:
        if not empty((x, y, z)):
            raise ValueError(f"{room} has a blocked crate candidate at {(x, y, z)}")
        markers.append({"kind": "crate_candidate", "point": (x + 0.5, z + 0.5, y + 0.5)})
    for index, mount in enumerate(mounts, start=1):
        x, y, z = mount["pos"]
        if not empty((x, y, z)):
            raise ValueError(f"{room} has a blocked sentry candidate at {(x, y, z)}")
        dx, dz = DIRECTIONS[mount["facing"]]
        x, z = x + 0.5, z + 0.5
        markers.append({
            "kind": "sentry",
            **({"label": f"哨戒候选 {index}"} if len(mounts) > 1 else {}),
            "point": (x, z, y + 0.4),
            "support": (x, z, y + 1),
            "tile": [(x + ox, z + oz, y + 1) for ox, oz in
                     ((-0.43, -0.43), (0.43, -0.43), (0.43, 0.43), (-0.43, 0.43))],
            "facing": (x + 1.25 * dx, z + 1.25 * dz, y + 0.4),
        })
    return markers


def placed_block_markers(placed, base_room):
    kinds = {"searchable_crates:loot_barrel": "barrel", "minecraft:conduit": "conduit",
             "minecraft:ender_chest": "ender_chest"}
    heights = {"barrel": 0.85, "conduit": 0.77, "ender_chest": 0.85}
    if base_room:
        kinds.update({"minecraft:smoker": "cookyard", "minecraft:cartography_table": "merchant",
                      "minecraft:anvil": "repair", "refinedstorage:grid": "terminal",
                      "minecraft:crafting_table": "workbench", "minecraft:lectern": "tasks",
                      "minecraft:lodestone": "departure"})
        heights.update(cookyard=1, merchant=1, repair=0.85, terminal=1, workbench=1, tasks=0.9, departure=1)
    markers = []
    beds = []
    for (x, y, z), state in placed.items():
        if kind := kinds.get(state["Name"]):
            markers.append({"kind": kind, "point": (x + 0.5, z + 0.5, y + heights[kind])})
        if state["Name"].endswith("_bed") and state.get("Properties", {}).get("part") == "foot":
            beds.append((x + 0.5, z + 0.5, y + 0.56))
    if beds:
        markers.append({"kind": "bed", "label": f"床位 ×{len(beds)}", "point": beds[0]})
    return markers


def range_markers(placed, minecarts):
    if not minecarts:
        return []
    controls = sorted(pos for pos, block in placed.items() if block["Name"] == "minecraft:lever")
    markers = []
    for (x, y, z), label in zip(controls, ("远靶拉杆", "中靶拉杆", "近靶拉杆")):
        markers.append({"kind": "range_control", "label": label, "point": (x + 0.5, z + 0.5, y + 0.35)})
    x, y, z = minecarts[-1]["pos"]
    markers.append({"kind": "range_target", "label": f"矿车靶 ×{len(minecarts)}", "point": (x, z, y + 1)})
    return markers


def area_light(scene, name, position, target, size, power, color):
    data = bpy.data.lights.new(name, "AREA")
    light = bpy.data.objects.new(name, data)
    scene.collection.objects.link(light)
    light.location = position
    light.rotation_euler = (Vector(target) - light.location).to_track_quat("-Z", "Y").to_euler()
    data.size = size
    data.energy = power
    data.color = color


def setup_camera(scene, points, markers, view, elevation):
    height = math.hypot(16, 16) * math.tan(math.radians(elevation))
    offset = Vector((-16 if view.endswith("w") else 16, -16 if view.startswith("n") else 16, height))
    orientation = (-offset).to_track_quat("-Z", "Y")
    right, up, back = (orientation @ Vector(axis) for axis in ((1, 0, 0), (0, 1, 0), (0, 0, 1)))

    bounds = [Vector(point) for point in points]
    for marker in markers:
        bounds.append(Vector(marker["point"]))
        if marker["kind"] == "sentry":
            bounds.extend(Vector(point) for point in (*marker["tile"], marker["facing"]))
    axes = [[point.dot(axis) for point in bounds] for axis in (right, up, back)]
    center = sum((axis * ((min(values) + max(values)) / 2) for axis, values in zip((right, up, back), axes)),
                 Vector((0, 0, 0)))
    width = max(axes[0]) - min(axes[0])
    height = max(axes[1]) - min(axes[1])
    aspect = scene.render.resolution_x / scene.render.resolution_y
    camera = bpy.data.objects.new("Room camera", bpy.data.cameras.new("Room camera"))
    scene.collection.objects.link(camera)
    camera.location = center + back * (max(axes[2]) - min(axes[2]) + offset.length)
    camera.rotation_euler = orientation.to_euler()
    camera.data.type = "ORTHO"
    camera.data.ortho_scale = max(width / aspect, height) * 1.09
    scene.camera = camera
    bpy.context.view_layer.update()
    return camera


def render(scene, points, markers, size, temporary, view, elevation):
    scene.render.engine = "CYCLES"
    scene.cycles.samples = 24
    scene.cycles.use_denoising = True
    scene.cycles.transparent_max_bounces = 16
    scene.render.film_transparent = True
    scene.render.resolution_x = 1440
    scene.render.resolution_y = 1540
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    scene.view_settings.view_transform = "Standard"
    scene.view_settings.look = "None"
    scene.world = bpy.data.worlds.new("Neutral ambient light")
    scene.world.use_nodes = True
    background = scene.world.node_tree.nodes["Background"]
    background.inputs["Color"].default_value = (0.68, 0.73, 0.82, 1)
    background.inputs["Strength"].default_value = 0.50

    width, height, depth = size
    scale = max(width / 9, depth / 9, height / 11)
    target = Vector((width / 2, depth / 2, 1))
    area_light(scene, "Studio key", target + Vector((-10, -7, 14)) * scale,
               target, 13 * scale, 2610 * scale ** 2, (1.0, 0.94, 0.84))
    area_light(scene, "Room fill", target + Vector((5, -10, 8)) * scale,
               target, 11 * scale, 1150 * scale ** 2, (0.83, 0.90, 1.0))
    camera = setup_camera(scene, points, markers, view, elevation)

    def project(point):
        projected = world_to_camera_view(scene, camera, Vector(point))
        return [round(scene.render.resolution_x * projected.x), round(scene.render.resolution_y * (1 - projected.y))]

    projected = []
    for marker in markers:
        entry = {"kind": marker["kind"], "point": project(marker["point"])}
        if "label" in marker:
            entry["label"] = marker["label"]
        if marker["kind"] == "sentry":
            entry.update(support=project(marker["support"]), facing=project(marker["facing"]),
                         tile=[project(point) for point in marker["tile"]])
        projected.append(entry)
    (temporary / "markers.json").write_text(json.dumps(projected), encoding="utf-8")
    scene.render.filepath = str(temporary / "room.png")
    bpy.ops.render.render(write_still=True)


def structure_blocks(structure):
    states = structure["palettes"][0] if "palettes" in structure else structure["palette"]
    return {tuple(block["pos"]): states[block["state"]] for block in structure["blocks"]
            if states[block["state"]]["Name"] not in ("minecraft:air", "minecraft:structure_void")}


def visible_art(pack, size, placed, paintings, view):
    camera_dx = -1 if view.endswith("w") else 1
    camera_dz = -1 if view.startswith("n") else 1
    visible = []
    width, height, depth = size
    for painting in paintings:
        x, y, z = painting["pos"]
        dx, dz = DIRECTIONS[painting["facing"]]
        if dx * camera_dx + dz * camera_dz <= 0:
            continue
        visible.append(painting)
        wall_x, wall_z = x - dx, z - dz
        if 0 <= wall_x < width and 0 <= wall_z < depth:
            continue
        length = depth if dx else width
        panel = read_structure(pack.read(f"data/craftov/structure/snow/facility/lab/partition_{length}.nbt"))
        center = z if dx else x
        for (index, row, _), state in structure_blocks(panel).items():
            if abs(index - center) <= 2 and row < min(y + 3, height):
                pos = (wall_x, row, index) if dx else (index, row, wall_z)
                placed[pos] = state
    return visible


def main():
    (root, client_path, pack_path, temporary, room, mode, view, elevation, rear_facade,
     cut_ceiling, cut_walls, left_partition, structure_root, storage_jar, tacz_jar) = sys.argv[sys.argv.index("--") + 1:]
    project, temporary = Path(root), Path(temporary)
    with ZipFile(pack_path) as pack:
        structure = read_structure(pack.read(f"data/craftov/structure/{structure_root}/{room}.nbt"))
        minecarts = [entity for entity in structure.get("entities", ()) if entity["nbt"]["id"] == "tacz:target_minecart"]
        laboratory = structure_root == "snow/facility/lab/rooms"
        paintings_path = "data/craftov/craftov/snow_lab_paintings.json"
        paintings = [
            {"pos": entity["blockPos"], "variant": entity["nbt"]["variant"],
             "facing": PAINTING_FACINGS[entity["nbt"]["facing"]]}
            for entity in structure.get("entities", ())
            if entity["nbt"]["id"] == "minecraft:painting"
        ]
        if laboratory and paintings_path in pack.namelist():
            paintings.extend(json.loads(pack.read(paintings_path)).get(room, []))
        crate_candidates, mounts = [], []
        if laboratory and mode == "marked":
            crate_candidates = json.loads(pack.read("data/craftov/craftov/snow_lab_crate_candidates.json")).get(room, [])
            mounts = json.loads(pack.read("data/craftov/craftov/snow_sentry_mounts.json")).get(room, [])
        facade = read_structure(pack.read(f"data/craftov/structure/snow/facility/lab/{rear_facade}.nbt")) if rear_facade else None
        size = structure["size"]
        placed = structure_blocks(structure)
        paintings = visible_art(pack, size, placed, paintings, view)
        if left_partition == "1":
            path = f"data/craftov/structure/snow/facility/lab/partition_{size[2]}.nbt"
            partition = structure_blocks(read_structure(pack.read(path)))
            placed.update({(-1, y, x): state for (x, y, _), state in partition.items()})
            if facade:
                placed.update({(-1, y, size[2]): state for (x, y, _), state in partition.items()
                               if x == size[2] - 1})
    if facade:
        width, height, depth = size
        if facade["size"][0] != width:
            raise ValueError(f"Rear facade {rear_facade} does not match the room width")
        for (x, y, z), state in structure_blocks(facade).items():
            if z == facade["size"][2] - 1 and y < height:
                placed[width - 1 - x, y, depth] = state
    assembled_base = structure_root == "base" and room == "redesigned"
    base_room = structure_root == "base/rooms" or assembled_base
    markers = placed_block_markers(placed, base_room) if mode == "marked" else []
    if mode == "marked" and base_room and minecarts:
        markers.extend(range_markers(placed, minecarts))
    markers.extend(candidate_markers(room, placed, crate_candidates, mounts))
    if cut_ceiling == "1":
        placed = {pos: state for pos, state in placed.items() if pos[1] < size[1] - 1}
        if assembled_base:
            placed = {pos: state for pos, state in placed.items() if pos[0] > 8 or pos[1] < 6}
    if cut_walls == "1":
        front_x = 0 if view.endswith("w") else size[0] - 1
        front_z = 0 if view.startswith("n") else size[2] - 1
        placed = {pos: state for pos, state in placed.items()
                  if pos[1] <= 1 or (pos[0] != front_x and pos[2] != front_z)}

    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    with ExitStack() as archives:
        client = archives.enter_context(ZipFile(client_path))
        mod_jars = {namespace: archives.enter_context(ZipFile(path))
                    for namespace, path in (("refinedstorage", storage_jar), ("tacz", tacz_jar)) if path}
        points = add_geometry(scene, Assets(project, client, temporary, mod_jars),
                              placed, paintings, minecarts, view, float(elevation))
    if not points:
        raise ValueError(f"{room} has no renderable blocks")
    render(scene, points, markers, size, temporary, view, float(elevation))


if __name__ == "__main__":
    main()

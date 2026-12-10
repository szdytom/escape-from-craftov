#!/usr/bin/env python3
"""Render a generated NBT room and its point-of-interest markers."""

import argparse
import json
import math
import re
import subprocess
from pathlib import Path
from tempfile import TemporaryDirectory

from PIL import Image, ImageDraw, ImageFont


ROOT = Path(__file__).resolve().parents[1]
MARKERS = {
    "barrel": ("可搜索木桶", "#8b4c25"),
    "bed": ("床位", "#315b71"),
    "conduit": ("潮涌核心", "#227689"),
    "cookyard": ("烹饪区", "#8b4c25"),
    "crate_candidate": ("战利品箱候选", "#455f75"),
    "departure": ("出击台", "#455f75"),
    "ender_chest": ("末影箱", "#5f3e68"),
    "merchant": ("商人柜台", "#8b4c25"),
    "range_control": ("轨道拉杆", "#315b71"),
    "range_target": ("矿车靶", "#8b4c25"),
    "repair": ("维修铁砧", "#455f75"),
    "sentry": ("自动哨戒候选", "#51478c"),
    "tasks": ("基地事务", "#8b4c25"),
    "terminal": ("共享终端与盘架", "#227689"),
    "workbench": ("工作台", "#8b4c25"),
}


def room_id(value):
    if not re.fullmatch(r"[a-z0-9_-]+(?:/[a-z0-9_-]+)*", value):
        raise argparse.ArgumentTypeError("Use a structure path relative to the selected room root")
    return value


def camera_elevation(value):
    degrees = float(value)
    if not 0 < degrees < 90:
        raise argparse.ArgumentTypeError("Camera elevation must be between 0 and 90 degrees")
    return degrees


def label_font(font_path):
    if font_path is not None:
        return ImageFont.truetype(font_path, 36)
    try:
        candidates = subprocess.check_output([
            "fc-match", "-s", "--format=%{file}\t%{index}\t%{lang}\n",
            "IBM Plex Sans SC,Source Han Sans SC,Noto Sans CJK SC,sans-serif:lang=zh-cn:weight=bold",
        ], text=True)
    except (FileNotFoundError, subprocess.CalledProcessError) as error:
        raise SystemExit("Provide a Chinese font using --font, or install Fontconfig") from error
    for candidate in candidates.splitlines():
        path, index, languages = candidate.split("\t")
        if "zh-cn" in languages.split("|"):
            return ImageFont.truetype(path, 36, index=int(index))
    raise SystemExit("No Chinese font was found. Set --font to a Chinese font file")


def draw_sentry(draw, marker, color):
    x, y = marker["point"]
    end_x, end_y = marker["facing"]
    draw.polygon([tuple(point) for point in marker["tile"]], fill="#e5def8", outline=color, width=4)
    draw.line([tuple(marker["support"]), (x, y)], fill=color, width=4)
    draw.line([(x, y), (end_x, end_y)], fill="white", width=10)
    draw.line([(x, y), (end_x, end_y)], fill=color, width=4)
    length = math.hypot(end_x - x, end_y - y)
    dx, dy = (end_x - x) / length, (end_y - y) / length
    base_x, base_y = end_x - 16 * dx, end_y - 16 * dy
    draw.polygon([(end_x, end_y), (base_x - 8 * dy, base_y + 8 * dx),
                  (base_x + 8 * dy, base_y - 8 * dx)], fill=color)


def place_labels(canvas, markers, font):
    draw = ImageDraw.Draw(canvas)
    sides = ([], [])
    for marker in markers:
        anchor = marker.get("support", marker["point"])
        sides[int(anchor[0] >= canvas.width / 2)].append((anchor, marker))

    for edge, entries in enumerate(sides):
        entries.sort(key=lambda pair: pair[0][1])
        previous = 0
        for index, (anchor, marker) in enumerate(entries):
            kind = marker["kind"]
            title, color = MARKERS.get(kind, (kind.replace("_", " "), "#455f75"))
            title = marker.get("label", title)
            box_width = math.ceil(font.getlength(title)) + 34
            remaining = len(entries) - index
            y = min(anchor[1] - 46, canvas.height - 16 - remaining * 70)
            y = max(y, 16, previous)
            x = canvas.width - box_width - 24 if edge else 24
            join = (x if edge else x + box_width, y + 28)
            elbow = (min(join[0], anchor[0] + 56) if edge else max(join[0], anchor[0] - 56), join[1])
            draw.line([join, elbow, tuple(anchor)], fill="white", width=8, joint="curve")
            draw.line([join, elbow, tuple(anchor)], fill=color, width=4, joint="curve")
            if kind == "sentry":
                draw_sentry(draw, marker, color)
            dot_x, dot_y = marker["point"]
            draw.ellipse((dot_x - 8, dot_y - 8, dot_x + 8, dot_y + 8), fill=color, outline="white", width=3)
            draw.rounded_rectangle((x, y, x + box_width, y + 56), radius=12,
                                   fill="#fbfaf7", outline=color, width=3)
            draw.text((x + box_width / 2, y + 28), title, font=font, fill=color, anchor="mm")
            previous = y + 70


def write_png(temporary, output, font_path):
    markers = json.loads((temporary / "markers.json").read_text(encoding="utf-8"))
    with Image.open(temporary / "room.png") as raw:
        image = raw.convert("RGBA")
    bounds = image.getchannel("A").getbbox()
    if bounds is None:
        raise ValueError("Blender produced an empty room image")
    left, top, right, bottom = bounds
    for marker in markers:
        points = [marker["point"]] if marker["kind"] != "sentry" else [marker["point"], marker["facing"], *marker["tile"]]
        left = min(left, *(point[0] for point in points))
        top = min(top, *(point[1] for point in points))
        right = max(right, *(point[0] + 1 for point in points))
        bottom = max(bottom, *(point[1] + 1 for point in points))

    horizontal = 188 if markers else 40
    vertical = 46
    height = max(bottom - top + 2 * vertical, len(markers) * 70 + 32)
    canvas = Image.new("RGBA", (right - left + 2 * horizontal, height))
    offset = (horizontal - left, vertical - top)
    canvas.paste(image, offset)
    if markers:
        def shift(point):
            return [point[0] + offset[0], point[1] + offset[1]]

        for marker in markers:
            for key in ("point", "support", "facing"):
                if key in marker:
                    marker[key] = shift(marker[key])
            if "tile" in marker:
                marker["tile"] = [shift(point) for point in marker["tile"]]
        place_labels(canvas, markers, label_font(font_path))
    output.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(output, format="PNG", optimize=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("room", type=room_id, help="Template ID, e.g. small_library")
    parser.add_argument("--structure-root", type=room_id, default="snow/facility/lab/rooms",
                        help="Folder under Craftov's structure path, e.g. base/rooms")
    parser.add_argument("--client-jar", type=Path, required=True, help="Matching vanilla Minecraft client JAR")
    parser.add_argument("--refined-storage-jar", type=Path, help="Refined Storage assets for the warehouse")
    parser.add_argument("--tacz-jar", type=Path, help="TaCZ assets for the target minecarts")
    parser.add_argument("--world-pack", type=Path, default=ROOT / "build/generated/craftovPacks/craftov_world.zip")
    parser.add_argument("--output", type=Path, required=True, help="Destination PNG")
    parser.add_argument("--blender", default="blender", help="Blender executable")
    parser.add_argument("--font", type=Path, help="Chinese label font. Defaults to the Fontconfig Chinese sans-serif")
    parser.add_argument("--view", choices=("nw", "ne", "sw", "se"), default="nw",
                        help="Camera corner in the room template")
    parser.add_argument("--elevation", type=camera_elevation, default=30, help="Camera elevation in degrees")
    parser.add_argument("--rear-facade", type=room_id, help="Show the inside face of a laboratory panel behind the room")
    parser.add_argument("--left-partition", action="store_true", help="Show the original laboratory partition on the west side")
    parser.add_argument("--cut-ceiling", action="store_true", help="Expose the room by removing the ceiling layer")
    parser.add_argument("--cut-walls", action="store_true", help="Cut the two foreground wall edges above the first row")
    parser.add_argument("--no-markers", action="store_true", help="Render the room geometry alone")
    args = parser.parse_args()
    for path in (args.client_jar, args.world_pack, args.refined_storage_jar, args.tacz_jar):
        if path is not None and not path.is_file():
            parser.error(f"File does not exist: {path}")
    with TemporaryDirectory(prefix="craftov-room-") as directory:
        temporary = Path(directory)
        subprocess.run([
            args.blender, "--background", "--factory-startup", "--python-exit-code", "1",
            "--python", str(Path(__file__).with_name("render_lab_room_blender.py").resolve()), "--",
            str(ROOT), str(args.client_jar.resolve()), str(args.world_pack.resolve()), str(temporary),
            args.room, "plain" if args.no_markers else "marked", args.view, str(args.elevation), args.rear_facade or "",
            str(int(args.cut_ceiling)), str(int(args.cut_walls)), str(int(args.left_partition)), args.structure_root,
            str(args.refined_storage_jar.resolve()) if args.refined_storage_jar else "",
            str(args.tacz_jar.resolve()) if args.tacz_jar else "",
        ], check=True)
        write_png(temporary, args.output, args.font)
    print(args.output)


if __name__ == "__main__":
    main()

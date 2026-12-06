#!/usr/bin/env python3
"""Render the three seed-42 deployment previews as client textures."""

import argparse
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from PIL import Image, ImageOps

from install_mcmap import install_mcmap


COLORS = Path(__file__).resolve().with_name("mcmap-colors.json")
VIEWS = {"craftov:yard": "-ne", "craftov:cinder": "-se", "craftov:snow": "-ne"}
TEXTURE_SIZE = (768, 400)


def render(world, manifest, output):
    maps = [line.split() for line in manifest.read_text(encoding="utf-8").splitlines()]
    if len(maps) != len(VIEWS) or {row[0] for row in maps} != VIEWS.keys():
        raise ValueError(f"Expected one generated dimension per map in {manifest}")

    override = os.environ.get("MCMAP")
    mcmap = Path(override).resolve() if override else install_mcmap()
    textures = output / "assets" / "craftov" / "textures" / "gui" / "deployment"
    textures.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix="mcmap-") as temporary:
        directory = Path(temporary)
        raw = directory / "map.png"
        for dimension, edge, bottom, top in maps:
            _, name = dimension.split(":")
            raw.unlink(missing_ok=True)
            subprocess.run([
                mcmap, "-colors", COLORS, "-dim", dimension, "-from", "0", "0", "-to", edge, edge,
                "-min", bottom, "-max", top, VIEWS[dimension], "-shading", "-nobeacons",
                "-padding", "0", "-mb", "512", "-fragment", "256", "-file", raw, world.resolve(),
            ], cwd=directory, env={**os.environ, "OMP_NUM_THREADS": "4"}, check=True)
            with Image.open(raw) as source:
                rendered = source.convert("RGBA")
            bounds = rendered.getchannel("A").getbbox()
            if bounds is None:
                raise ValueError(f"mcmap produced an empty preview for {dimension}")
            image = ImageOps.contain(rendered.crop(bounds), (752, 384), Image.Resampling.LANCZOS)
            texture = Image.new("RGBA", TEXTURE_SIZE)
            texture.paste(image, ((texture.width - image.width) // 2, (texture.height - image.height) // 2))
            texture.save(textures / f"{name}.png", optimize=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("manifest", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    render(args.world, args.manifest, args.output)

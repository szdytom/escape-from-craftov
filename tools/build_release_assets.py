#!/usr/bin/env python3
"""Build and validate the complete set of Escape from Craftov release attachments."""

import argparse
from hashlib import sha1, sha512
import json
from pathlib import Path
from shutil import copyfile
import subprocess
from tempfile import TemporaryDirectory
from urllib.parse import unquote, urlsplit
from zipfile import ZIP_DEFLATED, ZipFile

from package_release import (
    DEPENDENCY_LABELS,
    LOOT_BEAMS,
    RELEASE_LOCK,
    RELEASE_VERSION,
    RESOURCE_TARGETS,
    ROOT,
    UPSTREAM,
    built_mod_jars,
    checksum,
    package,
    upstream_extension,
    upstream_target,
    verify_upstream,
)


CLIENT_OVERRIDES = {
    "config/healthbars-client.toml",
    "config/iris.properties",
    "config/pickupnotifier/pickupnotifier-client.toml",
    "shaderpacks/miniature-shader-2.19.zip.txt",
    "third-party/licenses/Miniature-Shader-MIT.txt",
}


def download(key, directory):
    url = UPSTREAM[key]["url"]
    location = urlsplit(url)
    if location.scheme != "https" or (key != "installer" and location.netloc != "cdn.modrinth.com"):
        raise ValueError(f"Unexpected download URL for {key}: {url}")
    filename = unquote(location.path.rsplit("/", 1)[-1])
    if not filename.endswith(upstream_extension(key)) or "/" in filename or "\\" in filename:
        raise ValueError(f"Unexpected download filename for {key}: {filename}")
    destination = directory / filename
    if destination.is_file():
        try:
            verify_upstream(key, destination)
            return destination
        except ValueError:
            pass

    with TemporaryDirectory(prefix=".download-", dir=directory) as temp:
        staged = Path(temp) / filename
        subprocess.run([
            "curl", "--fail", "--location", "--silent", "--show-error",
            "--retry", "3", "--connect-timeout", "15", "--max-time", "180",
            "--output", str(staged), url,
        ], check=True)
        verify_upstream(key, staged)
        staged.replace(destination)
    return destination


def indexed_file(key, source):
    with source.open("rb") as stream:
        hashes = {"sha1": checksum(stream, sha1)}
        stream.seek(0)
        hashes["sha512"] = checksum(stream, sha512)
    entry = UPSTREAM[key]
    return {
        "path": upstream_target(key, source.name),
        "hashes": hashes,
        "env": {"client": "required", "server": "unsupported" if entry.get("client_only") else "required"},
        "downloads": [entry["url"]],
        "fileSize": source.stat().st_size,
    }


def build_mrpack(version, dependencies, jars, output):
    index = {
        "formatVersion": 1,
        "game": "minecraft",
        "versionId": version,
        "name": "Escape from Craftov",
        "summary": "Created by szdytom.",
        "files": [indexed_file(key, source) for key, source in dependencies.items()],
        "dependencies": {"minecraft": RELEASE_LOCK["minecraft"], "neoforge": RELEASE_LOCK["neoforge"]},
    }
    overrides = {}
    for jar in jars:
        layer = "client-overrides" if jar.name == f"{LOOT_BEAMS}.jar" else "overrides"
        overrides[f"{layer}/mods/{jar.name}"] = jar
    for source, target in RESOURCE_TARGETS.items():
        if target in CLIENT_OVERRIDES:
            overrides[f"client-overrides/{target}"] = ROOT / source
        elif target.startswith("config/"):
            overrides[f"overrides/{target}"] = ROOT / source

    with ZipFile(output, "w", ZIP_DEFLATED) as archive:
        archive.writestr("modrinth.index.json", json.dumps(index, indent=2) + "\n")
        for name, source in overrides.items():
            archive.write(source, name)

    with ZipFile(output) as archive:
        if set(archive.namelist()) != {"modrinth.index.json", *overrides}:
            raise ValueError("Unexpected files in the Modrinth pack")
        corrupt = archive.testzip()
        if corrupt is not None:
            raise ValueError(f"Corrupt Modrinth pack member: {corrupt}")
        for name, source in overrides.items():
            with archive.open(name) as packed, source.open("rb") as original:
                if checksum(packed) != checksum(original):
                    raise ValueError(f"Modrinth pack content differs from its source: {name}")


def build_assets(version, dependency_dir, output):
    jars = built_mod_jars(version)
    for jar in jars:
        if not jar.is_file():
            raise ValueError(f"Run ./gradlew release first. Missing JAR: {jar}")
    dependency_dir.mkdir(parents=True, exist_ok=True)
    installer = download("installer", dependency_dir)
    dependencies = {key: download(key, dependency_dir) for key in DEPENDENCY_LABELS}
    pack_name = f"Escape-from-Craftov-{version}"
    install_name, mrpack_name = f"{pack_name}-install.zip", f"{pack_name}.mrpack"
    filenames = {install_name, mrpack_name, *(jar.name for jar in jars)}

    output.mkdir(parents=True, exist_ok=True)
    if any(path.name not in filenames for path in output.iterdir()):
        raise ValueError(f"Output directory contains unrelated files: {output}")
    with TemporaryDirectory(prefix=".craftov-assets-", dir=output.parent) as temp:
        staging = Path(temp)
        package(version, installer, dependencies, staging / install_name)
        for jar in jars:
            copyfile(jar, staging / jar.name)
        build_mrpack(version, dependencies, [staging / jar.name for jar in jars], staging / mrpack_name)
        with ZipFile(staging / install_name) as archive:
            for jar in jars:
                with archive.open(f"{pack_name}/mods/{jar.name}") as packed, (staging / jar.name).open("rb") as asset:
                    if checksum(packed) != checksum(asset):
                        raise ValueError(f"Install ZIP JAR differs from the release attachment: {jar.name}")
        for name in sorted(filenames):
            (staging / name).replace(output / name)
            print(f"Validated {name}, {(output / name).stat().st_size:,} bytes.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--version", required=True, help="Version built by ./gradlew release")
    parser.add_argument("--output-dir", required=True, type=Path, help="Directory for the release attachments")
    parser.add_argument("--dependency-dir", type=Path, default=ROOT / "local", help="Cache for verified upstream dependencies")
    args = parser.parse_args()
    if not RELEASE_VERSION.fullmatch(args.version):
        parser.error("expected a release version such as 1.2.3")
    try:
        build_assets(args.version, args.dependency_dir, args.output_dir)
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        parser.error(str(error))


if __name__ == "__main__":
    main()

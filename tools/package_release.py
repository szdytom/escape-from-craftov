#!/usr/bin/env python3
"""Bundle the built Craftov release and its local dependencies."""

import argparse
from hashlib import sha256
import json
from pathlib import Path
import re
from tempfile import TemporaryDirectory
from urllib.parse import unquote
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile


ROOT = Path(__file__).resolve().parents[1]
CRATES = "searchable-crates-1.7.0"
WEIGHT = "craftov-weight-1.2.0"
RARITY = "craftov-rarity-overrider-1.1.0"
LOOT_BEAMS = "lootbeams-craftov-fork-1.1.0"
TRADE_UI = "trade-ui-1.0.0"
SUPPRESSION = "tacz-craftov-suppression-1.0.1"
SUBMODS = (CRATES, WEIGHT, RARITY, LOOT_BEAMS, TRADE_UI, SUPPRESSION)
WEIGHT_RULES = "src/main/resources/data/craftov_weight/weight_rules.json"
RELEASE_VERSION = re.compile(r"[0-9]+\.[0-9]+\.[0-9]+(?:[-+][0-9A-Za-z.-]+)?")

RELEASE_LOCK = json.loads(Path(__file__).with_name("release_dependencies.json").read_text(encoding="utf-8"))
UPSTREAM = RELEASE_LOCK["upstream"]
DEPENDENCY_LABELS = {key: entry["label"] for key, entry in UPSTREAM.items() if key != "installer"}

# Repository paths stay ASCII. User-facing names are assigned only in the ZIP.
GUIDE_SOURCES = {
    "THIRD_PARTY_NOTICES.md": "THIRD_PARTY_NOTICES.md",
    "docs/README.md": "文档索引.md",
    "docs/installation.md": "安装指南.md",
    "docs/mods.md": "模组清单.md",
    "docs/getting-started.md": "新手指南.md",
    "docs/gameplay.md": "行动手册.md",
    "docs/maps.md": "地图指南.md",
    "docs/progression.md": "基地与成长.md",
    "docs/data-packs.md": "数据包指南.md",
    "docs/configuration.md": "配置参考.md",
    "docs/economy.md": "经济数值.md",
    "docs/loot.md": "掉落数值.md",
    "docs/enemies.md": "敌人与缴获.md",
    "docs/development.md": "构建与发布.md",
    "docs/documentation.md": "文档维护.md",
    "searchable-crates/README.md": "Searchable Crates.md",
    "craftov-weight/README.md": "Craftov Weight.md",
    "craftov-rarity-overrider/README.md": "Craftov Rarity Overrider.md",
    "lootbeams-craftov-fork/README.md": "Lootbeams Craftov Fork.md",
    "trade-ui/README.md": "Trade UI.md",
    "tacz-craftov-suppression/README.md": "TaCZ Craftov Suppression.md",
}

RESOURCE_TARGETS = {
    "LICENSE": "LICENSE",
    "config/healthbars-client.toml": "config/healthbars-client.toml",
    "config/iris.properties": "config/iris.properties",
    "config/lithium.properties": "config/lithium.properties",
    "config/pickupnotifier/pickupnotifier-client.toml": "config/pickupnotifier/pickupnotifier-client.toml",
    "config/refinedstorage-common.toml": "config/refinedstorage-common.toml",
    "config/tacz-server.toml": "config/tacz-server.toml",
    "shaderpacks/miniature-shader-2.19.zip.txt": "shaderpacks/miniature-shader-2.19.zip.txt",
    "searchable-crates/LICENSE": "extras/searchable-crates/LICENSE",
    "craftov-weight/LICENSE-MIT": "extras/craftov-weight/LICENSE-MIT",
    "lootbeams-craftov-fork/LICENSE": "extras/lootbeams-craftov-fork/LICENSE",
    "trade-ui/LICENSE": "extras/trade-ui/LICENSE",
    "tacz-craftov-suppression/LICENSE-MIT": "extras/tacz-craftov-suppression/LICENSE-MIT",
    f"craftov-weight/{WEIGHT_RULES}": "extras/craftov-weight/weight_rules.json",
    "tools/manufacturing.json": "tools/manufacturing.json",
    "tools/npc_value_loot.json": "tools/npc_value_loot.json",
}

for license_file in (ROOT / "third-party/licenses").glob("*.txt"):
    relative = license_file.relative_to(ROOT).as_posix()
    RESOURCE_TARGETS[relative] = relative

LINK = re.compile(r"\[([^\]]+)\]\(([^)]+)\)")


def upstream_target(key, filename):
    return UPSTREAM[key].get("path", f"mods/{filename}")


def upstream_extension(key):
    return Path(UPSTREAM[key].get("path", "")).suffix or ".jar"


def repository_path(source, target):
    path = unquote(target.split("#", 1)[0])
    resolved = ((ROOT / source).parent / path).resolve()
    try:
        return resolved, resolved.relative_to(ROOT).as_posix()
    except ValueError as error:
        raise ValueError(f"Link points outside the repository in {source}: {target}") from error


def render_guide(source, contents):
    """Rewrite repository links to their locations in the install archive."""
    def replace(match):
        label, target = match.groups()
        if target.startswith(("https://", "http://", "mailto:", "#")):
            return match.group(0)
        resolved, relative = repository_path(source, target)
        fragment = target[len(target.split("#", 1)[0]):]
        if relative in GUIDE_SOURCES:
            packed = GUIDE_SOURCES[relative]
        elif relative in RESOURCE_TARGETS:
            packed = RESOURCE_TARGETS[relative]
        elif relative.startswith("dist/") and "/" not in relative.removeprefix("dist/"):
            directory = "world/datapacks" if resolved.suffix == ".zip" else "mods"
            packed = f"{directory}/{resolved.name}"
        elif resolved.is_file():
            return f"{label}（源码 `{relative}`）"
        else:
            raise ValueError(f"Missing link source in {source}: {target}")
        return f"[{label}]({packed}{fragment})"

    return LINK.sub(replace, contents)


def install_guides(installer, dependencies):
    if len(set(GUIDE_SOURCES.values())) != len(GUIDE_SOURCES):
        raise ValueError("Packed guide names must be distinct")
    guides = {
        GUIDE_SOURCES[source]: render_guide(source, (ROOT / source).read_text(encoding="utf-8"))
        for source in GUIDE_SOURCES
    }

    installation = GUIDE_SOURCES["docs/installation.md"]
    guides[installation] = guides[installation].replace(
        "## 客户端安装\n\n",
        "## 客户端安装\n\n"
        f"完整安装包已附带 [NeoForge 安装程序](installer/{installer})，用 Java 21 打开并选择 Install client。\n\n",
    ).replace(
        "用同版本的 NeoForge 安装专服",
        "用包内的 NeoForge 安装程序选择 Install server",
    )

    mods = GUIDE_SOURCES["docs/mods.md"]
    for key, source in dependencies.items():
        label = f"[{DEPENDENCY_LABELS[key]} 发布页]"
        target = upstream_target(key, source.name)
        guides[mods] = guides[mods].replace(label, f"[{Path(target).name}]({target}) · {label}")

    guides["Searchable Crates.md"] += f"\n[Source JAR](extras/{CRATES}-sources.jar)\n"
    guides["Craftov Weight.md"] += f"\n[源码 JAR](extras/{WEIGHT}-sources.jar)\n"
    guides["Craftov Rarity Overrider.md"] += f"\n[源码 JAR](extras/{RARITY}-sources.jar)\n"
    guides["Lootbeams Craftov Fork.md"] += f"\n[源码 JAR](extras/{LOOT_BEAMS}-sources.jar)\n"
    guides["Trade UI.md"] += f"\n[Source JAR](extras/{TRADE_UI}-sources.jar)\n"
    guides["TaCZ Craftov Suppression.md"] += f"\n[源码 JAR](extras/{SUPPRESSION}-sources.jar)\n"
    return guides


def checksum(stream, algorithm=sha256):
    digest = algorithm()
    while chunk := stream.read(1024 * 1024):
        digest.update(chunk)
    return digest.hexdigest()


def verify(staging, release, binaries, guides):
    with ZipFile(staging) as archive:
        names = set(archive.namelist())
        if names != {f"{release}/{name}" for name in (*binaries, *guides)}:
            raise ValueError("Unexpected files in the install archive")
        corrupt = archive.testzip()
        if corrupt is not None:
            raise ValueError(f"Corrupt archive member: {corrupt}")
        for name, source in binaries.items():
            with archive.open(f"{release}/{name}") as packed, source.open("rb") as original:
                if checksum(packed) != checksum(original):
                    raise ValueError(f"Archive content differs from its source: {name}")
        for guide, contents in guides.items():
            for target in LINK.findall(contents):
                destination = target[1]
                if destination.startswith(("https://", "http://", "mailto:", "#")):
                    continue
                packed = unquote(destination.split("#", 1)[0])
                if f"{release}/{packed}" not in names:
                    raise ValueError(f"Missing link target in {guide}: {destination}")


def built_mod_jars(version):
    return [ROOT / "dist" / f"{name}.jar" for name in (f"craftov-core-{version}", *SUBMODS)]


def verify_upstream(key, source):
    with source.open("rb") as stream:
        if checksum(stream) != UPSTREAM[key]["sha256"]:
            raise ValueError(f"{source.name} does not match the upstream SHA-256 for {key}")


def package(version, installer, dependencies, output):
    for key, source in {"installer": installer, **dependencies}.items():
        verify_upstream(key, source)

    release = f"Escape-from-Craftov-{version}"
    dist = ROOT / "dist"
    binaries = {
        f"installer/{installer.name}": installer,
        **{f"mods/{jar.name}": jar for jar in built_mod_jars(version)},
        **{f"extras/{name}-sources.jar": dist / f"{name}-sources.jar" for name in SUBMODS},
        "world/datapacks/craftov_world.zip": dist / "craftov_world.zip",
        "world/datapacks/craftov_gameplay.zip": dist / "craftov_gameplay.zip",
    }
    binaries.update({target: ROOT / source for source, target in RESOURCE_TARGETS.items()})
    for key, source in dependencies.items():
        destination = upstream_target(key, source.name)
        if destination in binaries:
            raise ValueError(f"Duplicate release path: {destination}")
        binaries[destination] = source
    for source in binaries.values():
        if not source.is_file():
            raise ValueError(f"Required file is missing: {source}")
    output = output or dist / f"{release}-install.zip"
    if any(output.resolve() == source.resolve() for source in binaries.values()):
        raise ValueError("Output must be separate from the input files")
    guides = install_guides(installer.name, dependencies)
    output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix=".craftov-", dir=output.parent) as temp:
        staging = Path(temp) / output.name
        with ZipFile(staging, "w", ZIP_STORED) as archive:
            for name, source in binaries.items():
                archive.write(source, f"{release}/{name}")
            for name, contents in guides.items():
                archive.writestr(f"{release}/{name}", contents.encode("utf-8"), compress_type=ZIP_DEFLATED)
        verify(staging, release, binaries, guides)
        staging.replace(output)
    return output


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--version", required=True, help="Version built by ./gradlew release")
    parser.add_argument("--installer", required=True, type=Path, help="Local NeoForge installer JAR")
    for key, label in DEPENDENCY_LABELS.items():
        extension = upstream_extension(key)[1:].upper()
        parser.add_argument(f"--{key.replace('_', '-')}", required=True, type=Path, help=f"Local {label} {extension}")
    parser.add_argument("--output", type=Path, help="Install archive destination (defaults to dist/)")
    args = parser.parse_args()
    if not RELEASE_VERSION.fullmatch(args.version):
        parser.error("expected a release version such as 0.7.0")
    dependencies = {key: getattr(args, key) for key in DEPENDENCY_LABELS}
    for key, source in {"installer": args.installer, **dependencies}.items():
        extension = upstream_extension(key)
        if source.suffix != extension:
            parser.error(f"{UPSTREAM[key]['label']} must be a {extension} file")
    try:
        output = package(args.version, args.installer, dependencies, args.output)
    except (OSError, ValueError) as error:
        parser.error(str(error))
    print(f"Validated {output.name}, {output.stat().st_size:,} bytes.")


if __name__ == "__main__":
    main()

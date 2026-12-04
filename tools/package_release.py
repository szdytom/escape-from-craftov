#!/usr/bin/env python3
"""Bundle the built Craftov release and its local dependency JARs."""

import argparse
from hashlib import sha256
from pathlib import Path
import re
from tempfile import TemporaryDirectory
from urllib.parse import unquote
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile


ROOT = Path(__file__).resolve().parents[1]
CRATES = "searchable-crates-1.3.0"
WEIGHT = "craftov-weight-1.0.3"
RARITY = "craftov-rarity-overrider-1.1.0"
LOOT_BEAMS = "lootbeams-craftov-fork-1.0.0"
TRADE_UI = "trade-ui-1.0.0"
WEIGHT_RULES = "src/main/resources/data/craftov_weight/weight_rules.json"

# Repository paths stay ASCII. User-facing names are assigned only in the ZIP.
GUIDE_SOURCES = {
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
}

RESOURCE_TARGETS = {
    "searchable-crates/LICENSE": "extras/searchable-crates/LICENSE",
    "craftov-weight/LICENSE": "extras/craftov-weight/LICENSE",
    "lootbeams-craftov-fork/LICENSE": "extras/lootbeams-craftov-fork/LICENSE",
    "trade-ui/LICENSE": "extras/trade-ui/LICENSE",
    f"craftov-weight/{WEIGHT_RULES}": "extras/craftov-weight/weight_rules.json",
    "tools/manufacturing.json": "tools/manufacturing.json",
    "tools/npc_value_loot.json": "tools/npc_value_loot.json",
}

LINK = re.compile(r"\[([^\]]+)\]\(([^)]+)\)")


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


def install_guides(installer, tacz, odyssey_quests, resourceful_lib, appleskin, curios):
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
    dependencies = (
        ("[TaCZ 发布页]", tacz),
        ("[Odyssey Quests 发布页]", odyssey_quests),
        ("[Resourceful Lib 发布页]", resourceful_lib),
        ("[AppleSkin 发布页]", appleskin),
        ("[Curios 发布页]", curios),
    )
    for label, filename in dependencies:
        guides[mods] = guides[mods].replace(label, f"[{filename}](mods/{filename}) · {label}")

    guides["Searchable Crates.md"] += f"\n[Source JAR](extras/{CRATES}-sources.jar)\n"
    guides["Craftov Weight.md"] += f"\n[源码 JAR](extras/{WEIGHT}-sources.jar)\n"
    guides["Craftov Rarity Overrider.md"] += f"\n[源码 JAR](extras/{RARITY}-sources.jar)\n"
    guides["Lootbeams Craftov Fork.md"] += f"\n[源码 JAR](extras/{LOOT_BEAMS}-sources.jar)\n"
    guides["Trade UI.md"] += f"\n[Source JAR](extras/{TRADE_UI}-sources.jar)\n"
    return guides


def checksum(stream):
    digest = sha256()
    while chunk := stream.read(1024 * 1024):
        digest.update(chunk)
    return digest.digest()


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


def package(version, installer, tacz, odyssey_quests, resourceful_lib, appleskin, curios, output):
    release = f"Escape-from-Craftov-{version}"
    core = f"craftov-core-{version}.jar"
    dist = ROOT / "dist"
    binaries = {
        f"installer/{installer.name}": installer,
        f"mods/{tacz.name}": tacz,
        f"mods/{odyssey_quests.name}": odyssey_quests,
        f"mods/{resourceful_lib.name}": resourceful_lib,
        f"mods/{appleskin.name}": appleskin,
        f"mods/{curios.name}": curios,
        f"mods/{core}": dist / core,
        f"mods/{CRATES}.jar": dist / f"{CRATES}.jar",
        f"mods/{WEIGHT}.jar": dist / f"{WEIGHT}.jar",
        f"mods/{RARITY}.jar": dist / f"{RARITY}.jar",
        f"mods/{LOOT_BEAMS}.jar": dist / f"{LOOT_BEAMS}.jar",
        f"mods/{TRADE_UI}.jar": dist / f"{TRADE_UI}.jar",
        f"extras/{CRATES}-sources.jar": dist / f"{CRATES}-sources.jar",
        f"extras/{WEIGHT}-sources.jar": dist / f"{WEIGHT}-sources.jar",
        f"extras/{RARITY}-sources.jar": dist / f"{RARITY}-sources.jar",
        f"extras/{LOOT_BEAMS}-sources.jar": dist / f"{LOOT_BEAMS}-sources.jar",
        f"extras/{TRADE_UI}-sources.jar": dist / f"{TRADE_UI}-sources.jar",
        "extras/searchable-crates/LICENSE": ROOT / "searchable-crates/LICENSE",
        "extras/craftov-weight/LICENSE": ROOT / "craftov-weight/LICENSE",
        "extras/lootbeams-craftov-fork/LICENSE": ROOT / "lootbeams-craftov-fork/LICENSE",
        "extras/trade-ui/LICENSE": ROOT / "trade-ui/LICENSE",
        "extras/craftov-weight/weight_rules.json": ROOT / "craftov-weight" / WEIGHT_RULES,
        "tools/manufacturing.json": ROOT / "tools/manufacturing.json",
        "tools/npc_value_loot.json": ROOT / "tools/npc_value_loot.json",
        "world/datapacks/craftov_world.zip": dist / "craftov_world.zip",
        "world/datapacks/craftov_gameplay.zip": dist / "craftov_gameplay.zip",
    }
    if len(binaries) != 26:
        raise ValueError("Mod JARs must have distinct names")
    for source in binaries.values():
        if not source.is_file():
            raise ValueError(f"Required file is missing: {source}")
    output = output or dist / f"{release}-install.zip"
    if any(output.resolve() == source.resolve() for source in binaries.values()):
        raise ValueError("Output must be separate from the input files")
    guides = install_guides(installer.name, tacz.name, odyssey_quests.name, resourceful_lib.name, appleskin.name, curios.name)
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
    parser.add_argument("--tacz", required=True, type=Path, help="Local TaCZ mod JAR")
    parser.add_argument("--odyssey-quests", required=True, type=Path, help="Local Odyssey Quests mod JAR")
    parser.add_argument("--resourceful-lib", required=True, type=Path, help="Local Resourceful Lib mod JAR")
    parser.add_argument("--appleskin", required=True, type=Path, help="Local AppleSkin mod JAR")
    parser.add_argument("--curios", required=True, type=Path, help="Local Curios mod JAR")
    parser.add_argument("--output", type=Path, help="Install archive destination (defaults to dist/)")
    args = parser.parse_args()
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+(?:[-+][0-9A-Za-z.-]+)?", args.version):
        parser.error("expected a release version such as 0.7.0")
    jars = (args.installer, args.tacz, args.odyssey_quests, args.resourceful_lib, args.appleskin, args.curios)
    if any(jar.suffix != ".jar" for jar in jars):
        parser.error("The installer and mod dependencies must be JAR files")
    try:
        output = package(args.version, *jars, args.output)
    except (OSError, ValueError) as error:
        parser.error(str(error))
    print(f"Validated {output.name}, {output.stat().st_size:,} bytes.")


if __name__ == "__main__":
    main()

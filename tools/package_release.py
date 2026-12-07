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
CRATES = "searchable-crates-1.5.0"
WEIGHT = "craftov-weight-1.1.0"
RARITY = "craftov-rarity-overrider-1.1.0"
LOOT_BEAMS = "lootbeams-craftov-fork-1.0.0"
TRADE_UI = "trade-ui-1.0.0"
SUPPRESSION = "tacz-craftov-suppression-1.0.1"
WEIGHT_RULES = "src/main/resources/data/craftov_weight/weight_rules.json"

DEPENDENCY_LABELS = {
    "tacz": "TaCZ",
    "tacz_turrets": "TACZ Turrets",
    "refined_storage": "Refined Storage",
    "odyssey_quests": "Odyssey Quests",
    "resourceful_lib": "Resourceful Lib",
    "appleskin": "AppleSkin",
    "curios": "Curios",
    "health_bars": "Health Bars",
    "locked_in_slots": "Locked In Slots",
    "pick_up_notifier": "Pick Up Notifier",
    "puzzles_lib": "Puzzles Lib",
    "ferritecore": "FerriteCore",
    "lithium": "Lithium",
    "modernfix": "ModernFix",
    "sodium": "Sodium",
    "immediatelyfast": "ImmediatelyFast",
    "iris": "Iris",
}

# The redistribution notices cover these exact upstream artifacts.
UPSTREAM_SHA256 = {
    "installer": "6e9da1f350ab34b303ebdec2d446389bd176632d84b61f7ba52eb5a80086c8ff",
    "tacz": "f07dc9cab8c3baa27bbbb740e38c30512cae38972d5d4792a3c0d21bc82ad601",
    "tacz_turrets": "0cd21317fe12139efa88017194442aefffe88337e01152ab324086c2cbfb02e1",
    "refined_storage": "e9c758dddcdfa9c02a7370ca3f4f972a285a1e38ca434bd1fc15cb223ffa06ab",
    "odyssey_quests": "2b720c56b0628caf9de4a094a9b930124700fa9174c3b441c06df9f1eee08c6b",
    "resourceful_lib": "5e36f2c69de008dc5795f730c84ab767688f15c810944b585485349a0c911261",
    "appleskin": "38b48dd6231341c9f964ce6e42c57ec866c6cc8f72bec938390a59bafb3922df",
    "curios": "84188457b9ef22e74113f1856fca7ffeb1195445627bfdf976f2e3006f0f3f5b",
    "health_bars": "379f00d9f64f7460b8dfd497045a60fb2e30a1c70c6746eca62225a75145130b",
    "locked_in_slots": "9d4cd9a1672e240208fdb25ca201b9fd40b64920a6eb03977ba2892dbffb861e",
    "pick_up_notifier": "b49535698de9c7b5a879c8ec99175771d87d5261d5cc4c6152ba1fa51fc5676a",
    "puzzles_lib": "cb02de7e1d4a133746ec7b43a64eddc2cb621122cdc49e134a15272f456c31f2",
    "ferritecore": "d87ea28262715ebff45b8a82d493e6b468e7a4521bc021df5d88302196d030a8",
    "lithium": "488f33216030c1cb0baa33e59de3d657d08d5795a6c2080c8c8bbbc133fc8757",
    "modernfix": "a2a6c96a5b56a1ab329a6dab1b1ae84eb73942df394201bb53f3904b061d153a",
    "sodium": "7acd7af2ef75ec883a6872c17494ead65e38025151eb08a1d60e36d34377f403",
    "immediatelyfast": "7d7b1d7b9f71d5303e42b2fa45f222a5ab06e0ef5982abb6da5dd9cc449b3702",
    "iris": "3e3f94d2d5cdcb8145c4385d521974aa2d8669b2cc212351f70cf06488182e83",
}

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
    "config/lithium.properties": "config/lithium.properties",
    "config/pickupnotifier/pickupnotifier-client.toml": "config/pickupnotifier/pickupnotifier-client.toml",
    "config/refinedstorage-common.toml": "config/refinedstorage-common.toml",
    "config/tacz-server.toml": "config/tacz-server.toml",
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
        filename = source.name
        guides[mods] = guides[mods].replace(label, f"[{filename}](mods/{filename}) · {label}")

    guides["Searchable Crates.md"] += f"\n[Source JAR](extras/{CRATES}-sources.jar)\n"
    guides["Craftov Weight.md"] += f"\n[源码 JAR](extras/{WEIGHT}-sources.jar)\n"
    guides["Craftov Rarity Overrider.md"] += f"\n[源码 JAR](extras/{RARITY}-sources.jar)\n"
    guides["Lootbeams Craftov Fork.md"] += f"\n[源码 JAR](extras/{LOOT_BEAMS}-sources.jar)\n"
    guides["Trade UI.md"] += f"\n[Source JAR](extras/{TRADE_UI}-sources.jar)\n"
    guides["TaCZ Craftov Suppression.md"] += f"\n[源码 JAR](extras/{SUPPRESSION}-sources.jar)\n"
    return guides


def checksum(stream):
    digest = sha256()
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


def package(version, installer, dependencies, output):
    for key, source in {"installer": installer, **dependencies}.items():
        with source.open("rb") as stream:
            if checksum(stream) != UPSTREAM_SHA256[key]:
                raise ValueError(f"{source.name} does not match the upstream SHA-256 for {key}")

    release = f"Escape-from-Craftov-{version}"
    core = f"craftov-core-{version}.jar"
    dist = ROOT / "dist"
    binaries = {
        f"installer/{installer.name}": installer,
        f"mods/{core}": dist / core,
        f"mods/{CRATES}.jar": dist / f"{CRATES}.jar",
        f"mods/{WEIGHT}.jar": dist / f"{WEIGHT}.jar",
        f"mods/{RARITY}.jar": dist / f"{RARITY}.jar",
        f"mods/{LOOT_BEAMS}.jar": dist / f"{LOOT_BEAMS}.jar",
        f"mods/{TRADE_UI}.jar": dist / f"{TRADE_UI}.jar",
        f"mods/{SUPPRESSION}.jar": dist / f"{SUPPRESSION}.jar",
        f"extras/{CRATES}-sources.jar": dist / f"{CRATES}-sources.jar",
        f"extras/{WEIGHT}-sources.jar": dist / f"{WEIGHT}-sources.jar",
        f"extras/{RARITY}-sources.jar": dist / f"{RARITY}-sources.jar",
        f"extras/{LOOT_BEAMS}-sources.jar": dist / f"{LOOT_BEAMS}-sources.jar",
        f"extras/{TRADE_UI}-sources.jar": dist / f"{TRADE_UI}-sources.jar",
        f"extras/{SUPPRESSION}-sources.jar": dist / f"{SUPPRESSION}-sources.jar",
        "world/datapacks/craftov_world.zip": dist / "craftov_world.zip",
        "world/datapacks/craftov_gameplay.zip": dist / "craftov_gameplay.zip",
    }
    binaries.update({target: ROOT / source for source, target in RESOURCE_TARGETS.items()})
    for source in dependencies.values():
        destination = f"mods/{source.name}"
        if destination in binaries:
            raise ValueError(f"Duplicate mod JAR name: {source.name}")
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
        parser.add_argument(f"--{key.replace('_', '-')}", required=True, type=Path, help=f"Local {label} mod JAR")
    parser.add_argument("--output", type=Path, help="Install archive destination (defaults to dist/)")
    args = parser.parse_args()
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+(?:[-+][0-9A-Za-z.-]+)?", args.version):
        parser.error("expected a release version such as 0.7.0")
    dependencies = {key: getattr(args, key) for key in DEPENDENCY_LABELS}
    jars = (args.installer, *dependencies.values())
    if any(jar.suffix != ".jar" for jar in jars):
        parser.error("The installer and mod dependencies must be JAR files")
    try:
        output = package(args.version, args.installer, dependencies, args.output)
    except (OSError, ValueError) as error:
        parser.error(str(error))
    print(f"Validated {output.name}, {output.stat().st_size:,} bytes.")


if __name__ == "__main__":
    main()

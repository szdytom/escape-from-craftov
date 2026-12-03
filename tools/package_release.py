#!/usr/bin/env python3
"""Bundle the built Craftov release and its local dependency JARs."""

import argparse
from hashlib import sha256
from pathlib import Path
import re
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile


ROOT = Path(__file__).resolve().parents[1]
CRATES = "searchable-crates-1.3.0"
WEIGHT = "craftov-weight-1.0.1"
TRADE_UI = "trade-ui-1.0.0"
WEIGHT_RULES = "src/main/resources/data/craftov_weight/weight_rules.json"


def install_guides(installer, tacz, odyssey_quests, resourceful_lib, appleskin, curios):
    mods = (ROOT / "模组清单.md").read_text(encoding="utf-8").split("## 从源码构建")[0]
    mods = mods.replace("[TaCZ 发布页]", f"[{tacz}](mods/{tacz}) · [TaCZ 发布页]")
    mods = mods.replace("[Odyssey Quests 发布页]",
                        f"[{odyssey_quests}](mods/{odyssey_quests}) · [Odyssey Quests 发布页]")
    mods = mods.replace("[Resourceful Lib 发布页]",
                        f"[{resourceful_lib}](mods/{resourceful_lib}) · [Resourceful Lib 发布页]")
    mods = mods.replace("[AppleSkin 发布页]", f"[{appleskin}](mods/{appleskin}) · [AppleSkin 发布页]")
    mods = mods.replace("[Curios 发布页]", f"[{curios}](mods/{curios}) · [Curios 发布页]")
    mods = mods.replace("](dist/", "](mods/")
    mods = mods.replace(
        "## 客户端安装\n\n",
        f"## 客户端安装\n\n用 Java 21 打开包内的 [NeoForge 安装程序](installer/{installer})，选 Install client。\n\n",
    )
    mods = mods.replace(
        "用同版本的 NeoForge 安装专服，把表中的 JAR 放进服务端的 `mods/`。",
        "用包内的 NeoForge 安装程序选择 Install server。把包内 `mods/` 和 `world/` 复制到服务端目录。"
        "首次按提示确认 Minecraft EULA，再运行 `run.bat` 或 `run.sh`。",
    )
    packs = (ROOT / "数据包清单.md").read_text(encoding="utf-8").replace("](dist/", "](world/datapacks/")
    crates = (ROOT / "searchable-crates/README.md").read_text(encoding="utf-8")
    crates = crates.replace("](LICENSE)", "](extras/searchable-crates/LICENSE)")
    crates += f"\n[Source JAR](extras/{CRATES}-sources.jar)\n"
    weight = (ROOT / "craftov-weight/README.md").read_text(encoding="utf-8")
    weight = weight.replace("](LICENSE)", "](extras/craftov-weight/LICENSE)")
    weight = weight.replace(f"]({WEIGHT_RULES})", "](extras/craftov-weight/weight_rules.json)")
    weight += f"\n[源码 JAR](extras/{WEIGHT}-sources.jar)\n"
    trade = (ROOT / "trade-ui/README.md").read_text(encoding="utf-8")
    trade = trade.replace("](LICENSE)", "](extras/trade-ui/LICENSE)")
    trade += f"\n[Source JAR](extras/{TRADE_UI}-sources.jar)\n"
    balance = (ROOT / "数值平衡.md").read_text(encoding="utf-8")
    balance = re.sub(
        r"\[([^\]]+)\]\((src/[^)]+|tools/build_packs\.py)\)",
        r"\1（源码 `\2`）",
        balance,
    )
    return {
        "模组清单.md": mods.replace("](craftov-weight/README.md)", "](Craftov Weight.md)"),
        "数值平衡.md": balance,
        "数据包清单.md": packs.replace("](craftov-weight/README.md)", "](Craftov Weight.md)"),
        "Searchable Crates.md": crates,
        "Craftov Weight.md": weight,
        "Trade UI.md": trade,
    }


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
            for target in re.findall(r"\]\(([^)]+)\)", contents):
                if not target.startswith(("https://", "http://")) and f"{release}/{target}" not in names:
                    raise ValueError(f"Missing link target in {guide}: {target}")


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
        f"mods/{TRADE_UI}.jar": dist / f"{TRADE_UI}.jar",
        f"extras/{CRATES}-sources.jar": dist / f"{CRATES}-sources.jar",
        f"extras/{WEIGHT}-sources.jar": dist / f"{WEIGHT}-sources.jar",
        f"extras/{TRADE_UI}-sources.jar": dist / f"{TRADE_UI}-sources.jar",
        "extras/searchable-crates/LICENSE": ROOT / "searchable-crates/LICENSE",
        "extras/craftov-weight/LICENSE": ROOT / "craftov-weight/LICENSE",
        "extras/trade-ui/LICENSE": ROOT / "trade-ui/LICENSE",
        "extras/craftov-weight/weight_rules.json": ROOT / "craftov-weight" / WEIGHT_RULES,
        "tools/manufacturing.json": ROOT / "tools/manufacturing.json",
        "tools/npc_value_loot.json": ROOT / "tools/npc_value_loot.json",
        "world/datapacks/craftov_world.zip": dist / "craftov_world.zip",
        "world/datapacks/craftov_gameplay.zip": dist / "craftov_gameplay.zip",
    }
    if len(binaries) != 21:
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

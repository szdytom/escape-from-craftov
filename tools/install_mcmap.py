#!/usr/bin/env python3
"""Build the pinned mcmap CLI in the ignored .tools directory."""

import os
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory


ROOT = Path(__file__).resolve().parents[1]
REPOSITORY = "https://github.com/spoutn1k/mcmap.git"
REVISION = "afcfe6f131b089a3b046e722e36237f1d49615dc"


def install_mcmap():
    name = "mcmap.exe" if os.name == "nt" else "mcmap"
    destination = ROOT / ".tools" / "mcmap" / REVISION / name
    if destination.is_file() and os.access(destination, os.X_OK):
        return destination

    destination.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix="build-", dir=destination.parent) as temporary:
        directory = Path(temporary)
        source = directory / "source"
        build = directory / "build"
        subprocess.run(["git", "init", "--quiet", source], check=True)
        subprocess.run(["git", "-C", source, "fetch", "--depth=1", REPOSITORY, REVISION], check=True)
        subprocess.run(["git", "-C", source, "checkout", "--quiet", "--detach", "FETCH_HEAD"], check=True)
        subprocess.run([
            "cmake", "-S", source, "-B", build, "-DCMAKE_BUILD_TYPE=Release",
            "-DCMAKE_POLICY_VERSION_MINIMUM=3.5", "-DCMAKE_DISABLE_FIND_PACKAGE_Qt6=ON",
            "-DCMAKE_DISABLE_FIND_PACKAGE_GTest=ON",
        ], check=True)
        subprocess.run(["cmake", "--build", build, "--config", "Release", "--target", "mcmap", "--parallel", "2"],
                       check=True)
        executable = next((build / "bin").rglob(name))
        staged = directory / name
        shutil.copy2(executable, staged)
        staged.replace(destination)
    return destination


if __name__ == "__main__":
    print(install_mcmap())

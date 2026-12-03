#!/usr/bin/env python3
"""Check tracked documentation names, links, fragments, and release coverage."""

import re
import subprocess
import sys
from urllib.parse import unquote

from package_release import GUIDE_SOURCES, LINK, ROOT


HEADING = re.compile(r"^ {0,3}#{1,6}\s+(.+?)\s*#*\s*$")


def tracked_files():
    result = subprocess.run(
        ["git", "ls-files", "-z", "--cached", "--others", "--exclude-standard"],
        cwd=ROOT, check=True, capture_output=True,
    )
    return result.stdout.decode("utf-8").split("\0")[:-1]


def slug(title):
    # Sufficient for this repository's GitHub-style Chinese and ASCII headings.
    return re.sub(r"[^\w\- ]", "", title.lower()).replace(" ", "-")


def anchors(path):
    result = set()
    for line in path.read_text(encoding="utf-8").splitlines():
        match = HEADING.match(line)
        if match:
            result.add(slug(match.group(1)))
    return result


def main():
    files = tracked_files()
    errors = [
        f"Non-ASCII tracked filename: {name}"
        for name in files
        if not name.isascii()
    ]
    markdown = [name for name in files if name.endswith(".md")]
    expected = {name for name in markdown if name.startswith("docs/")}
    for name in sorted(expected - set(GUIDE_SOURCES)):
        errors.append(f"Document missing from GUIDE_SOURCES: {name}")
    for name in sorted(set(GUIDE_SOURCES) - set(files)):
        errors.append(f"Guide source is not tracked: {name}")
    if len(set(GUIDE_SOURCES.values())) != len(GUIDE_SOURCES):
        errors.append("GUIDE_SOURCES contains duplicate packed names")

    checked_links = 0
    anchor_cache = {}
    for name in markdown:
        path = ROOT / name
        for _, target in LINK.findall(path.read_text(encoding="utf-8")):
            if target.startswith(("https://", "http://", "mailto:", "#")):
                continue
            raw_path, separator, fragment = target.partition("#")
            resolved = ((path.parent / unquote(raw_path)).resolve())
            try:
                relative = resolved.relative_to(ROOT)
            except ValueError:
                errors.append(f"Link outside repository in {name}: {target}")
                continue
            if relative.parts and relative.parts[0] == "dist":
                # Release outputs are verified again by package_release.py.
                continue
            if not resolved.exists():
                errors.append(f"Missing link target in {name}: {target}")
                continue
            checked_links += 1
            if separator and resolved.suffix == ".md":
                key = str(resolved)
                if key not in anchor_cache:
                    anchor_cache[key] = anchors(resolved)
                if unquote(fragment) not in anchor_cache[key]:
                    errors.append(f"Missing heading anchor in {name}: {target}")

    if errors:
        print("Documentation checks failed:", file=sys.stderr)
        for error in errors:
            print(f"- {error}", file=sys.stderr)
        return 1
    print(
        f"Checked {len(markdown)} Markdown files, {checked_links} local links; "
        f"{len(expected)} docs/ pages are mapped for packaging."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

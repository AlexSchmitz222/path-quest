#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Checks the road files of a country and publishes them as a release of the repository path-quest-roads.

Usage: tools/roads/release.py FOLDER [--publish]
FOLDER is the output of build.py. Without --publish nothing leaves this computer. Needs `gh`, logged in.

Every country has releases of its own, tagged with the country and the day of the data ("DE-2026-12-27"). The app asks the latest
release for the index of a country, so each release also carries the indexes of all other countries; every index names the
release its files are in. The files are uploaded to a draft: until all are there, the previous release stays the latest. A
run that was interrupted can be repeated.
"""

import argparse
import hashlib
import json
import re
import subprocess
import sys
import tempfile
import time
from pathlib import Path

REPOSITORY = "AlexSchmitz222/path-quest-roads"
OUTLINES = Path(__file__).parents[2] / "app/src/main/assets/districts.json"
INDEX = re.compile(r"index-([A-Z]{2})-\d+\.json")
MAX_FILES = 1000  # GitHub allows no more per release
AT_ONCE = 20
TRIES = 5

NOTES = """Roads, paths and railways of {country}, {count} districts, made from OpenStreetMap data of {date}.

© OpenStreetMap contributors, [Open Database License (ODbL) 1.0](https://opendatacommons.org/licenses/odbl/1-0/). \
The app loads these files by itself; the format is described in the README."""


def find_index(folder: Path) -> tuple[str, Path]:
    """The country and its index."""
    found = [(match[1], path) for path in sorted(folder.iterdir()) if (match := INDEX.fullmatch(path.name))]
    if len(found) != 1:
        sys.exit(f"expected one index in {folder}, found {len(found)}")
    return found[0]


def problems(folder: Path, index: dict, wanted: set) -> list[str]:
    """What is wrong with the files. `wanted`: the districts the app knows."""
    found = []
    ids = {d["id"] for d in index["districts"]}
    for title, keys in (("missing", wanted - ids), ("unknown to the app", ids - wanted)):
        if keys:
            found.append(f"{title}: {', '.join(sorted(keys))}")
    files = {path.name for path in folder.glob("*.roads.gz")}
    if extra := files - {f"{k}.roads.gz" for k in ids}:
        found.append(f"not in the index: {', '.join(sorted(extra))}")
    for district in index["districts"]:
        path = folder / f"{district['id']}.roads.gz"
        if not path.is_file():
            found.append(f"no file: {path.name}")
            continue
        data = path.read_bytes()
        if (len(data), hashlib.sha256(data).hexdigest()) != (district["bytes"], district["sha256"]):
            found.append(f"not the file of the index: {path.name}")
        if not district["municipalities"]:
            found.append(f"no municipalities: {path.name}")
    if len(ids) + 10 > MAX_FILES:
        found.append(f"too many files for one release: {len(ids)}")
    return found


def gh(*arguments: str) -> str:
    return subprocess.run(["gh", *arguments], check=True, capture_output=True, text=True).stdout


def releases() -> dict[str, dict]:
    return {r["tagName"]: r for r in json.loads(gh("release", "list", "-R", REPOSITORY, "--limit", "100",
                                                   "--json", "tagName,isDraft,isLatest"))}


def upload(tag: str, files: list[Path]) -> None:
    """Uploads what the draft does not have yet; GitHub refuses too many uploads in a short time."""
    for attempt in range(TRIES):
        there = {a["name"]: a["size"] for a in json.loads(gh("release", "view", tag, "-R", REPOSITORY, "--json", "assets"))["assets"]}
        missing = [f for f in files if there.get(f.name) != f.stat().st_size]
        if not missing:
            return
        print(f"{len(files) - len(missing)} of {len(files)} files uploaded", flush=True)
        try:
            for i in range(0, len(missing), AT_ONCE):
                gh("release", "upload", tag, "-R", REPOSITORY, "--clobber", *map(str, missing[i:i + AT_ONCE]))
        except subprocess.CalledProcessError as e:
            print(e.stderr.strip(), file=sys.stderr)
            time.sleep(60 * (attempt + 1))
    sys.exit("not everything could be uploaded; the draft stays, run it again")


def publish(folder: Path, country: str, index: dict, tag: str) -> None:
    known = releases()
    if tag in known and not known[tag]["isDraft"]:
        sys.exit(f"{tag} is already published")
    with tempfile.TemporaryDirectory() as temporary:
        latest = next((t for t, r in known.items() if r["isLatest"]), None)
        if latest:  # the indexes of the other countries move on to the new release
            gh("release", "download", latest, "-R", REPOSITORY, "--pattern", "index-*.json", "--dir", temporary)
            for path in Path(temporary).glob(f"index-{country}-*.json"):
                path.unlink()
        name = find_index(folder)[1].name
        named = index | {"files": f"https://github.com/{REPOSITORY}/releases/download/{tag}/"}
        (Path(temporary) / name).write_text(json.dumps(named, ensure_ascii=False, separators=(",", ":")))
        if tag not in known:
            notes = NOTES.format(country=country, count=len(index["districts"]), date=index["date"])
            gh("release", "create", tag, "-R", REPOSITORY, "--draft", "--title", tag, "--notes", notes)
        upload(tag, sorted(folder.glob("*.roads.gz")) + sorted(Path(temporary).glob("index-*.json")))
    gh("release", "edit", tag, "-R", REPOSITORY, "--draft=false", "--latest")
    print(f"published: https://github.com/{REPOSITORY}/releases/tag/{tag}")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("folder", type=Path)
    parser.add_argument("--publish", action="store_true", help="upload the files and make the release public")
    options = parser.parse_args()
    country, path = find_index(options.folder)
    index = json.loads(path.read_text())
    outlines = json.loads(OUTLINES.read_text())
    if outlines["country"] != country:
        sys.exit(f"the app has no districts of {country}")
    if found := problems(options.folder, index, {d["id"] for d in outlines["districts"]}):
        sys.exit("\n".join(found))
    tag = f"{country}-{index['date']}"
    size = sum(d["bytes"] for d in index["districts"])
    print(f"{tag}: {len(index['districts'])} districts, {size / 1e6:.0f} MB, index {path.stat().st_size / 1e6:.2f} MB, all checks passed")
    if options.publish:
        publish(options.folder, country, index, tag)


if __name__ == "__main__":
    main()

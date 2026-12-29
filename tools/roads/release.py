#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Checks the road files of a country and publishes them as a release of the repository path-quest-roads.

Usage: tools/roads/release.py FOLDER [--seen 09162,09182] [--publish]
FOLDER is the output of build.py. Without --publish nothing leaves this computer. Needs `gh`, logged in. README.md beside this
file describes the whole run.

Checked are the districts, the hashes, whether the app can read everything (this version and the oldest released one), and
whether a district has clearly more or less roads than in the latest release. Districts in that last list have to be looked
at; --seen names those that are right.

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
ROOT = Path(__file__).resolve().parents[2]
OUTLINES = ROOT / "app/src/main/assets/districts.json"
INDEX = re.compile(r"index-([A-Z]{2})-\d+\.json")
MAX_FILES = 1000  # GitHub allows no more per release
AT_ONCE = 20
KINDS = ("streets", "tracks", "paths", "railways")  # the order of the sums in the index
CHANGE = 0.05  # In a whole year one of 23 districts changed by more, and only by 5.6 %.
LEAST = 1000  # metres; a small tram network may grow by more than its share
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


def sums(index: dict) -> dict[str, list]:
    """District -> metres of each kind of road."""
    return {d["id"]: [sum(m[i] for m in d["municipalities"].values()) for i in range(1, len(KINDS) + 1)] for d in index["districts"]}


def changes(index: dict, before: dict) -> dict[str, str]:
    """Districts that have clearly more or less roads than `before`, or are new or gone -> what changed."""
    now, then = sums(index), sums(before)
    names = {d["id"]: d["name"] for d in (*before["districts"], *index["districts"])}
    found = {}
    for key in sorted(now.keys() | then.keys()):
        if key not in then or key not in now:
            found[key] = f"{key} {names[key]}: {'new' if key in now else 'gone'}"
            continue
        parts = [f"{kind} {old / 1000:.0f} -> {new / 1000:.0f} km" for kind, old, new in zip(KINDS, then[key], now[key])
                 if abs(new - old) > max(CHANGE * old, LEAST)]
        if parts:
            found[key] = f"{key} {names[key]}: {', '.join(parts)}"
    return found


def run(*command: str) -> None:
    if subprocess.run(command).returncode != 0:
        sys.exit("the app cannot use this road data")


def read_by_the_app(folder: Path) -> None:
    """This version and the oldest released one, which some people still use, read all files."""
    folder = folder.resolve()
    print("this version of the app:", flush=True)
    run(str(ROOT / "tools/build.sh"), "roads", str(folder))
    tags = subprocess.run(["git", "-C", str(ROOT), "tag", "--list", "v*", "--sort=version:refname"],
                          check=True, capture_output=True, text=True).stdout.split()
    if not tags:
        print("no version of the app is released yet")
        return
    with tempfile.TemporaryDirectory() as old:
        archive = Path(old) / "app.tar"
        subprocess.run(["git", "-C", str(ROOT), "archive", "-o", str(archive), tags[0]], check=True)
        subprocess.run(["tar", "-xf", str(archive), "-C", old], check=True)
        print(f"{tags[0]} of the app:", flush=True)
        run(f"{old}/tools/build.sh", "roads", str(folder))


def gh(*arguments: str) -> str:
    return subprocess.run(["gh", *arguments], check=True, capture_output=True, text=True).stdout


def releases() -> dict[str, dict]:
    return {r["tagName"]: r for r in json.loads(gh("release", "list", "-R", REPOSITORY, "--limit", "100",
                                                   "--json", "tagName,isDraft,isLatest"))}


def download_indexes(known: dict[str, dict], target: str) -> None:
    """The indexes of all countries from the latest release, if there is one."""
    if latest := next((t for t, r in known.items() if r["isLatest"]), None):
        gh("release", "download", latest, "-R", REPOSITORY, "--pattern", "index-*.json", "--dir", target)


def published(name: str) -> dict | None:
    """The index that the app gets now."""
    with tempfile.TemporaryDirectory() as temporary:
        download_indexes(releases(), temporary)
        path = Path(temporary) / name
        return json.loads(path.read_text()) if path.is_file() else None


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
        download_indexes(known, temporary)  # those of the other countries move on to the new release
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


def compare(index: dict, before: dict, seen: set) -> None:
    changed = changes(index, before)
    for key, text in changed.items():
        print(f"{'seen' if key in seen else 'LOOK'}  {text}")
    if left := [k for k in changed if k not in seen]:
        sys.exit(f"look at them (changed a lot since {before['date']}); if they are right: --seen {','.join(left)}")
    print(f"compared with the release of {before['date']}: {'no other' if changed else 'no'} district changed by more than {CHANGE:.0%}")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("folder", type=Path)
    parser.add_argument("--publish", action="store_true", help="upload the files and make the release public")
    parser.add_argument("--seen", default="", help="districts whose change was looked at and is right, separated by commas")
    options = parser.parse_args()
    country, path = find_index(options.folder)
    index = json.loads(path.read_text())
    outlines = json.loads(OUTLINES.read_text())
    if outlines["country"] != country:
        sys.exit(f"the app has no districts of {country}")
    if found := problems(options.folder, index, {d["id"] for d in outlines["districts"]}):
        sys.exit("\n".join(found))
    read_by_the_app(options.folder)
    before = published(path.name)
    if before is None:
        print(f"nothing published for {country} yet, so no comparison")
    else:
        compare(index, before, set(filter(None, options.seen.split(","))))
    tag = f"{country}-{index['date']}"
    size = sum(d["bytes"] for d in index["districts"])
    print(f"{tag}: {len(index['districts'])} districts, {size / 1e6:.0f} MB, index {path.stat().st_size / 1e6:.2f} MB, all checks passed")
    if options.publish:
        publish(options.folder, country, index, tag)


if __name__ == "__main__":
    main()

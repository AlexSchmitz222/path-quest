#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Builds the road files of all districts in an OpenStreetMap extract of Germany, and their index.

Usage: tools/roads/build.py EXTRACT.osm.pbf OUTPUT_DIR [--only 09162,09182] [--jobs 8]
Needs the Python packages osmium, shapely and numpy. The result is a database under the ODbL.

A whole country does not fit into memory: only what is needed is copied out of the extract, and the districts are built
in groups whose ways wait on the disk.
"""

import argparse
import gc
import hashlib
import itertools
import json
import multiprocessing
import os
import pickle
import re
import sys
import tempfile
import time
from collections import defaultdict
from pathlib import Path

import numpy as np
import osmium
import shapely

import classify
import network
import packformat

TAGS = ("highway", "name", "ref", "oneway", "access", "vehicle", "motor_vehicle", "motorcar", "bicycle", "foot", "service",
        "footway", "cycleway", "path", "is_sidepath", "area", "indoor", "tracktype", "junction", "motorroad",
        "railway", "usage", "railway:traffic_mode")

# What is special about Germany. The keys of districts in other countries start with the country: "AT-704".
COUNTRY = "DE"
KEY_TAG = "de:amtlicher_gemeindeschluessel"
KEY = re.compile(r"\d{5}|\d{8}")  # district or municipality

GROUP = 10  # districts whose ways are in memory at the same time
BATCH = 20_000  # ways


def district_of(municipality: str) -> str:
    return municipality[:5]


def index_name() -> str:
    return f"index-{COUNTRY}-{packformat.FORMAT}.json"


def date_of(extract: str) -> str:
    """The day the data is from."""
    date = osmium.FileProcessor(extract).header.get("osmosis_replication_timestamp")[:10]
    return date or sys.exit("the extract does not say from which day it is")


def copy_needed(extract: str, target: Path) -> None:
    """Copies roads, railways and the boundaries of districts and municipalities, with the nodes they use."""
    needed = osmium.IdTracker()
    lines = osmium.FileProcessor(extract, osmium.osm.WAY).with_filter(osmium.filter.KeyFilter("highway", "railway"))
    for way in lines:
        needed.add_way(way.id)
    for relation in osmium.FileProcessor(extract, osmium.osm.RELATION).with_filter(osmium.filter.KeyFilter(KEY_TAG)):
        if KEY.fullmatch(relation.tags[KEY_TAG]):
            needed.add_relation(relation.id)
    needed.complete_backward_references(extract, relation_depth=1)  # without it the ways of the boundaries are missing
    with osmium.SimpleWriter(str(target)) as writer:
        for thing in osmium.FileProcessor(extract).with_filter(needed.id_filter()):
            writer.add(thing)


def read_boundaries(extract: str) -> tuple[dict, dict]:
    """Municipalities (8 digits) and districts (5 digits): key -> (name, geometry)."""
    wkb = osmium.geom.WKBFactory()
    administrative = osmium.filter.TagFilter(("boundary", "administrative"))
    areas = (osmium.FileProcessor(extract).with_areas(administrative)
             .with_filter(osmium.filter.EntityFilter(osmium.osm.AREA)).with_filter(administrative))
    municipalities, districts = {}, {}
    for area in areas:
        key, name = area.tags.get(KEY_TAG), area.tags.get("name")
        if not key or not name or not KEY.fullmatch(key) or area.tags.get("admin_level") not in ("4", "6", "7", "8"):
            continue
        shape = shapely.from_wkb(wkb.create_multipolygon(area))
        (municipalities if len(key) == 8 else districts)[key] = (name, shape)
        if len(key) == 8 and area.tags.get("admin_level") in ("4", "6"):
            districts[district_of(key)] = (name, shape)  # a city that is its own district
    return municipalities, districts


def read_ways(extract: str):
    """Yields (tags, road, nodes)."""
    lines = (osmium.FileProcessor(extract).with_locations()
             .with_filter(osmium.filter.EntityFilter(osmium.osm.WAY)).with_filter(osmium.filter.KeyFilter("highway", "railway")))
    for way in lines:
        tags = {k: way.tags[k] for k in TAGS if k in way.tags}
        # A tram in the middle of a street can share its line with it: that is a street and a railway.
        found = [road for road in (classify.classify(tags), classify.classify_rail(tags)) if road]
        if not found:
            continue
        nodes = [(n.ref, round(n.location.lat * 1e5), round(n.location.lon * 1e5)) for n in way.nodes if n.location.valid()]
        if len(nodes) > 1:
            for road in found:
                yield tags, road, nodes


def boxes_of(ways: list) -> np.ndarray:
    corners = [(min(n[2] for n in w[2]), min(n[1] for n in w[2]), max(n[2] for n in w[2]), max(n[1] for n in w[2])) for w in ways]
    return shapely.box(*(np.array(corners).T / 1e5))


def sort_out(ways, groups: list, districts: dict, folder: Path) -> list[Path]:
    """Writes the ways near the districts of each group to a file of its own."""
    keys = [(i, k) for i, group in enumerate(groups) for k in group]
    tree = shapely.STRtree(shapely.box(*shapely.bounds([districts[k][1] for _, k in keys]).T))
    paths = [folder / f"ways-{i}" for i in range(len(groups))]
    files = [open(path, "wb") for path in paths]
    while batch := list(itertools.islice(ways, BATCH)):
        near = [set() for _ in groups]
        for way, district in zip(*tree.query(boxes_of(batch)).tolist()):
            near[keys[district][0]].add(way)
        for file, found in zip(files, near):
            if found:
                pickle.dump([batch[i] for i in sorted(found)], file, pickle.HIGHEST_PROTOCOL)
    for file in files:
        file.close()
    return paths


def ways_in(path: Path) -> list:
    """Roads first, railways after them: the first edge sets the scale of a district, and railways must not move the roads."""
    ways = []
    with open(path, "rb") as file:
        while file.peek(1):
            ways += pickle.load(file)
    return sorted(ways, key=lambda way: way[1].kind == classify.RAIL)


def assign(ways: list, districts: dict, wanted: list) -> dict:
    """District -> indices of the ways that touch it."""
    tree = shapely.STRtree(boxes_of(ways))
    return {k: np.sort(tree.query(districts[k][1], predicate="intersects")) for k in wanted}


def build_district(key: str, name: str, ways: list, municipalities: dict) -> tuple[dict, bytes]:
    keys = sorted(k for k in municipalities if district_of(k) == key)
    tree = shapely.STRtree([municipalities[k][1] for k in keys])

    def municipality_of(lon, lat):
        found = [None] * len(lon)
        for point, area in zip(*tree.query(shapely.points(lon, lat), predicate="within")):
            found[point] = keys[area]
        return found

    edges = network.build_edges(ways, municipality_of)
    network.link_accompanying(edges)
    data = packformat.write(key, edges)
    entry = {"id": key, "name": name, "bytes": len(data), "sha256": hashlib.sha256(data).hexdigest(),
             "municipalities": sums(edges, municipalities)}
    return entry, data


def sums(edges: list, municipalities: dict) -> dict:
    """What there is to collect: [name, metres of streets, of tracks, of paths, of railways, number of named streets]."""
    meters, streets = defaultdict(lambda: [0.0] * 4), defaultdict(set)
    for e in edges:
        if e.beside:
            continue
        meters[e.municipality][e.kind] += sum(network.meters(a, b) for a, b in zip(e.points, e.points[1:]))
        if e.kind == classify.STREET and e.name:
            streets[e.municipality].add(e.name)
    return {k: [municipalities[k][0], *(round(m) for m in v), len(streets[k])] for k, v in sorted(meters.items())}


_shared = {}


def _job(key: str):
    s = _shared
    started = time.time()
    entry, data = build_district(key, s["districts"][key][0], [s["ways"][i] for i in s["assigned"][key]], s["municipalities"])
    (s["output"] / f"{key}.roads.gz").write_bytes(data)
    return entry, time.time() - started


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("extract")
    parser.add_argument("output", type=Path)
    parser.add_argument("--only", help="district keys, separated by commas")
    parser.add_argument("--jobs", type=int, default=min(8, os.cpu_count() or 1))
    options = parser.parse_args()

    build(options.extract, options.output, options.only and set(options.only.split(",")), options.jobs)


def build(extract: str, output: Path, only: set | None, jobs: int) -> None:
    date = date_of(extract)
    output.mkdir(parents=True, exist_ok=True)
    entries = []
    with tempfile.TemporaryDirectory(dir=output) as folder:
        needed = Path(folder) / "needed.osm.pbf"
        copy_needed(extract, needed)
        municipalities, districts = read_boundaries(str(needed))
        wanted = sorted(only or districts)
        if not wanted:
            sys.exit("no districts in this extract")
        if unknown := [k for k in wanted if k not in districts]:
            sys.exit(f"not in this extract: {', '.join(unknown)}")
        print(f"{len(wanted)} districts, data of {date}", flush=True)
        groups = [wanted[i:i + GROUP] for i in range(0, len(wanted), GROUP)]
        for group, path in zip(groups, sort_out(read_ways(str(needed)), groups, districts, Path(folder))):
            ways = ways_in(path)
            _shared.update(ways=ways, municipalities=municipalities, districts=districts, output=output,
                           assigned=assign(ways, districts, group))
            gc.collect()
            gc.freeze()  # otherwise the garbage collector of every process would make its own copy of all ways
            with multiprocessing.get_context("fork").Pool(jobs) as pool:
                for entry, seconds in pool.imap_unordered(_job, group):
                    report(entry, seconds)
                    entries.append(entry)
            gc.unfreeze()
            _shared.clear()
            del ways  # before the next group is loaded
            path.unlink()
    index = {"version": packformat.FORMAT, "date": date, "districts": sorted(entries, key=lambda e: e["id"])}
    (output / index_name()).write_text(json.dumps(index, ensure_ascii=False, separators=(",", ":")))


def report(entry: dict, seconds: float) -> None:
    total = [sum(m[i] for m in entry["municipalities"].values()) for i in range(1, 6)]
    print(f"{entry['id']} {entry['name']}: {entry['bytes'] / 1e6:.2f} MB, streets {total[0] / 1000:.0f} km, "
          f"tracks {total[1] / 1000:.0f} km, paths {total[2] / 1000:.0f} km, railways {total[3] / 1000:.0f} km, {total[4]} names, "
          f"{seconds:.0f} s", flush=True)


if __name__ == "__main__":
    main()

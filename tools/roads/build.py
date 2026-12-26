#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Builds the road files of all districts in an OpenStreetMap extract, and their index.

Usage: tools/roads/build.py EXTRACT.osm.pbf OUTPUT_DIR [--only 09162,09182] [--jobs 8]
Needs the Python packages osmium, shapely and numpy. The result is a database under the ODbL.
"""

import argparse
import hashlib
import json
import multiprocessing
import os
import re
import sys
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
AGS = "de:amtlicher_gemeindeschluessel"


def read_boundaries(extract: str) -> tuple[dict, dict]:
    """Municipalities (8 digits) and districts (5 digits): key -> (name, geometry)."""
    wkb = osmium.geom.WKBFactory()
    administrative = osmium.filter.TagFilter(("boundary", "administrative"))
    areas = (osmium.FileProcessor(extract).with_areas(administrative)
             .with_filter(osmium.filter.EntityFilter(osmium.osm.AREA)).with_filter(administrative))
    municipalities, districts = {}, {}
    for area in areas:
        key, name = area.tags.get(AGS), area.tags.get("name")
        if not key or not name or not re.fullmatch(r"\d{5}|\d{8}", key) or area.tags.get("admin_level") not in ("4", "6", "7", "8"):
            continue
        shape = shapely.from_wkb(wkb.create_multipolygon(area))
        (municipalities if len(key) == 8 else districts)[key] = (name, shape)
        if len(key) == 8 and area.tags.get("admin_level") in ("4", "6"):
            districts[key[:5]] = (name, shape)  # a city that is its own district
    return municipalities, districts


def read_ways(extract: str) -> list:
    """Roads first, railways after them: the first edge sets the scale of a district, and railways must not move the roads."""
    ways, rails = [], []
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
                (rails if road.kind == classify.RAIL else ways).append((tags, road, nodes))
    return ways + rails


def assign(ways: list, districts: dict, wanted: set) -> dict:
    """District -> indices of the ways that touch it."""
    keys = sorted(wanted)
    boxes = np.array([(min(n[2] for n in w[2]), min(n[1] for n in w[2]), max(n[2] for n in w[2]), max(n[1] for n in w[2]))
                      for w in ways]) / 1e5
    tree = shapely.STRtree(shapely.box(*boxes.T))
    return {k: np.sort(tree.query(districts[k][1], predicate="intersects")) for k in keys}


def build_district(key: str, name: str, ways: list, municipalities: dict) -> tuple[dict, bytes]:
    keys = sorted(k for k in municipalities if k[:5] == key)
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

    # Reading the ways and the boundaries are independent passes over the file.
    with multiprocessing.get_context("fork").Pool(1) as pool:
        boundaries = pool.apply_async(read_boundaries, (options.extract,))
        ways = read_ways(options.extract)
        municipalities, districts = boundaries.get()
    wanted = set(options.only.split(",")) if options.only else set(districts)
    if wanted - set(districts):
        sys.exit(f"not in this extract: {', '.join(sorted(wanted - set(districts)))}")
    options.output.mkdir(parents=True, exist_ok=True)
    _shared.update(ways=ways, municipalities=municipalities, districts=districts, output=options.output,
                   assigned=assign(ways, districts, wanted))
    entries = []
    with multiprocessing.get_context("fork").Pool(options.jobs) as pool:
        for entry, seconds in pool.imap_unordered(_job, sorted(wanted)):
            total = [sum(m[i] for m in entry["municipalities"].values()) for i in range(1, 6)]
            print(f"{entry['id']} {entry['name']}: {entry['bytes'] / 1e6:.2f} MB, streets {total[0] / 1000:.0f} km, "
                  f"tracks {total[1] / 1000:.0f} km, paths {total[2] / 1000:.0f} km, railways {total[3] / 1000:.0f} km, {total[4]} names, "
                  f"{seconds:.0f} s", flush=True)
            entries.append(entry)
    index = {"version": packformat.FORMAT, "districts": sorted(entries, key=lambda e: e["id"])}
    (options.output / f"index-{packformat.FORMAT}.json").write_text(json.dumps(index, ensure_ascii=False, separators=(",", ":")))


if __name__ == "__main__":
    main()

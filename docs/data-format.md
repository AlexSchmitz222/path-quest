<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Road data

Built by `tools/roads/build.py` from an OpenStreetMap extract, read by `RoadFile.kt`. The files are a database under the
ODbL, "© OpenStreetMap contributors", and are published apart from the app.

```
tools/roads/build.py EXTRACT.osm.pbf OUTPUT_DIR [--only 09162,09182] [--jobs 8]
```

Needs Python with `osmium`, `shapely` and `numpy`. Tests: `python -m unittest discover tests`.

## Terms

- **Area keys** are the official German ones: municipality 8 digits, district the first 5, state the first 2.
- **Edge**: a road from junction to junction inside one municipality. Edges meet where their end points have the same
  coordinates; there are no node ids. This also joins the files of neighbouring districts.
- **Piece**: an edge is cut into equal pieces of at most 50 m. Pieces are numbered through the file; the number is only
  valid for this one file.
- **Kind**: streets are everything from motorway to living street and pedestrian zone. Tracks are field and forest tracks
  and service roads. Paths are footpaths, cycleways, hiking trails, bridleways and steps. Railways are trains, trams, narrow
  gauge railways, funiculars and monorails.
- **Accompanying**: a line that is needed to match a track but must not count: the second carriageway of a divided road, a
  sidewalk or cycleway beside a street, a crossing, the second track of a railway, a siding, a crossover. Its pieces name the
  counted pieces they stand for, possibly none.
- **Twins**: pieces of the same kind with the same points, in either direction (short bits that rounding lays on each other).
  One is counted and the others accompany it.
- **Parallel tracks** of the same family (trains, trams, narrow gauge …) up to 25 m apart are one line, even if they belong to two
  railways: satellites cannot tell them apart. The longest track is the counted one.

Left out: driveways, car park aisles, everything closed to the public, squares, ways inside buildings. Of the railways:
undergrounds (no satellites in the tunnel), yards, spurs, disused lines, and tracks only for freight, industry or the military.
Railways and roads never share a junction, so a level crossing does not split a road.

## `index-1.json`

The number is the format version. An app that does not find its index asks for an update of the app.

```
{"version": 1, "districts": [{"id": "09182", "name": "Landkreis Miesbach", "bytes": 683600, "sha256": "…",
  "municipalities": {"09182132": ["Name", metres of streets, of tracks, of paths, of railways, number of named streets]}}]}
```

Optional: `"files": "https://example.org/roads/"`, the folder of the road files if they are not beside the index. Only `https`,
ending in `/`. The hashes still come from the index, so another host cannot change a file unnoticed. `build.py` does not write it yet.

## `<district>.roads.gz`

Gzip around one block of bytes. Numbers are unsigned LEB128 (7 bits per byte, lowest first, top bit: more follows).
Signed numbers are folded first: `n >= 0` becomes `2n`, `n < 0` becomes `-2n - 1`. Texts are a length and UTF-8 bytes.

| Part | Content |
|---|---|
| Head | `RQRD`, format version, district key |
| Tables | number of municipalities, their keys; number of street names, the names |
| Edges | number of edges, then one column after the other: |
| – flags | lowest two bits: 0 street, 1 track, 2 path, 3 railway (no room for a fifth kind); then 4 one-way for cars (from the first to the last point), 8 accompanying, 16 cars, 32 bicycles, 64 on foot (none of the three for railways, only trains use them), 128 main road (motorway to tertiary) or railway except trams |
| – municipality | index into the table |
| – name | index into the table plus 1, 0 for none |
| – pieces | number of pieces |
| – points | for every piece the number of points after its first one |
| Coordinates | for every point latitude and longitude in 1/100 000 degree, signed, as the difference to the previous point (also across edges). A piece starts with the last point of the piece before it, which is stored once. |
| Links | for every piece of an accompanying edge: a count, then the numbers of the counted pieces, signed, as the difference to the previous number |

Edges are sorted so that neighbours stand together, which compresses well. The same input always gives the same bytes.

## `app/src/main/assets/districts.json`

The outlines of the 401 districts, from Plate Quest (© BKG VG250, dl-de/by-2-0, simplified by up to about 440 m). `polygons` are rings of
longitude and latitude times `scale`, each pair as the difference to the one before. `type` (`city`, `county`) is only set for
the 22 names that two districts share. Not derived from OpenStreetMap and not mixed with the road data.

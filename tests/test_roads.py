# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Tests of tools/roads. Run: python -m unittest discover tests (needs numpy, shapely and osmium)."""

import contextlib
import hashlib
import io
import json
import math
import subprocess
import sys
import tempfile
import unittest
import unittest.mock
from pathlib import Path

import osmium

sys.path.insert(0, str(Path(__file__).parent.parent / "tools" / "roads"))

import build as builder  # noqa: E402
import classify  # noqa: E402
import network  # noqa: E402
import packformat  # noqa: E402
import release  # noqa: E402

LON = network.METERS_PER_E5 * math.cos(math.radians(48))


def place(x, y):
    """Metres east and north of 48 N, 11 E."""
    return 4_800_000 + round(y / network.METERS_PER_E5), 1_100_000 + round(x / LON)


def way(tags, *places):
    road = classify.classify_rail(tags) if "railway" in tags else classify.classify(tags)
    return tags, road, [(p, *place(*p)) for p in places]


def build(*ways):
    edges = network.build_edges(list(ways), lambda lon, lat: ["09182132"] * len(lon))
    network.link_accompanying(edges)
    return edges


def total(edges, **wanted):
    return sum(network.meters(a, b) for e in edges if all(getattr(e, k) == v for k, v in wanted.items())
               for a, b in zip(e.points, e.points[1:]))


class Classify(unittest.TestCase):
    def check(self, expected_kind, expected_modes, **tags):
        road = classify.classify({k.replace("__", ":"): v for k, v in tags.items()})
        self.assertEqual((expected_kind, expected_modes), road and (road.kind, road.modes), tags)

    def test_kinds_and_modes(self):
        everyone = classify.CAR | classify.BIKE | classify.WALK
        self.check(classify.STREET, everyone, highway="residential")
        self.check(classify.STREET, classify.CAR, highway="motorway")
        self.check(classify.STREET, classify.CAR, highway="primary", motorroad="yes")
        self.check(classify.STREET, classify.WALK, highway="pedestrian")
        self.check(classify.PATH, classify.WALK, highway="footway")
        self.check(classify.PATH, classify.WALK | classify.BIKE, highway="footway", bicycle="yes")
        self.check(classify.TRACK, classify.WALK | classify.BIKE, highway="track")
        self.check(classify.TRACK, everyone, highway="track", tracktype="grade1")
        self.check(classify.TRACK, classify.WALK | classify.BIKE, highway="track", tracktype="grade1", motor_vehicle="agricultural")

    def test_general_access_never_adds_a_mode(self):
        self.check(classify.PATH, classify.WALK, highway="footway", access="yes")

    def test_own_tag_beats_general_tag(self):
        self.check(classify.TRACK, classify.WALK, highway="service", access="private", foot="yes")

    def test_left_out(self):
        for tags in ({"highway": "service", "service": "driveway"}, {"highway": "service", "service": "parking_aisle"},
                     {"highway": "residential", "access": "private"}, {"highway": "construction"}, {"highway": "bus_stop"},
                     {"highway": "footway", "area": "yes"}, {"highway": "corridor"}, {}):
            self.assertIsNone(classify.classify(tags), tags)

    def test_railways(self):
        rail = lambda **tags: classify.classify_rail({k.replace("__", ":"): v for k, v in tags.items()})  # noqa: E731
        for kind in ("rail", "light_rail", "tram", "narrow_gauge", "funicular", "monorail", "preserved"):
            self.assertEqual((classify.RAIL, 0, classify.MAIN), (rail(railway=kind).kind, rail(railway=kind).modes, rail(railway=kind).role))
        self.assertEqual(classify.MAIN, rail(railway="rail", access="no", usage="main", railway__traffic_mode="mixed").role)
        self.assertEqual(classify.CONNECTOR, rail(railway="rail", service="siding").role)
        self.assertEqual(classify.CONNECTOR, rail(railway="rail", service="crossover").role)

    def test_railways_without_passengers(self):
        for tags in ({"railway": "subway"}, {"railway": "abandoned"}, {"railway": "disused"}, {"railway": "platform"},
                     {"railway": "rail", "service": "yard"}, {"railway": "rail", "service": "spur"},
                     {"railway": "rail", "usage": "industrial"}, {"railway": "rail", "usage": "military"},
                     {"railway": "rail", "railway:traffic_mode": "freight"}, {"highway": "residential"}, {}):
            self.assertIsNone(classify.classify_rail(tags), tags)

    def test_oneway(self):
        self.assertEqual(1, classify.oneway({"highway": "motorway"}))
        self.assertEqual(-1, classify.oneway({"highway": "residential", "oneway": "-1"}))
        self.assertEqual(1, classify.oneway({"highway": "tertiary", "junction": "roundabout"}))
        self.assertEqual(0, classify.oneway({"highway": "residential"}))


class Pieces(unittest.TestCase):
    def test_cut_into_equal_pieces(self):
        points, ends = network.cut([place(0, 0), place(120, 0)])
        self.assertEqual(3, len(ends))
        begin = 0
        for end in ends:
            self.assertAlmostEqual(40, sum(network.meters(a, b) for a, b in zip(points[begin:end + 1], points[begin + 1:end + 1])), delta=1.5)
            begin = end

    def test_short_road_is_one_piece(self):
        self.assertEqual(1, len(network.cut([place(0, 0), place(20, 0)])[1]))

    def test_split_at_junctions(self):
        street = {"highway": "residential", "name": "A"}
        edges = build(way(street, (0, 0), (100, 0), (200, 0)), way({"highway": "track"}, (100, 0), (100, 90)))
        self.assertEqual(3, len(edges))

    def test_against_the_way(self):
        edges = build(way({"highway": "residential", "oneway": "-1"}, (0, 0), (40, 0)))
        self.assertEqual(place(40, 0), edges[0].points[0])

    def test_outside_is_dropped_and_borders_split(self):
        def west_only(lon, lat):
            return ["09182132" if x < 11 + 100 / LON / 1e5 else None for x in lon]
        edges = network.build_edges([way({"highway": "track"}, (0, 0), (200, 0))], west_only)
        self.assertAlmostEqual(100, total(edges), delta=25)  # borders split between pieces, not inside them

    def test_empty(self):
        self.assertEqual([], build())


class Accompanying(unittest.TestCase):
    ROAD = {"highway": "primary", "name": "Ring", "oneway": "yes"}

    def check_divided(self, ways):
        edges = build(*ways)
        self.assertAlmostEqual(400, total(edges, beside=False), delta=5)
        self.assertAlmostEqual(400, total(edges, beside=True), delta=5)
        linked = {m for e in edges if e.beside for links in e.links for m in links}
        counted = {(i, j) for i, e in enumerate(edges) if not e.beside for j in range(len(e.cuts))}
        self.assertEqual(counted, linked)  # driving either side collects everything

    def test_divided_road_counts_once_in_every_direction(self):
        for angle in range(0, 360, 15):
            c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
            turn = lambda x, y: (x * c - y * s, x * s + y * c)  # noqa: B023, E731
            with self.subTest(angle=angle):
                self.check_divided([way(self.ROAD, turn(0, 0), turn(400, 0)), way(self.ROAD, turn(400, 18), turn(0, 18))])

    def test_different_streets_are_no_divided_road(self):
        edges = build(way({**self.ROAD, "name": "A"}, (0, 0), (200, 0)), way({**self.ROAD, "name": "B"}, (200, 18), (0, 18)))
        self.assertEqual(0, total(edges, beside=True))

    def test_same_direction_is_no_divided_road(self):
        edges = build(way(self.ROAD, (0, 0), (200, 0)), way(self.ROAD, (0, 18), (200, 18)))
        self.assertEqual(0, total(edges, beside=True))

    def test_sidewalk_belongs_to_the_street(self):
        street = way({"highway": "residential", "name": "A"}, (0, 0), (200, 0))
        edges = build(street, way({"highway": "footway", "footway": "sidewalk"}, (0, 20), (200, 20)))
        self.assertAlmostEqual(200, total(edges, beside=False), delta=3)
        self.assertTrue(all(links for e in edges if e.beside for links in e.links))

    def test_untagged_path_beside_and_away(self):
        street = way({"highway": "residential", "name": "A"}, (0, 0), (300, 0))
        self.assertAlmostEqual(300, total(build(street, way({"highway": "path"}, (0, 9), (300, 9))), beside=True), delta=3)
        self.assertEqual(0, total(build(street, way({"highway": "path"}, (0, 40), (300, 40))), beside=True))
        self.assertEqual(0, total(build(street, way({"highway": "path"}, (150, 5), (150, 300))), beside=True))

    def test_path_beside_a_motorway_is_its_own(self):
        edges = build(way({"highway": "motorway", "ref": "A 8"}, (0, 0), (300, 0)), way({"highway": "path"}, (0, 12), (300, 12)))
        self.assertEqual(0, total(edges, beside=True))

    def test_compulsory_cycleway_belongs_to_the_street(self):
        street = way({"highway": "secondary", "name": "A", "bicycle": "use_sidepath"}, (0, 0), (300, 0))
        edges = build(street, way({"highway": "cycleway", "oneway": "yes"}, (0, 9), (300, 9)))
        self.assertAlmostEqual(300, total(edges, beside=True), delta=3)

    def test_crossing_is_never_counted(self):
        edges = build(way({"highway": "footway", "footway": "crossing"}, (0, 0), (0, 12)))
        self.assertEqual(0, total(edges, beside=False))


class Tracks(unittest.TestCase):
    RAIL = {"railway": "rail"}

    def check_links(self, edges):
        """Riding on any track collects the whole line."""
        linked = {m for e in edges if e.beside for links in e.links for m in links}
        self.assertEqual({(i, j) for i, e in enumerate(edges) if not e.beside for j in range(len(e.cuts))}, linked)

    def test_parallel_tracks_count_once(self):
        for others in ((4,), (4, 9, 14), (-4, 4)):
            for back in (False, True):
                with self.subTest(others=others, back=back):
                    edges = build(way(self.RAIL, (0, 0), (420, 0)), *(
                        way(self.RAIL, *(((400, y), (0, y)) if back else ((0, y), (400, y)))) for y in others))
                    self.assertAlmostEqual(420, total(edges, beside=False), delta=3)
                    self.assertTrue(all(links for e in edges if e.beside for links in e.links))
                    self.check_links(edges)

    def test_a_single_line_is_not_beside_itself(self):
        edges = build(way(self.RAIL, (0, 0), (210, 0), (400, 30)), way(self.RAIL, (400, 30), (600, 60)))
        self.assertEqual(0, total(edges, beside=True))

    def test_lines_apart_crossing_or_of_another_family_stay_their_own(self):
        line = way(self.RAIL, (0, 0), (300, 0))
        for other in (way(self.RAIL, (0, 40), (300, 40)), way(self.RAIL, (150, -200), (150, 200)),
                      way({"railway": "tram"}, (0, 10), (300, 10))):
            self.assertEqual(0, total(build(line, other), beside=True))

    def test_a_track_between_two_lines_stands_for_the_nearer_one(self):
        edges = build(way(self.RAIL, (0, 0), (420, 0)), way(self.RAIL, (0, 30), (410, 30)), way(self.RAIL, (0, 10), (400, 10)))
        main = [i for i, e in enumerate(edges) if not e.beside]
        self.assertEqual(2, len(main))
        nearer = next(i for i in main if edges[i].points[0] == place(0, 0))
        self.assertEqual({nearer}, {m[0] for e in edges if e.beside for links in e.links for m in links})

    def test_sidings_never_count_but_stand_for_the_line(self):
        siding = way({**self.RAIL, "service": "siding"}, (0, 5), (300, 5))
        self.assertEqual(0, total(build(siding), beside=False))
        edges = build(siding, way(self.RAIL, (0, 0), (300, 0)))
        self.assertAlmostEqual(300, total(edges, beside=False), delta=3)
        self.check_links(edges)

    def test_a_level_crossing_is_no_junction(self):
        edges = build(way({"highway": "residential"}, (0, 0), (20, 0), (40, 0)), way(self.RAIL, (20, -20), (20, 0), (20, 20)))
        self.assertEqual(2, len(edges))

    def test_streets_and_railways_do_not_touch_each_other(self):
        street = way({"highway": "residential", "name": "A"}, (0, 0), (300, 0))
        edges = build(street, way({"railway": "tram"}, (0, 3), (300, 3)))
        self.assertEqual(0, total(edges, beside=True))


class Twins(unittest.TestCase):
    """Pieces with the same kind and points, in either direction, count once."""

    PATH = {"highway": "path"}

    def check(self, edges, meters):
        def either_way(points):
            return min(points, points[::-1])

        lines = [(e.kind, tuple(either_way(e.points[a:b + 1])))
                 for e in edges if not e.beside for a, b in zip([0, *e.cuts], e.cuts)]
        self.assertEqual(len(set(lines)), len(lines))
        self.assertAlmostEqual(meters, total(edges, beside=False), delta=1)
        sums = builder.sums(edges, {"09182132": ("Name", None)})["09182132"]
        self.assertAlmostEqual(meters, sum(sums[1:5]), delta=1)
        for e in edges:
            if e.beside:
                for a, b, links in zip([0, *e.cuts], e.cuts, e.links):
                    self.assertEqual([either_way(e.points[a:b + 1])], [either_way(self.line(edges, m)) for m in links])

    def line(self, edges, link):
        edge, piece = link
        self.assertFalse(edges[edge].beside)
        return edges[edge].points[([0, *edges[edge].cuts])[piece]:edges[edge].cuts[piece] + 1]

    def test_the_same_line_counts_once(self):
        for copies in (2, 3):
            with self.subTest(copies=copies):
                self.check(build(*[way(self.PATH, (0, 0), (120, 0))] * copies), 120)

    def test_the_same_line_the_other_way_round_counts_once(self):
        self.check(build(way(self.PATH, (0, 0), (120, 0)), way(self.PATH, (120, 0), (0, 0))), 120)

    def test_only_the_shared_part_of_an_edge(self):
        short = way(self.PATH, (0, 0), (40, 0))
        self.check(build(short, way(self.PATH, (0, 0), (40, 0), (80, 0))), 80)

    def test_the_named_twin_is_counted(self):
        unnamed, named = way({"highway": "residential"}, (0, 0), (40, 0)), way(
            {"highway": "residential", "name": "A"}, (0, 0), (40, 0))
        edges = build(unnamed, named)
        self.check(edges, 40)
        self.assertEqual(["A"], [e.name for e in edges if not e.beside])
        self.assertEqual(1, builder.sums(edges, {"09182132": ("Name", None)})["09182132"][5])

    def test_another_kind_is_another_line(self):
        edges = build(way(self.PATH, (0, 0), (40, 0)), way({"highway": "track"}, (0, 0), (40, 0)))
        self.assertEqual(0, total(edges, beside=True))

    def test_what_accompanied_a_twin_stands_for_the_counted_one(self):
        street = way({"highway": "residential", "name": "A"}, (0, 0), (40, 0))
        edges = build(street, street, way({"highway": "footway", "footway": "sidewalk"}, (0, 8), (40, 8)))
        self.assertAlmostEqual(40, total(edges, beside=False), delta=1)
        self.assertTrue(all(links for e in edges if e.beside for links in e.links))


class Format(unittest.TestCase):
    def test_railways_use_the_last_kind(self):
        self.assertEqual(3, classify.RAIL)  # two bits, nothing left for a fifth kind
        self.assertIn("rail", classify.MAJOR)
        self.assertNotIn("tram", classify.MAJOR)

    def test_main_roads(self):
        self.assertIn("primary_link", classify.MAJOR)
        self.assertNotIn("residential", classify.MAJOR)

    def test_numbers(self):
        w = packformat.Writer()
        for value in (0, 127, 128, 300):
            w.number(value)
        for value in (0, -1, 1, -64, 64):
            w.signed(value)
        self.assertEqual(bytes([0, 127, 128, 1, 172, 2, 0, 1, 2, 127, 128, 1]), bytes(w.out))

    def test_same_input_gives_the_same_file(self):
        ways = [way({"highway": "residential", "name": "A"}, (0, 0), (120, 0)), way({"highway": "track"}, (120, 0), (120, 90))]
        self.assertEqual(packformat.write("09182", build(*ways)), packformat.write("09182", build(*ways)))


class Extract(unittest.TestCase):
    """From an extract to files: two square districts side by side with one municipality each, and a road through both."""

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = Path(folder.name)

    def extract(self, districts=("09001", "09002"), date="2026-12-28T20:21:22Z") -> str:
        header = osmium.io.Header()
        if date:
            header.set("osmosis_replication_timestamp", date)
        path = str(self.folder / "extract.osm.pbf")
        nodes, ways, relations = [], [], []

        def way(points, **tags):
            for lon, lat in points:
                nodes.append(osmium.osm.mutable.Node(id=len(nodes) + 1, location=(lon, lat), version=1))
            refs = range(len(nodes) - len(points) + 1, len(nodes) + 1)
            ways.append(osmium.osm.mutable.Way(id=len(ways) + 1, nodes=list(refs), tags=tags, version=1))
            return ways[-1].id

        for i, key in enumerate(districts):
            west, east = 11 + i / 10, 11.1 + i / 10
            for area, level in ((key, "6"), (key + "001", "8")):
                corners = [(west, 48), (east, 48), (east, 48.1), (west, 48.1)]
                sides = [("w", way([a, b]), "outer") for a, b in zip(corners, corners[1:] + corners[:1])]
                tags = {"type": "boundary", "boundary": "administrative", "admin_level": level, "name": f"Area {area}",
                        "de:amtlicher_gemeindeschluessel": area}
                relations.append(osmium.osm.mutable.Relation(id=len(relations) + 1, members=sides, tags=tags, version=1))
        way([(11.01, 48.05), (11.19, 48.05)], highway="residential", name="Long Road")
        way([(11.02, 48.06), (11.03, 48.06)], railway="rail", usage="main")
        way([(11.04, 48.07), (11.05, 48.07)], building="yes")
        with osmium.SimpleWriter(path, header=header, overwrite=True) as writer:
            for thing in (*nodes, *ways, *relations):
                writer.add(thing)
        return path

    def build(self, name: str, only=None) -> dict[str, bytes]:
        with contextlib.redirect_stdout(io.StringIO()):
            builder.build(str(self.folder / "extract.osm.pbf"), self.folder / name, only, jobs=1)
        return {f.name: f.read_bytes() for f in (self.folder / name).iterdir()}

    def test_index_and_files(self):
        self.extract()
        files = self.build("all")
        self.assertEqual({"09001.roads.gz", "09002.roads.gz", "index-DE-1.json"}, set(files))
        index = json.loads(files["index-DE-1.json"])
        self.assertEqual((1, "2026-12-28", ["09001", "09002"]), (index["version"], index["date"], [d["id"] for d in index["districts"]]))
        for district in index["districts"]:
            data = files[district["id"] + ".roads.gz"]
            self.assertEqual((len(data), hashlib.sha256(data).hexdigest()), (district["bytes"], district["sha256"]))
        name, streets, tracks, paths, rails, names = index["districts"][0]["municipalities"]["09001001"]
        self.assertEqual(("Area 09001001", 0, 0, 1), (name, tracks, paths, names))
        self.assertAlmostEqual(6700, streets, delta=100)
        self.assertAlmostEqual(740, rails, delta=20)

    def test_groups_do_not_change_the_files(self):
        self.extract()
        together = self.build("together")
        with unittest.mock.patch.object(builder, "GROUP", 1), unittest.mock.patch.object(builder, "BATCH", 1):
            self.assertEqual(together, self.build("apart"))

    def test_only_some(self):
        self.extract()
        self.assertEqual({"09002.roads.gz", "index-DE-1.json"}, set(self.build("some", {"09002"})))

    def test_nothing_is_written_without_districts_or_date(self):
        for extract, only in ((dict(districts=()), None), ({}, {"09003"}), (dict(date=""), None)):
            self.extract(**extract)
            with self.assertRaises(SystemExit):
                self.build("none", only)
            self.assertEqual([], [f for f in self.folder.glob("none/*")])


    def test_check_before_a_release(self):
        self.extract()
        self.build("all")
        folder = self.folder / "all"
        country, path = release.find_index(folder)
        index = json.loads(path.read_text())
        both = {"09001", "09002"}
        self.assertEqual(("DE", []), (country, release.problems(folder, index, both)))
        self.assertEqual(["missing: 09003"], release.problems(folder, index, both | {"09003"}))
        self.assertEqual(["unknown to the app: 09002"], release.problems(folder, index, {"09001"}))
        (folder / "09001.roads.gz").write_bytes(b"other")
        (folder / "09002.roads.gz").rename(folder / "09009.roads.gz")
        self.assertEqual(["not in the index: 09009.roads.gz", "not the file of the index: 09001.roads.gz", "no file: 09002.roads.gz"],
                         release.problems(folder, index, both))


def index_of(**districts) -> dict:
    """An index with one municipality per district: d09001=(streets, tracks, paths, railways) in metres."""
    return {"date": "2026-12-28", "districts": [
        {"id": key[1:], "name": f"Area {key[1:]}", "municipalities": {f"{key[1:]}001": ["Name", *meters, 7]}} for key, meters in districts.items()
    ]}


class Changes(unittest.TestCase):
    before = index_of(d09001=(200_000, 100_000, 80_000, 5_000), d09002=(200_000, 100_000, 80_000, 0))

    def test_usual_changes_are_fine(self):
        self.assertEqual({}, release.changes(self.before, self.before))
        now = index_of(d09001=(200_000, 105_000, 76_000, 5_900), d09002=(200_000, 100_000, 80_000, 1_000))
        self.assertEqual({}, release.changes(now, self.before))

    def test_every_kind_counts_for_itself(self):
        now = index_of(d09001=(200_000, 100_000, 80_000, 0), d09002=(200_000, 106_000, 74_000, 0))
        self.assertEqual({"09001": "09001 Area 09001: railways 5 -> 0 km", "09002": "09002 Area 09002: tracks 100 -> 106 km, paths 80 -> 74 km"},
                         release.changes(now, self.before))

    def test_new_and_missing_districts(self):
        now = index_of(d09001=(200_000, 100_000, 80_000, 5_000), d09003=(1, 1, 1, 1))
        self.assertEqual({"09002": "09002 Area 09002: gone", "09003": "09003 Area 09003: new"}, release.changes(now, self.before))

    def test_only_districts_that_were_looked_at_pass(self):
        now = index_of(d09001=(100_000, 100_000, 80_000, 5_000), d09002=(100_000, 100_000, 80_000, 0))
        with contextlib.redirect_stdout(io.StringIO()):
            with self.assertRaisesRegex(SystemExit, "--seen 09002$"):
                release.compare(now, self.before, {"09001"})
            release.compare(now, self.before, {"09001", "09002"})


class FakeGitHub:
    """What release.py uses of `gh`. `failing`: so many uploads break off after their first file."""

    def __init__(self, failing=0):
        self.releases, self.failing = {}, failing

    def __call__(self, *arguments):
        command, options = arguments[1], list(arguments[2:])
        if command == "list":
            return json.dumps([{"tagName": t, "isDraft": r["draft"], "isLatest": r["latest"]} for t, r in self.releases.items()])
        tag = options.pop(0)
        if command == "create":
            self.releases[tag] = {"draft": "--draft" in options, "latest": False, "files": {}}
        files = self.releases[tag]["files"]
        if command == "view":
            return json.dumps({"assets": [{"name": n, "size": len(d)} for n, d in files.items()]})
        if command == "upload":
            paths = options[options.index("--clobber") + 1:]
            self.failing -= 1
            for path in map(Path, paths[:1] if self.failing >= 0 else paths):
                files[path.name] = path.read_bytes()
            if self.failing >= 0:
                raise subprocess.CalledProcessError(1, "gh", stderr="slow down")
        if command == "download":
            for name, data in files.items():
                if name.startswith("index-"):
                    (Path(options[options.index("--dir") + 1]) / name).write_bytes(data)
        if command == "edit":
            for other in self.releases.values():
                other["latest"] = False
            self.releases[tag].update(draft=False, latest=True)
        return ""


class Release(unittest.TestCase):
    def publish(self, github, country, date, districts):
        index = {"version": 1, "date": date, "districts": [{"id": d} for d in districts]}
        with tempfile.TemporaryDirectory() as name:
            folder = Path(name)
            for district in districts:
                (folder / f"{district}.roads.gz").write_bytes(date.encode())
            (folder / f"index-{country}-1.json").write_text(json.dumps(index))
            with (unittest.mock.patch.object(release, "gh", github), unittest.mock.patch.object(release.time, "sleep"),
                  contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO())):
                release.publish(folder, country, index, f"{country}-{date}")

    def test_the_latest_release_leads_to_every_country(self):
        github = FakeGitHub()
        for country, date, districts in (("DE", "2026-12-28", ["09001"]), ("AT", "2027-01-05", ["AT-704"]), ("DE", "2027-03-28", ["09001"])):
            self.publish(github, country, date, districts)
        latest = [t for t, r in github.releases.items() if r["latest"]]
        self.assertEqual(["DE-2027-03-28"], latest)
        files = github.releases[latest[0]]["files"]
        self.assertEqual({"09001.roads.gz", "index-DE-1.json", "index-AT-1.json"}, set(files))
        for country, tag in (("DE", "DE-2027-03-28"), ("AT", "AT-2027-01-05")):
            index = json.loads(files[f"index-{country}-1.json"])
            self.assertEqual(f"https://github.com/{release.REPOSITORY}/releases/download/{tag}/", index["files"])
            self.assertTrue(all(d["id"] + ".roads.gz" in github.releases[tag]["files"] for d in index["districts"]))

    def test_the_index_the_app_gets_now(self):
        github = FakeGitHub()
        with unittest.mock.patch.object(release, "gh", github):
            self.assertIsNone(release.published("index-DE-1.json"))
            for date in ("2026-12-28", "2027-03-28"):
                self.publish(github, "DE", date, ["09001"])
            self.assertEqual("2027-03-28", release.published("index-DE-1.json")["date"])
            self.assertIsNone(release.published("index-AT-1.json"))

    def test_an_interrupted_upload_goes_on(self):
        github = FakeGitHub(failing=2)
        self.publish(github, "DE", "2026-12-28", ["09001", "09002", "09003"])
        self.assertEqual(4, len(github.releases["DE-2026-12-28"]["files"]))
        self.assertTrue(github.releases["DE-2026-12-28"]["latest"])

    def test_an_incomplete_release_stays_a_draft(self):
        github = FakeGitHub()
        self.publish(github, "DE", "2026-12-28", ["09001"])
        github.failing = 100
        with self.assertRaises(SystemExit):
            self.publish(github, "DE", "2027-03-28", [f"09{i:03}" for i in range(20)])
        self.assertTrue(github.releases["DE-2027-03-28"]["draft"])
        self.assertTrue(github.releases["DE-2026-12-28"]["latest"])

    def test_a_published_release_is_never_changed(self):
        github = FakeGitHub()
        self.publish(github, "DE", "2026-12-28", ["09001"])
        with self.assertRaises(SystemExit):
            self.publish(github, "DE", "2026-12-28", ["09001"])


if __name__ == "__main__":
    unittest.main()

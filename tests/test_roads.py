# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Tests of tools/roads. Run: python -m unittest discover tests (needs numpy, shapely and osmium)."""

import math
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent.parent / "tools" / "roads"))

import build as builder  # noqa: E402
import classify  # noqa: E402
import network  # noqa: E402
import packformat  # noqa: E402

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


if __name__ == "__main__":
    unittest.main()

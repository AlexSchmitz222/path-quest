# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""From classified ways to edges, pieces and the links of accompanying lines to the line that is counted.

An edge runs from junction to junction inside one municipality and is cut into pieces of at most 50 m. Some lines
only accompany a street: the second carriageway of a divided road, a sidewalk, a cycleway beside the road. The same holds
for the second track of a railway. They are needed to match a track, but the street or line must count once. Their pieces are "accompanying" and name the counted
pieces ("mains") they stand for. So is a piece whose line another counted piece already has, in either direction.
"""

import math
from collections import Counter
from dataclasses import dataclass, field

import numpy as np
import shapely

import classify

PIECE_METERS = 50.0
METERS_PER_E5 = 1.11195  # one 1/100 000 degree of latitude on a sphere of 6371 km

# Limits for the accompanying lines, in metres and degrees.
CARRIAGEWAY_GAP = {"motorway": 70.0, "trunk": 60.0}
CARRIAGEWAY_GAP_OTHER = 35.0
SIDEWALK_GAP, SIDEWALK_ANGLE = 30.0, 30.0
BESIDE_GAP, BESIDE_ANGLE = 15.0, 20.0
BESIDE_GAP_WIDE = 25.0  # main roads are wide, and their sidewalks often have no tag of their own
WIDE = {"trunk", "primary", "secondary"}
BESIDE_SHARE = 0.6
BESIDE_KINDS = {"footway", "path", "cycleway"}
# Satellites cannot tell parallel tracks apart, so they are one line, also where two lines share an embankment.
RAIL_GAP, RAIL_ANGLE = 25.0, 20.0


@dataclass
class Edge:
    points: list  # [(lat_e5, lon_e5), ...], in driving direction for one-way roads
    cuts: list  # index into points where each piece ends
    municipality: str
    name: str | None
    ref: str | None
    highway: str  # for railways the value of "railway"
    kind: int
    modes: int
    oneway: bool
    role: int
    roundabout: bool = False
    beside: bool = False  # accompanies a street, is never counted itself
    links: list = field(default_factory=list)  # per piece: ids of the counted pieces it stands for


def meters(a, b) -> float:
    return math.hypot(b[0] - a[0], (b[1] - a[1]) * math.cos(math.radians((a[0] + b[0]) / 2e5))) * METERS_PER_E5


def cut(points: list) -> tuple[list, list]:
    """Adds points so that the line splits into equal pieces of at most 50 m; returns points and the piece ends."""
    steps = [meters(a, b) for a, b in zip(points, points[1:])]
    total = sum(steps)
    count = max(1, math.ceil(total / PIECE_METERS))
    out, ends, done, target = [points[0]], [], 0.0, total / count
    for a, b, step in zip(points, points[1:], steps):
        while len(ends) < count - 1 and done + step >= target * (len(ends) + 1):
            t = (target * (len(ends) + 1) - done) / step if step else 0.0
            p = (round(a[0] + (b[0] - a[0]) * t), round(a[1] + (b[1] - a[1]) * t))
            if p != out[-1]:
                out.append(p)
            ends.append(len(out) - 1)
        if b != out[-1]:
            out.append(b)
        done += step
    ends.append(len(out) - 1)
    # Rounding can make a very short piece vanish.
    return out, [e for i, e in enumerate(ends) if e > (ends[i - 1] if i else 0)]


def split_at_junctions(ways: list) -> list:
    """`ways`: (tags, road, [(node id, lat_e5, lon_e5)]). Returns (tags, road, points) from junction to junction."""
    uses = Counter()  # a level crossing is no junction: nobody turns from the road onto the rails
    for _, road, nodes in ways:
        rail = road.kind == classify.RAIL
        uses.update((rail, n[0]) for n in nodes)
        uses.update(((rail, nodes[0][0]), (rail, nodes[-1][0])))  # the ends always split
    out = []
    for tags, road, nodes in ways:
        start = 0
        for i in range(1, len(nodes)):
            if i == len(nodes) - 1 or uses[road.kind == classify.RAIL, nodes[i][0]] > 1:
                points = [nodes[start][1:]]
                for n in nodes[start + 1:i + 1]:
                    if n[1:] != points[-1]:
                        points.append(n[1:])
                if len(points) > 1:
                    out.append((tags, road, points[::-1] if road.oneway < 0 else points))
                start = i
    return out


def build_edges(ways: list, municipality_of) -> list[Edge]:
    """`municipality_of`: (lon array, lat array) in degrees -> list of keys or None. Edges outside are dropped."""
    raw, middles = [], []
    for tags, road, points in split_at_junctions(ways):
        points, ends = cut(points)
        raw.append((tags, road, points, ends))
        begin = 0
        for end in ends:
            middles.append(midpoint(points[begin:end + 1]))
            begin = end
    if not raw:
        return []
    places = np.array(middles) / 1e5
    keys = municipality_of(places[:, 1], places[:, 0])
    edges, at = [], 0
    for tags, road, points, ends in raw:
        begin, first = 0, 0
        own = keys[at:at + len(ends)]
        at += len(ends)
        for i in range(len(ends)):
            if i + 1 < len(ends) and own[i + 1] == own[i]:
                continue
            if own[i] is not None:
                edges.append(Edge(
                    points[begin:ends[i] + 1], [e - begin for e in ends[first:i + 1]], own[i],
                    tags.get("name") or None, tags.get("ref") or None,
                    tags["railway" if road.kind == classify.RAIL else "highway"], road.kind, road.modes,
                    road.oneway != 0, road.role, tags.get("junction") in ("roundabout", "circular"),
                ))
            begin, first = ends[i], i + 1
    return edges


def midpoint(points: list) -> tuple[float, float]:
    half = sum(meters(a, b) for a, b in zip(points, points[1:])) / 2
    for a, b in zip(points, points[1:]):
        step = meters(a, b)
        if half <= step and step:
            return a[0] + (b[0] - a[0]) * half / step, a[1] + (b[1] - a[1]) * half / step
        half -= step
    return points[-1]


class Pieces:
    """All pieces of a list of edges as arrays, in metres on a plane that is good enough within one district."""

    def __init__(self, edges: list[Edge]):
        self.edge, lines, middles = [], [], []
        scale = math.cos(math.radians(edges[0].points[0][0] / 1e5)) if edges else 1.0
        for i, e in enumerate(edges):
            begin = 0
            for end in e.cuts:
                part = e.points[begin:end + 1]
                self.edge.append(i)
                lines.append([(p[1] * scale * METERS_PER_E5, p[0] * METERS_PER_E5) for p in part])
                m = midpoint(part)
                middles.append((m[1] * scale * METERS_PER_E5, m[0] * METERS_PER_E5))
                begin = end
        self.edge = np.array(self.edge, dtype=np.int64)
        self.lines = np.array([shapely.LineString(line) for line in lines], dtype=object)
        self.middle = np.array(middles).reshape(-1, 2)
        ends = np.array([(line[-1][0] - line[0][0], line[-1][1] - line[0][1]) for line in lines]).reshape(-1, 2)
        norm = np.hypot(ends[:, 0], ends[:, 1])
        self.direction = ends / np.where(norm == 0, 1, norm)[:, None]
        self.length = shapely.length(self.lines) if len(lines) else np.zeros(0)


def _pairs(middles, lines, distance):
    """Index pairs (middle, line) that are at most `distance` metres apart, and how far."""
    if not len(middles) or not len(lines):
        return np.zeros(0, int), np.zeros(0, int), np.zeros(0)
    points = shapely.points(middles)
    a, b = shapely.STRtree(lines).query(points, predicate="dwithin", distance=distance)
    return a, b, shapely.distance(points[a], lines[b])


def _nearest(a, b, d) -> dict:
    """The nearest partner of every `a`."""
    order = np.lexsort((b, d, a))
    a, b = a[order], b[order]
    first = np.ones(len(a), bool)
    first[1:] = a[1:] != a[:-1]
    return dict(zip(a[first].tolist(), b[first].tolist()))


def link_accompanying(edges: list[Edge]) -> None:
    """Finds second carriageways, paths beside streets, second tracks and twins and links their pieces to the counted ones.

    An edge can be partly accompanying: it is then split, so that every edge is either counted or not.
    """
    if not edges:
        return
    p = Pieces(edges)
    n = len(p.edge)
    of = lambda values: np.array(values)[p.edge]  # noqa: E731
    street = of([e.kind == classify.STREET for e in edges])
    beside = np.zeros(n, bool)
    links: list[set] = [set() for _ in range(n)]

    _link_carriageways(edges, p, beside, links)
    _link_paths(edges, p, street, beside, links)
    _link_tracks(edges, p, beside, links)
    _link_twins(edges, beside, links)  # last: it looks at what is still counted

    out, begin_piece = [], 0
    ids = np.full(n, -1)
    pieces_of_edge = []
    for e in edges:  # split edges where "beside" changes
        count = len(e.cuts)
        flags = beside[begin_piece:begin_piece + count]
        first = 0
        for i in range(count):
            if i + 1 < count and flags[i + 1] == flags[i]:
                continue
            start = e.cuts[first - 1] if first else 0
            part = Edge(e.points[start:e.cuts[i] + 1], [c - start for c in e.cuts[first:i + 1]], e.municipality, e.name,
                        e.ref, e.highway, e.kind, e.modes, e.oneway, e.role, e.roundabout, bool(flags[i]))
            out.append(part)
            pieces_of_edge.append(range(begin_piece + first, begin_piece + i + 1))
            first = i + 1
        begin_piece += count
    # Links hold (edge, piece within the edge) so that the edges can still be sorted.
    for i, pieces in enumerate(pieces_of_edge):
        for j, old in enumerate(pieces):
            ids[old] = j
    place = {old: (i, j) for i, pieces in enumerate(pieces_of_edge) for j, old in enumerate(pieces)}
    for i, pieces in enumerate(pieces_of_edge):
        if out[i].beside:
            out[i].links = [sorted(place[m] for m in links[old] if not beside[m]) for old in pieces]
    edges[:] = out


def _link_twins(edges, beside, links) -> None:
    """Rounding can give two pieces of a kind the same points, also the other way round. Only one of them may count."""
    lines = [(e.kind, min(part, part[::-1])) for e in edges for start, end in zip([0, *e.cuts], e.cuts)
             for part in [tuple(e.points[start:end + 1])]]
    unnamed = [not e.name for e in edges for _ in e.cuts]
    first, twin_of = {}, {}
    # A named piece first, so that no street loses its name to a twin without one.
    for i in sorted(np.nonzero(~beside)[0].tolist(), key=unnamed.__getitem__):
        if first.setdefault(lines[i], i) != i:
            twin_of[i] = first[lines[i]]
    for i, linked in enumerate(links):
        links[i] = {twin_of.get(m, m) for m in linked}
    for i, main in twin_of.items():
        beside[i], links[i] = True, {main}


def _link_carriageways(edges, p, beside, links) -> None:
    """Of two carriageways with opposite directions, one is counted; which one depends only on the direction."""
    divided = np.array([e.kind == classify.STREET and e.oneway and not e.roundabout and not e.highway.endswith("_link")
                        for e in edges])[p.edge]
    own = np.nonzero(divided)[0]
    gap = np.array([CARRIAGEWAY_GAP.get(e.highway, CARRIAGEWAY_GAP_OTHER) for e in edges])[p.edge]
    a, b, d = _pairs(p.middle[own], p.lines[own], max(CARRIAGEWAY_GAP.values()))
    a, b = own[a], own[b]
    opposite = (p.direction[a] * p.direction[b]).sum(1) < -math.cos(math.radians(25))
    same = np.array([_same_road(edges[x], edges[y]) for x, y in zip(p.edge[a], p.edge[b])], bool) if len(a) else np.zeros(0, bool)
    keep = opposite & same & (d <= gap[a])
    a, b, d = a[keep], b[keep], d[keep]
    # Both sides compute the same answer with opposite signs, so exactly one of them is counted.
    lean = p.direction[a] - p.direction[b]
    second = (lean[:, 1] + 0.3 * lean[:, 0]) < 0
    nearest = _nearest(a, b, d)
    is_second = dict(zip(zip(a.tolist(), b.tolist()), second.tolist()))
    for x, y in nearest.items():
        beside[x] = is_second[x, y]
    # A second carriageway needs a counted partner, otherwise it is counted itself.
    partners: dict[int, list] = {}
    for x, y, dist in zip(a.tolist(), b.tolist(), d.tolist()):
        if beside[x] and not beside[y]:
            partners.setdefault(x, []).append((dist, y))
        elif beside[y] and not beside[x]:
            links[y].add(x)  # the middle of the counted piece lies next to y
    for x in nearest:
        if beside[x]:
            if x in partners:
                links[x].add(min(partners[x])[1])
            elif not links[x]:
                beside[x] = False


def _same_road(x: Edge, y: Edge) -> bool:
    if x.highway != y.highway:
        return False
    return bool((x.name and x.name == y.name) or (x.ref and x.ref == y.ref))


def _link_paths(edges, p, street, beside, links) -> None:
    """Sidewalks and paths right beside a street belong to it; paths that only touch it for a moment do not."""
    role = np.array([e.role for e in edges])[p.edge]
    # A path beside a motorway is a way of its own. Where cyclists must use the cycleway, the street still counts for it.
    open_road = np.array([e.modes & (classify.BIKE | classify.WALK) != 0 for e in edges])[p.edge]
    candidate = np.array([e.kind != classify.RAIL and e.highway in BESIDE_KINDS for e in edges])[p.edge]
    paths, streets = np.nonzero(candidate & (role != classify.CONNECTOR))[0], np.nonzero(street)[0]
    beside[np.nonzero(role == classify.CONNECTOR)[0]] = True  # joins sidewalks across a street, never counted

    wide = np.array([e.highway in WIDE for e in edges])[p.edge]

    def parallel(x, y, d):
        """For path pieces x and street pieces y."""
        cosine = np.abs((p.direction[x] * p.direction[y]).sum(1))
        tagged = role[x] == classify.SIDEWALK
        near = d <= np.where(tagged, SIDEWALK_GAP, np.where(wide[y], BESIDE_GAP_WIDE, BESIDE_GAP))
        aligned = cosine >= np.cos(np.radians(np.where(tagged, SIDEWALK_ANGLE, BESIDE_ANGLE)))
        return near & aligned & open_road[y]

    a, b, d = _pairs(p.middle[paths], p.lines[streets], SIDEWALK_GAP)
    a, b = paths[a], streets[b]
    keep = parallel(a, b, d)
    nearest = _nearest(a[keep], b[keep], d[keep])

    # An edge without a sidewalk tag accompanies the street only if most of it does.
    length, along = np.zeros(len(edges)), np.zeros(len(edges))
    np.add.at(length, p.edge, p.length)
    found = np.array(sorted(nearest), dtype=np.int64)
    np.add.at(along, p.edge[found], p.length[found])
    share = along / np.where(length == 0, 1, length)
    for x in paths[(role[paths] == classify.SIDEWALK) | (share[p.edge[paths]] >= BESIDE_SHARE)]:
        x = int(x)
        if x in nearest or role[x] != classify.SIDEWALK:
            beside[x] = True

    pairs = {(x, y) for x, y in nearest.items() if beside[x]}
    b, a, d = _pairs(p.middle[streets], p.lines[paths], SIDEWALK_GAP)
    a, b = paths[a], streets[b]
    keep = parallel(a, b, d) & beside[a]
    pairs.update(zip(a[keep].tolist(), b[keep].tolist()))
    for x, y in pairs:
        links[x].update(links[y] if beside[y] else (y,))


def _link_tracks(edges, p, beside, links) -> None:
    """Of parallel tracks one is counted, the longest first; sidings and crossovers never are."""
    rail = np.nonzero(np.array([e.kind == classify.RAIL for e in edges])[p.edge])[0]
    if not len(rail):
        return
    a, b, d = _pairs(p.middle[rail], p.lines[rail], RAIL_GAP)
    a, b = rail[a], rail[b]
    aligned = np.abs((p.direction[a] * p.direction[b]).sum(1)) >= math.cos(math.radians(RAIL_ANGLE))
    # Beside, not behind: the next piece of the same line is near and aligned as well.
    ahead = np.abs(((p.middle[a] - p.middle[b]) * p.direction[b]).sum(1)) <= p.length[b] / 2 + 1
    family = np.array([classify.RAILWAYS.get(e.highway, "") for e in edges])[p.edge]
    keep = aligned & ahead & (p.edge[a] != p.edge[b]) & (family[a] == family[b])
    # Partner -> metres; `on` from the middle of a piece to the other line, `off` the other way round.
    on: dict[int, dict] = {}
    off: dict[int, dict] = {}
    for x, y, dist in zip(a[keep].tolist(), b[keep].tolist(), d[keep].tolist()):
        on.setdefault(x, {})[y] = dist
        off.setdefault(y, {})[x] = dist

    main = np.array([e.role == classify.MAIN for e in edges])[p.edge]
    total = [sum(meters(u, v) for u, v in zip(e.points, e.points[1:])) for e in edges]
    counted = set()
    for x in sorted(rail[main[rail]].tolist(), key=lambda x: (-total[p.edge[x]], edges[p.edge[x]].points, x)):
        if counted.isdisjoint(on.get(x, ())) and counted.isdisjoint(off.get(x, ())):
            counted.add(x)
    for x in rail.tolist():
        if x in counted:
            continue
        beside[x] = True
        near = {y: dist for partners in (off, on) for y, dist in partners.get(x, {}).items() if y in counted}
        if near:
            # A track between two counted lines stands for the nearer one only.
            limit = min(near.values()) + 5
            links[x].update(y for y, dist in near.items() if dist <= limit)

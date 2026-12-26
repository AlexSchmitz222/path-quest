# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Writes the road file of one district; `docs/data-format.md` describes the format, `RoadFile.kt` reads it."""

import gzip

import classify

MAGIC = b"RQRD"
FORMAT = 1

ONEWAY, BESIDE = 4, 8  # the two lowest bits are the kind
MODES_SHIFT = 4
MAJOR = 128


class Writer:
    def __init__(self):
        self.out = bytearray()

    def number(self, value: int) -> None:
        """Unsigned LEB128."""
        while value > 127:
            self.out.append(value & 127 | 128)
            value >>= 7
        self.out.append(value)

    def signed(self, value: int) -> None:
        self.number(value * 2 if value >= 0 else -value * 2 - 1)

    def text(self, value: str) -> None:
        data = value.encode()
        self.number(len(data))
        self.out += data


def order(edges: list) -> list:
    """Neighbours next to each other (Z-order of the first point): small differences compress well."""
    def key(e):
        lat, lon = e.points[0]
        lat, lon, z = (lat + 9_000_000) >> 7, (lon + 18_000_000) >> 7, 0
        for bit in range(18):
            z |= (lat >> bit & 1) << (2 * bit + 1) | (lon >> bit & 1) << (2 * bit)
        return z, e.points
    return sorted(range(len(edges)), key=lambda i: key(edges[i]))


def write(district: str, edges: list) -> bytes:
    sequence = order(edges)
    first_piece, count = [0] * len(edges), 0
    for i in sequence:
        first_piece[i] = count
        count += len(edges[i].cuts)
    municipalities = sorted({e.municipality for e in edges})
    names = sorted({e.name for e in edges if e.name})
    municipality_index = {m: i for i, m in enumerate(municipalities)}
    name_index = {m: i + 1 for i, m in enumerate(names)}

    w = Writer()
    w.out += MAGIC
    w.number(FORMAT)
    w.text(district)
    for table in (municipalities, names):
        w.number(len(table))
        for value in table:
            w.text(value)
    w.number(len(edges))
    ordered = [edges[i] for i in sequence]
    # One column after the other: equal kinds of numbers side by side compress better than mixed records.
    for e in ordered:
        w.number(e.kind | e.oneway * ONEWAY | e.beside * BESIDE | e.modes << MODES_SHIFT
                 | (e.highway in classify.MAJOR) * MAJOR)
    for e in ordered:
        w.number(municipality_index[e.municipality])
    for e in ordered:
        w.number(name_index[e.name] if e.name and not e.beside else 0)
    for e in ordered:
        w.number(len(e.cuts))
    for e in ordered:
        begin = 0
        for end in e.cuts:
            w.number(end - begin)
            begin = end
    lat = lon = 0
    for e in ordered:
        for p in e.points:
            w.signed(p[0] - lat)
            w.signed(p[1] - lon)
            lat, lon = p
    previous = 0
    for e in ordered:
        if not e.beside:
            continue
        for links in e.links:
            ids = sorted(first_piece[i] + j for i, j in links)
            w.number(len(ids))
            for value in ids:
                w.signed(value - previous)
                previous = value
    return gzip.compress(bytes(w.out), 9, mtime=0)

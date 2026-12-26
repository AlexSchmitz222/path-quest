# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Turns the output of uiautomator (stdin) into short lines ("ui") or finds the point to tap ("tap TEXT")."""
import re
import sys
import xml.etree.ElementTree as ET


def elements(root):
    """(text, x, y, can be tapped) of everything that has a text or description of its own."""
    def walk(node, tappable):
        tappable = node.get("clickable") == "true" or tappable
        label = " | ".join(filter(None, (node.get("text"), node.get("content-desc"))))
        if label:
            x1, y1, x2, y2 = map(int, re.findall(r"-?\d+", node.get("bounds", "[0,0][0,0]")))
            state = "".join(f" ({s})" for s in ("checked", "selected") if node.get(s) == "true")
            yield label.replace("\n", " / ") + state, (x1 + x2) // 2, (y1 + y2) // 2, tappable
        for child in node:
            yield from walk(child, tappable)
    yield from walk(root, False)


def main(args):
    found = list(elements(ET.fromstring(sys.stdin.read())))
    if args[0] == "ui":
        print("\n".join(f"{'*' if tap else ' '} {x},{y} {label}" for label, x, y, tap in found))
        return 0
    wanted = args[1].casefold()
    labels = [(label.casefold(), x, y) for label, x, y, _ in found]
    hits = [e for e in labels if e[0] == wanted] or [e for e in labels if wanted in e[0]]
    if not hits:
        print(f"nothing on the screen says {args[1]!r}", file=sys.stderr)
        return 1
    print(hits[0][1], hits[0][2])
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))

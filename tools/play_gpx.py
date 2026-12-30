# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Plays the points of a GPX file as the position of an emulator: play_gpx.py PORT FILE [SPEED].

Points without a time are sent one a second. The emulator repeats its last position by itself. Every point is sent with the speed
from the one before: automatic recording looks at it.
"""
import math
import re
import socket
import sys
import time
import xml.etree.ElementTree as ET
from datetime import datetime
from pathlib import Path

KNOTS = 3600 / 1852  # in a metre per second


def points(file):
    last = 0.0
    start = None
    for point in ET.parse(file).iter():
        if point.tag.rsplit("}", 1)[-1] != "trkpt":
            continue
        text = next((c.text for c in point if c.tag.rsplit("}", 1)[-1] == "time"), None)
        if text:
            at = datetime.fromisoformat(text.strip().replace("Z", "+00:00")).timestamp()
            start = at if start is None else start
            last = at - start
        else:
            last += 1
        yield last, float(point.get("lat")), float(point.get("lon"))


def meters(lat, lon, lat2, lon2):
    return 111_195 * math.hypot(lat2 - lat, (lon2 - lon) * math.cos(math.radians(lat)))


def main(port, file, speed="1"):
    token = Path.home() / ".emulator_console_auth_token"
    with socket.create_connection(("127.0.0.1", int(port)), timeout=5) as console:
        def send(line):
            console.sendall((line + "\n").encode())
            answer = ""
            while not re.search(r"^(OK|KO.*)\r?$", answer, re.M):
                answer += console.recv(4096).decode(errors="replace")
            if "KO" in answer:
                raise SystemExit(f"emulator: {answer.strip()}")
        console.recv(4096)
        if token.exists():
            send(f"auth {token.read_text().strip()}")
        begin = time.monotonic()
        count = 0
        before = None
        for at, lat, lon in points(file):
            at /= float(speed)
            fast = meters(*before[1:], lat, lon) / (at - before[0]) if before and at > before[0] else 0
            before = at, lat, lon
            time.sleep(max(0.0, begin + at - time.monotonic()))
            # Altitude, satellites and knots.
            send(f"geo fix {lon:.6f} {lat:.6f} 500 9 {fast * KNOTS:.1f}")
            count += 1
    print(f"{count} points sent")


if __name__ == "__main__":
    main(*sys.argv[1:])

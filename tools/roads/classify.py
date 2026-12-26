# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Which OpenStreetMap ways count, as what, and who may use them. Pure functions on tag dictionaries."""

from typing import NamedTuple, Optional

# The kinds a user can choose to collect. Tracks include service roads, paths everything for feet and bicycles.
STREET, TRACK, PATH, RAIL = 0, 1, 2, 3
CAR, BIKE, WALK = 1, 2, 4

# How a way takes part in counting before its surroundings are known.
MAIN, SIDEWALK, CONNECTOR = 0, 1, 2  # sidings and crossovers of railways are connectors too

STREETS = {
    "motorway", "trunk", "primary", "secondary", "tertiary", "unclassified", "residential", "living_street", "pedestrian",
    "motorway_link", "trunk_link", "primary_link", "secondary_link", "tertiary_link",
}
# Railways that carry passengers, by what can run beside each other as one line. Undergrounds are left out: without satellites
# in the tunnel nobody could collect them. Only trains use them, so they need no modes.
RAILWAYS = {"rail": "train", "light_rail": "train", "preserved": "train", "narrow_gauge": "narrow", "tram": "tram",
            "funicular": "funicular", "monorail": "monorail"}
CLOSED_USAGE = {"industrial", "military", "science", "test", "freight"}
# Trains stop on sidings and change tracks on crossovers; yards and spurs are not for passengers.
RAIL_CONNECTORS = {"siding", "crossover"}

# Drawn first when the map is zoomed out.
MAJOR = {h for h in STREETS if h.removesuffix("_link") in ("motorway", "trunk", "primary", "secondary", "tertiary")} | {
    "rail", "light_rail"}
TRACKS = {"track", "service"}
PATHS = {"path", "footway", "cycleway", "bridleway", "steps"}
# Service roads that lead only onto a property or are part of a car park.
SKIPPED_SERVICE = {"driveway", "parking_aisle", "drive-through", "emergency_access", "parking", "slipway"}

DENIED = {"no", "private", "agricultural", "forestry", "agricultural;forestry", "delivery", "military", "permit",
          "restricted", "residents", "employees", "emergency", "use_sidepath", "dismount"}

DEFAULT_MODES = {
    "motorway": CAR, "motorway_link": CAR, "trunk": CAR | BIKE | WALK, "trunk_link": CAR | BIKE | WALK,
    "pedestrian": WALK, "track": BIKE | WALK, "path": BIKE | WALK, "footway": WALK, "cycleway": BIKE,
    "bridleway": WALK, "steps": WALK,
}


class Road(NamedTuple):
    kind: int
    modes: int
    oneway: int  # for cars: 0 both ways, 1 along the way, -1 against it
    role: int


def _allowed(tags: dict, keys: tuple, default: bool) -> bool:
    """The most specific access tag that is present decides."""
    for key in keys:
        if key in tags:
            return tags[key] not in DENIED
    return default


def modes(tags: dict) -> int:
    highway = tags["highway"]
    default = DEFAULT_MODES.get(highway, CAR | BIKE | WALK)
    if tags.get("motorroad") == "yes":
        default = CAR
    if highway == "track" and tags.get("tracktype") == "grade1":
        default |= CAR
    result = 0
    # A general tag ("access", "vehicle") can only take away what the kind of way allows; the tag of a mode can also add it.
    for mode, own, general in (
        (CAR, ("motorcar", "motor_vehicle"), ("vehicle", "access")),
        (BIKE, ("bicycle",), ("vehicle", "access")),
        (WALK, ("foot",), ("access",)),
    ):
        usual = bool(default & mode) and _allowed(tags, general, True)
        if _allowed(tags, own, usual):
            result |= mode
    return result


def oneway(tags: dict) -> int:
    value = tags.get("oneway")
    if value in ("yes", "true", "1"):
        return 1
    if value in ("-1", "reverse"):
        return -1
    if value is None and (tags["highway"] == "motorway" or tags.get("junction") in ("roundabout", "circular")):
        return 1
    return 0


def role(tags: dict) -> int:
    details = {tags.get("footway"), tags.get("cycleway"), tags.get("path")}
    if tags["highway"] not in ("footway", "path", "cycleway"):
        return MAIN
    if details & {"crossing", "traffic_island", "link"}:
        return CONNECTOR
    if "sidewalk" in details or tags.get("is_sidepath") == "yes":
        return SIDEWALK
    return MAIN


def classify(tags: dict) -> Optional[Road]:
    """None for everything that is not collected (not a road, on private ground, inside a building, a square)."""
    highway = tags.get("highway")
    kind = STREET if highway in STREETS else TRACK if highway in TRACKS else PATH if highway in PATHS else None
    if kind is None:
        return None
    if tags.get("area") == "yes" or tags.get("indoor") == "yes":
        return None
    if highway == "service" and tags.get("service") in SKIPPED_SERVICE:
        return None
    allowed = modes(tags)
    if not allowed:
        return None
    return Road(kind, allowed, oneway(tags), role(tags))


def classify_rail(tags: dict) -> Optional[Road]:
    """None for everything no passenger can ride on. "access" is ignored: it is about people on foot."""
    if tags.get("railway") not in RAILWAYS or tags.get("area") == "yes":
        return None
    if tags.get("usage") in CLOSED_USAGE or tags.get("railway:traffic_mode") == "freight":
        return None
    service = tags.get("service")
    if service and service not in RAIL_CONNECTORS:
        return None
    return Road(RAIL, 0, 0, CONNECTOR if service else MAIN)

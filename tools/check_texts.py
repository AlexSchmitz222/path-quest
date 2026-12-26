# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Checks that every text of the app exists in English and German with the same placeholders."""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app/src/main/res"
PLACEHOLDER = re.compile(r"%(?:\d+\$)?[-+,0-9.]*[a-zA-Z]|%%")


def read(folder):
    """Name to text; a plural is listed once, with the text of its quantity "other"."""
    found = {}
    for entry in ET.parse(RES / folder / "strings.xml").getroot():
        if entry.get("translatable") == "false":
            continue
        items = [i for i in entry if i.get("quantity") == "other"] if entry.tag == "plurals" else [entry]
        found[entry.get("name")] = "".join(items[0].itertext()) if items else ""
    return found


def main():
    english, german = read("values"), read("values-de")
    problems = [f"{n}: missing in German" for n in english.keys() - german.keys()]
    problems += [f"{n}: missing in English" for n in german.keys() - english.keys()]
    for name in english.keys() & german.keys():
        if not english[name].strip() or not german[name].strip():
            problems.append(f"{name}: empty (a plural needs the quantity \"other\")")
        elif sorted(PLACEHOLDER.findall(english[name])) != sorted(PLACEHOLDER.findall(german[name])):
            problems.append(f"{name}: different placeholders")
    print("\n".join(sorted(problems)) or f"texts: {len(english)} in 2 languages", file=sys.stderr if problems else sys.stdout)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())

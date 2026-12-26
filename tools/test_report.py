# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Prints how many Kotlin tests ran, and for each failed one a single line, from Gradle's reports."""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

HERE = "io.github.alexschmitz222.routequest."
suites = [ET.parse(r).getroot() for r in sorted((Path(__file__).resolve().parent.parent / "core/build/test-results/test").glob("*.xml"))]
failed = 0
for case in (c for s in suites for c in s.iter("testcase")):
    failure = case.find("failure")
    if failure is None:
        continue
    failed += 1
    where = next((line.split("(")[-1].rstrip(")") for line in (failure.text or "").splitlines() if HERE in line and "Test" in line and "at " in line), "")
    message = (failure.get("message") or "").split("AssertionFailedError: ")[-1].replace("\n", " ")
    print(f"FAILED {case.get('classname').split('.')[-1]} > {case.get('name')} ({where}): {message[:300]}", file=sys.stderr)
print(f"core: {sum(int(s.get('tests')) for s in suites)} tests in {len(suites)} classes, {failed} failed")
sys.exit(1 if failed else 0)

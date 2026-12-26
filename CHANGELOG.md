<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), versions follow [SemVer](https://semver.org/).

## [Unreleased]

### Added

- App frame with the pages map, record and progress, in light and dark, English and German.
- Map of Germany that shows only the districts from far away: outlined, hatched or filled.
- Settings in groups, each on a page of its own: theme, dynamic colours, language, gamification, day streak, confetti, sounds and
  vibration; the app icon can show the rank.
- Road data for German districts, built from OpenStreetMap, and the matching of recorded points to roads.
- Matching of journeys across several districts. Where road data is missing, only the points near that district wait for it.
- Railways as a fourth kind to collect, with trains as a means of travel of their own: trains, trams and narrow gauge railways, but no
  undergrounds. Parallel tracks count once, and tunnels are filled along the line.
- Track calculations: filtering of recorded points, length, duration, simplification and trimming of the ends before sharing.
- Reading GPX files of other devices and apps, and writing tracks as GPX 1.1.
- Calculation of the progress per area, running totals, stickers and ranks.
- Storage of the collected data on the device, packed to about a quarter of the size, with the deadlines for unfinished
  recordings, export and import. A damaged track or waiting file is left out and named instead of blocking the rest, and the
  files of the districts carry no date.
- An invented map that grows with every rank by a landmark with a voice of its own.
- A hidden surprise.
- While the app icon shows the rank, the dots of the ranks carry the colours of the icon.
- Loading, checking and tidying of the road data, and one place for all changes to the collection, so that numbers, stickers
  and rank always follow.
- Page "Regions": load, keep, update and delete the road data of each district, with a search, progress and cancel, and
  optionally load what a journey still needs by itself.

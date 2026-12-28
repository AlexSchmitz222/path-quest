<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), versions follow [SemVer](https://semver.org/).

## [Unreleased]

### Added

- Introduction at the first start: one decision per page, with a summary at the end. Nothing goes online before it is
  answered, and "Skip" leaves it off. After an update it shows only what is new; the settings can show it again.
- Crash reports: after a crash, the next start shows a report that can be opened as a GitHub issue, shared or copied, and the
  settings keep the last five. Nothing is sent by itself; what leaves the device has no error messages and only the day.
- App frame with the pages map, record and progress, in light and dark, English and German.
- Map of Germany that shows only the districts from far away: outlined, hatched or filled.
- Tapping the tab "Map" while the map is open shows all of Germany again.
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
  optionally load what a journey still needs by itself. A search for newer road data says what it found.
- Map close up: collected roads and the missing ones, a tap on a district or a road, removing what was collected by mistake
  (with undo), gaps of nearly finished streets, your own position, and loading missing road data right from the map.
- Import of GPX files: their roads are collected without counting towards the totals, with the choice of how they were
  travelled, progress and cancel, and a button for road data that is still missing.
- Page "Tracks": stored tracks with their map and numbers; rename, delete (with undo) and share as GPX, by default with 200 m
  around start and end left out. While many tracks are read for the first time, a bar shows how far it is.
- A message instead of a crash when something cannot be saved or opened. It names the real reason, such as a full storage or
  refused access, and what helps.
- A setting that cannot be saved, such as "Save tracks" switched off while the storage is full, says so and is tried again when
  the app comes back.
- Recording: collects roads also with the screen off, asks for positions less often or not at all while standing still, ends
  by itself after 2 hours without movement, survives a crash and leaves a recording to keep or discard. A notification with a
  stop button shows that it runs, without places or distances.
- Page "Record": choose how you travel, start, watch length, duration and speed, stop; continue or finish an interrupted
  recording. Afterwards a summary shows what is new, to keep, view on the map or discard. A recording interrupted more than a
  day ago is finished by itself.
- Quick start: a tile in the quick settings and a shortcut at the app icon. Other apps cannot start a recording.
- Recording goes on without batches of positions on devices that never deliver one or stop after the first, and fetches the
  last batch before it stops.
- Inside buildings a recording rests, pauses and ends in time, also with poor or no reception.
- Standing still where road data is missing counts as too short instead of leaving an empty recording.
- After a long or round trip "View on the map" goes to a collected road instead of the empty middle.
- The labels of the bar at the bottom stay in one line with a large font.
- Switching off the saving of tracks holds at once, also for a running or interrupted recording.
- Automatic recording, off until switched on: the motion sensor notices that you set off, the app looks whether you really
  travel and records, also with the app closed and after a restart of the phone. A notification tells every start, with
  “Stop” and “Discard”. It ends after 20 minutes without movement and tells whether you walked, cycled, drove or took a
  train. It needs “Allow all the time” and notifications; without one of them nothing starts.
- The quiet notification of automatic recording says when nothing would start: after a recording was stopped, until 20
  minutes without movement, and while an interrupted recording waits.
- Fast bicycles up to 45 km/h are no longer taken for cars where they use cycleways and paths.
- Page "Progress": collected kilometres, rank with the way to the next one, recordings, distance, active days, streak and the
  next goal. Areas with the share per state, district and municipality, the sticker book and the rank with its growing map.
- A dialog that names new stickers, a new rank and completed districts; after a recording the stickers are listed by name.
- Share your progress as a picture: kilometres, rank, countries and stickers, without a map or any place.
- A widget for the home screen with your rank, the collected kilometres and what is missing for the next rank; where there
  is room also a bar for it and your next goal.
- The widget follows the dark theme of the device.
- Settings to choose what you collect (four kinds of roads, hardcore mode), how recordings are made (means of travel,
  accuracy, automatic recording, saving tracks) and what goes online (road data, online map, update check).
- Page "Import & export": your collection as a backup file, merged again without counting anything twice, and GPX import.
- Wide windows, such as a phone held sideways, a tablet or a split screen: the tabs stand at the side, pages stay narrow enough
  to read, and on the map the cards stand beside the buttons.
- The buttons for your position and the gaps show by their shape that they are on, and tell it to TalkBack.
- TalkBack reads every row as one element with its name and state, says a percentage once, and announces the card on the map.
- The list of the tracks opens at once also with hundreds of them, except for the first time after the start of the app.
- Pages "Licences" and "What's new", a link to report a problem, and resetting the settings or the whole app.
- A notice on the map when a newer version exists, only if you turned the update check on.
- A damaged file of the collection is named and can be set aside instead of staying in the way.
- A backup that cannot be saved never removes an older one in its place, and a full memory card or stick is reported instead of
  leaving a cut-off file. Large backups are read district by district, one that is too large or broken gives a message, and the
  page says when journeys that wait for road data are missing in a backup.
- The app icon follows the rank once you leave the app, because Android closes an app whose icon changes.
- Deleting what was collected of a kind of road also holds for a running or interrupted recording.
- With automatic recording the app can run for days: it still checks for updates once a day, if you turned that on, and shows
  what is new after an update.

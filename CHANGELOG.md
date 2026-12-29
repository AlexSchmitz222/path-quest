<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), versions follow [SemVer](https://semver.org/).

## [Unreleased]

## [0.1.3] - 2026-12-29

### Added

- The page "Record" says how often automatic recording looked for your position today and for how long; the settings under "Recording" also
  tell about yesterday and open Android's own settings of the app, which show the use of the battery in percent.

### Changed

- Automatic recording needs less battery at home: after a search in vain, a short movement such as the way to the kitchen starts no new
  one, only a movement that goes on. How long is part of the setting "Accuracy": "Saving", the default, waits for a minute, "Balanced" for
  half a minute, "Precise" not at all, as before. In simulated days indoors the receiver ran for 33, 47 and 88 minutes in 8 hours; the
  recording begins later by the time waited. If the motion sensor of a device does not report repeatedly while you move, nothing changes.

## [0.1.2] - 2026-12-29

### Changed

- "Check for updates" is on by default. The introduction shows the switch before GitHub is asked for the first time, also once after this
  update; whoever skips it before leaves the check off, and a choice you made yourself stays.

### Fixed

- The notice about a new version also appears when the app was never closed, as with automatic recording. "Check for updates" now asks GitHub
  when you open the app, at most once an hour, instead of once a day. A failed attempt no longer counts, and turning the setting on asks at
  once.
- "Dismiss" hides that notice only on the map; the page "Maps and updates" still names the new version.

## [0.1.1] - 2026-12-29

### Added

- The page "Record" says what automatic recording is doing: waiting, checking whether you travel, or taking a break and until when. It also
  says when the motion sensor last noticed movement, how the last search ended, and when the sensor cannot be switched on.
- By car and train a recording asks for positions more often the faster you are, and more often still on a charger. Bends are no longer cut
  off, so fewer roads are missing and the distance is closer to the truth.

### Changed

- After "Stop" the next automatic recording starts 20 minutes later at the earliest, even if you moved in between. Until now every movement
  made the break longer, so for people who carry their phone it could last all day.

### Fixed

- Automatic recording also starts on short walks, such as round the block: 100 m from where you set off are enough with good reception
  instead of 200 m. The search goes on while you keep moving, and after a search in vain the app looks again after 5 minutes at the latest
  instead of 15, on a charger at once.

## [0.1.0] - 2026-12-29

### Added

- **Map** of Germany that fills up as you travel. From far away it shows the districts: outlined (nothing collected), hatched
  (started) or filled (complete). Closer it shows the roads themselves, collected and missing.
- On the map you tap a district or a road for details, mark a road that a recording missed as
  collected or remove what was collected by mistake (both with undo), show the gaps in nearly finished
  streets and your own position, and load missing road data. Tapping the tab "Map" shows all of Germany again.
- Find a district or municipality by its name and go there on the map. The search works offline, and what you type stays on your device.
- Few buttons on the map: find a place, your position and the map options with the gaps, the regions and an explanation of what the map
  shows. Buttons to zoom with one hand can be turned on there; with TalkBack they are always shown.
- **Four kinds of roads** to collect: streets, field and forest tracks, footpaths with cycleways and hiking trails, and railways. Each can be
  left out. Railways are trains, trams and narrow gauge railways, but no undergrounds; parallel tracks count once.
- **Recording** by car, bicycle, train or on foot, also with the screen off. It asks for positions less often or not at all while you stand
  still, ends by itself after 2 hours without movement and shows a notification with "Stop", without places or distances.
- On foot with poor reception a wandering position hardly collects side streets that you did not enter; in return, a short dead end
  that you did walk can be missing then.
- After a recording a summary shows what is new: keep it, view it on the map or discard it. A recording that a crash interrupted can be
  continued or finished; after a day it is finished by itself.
- Quick start with a tile in the quick settings and a shortcut at the app icon. Other apps cannot start a recording.
- **Automatic recording**, off until you turn it on: the motion sensor notices that you set off, the app checks whether you really travel
  and records, also with the app closed and after a restart of the phone. It finds out whether you walk, cycle, drive or take a train.
- A notification tells of every automatic start, with "Stop" and "Discard"; on a locked phone (Android 12 and later)
  "Discard" asks you to unlock it first. The recording ends after 20 minutes without movement. After
  "Stop" the next one starts only once you have not moved for 20 minutes. It needs "Allow all the time" and notifications.
- **Progress:** collected kilometres, recordings, distance, active days, day streak and the next goal, and the share of every state,
  district and municipality. An area is complete at 95 %, in hardcore mode only at 100 %.
- **Seven ranks** with an imaginary map that grows by a landmark with a voice of its own, and a book of stickers. A dialog names new
  ones and completed districts. The app icon can show the rank; it changes once you leave the app.
- A hidden surprise.
- **Road data** built from OpenStreetMap, per district and about 1 MB each. The page "Regions" loads, updates and deletes it and shows from
  which day it is; if you like,
  the app loads what a journey needs by itself. Journeys through districts without road data wait for it for 30 days.
- **GPX import** of tracks from other apps and devices: their roads are collected without counting towards the totals. You decide
  whether the tracks themselves are saved too. You can also open a GPX file from another app or share it with Path Quest.
- **Saved tracks**, off until you turn them on: a list with map and numbers, to rename, delete (with undo) and share as GPX, by default
  without 200 m around start and end. Turning it off holds at once, also for a running recording.
- **Backup:** your collection as a file, merged again without counting anything twice. The page says when tracks or waiting journeys are
  missing in it, and an import asks whether to save the tracks that are in it.
- Share your progress as a picture: kilometres, rank, countries and stickers, without a map or any place.
- A widget for the home screen with your rank, the collected kilometres and what is missing for the next rank; where there is room
  also with your next goal.
- **Introduction** at the first start with one decision per page and a summary. Nothing goes online before it is answered, and "Skip"
  leaves everything off. After an update it shows only what is new.
- Settings, one tap away on every tab, for what you collect, how recordings are made and how accurate they are, what goes online, the look (light, dark, colours of the
  wallpaper, language) and the game: ranks and stickers, streak, confetti, sounds and vibration can each be turned off.
- Going online only if you want: road data, an online map below the roads and a check for a new version. There is no account and no analytics.
- Your collection stays with you: nothing of it goes to a cloud. When you set up a new device, Android can transfer it directly from the old
  one; a backup file works too. Either way, the app then loads all missing road data for your collection with one tap. If the road data moves
  to another server, the app asks before it loads anything from there.
- A privacy policy in English and German (`PRIVACY.md`): what the app stores and for how long, when it goes online and who learns what then.
- **Crash reports** stay on the device. After a crash you can open the report as a GitHub issue, share or copy it; it then has no error
  messages and names only the day.
- When something cannot be saved or opened, such as with a full storage, a message names the reason and what helps. A damaged file of the
  collection can be set aside instead of staying in the way, and a backup that fails never removes an older one.
- Wide windows, such as a phone held sideways, a tablet or a split screen: the tabs stand at the side and pages stay narrow enough to read.
  Turning the device closes no explanation and no question. With the back gesture (Android 14 and later) a page follows your finger.
- Every control has a name for TalkBack, states are never shown by colour alone, and everything stays usable with a large font.
- English and German.

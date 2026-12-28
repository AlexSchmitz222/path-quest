<img src="docs/logo.svg" alt="" width="96" align="right">

# Path Quest

<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->

*German name: Streckensammler.* An Android app that collects the roads and paths you have travelled, by car, by train, by bicycle
or on foot, and colours them on a map. Everything stays on the phone.

**Status: in development, not released.** Loading road data, the map, recording and GPX work in the emulator; the progress
page and the settings for recording are being built, and nothing has been tried on a phone yet.

## Features

- Map of Germany: from far away the districts, outlined (nothing collected), hatched (started) or filled (complete); closer
  the roads themselves.
- Records your way with the screen off, saving battery while you stand still; afterwards you keep or discard what is new.
  Quick start from the quick settings and the app icon.
- Records automatically if you want: the motion sensor notices that you set off, and a notification tells you that a
  recording started. Off until you switch it on.
- Imports GPX files and shares stored tracks as GPX.
- Works offline with the road network alone; an online map below it is optional.
- Light, dark or in the colours of the system, in English and German. Confetti, sounds and vibration can each be turned off.

Planned: progress by municipality, district and state, stickers and ranks.

## Data and privacy

- No account, no analytics, no cloud backup. The location in the background only if you turn on automatic recording.
- The app will store which roads were collected, without time, order or means of travel. Tracks are only kept if switched on.
- It goes online only for road data (GitHub sees roughly which area), the optional online map (its server sees the visible
  part) and the optional check for a new version.
- Crash reports stay on the phone. You decide whether to report, share or copy one; it then has no error messages and names only
  the day, not the time.

## Known limitations

- Germany only. The outlines of the districts are simplified.
- Matching was measured with simulated journeys: by car and bicycle about 99 % of the roads are found and at most 0.5 % wrong,
  on foot in cities 96 to 98 % and 2 to 5 %, by train 99 % and at most 0.4 %. It has not been compared with a real journey yet.
- Undergrounds are not collected: there is no reception in the tunnels. How well it works inside a train has not been tested.
- Battery use and the speed of the map have not been measured on a phone.
- Automatic recording needs a motion sensor and “Allow all the time”. The first few hundred metres can be missing, and
  some makers of phones end background services: then it only waits again after the app was opened. Not tried on a phone.

## Development

`tools/build.sh test` runs all tests, `tools/build.sh debug` builds the app, `tools/emu.sh` drives it in an emulator. Needs JDK 21 and
the Android SDK. Signatures: `docs/api.md`. Road data: `docs/data-format.md`. The plan is in German: `docs/plan.md`.

Built with the help of Claude (Anthropic).

## License

Copyright (c) 2026 Alex Schmitz

- Code: [PolyForm Noncommercial 1.0.0](LICENSE)
- Texts, documentation and logo tile: [CC BY-SA 4.0](LICENSE-DATA)
- Icons, also in the logo: Material Design Icons by [Pictogrammers](https://pictogrammers.com/library/mdi/), Apache-2.0
- District outlines: © BKG (VG250), dl-de/by-2-0; simplified
- Road data, published apart from the app: © OpenStreetMap contributors, ODbL
- Online map: VersaTiles, © OpenStreetMap contributors

PolyForm Noncommercial is not an open source licence as defined by the OSI: commercial use is not allowed. CC BY-SA is a licence for
texts and pictures, not for software, and not OSI-approved either.

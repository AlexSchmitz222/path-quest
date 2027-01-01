<img src="docs/logo.svg" alt="" width="96" align="right">

# Path Quest

<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->

*German name: Wegeatlas.* An Android app that collects the roads and paths you travel, by car, by train, by bicycle or on foot,
and colours them on a map of Germany. It shows which streets are still missing and how much of each municipality, district and state
you already know. Everything stays on the phone.

Needs Android 10 or later and a 64-bit ARM processor. English and German. So far it has only run in the emulator, with simulated
journeys; what that leaves open is listed under [Known limitations](#known-limitations).

<p>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/dark/01-map.png"><img src="docs/screenshots/01-map.png" alt="The map from far away: districts of Bavaria outlined, hatched where something is collected, and one filled" width="200"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/dark/02-map-close.png"><img src="docs/screenshots/02-map-close.png" alt="The map close up: collected roads of a city in bold, the missing ones as thin lines" width="200"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/dark/03-recording.png"><img src="docs/screenshots/03-recording.png" alt="A running recording with distance, duration and speed" width="200"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/dark/04-progress.png"><img src="docs/screenshots/04-progress.png" alt="Progress: collected kilometres, rank, totals, the next goal, areas and the sticker book" width="200"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/dark/05-rank.png"><img src="docs/screenshots/05-rank.png" alt="The rank with its imaginary map, which grows by a landmark with every rank" width="200"></picture>
</p>

The pictures show simulated journeys. Map data: © OpenStreetMap contributors (ODbL), © BKG (VG250), simplified.

## Installation

1. On the phone, download `path-quest-<version>.apk` from the [latest release](https://github.com/AlexSchmitz222/path-quest/releases/latest).
2. Open the file. The first time, Android asks whether your browser or file manager may install apps: allow it.
3. The introduction asks what the app may do. "Skip" leaves everything off.

For a new version install its APK over the old one; your collection stays. The app looks for new versions when you open it, but only
once the introduction has shown you the switch for it; you can turn that off.

To check that an APK is the original, compare its certificate (`apksigner verify --print-certs`, Android SDK) with this SHA-256:
`e000866cdc98f690dcbc72c9127da16603e4543bdae3648cb354c92fd4e5fa70`

## Features

- **Map:** from far away the districts, outlined (nothing collected), hatched (started) or filled (complete); closer the roads
  themselves, collected and missing. Tap a road or a district for details, mark a road that a recording missed as collected or remove
  what was collected by mistake, and show the gaps in
  nearly finished streets. Find any district or municipality by its name, also offline.
- **Recording:** runs with the screen off, asks for positions less often while you stand still and ends by itself after 2 hours without
  movement. What it brings is collected right away; you can discard it until the next recording, for 24 hours at most. A tile in the quick
  settings and a shortcut at the app icon start it.
- **Automatic recording** (off until you turn it on): the app notices that you set off (by the motion sensor, when the Wi-Fi is gone, or when
  Bluetooth headphones, a car or a charger connect), a notification tells you that a recording started, and the app finds out whether you
  walk, cycle, drive or take a train. Its own page shows whether it is ready, what it did today and what to do if something is missing. The
  quiet notification that it is on can be hidden.
- **What counts:** streets, field and forest tracks, footpaths and cycleways, and railways. Each of the four can be left out.
- **Progress:** the share per state, district and municipality, seven ranks with an imaginary map that grows (tap a landmark to see and hear it), stickers and a day
  streak. If you only want the map, turn the game off.
- **Road data** per district, about 1 MB each. Once it is loaded, map and recording work offline; an online map below the roads is
  optional.
- **A short start:** an introduction with one decision per page, then an animated guide, *How to use the app*, which is also in the settings under "Help".
- **Import and export:** GPX files of other apps and devices, also opened or shared straight from them, a backup file of your collection, and your progress as a picture. Tracks are
  only saved if you want, those of an import too; they can be shared as GPX, by default without 200 m around start and end.
- A widget with your rank, light and dark theme, the colours of your wallpaper (Android 12 and later), and confetti, sounds and
  vibration that can each be turned off.

## Data and privacy

- No account, no analytics, no Google Play services.
- None of your data goes to a cloud. When you set up a new device, Android can transfer your collection, saved tracks and settings directly
  from the old one, and the app offers to load the road data again. If the old device is lost, only a backup file helps.
- The app stores which roads were collected, without time, order or means of travel, and totals such as the number of recordings and
  the days you were active. Tracks with their times are only kept if you turn that on.
- The location is used while you record or look at your position on the map; in the background only for automatic recording.
- It goes online only for road data (GitHub sees your IP address and which districts you load; should the data move to another server,
  the app asks first), the online map (its server sees the area you look at) and the check for a new version (GitHub sees your IP address).
  The first two only after you chose them; the check is on by default, but only once the introduction has shown you its switch.
- Crash reports stay on the phone. You decide whether to report, share or copy one; it then has no error messages and names only
  the day, not the time.

All details, what is stored for how long and who learns what: [privacy policy](PRIVACY.md), also [in German](PRIVACY.de.md).

## Known limitations

- **Not tried on a phone:** battery use while recording and waiting, the speed of the map on a phone, and a real journey have not been
  measured.
- Germany only. The outlines of the districts are simplified.
- Matching was measured with simulated journeys and normal reception: by car and bicycle about 99 % of the roads are found and at
  most 0.5 % wrong, on foot in cities 96 to 98 % and 2 to 5 %, by train 99 % and at most 0.4 %. Poor reception makes it worse, on foot in
  cities about 5 % wrong, and short dead ends are often missed then; what is missing can be marked as collected on the map. Automatic recording comes close to this, except for fast bicycles in cities (97 % and 2.4 %).
- Undergrounds are not collected: there is no reception in the tunnels. How good the reception is inside a train is not known.
- Automatic recording needs a motion sensor, notifications and “Allow all the time”. A missing beginning is added along the roads, up to 500
  m by car, 250 m by bicycle and 150 m on foot; what is longer stays missing. After you stop one, the next starts 20 minutes later at the
  earliest. The page "Automatic recording" shows how long it looked for your position today, which is what it costs in the background.
  Some makers of phones end background services; then it waits again only after the app was opened. A notification says so, unless the phone
  stopped the app altogether.
- If the phone switches off or the app crashes, a recording loses up to its last 5 minutes. One that you started yourself goes on only
  after you resume it in the app.

## Development

`tools/build.sh test` runs all tests, `tools/build.sh debug` builds the app, `tools/emu.sh` drives it in an emulator. Needs JDK 21 and
the Android SDK. Signatures: `docs/api.md`. Road data: `docs/data-format.md`. The plan is in German: `docs/plan.md`.

Built with the help of Claude (Anthropic).

## License

Copyright (c) 2026 Alex Schmitz

- Code: [PolyForm Noncommercial 1.0.0](LICENSE)
- Texts, documentation, screenshots and logo tile: [CC BY-SA 4.0](LICENSE-DATA)
- Icons, also in the logo: Material Design Icons by [Pictogrammers](https://pictogrammers.com/library/mdi/), Apache-2.0
- District outlines: © BKG (VG250), dl-de/by-2-0; simplified
- Road data, published apart from the app: © OpenStreetMap contributors, ODbL
- Online map: VersaTiles, © OpenStreetMap contributors

PolyForm Noncommercial is not an open source licence as defined by the OSI: commercial use is not allowed. CC BY-SA is a licence for
texts and pictures, not for software, and not OSI-approved either.

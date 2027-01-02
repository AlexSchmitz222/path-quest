<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Path Quest – notes for Claude Code

Android app (Kotlin, Compose) that collects the roads and paths a user travelled. German name: Wegeatlas.
Speak German with the owner. Code, comments, tests, README and CHANGELOG are English; `docs/plan.md` and `docs/steps/` German.

## How to work

- `docs/STATUS.md` names the next package. Read only its file in `docs/steps/` and what that file lists. Do not read
  `docs/plan.md`. Signatures of what exists: `docs/api.md`.
- The package file decides everything. If it is wrong or leaves something open, say so instead of guessing.
- One package per session. At its end: tests green, `docs/STATUS.md`, `CHANGELOG.md` (Unreleased) and, for what a user
  notices, `CHANGELOG.de.md` updated, new public signatures added to `docs/api.md`.
- Never commit, tag, push, create a repository or publish without being asked. Commits end with the attribution line.
- **Version numbers** follow SemVer the way Plate Quest and Detective Clues count, below 1.0 too. The biggest change since the last
  release decides:
  - MINOR (0.1.10 → 0.2.0, PATCH back to 0): something new that a user notices, such as a page, a function, a setting or a guide.
  - PATCH (0.2.0 → 0.2.1): only fixes, improvements and small additions to what is there already.
  - MAJOR (1.4.2 → 2.0.0): breaking changes, such as data or exports of older versions that can no longer be read, a function taken
    away, or phones that can no longer install the app. Below 1.0 they raise MINOR. Going to 1.0.0 is the owner's decision.
  - `versionCode` goes up by 1 each time. A published version is never renumbered or replaced: 0.1.1 to 0.1.10 stay, although some of
    them brought new functions. The next release with something new is 0.2.0.
- Never require a connected phone; check in the emulator. Say plainly what was not checked.

## Commands

- `tools/build.sh test` all tests, short output; `lint`; `debug`; `release` only when asked.
- `tools/emu.sh` drives an emulator of its own, in a window the owner can watch (never hidden): `start`, `install`, `fresh`,
  `shot NAME`, `ui`, `tap TEXT`, `log`, `stop`. Prefer
  `ui` to `shot`, it costs less. Never stop or use other running emulators.
- `tools/emu.sh roads` serves the road data of Germany to the debug app (09162 Munich, 09182 Miesbach).

## Rules that are easy to break

- **Privacy first.** Collected pieces carry no time, order or movement. No positions, places or file contents in logs or
  errors. Tracks of recordings are stored only while the switch is on (default off); every import asks. Network only for road
  data, the online map and the update check, each only after the user chose it. No Play services, no analytics.
  Location in the background only for automatic recording, which has a switch and never starts without a notification.
- **Battery second.** No work in the background except a running recording and, while automatic recording is on, waiting with the
  receiver off: for the motion sensor, the end of a Wi-Fi connection, Bluetooth audio or a charger, plus one alarm about every
  30 minutes that checks whether all of this still works. Default accuracy is `SAVING`.
- `core/` is plain Kotlin without Android imports and holds every rule and calculation, with tests. `app/` only shows and connects.
- Stored keys and formats never change (`AppSettings`, `core` ids, files); old data stays readable, with a test.
- Always load all kinds of roads; the user's choice only decides what is collected, counted and shown.
- Below zoom 10 (`MapDetail.ROADS_FROM`) the map shows no roads at all, only districts: empty, hatched, filled.
- No new dependencies. Plate Quest (`../plate-quest`) is read only; needed only for its texts (below).

## User interface

- Every text in `values/strings.xml` and `values-de/strings.xml` in the same change; numbers and plurals through resources.
- Terms: Strecke/track, Aufnahme/recording, Weg/road, Wegart/kind of road, Region/region, Kreis/district, Gemeinde/
  municipality, Plakette/sticker, Rang/rank, gesammelt/collected, Schienen/railways, Bahn/train (means of travel),
  Einführung/introduction (setting up at the first start), Anleitung „So benutzt du die App“/guide "How to use the app",
  Automatik/automatic recording, Suche/search, Zeichen/sign (of leaving), Ausgangsort/resting place (only in code and docs).
- Wording, spelling and grouping follow Plate Quest: for anything it has too, take its text from `../plate-quest/app/src/main/res/
  values*/strings.xml` and swap only the subject (plate/find → road/track). Read there with `grep`, never the whole file.
- Building blocks: `SubPage`, `PillButton` (`Primary` once per page), `ToolButton` in headers, `FilledRow` for anything
  tappable in a list, `SettingToggle`, `ChoiceGroup` for 2 or 3 options, `InfoButton` for longer explanations, `AppCard`,
  `EmptyState`, `Reveal`. `TextButton` only in dialogs.
- Distances only from `Spacing`, colours from the theme, durations from `Motion`; `tools/check_ui.py` counts violations, the number must not rise.
- Confetti, sound and vibration only through `context.app.celebrations` and `rememberTick`, never from a service.
- Every control has a label for TalkBack and 48 dp. A state is never shown by colour alone. Texts with numbers are never
  cut. Everything stays usable at 200 % font size.
- New settings come with a page of their own after the update (`IntroStep` with `since`), with the real control, a short explanation and
  the behaviour so far preset, and stand in the introduction for new users too. All settings of one version share one page.
- The guide (`HowTo.kt`) shows one thing to do per step, in plain words. If what has to be tapped changes, change the step (`HowToStep`,
  `scenes`), its text and its description for screen readers in the same change. Check it with animations removed too.
- Icons: Material Design Icons (Pictogrammers) as `res/drawable/ic_<name>.xml`, copy the form of an existing one.

## Environment

JDK 21 in `~/.local/share/jdk`, SDK in `~/Android/Sdk` (`tools/build.sh` sets both). AGP 9.5.3, Kotlin 2.5.0, `compileSdk` 37.2,
`minSdk` 29. Python for the roads: `~/.cache/path-quest/venv`. In a ViewModel the `init` block with coroutines stands last.
Licences: code PolyForm-Noncommercial-1.0.0, texts and docs CC-BY-SA-4.0, icons Apache-2.0, road data ODbL in its own repository
(deliberately different from the no-ODbL rule of Plate Quest). Every file starts with its SPDX line.

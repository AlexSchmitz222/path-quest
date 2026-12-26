<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 12: Seite „Fortschritt“, Gebiete, Plakettenheft, Rang

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** 11. **Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`, `Stickers.kt`,
`RouteQuestApp.kt`, `MainScreen.kt`, `RankMapView.kt` (ab `RankView`), `SettingsPage.kt` (Aufrufe von `showRankIcon`), `Theme.kt`
ab `Spacing` und aus Plate Quest (nur lesen, Ordner `../plate-quest/app/src/main/kotlin/io/github/alexschmitz222/platequest/`):
`ProgressScreen.kt` Zeilen 118 bis 205 und `ProgressPages.kt` Zeilen 232 bis 336 samt `symbolSpots` und `grayscale`.

## Ziel
Alle Zahlen an einem Ort: Kilometer, Rang, nächstes Ziel, Anteile je Land, Kreis und Gemeinde, Plakettenheft. Neue Plaketten und
Ränge werden gefeiert.

## Dateien
- **`core/`:** `Stickers.next` mit Test. **`app/`:** neu `ProgressPage.kt`, `AreasPage.kt`, `StickerBook.kt`, `ReachedDialog.kt`;
  ändern `RouteQuestApp.kt`, `MainScreen.kt`, `SettingsPage.kt`, `Theme.kt`, `RecordPage.kt` (Namen der neuen Plaketten statt der
  Zahl).

```kotlin
/** The open sticker that is closest to being reached, and how far it is (0 to 1). Null if nothing was started. */
fun next(totals: Totals, municipalities: List<AreaProgress>, earned: Set<String>, without: Set<StickerFamily> = emptySet()): Pair<Sticker, Double>?
```
Je Familie nur die kleinste nicht erreichte Stufe; Wert 0 zählt nicht; `NIGHT` und `BORDER` nie. Gleichstand: Reihenfolge von
`Stickers.all`.

## Gemeinsam
- `app.overview: Overview?` (Compose-Zustand): lädt sich bei `changes`, `kinds` und `hardcore` neu, über `app.read`. Karte,
  Fortschritt, Plaketten und Widget lesen es dort. `null`, solange nichts gelesen ist: nichts anzeigen statt Nullen.
- `showRankIcon()` ohne Parameter nimmt den Rang aus `overview`; aufrufen, wenn er sich ändert, und wie bisher aus den
  Einstellungen. Der Standardwert 0 entfällt.
- **Ohne Gamification** (`!settings.game`) fehlen Rang, Plaketten, nächstes Ziel, Serie und Dialog. Ohne `settings.streak` fehlt
  die Serie, auch als nächstes Ziel (`without`) und im Plakettenheft.

## Seite „Fortschritt“ (`Page.PROGRESS`)
Kopfzeile: „Strecken“ (aus 9); Teilen kommt in 12b. Unteransichten `AREAS`, `STICKERS`, `RANK` wie in `SettingsPage`. Von oben:
1. Karte in `primaryContainer` (Form `extraLarge`): gesammelte Kilometer groß (`Measures.length`), darunter `progress_collected`;
   bei Gamification der Rang mit Balken und `rank_left` (Vorlage `RankBlock`), ein Tipp öffnet `RANK`.
2. Zahlen (Vorlage `StatsRow`): Aufnahmen, unterwegs (`totals.meters`), Aktivtage; ab 2 Tagen daneben die Serie
   (`totals.currentStreak(heute)`). Große Schrift: untereinander.
3. „Nächstes Ziel“ (Vorlage `NextGoalCard`): Name, Balken, Stand; öffnet das Plakettenheft.
4. `FilledRow`s mit Wert: Gebiete (`areas_started`), Plakettenheft (`progress_format`), Rang (Name).
Noch nichts gesammelt: Karte 1 mit „0 m“ und darunter `progress_empty`; 2 und 3 entfallen.

## Gebiete (`AreasPage`)
- `ListPage` mit drei Ebenen: Länder → Kreise → Gemeinden (`AreaKeys.state`, `AreaKeys.district`, `{ it }`). Titel ist das offene
  Gebiet, Zurück geht eine Ebene hoch. Länder von Deutschland haben zwei Ziffern; andere Kennungen erscheinen später von selbst
  als eigene Zeile.
- Nur Gebiete mit Gesammeltem, nach Namen; Gemeinden ohne Namen (kein Index) mit ihrer Kennung. Unten `areas_rest` mit der Zahl
  der übrigen, bei Gemeinden aufklappbar (`Reveal`).
- Zeile (`AppCard`): Name, Zustand als Wort (`area_started`, `area_complete` mit `ic_check_circle`) über
  `Progress.state(gebiet, settings.kinds, settings.hardcore)`, **Gemeinden mit `setOf(STREET)`** (sind Straßen abgewählt:
  `settings.kinds`). Je gewählter Wegart, die es dort gibt: Name, `percent`, `ProgressBar(share)`. Länder und Gemeinden dazu
  `areas_streets`. Kreise: Knopf „Auf der Karte ansehen“ (`mapTarget`).
- Prozente **nur** über `AreaProgress.percent`. Ohne Index Kilometer je Wegart statt Prozent und einmal `map_no_numbers`.

## Plakettenheft (`StickerBook`)
- Raster, Kachel und Dialog aus der Vorlage übernehmen, ohne Datum (es wird keines gespeichert) und ohne Gruppen: Überschrift ist
  je Familie ihr Name. `FilterChip` „Offene zeigen“, Standard aus. Feste Maße und Farben (Gold) als `StickerSizes` und
  `StickerColours` nach `Theme.kt`, die Zahl in `check_ui` darf nicht steigen.
- Zahl der Zeichen je Kachel wie `milestoneCount`; die höchste Stufe einer Familie ist gold. Zeichen (Emoji): `RECORDINGS` 🧭,
  `DISTANCE` 🛣️, `LONGEST` 📏, `NETWORK` 🗺️, `STREETS` 🏁, `MUNICIPALITY` 🏘️, `VISITED` 📍, `STREAK` 🔥, `DAYS` 📅, `NIGHT` 🌙, `BORDER`
  🛂. Für TalkBack zählt nur der Name.
- Offene zeigen ihren Stand (`sticker_open`): Kilometer mit `Measures.length`, `MUNICIPALITY` in Prozent, sonst `progress_format`.
- `stickerTitle(sticker): String` und `stickerProgress(sticker, value): String` hier, 11 und 12b nutzen sie.

## Rang (`RANK`)
`RankView(rank, share, collected, missing, settings.shownRank, { settings.shownRank = it })`; `share` = Weg vom unteren zum
nächsten Schwellenwert, am Ende 1. `collected` = `rank_collected`, `missing` = `rank_left` oder `rank_top_short`.

Verlässt man die Seite mitten in der Ankunft, spielt sie beim nächsten Mal noch einmal; so ist es gewollt.

## Dialog und Konfetti
`celebrate(gain, kept = false)` bekommt Gedächtnis: Plaketten, Rang und abgeschlossene Kreise sammeln sich in `app.news`, wenn
Gamification an ist. `ReachedDialog` in `MainScreen`, 1,8 s nach der letzten Neuigkeit (das Konfetti hat Vorrang), listet sie mit
`ic_check_circle`; „Super“ leert `news`. Nicht während einer laufenden Aufnahme und nie zusätzlich zur Ankunft auf der Rang-Seite:
Steht dort gerade ein neuer Rang an, wartet der Dialog, bis sie zu Ende ist oder die Seite verlassen wird.

## Texte

| Schlüssel | en | de |
|---|---|---|
| `progress_collected` | of roads collected | Wege gesammelt |
| `progress_empty` | Start a recording or import a track, then your progress grows here. | Starte eine Aufnahme oder importiere eine Strecke, dann wächst hier dein Fortschritt. |
| `progress_format` | %1$d of %2$d | %1$d von %2$d |
| `stat_recordings` (Mehrzahl) | Recording / Recordings | Aufnahme / Aufnahmen |
| `stat_travelled` | Travelled | Unterwegs |
| `stat_days` (Mehrzahl) | Active day / Active days | Aktivtag / Aktivtage |
| `stat_streak` | days in a row | Tage in Folge |
| `rank_current` | Rank %1$s | Rang %1$s |
| `rank_left` | %1$s more to reach %2$s | noch %1$s bis %2$s |
| `rank_top_short` | The top rank! | Ganz oben! |
| `rank_collected` | %1$s collected | %1$s gesammelt |
| `ranks_title` | Rank | Rang |
| `next_goal` | Next goal | Nächstes Ziel |
| `areas_title` | Areas | Gebiete |
| `areas_started` (Mehrzahl) | %d municipality started / %d municipalities started | %d Gemeinde angefangen / %d Gemeinden angefangen |
| `areas_streets` | %1$s of %2$s streets finished | %1$s von %2$s Straßen fertig |
| `areas_rest` (Mehrzahl) | %d more area without anything collected / %d more areas without anything collected | %d weiteres Gebiet ohne Gesammeltes / %d weitere Gebiete ohne Gesammeltes |
| `badges_title` | Sticker book | Plakettenheft |
| `badges_all` | Open the sticker book | Plakettenheft öffnen |
| `stickers_show_open` | Show open ones | Offene zeigen |
| `stickers_none` | No sticker yet. The first one comes with your first recording. | Noch keine Plakette. Die erste gibt es für deine erste Aufnahme. |
| `sticker_earned` | Earned | Erreicht |
| `sticker_open` | Not yet earned. Progress: %1$s | Noch nicht erreicht. Fortschritt: %1$s |
| `sticker_of` | %1$s of %2$s | %1$s von %2$s |
| `reached_title` (Mehrzahl) | New sticker / New stickers | Neue Plakette / Neue Plaketten |
| `reached_title_other` | Well done | Geschafft |
| `reached_ok` | Great | Super |

`reached_title`, wenn nur Plaketten neu sind, sonst `reached_title_other`. Zahlen in `areas_streets` mit Tausendertrennung der
Sprache.

| Familie | Name en / de | Titel der Plakette en | de |
|---|---|---|---|
| `RECORDINGS` | Recordings / Aufnahmen | %d recording / %d recordings | %d Aufnahme / %d Aufnahmen |
| `DISTANCE` | Travelled / Unterwegs | %1$s travelled | %1$s unterwegs |
| `LONGEST` | Longest recording / Längste Aufnahme | %1$s in one recording | %1$s in einer Aufnahme |
| `NETWORK` | Collected roads / Gesammelte Wege | %1$s of roads collected | %1$s Wege gesammelt |
| `STREETS` | Finished streets / Fertige Straßen | %d finished street / streets | %d fertige Straße / fertige Straßen |
| `MUNICIPALITY` | Streets of a municipality / Straßen einer Gemeinde | %1$d%% of the streets of a municipality; Stufe 95: A complete municipality | %1$d %% der Straßen einer Gemeinde; Stufe 95: Eine ganze Gemeinde |
| `VISITED` | Visited municipalities / Besuchte Gemeinden | %d municipality visited / municipalities visited | %d Gemeinde besucht / Gemeinden besucht |
| `STREAK` | Day streak / Tagesserie | %d day in a row / days in a row | %d Tag in Folge / Tage in Folge |
| `DAYS` | Active days / Aktivtage | %d active day / active days | %d Aktivtag / Aktivtage |
| `NIGHT` | Night / Nacht | Out between midnight and 5 a.m. | Zwischen 0 und 5 Uhr unterwegs |
| `BORDER` | Border / Grenze | Across the border in one recording | In einer Aufnahme über die Grenze |

Schlüssel `family_<id>` und `sticker_<id>` (Mehrzahl, wo es zwei Formen gibt), dazu `sticker_municipality_done`.

## Testfälle (`StickersTest`)

| Test | Erwartet |
|---|---|
| `next` ohne alles / nur 9,5 km unterwegs, eine Aufnahme | `null` / `distance-10` mit 0,95 |
| alle Stufen einer Familie erreicht | sie kommt nicht vor |
| nächstes Ziel wäre die Serie, `without = {STREAK}` | das zweitbeste |
| zwei gleich weit | die frühere in `all` |

## Im Emulator ansehen
Mit den Beispielwegen aus 8 und einer Aufnahme: alle Ebenen der Gebiete, Miesbach und München; Hardcore über die Design-Galerie
umschalten; Plakettenheft mit offenen; Rang-Seite mit erster Ankunft; Dialog nach dem Behalten. Gamification aus, Serie aus,
Straßen abgewählt. Leere App. 200 % Schrift, dunkel, Deutsch und Englisch.

## Fertig wenn
`tools/build.sh test` und `lint` grün, Liste angesehen. `docs/api.md`, `docs/STATUS.md`, `CHANGELOG.md`, `CHANGELOG.de.md`. Nicht
committen.

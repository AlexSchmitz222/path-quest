<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 9: Strecken und GPX (`core/` und `app/`)

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** 8. **Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`, `RoadBook.kt`,
`RoadMap.kt`, `Gpx.kt` (nur `read` und `write`), `MatchReport.kt`, `core/build.gradle.kts`, `MainScreen.kt`, `Components.kt`.

## Ziel
GPX-Dateien importieren (sammelt Wege) und gespeicherte Strecken ansehen, umbenennen, teilen und löschen.

## Dateien
- **`core/`:** `RoadBook.importTrack`, in den Tests `JourneyGpx.kt` und die Gradle-Aufgabe `journeyGpx`.
- **`app/`:** neu `TracksPage.kt`, `TrackPage.kt`, `GpxImport.kt`, `SafeStart.kt`, `ShareFile.kt`, `res/xml/file_paths.xml`;
  Manifest (`FileProvider`).
- **Aus Plate Quest kopieren und anpassen** (nur lesen!):
  `../plate-quest/app/src/main/kotlin/io/github/alexschmitz222/platequest/SafeStart.kt` (`openLink`, `launchSafely`; die Zeile mit
  `CrashLog` weglassen), `../plate-quest/app/src/main/res/xml/file_paths.xml`, dazu der `<provider>`-Eintrag aus dessen Manifest.
  `MapAttribution` benutzt ab jetzt `openLink`.

## Teil 1: Import (`core/`)

```kotlin
/** [meters]: length of the track after filtering. [waiting]: districts whose road data is missing. */
data class TrackImport(val gain: Gain, val meters: Double, val waiting: Set<String>, val outside: Boolean)
fun RoadBook.importTrack(segments: List<Segment>, movement: Movement, today: Long): TrackImport   // a method of the class
```
`Tracks.clean`, je Segment `Collector.collect`, Ergebnisse addieren, `add(lines)`,
`wait(0, movement, today, erste Zeit oder 0, waiting)`. Ein Import ändert **keine** Summen, keine Serie und keine Aktivtage:
Zweimal importiert zählte er sonst doppelt. Leer nach dem Filtern: `meters` 0, nichts gespeichert.

**Fahrten zum Testen:** `./gradlew -q :core:journeyGpx -PreportArgs="ORDNER 09182 walk 1500 5 DATEI.gpx"` (Ordner, Kreise mit `+`,
Fortbewegungsart, Meter, Sekunden zwischen den Punkten, Ziel) schreibt eine simulierte Fahrt aus `Simulator` (`NORMAL`, fester
Startwert) mit `Gpx.write` und gibt Länge und Dauer aus. Kommentar über der Aufgabe wie bei `matchReport`.

## Teil 2: Seite „Strecken“ (`Page.TRACKS`, `TracksPage`)
Erreichbar über einen `ToolButton` (`ic_map_marker_path`, `page_tracks`) oben auf den Seiten „Aufnehmen“ und „Fortschritt“ (beide
sind noch leer; der Knopf bleibt in 11 und 12).
- `ListPage`. Oben `AppCard` „GPX importieren“ (`GpxImportCard`, Teil 3), darunter die Strecken, neueste zuerst, ohne Zeit
  zuletzt.
- Zeile (`FilledRow`): Symbol der Fortbewegungsart, Name oder Datum; darunter Datum (falls Name), Länge und Dauer aus `Measures`.
  Dafür auf `IO` je Strecke eine kleine Datenklasse bauen, die Punkte nicht im Speicher halten. Ungültige Zeit: nur Länge.
- Leer: `EmptyState` mit `tracks_empty`, bei ausgeschaltetem Speichern `tracks_off`. Vorhandene Strecken zeigt die Seite auch bei
  ausgeschaltetem Speichern.
- `store.unreadable()` in `tracks/`: `InfoRow` `tracks_unreadable` mit „Löschen“ und Rückfrage. Dateien aus einer neueren App
  (`newer`) nicht zum Löschen anbieten: `tracks_newer`.
- Symbol je Fortbewegungsart: `movementIcon(m)`, Name `movementName(m)` in `Components.kt`. `ic_car` (letzter Stand:
  `git show 794d113:app/src/main/res/drawable/ic_car.xml`) und `ic_train` sind neu:
  `M12,2C8,2 4,2.5 4,6V15.5A3.5,3.5 0 0,0 7.5,19L6,20.5V21H8.23L10.23,19H14L16,21H18V20.5L16.5,19A3.5,3.5 0 0,0 20,15.5V6C20,2.5 16.42,2 12,2M7.5,17A1.5,1.5 0 0,1 6,15.5A1.5,1.5 0 0,1 7.5,14A1.5,1.5 0 0,1 9,15.5A1.5,1.5 0 0,1 7.5,17M11,10H6V6H11V10M13,10V6H18V10H13M16.5,17A1.5,1.5 0 0,1 15,15.5A1.5,1.5 0 0,1 16.5,14A1.5,1.5 0 0,1 18,15.5A1.5,1.5 0 0,1 16.5,17Z`

**Eine Strecke** (`TrackPage`, Unteransicht wie in `RegionsPage`):
- Karte (Höhe 280 dp, in `MapSizes`), auf die Strecke gezoomt (`awaitViewport`, `fitCameraToBounds`). `RoadMapContent` bekommt
  `track`, Ebene ohne `minZoom`, Farbe `tertiary`, 4 dp, rund; keine Kreise. Vor dem Zeichnen `Tracks.simplify(…, 3.0)`. Segmente
  nie verbinden. Beschriftung für TalkBack: `track_map` mit der Länge.
- `InfoRow`s: Datum und Uhrzeit (`Dates.dateTime`), Länge, Dauer, Durchschnitt; was `null` ist, entfällt.
- Kopfzeile: Umbenennen (`ic_pencil_outline`, Dialog mit Textfeld, höchstens 100 Zeichen, leer entfernt den Namen) und zuletzt
  Teilen (`ic_share_variant_outline`).
- „Löschen“ (`Danger`): sofort löschen und zurück zur Liste, dort Snackbar mit „Rückgängig“ (`saveTrack` der noch im Speicher
  gehaltenen Strecke). Gesammelte Wege bleiben.
- **Teilen:** Dialog mit `SettingToggle` „Anfang und Ende kürzen“, **vorausgewählt**, und „Teilen“. Kürzen: `Tracks.trimEnds`;
  bleibt nichts übrig, `track_too_short` statt zu teilen. Datei `cacheDir/share/route-quest-track.gpx` (kein Ort und Datum im
  Namen), `ACTION_SEND`, `application/gpx+xml`, `FileProvider`. `ShareFile.kt` leert `cacheDir/share` vor jedem Teilen und beim
  Start der App.

## Teil 3: `GpxImportCard` (`GpxImport.kt`)
Eigener Baustein, weil 13 ihn auf „Import & Export“ noch einmal zeigt. Zustand in `RouteQuestApp` (`gpxImport`), damit er den
Seitenwechsel übersteht.
1. „Dateien wählen“: `OpenMultipleDocuments`, Typ `*/*` (GPX hat keinen einheitlichen Typ), über `launchSafely`.
2. Auf `IO` lesen, Datei für Datei. Über 50 MB: `gpx_too_large`. `GpxException` je `problem` ein Text. Ein Fehler hält die übrigen
   Dateien nicht auf. Dateinamen nie protokollieren.
3. Dialog: Fortbewegungsart wählen (vier Zeilen wie `MovementChoice`, siehe unten), vorausgewählt die aus der Datei, falls alle
   dieselbe nennen, sonst `settings.movement` (nicht ändern).
4. `book.importTrack` je Spur, Fortschritt „2 von 5“, abbrechbar zwischen den Spuren. Bei `settings.saveTracks` jede Spur als
   `Track` mit neuer `UUID` speichern.
5. Ergebnis in der Karte: `gpx_result` mit neuen und gesamten Kilometern; wartende Kreise mit Knopf „Alle laden“
   (`loader.load(…, keep = !autoRoads)`), dazu `loader.automatic()`; Hinweise aus `GpxNotes` (nur Werte über 0).
   `app.celebrate(gain der Summe)`, einmal am Ende.

`MovementChoice(selected, onSelect)` in `Components.kt`: vier `FilledRow` untereinander mit Symbol, Name, bei der Bahn der kurzen
Zeile, und `RadioButton` (Rolle auf der Zeile, `selectableGroup`).

## Texte

| Schlüssel | en | de |
|---|---|---|
| `movement_car` / `_bike` / `_walk` / `_train` | Car / Bicycle / On foot / Train | Auto / Fahrrad / Zu Fuß / Bahn |
| `movement_train_short` | Trains, suburban trains and trams, no underground | Zug, S-Bahn und Tram, keine U-Bahn |
| `movement_title` | How did you travel? | Womit warst du unterwegs? |
| `tracks_empty` | No tracks yet. New recordings appear here. | Noch keine Strecken. Neue Aufnahmen erscheinen hier. |
| `tracks_off` | Tracks are not saved. You can change that in the settings under Recording. | Strecken werden nicht gespeichert. Das kannst du in den Einstellungen unter „Aufnahme“ ändern. |
| `tracks_unreadable` (Mehrzahl) | %d track is damaged and cannot be shown / %d tracks are damaged and cannot be shown | %d Strecke ist beschädigt und lässt sich nicht anzeigen / %d Strecken sind beschädigt und lassen sich nicht anzeigen |
| `tracks_newer` (Mehrzahl) | %d track is from a newer version of the app / %d tracks are from a newer version of the app | %d Strecke stammt aus einer neueren Version der App / %d Strecken stammen aus einer neueren Version der App |
| `tracks_unreadable_delete` | Delete damaged tracks? | Beschädigte Strecken löschen? |
| `track_map` | Map of the track, %1$s long | Karte der Strecke, %1$s lang |
| `track_length` / `track_duration` / `track_speed` | Length: %1$s / Duration: %1$s / Average: %1$s | Länge: %1$s / Dauer: %1$s / Durchschnitt: %1$s |
| `track_rename` | Rename | Umbenennen |
| `track_name` | Name | Name |
| `save` | Save | Speichern |
| `track_deleted` | Track deleted. | Strecke gelöscht. |
| `track_share` | Share as GPX | Als GPX teilen |
| `share` | Share | Teilen |
| `track_trim` | Shorten start and end | Anfang und Ende kürzen |
| `track_trim_short` | Hides 200 m around both, such as your home | Verbirgt 200 m um beide, etwa dein Zuhause |
| `track_too_short` | Nothing would be left of this track. | Von dieser Strecke bliebe nichts übrig. |
| `gpx_title` | Import GPX | GPX importieren |
| `gpx_text` | Collect the roads of a track from another device or app. The distance does not count towards your totals. | Sammle die Wege einer Strecke aus einem anderen Gerät oder einer anderen App. Die Kilometer zählen nicht zu deinen Summen. |
| `gpx_choose` | Choose files | Dateien wählen |
| `gpx_running` | Importing track %1$d of %2$d | Strecke %1$d von %2$d wird importiert |
| `gpx_result` | %1$s of new roads on %2$s of track. | %1$s neue Wege auf %2$s Strecke. |
| `gpx_waiting` (Mehrzahl) | Road data of %d district is missing. The rest follows once it is loaded. / … %d districts … | Wegedaten von %d Kreis fehlen. Der Rest folgt, sobald sie geladen sind. / … %d Kreisen … |
| `gpx_skipped` (Mehrzahl) | %d unusable point was left out / %d unusable points were left out | %d unbrauchbarer Punkt wurde ausgelassen / %d unbrauchbare Punkte wurden ausgelassen |
| `gpx_routes` | Planned routes in the file were left out: they were not travelled. | Geplante Routen in der Datei wurden ausgelassen: Sie wurden nicht gefahren. |
| `gpx_not_xml` | %1$s is damaged or not a GPX file. | %1$s ist beschädigt oder keine GPX-Datei. |
| `gpx_not_gpx` | %1$s is not a GPX file. | %1$s ist keine GPX-Datei. |
| `gpx_no_track` | There is no track in %1$s. | In %1$s ist keine Strecke. |
| `gpx_too_large` | %1$s is larger than 50 MB. | %1$s ist größer als 50 MB. |
| `no_app_for_link` | No app on this device can open the link. | Keine App auf diesem Gerät kann den Link öffnen. |
| `no_app_for_action` | No app on this device can do this. | Keine App auf diesem Gerät kann das. |

## Testfälle (`RoadBookTest`)

| Test | Erwartet |
|---|---|
| `importTrack` über eine geladene Straße | `gain.meters` = Straße, `totals` unverändert, `recordings` 0 |
| dieselbe noch einmal | `gain.empty`, `meters` gleich |
| Punkte ohne Zeit | gesammelt wie mit Zeit |
| Spur in einen nicht geladenen Kreis | `waiting` mit dem Kreis, wartender Teil mit Aufnahme 0 und heutigem Tag |
| Spur ganz außerhalb / nur ein Punkt | `outside`, nichts gespeichert / `meters` 0 |

## Im Emulator ansehen
1. Mit `journeyGpx` je eine Fahrt zu Fuß in 09182 und mit dem Auto in 09162 erzeugen,
   `tools/emu.sh adb push DATEI /sdcard/Download/`, importieren, Wege auf der Karte ansehen, Kilometer mit der Ausgabe vergleichen
   (Abweichung nennen). Noch einmal importieren: 0 m neu.
2. **Androids XML-Parser** (bisher nur der des JDK geprüft): je eine kleine Datei GPX 1.0, GPX 1.1, 1.1 mit `<!DOCTYPE gpx>` und
   mit externer Entität, eine Textdatei. Nichts darf abstürzen, die externe Entität wird nicht geladen.
3. Auto-Fahrt in einen nicht geladenen Kreis, Schalter „automatisch laden“ aus und an: Meldung, Laden, danach stehen die Wege auf
   der Karte und nichts wartet mehr (offen aus 7b).
4. `saveTracks` in der Design-Galerie per Knopf einschalten (die Einstellung kommt in 13): Liste, Detail, umbenennen, teilen mit
   und ohne Kürzen, löschen, rückgängig. 200 % Schrift, dunkel.

## Fertig wenn
`tools/build.sh test` und `lint` grün, Liste angesehen. `docs/api.md`, `docs/STATUS.md` („GPX lesen“ aus „Noch nicht geprüft“
streichen), `CHANGELOG.md`, `CHANGELOG.de.md`. Nicht committen.

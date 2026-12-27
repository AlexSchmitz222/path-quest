<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 13: Einstellungen, Import & Export, Lizenzen, Neuigkeiten

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** 12b. **Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`,
`SettingsPage.kt`, `AppSettings.kt`, `RouteQuestApp.kt`, `UpdateCheck.kt`, `RegionsPage.kt` (Schalter), `GpxImport.kt`,
`MapPage.kt` (Karten unten), `DataStore.kt`, `DataBundle.kt`, `RoadBook.kt` (nur Signaturen) und `LauncherIcon.kt`.

## Ziel
Alles, was man einstellen, sichern, nachlesen und zurücksetzen kann. Aufteilung, Schreibweisen und Texte wie in Plate Quest; die
Texte unten sind schon angepasst, dort nicht nachschlagen.

## Aufbau (`SettingsGroup`, in dieser Reihenfolge)
| Gruppe | Titel, Symbol | Inhalt von oben |
|---|---|---|
| `LOOK` | vorhanden | unverändert |
| `COLLECTING` | vorhanden | **neu oben:** `SectionTitle` `kinds_title`, vier Wegarten, Hardcore-Modus; dann Gamification und Tagesserie wie bisher |
| `RECORDING` | `settings_recording`, `ic_record_circle_outline` | `SectionTitle` `movement_title` und `MovementChoice`; `SectionTitle` `accuracy_title`, `ChoiceGroup` der drei Stufen und ein Satz zur gewählten; `AutoRecordToggle` (11c); Strecken speichern |
| `ONLINE` | `settings_online`, `ic_map` | Wegedaten automatisch laden (derselbe Baustein wie auf „Regionen“), Online-Karten, nach Updates suchen, „Jetzt nach Updates suchen“ |
| `EFFECTS` | vorhanden | unverändert |
| `ABOUT` | vorhanden | `BACKUP`, `LICENCES`, `CHANGELOG`, (`GALLERY`), GitHub, Version |
| `BACKUP` | `import_export`, `ic_export` | `parent = ABOUT` |
| `LICENCES` | `licences`, `ic_scale_balance` | `parent = ABOUT` |
| `CHANGELOG` | `changelog`, `ic_history` | `parent = ABOUT` |

Unter der Liste: `SectionTitle` „Rückmeldung“ mit „Problem melden“ (`ic_bug_outline`, dazu `report_problem_short`), `SectionTitle`
„Zurücksetzen“ mit „Einstellungen zurücksetzen“ (`ic_cog_refresh_outline`) und „App zurücksetzen“ (`Danger`, `ic_delete_outline`).
„Einführung“ kommt in 13c dazwischen. Beide Symbole gibt es in Plate Quest (`app/src/main/res/drawable`).

## Regeln
- **Wegarten:** `SettingToggle` je Art mit kurzer Zeile; bei Schienen das (i). Die letzte eingeschaltete ist gesperrt
  (`enabled = false`, `kinds_one` als kurze Zeile). Ausschalten, wenn davon etwas gesammelt ist: Dialog mit „Behalten“, „Löschen“,
  „Abbrechen“; Löschen ist `book.removeKind`. Behaltenes zählt und zeigt erst wieder, wenn die Art an ist (`only(kinds)`). Nach
  jeder Änderung `book.settle()`.
- **Hardcore-Modus** direkt darunter, nicht in der Einführung. Umschalten ändert nur, was als abgeschlossen gilt, kein Konfetti.
- **Strecken speichern** ausschalten, wenn es welche gibt: Dialog „Behalten“, „Löschen“ (`deleteAllTracks`), „Abbrechen“.
  Immer über `app.saveTracks(on)`, nie über `settings.saveTracks`: Ausschalten verwirft auch die Strecke einer laufenden oder
  unterbrochenen Aufnahme.
- **Während einer Aufnahme** gelten geänderte Wegarten, Genauigkeit und das **Ein**schalten von „Strecken speichern“ erst für die
  nächste: dann `next_recording` über der Gruppe. Ausschalten gilt sofort. Die Genauigkeit liest `RecordingService.listen` noch bei
  jedem Phasenwechsel neu; dafür beim Start merken. Zurücksetzen der App ist gesperrt.
- **Update-Prüfung:** einmal je App-Start in `opened()`, wenn eingeschaltet, sonst nur der Knopf. `app.availableUpdate: String?`
  bei `Versions.isNewer`. Anzeige auf der Karte als unterste der Karten unten (`UpdateCard`: „Auf GitHub ansehen“, „Ausblenden“
  bis zum nächsten Start). Scheitert die Prüfung beim Start, still; beim Knopf `update_failed`.
- **Problem melden:** `UpdateCheck.NEW_ISSUE = "$REPO/issues/new"`, `?body=` mit
  `Route Quest <Version>, Android <Version>, <Hersteller> <Modell>`, über `openLink`. Sonst nichts mitgeben.
- **Einstellungen zurücksetzen:** `AppSettings.reset()` setzt alles auf Standard außer `introduced`, `shown_rank`, `roads_host`,
  `asked_notifications`, `widget_lines`. Dafür merkt sich jede `stored`-Eigenschaft beim Anlegen selbst (kein zweites Verzeichnis
  der Schlüssel). Danach `app.saveTracks(false)`, `showRankIcon()` und `recreate()`, wenn sich die Sprache ändert.
- **App zurücksetzen:** erst `LauncherIcon.apply(app, null)`, dann `ActivityManager.clearApplicationUserData()`. Android löscht
  damit alles, auch Wegedaten, Zwischenspeicher und Rechte, und schließt die App. Kein eigenes Löschen Datei für Datei.

**Import & Export (`BackupPage.kt`):** drei `AppCard`s.
1. Export: `SettingToggle` „Strecken mitnehmen“ nur, wenn es welche gibt, Standard aus. Gibt es unlesbare Strecken,
   `export_unreadable`. `CreateDocument("application/json")`, Vorschlag `route-quest-backup.json`, `book.export(mitStrecken)`.
2. Import: `OpenDocument`, höchstens 100 MB, `book.import(text)`. `JsonException` → `import_failed`; `StorageException` mit
   `newer` → `import_newer`, sonst `import_failed`; `IOException` beim Schreiben → `import_partial` (der Import kann halb
   übernommen sein, ein zweiter zählt nichts doppelt). Erfolg: `import_done` mit den neuen Kilometern.
3. `GpxImportCard` aus 9.

`RoadBook.export(includeTracks: Boolean): String` (neu, `core/`): `keep()`, dann `DataBundle.export`; der Gewinn geht verloren,
die Plaketten sind gespeichert.

**Beschädigte Datei:** Ist `app.damaged` gesetzt, `StorageDialog` in `MainScreen`. `newer`: `storage_newer`, nur „Schließen“.
Sonst `storage_damaged` mit „Beiseitelegen“ und „Schließen“: `DataStore.setAside(file)` (neu) benennt sie in `<Name>.damaged` um
(vorhandene gleichnamige wird ersetzt), danach `opened()`. Nur für `state.json`, `pending.json`, `recording.json` und Dateien in
`regions/`; nichts wird gelöscht. Den Dateinamen nicht anzeigen (er enthält den Kreis).

**Lizenzen:** `AppCard`s mit Überschrift und Text: App, Wegedaten, Kreisumrisse (Text aus `districts.attribution`), Online-Karte,
Symbole, Bausteine. **Neuigkeiten:** `Changelog.parse` der Datei zur Sprache (`CHANGELOG.de.md` bei Deutsch) aus den Assets; ohne
„Unreleased“; Datum über `DateTimeFormatter.ofLocalizedDate(LONG)`; `ListPage`, je Version eine Karte. Noch keine Version:
`EmptyState` mit `changelog_none`.

## Texte

| Schlüssel | en | de |
|---|---|---|
| `kinds_title` | What you collect | Was du sammelst |
| `kind_street_short` | From motorways to residential streets | Von der Autobahn bis zur Wohnstraße |
| `kind_track_short` | Service roads too | Auch Wirtschafts- und Zufahrtswege |
| `kind_path_short` | Steps and bridleways too | Auch Treppen und Reitwege |
| `kind_rail_short` | Trains, suburban trains and trams | Eisenbahn, S-Bahn und Tram |
| `kind_rail_hint` | Undergrounds are not included: there is no reception in their tunnels, so a district could never be completed. You collect railways with “Train” as means of travel. | U-Bahnen gehören nicht dazu: In ihren Tunneln gibt es keinen Empfang, ein Kreis ließe sich nie abschließen. Schienen sammelst du mit der Fortbewegungsart „Bahn“. |
| `kinds_one` | At least one kind stays on | Mindestens eine Wegart bleibt an |
| `kind_off_title` | Keep what you collected? | Gesammeltes behalten? |
| `kind_off_text` | %1$s: %2$s collected. If you keep it, it is hidden and back when you switch it on again. | %1$s: %2$s gesammelt. Behältst du es, wird es ausgeblendet und ist wieder da, wenn du es einschaltest. |
| `keep` | Keep | Behalten |
| `hardcore` | Hardcore mode | Hardcore-Modus |
| `hardcore_short` | Complete only at 100 % | Abgeschlossen erst bei 100 % |
| `hardcore_hint` | Normally a district or municipality is complete at 95 %. In hardcore mode really nothing may be missing. Closed roads and gaps in reception can make 100 % impossible, and new road data can open a district again. Stickers and ranks stay the same. | Normalerweise gilt ein Kreis oder eine Gemeinde ab 95 % als abgeschlossen. Im Hardcore-Modus darf wirklich nichts fehlen. Gesperrte Wege und Empfangslücken können 100 % unmöglich machen, und neue Wegedaten können einen Kreis wieder öffnen. Plaketten und Ränge bleiben gleich. |
| `settings_recording` | Recording | Aufnahme |
| `next_recording` | Changes apply from the next recording on. | Änderungen gelten ab der nächsten Aufnahme. |
| `accuracy_title` | Accuracy | Genauigkeit |
| `accuracy_saving` / `_balanced` / `_precise` | Saving / Balanced / Precise | Sparsam / Ausgewogen / Genau |
| `accuracy_saving_text` | A position every 5 to 10 seconds. Finds almost as much and is easiest on the battery. | Alle 5 bis 10 Sekunden eine Position. Findet fast genauso viel und schont den Akku am meisten. |
| `accuracy_balanced_text` | A position every 3 to 5 seconds. Needs more battery. | Alle 3 bis 5 Sekunden eine Position. Braucht mehr Akku. |
| `accuracy_precise_text` | A position every 1 to 2 seconds. Saved tracks look smoother, but it needs the most battery. | Alle 1 bis 2 Sekunden eine Position. Gespeicherte Strecken sehen glatter aus, der Akku leert sich am schnellsten. |
| `save_tracks` | Save tracks | Strecken speichern |
| `save_tracks_short` | With times, for the list and GPX export | Mit Uhrzeiten, für Liste und GPX-Export |
| `save_tracks_hint` | Keeps the course of every recording with its times, only on this device. Off, only the collected roads are stored, without time and order. | Bewahrt den Verlauf jeder Aufnahme mit Uhrzeiten auf, nur auf diesem Gerät. Ausgeschaltet werden nur die gesammelten Wege gespeichert, ohne Zeit und Reihenfolge. |
| `save_tracks_off_title` | Delete saved tracks? | Gespeicherte Strecken löschen? |
| `save_tracks_off_text` (Mehrzahl) | You have %d saved track. / You have %d saved tracks. | Du hast %d gespeicherte Strecke. / Du hast %d gespeicherte Strecken. |
| `settings_online` | Maps and updates | Karten und Updates |
| `online_maps` | Online maps | Online-Karten |
| `online_maps_short` | Detailed map under your roads | Genaue Karte unter deinen Wegen |
| `online_maps_hint` | Shows a detailed map (VersaTiles, based on OpenStreetMap) beneath your roads. The map server then sees which area you look at and your IP address. | Zeigt eine genaue Karte (VersaTiles, auf Basis von OpenStreetMap) unter deinen Wegen. Der Kartenserver sieht dann, welche Gegend du ansiehst, und deine IP-Adresse. |
| `update_check` | Check for updates | Nach Updates suchen |
| `update_check_short` | Check GitHub for updates at start | Beim Start bei GitHub nach Updates suchen |
| `update_check_hint` | Asks GitHub at every start whether a newer release exists; GitHub then sees your IP address. Nothing is downloaded or installed. | Fragt bei jedem Start bei GitHub nach einer neueren Version; GitHub sieht dann deine IP-Adresse. Es wird nichts heruntergeladen oder installiert. |
| `update_now` | Check for updates now | Jetzt nach Updates suchen |
| `update_checking` | Checking … | Suche … |
| `update_up_to_date` | You have the newest version. | Du hast die neueste Version. |
| `update_failed` | Could not reach GitHub. Check your connection and try again. | GitHub ist nicht erreichbar. Prüfe deine Verbindung und versuche es noch einmal. |
| `update_available` | Version %1$s is available | Version %1$s ist verfügbar |
| `update_open` | View on GitHub | Auf GitHub ansehen |
| `update_dismiss` | Dismiss | Ausblenden |
| `import_export` | Import & export | Import & Export |
| `export_title` / `import_title` | Export / Import | Export / Import |
| `export_text` | Save your collection as a file. | Sammlung als Datei sichern. |
| `export_button` | Export backup | Backup exportieren |
| `export_tracks` | Include tracks | Strecken mitnehmen |
| `export_tracks_short` | They show where you were and when | Sie zeigen, wo du wann warst |
| `export_unreadable` | Damaged tracks are missing in the backup. | Beschädigte Strecken fehlen im Backup. |
| `export_done` | Backup saved. | Backup gespeichert. |
| `export_failed` | The backup could not be saved. | Das Backup konnte nicht gespeichert werden. |
| `import_text` | Merge a backup of this app. Nothing gets lost. | Spiele ein Backup dieser App ein. Nichts geht verloren. |
| `import_button` | Import backup | Backup importieren |
| `import_done` | Backup imported, %1$s of new roads. | Backup importiert, %1$s neue Wege. |
| `import_failed` | This file is not a known backup. | Diese Datei ist kein bekanntes Backup. |
| `import_newer` | This backup needs a newer version of the app. | Dieses Backup braucht eine neuere Version der App. |
| `import_partial` | The import was interrupted, perhaps the storage is full. Import the file again: nothing is counted twice. | Der Import wurde unterbrochen, vielleicht ist der Speicher voll. Importiere die Datei noch einmal: Nichts wird doppelt gezählt. |
| `licences` | Licences | Lizenzen |
| `licence_app` | © 2026 Alex Schmitz. Code: PolyForm Noncommercial 1.0.0 (polyformproject.org/licenses/noncommercial/1.0.0). Texts and graphics: CC BY-SA 4.0 (creativecommons.org/licenses/by-sa/4.0). The code licence is not an OSI open source licence. | © 2026 Alex Schmitz. Code: PolyForm Noncommercial 1.0.0 (polyformproject.org/licenses/noncommercial/1.0.0). Texte und Grafiken: CC BY-SA 4.0 (creativecommons.org/licenses/by-sa/4.0). Die Code-Lizenz ist keine OSI-Open-Source-Lizenz. |
| `licence_roads_title` | Road data | Wegedaten |
| `licence_roads` | © OpenStreetMap contributors, Open Database License (ODbL) 1.0 (openstreetmap.org/copyright). The files are made from OpenStreetMap only and published apart from the app: github.com/AlexSchmitz222/route-quest-roads. | © OpenStreetMap-Mitwirkende, Open Database License (ODbL) 1.0 (openstreetmap.org/copyright). Die Dateien entstehen nur aus OpenStreetMap und werden getrennt von der App veröffentlicht: github.com/AlexSchmitz222/route-quest-roads. |
| `licence_outlines_title` | Outlines of the districts | Umrisse der Kreise |
| `licence_maps` | Only used when online maps are turned on. Map tiles: VersaTiles (tiles.versatiles.org) with data © OpenStreetMap contributors, ODbL 1.0 (openstreetmap.org/copyright). Map style generated with VersaTiles Style (MIT) with Noto Sans fonts (SIL OFL 1.1). | Nur genutzt, wenn Online-Karten eingeschaltet sind. Kartenkacheln: VersaTiles (tiles.versatiles.org) mit Daten © OpenStreetMap-Mitwirkende, ODbL 1.0 (openstreetmap.org/copyright). Kartenstil erzeugt mit VersaTiles Style (MIT) mit Noto-Sans-Schriften (SIL OFL 1.1). |
| `licence_icons_title` | Symbols | Symbole |
| `licence_icons` | The symbols in the app and the launcher icon come from or are derived from Material Design Icons by Pictogrammers, Apache-2.0. | Die Symbole der App und das Launcher-Icon stammen aus den Material Design Icons von Pictogrammers oder sind daraus abgeleitet, Apache-2.0. |
| `licence_libraries_title` | Building blocks | Bausteine |
| `licence_libraries` | Drawn with MapLibre Native (BSD-2-Clause) and MapLibre Compose (BSD-3-Clause); Kotlin and Jetpack Compose (Apache-2.0). | Dargestellt mit MapLibre Native (BSD-2-Clause) und MapLibre Compose (BSD-3-Clause); Kotlin und Jetpack Compose (Apache-2.0). |
| `changelog` | What\'s new | Neuigkeiten |
| `changelog_note` | What changed in each version. | Was sich in jeder Version geändert hat. Eine Kurzfassung auf Deutsch; die vollständige Liste gibt es auf Englisch. |
| `changelog_none` | The first version is still being made. | Die erste Version entsteht gerade. |
| `github_link` | Source code and releases on GitHub | Quellcode und Releases auf GitHub |
| `feedback_section` | Feedback | Rückmeldung |
| `report_problem` | Report a problem or suggest something | Problem melden oder etwas vorschlagen |
| `report_problem_short` | Opens GitHub; you send it yourself | Öffnet GitHub; du schickst selbst ab |
| `reset_section` | Reset | Zurücksetzen |
| `reset_settings` | Reset settings | Einstellungen zurücksetzen |
| `reset_settings_title` | Reset settings? | Einstellungen zurücksetzen? |
| `reset_settings_text` | All settings go back to their defaults. Your roads, stickers and statistics stay. | Alle Einstellungen gehen auf ihre Standardwerte zurück. Wege, Plaketten und Statistiken bleiben erhalten. |
| `reset_settings_confirm` | Reset | Zurücksetzen |
| `reset_app` | Reset app | App zurücksetzen |
| `reset_title` | Reset the app? | App zurücksetzen? |
| `reset_text` | This deletes all collected roads, tracks, road data and settings on this device, and the app closes. It cannot be undone. If you want to keep your collection, export it first under “Import & export”. | Das löscht alle gesammelten Wege, Strecken, Wegedaten und Einstellungen auf diesem Gerät, und die App schließt sich. Das lässt sich nicht rückgängig machen. Wenn du deine Sammlung behalten willst, exportiere sie vorher unter „Import & Export“. |
| `reset_confirm` | Delete everything | Alles löschen |
| `storage_title` | A file of your collection cannot be read | Eine Datei deiner Sammlung ist nicht lesbar |
| `storage_newer` | It comes from a newer version of the app. Install that version again; nothing was changed. | Sie stammt aus einer neueren Version der App. Installiere diese wieder; es wurde nichts verändert. |
| `storage_damaged` | It is damaged. You can set it aside: the app then goes on without it, and what was in it is missing. If you have a backup, import it afterwards under “Import & export”. | Sie ist beschädigt. Du kannst sie beiseitelegen: Die App macht dann ohne sie weiter, und was darin stand, fehlt. Falls du ein Backup hast, importiere es danach unter „Import & Export“. |
| `storage_aside` | Set aside | Beiseitelegen |

„Abbrechen“ ist `cancel` (aus 7b), „Löschen“ `delete`. Die Lizenzen der Bausteine sind in ihren POMs nachgesehen.

## Testfälle

| Test | Erwartet |
|---|---|
| `setAside("regions/09182.json")` / `"../x"` / `"tracks/t1.json"` | umbenannt, `region()` leer, `regions()` ohne sie / nichts / nichts |
| `export(false)` mit vorgemerkter Aufnahme | behalten, enthalten, ohne Strecken |
| `export`, dann `import` in einen leeren Speicher / in denselben | gleiche Zahlen und Plaketten / `Gain.empty` |

## Im Emulator ansehen
Jede Gruppe einmal, hell/dunkel, 200 % Schrift, beide Sprachen; Wegart mit Gesammeltem aus- und einschalten; Strecken speichern
aus; Export, App zurücksetzen, Import; dieselbe Datei gekürzt importieren; `regions/09182.json` über `run-as` beschädigen: Dialog,
beiseitelegen; „Jetzt suchen“ online und im Flugmodus (das Repo gibt es noch nicht: „nicht erreichbar“ ist richtig).

## Fertig wenn
`tools/build.sh test` und `lint` grün, Liste angesehen. `docs/api.md`, `docs/STATUS.md`, `CHANGELOG.md`, `CHANGELOG.de.md`. Nicht
committen.

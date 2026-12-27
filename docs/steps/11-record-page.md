<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 11: Seite „Aufnehmen“, Zusammenfassung, Schnellstart (`app/`)

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** 10 samt Review. **Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`,
`RecordingService.kt`, `RecordingState.kt`, `LocationAccess.kt`, `MapPage.kt`, `MainScreen.kt`, `AppActivity.kt`,
`RouteQuestApp.kt`, `Components.kt`, das Manifest und
`../plate-quest/app/src/main/kotlin/io/github/alexschmitz222/platequest/CarVoiceTile.kt` (nur `openApp`).

## Ziel
Aufnahme starten, beobachten, beenden; danach sehen, was neu ist, und behalten oder verwerfen. Schnellstart über eine Kachel in
den Schnelleinstellungen und das App-Symbol.

## Dateien
- **Neu:** `RecordPage.kt`, `RecordingTile.kt`, `res/xml/shortcuts.xml`. **Ändern:** `MainScreen.kt`, `AppActivity.kt`,
  `RouteQuestApp.kt`, `AppSettings.kt`, `MapPage.kt`, Manifest, `DesignGallery.kt` (die beiden Knöpfe aus 10 entfernen),
  `RoadLoader.kt` (nur falls nötig).
- `AppSettings`: `askedNotifications` (`flag("asked_notifications")`).

## Die Seite
`SubPage` mit `page_record`, Kopfzeile `ToolButton` „Strecken“ (aus 9). Je nach Zustand, höchstens ein `Primary`:

**1. Läuft (`recording.active`)**
- `AppCard`: Symbol und Name der Fortbewegungsart, Zustand als Wort (`recording_running`, `_resting`, `_paused`, `_no_location`),
  darunter Länge (`displayMedium`), Dauer und Tempo mit Beschriftung. Ohne Empfang (`!reception`) die Zeile `record_no_reception`.
  Bei 200 % Schrift untereinander, Zahlen nie gekürzt.
- Nur der Zustand ist `liveRegion`, nicht die laufenden Zahlen. Aktualisiert jede Sekunde, solange die Seite sichtbar ist;
  `recording.watched` über `LifecycleStartEffect`.
- „Stopp“ (`Danger`, `ic_stop`), ohne Rückfrage: Verworfen wird erst auf Wunsch danach.

**2. Unterbrochen** (`store.openRecording()` vorhanden, nicht aktiv): `AppCard` mit `record_interrupted`, „Fortsetzen“ (`Primary`,
`RecordingService.start(resume = true)`) und „Beenden“ (`RecordingSession.resume(…)?.finish(…)` auf `IO`). Ist `savedMillis` älter
als 24 h, beendet `app.opened()` sie ohne Frage, **vor** `book.open`.

**3. Zusammenfassung** (`book.preview() != null`, neu bei `changes`)
- Überschrift `summary_title`. Zeilen (`InfoRow`), nur wenn über 0: unterwegs (`pending.summary.meters`), neue Wege
  (`gain.meters`), fertige Straßen, abgeschlossene Kreise, neue Plaketten, neuer Rang (die letzten beiden nur bei `settings.game`;
  Namen der Plaketten kommen in 12, hier die Zahl). Gar nichts Neues: `summary_nothing_new`.
- Fehlen Wegedaten: `gpx_waiting` (aus 9) und „Alle laden“ (`keep = !autoRoads`), beim Laden der Balken.
- Knöpfe: „Behalten“ (`Primary`), „Auf der Karte ansehen“, „Verwerfen“ (`Danger`, Rückfrage). Darunter `summary_auto_keep`.
- Behalten: `book.keep()`, dann `app.celebrate(gain, kept = true)`: ohne großen Anlass immer das kleine Konfetti. Verwerfen:
  `book.discard()`.
- Nach dem Ende einer Aufnahme einmal `rememberTick()` (Vibration), wenn die App offen ist (`recording.result` auswerten und auf
  `null` setzen). Abgleichen und Laden stößt `MainScreen` schon an (`app.opened()`). `TOO_SHORT`: Snackbar `record_too_short`.

**4. Start**
- `SectionTitle(movement_title)`, `MovementChoice(settings.movement)`, bei „Bahn“ darunter `record_train_tip`, dann „Aufnahme
  starten“ (`Primary`, nur `Tonal`, wenn 3 darüber steht; `ic_record_circle_outline`).
- Ablauf: Standort `PRECISE` (sonst fragen, sonst `LocationDialog`) → Empfänger an (sonst `LocationDialog(off = true)`) → ab
  Android 13 **einmal** nach `POST_NOTIFICATIONS` fragen, bei Nein trotzdem starten und einmal `record_no_notifications` als
  Snackbar → `RecordingService.start`.
- Scheitert der Start (`recording.problem`): `record_failed`.
- Eine noch vorgemerkte Aufnahme wird beim Start behalten; ihr Gewinn wird nach dem Ende der neuen nicht nachgefeiert.

**Karte:** `app.mapTarget: MapArea?`; „Auf der Karte ansehen“ setzt es auf die Fläche der vorgemerkten Linien und öffnet
`Page.MAP`; `MapPage` fährt einmal hin und setzt `null`. Vorgemerkte Linien zeichnet die Karte schon mit.

## Schnellstart
- `AppActivity`: `ACTION_RECORD = "io.github.alexschmitz222.routequest.action.RECORD"` startet, `ACTION_SHOW_RECORDING`
  (Benachrichtigungen) öffnet nur die Seite. In `onCreate` nur ohne `savedInstanceState`, sonst in `onNewIntent`; Wunsch in
  `app.request` ablegen, die Seite verbraucht ihn **einmal** (nicht nach Drehen oder Sprachwechsel). Der Start läuft wie der Knopf
  mit `settings.movement`, mit allen Fragen. Läuft schon eine Aufnahme oder ist eine unterbrochen: nur die Seite öffnen.
- `RecordingTile : TileService`: öffnet die App mit `ACTION_RECORD` (`openApp` aus der Vorlage, ab Android 14 mit
  `PendingIntent`). `STATE_ACTIVE`, solange aufgenommen wird, dann öffnet sie nur die Seite. Sie startet nie selbst. Manifest mit
  `BIND_QUICK_SETTINGS_TILE`, `exported="true"`, Symbol `ic_map_marker_path`.
- `shortcuts.xml`: `record`, `ic_record_circle_outline`, Ziel `AppActivity` mit `ACTION_RECORD`.
  `<meta-data android:name="android.app.shortcuts" …>` in **jeden** der acht `activity-alias`, sonst fehlt sie bei „Rang als
  App-Symbol“.

## Texte

| Schlüssel | en | de |
|---|---|---|
| `record_start` | Start recording | Aufnahme starten |
| `record_time` / `record_speed` | Duration / Speed | Dauer / Tempo |
| `record_no_reception` | Waiting for reception. Tunnels are filled in later. | Warte auf Empfang. Tunnel werden nachträglich ergänzt. |
| `record_train_tip` | Reception is better at the window. | Am Fenster ist der Empfang besser. |
| `record_interrupted` | A recording was interrupted. | Eine Aufnahme wurde unterbrochen. |
| `record_resume` | Continue | Fortsetzen |
| `record_finish` | Finish | Beenden |
| `record_too_short` | Too short, nothing was collected. | Zu kurz, es wurde nichts gesammelt. |
| `record_no_notifications` | Without notifications you cannot stop the recording from outside the app. | Ohne Benachrichtigungen kannst du die Aufnahme nur in der App stoppen. |
| `record_failed` | The recording could not be started. | Die Aufnahme konnte nicht gestartet werden. |
| `summary_title` | Your last recording | Deine letzte Aufnahme |
| `summary_travelled` | %1$s travelled | %1$s unterwegs |
| `summary_new` | %1$s of new roads | %1$s neue Wege |
| `summary_nothing_new` | No new roads this time. | Diesmal keine neuen Wege. |
| `summary_streets` (Mehrzahl) | %d street finished / %d streets finished | %d Straße fertig / %d Straßen fertig |
| `summary_district` | %1$s is complete | %1$s ist abgeschlossen |
| `summary_stickers` (Mehrzahl) | %d new sticker / %d new stickers | %d neue Plakette / %d neue Plaketten |
| `rank_reached` | New rank: %1$s | Neuer Rang: %1$s |
| `summary_keep` | Keep | Behalten |
| `summary_map` | View on the map | Auf der Karte ansehen |
| `summary_discard` | Discard | Verwerfen |
| `summary_discard_title` | Discard this recording? | Aufnahme verwerfen? |
| `summary_discard_text` | Its new roads and its track are deleted. This cannot be undone. | Ihre neuen Wege und ihre Strecke werden gelöscht. Das lässt sich nicht rückgängig machen. |
| `summary_auto_keep` | It is kept by itself after 24 hours or with the next recording. | Nach 24 Stunden oder mit der nächsten Aufnahme wird sie von selbst behalten. |
| `shortcut_record_short` | Start recording | Aufnahme starten |
| `tile_record` | Recording | Aufnahme |

## Im Emulator ansehen
1. Frisch installiert: Start, alle Rechte ablehnen, dann erlauben. 2. Fahrt mit `tools/emu.sh gps` in einen geladenen und einen
   nicht geladenen Kreis: Zahlen, Stopp, Zusammenfassung, automatisch laden an: Zahlen wachsen nach,
behalten. 3. Zweite Fahrt, verwerfen: Karte wie vorher. 4. `am crash` während der Aufnahme: fortsetzen; noch einmal: beenden. 5.
App in den Hintergrund, Stopp in der Benachrichtigung, darauf tippen.
6. Verknüpfung am App-Symbol, auch mit „Rang als App-Symbol“; Kachel (`tools/emu.sh adb shell cmd statusbar add-tile …` und
   `click-tile`). 7. Sprachwechsel und Drehen während der Aufnahme. 8. 200 % Schrift, dunkel, `ui` für die Beschriftungen.

## Fertig wenn
`tools/build.sh test` und `lint` grün, Liste angesehen. `docs/api.md`, `docs/STATUS.md`, `CHANGELOG.md`, `CHANGELOG.de.md`;
README: „not usable yet“ und „Planned“ anpassen. Nicht committen.

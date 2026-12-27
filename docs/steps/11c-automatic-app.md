<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 11c: Automatisch aufnehmen, Dienst und Schalter (`app/`)

**Modell:** Sonnet 5.6, Effort high. **Vorher nötig:** 11b. **Danach:** Review mit Opus, Effort xhigh (Dienst, Rechte, Datenschutz, Akku).
**Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`, `RecordingService.kt`, `RecordingState.kt`, `LocationAccess.kt`, `RecordPage.kt`,
`RouteQuestApp.kt`, `AppActivity.kt`, `AppSettings.kt`, `Components.kt`, `AutoStart.kt` und das Manifest.

## Ziel
Wer losfährt oder losgeht, wird aufgenommen, auch wenn die App nicht offen ist und nach einem Neustart des Handys. Beginnt eine
Aufnahme von selbst, sagt es eine Benachrichtigung. **Ein Schalter stellt alles ab.**

## Wie Android es erlaubt (geprüft am 27.12.2026 an der Dokumentation und am Quelltext von Android)
- Ohne sichtbare App bekommt man nur wenige Positionen je Stunde. Kurze Fahrten gingen verloren. Bewegungserkennung und Geofencing von
  Google brauchen die Play-Dienste und scheiden aus.
- Deshalb läuft `RecordingService` in **Bereitschaft** weiter: Empfänger aus, nur `TYPE_SIGNIFICANT_MOTION` ist gestellt. Ein Dienst muss
  eine Benachrichtigung zeigen, also auch hier, so leise wie möglich.
- Startet der Dienst ohne sichtbare App (Neustart, Update, von Android beendet), verlangt Android ab Version 14
  `ACCESS_BACKGROUND_LOCATION`, also „Immer zulassen“, sonst wirft `startForeground` eine `SecurityException`.

## Dateien
- **Neu:** `StandbyReceiver.kt`, `AutoRecordToggle.kt`. **Ändern:** `RecordingService.kt`, `RecordingState.kt`, `LocationAccess.kt`,
  `RecordPage.kt`, `RouteQuestApp.kt`, `AppSettings.kt`, Manifest, `README.md`, `tools/emu.sh` nur falls nötig.
- `AppSettings`: `autoRecord` (`flag("auto_record")`), aus, bis der Nutzer es wählt.
- **Manifest:** `ACCESS_BACKGROUND_LOCATION`, `RECEIVE_BOOT_COMPLETED`; `StandbyReceiver` (`exported="false"`) für `BOOT_COMPLETED` und
  `MY_PACKAGE_REPLACED`. Kein `ACTIVITY_RECOGNITION`, kein `WAKE_LOCK`, kein Recht zum Umgehen der Akku-Optimierung. Den Kommentar „starts
  only while the app is visible“ ersetzen.

## Regeln
- **An** ist es nur, wenn alles da ist: Schalter, genauer Standort „immer“, Benachrichtigungen (Kanal `recording_started` nicht
  gesperrt) und der Bewegungssensor. **Ohne Benachrichtigung wird nie von selbst aufgenommen:** Niemand soll es übersehen können.
- **Fehlt später etwas**, bleibt der Schalter an, die Bereitschaft endet, und die Seite „Aufnehmen“ zeigt `auto_blocked` mit „Beheben“. Ohne
  Bewegungssensor ist der Schalter gesperrt (`auto_no_sensor`).
- **Einschalten:** der Reihe nach, jeweils mit einem Satz vorher: Standort genau → Benachrichtigungen → „Immer zulassen“ (Dialog
  `auto_always_*`; ab Android 11 öffnet die Anfrage die Einstellungsseite des Systems). Ein Nein lässt den Schalter aus.
- **Ausschalten** wirkt sofort: Bereitschaft und Suche enden, der Dienst ist weg. Eine laufende Aufnahme geht zu Ende.
- **Dienst:** Zustände Bereitschaft, Suche, Aufnahme in **einem** Dienst. Nach jeder Aufnahme zurück in die Bereitschaft statt `stopSelf`.
  `onStartCommand` gibt mit `autoRecord` `START_STICKY` zurück; `intent == null` heißt: Bereitschaft. Gestellt wird sie auch beim Öffnen der
  App, falls Android den Dienst beendet hat. `SecurityException` und `ForegroundServiceStartNotAllowedException` abfangen.
- **Sensor:** nach jedem Auslösen neu anfordern. Kein Wecker in `WAITING`.
- **Start von selbst:** erst `book.keep()` (die vorige gilt als behalten), dann `RecordingSession.start` mit `movement = null` und den Punkten
  der Suche. Der Gewinn aus `keep` geht an `app.unseen` und wird beim nächsten Öffnen gefeiert, nie aus dem Dienst. Stirbt der Prozess
  vorher, fehlt nur das Konfetti; Plaketten und Zahlen sind gespeichert.
- **Unterbrochene automatische Aufnahme:** beim nächsten Start des Dienstes ohne Frage beenden (`resume`, `finish`). Eine unterbrochene von
  Hand wird nie überschrieben: Solange sie wartet, beginnt nichts von selbst.
- **Von Hand** geht alles wie vorher und hat Vorrang. „Stopp“ und „Verwerfen“ rufen `hold`.
- **Nie** Wegedaten aus dem Dienst laden. Während der Einführung (13c) keine Bereitschaft.

## Benachrichtigungen
| Kanal | Wichtigkeit | Inhalt |
|---|---|---|
| `standby` | `MIN` | `standby_title`, Tippen öffnet „Aufnehmen“, Knopf `standby_off` (stellt den Schalter aus) |
| `recording_started` | `DEFAULT`, ohne Ton und Vibration | einmal je automatischem Start: `auto_started`, Knöpfe „Stopp“ und „Verwerfen“; verschwindet mit dem Ende der Aufnahme |
| `recording` | wie bisher | die laufende Aufnahme |

Keine Orte, keine Kilometer. Nach dem Ende `recording_done` leise und nur eine; bei `TOO_SHORT` nichts. „Verwerfen“ beendet und löscht
diese Aufnahme ohne Rückfrage.

## Seite „Aufnehmen“
Unter „Aufnahme starten“ `AutoRecordToggle`: `SettingToggle` mit kurzer Zeile, `InfoButton` mit `auto_record_hint`. 13 und 13c benutzen
denselben Baustein. Läuft eine automatische Aufnahme, steht über den Zahlen `auto_running`, die Art ist die zuletzt erkannte.

## Texte

| Schlüssel | en | de |
|---|---|---|
| `auto_record` | Record automatically | Automatisch aufnehmen |
| `auto_record_short` | Starts when you set off, even with the app closed | Startet, wenn du losfährst oder losgehst, auch bei geschlossener App |
| `auto_record_hint` | The motion sensor notices when you set off. Only then does the app look for your position, and if you really travel, a recording starts and a notification tells you. It ends after 20 minutes without movement. The first few hundred metres can be missing. Android shows a quiet notification while the app waits. Nothing leaves your device. | Der Bewegungssensor merkt, wenn du aufbrichst. Erst dann sucht die App deinen Standort, und wenn du wirklich unterwegs bist, startet eine Aufnahme und eine Benachrichtigung sagt es dir. Sie endet nach 20 Minuten ohne Bewegung. Die ersten paar Hundert Meter können fehlen. Solange die App wartet, zeigt Android eine leise Benachrichtigung. Nichts verlässt dein Gerät. |
| `auto_always_title` | Allow the location all the time? | Standort immer zulassen? |
| `auto_always_text` | To start with the app closed, Android asks for “Allow all the time”. The app still uses your location only after the motion sensor noticed movement and while it records. | Um bei geschlossener App zu starten, verlangt Android „Immer zulassen“. Die App nutzt deinen Standort trotzdem nur, nachdem der Sensor Bewegung bemerkt hat, und während einer Aufnahme. |
| `auto_always_open` | Continue | Weiter |
| `auto_blocked` | Automatic recording is waiting for a permission. | Automatisches Aufnehmen wartet auf eine Berechtigung. |
| `auto_fix` | Fix | Beheben |
| `auto_no_sensor` | This device has no suitable motion sensor. | Dieses Gerät hat keinen passenden Bewegungssensor. |
| `auto_running` | Started automatically | Automatisch gestartet |
| `auto_started` | You are on your way: recording started | Du bist unterwegs: Aufnahme gestartet |
| `auto_started_channel` | Recording started automatically | Aufnahme automatisch gestartet |
| `standby_channel` | Ready to record | Bereit zum Aufnehmen |
| `standby_title` | Ready, starts when you set off | Bereit, startet, wenn du aufbrichst |
| `standby_off` | Turn off | Ausschalten |

README: „no location in the background“ ersetzen durch: only if you turn on automatic recording. `CLAUDE.md` ist schon angepasst.

## Im Emulator ansehen
Der Emulator hat keinen Bewegungssensor: in der Design-Galerie (nur Debug) „Pretend to move“, das `moved` auslöst, und für den Schalter einen
vorgetäuschten Sensor im Debug-Bau. Android 14 **und** die neueste Fassung.
1. Einschalten mit allen Rechten; jedes einmal ablehnen; danach in den Systemeinstellungen einzeln entziehen.
2. App aus der Übersicht wischen, Bewegung auslösen, `tools/emu.sh gps`: Benachrichtigung, Aufnahme, Ende nach 20 min (Zeit nicht abwarten, falls
   der Test in `core/` sie abdeckt; dann so nennen).
3. Bewegung ohne Ortswechsel: keine Aufnahme, Empfänger wieder aus (`dumpsys location`).
4. `adb reboot`, App nicht öffnen, wie 2. `am kill`, wie 2. Darüber installieren (`install`), wie 2.
5. „Stopp“ mitten in der Fahrt: Es beginnt nicht gleich die nächste. „Verwerfen“: Karte wie vorher.
6. Ausschalten in der App und in der Benachrichtigung: `dumpsys activity services` ohne den Dienst.
7. Aufnahme von Hand mit und ohne Schalter. 200 % Schrift, dunkel, beide Sprachen. `tools/emu.sh log`: keine Koordinaten.

Nicht prüfbar und so melden: Akkuverbrauch in Bereitschaft, wie schnell der Sensor meldet, Handys, deren Hersteller Dienste beenden (dann
startet die Bereitschaft erst beim nächsten Öffnen).

## Fertig wenn
`tools/build.sh test` und `lint` grün, Liste angesehen. `docs/api.md`, `docs/STATUS.md`, `CHANGELOG.md`, `CHANGELOG.de.md`, README. Nicht
committen.

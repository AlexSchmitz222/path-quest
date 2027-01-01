<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 16b: Automatisch aufnehmen, Zeichen und Verlässlichkeit (`app/`, etwas `core/`)

**Modell:** Opus 5.6, Effort high. **Vorher nötig:** 16a. **Danach:** 16c.
**Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`, `AutoStart.kt`, `RecordingService.kt`, `StandbyReceiver.kt`, `LocationAccess.kt`, `CrashLog.kt`,
`MatchReport.kt`, `tools/emu.sh` und die Debug-Empfänger.

## Ziel
Die Zeichen fürs Losfahren anschließen, den fehlenden Anfang ergänzen und jederzeit wissen, ob das automatische Aufnehmen wirklich bereit ist.

## Abweichungen bei der Umsetzung (31.12.2026)
Was unten steht, ist der Plan. Anders gebaut, mit Grund:
- **Anfang ergänzen:** bis 500, 250 oder 150 m je nach Tempo statt 750 m, denn 750 m verfehlen das Ziel der Messung. Ohne die Grenze von 300 s (mehr als 188 s werden es nie) und ohne
  „nicht vor dem Ende der letzten vergeblichen Suche“ (ergäbe unmögliche Geschwindigkeiten).
- **WLAN:** ein eigenes Wakelock zählt die 10 s; `awake` gilt erst ab dem Zeichen.
- **Keine Antwort der Bereitschaft:** Die App beendet ihren Prozess, statt den Dienst neu zu starten; das verbietet Android ab 12 aus dem Hintergrund.
- **Grund fürs Ende:** nur der letzte Eintrag von `getHistoricalProcessExitReasons` (`Checked.exit`), nicht `newExits`: Hier zählt nur der jüngste Grund.
- **Standort aus:** Android verweigert im Hintergrund auch `startForeground`. Ein laufender Dienst macht unter seiner bisherigen Benachrichtigung weiter (`foregroundId`).

## Zeichen (`LeavingSigns.kt`, neu)
- **WLAN:** `ConnectivityManager.NetworkCallback` für `TRANSPORT_WIFI`, ohne `NET_CAPABILITY_INTERNET` zu verlangen, damit auch das WLAN eines Autos
  zählt. Jede neue Verbindung ist ein neues `Network`, auch zum selben Gerät (so steht es in der Dokumentation): `auto.wifi(true)`. Erst wenn 10 s lang keine Verbindung
  mehr besteht, gilt sie als beendet: `auto.wifi(false)` und das Zeichen `WIFI_LOST`. **Nie** den Namen, die Adresse oder andere Angaben des Netzes lesen.
- **Bluetooth-Audio:** `AudioManager.registerAudioDeviceCallback`. Der erste Aufruf zählt auf, was schon verbunden ist: nicht als Zeichen werten. Danach zählen
  neue Geräte der Arten Bluetooth A2DP, SCO und BLE. Nur die Art ansehen, nie Name oder Adresse. Laut Dokumentation ohne Berechtigung; am Emulator nicht prüfbar.
- **Ladegerät:** der vorhandene Empfänger `power`.
- Angemeldet nur in Bereitschaft; bei einer Aufnahme und beim Ausschalten abmelden. Alles landet über `onWorker` in `AutoStart`.
- Vom Zeichen bis zum Beginn der Suche hält dasselbe Wakelock wie beim Bewegungssensor (`awake`).
- **Aus 16a zu beachten:** `newAutoStart()` legt `auto` neu an, vor einer Aufnahme von Hand und nach einem Uhrensprung; danach muss es den Zustand des WLAN
  neu erfahren. Und `follow` erkennt einen Wechsel nur an der Phase: Endet eine Suche und beginnt im selben Schritt durch ein Zeichen die nächste, müssen
  `beganElapsed` und das Wakelock trotzdem neu beginnen.
- **Was die Zeichen bringen** (simuliert, nur 16a → mit Zeichen): Empfänger an einem unruhigen Abend im WLAN 6,0 → 2,8 min je Stunde; mit Auto-Bluetooth beginnen
  9 von 10 Fahrten nach 5 bis 7 s statt 29 bis 55 s; schweigt der Sensor, fehlen 0 statt 97 % der Fahrten.

## Anfang ergänzen (`AutoStart.kt`)
Der Ausgangsort kommt vor die gefundenen Punkte, wenn er höchstens 750 m vom ersten entfernt ist. Zeit = erster Punkt − Abstand ÷ Tempo, höchstens 300 s
davor und nicht vor dem Ende der letzten vergeblichen Suche. Den Weg dazwischen findet der vorhandene Abgleich (`Matcher`, Lücken bis 1500 m).
Hat die Suche den Aufbruch selbst gesehen, beginnt die Aufnahme seit 16a schon am alten Ort (`Departure.points`), und es gibt nichts zu ergänzen.
**Zuerst messen:** `MatchReport` um den Fall „die ersten 250, 500, 750, 1000 m fehlen“ erweitern, mit und ohne Ergänzung, Auto und zu Fuß, Stadt (09162) und Land
(09182). Die Grenze ist der größte Wert mit höchstens 1 Prozentpunkt mehr falschen Wegen. Die Zahlen kommen in `docs/plan.md` 5.2.

## Bereit oder nicht (`core/Readiness.kt`, neu, mit Tests)
Eine reine Funktion macht aus geprüften Tatsachen einen Zustand; der erste zutreffende gilt:
`ENDED` (Android hat die App beendet) → `NOT_ALLOWED` (`autoNeed()`) → `NO_SENSOR` → `INTERRUPTED` → `LOCATION_OFF` → `LOCATION_ASLEEP` (der Energiesparmodus schaltet den
Standort bei dunklem Bildschirm ab, `PowerManager.getLocationPowerSaveMode`) → `HELD` → `READY`.
- Geprüft wird beim Einrichten, bei jedem Auslösen und bei der Selbstprüfung. Der Zeitpunkt wird im Arbeitsspeicher gemerkt.
- **Selbstprüfung:** Wecker (`setAndAllowWhileIdle`) etwa alle 30 min an `StandbyReceiver`. Er stellt den Sensor neu (nach langer Ruhe verstummt er manchmal, so auch bei
  GPSLogger), wertet das Ergebnis von `awaitMotion()` aus und prüft den Rest. Der Empfänger bleibt aus.
- **Nicht darauf verlassen, dass es den Dienst gibt:** Bei Colota lief er nach einem halben Start weiter, ohne zu arbeiten. Es zählt nur eine frische Rückmeldung aus der
  Bereitschaft selbst. Fehlt sie, startet der Empfänger den Dienst neu; verbietet Android das, ist der Zustand `ENDED`.
- Den Grund liefert `getHistoricalProcessExitReasons` wie in `CrashLog.kt` (`newExits`).
- `standByOrStop` endet nie mehr stumm: Der Zustand bleibt gemerkt. Gezeigt und gemeldet wird er in 16c.

## Emulator und Werkzeuge
`tools/emu.sh wifi on|off` (`svc wifi`), `charge on|off` (`dumpsys battery`), `audio` („ein Auto verbindet sich“, Debug-Empfänger neben `PretendMoveReceiver`).

## Im Emulator ansehen
1. Bewegung im WLAN: Die Pause wächst (40 s, 2, 5, 15 min). `wifi off`: Suche nach etwa 10 s, auch mitten in der Pause.
2. `charge on` und `audio`: Suche sofort; im WLAN nur nach Bewegung.
3. Fahrt mit fehlendem Anfang: Die Karte zeigt den ergänzten Weg.
4. App beenden (`cmd activity stop-app`), Standort aus, `cmd power set-mode 1`, Berechtigung entziehen: Der Zustand stimmt nach der nächsten Prüfung.
5. Neustart, Update über 0.1.6, Ausschalten: danach kein Dienst, kein Wecker, keine Anmeldung (`dumpsys alarm`, `dumpsys activity services`).
6. `tools/emu.sh log`: keine Koordinaten, keine Netznamen.

Nicht prüfbar und so melden: echtes Auto-Bluetooth und Auto-WLAN, ob das WLAN eines Autos anderen Apps überhaupt gemeldet wird, Hersteller, die Dienste beenden.

## Fertig wenn
`tools/build.sh test` und `lint` grün, Prüfprogramm aus 16a weiter bestanden, Messung für die Ergänzung im Plan, Liste angesehen. `docs/api.md`, `docs/STATUS.md`,
`CHANGELOG.md`, `CHANGELOG.de.md`, `PRIVACY.md` und `PRIVACY.de.md` (Zeichen, Selbstprüfung), `background_text`. Nicht committen.

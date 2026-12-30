<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 16a: Automatisch aufnehmen, neue Startregel (`core/`, das Nötigste in `app/`)

**Modell:** Opus 5.6, Effort high. **Vorher nötig:** nichts. **Danach:** 16b.
**Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`, `AutoStart.kt`, `Accuracy.kt`, `Recorder.kt`, `AutoStartTest.kt`, `MatchReport.kt` (nur als Muster),
`RecordingService.kt`, `RecordPage.kt` (`StandbyNow`), `RecordingSettings.kt`, `RecordingState.kt`, `tools/play_gpx.py`.

## Warum
Gemeldet vom Inhaber (30.12.2026): Das automatische Aufnehmen startet auf jeder Stufe viel zu spät. **Ursache bestätigt** an der Seite „Aufnehmen“ auf
dem Handy des Inhabers: Der Bewegungssensor funktioniert. Jeder Gang durch die Wohnung löst aber eine Suche aus, und nach jeder vergeblichen Suche ruht
der Sensor 2, 4, dann 5 min, auf jeder Stufe gleich; danach zählt 10 bis 30 min lang nur Bewegung, die 60 oder 30 s anhält. Fährt man in dieser
Zeit los, kommt der Start Minuten zu spät.

## Ziel
Kurz suchen, kurz pausieren, Fahrten am Tempo erkennen. Ein Prüfprogramm misst zuerst die alte und dann die neue Regel. Danach ist die Hauptursache
behoben, auch ohne 16b.

## Entschieden (Freigabe des Plans am 30.12.2026)
- Die Genauigkeitsstufe steuert den Start **nicht mehr** (vorher Wunsch vom 29.12.): Pausen von 60, 40, 30 s brachten 9 von 10 Starts nach 72, 56, 50 s
  bei 5,8, 6,2, 6,3 min Empfänger je Stunde. Es gilt eine Pause von 40 s für alle.
- Neue Berechtigung `WAKE_LOCK` (ohne Dialog), damit eine Suche pünktlich endet.
- Neue Akku-Regel in `CLAUDE.md` (schon eingetragen).

## Dateien
- **Neu:** `core/src/test/…/AutoStartReport.kt`, Aufgabe `autoStartReport` in `core/build.gradle.kts`, gebaut wie `matchReport`.
- **`core/`:** `AutoStart.kt` neu, schon mit den Regeln für WLAN und Zeichen; angeschlossen werden sie erst in 16b. `Accuracy.kt` ohne `lasting` (nicht
  gespeichert, keine Migration). `Recorder.kt` bekommt `restingPlace`.
- **`app/`:** `RecordingService.kt`: Tempo weitergeben (`take`, `search`), jede Sekunde suchen (`listen`), Wecker auch am Ende einer Pause (`setAlarm`),
  Ausgangsort nach einer Aufnahme (`finish`), Wakelock mit Zeitgrenze vom Auslösen bis zum Ende der Suche. `StandbyNow`, `RecordingSettings.kt`,
  `StandbyState`, Texte, Manifest.
- **Werkzeug:** `tools/play_gpx.py` schickt auch das Tempo, sonst gilt im Emulator jede Fahrt als Stillstand.

## Die Regel
So umgesetzt (30.12.2026). **Beim Messen gegenüber dem Plan geändert**, jeweils weil es ohne Mehrverbrauch besser war, steht unter der Tabelle.
„Weg“ = weiter als max(30 m, Summe beider Genauigkeiten) vom Ausgangsort, „weit weg“ = weiter als max(100 m, 4 × die schlechtere Genauigkeit).
Nur Positionen mit Genauigkeit ≤ 50 m zählen. Alles hier steht nur im Arbeitsspeicher.

| Teil | Regel |
|---|---|
| Suche beginnt | Bei Bewegung außerhalb der Pause; bei einem Zeichen sofort; am Ende der Pause, wenn die letzte Meldung höchstens 45 s davor kam |
| Noch am selben Ort | Drei Positionen in Folge langsamer als 0,8 m/s und nicht weg: Ende sofort |
| Ohne brauchbare Position | Ende 35 s nach der letzten Bewegung, höchstens nach 90 s |
| In Bewegung (≥ 0,8 m/s) | Weiter bis 180 s nach Beginn |
| Danach still, aber weg | Ende 90 s nach der letzten gesehenen Bewegung, denn man sitzt vielleicht schon im Auto; dann wird die genaueste Position neuer Ausgangsort |
| Suche nach einem Zeichen | Wie zuvor 90 s, auch am selben Ort, gezählt ab Zeichen oder letzter Bewegung; ohne Position 60 s, mit Bewegung in den letzten 3 min 180 s. War das Zeichen „WLAN weg“ und ist es wieder da: Ende nach 5 s am selben Ort |
| Pause | 40 s. In derselben WLAN-Verbindung je vergeblicher Suche 40 s, 2, 5, 15 min. Ohne WLAN ab 5 Suchen in Folge ohne Empfang 90 s. Am Ladegerät immer 40 s. Jede neue oder beendete Verbindung hebt sie auf |
| Zeichen | WLAN weg; Bluetooth-Audio oder Ladegerät neu verbunden, im WLAN nur mit Bewegung in den letzten 3 min. Nach einer vergeblichen Suche zählen Zeichen 10 min lang nur wie Bewegung, dann 20, 40 bis 120 min; Bewegung setzt auf 10 min zurück |
| Start, schnell | Mindestens zwei Positionen in Folge ≥ 3 m/s, vom Empfänger gemessen, Genauigkeit ≤ 30 m; schon weg vom Ausgangsort; Abstand ≥ 15 m und ≥ 0,5 × Tempo × Zeit |
| Start, zu Fuß | Mindestens 5 Positionen in Folge und 15 s lang weit weg, die erste und letzte ≥ 10 m auseinander, mittleres Tempo der letzten 5 ≥ 0,8 m/s |
| Tempo | Vom Empfänger, wenn er es auf 2 m/s genau kennt; sonst aus den Positionen über 15 bis 20 s, dann zählt nur der Start zu Fuß. Nie speichern |
| Ausgangsort | Ende der letzten Aufnahme (`Recorder.restingPlace`), sonst die genaueste Position der ersten 4 s der ersten Suche. Er ändert sich nur, wenn jemand woanders still ist. „Stopp“ und „Verwerfen“ vergessen ihn |
| Sensor meldet nur einmal je Bewegung | Nach einer vergeblichen Suche eine weitere am Ende der Pause |
| Aufnahme beginnt mit | der letzten Position am alten Ort, danach alle 5 s einer |
| Nach „Stopp“ | 20 min nichts, wie bisher |

**Geändert gegenüber dem Plan:**
- Wer weg vom Ausgangsort still ist, gilt nicht mehr als „am selben Ort“, und die Geduld zählt ab der letzten gesehenen Bewegung. Ohne WLAN beginnen
  damit 9 von 10 Fahrten nach 29 statt 54 s, die Hälfte nach 4 statt 23 s, bei gleich viel Empfänger.
- Der Start zu Fuß verlangt 15 s am Stück statt 3 verstreute Positionen: Bei schlechtem Empfang im Haus sinken Fehlstarts von 32 auf unter 1 %.
- „Position seit der letzten Suche verschoben“ brachte nichts und entfiel. Vier Suchzeiten statt acht.

**Beim Rechnen schon als falsch erkannt, nicht wiederholen:** im WLAN gar nicht suchen (mit autoeigenem WLAN fehlten 20 % der Fahrten); den
Ausgangsort bei jeder Suche mitwandern lassen (72 bis 94 % der Wege zu Fuß fehlten); jede Bewegung aus der Pause nachholen (ohne Empfang unnötig
Akku); nur Abstand ohne Tempo prüfen (12 bis 14 % Fehlstarts); aus Positionen berechnetes Tempo für den schnellen Start nehmen (7,5 % Fehlstarts).

## Das Prüfprogramm
`./gradlew -q :core:autoStartReport`; zuerst mit der **alten** Regel laufen lassen und die Zahlen festhalten. Jede Zeile ist ein Fall mit einigen Hundert
Abfahrten: die Hälfte und 9 von 10 Starts nach … s, verlorene Meter, Empfänger in Minuten je Stunde davor, Fehlstarts, verpasste.
- **Vorher zu Hause:** 30 bis 60 min, zusätzlich Tage von 8 h. Unruhig: alle 160 s eine Bewegung von 4 bis 35 s; ruhig: alle 15 min; Hausarbeit: 3 bis
  12 min am Stück; Einkaufen oder Halle: 10 bis 90 s Bewegung, 5 bis 40 s Pause.
- **Aufbruch:** 5 bis 20 m zum Auto vor der Tür, 15 bis 120 m zur Straße, 15 bis 45 s sitzen, dann bis 13 m/s mit Halten von 8 bis 40 s. Zu Fuß
  1,1 bis 1,6 m/s.
- **Sensor:** erste Meldung nach 4 bis 10 s Bewegung, dann alle 5 bis 20 s, im Auto alle 8 bis 40 s; dazu „meldet einmal“ und „schweigt“.
- **Empfang:** drinnen in 60 % der Wohnungen und 20 % der Läden. Erste Position draußen nach 5 bis 20 s, kurz nach der letzten nach 2 bis 6 s, langsam
  25 bis 55 s. Genauigkeit drinnen 15 bis 40 m, draußen 4 bis 12 m; 3 % der Suchen drinnen beginnen mit einem Sprung von 120 bis 300 m.
- **WLAN und Wecker:** WLAN endet 40 bis 80 m entfernt und fällt 12 bis 25 s später auf. Auto-WLAN verbindet sich 12 s vor bis 30 s nach dem Losfahren.
  Der Wecker kommt bis zu 75 % später als bestellt.
- **Weitere Fälle:** WLAN reißt nachts ab, WLAN verbindet sich alle paar Minuten neu, Ausgangsort unbekannt, Empfänger ohne Tempo, und schlechter
  Empfang im Haus: Positionen und Tempo dort viel schlechter, als sie angeben.

**Bestanden**, wenn 9 von 10 Autofahrten in 65 s beginnen, mit WLAN in 60 s, mit Bluetooth in 10 s, bei langsamem Empfang in 90 s (nach dem Einkaufen in
170 s) und Wege zu Fuß in 130 s; wenn die Hälfte der Starts nirgends mehr als 5 s später kommt als mit der alten Regel; wenn der Empfänger nie länger
läuft als bei „Sparsam“ vorher (Ausnahmen: nachts abreißendes WLAN, ständig neu verbindendes WLAN, weder WLAN noch Empfang) und wenn es höchstens halb
so viele Fehlstarts gibt. Wird ein Wert verfehlt, steht das im Stand, und der Inhaber entscheidet. Die Grenzen stehen je Fall in `Departures.ALL`, und ein
Kerntest prüft sie bei jedem Lauf.

## Texte

| Schlüssel | en | de |
|---|---|---|
| `accuracy_auto` (ersetzt `accuracy_*_auto`) | Automatic recordings begin equally early at every level. | Automatische Aufnahmen beginnen auf jeder Stufe gleich früh. |
| `standby_resting_until` | A short break after the last search, until %1$s at the latest | Kurze Pause nach der letzten Suche, längstens bis %1$s |
| `standby_not_travelling` (ersetzt `standby_not_far`) | In the last search you were not travelling | Bei der letzten Suche warst du nicht unterwegs |
| `standby_doubts` | entfällt | entfällt |

„Längstens“, weil ein Zeichen die Pause beendet (16b); „nicht unterwegs“, weil eine Suche auch woanders enden kann.
In `auto_record_hint` und im README „The first minutes can be missing“ ersetzen durch „The beginning can be missing, usually less than a minute“
(„Der Anfang kann fehlen, meist weniger als eine Minute“).

## Im Emulator ansehen
1. Bewegung auslösen, GPX-Fahrt mit Tempo abspielen: Start nach Sekunden, Benachrichtigung, Aufnahme.
2. Bewegung ohne Ortswechsel: Der Empfänger ist nach Sekunden wieder aus (`dumpsys location`), nach 40 s Pause sucht die nächste Bewegung wieder.
3. Ohne Position (`cmd location providers add-test-provider gps`): Ende nach 35 s, bei anhaltender Bewegung nach 90 s, Seite sagt es.
4. „Stopp“ mitten in der Fahrt: 20 min nichts. Aufnahme von Hand wie vorher. Update über 0.1.3.
5. 200 % Schrift, dunkel, beide Sprachen. `tools/emu.sh log`: keine Koordinaten.

Nicht prüfbar und so melden: der echte Sensor, GPS-Empfang im Auto, falsches Tempo in Gebäuden, Akkuverbrauch in Prozent.

## Fertig wenn
`tools/build.sh test` und `lint` grün, `tools/check_ui.py` nicht gestiegen, Prüfprogramm bestanden, Liste angesehen. `docs/api.md`, `docs/STATUS.md`,
`docs/plan.md` 5.2, `CHANGELOG.md`, `CHANGELOG.de.md`, README, `PRIVACY.md` und `PRIVACY.de.md` (`WAKE_LOCK`). Nicht committen.

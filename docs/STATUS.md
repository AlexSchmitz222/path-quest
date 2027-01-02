<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Stand

**Als Nächstes:** kein Paket offen; der Inhaber entscheidet. Das Review von 16a bis 16c ist fertig und mit 0.1.9 veröffentlicht (Abschnitt „Review von 16a
bis 16c“). Anlass der Pakete: Das automatische Aufnehmen startete zu spät, und der Dauerhinweis „Bereit“ sagte nichts Verlässliches (gemeldet am
30.12.2026). 16a ist mit 0.1.4 veröffentlicht, 16b mit 0.1.7, 16c mit 0.1.8.
0.1.0 bis 0.1.11 sind öffentlich (29.12.2026 bis 02.01.2027, Tags `v…`, Releases mit APK), alle Pakete bis 15 sind abgenommen. Freiwillig und nur durch den Inhaber: Anmeldung bei Google (`docs/steps/15f-developer-console.md`).

| Paket | Inhalt | Stand |
|---|---|---|
| 0a, 3, 4 | Wegedaten, Abgleich, Neuzuordnung | fertig |
| 0b | Gerüst, Karte mit Zoomgrenze, Werkzeuge | fertig |
| 0c | Schienen als vierte Wegart, „Bahn“ als vierte Fortbewegungsart | fertig |
| 1 | Strecken | fertig |
| 2 | GPX | fertig |
| 5 | Fortschritt, Plaketten, Ränge | fertig |
| 6 | Speicher | fertig |
| 6b | Wachsende Karte, Kartenleuchten | fertig |
| – | Anleitungen für 6c bis 14, Abgleich über mehrere Kreise (`Collector`) | fertig |
| 6c | Kleine Korrekturen an Karte, Leuchten, Fortschritt und Speicher | fertig |
| 6d | Gesammelte Wege und Strecken auf dem Gerät gepackt (Gzip) | fertig |
| 7a | Wegedaten laden und verwalten, Zählen (`core/`) | fertig |
| 7b | Seite „Regionen“, automatisch laden | fertig |
| 8 | Karte mit Wegen, Lücken, Entfernen, Standort (Effort high) | fertig |
| 9 | Strecken, GPX-Import und -Export | fertig |
| 10 | Aufnahme (Effort high) | fertig |
| – | Review von 10 mit **Opus**: Dienst, Rechte, Datenschutz, Akku; Befunde behoben | fertig |
| 11 | Seite „Aufnehmen“, Zusammenfassung, Kachel | fertig |
| 11a | Umbenannt in „Path Quest“, auch der Projektordner; `route-quest` und `route-atlas` sind nur noch Links darauf | fertig |
| – | Offene Punkte aus 11 und Speicherfehler, mit **Opus**; Ergebnis im Abschnitt unten | fertig |
| 11b | Automatisch aufnehmen: Regeln und Fortbewegungsart (`core/`), mit **Opus**, Effort high | fertig |
| 11c | Automatisch aufnehmen: Dienst, Rechte, Schalter (Effort high) | fertig |
| – | Review von 11c mit **Opus**: Dienst, Rechte, Datenschutz, Akku, offene Punkte aus 11b; Ergebnis in den Abschnitten unten | fertig |
| 12 | Seite „Fortschritt“, Gebiete, Plakettenheft, Rang | fertig |
| 12b | Bild teilen, Widget | fertig |
| 13 | Einstellungen, Import & Export, Lizenzen, Neuigkeiten | fertig |
| 13b | Absturzberichte | fertig |
| 13c | Einführung, „Neu in dieser Version“ | fertig |
| – | Großes Review von 12 bis 13c mit **Opus** (Paket 14, Teil 0); Befunde behoben, Ergebnis im Abschnitt unten | fertig |
| 14 | Abschlussprüfung | fertig |
| – | Review vor dem Release mit **Opus**: Dienst, Rechte, Datenschutz, Speicher; Befunde behoben, Ergebnis im Abschnitt unten | fertig |
| – | Wegedaten für ganz Deutschland gebaut und geprüft (Stand 27.12.2026), im Repo `path-quest-roads` veröffentlicht (Release `DE-2026-12-27`) | fertig |
| – | Namen geprüft: Deutsch jetzt „Wegeatlas“ statt „Streckensammler“, Englisch bleibt „Path Quest“ | fertig |
| 15 | Qualität nach dem Vergleich mit Plate Quest: alle Teile abgenommen | fertig |
| – | Fehlenden Weg auf der Karte als gesammelt markieren; Ergebnis im Abschnitt unten | fertig |
| – | Kopfzeile und weniger Knöpfe auf der Karte; Ergebnis unter „Karte: was gilt“ | fertig |
| – | Version 0.1.0 veröffentlicht und danach im Emulator geprüft; Ergebnis unter „Release 0.1.0“ | fertig |
| 16a | Automatisch aufnehmen: neue Startregel und Prüfprogramm, mit **Opus**, Effort high; Ergebnis unter „Neue Startregel“ | fertig |
| – | Aufnahmen sind ohne Bestätigung gesammelt, hellerer Rasen auf der Rangkarte (Wünsche des Inhabers); Ergebnis unter „Letzte Aufnahme“ | fertig |
| – | Fehler behoben: „Wegedaten automatisch laden“ holt wartende Fahrten auch nach einem Fehlversuch nach; Ergebnis im Abschnitt unten | fertig |
| 16b | Automatisch aufnehmen: Zeichen (WLAN, Bluetooth, Ladegerät), Anfang ergänzen, Selbstprüfung, mit **Opus**, Effort high; Ergebnis unter „Zeichen und Verlässlichkeit“ | fertig |
| 16c | Automatik: leise, ausblendbare Benachrichtigung, Meldungen bei Störungen, Seite „Automatik“, mit **Opus**; Ergebnis unter „Automatik: Benachrichtigung und Seite“ | fertig |
| – | Frühere Ränge noch einmal abspielen (Wunsch des Inhabers); Ergebnis unter „Frühere Ränge“ | fertig |
| – | Review von 16a bis 16c mit **Opus**: Dienst, Rechte, Datenschutz, Akku; Befunde behoben, Ergebnis im Abschnitt unten | fertig |
| – | Neue allgemeine Regeln vom 01.01.2027 abgeglichen: Anleitung „So benutzt du die App“ gebaut, Code- und Security-Review dazu, Befunde behoben; Ergebnis unter „Anleitung“ | fertig, mit 0.1.10 veröffentlicht |
| – | Offene Punkte vom 02.01.2027: leere Karte beim Sprung, neuere Bibliotheken, TalkBack auf Deutsch; Ergebnis unter „Karte: Fahrt zum Ziel“ | fertig, mit 0.1.11 veröffentlicht |

Nach jedem Paket: Zeile hier ändern, oben das nächste eintragen, dann `/clear`.

## Aufnahme: was nach dem Review gilt
- **Bündelung:** Der Emulator liefert gebündelt keine Position oder nur ein erstes Bündel (Android 14 und 17). `Batching` meldet deshalb
  nach 90 s Stille ohne Bündelung neu an, nach einem ersten Bündel nach 5 min, und zwar für den Rest der Aufnahme. Der Wecker kommt
  später als bestellt (im Emulator nach 157 statt 90 s). Der Wechsel nach 5 min ist im Emulator gesehen (Android 14), auf einem Handy
  nicht.
- **Ende nach 2 h** zählt ab der letzten Position, die Bewegung zeigt; der Bewegungssensor weckt nur. Auch eine Fahrt ganz ohne
  Empfang endet deshalb nach 2 h, obwohl `recording_ended` von fehlender Bewegung spricht.
- **Ohne Bewegungssensor**, oder wenn er sich nicht einschalten lässt, gibt es keine Pause (nichts könnte sie beenden).
- **Strecken speichern** nur über `app.saveTracks(on)` ändern: Ausschalten gilt sofort, Einschalten ab der nächsten Aufnahme.

## Automatisch aufnehmen: was gilt (11c)
- **Ein Dienst** für Bereitschaft, Suche und Aufnahme (`RecordingService`). Alles läuft über `stand()`: Schalter an und nichts fehlt
  (`autoAllowed`) → Bereitschaft, sonst kein Dienst. Gestellt beim Einschalten, beim Öffnen der App, nach Neustart, Update und
  wenn Android den Dienst neu startet.
- **Ausschalten** beendet eine laufende automatische Aufnahme sofort (sie bleibt als „letzte Aufnahme“); eine von Hand läuft weiter.
- **Unterbrochene automatische** Aufnahmen beendet `finishInterrupted` immer, auch beim Öffnen der App.
- **Wegedaten** lädt die App nur noch, wenn sie nach einer Aufnahme sichtbar ist (`MainScreen`), auch nach einer von Hand.
- **Gesperrter Kanal** `recording_started`: Die Bereitschaft endet erst beim nächsten Auslösen oder Öffnen.
- **Leise Benachrichtigung:** neu seit 16c, siehe unten. Nach 20 min Ruhe wechselt sie durch einen Wecker, der bis zu 15 min später kommt; der Text
  stimmt trotzdem.
- **„Verwerfen“** in der Benachrichtigung löscht direkt (`RecordingSession.discard`), ohne vorher abzuschließen.
- **Bewegungssensor:** neu gestellt schon in `onTrigger` und in `finish`, nicht erst im Faden des Dienstes; das Gerät könnte dazwischen
  einschlafen.
- **Suche:** Auch ein Auslösen kann sie beenden; dann muss der Empfänger aus (`follow`).
- **Meldungen auf der Seite** gibt es für automatische Aufnahmen nur, wenn man sie in der App stoppt.
- **Im Review so belassen** und dem Inhaber genannt: Ausschalten beendet eine automatische Aufnahme sofort; die Sperre nach „Stopp“ steht nur im
  Speicher; Speicherfehler melden sich bei jedem Versuch wieder; ein Auto genau auf Straßenbahngleisen gilt als Bahn; beim Umstieg
  fehlen rund 50 m; die Art einer gespeicherten Strecke lässt sich (noch) nicht ändern.
- **Offene Art:** Ohne Wegedaten bleibt sie bei schnellen Teilen offen; die gespeicherte Strecke trägt dann „Auto“, auch wenn der
  spätere Abgleich „Bahn“ ergibt. Das Wegstück beim Umsteigen kann fehlen (rund 50 m).
- **Emulator:** kein Bewegungssensor. Der Debug-Build tut so (`hasMotionSensor`); auslösen mit `tools/emu.sh move` oder
  „Pretend to move“ in der Design-Galerie.

## Neue Startregel (16a, 30.12.2026)
- **Gemeldet vom Inhaber** (0.1.3): startet auf jeder Stufe viel zu spät. **Ursache bestätigt** an der Seite „Aufnehmen“ auf dem Handy des Inhabers: Der Sensor
  arbeitet, aber nach jeder vergeblichen Suche ruhte die App 2 bis 5 min, und danach zählte nur Bewegung, die anhält.
- **Regel mit allen Schwellen:** `docs/steps/16a-start-rule.md`. Kurz: Eine Suche endet nach Sekunden, wenn die Positionen denselben Ort zeigen, dann 40 s
  Pause. Fahrten zählen ab 11 km/h, Wege zu Fuß ab 100 m. Die Stufe der Genauigkeit ändert daran nichts mehr. WLAN und Bluetooth schließt 16b an.
- **Simuliert** mit angenommenen Werten, **keine Messung am Handy**: `./gradlew -q :core:autoStartReport -PreportArgs="4000 42"`. Je Fall: Die Hälfte / 9 von 10
  Aufnahmen beginnen so lange nach dem Aufbruch; Minuten Empfänger je Stunde davor.

  | | bis 0.1.3, „Sparsam“ | 16a | mit den Zeichen aus 16b |
  |---|---|---|---|
  | Auto vor der Tür, WLAN zu Hause | 50 / 194 s, 13,0 min | 23 / 55 s, 6,0 min | 36 / 58 s, 2,8 min |
  | dasselbe, Auto verbindet sich per Bluetooth | 50 / 194 s, 13,0 min | 23 / 55 s, 6,0 min | 5 / 7 s, 2,8 min |
  | Auto an der Straße, kein WLAN | 20 / 149 s, 13,0 min | 4 / 29 s, 6,0 min | 4 / 29 s, 6,0 min |
  | Einkaufen, dann weiter mit dem Auto | 40 / 258 s, 30,2 min | 5 / 37 s, 23,4 min | 5 / 37 s, 23,4 min |
  | zu Fuß, WLAN zu Hause | 148 / 254 s, 13,0 min | 88 / 105 s, 6,0 min | 91 / 106 s, 2,8 min |
  | langsamer Empfang, Auto vor der Tür, WLAN | 77 / 239 s, 10,4 min | 45 / 170 s, 9,4 min | 67 / 89 s, 4,5 min |
  | langsamer Empfang, Einkaufen | 71 / 301 s, 28,2 min | 5 / 148 s, 26,3 min | 5 / 148 s, 26,3 min |
  | Sensor meldet je Bewegung nur einmal, Auto | 13 % fehlen, 16,8 min | 5 / 33 s, 6,8 min | 5 / 33 s, 6,8 min |
  | Sensor schweigt, WLAN zu Hause | 95 % fehlen, 13,0 min | 97 % fehlen, 6,0 min | 39 / 62 s, 2,8 min |
  | 8 h unruhig: WLAN / nur Empfang / keins von beiden | 7,0 / 7,9 / 5,5 min | 4,9 / 3,1 / 7,6 min | 1,6 / 3,1 / 7,6 min |

  Die alte Stufe „Genau“ half kaum: vor der Tür die Hälfte nach 17 s, aber 9 von 10 erst nach 241 s, bei 18,6 min Empfänger je Stunde.
  Fehlstarts vor dem Aufbruch: bis 0.1.3 5 % je Abend, bei schlechtem Empfang 11 %, an langen Tagen bis 66 %; jetzt höchstens 0,3 %.
- **Ein Ziel verfehlt:** Schweigt der Sensor ganz, beginnen 9 von 10 nach 62 statt 60 s, und das erst mit 16b. **Mehr Empfänger als bisher** braucht nur eine
  Wohnung ohne WLAN und Empfang, in der man ständig kurz aufsteht (5,5 → 7,6 min je Stunde), mit 16b auch ein WLAN, das ständig abreißt.
- **Die Grenzen hält ein Kerntest fest:** `AutoStartTest` rechnet jeden Fall aus `Departures.ALL` mit 1000 Abfahrten nach. Wer eine Schwelle ändert, sieht dort, was es kostet.
- **Im Dienst:** gesucht wird jede Sekunde. Das Wakelock `PathQuest:search` hält das Handy vom Auslösen bis zum Ende der Suche wach, längstens 200 s; ein `Handler`
  beendet die Suche auf die Sekunde, der Wecker ist nur der Rückfall. Er steht auch am Ende einer Pause, wenn eine Bewegung wartet, und nach „Stopp“.
  Ausgangsort, Tempo und die Positionen einer Suche stehen nur im Arbeitsspeicher.
- **Im Emulator gesehen** (vorgetäuschter Sensor, Android 14 und 17):
  - Update über 0.1.3, frische Installation mit Einführung und allen Rechten, Neustart: Die Bereitschaft ist danach von selbst da.
  - Suche am selben Ort: Empfänger nach rund 5 s aus, dann Pause und genau eine Nachsuche; auch bei dunklem Bildschirm im tiefen Ruhezustand.
  - Ohne Empfang: Ende nach genau 35 s, bei anhaltender Bewegung nach 90 s. Das Wakelock hält genau so lange. Meldet der Empfänger am selben Fleck 31 km/h: keine
    Aufnahme, Ende nach genau 180 s.
  - Autofahrt kurz nach einer vergeblichen Suche: Aufnahme 5 s nach der Bewegungsmeldung. Zu Fuß mit 1,4 m/s nach 88 s, wie simuliert.
  - „Stopp“ mitten in der Fahrt: 20 min lang trotz Bewegung keine Suche. Der Wecker beendete die Pause 3 min danach von selbst, die nächste Bewegung löste
    sofort eine Suche aus. Aufnahme von Hand wie vorher.
  - Ausschalten lässt keinen Dienst, keinen Wecker und kein Wakelock zurück. 200 % Schrift, dunkel, beide Sprachen. Keine Koordinaten im Log.
- **Nicht geprüft:** der echte Sensor, GPS im Auto, falsches Tempo in Gebäuden, Akkuverbrauch in Prozent.

## Zeichen und Verlässlichkeit (16b, 31.12.2026)
- **Zeichen** (`LeavingSigns`): WLAN seit 10 s weg, Bluetooth-Audio oder Ladekabel neu verbunden. Die App erfährt nur, dass es eine Verbindung gibt. Die 10 s zählt ein
  eigenes Wakelock `PathQuest:wifi`, sonst schliefe das Handy dabei ein.
- **Anfang ergänzen** (`Departure.points`): **anders als geplant** nicht bis 750 m, sondern bis 500 m ab 24 km/h, bis 250 m ab 11 km/h, sonst bis 150 m. Mit 750 m wären
  überall mehr als 1 Prozentpunkt zusätzlich falsch; Messung in `docs/plan.md` 5.2. Zwei geplante Zeitgrenzen entfallen: Mehr als 188 s werden es nie (150 m mit 0,8 m/s, seit dem Review auch im Stehen), und „nicht vor der
  letzten Suche“ ergäbe unmögliche Geschwindigkeiten, die der Abgleich wegwirft.
- **Simuliert** (1000 Abfahrten je Fall): Am Anfang fehlen in der Hälfte der Fälle / in 9 von 10 höchstens so viele Meter:

  | | ohne Ergänzung | mit |
  |---|---|---|
  | Auto vor der Tür, WLAN zu Hause | 263 / 358 | 10 / 21 |
  | Auto an der Straße, kein WLAN | 34 / 177 | 13 / 30 |
  | zu Fuß, WLAN zu Hause | 89 / 118 | 10 / 20 |
  | langsamer Empfang, Auto vor der Tür, WLAN | 465 / 703 | 341 / 703 |

- **Bereit oder nicht** (`Readiness`, `RecordingState.checked`): geprüft beim Einrichten, bei jedem Auslösen und etwa alle 30 min durch `StandbyReceiver`. Es zählt nur eine
  Antwort der Bereitschaft selbst. Bleibt sie 20 s aus, beendet die App ihren eigenen Prozess, und Android startet den Dienst neu; ihn aus dem Hintergrund selbst neu
  zu starten, verbietet Android ab 12. Zu sehen ist das seit 16c.
- **Dabei gefunden, auch in 0.1.6:** Ist der Standort aus, verweigert Android im Hintergrund `startForeground`. Endete in dieser Zeit eine Aufnahme, oder kam der Wecker nach
  einer Suche oder Pause, endete die Bereitschaft ganz und kam erst beim Öffnen der App wieder. Jetzt läuft der Dienst unter seiner bisherigen Benachrichtigung weiter
  (`foregroundId`).
- **Bleibt so:** Startet das Gerät neu oder wird die App aktualisiert, **während** der Standort aus ist, kommt die Bereitschaft erst beim nächsten Öffnen. Ebenso, wenn Android die
  App ganz beendet hat. Beides meldet seit 16c eine Benachrichtigung.
- **Im Emulator gesehen** (Android 14, die Kernfälle auch auf 10 und 17):
  - Im WLAN wächst die Pause (40 s, dann 2 min). WLAN aus mitten in der Pause: Suche nach 10 s; ist es wieder da, endet sie. Ladekabel und Auto (`audio`): Suche sofort,
    im WLAN nur nach einer Bewegung.
  - Fahrt, deren erste 300 m fehlen: Die Karte zeigt das ergänzte Stück auf den richtigen Straßen.
  - Jeder Zustand einmal; beendete App, abgestürzter und blockierter Prozess, Neustart, Update, auch mit ausgeschaltetem Standort. Eine weggewischte Benachrichtigung bleibt
    nach der Selbstprüfung weg.
  - Ausschalten lässt keinen Dienst, keinen Wecker, kein Wakelock und keine Anmeldung zurück. Neue Texte in beiden Sprachen, Deutsch auch dunkel mit 200 %. Keine Koordinaten im Log.
- **Nur durch Tests geprüft:** die Pausen von 5 und 15 min.
- **Nicht geprüft:** echtes Auto-Bluetooth und Auto-WLAN (auch, ob Android ein WLAN ohne Internet jeder App meldet), der echte Sensor, Hersteller, die Dienste beenden,
  Akkuverbrauch in Prozent, TalkBack.

## Automatik: Benachrichtigung und Seite (16c, 01.01.2027)
- **Leiser Hinweis** (Kanal `standby`, `StandbyNotices.kt`): „Automatik an“, darunter wann zuletzt eine Aufnahme begann; „Automatik macht Pause bis …“; „Automatik pausiert“, solange eine
  Störung gemeldet ist. Nicht auf dem Sperrbildschirm. Er wird nur mit neuem Inhalt geschickt, deshalb bleibt ein weggewischter weg, auch ohne `setDeleteIntent`. Wegwischen geht erst
  ab Android 14, Ausblenden überall.
- **Störungen** (Kanal `standby_problem`, ohne Ton): jede einmal, auch über einen Neustart der App hinweg (`told_problem` in den Einstellungen, nur der Name der Störung). Nicht, solange die App
  offen ist. Standort aus meldet sich erst bei einer Bewegung oder einem Zeichen, der Energiesparmodus außerdem nur bei dunklem Bildschirm.
- **Seite „Automatik“** (`AutomaticPage`): Zustand, vier Voraussetzungen mit „Beheben“, „Heute“ (`StandbyLog`, nur im Arbeitsspeicher), Benachrichtigung, Akku im Hintergrund.
- **Selbst gefunden und behoben:** Schaltete man den Standort ein, blieb die Meldung in 1 von 4 Versuchen stehen. `MODE_CHANGED_ACTION` kann kommen, bevor Android den
  Empfänger umgestellt hat. Jetzt zählt `PROVIDERS_CHANGED_ACTION`; danach 8 von 8 auf Android 14, 3 von 3 auf Android 10, 1 von 1 auf Android 17.
- **Im Emulator gesehen** (Android 14, Debug-Bau):
  - Standort aus, Energiesparmodus, Berechtigung entzogen, App beendet (`cmd activity stop-app`): je genau eine Meldung, „Beheben“ oder Tippen führt ans Ziel, danach ist sie weg.
  - Weggewischt und ausgeblendet: bleibt weg, eine Fahrt startet trotzdem eine Aufnahme. „Wieder zeigen“ bringt den Hinweis sofort zurück. Nichts auf dem Sperrbildschirm.
  - Seite leer, nach Suchen, nach Start durch „WLAN weg“, in der Pause, bei Störungen. Update, Neustart, 200 % Schrift, dunkel, beide Sprachen.
  - Android 17 mit frischer Installation und Android 10 mit Update von 0.1.0: Einschalten, Standort aus und an; auf 17 auch Seite, Wegwischen und „Ausblenden“.
- **Achtung bei Prüfungen:** Liegt ein Knopf ganz unten (y über 2315 bei 2400), löst `tap` die Wischgeste aus, und die geöffnete Seite verschwindet wieder. Vorher scrollen.
- **Nicht geprüft:** `NO_SENSOR` (im Emulator nicht herstellbar), Hersteller, die Dienste beenden, TalkBack anhören, der echte Sensor, „Zuletzt gestartet“ im Hinweis nach Ende der Pause.

## Review von 16a bis 16c (01.01.2027)
Gelesen: alle Dateien der drei Pakete samt Manifest, Einstellungen und Einführung. 1 bis 4 und 7 sind vor der Korrektur nachgestellt, 5 und 6 im Code gefunden.

| | Befund | jetzt |
|---|---|---|
| 1 | Wer nach einem Update „Willkommen in Version …“ mit der Home-Taste verließ, hatte **kein automatisches Aufnehmen mehr**: kein Dienst, kein Wecker, keine Meldung, bis zum nächsten Öffnen samt „Los geht’s“ | Nur die erste Einführung hält die Bereitschaft auf (`autoWanted`) |
| 2 | Android entfernt beim Update der App auch ihre Störungsmeldung, sie galt aber weiter als gesagt und kam nie wieder | wird danach neu gemeldet |
| 3 | Stand man beim Start einer Aufnahme zu Fuß gerade still, lag der ergänzte Anfang unendlich weit in der Vergangenheit: falsche Uhrzeit und Dauer | gerechnet wird mit mindestens 0,8 m/s |
| 4 | Ein Ladekabel mit Wackelkontakt verlängerte eine Suche ohne Ende; zugesagt sind 3 min | Ende nach 3 min |
| 5 | Schaltet der Energiesparmodus den Standort bei dunklem Bildschirm ab, suchte die App bei jeder Bewegung trotzdem, 35 bis 90 s lang mit Wakelock | keine Suche, bis der Bildschirm an ist |
| 6 | Begann in dem Augenblick, in dem eine Aufnahme endet, schon die nächste Suche, lief sie ohne Wakelock | behält es |
| 7 | Ist eine gespeicherte Datei beschädigt, beendete die Selbstprüfung den Prozess alle 30 min, ohne dass es half | bleibt; die App sagt beim Öffnen, was los ist |

- **In Ordnung:** Berechtigungen und `exported`, `PendingIntent`s, keine Namen von WLAN oder Bluetooth-Geräten, keine Orte in Log und Fehlern, „Heute“ nur im Arbeitsspeicher, Sperrbildschirm,
  Wakelocks mit Zeitgrenze, An- und Abmelden der Zeichen.
- **Seit 0.1.10 behoben:** Beginnt eine Fahrt, während „Willkommen in Version …“ noch offen ist, zeigt die App beim Öffnen die Aufnahme; die Seite kommt später (Abschnitt „Anleitung“).
- **Geprüft:** 3 und 4 mit neuen Kerntests; 1, 2, 5 und 7 im Emulator auf Android 14, 1 und 2 auch auf Android 10. Dazu eine Fahrt bei offener Update-Seite (wird aufgenommen) und die erste
  Einführung mit schon eingeschalteter Automatik (keine Bereitschaft, keine Meldung, auch nicht nach einem Update).
- **Nicht geprüft:** 6 (ein Augenblick, der sich im Emulator nicht treffen lässt), Android 17 mit den Korrekturen, der echte Sensor, Akkuverbrauch in Prozent.

## Frühere Ränge (01.01.2027)
- **Wunsch des Inhabers:** Töne und Animationen früherer Ränge noch einmal abspielen; bisher ging nur der eigene. Zwei Knöpfe zum Blättern unter der Karte hat er
  verworfen, bevor sie veröffentlicht waren: Die Wahrzeichen selbst sollen antippbar sein.
- **Karte des Rangs:** Ein Tipp auf ein früheres Wahrzeichen spielt dessen Szene mit Ton, manchmal mit dem seltenen Gast. Die Kamera fährt hin und danach zurück, denn auf der letzten
  Karte ist das Haus nur 8 dp groß. Überall sonst spielt ein Tipp wie bisher die Szene des eigenen Rangs.
- **Trefferflächen** (`RankMap.place`, mit Tests): das nächste Wahrzeichen bis 24 dp daneben. TalkBack findet sie als Aktionen der Karte („Abspielen: Haus“).
- **Ohne Animationen** bleibt die Kamera stehen; es gibt das Standbild und den Ton.
- **Im Emulator gesehen** (Android 14, dunkel): alle Wahrzeichen des fünften Rangs, freie Stelle, Haus und Schiff auf dem letzten Rang, schneller Wechsel zwischen zwei Wahrzeichen. Dass Ton läuft,
  zeigt `dumpsys audio`; **angehört** hat ihn niemand. **Nicht geprüft:** TalkBack, ausgeschaltete Animationen.

## Wegedaten nachträglich automatisch laden (31.12.2026)
- **Gemeldet vom Inhaber** (0.1.5): Wer „Wegedaten automatisch laden“ erst später einschaltet, dessen Fahrten werden nicht zugeordnet. Mit Netz ging es; **nachgestellt**
  ist der Fall mit einem Fehlversuch ohne Netz: Danach lud die App nichts mehr von selbst, bis ihr Prozess endete, mit automatischem Aufnehmen also fast nie. Ob es beim
  Inhaber genau das war, ist nicht belegt.
- **Regel** (`AutomaticLoads`): Jeder Kreis wird je Anlass einmal versucht. Anlässe sind Öffnen, Einschalten, Import und Ende einer Aufnahme. Nach dem Laden sieht die App
  nach, ob ein Nachbarkreis nachrückt (selten: in 180 simulierten Autofahrten nie).
- **Unverändert:** nichts von selbst während einer Aufnahme und nichts im Hintergrund. Wartende Punkte gibt es höchstens 30 Tage lang, ältere lassen sich nicht nachholen.
- **Unter dem Schalter** in den Einstellungen steht jetzt, was fehlt oder gescheitert ist (`MissingRoads`), während einer Aufnahme auch, dass sie erst danach lädt.
- **Angesehen** auf Android 14, Debug-Bau, alles im selben Prozess: Einschalten ohne Netz, dann mit Netz neu geöffnet; Einschalten mit nachrückendem Kreis; laufende Aufnahme
  mit wartender Fahrt, geladen nach „Stopp“; 200 % Schrift, dunkel. **Nicht angesehen:** Englisch, TalkBack, Android 17 mit der neuen Regel.

## Letzte Aufnahme: sofort gesammelt (30.12.2026)
Der Inhaber will nicht mehr mit „Behalten“ bestätigen. Das ersetzt die Regel aus den Paketen 6, 10 und 11.
- **Regel:** Eine Aufnahme zählt überall, sobald sie endet: Karte, Zahlen, Rang, Plaketten, Widget, Backup. Verwerfen geht, bis die nächste beginnt,
  höchstens 24 Stunden lang, und nimmt auch die Plaketten zurück, die nur mit ihr erreicht waren. Ein Backup macht sie wie bisher sofort endgültig.
- **Speicher:** Sie liegt so lange weiter in `pending.json`, und `RoadBook` zählt sie zum Rest dazu. Zwei neue Felder dürfen fehlen: `stickers` (fehlt es, hat noch
  niemand gesagt, was sie brachte) und `done` (Zahlen ihrer Kreise samt dem Rest). Ohne `done` läse jeder Start ihre Wegedaten: im Emulator 1 s bei 15 Kreisen
  statt 0,2 s, so viel wie ganz ohne letzte Aufnahme.
- **Gemeldet wird einmal**, durch `RoadBook.open`: von Hand gestoppt sofort, nach einer automatischen Aufnahme beim nächsten Öffnen. Was vorher im Hintergrund
  etwas ändert, rechnet ohne sie (`told()`), sonst ginge die Meldung verloren.
- **Seite „Aufnehmen“:** Das Ergebnis ist einmal aufgeklappt (`justRecorded`), danach eine Zeile (`FoldRow`), sonst schöbe es „Aufnahme starten“ bis zu 24 Stunden
  lang aus dem Bild. Fehlen Wegedaten, bleibt es aufgeklappt.
- **Angesehen** auf Android 14, Debug-Bau: Update über 0.1.4 mit unbeantworteter Aufnahme, Aufnahme von Hand, automatische bei geschlossener App (das Widget zählt
  gleich mit), Verwerfen, Fahrt ohne neue Wege, GPX aus einer anderen App während und nach einer Aufnahme; 360 × 640 dp, 200 % Schrift, dunkel, beide Sprachen.
- **Nicht geprüft:** TalkBack auf der neuen Zeile (sie sagt „eingeklappt“ oder „ausgeklappt“ wie die auf der Seite „Gebiete“).

## Nach dem ersten Release: automatische Aufnahme startete nie (29.12.2026)
- **Gemeldet vom Inhaber** (0.1.0): zeigt von Anfang an „Bereit“, startet aber nie. **Ursache nicht bewiesen.** Belegt ist: Wer sich nie 200 m
  weit entfernte, etwa einmal um den Block, wurde nach der alten Regel nie aufgenommen. „Bereit“ stand auch da, wenn die App ruhte, der Standort
  aus war oder der Sensor sich nicht einschalten ließ. Startregel und Zahlen von damals sind durch 16a ersetzt.
- **Nach „Stopp“** endet die Ruhe nach 20 min; Bewegung verlängert sie nicht.
- **Seite „Automatik“** (bis 16c auf „Aufnehmen“) zeigt Zustand, letzte Bewegung und letzte Suche, nur aus dem Arbeitsspeicher. **Bleibt es dort bei „hat noch
  nichts bemerkt“**, schweigt der Sensor des Geräts; dann hilft keine Startregel, und es braucht einen zweiten Auslöser (16b).
- **Abstand der Positionen** (`Pace`): Auto und Bahn rund 75 m, am Ladegerät 40 m, nie seltener als die Stufe, höchstens alle 2 s. Zu Fuß und mit dem
  Rad unverändert, denn dort zählt „öfter“ nur das Zittern des Empfangs als Strecke. Zahlen in `docs/plan.md` 5.2. Im Emulator gesehen
  (Android 17): 10 → 5 → 3 s bei 30 und 60 km/h, 2 s am Ladegerät.

## Hintergrundverbrauch (29.12.2026)
- **Wunsch des Inhabers:** Es geht um den Verbrauch im Hintergrund. Einen Anteil in Prozent verrät Android keiner App, und seine GPS-Zeit
  (`UidHealthStats`) trennt Suchen nicht von Aufnahmen. Deshalb zählt die App selbst: `AutoStart(searched)` meldet jede Suche, `SearchUse` behält
  die Summen von zwei Tagen (`search_use`). Eine Suche zählt zu dem Tag, an dem sie endet. Aufnahmen zählen nicht mit.
- **Die Regel von damals** (nach vergeblichen Suchen zählt nur eine Bewegung, die anhält, je nach Stufe) sparte Akku, kostete aber am Beginn Minuten. 16a hat sie
  ersetzt und braucht zu Hause trotzdem weniger Empfänger.

## Was seit dem Ansehen von 11 gilt
- **Start von außen:** Nur der nicht exportierte `activity-alias` `.StartRecording` startet eine Aufnahme (Kachel, Verknüpfung);
  `AppActivity` prüft den Namen des Eintrags, nicht die Aktion. Andere Apps können nur eine Seite öffnen.
- **„Auf der Karte ansehen“:** Passt die Fahrt bei Zoom 10 nicht auf den Bildschirm, fährt die Karte zum Punkt auf einem
  gesammelten Weg, der der Mitte am nächsten liegt (`MapTarget`).
- **Zu kurz** ist auch, wer ohne Wegedaten unter 100 m kam und sich dabei nie 40 m vom ersten Punkt entfernte.
- **Speicherfehler:** `StorageDialog` nennt den echten Grund und was hilft; die Meldung des Systems steht nur im Log, ohne Pfad.
  „Nicht genug Speicher“ steht nur noch da, wenn der Speicher wirklich voll ist, auch beim Laden von Wegedaten.
- **Schreibfehler mitten in einer Änderung:** `FailedWriteTest` lässt jeden einzelnen Schreibvorgang scheitern. Nach einem zweiten
  Versuch und dem nächsten Öffnen stimmt alles. Ausnahme: Scheitert die Übernahme der letzten Aufnahme, wenn die nächste
  beginnt oder 24 Stunden vorbei sind, und wählt man danach „Verwerfen“, bleiben die schon übernommenen Wege gesammelt.

**Vom Inhaber so entschieden (27.12.2026):** Ein Absturz in den ersten 5 Minuten verliert die ganze Aufnahme, später höchstens die
letzten 5 Minuten (`docs/steps/10-recording.md`). Dasselbe gilt, wenn der Speicher beim Stoppen voll ist. Das bleibt so.

## Fortschritt: was gilt (12)
- **`app.overview`** wird erst mit der ersten Seite gelesen, nicht mit dem Prozess (Dienst, Widget): 12b muss das für das Widget selbst
  anstoßen. Auch Karte und Kreiskarte lesen jetzt dort.
- **„Noch nichts gesammelt“** heißt: weder Wege noch Aufnahmen. Mit Aufnahmen ohne Wegedaten stehen die Zahlen schon da.
- **Leere Gebiete** (kein Index, nichts gesammelt) zeigen `progress_empty` statt einer leeren Seite.
- **Plaketten** für Nacht und Grenze (nur eine Stufe) sind gold.
- **Serie aus:** ihre Plaketten fehlen auch in Dialog, Zusammenfassung und Konfetti; vergeben werden sie trotzdem.

## Einstellungen: was gilt (13)
- **Neue Einstellung:** Jede `stored`-Eigenschaft wird von `reset()` erfasst; wer bleiben soll, bekommt `reset = false`.
- **Genauigkeit** merkt sich `RecordingService` beim Start der Aufnahme.
- **Beschädigte Datei:** `DamagedDialog` in `MainScreen`; „Beiseitelegen“ benennt in `<Name>.damaged` um, gelöscht wird nichts.
- **Update-Prüfung:** `lookForUpdate()` bei jedem Öffnen und beim Einschalten, nur wenn eingeschaltet; nach einer Antwort von GitHub eine Stunde Ruhe
  (`UpdateTiming`), eine gescheiterte Anfrage zählt nicht. „Ausblenden“ gilt für diese Version bis zum nächsten Start des Prozesses, nur auf der Karte.
  Standardmäßig **an**, wie in Plate Quest (Wunsch des Inhabers), aber erst, wenn die Einführung den Schalter gezeigt hat (`updateOffered`); eine
  eigene Wahl bleibt. Bestehende Installationen sehen die Seite nach dem Update (`IntroStep.UPDATES` seit „0.1.2“).
  **Im Emulator gesehen** (Android 17, 29.12.2026, nachgestellter Server, Ruhe auf 40 s gekürzt): Update von 0.1.1 mit laufender Bereitschaft,
  gescheiterte Anfrage, Wiederöffnen ohne Neustart des Prozesses, „Überspringen“, eigenes „Aus“, Zurücksetzen, 200 % Schrift.

## Absturzberichte: was gilt (13b)
- **`CrashLog.mark`** nur mit festen englischen Wörtern; neue Stellen nennen nie Daten des Nutzers.
- **Senden** (melden, teilen, kopieren) nur `forSending()`: ohne Meldungen der Ausnahmen, Zeit auf den Tag (UTC) gerundet.
- **Release:** `app/proguard-rules.pro` behält Klassennamen und Zeilennummern, sonst wären Berichte unlesbar.

## Einführung: was gilt (13c)
- **`app.intro`** gesetzt heißt: keine Bereitschaft (`autoAllowed`), kein automatisches Laden, keine Update-Prüfung. Entschieden wird erst,
  wenn die App nach vorn kommt, damit Neustart und Update die Bereitschaft weiter stellen. Läuft dann eine Aufnahme (oder wartet bei „Neu in
  dieser Version“ eine unterbrochene), entscheidet das nächste Mal, auch im selben Prozess.
- **Neue Seite** nach einem Update: in `IntroStep` mit `since` eintragen. So erscheinen auch neue Einstellungen, alle einer Version auf einer Seite.
  Seit 0.1.0 kam keine dazu; nur „Nach Updates suchen“ hat einen anderen Standard und ihre Seite (`UPDATES`).

## Anleitung: was gilt
- **`app.howToOpen`:** einmal nach der ersten Einführung, auch wenn diese übersprungen wurde. `howToPending` bleibt gespeichert, bis sie gesehen
  oder übersprungen ist; wer die App mittendrin schließt, sieht sie beim nächsten Start. Nach einem Update kommt sie nicht von selbst, sie
  steht unter Einstellungen, „Hilfe“.
- **Vorrang** haben eine laufende oder unterbrochene Aufnahme und alles, wofür die App geöffnet wurde (Kachel, Verknüpfung, Benachrichtigung,
  GPX-Dateien), auch vor den Seiten nach einem Update und der wiederholten Einführung. Nur die erste Einführung geht vor, denn sie fragt, was die
  App darf. `AppActivity` zeigt dann die App, `putOffIntro()` stellt die Seiten zurück: Sie gelten nicht als gesehen und kommen, wenn die App
  neu geöffnet wird (`openedAnew()`), nicht beim Drehen oder Zurückkehren. Die wiederholte Einführung endet dabei einfach.
- **Automatik schon an:** Der Schritt dazu fehlt, denn ein Tipp auf den Schalter würde sie ausschalten.
- **Bilder** bestehen aus den echten Bausteinen (`TabBar`, `MovementChoice`, `RunningCard`, `TotalCard` …), nur die Karte ist gezeichnet.
  Ohne Animationen stehen sie still im Moment des Tippens, mit dem Finger auf dem Ziel. Für Screenreader ist jedes ein Bild mit Beschreibung.
- **Im Emulator gesehen** (Android 17 und 10, 01.01.2027): neue Installation mit ganzer und mit übersprungener Einführung, Abbruch mittendrin, Update von
  0.1.1 (nachgestellt über die gespeicherten Einstellungen), Aufruf aus den Einstellungen, 200 % Schrift, dunkel, Querformat, ohne Animationen,
  Tastatur. Am 02.01.2027 (Android 17): Kachel und Benachrichtigung bei wartender Anleitung, automatische Aufnahme bei offener Anleitung
  (simulierte Fahrt) mit Stopp und Zusammenfassung, Drehen und Zurückkehren danach; dasselbe mit den Seiten nach einem Update von 0.1.1. Mit TalkBack auf Deutsch ganz durchgehört
  (Android 17): Jeder Wechsel sagt den Schritt an, danach Überschrift, Text, Bild und Knöpfe; am Ende steht man auf der Karte.

## Karte: Fahrt zum Ziel
- **`VisibleRoads.lead()`** fährt die Karte zu einer Kamera, die vorher feststeht, und berechnet die Wege dort schon unterwegs. Das Rechnen dauert nur rund 20 ms; leer war
  die Karte (1,3 bis 1,7 s, auch im optimierten Bau), weil es auf das Ende der Fahrt wartete, die Umrisse aber ab Zoom 10 fehlen. Sind schon Wege im Bild, rechnet es erst am Ziel,
  sonst verschwänden sie zu früh.
- **„Ansehen“ am Kreis** fährt zu den gesammelten Wegen wie auf der Seite „Gebiete“; ohne gesammelte auf Zoom 12, dort stehen die fehlenden oder der Hinweis „keine Wege geladen“.
- **`clipToBounds()` an `RoadMap`** muss bleiben: Android 10 löscht für die Kartenfläche sonst alles, was vorher gezeichnet wurde, auch die Kopfzeile.
- **Bewusst bei `maplibre-compose` 0.21.0** geblieben (ausprobiert am 02.01.2027). 0.22.0 ersetzt die ganze Kartentechnik durch eine neue in Rust, laut Hersteller experimentell.
  Die App wird 5,9 MB größer (17,7 auf 23,6 MB). Sie nimmt von sich aus Vulkan und zeigt ohne Vulkan nichts; erst mit `RenderBackend.OpenGl` ist das Bild gleich. Den Sprung macht sie nicht schneller. Vor einer
  Umstellung neu nachzuweisen: keine Kacheln auf dem Speicher, keine Orte im Protokoll, Android 10.
- **Geprüft** auf Android 10 und 17: Sprung zu Gemeinde und Kreis (leer, angefangen, nicht geladen), eigener Standort, „Auf der Karte ansehen“, Streckenkarte, Drehen und
  Wischen mitten in der Fahrt, ohne Animationen, Online-Karte (nur 17). Nicht geprüft: Android 11, wo die Kopfzeile vermutlich auch fehlte.

## Review von 12 bis 13c: was gilt
- **App-Symbol:** `showRankIcon()` ruft nur `AppActivity.onStop` auf, und nur, wenn die App wirklich verlassen ist (nicht beim Drehen, bei
  dunklem Bildschirm oder unter der Dateiauswahl). Android beendet, was über das abgeschaltete Symbol geöffnet wurde. Blättert man
  direkt nach einem Wechsel nur durch „Letzte Apps“, ist die App dort deshalb weg; geöffnet beginnt sie neu.
- **Export:** Ein Dokument wird nach einem Fehler nur gelöscht, wenn es leer war oder das Schreiben schon begonnen hatte.
- **Import:** `DataBundle.import` liest den Text zweimal, erst prüfend, dann schreibend, und hält nur einen Kreis oder eine Strecke. Im
  Emulator (192 MB je App) gingen 25 MB und 33 MB, bei 76 MB kommt `import_too_large`. Der Export baut noch einen einzigen Text; reicht
  der Speicher nicht, kommt `export_failed`.
- **`Json`** lehnt mehr als 100 Ebenen ab.
- **Wegart löschen** bei laufender Aufnahme: erst `recording.onKindRemoved`, dann `book.removeKind`. Neu gewählt zählt die Art ab der nächsten.
- **Gemeinden** beurteilt `Progress.judged`: nach Straßen, ohne Straßen nach allen gewählten Arten.
- **Fortschritt nicht lesbar:** `overviewFailed`; „Erneut versuchen“ liest neu und bringt den Dialog zurück.

## Abschlussprüfung: was gilt (14, Teil 1 bis 3)
- **Breite Fenster:** `Modifier.pageWidth()` begrenzt jede Seite, für die Reiter-Seiten an einer Stelle in `MainScreen`. Auf der Karte stellt
  `MapOverlay` Knöpfe und Hinweise nebeneinander, sobald die Kartenfläche breiter als hoch ist (gedreht, geteilter Bildschirm).
- **`ToolButton(active = …)`** nur für Knöpfe, die etwas ein- und ausschalten: andere Form und der Zustand für TalkBack.
- **Strecken:** Die Liste liest `DataStore.trackInfo`, das sich jede Zeile bis zur nächsten Änderung merkt. Mit 300 Strecken steht sie
  sofort, beim ersten Mal nach dem Start nach etwa 3 s (Emulator, Debug-Bau; vorher jedes Mal knapp 4 s).
  Dauert das Lesen länger als 0,3 s, zeigt eine Karte mit Balken, wie weit es ist.
- **Liste „Regionen“:** Karten über der ersten Zeile (Laden, Fehler) blieben außer Sicht, weil eine `LazyColumn` ihre Stelle hält. Die Seite
  rollt deshalb nach oben, wenn eine erscheint. Wer in einer `ListPage` oben etwas einfügt, muss das auch tun.
- **Dauer der laufenden Aufnahme:** zählt ab der ersten Position; dazwischen zählt die Seite ab `RecordingState.secondsAt` weiter, auch nach
  Drehen und Seitenwechsel ohne Sprung zurück.
- **Karte mit 15 000 gesammelten Linien in München:** Nach einem Sprung stehen sie beim ersten Mal nach 3,6 s, danach nach 1,7 s.
- **Zahl und Einheit** trennt ein geschütztes Leerzeichen, in `Measures` und in den Texten (`\u00A0`).
- **`ACCESS_NETWORK_STATE`** bringt MapLibre mit und braucht es; es steht sichtbar im Manifest und in `docs/plan.md` 5.2.
- **Exportiert** sind außer Startsymbolen und Kachel auch `AppActivity` (die Startsymbole führen ohnehin dorthin; ohne das startet
  `tools/emu.sh` sie nicht) und `ProfileInstallReceiver` aus AndroidX, den nur das System aufrufen darf (`DUMP`).
- **Importierte Linien**, die zu keinem Weg der geladenen Daten passen, verwirft die Zählung. Testdaten brauchen deshalb echte Wege.

## Abschlussprüfung: was gilt (14, Teil 4 bis 6)
- **Updates:** über den Stand vor Paket 14 und über einen vor 13c geprüft, auch der Export von dort in eine frische Installation. Wären alle
  Wege vom 1.1.2026 gesammelt, blieben nach dem Wechsel auf die Daten vom 24.12.2026 je Wegart 95 bis 100 % (Miesbach und München, gerechnet).
- **Simulierte Fahrten:** Kommen alle Positionen an, sammeln eine Aufnahme von Hand und eine automatische 5,1 von 5,1 km und nichts Falsches,
  über eine Kreisgrenze mit fehlendem Kreis, bei dunklem Bildschirm und erzwungenem Ruhezustand.
- **Speicher bei der Aufnahme** mit München und bis zu drei Fortbewegungsarten: 100 bis 175 MB (PSS, Emulator, Debug-Bau).
- **Fristen:** Die Wecker kommen bis zu 75 % der Restzeit später als bestellt, auch im Ruhezustand. Die Aufnahme endet dann eben später.
- **Neue Plaketten**, die eine automatische Aufnahme brachte: Läuft beim Öffnen schon die nächste, kommt nur das Konfetti; der Dialog wartet
  auf ihr Ende.

## Abschlussprüfung: was gilt (14, Teil 7 und 8)
- **Export:** `BackupPage` wartet nach dem Schreiben mit `fsync`. Ein voller Stick oder eine volle Karte meldet den Fehler erst dort; ohne
  das hieß es „Backup gespeichert“ über einer abgeschnittenen Datei.
- **Voller Speicher:** Import, Laden und Export melden es, nichts geht verloren, und ein zweiter Versuch mit Platz gelingt. Bei
  0 Byte stürzt die Dateiauswahl von Android selbst ab.
- **Release-Bau** (verkleinert, x86_64, Debug-Schlüssel, lokaler Server): startet, lädt, nimmt auf und zeigt lesbare Absturzberichte. Die
  Design-Galerie war darin enthalten und ist jetzt an `BuildConfig.DEBUG` gebunden; übrig ist nur der Titel ihrer Seite.
- **Zeilen für TalkBack:** `FilledRow` reicht den Klick an den Inhalt weiter, der ihn an sein äußerstes Element setzt (`ListItem(modifier = it)`).
  Sonst liest TalkBack einen Knopf ohne Namen und daneben den Text. `clickable` bekommt `Role.Button`.
- **Balken** neben einer Zahl sind stumm (`ProgressBar(silent = true)`); Ladebalken nicht.
- **Einführung:** Die Zahl der Schritte steht von Anfang an fest. TalkBack hat sie sonst zweimal gesagt, erst 11, dann 12.
- **Angesehen auf Android 17 und 10:** Einführung mit allen Rechten, Aufnahme von Hand und automatisch im Hintergrund, Benachrichtigungen,
  Import und Export, GPX, Widget, Teilen (bis zur Auswahl der App), Absturzseite. Auf 10 auch das Laden der Wegedaten.

## Wegedaten für ganz Deutschland: was gilt
- **Stand 27.12.2026** in `~/.cache/path-quest/de/`: 401 Kreise, 10 933 Gemeinden, 317 MB. Alle Dateien mit `RoadFile` gelesen, die Längen
  je Gemeinde stimmen mit dem Index überein. Im Emulator Potsdam, Berlin (5,6 MB) geladen und Miesbach aktualisiert, vom lokalen Server.
- **Auszug:** `germany-latest.osm.pbf` vom Spiegel der GWDG (`ftp5.gwdg.de`, unter `pub/misc/openstreetmap/download.geofabrik.de`). Geofabrik
  selbst erlaubt automatische Abrufe der Auszüge nicht (`robots.txt`).
- **Veröffentlichen:** `tools/roads/release.py ~/.cache/path-quest/de` prüft, mit `--publish` lädt es hoch (rund 3 min). Am 29.12.2026 so
  veröffentlicht: Prüfsummen aller 401 Dateien bei GitHub stimmen, `RoadLibrary` mit `RoadServerHttp` lädt vier Kreise samt Weiterleitung (auf dem
  Rechner, nicht auf Android). Direkt nach dem ersten Release lieferte die Adresse des Index noch einige Sekunden 404.
- **Inseln fehlen in den Umrissen der App** (Hallig Hooge, Gröde, Mainau, Chiemsee): Ihre Wege sind in den Daten, liegen aber bis zu 3,5 km
  außerhalb. Wer nur dort unterwegs ist, für den findet `Districts.near` den Kreis nicht. Offen.

## Abschlussprüfung: was gilt (14, Teil 9)
- **Leuchten:** Es ist eine versteckte Überraschung (Inhaber, 28.12.2026): kein Bild davon, im README gar nicht, in den Changelogs nur als
  „versteckte Überraschung“.
- **Bilder** in `docs/screenshots/`, dunkel in `dark/`; das README zeigt je nach Design des Lesers die passenden. Neu machen:
  `build/demo-backup-screenshots.json` importieren (nur simulierte Fahrten aus dem Simulator von `journeyGpx`, Rosenheim vollständig),
  Wegedaten aus `~/.cache/path-quest/de/` nach `files/roads/`, Demo-Modus (`com.android.systemui.demo`, 10:00 Uhr), danach ohne Metadaten
  und mit 256 Farben speichern. Auf Android 17 blendet der Demo-Modus Benachrichtigungen nicht aus: vorher „Set a screen lock“ mit
  `cmd notification snooze` weglegen. Für die laufende Aufnahme einen fließenden Teil von `build/drive-09182.gpx` abspielen (ab Punkt 343).
- **Zahlen ab 1000** gliedert die Sprache: in Texten `%,d`, sonst `Measures.count`.
- **Changelogs:** jeder Punkt beginnt mit dem, was man bekommt. Wie es dazu kam, steht nur in der Git-Geschichte.

**Vom Inhaber entschieden (28.12.2026), umgesetzt:**
- **Einstellungen bei vollem Speicher:** Nach jeder Änderung prüft `PathQuestApp.saveSettings` im Hintergrund mit `AppSettings.save()`, ob sie auf
  dem Speicher ist; sonst kommt der Speicher-Dialog. Kommt die App wieder nach vorn, versucht sie es erneut. Gelingt es bis zum Ende des
  Prozesses nicht, gilt beim nächsten Start der alte Wert.
- **Reiter „Karte“:** Ist die Karte schon offen, zeigt ein Tippen darauf wieder ganz Deutschland. Ein kräftiger Wisch schiebt es sonst aus dem
  Bild. Von einer anderen Seite aus öffnet er die Karte an ihrer letzten Stelle.
- **Widget:** folgt dem Dunkelmodus des Geräts, nicht dem Design der App. Die Farben stehen in `values`, `values-night`, `values-v31` und
  `values-night-v31`; ein eigenes Layout für Android 12 gibt es nicht mehr.

## Umzug auf ein neues Gerät: was gilt (15g)
- **Was mitgeht:** nur der Ordner `data` und `settings.xml`, und nur bei der direkten Übertragung. Wer unter `filesDir` oder in den Einstellungen etwas
  Neues ablegt, entscheidet das in **beiden** Regeldateien: `data_extraction_rules.xml` (ab Android 12), `full_backup_content.xml` (Android 10 und 11).
- **Neues Gerät erkennen:** Die leere Datei `here` in `noBackupFilesDir` fehlt dort (`PathQuestApp.arrive`). Dann werden Benachrichtigungen neu
  erfragt, der Hinweis auf der Karte kommt wieder, und eine offene Aufnahme wird ausgewertet statt fortgesetzt.
- **Fehlende Wegedaten:** `needed()` = es wartet etwas darauf; `unloaded()` = dort ist gesammelt, die Daten fehlen. Die Karte weist einmal hin
  (`roadsHinted`) und lädt beides; „Regionen“ zeigt zwei Gruppen. Selbst gelöschte Kreise (`deletedRoads`) werden nicht wieder angeboten.
- **Von selbst laden** nimmt aus `unloaded()` nur, was in die 50 MB passt (`RoadLibrary.fitting`), sonst würde immer wieder geladen und gelöscht.
- **Beim Wiederherstellen läuft die App ohne `PathQuestApp`.** Was das System jederzeit aufrufen kann (Widget, Empfänger, Kachel), fragt zuerst `appRuns`.
  Ein Absturz dort bricht den Umzug ab, und die Sammlung ist leer.
- Zum Prüfen darf die App nicht mit `force-stop` beendet sein: Android sichert gestoppte Apps nie, das sähe wie „nichts geht hinaus“ aus.

## Bedienung: was gilt (15a)
- **Dialoge und Blätter** halten ihren Zustand in `rememberSaveable`, sonst sind sie nach dem Drehen weg. Steht
  der Auslöser quer an anderer Stelle im Aufbau (Knöpfe der Karte), hält die Seite den Zustand, nicht der Knopf.
- **Zurück auf Unterseiten** immer über `rememberBackSwipe`, das Ergebnis geht an den Behälter der Seiten. `BackHandler` nur, wo keine Seite wechselt
  (Karte unten auf der Karte, Einführung, Leuchten).
- **Einstellungen** sind auf allen drei Reitern der letzte Knopf der Kopfzeile, wie in Plate Quest (seit die Karte eine Kopfzeile hat; in 15a war es noch Teilen).
- **Release:** `dist/` bekommt neben der APK die `mapping.prt`. Ohne sie lassen sich Absturzberichte genau dieses Baus nicht lesen:
  `retrace --partition-map DATEI bericht.txt` (Android SDK, `cmdline-tools`). Sie gehört aufgehoben, `dist/` ist nicht im Repo.

## Karte: was gilt (15b)

- **Suche** (`core/PlaceSearch`) kennt Kreise und, mit Index, Gemeinden. Suchwörter werden weder gespeichert noch protokolliert.
- **Ein Treffer** bewegt die Karte: eine Gemeinde in einem geladenen Kreis zu ihren Wegen (mindestens Zoom 12, sonst wäre die Karte leer), alles
  andere zum Umriss des Kreises mit seiner Karte (`PathQuestApp.mapDistrict`). Die Lage einer Gemeinde ohne Wege kennt die App nicht.
- **Kopfzeile** mit dem Namen der App und den Einstellungen, auch auf der Karte (Wunsch des Inhabers, 29.12.2026). Links daneben „Regionen“ (Wunsch vom
  31.12.2026, vorher im Blatt „Kartenoptionen“), an der Stelle, an der auf „Aufnehmen“ und „Fortschritt“ „Strecken“ steht.
- **Knöpfe:** Auf der Karte stehen nur Suche, Standort und „Kartenoptionen“ (`MapOptions`: Lücken, Zoomknöpfe, Erklärung). Auf 360 × 640 dp
  nahmen acht Knöpfe ein Drittel der Breite. Neues kommt in das Blatt, nicht auf die Karte. „Lücken zeigen“ steht nur auf der Karte, solange es an ist.
- **Zoomknöpfe** sind aus (`zoom_buttons`) und mit TalkBack immer da, in einer eigenen Spalte. Sie sagen, was die Karte danach zeigt. `tools/emu.sh ui`
  schaltet TalkBack kurz ab; dann fehlen sie in der Liste, ein `shot` zeigt sie.
- **Ganz Deutschland** richtet sich nach dem Platz (`germany`, `MapFit`), höchstens Zoom 4,7. Quer auf 360 dp Höhe fehlt unten ein schmaler Rand, weil bei Zoom 4 Schluss ist.
- **Angesehen** auf Android 17: 360 × 640 dp hoch und quer, 411 dp, hell und dunkel, Deutsch und Englisch, 200 % Schrift, Blatt offen beim Drehen, TalkBack an.
  Nicht angesehen: Tablet, geteilter Bildschirm, Online-Karte unter der Kopfzeile.
- **Bilder im README** neu aufgenommen am 29.12.2026 auf Android 17. In denen der Karte (`01`, `02`, hell und dunkel) fehlt noch der Knopf „Regionen“.

## Weg von Hand als gesammelt markieren: was gilt
- **Zweck** (Inhaber, 29.12.2026): korrigieren, was eine Aufnahme nicht erkannt hat. Deshalb nur einzeln auf der Karte, keine ganzen Straßen,
  Gemeinden oder Kreise auf einmal.
- **Zählt wie ein GPX-Import:** für Länge, Fortschritt, Rang und Plaketten, nicht für Aufnahmen, Strecke, Aktivtage und Serie. Gespeichert wird nicht,
  dass es von Hand war.
- **Auswahl:** `MapLines.section` nimmt auch bei fehlenden Wegen alles bis zur nächsten Kreuzung oder bis dahin, wo Gesammeltes beginnt. Die Karte
  nennt die Länge, weil der Abschnitt über den Bildschirm hinausgehen kann.
- **„Rückgängig“** nimmt nur zurück, was `RoadBook.mark` neu gebracht hat. Was schon da war oder seitdem eine Aufnahme oder ein Import gesammelt hat,
  bleibt (`Marked`, `DataStore.linesAdded`). Plaketten bleiben auch, wie bei jedem Entfernen.
- **„Rückgängig“ nach dem Entfernen:** Was zur letzten Aufnahme gehörte, folgt ihr: weiter mit ihr verwerfbar, inzwischen endgültig oder mit ihr verworfen
  (`Removed.recording`).
- **Lücken sind rot** (Inhaber, 29.12.2026) und weiter gestrichelt. `ColorScheme.gap` ist ein festes Rot, weil `error` den gesammelten Wegen zu ähnlich sieht.
- **Angesehen** auf Android 14: markieren, rückgängig, entfernen, Lücke hell und dunkel, 200 % Schrift. Nicht angesehen: Englisch, über der Online-Karte,
  mit den Farben des Hintergrundbilds.

## GPX aus anderen Apps: was gilt (15c)

- **Eingang** ist der exportierte `activity-alias` `.OpenGpx`. Er nimmt nur Adressen mit `content://` aus `data` und `clipData`; alles andere, auch Extras, wird
  ignoriert. `file://` nie: Ein Pfad könnte in den Speicher der App selbst führen.
- **Android nennt GPX „octet-stream“** (gemessen auf 14 und 17). Beim Öffnen entscheidet die Endung, beim Teilen gibt es keinen Pfad, deshalb steht
  die App dort bei jedem unbekannten Dateityp in der Auswahl.
- **Reihenfolge:** `GpxImport.offer` merkt sich die Dateien nur. `MainScreen` öffnet „Strecken“ und liest sie, wenn keine Einführung und keine Aufnahme davor ist.
  Kamen sie während einer Aufnahme, erst nach dem Verlassen der Seite mit ihrem Ergebnis (`afterRecording`). Gefragt wird immer.
- **Leserecht:** Es hängt an der Activity, die die Datei bekam. `moveToOwnTask` gibt es an die offene App weiter und ruft dafür zuerst `finish()` auf;
  andersherum trifft Android wieder die eigene Activity. Endet der Prozess, sind wartende Dateien weg.

## Abgleich zu Fuß: was gilt (15d)

- **Je schlechter die gemeldete Genauigkeit, desto weiter auseinander** liegen die benutzten Punkte (`Matcher.Tuning.spread`), nur zu Fuß. Der Fehler wandert
  langsam, dicht liegende Punkte irren sich gemeinsam. Höchstens 60 m, sonst reißt die Naht zwischen zwei Blöcken.
- **Bewusster Preis:** Bei schlechtem Empfang fehlt eine echte Sackgasse öfter als vorher (Zahlen in `docs/steps/15-quality.md`, Bericht 15d).
- **Wer am Abgleich dreht**, misst `matchReport` und dazu Wege mit Umkehren: Die simulierten kehren nie um, das Weglassen von Stichen sieht dort umsonst aus.

## Wegedaten erneuern: was gilt (15e)

- **Vierteljahreslauf** Schritt für Schritt in `tools/roads/README.md`. `release.py` prüft ohne `--publish` alles und veröffentlicht nichts.
- **Mehr als 5 % anders** je Kreis und Wegart als im letzten Release: Das Skript hält an, bis jemand hingesehen hat (`--seen`).
- **Alte App:** `tools/build.sh roads ORDNER` liest die Daten wie die App. `release.py` ruft es auch im ältesten Tag `v*` auf. Der Befehl muss deshalb
  in jeder veröffentlichten Version bleiben.
- **Datum:** `RoadIndex.date` wird nur angezeigt und darf fehlen. Von wann eine ältere geladene Datei ist, speichert die App nicht.

## Verbreitung: was gilt (15f)

- **Datenschutzerklärung** in `PRIVACY.md` und `PRIVACY.de.md`. Wer etwas Neues speichert, sendet oder eine Berechtigung ergänzt, ändert beide in derselben
  Änderung. Welche Stelle im Code welche Aussage belegt, steht in `docs/steps/15-quality.md`, Bericht 15f.
- **Emoji-Schrift:** Das Manifest nimmt `EmojiCompatInitializer` heraus. Compose bringt ihn mit; er fragt bei jedem Start die Google-Play-Dienste nach einer
  Schrift, die sie herunterladen können. Dafür zeigt ein altes Android die neuesten Emojis als Kästchen. Nach einem Update von Compose im
  zusammengeführten Manifest nachsehen, ob neue Startschritte dabei sind.
- **`crash_text`** weicht mit Absicht von Plate Quest ab: GitHub bekommt den Bericht schon, wenn die Seite aufgeht.
- **Anmeldung bei Google** macht der Inhaber selbst, Schritte und Werte in `docs/steps/15f-developer-console.md`. Vor dem ersten Release reicht der
  Fingerabdruck des Schlüssels, danach verlangt Google eine eigens signierte APK.
- **Der Satz zur Installation im README** kommt erst, wenn Googles Regel für APKs in Deutschland gilt und die App nicht angemeldet ist. Er liegt dort bereit.

## Review vor dem Release: was gilt
- **Gerätewechsel:** seit 15g erlaubt, siehe dort. In die Cloud geht weiter nichts; `cloud-backup` muss dafür jeden Bereich einzeln
  ausschließen, `root` allein ließ `files` und die Einstellungen zu.
- **Protokoll der Karte** ist aus (`MapLogging.logger = null`). MapLibre schrieb zu jeder nicht geladenen Kachel deren Lage. Übrig sind
  Meldungen des Systems, wenn der Kartenserver nicht erreichbar ist; sie nennen nur den Server.
- **Neuer Server für Wegedaten:** `RoadLibrary.load` fragt mit `agreed`, bevor es von dort etwas lädt, auch wenn erst der gerade geladene Index
  ihn nennt. `RoadLoader.newHost` ist dann gesetzt; wer irgendwo Wegedaten laden lässt, zeigt `HostQuestion`. `settings.roadsHost` setzt nur
  `RoadLoader.agree`.
- **Dateidatum:** `regions/` und `waiting/` tragen kein Datum, wartende Punkte nur ihren Tag. Eine neue Datei, deren Zeit etwas verriete,
  bekommt ihr Datum in `DataStore.write`.
- **Fristen** (30 Tage, 24 Stunden) prüft auch jeder Start einer Aufnahme, nicht nur das Öffnen der App. Eine beiseitegelegte
  `recording.json.damaged` enthält Positionen: sie geht nach 30 Tagen und mit „Alle Strecken löschen“.
- **Alle Strecken löschen** nimmt auch die zuletzt geteilte Kopie im Cache mit.

**Vom Inhaber entschieden (28.12.2026), umgesetzt:**
- **Importe fragen einheitlich**, ob die Strecken auch gespeichert werden: `ImportDialog` für GPX und Backup, vorbelegt mit „Strecken
  speichern“. Der Schalter in den Einstellungen gilt sonst nur für eigene Aufnahmen. Ein Backup ohne Strecken fragt nichts. Ein neuer Import
  mit Strecken muss denselben Dialog zeigen.
- **`BackupImport`** hält Frage und Ergebnis wie `GpxImport` in der App, nicht auf der Seite: Drehen und Verlassen verlieren nichts.
- **„Verwerfen“ in der Benachrichtigung** verlangt auf dem Sperrbildschirm das Entsperren. Das gibt es erst ab Android 12; auf Android 10 und
  11 löscht es weiter direkt.

## Release 0.1.0: geprüft am 29.12.2026
Mit der von GitHub geladenen APK auf Android 17 (Emulator, übersetzt von arm64), wo nichts anderes steht:
- **APK:** SHA-256 `d2ebe6f890d0c6f3054fd7f60f17719961ca3a209ebdfaab4efb7edc84a52650`, auf GitHub und in `dist/` gleich. Das Zertifikat ist das im
  README. Als Git-Stand steht in der APK der Commit vor `Release 0.1.0`, weil das Skript vor dem Committen baut.
- **Wegedaten:** Ein Kreis lädt vom echten Server.
- **Update-Suche:** 0.1.0 meldet „neueste Version“. Ein Wegwerf-Bau mit Version 0.0.9 (Debug) findet 0.1.0 über den Knopf und beim Start; die
  Karte erscheint, „Auf GitHub ansehen“ öffnet an beiden Stellen das Release, „Ausblenden“ nimmt sie weg.
- **Quellcode-Link** öffnet das Repo. **„Neuigkeiten“** zeigt 0.1.0 auf Englisch, auf Deutsch im Wegwerf-Bau.
- **„Problem melden“ und Absturzbericht** öffnen ein neues Issue mit Text und Titel in der Adresse. Der Bericht nennt nur den Tag.
  Ohne Konto kommt zuerst die Anmeldung; GitHub behält Text und Titel dabei in der Adresse.
- **README auf GitHub** in Firefox, hell und dunkel: Die Bilder wechseln mit. Angesehen ist der obere Teil bis „Features“.

**0.1.1** (29.12.2026): SHA-256 der APK `1ecaabadd5321961f889229b14311e910cd15a8addc307cbaea809ed166c2b5f`. Über die veröffentlichte 0.1.0 installiert:
„Neu in dieser Version“ erscheint, Aufnahme, Zahlen und Rang bleiben. Automatisch aufnehmen lässt sich mit der Release-APK im Emulator nicht
prüfen, weil ihm der Sensor fehlt.

**0.1.2** (29.12.2026): SHA-256 der APK `66b0ec3d5ce7a093a0f5ba9508819f01dfc7a6c4d3472c4817cfd35045ae94e0`. Über die veröffentlichte 0.1.1 installiert:
„Neu in dieser Version“ und die Seite mit dem Schalter (an) erscheinen, danach antwortet GitHub „neueste Version“. Dass 0.1.2 eine spätere
Version von selbst ankündigt, ist nur mit dem nachgestellten Server geprüft, das zeigt erst das nächste Release.

**0.1.3** (29.12.2026): SHA-256 der APK `6a84c2a1d165a11bb0280b068fe32d8847192dfdac7374c1b87e4cfb45221d1a`. Über die veröffentlichte 0.1.2 installiert:
„Neu in dieser Version“ erscheint, Aufnehmen von Hand geht. Die neue Regel und die Zählung sind nur mit dem Debug-Bau geprüft (dem Emulator
fehlt der Sensor).

**0.1.4** (30.12.2026): SHA-256 der APK `88c304921979eeb0f71b151502adc46131ab6b6d919aadc8c178b6348ed00d8f`. Über die veröffentlichte 0.1.3 installiert:
„Neu in dieser Version“ erscheint, die Zahlen bleiben, Aufnehmen von Hand geht. Die neue Startregel ist auch mit einem Wegwerf-Bau geprüft, verkleinert wie
das Release, aber mit vorgetäuschtem Sensor: Die Suche zu Hause endet nach 7 s, eine Autofahrt wird 5 s nach der Bewegungsmeldung aufgenommen.
Nach dem Veröffentlichen kündigt eine installierte 0.1.3 die 0.1.4 von selbst auf der Karte an; damit ist der bei 0.1.2 offene Punkt geprüft.

**0.1.5** (30.12.2026): SHA-256 der APK `5552963233d1347fd9b241ab70a8c4fbee3e4be49d7af5525edbe7edfd11740e`. Auf Android 17 über die veröffentlichte 0.1.4 installiert, in
der noch eine Aufnahme auf „Behalten“ wartete: „Neu in dieser Version“ erscheint, danach zählt sie sofort (0 → 428 m), und ihre Plakette wird einmal gemeldet.
Neue Aufnahme von Hand: ohne Bestätigung gesammelt, beim zweiten Besuch der Seite eine Zeile. „Verwerfen“ nimmt sie samt ihrer Plakette zurück.

**0.1.6** (31.12.2026): SHA-256 der APK `89d78659f8bd3f621fa700263e6c875c8e0450da3efe7590b5e92e35a8760d39`. Auf Android 17 über die veröffentlichte 0.1.5 installiert, in
der eine importierte Fahrt auf Wegedaten wartete und „Wegedaten automatisch laden“ aus war: „Neu in dieser Version“ erscheint; eingeschaltet ohne Netz meldet die
Seite „Regionen“ den Fehler; mit Netz neu geöffnet (derselbe Prozess) sind die Wegedaten geladen, die Fahrt ist zugeordnet und ihre Plakette gemeldet. Der Knopf
„Regionen“ oben auf der Karte: hell, dunkel, quer, 360 dp mit 200 % Schrift, Deutsch und Englisch.

**0.1.11** (02.01.2027): SHA-256 der APK `fc5814d8019b0a6798f086347f80dc562fce53972e336082d2778b6fdce984f3`. Auf Android 17 über die veröffentlichte 0.1.10 installiert:
„Willkommen in Version 0.1.11“ erscheint einmal, die Seite „Fortschritt“ bleibt gleich, „Ansehen“ bei München fährt zu den gesammelten Wegen. Neu installiert: Einführung und Anleitung
kommen. Auf Android 10 mit einem Wegwerf-Bau geprüft, optimiert wie das Release, aber für x86_64: Die Kopfzeile der Karte ist da, „Regionen“ öffnet sich, beim Sprung zu einer Gemeinde
ist die Karte nicht mehr leer. Kein Absturz.

**0.1.10** (02.01.2027): SHA-256 der APK `6c7e559da60c5d03318e76fb59be760dedf9068a5a4f6df88c1c89d7418535f3`. Auf Android 17 über die veröffentlichte 0.1.9 installiert:
„Willkommen in Version 0.1.10“ erscheint einmal, die Seite „Fortschritt“ bleibt gleich, die Anleitung läuft aus den Einstellungen ganz durch. Neu installiert: Die Anleitung kommt
nach der übersprungenen Einführung, die Kachel nimmt trotzdem sofort auf, danach kommt die Anleitung genau noch einmal. Kein Absturz. Der Vorrang vor einer automatischen Aufnahme
und der Schritt zur Automatik sind nur mit dem Debug-Bau geprüft (dem Emulator fehlt der Sensor). Nach dem Veröffentlichen kündigt eine installierte 0.1.9 die 0.1.10 von selbst auf
der Karte an, auch die Suche von Hand findet sie; „Ausblenden“ und der Knopf zu GitHub gehen. Nach dem Update ist der Hinweis weg, und die Suche meldet „neueste Version“.

**0.1.9** (01.01.2027): SHA-256 der APK `90262e8f22786e2f1370792efe5c7dd28683ea020350a0672878b0253665ec93`. Auf Android 17 über die veröffentlichte 0.1.8 installiert:
„Willkommen in Version 0.1.9“ erscheint, kein Absturz, Karte und Seite „Automatik“ öffnen sich. Die Korrekturen selbst sind nur mit dem Debug-Bau geprüft (dem Emulator fehlt der Sensor).

**0.1.8** (01.01.2027): SHA-256 der APK `2f78b1c338a789a1ba59a9c6a0ed47e28e73c4617dcde76e438536a06a4b9744`. Auf Android 17 über die veröffentlichte 0.1.7 installiert:
„Willkommen in Version 0.1.8“ erscheint, kein Absturz, die Seiten „Automatik“ und „Rang“ öffnen sich, ein Tipp auf die Karte spielt den Ton. Benachrichtigungen und Meldungen sind nur mit dem
Debug-Bau geprüft (dem Emulator fehlt der Sensor).

**0.1.7** (31.12.2026): SHA-256 der APK `c187fd7416e22c048cdba8192b3cbe204ecc77b328b47491ab6a3384175b64bf`. Auf Android 17 über die veröffentlichte 0.1.6 installiert:
„Willkommen in Version 0.1.7“ erscheint, kein Absturz. Zeichen, ergänzter Anfang und Selbstprüfung sind nur mit dem Debug-Bau geprüft, nicht mit der
verkleinerten Release-APK (dem Emulator fehlt der Sensor).

## Noch nicht geprüft
Die Aufträge in `docs/steps/14-final-check.md` sind abgearbeitet. Was dabei offen blieb, steht hier.

**Aus dem Release 0.1.0 offen:**
- Das gefüllte Formular selbst auf GitHub: Es erscheint erst nach der Anmeldung, und im Emulator ist kein Konto angemeldet.

**Nur ein Handy zeigt es, und ein Test auf einem Handy ist nicht möglich** (Inhaber, 28.12.2026). Das Wichtigste davon steht im README unter
den Grenzen:
- Akkuverbrauch bei Aufnahme und in Bereitschaft; Tempo von Karte, Leuchten und Abgleich.
- Eine echte Fahrt: Empfang, auch im Zug und in Tunneln, Straßenbahnen im Straßenverkehr. Alle Schwellen in `AutoStart`, `Departure` und
  `MovementGuess` sind geschätzt oder an der Simulation eingestellt.
- Der echte Bewegungssensor: wie schnell und wie oft er meldet, Pause und Titel danach. Ob der Empfänger in Gebäuden ein falsches Tempo meldet, das
  für eine Fahrt gehalten wird.
- Echte Bündel und `requestFlush` damit; Hersteller, die Dienste beenden.
- Fingergesten auf der Karte, Klang und Vibration.

**Aus Teil 1 bis 3 offen:**
- GPX bis in den Entwurf einer Ziel-App: Gmail bekommt die Datei, zeigt ohne Konto aber keinen Entwurf. Bild und Absturzbericht kamen in
  „Nachrichten“ an.

**Aus Teil 4 bis 6 offen:**
- Eine Aufnahme über eine volle Stunde am Stück: im Ruhezustand liefen 10 min. Pause und Wecken dort sind mit auf 3 min verkürzter Frist gesehen.
- „Beenden“ nach 2 h und Pause sind nur mit verkürzten Fristen gesehen, die Pause einer Aufnahme von Hand
  nur mit vorgetäuschtem Bewegungssensor.

**Aus Teil 7 und 8 offen:**
- Release-Bau auf einem echten arm64-Prozessor; im Emulator läuft er übersetzt.
- TalkBack auf Deutsch: gehört am 02.01.2027 sind Anleitung, Karte mit Kreis-Karte, „Aufnehmen“ mit laufender Aufnahme und Zusammenfassung, Plaketten-Dialog, „Fortschritt“, „Regionen“ und die
  erste Seite der Einstellungen. Nur angesehen: die Unterseiten der Einstellungen, „Gebiete“, Plakettenheft, „Rang“, „Strecken“, „Automatik“ und die Einführung ab Schritt 2.

**Aus 15g offen:**
- Die Übertragung zwischen zwei echten Geräten; geprüft ist sie mit dem Testdienst von Android 14 und 17. Android 10 kennt dort keine
  Geräteübertragung: Belegt sind die Regeln selbst und dass nichts in die Cloud geht.

**Aus 15f offen:**
- Die Erklärung nennt keine private Adresse für Fragen, nur die Issues: Die anonyme Adresse von GitHub kann keine Post empfangen (Bericht 15f).

**Nur mit Tests oder im Code geprüft, dabei bleibt es:**
- Der Dialog, der auf eine Ankunft wartet, bevor die Zahlen neu gelesen sind: Der Zeitpunkt lässt sich nicht gezielt treffen.
- Abgleich über Kreisgrenzen mit fehlenden Wegedaten (`Collector`): nur mit simulierten Fahrten rund um München.
- Android 11 bis 13, 15 und 16, und ein Gerät ohne Bewegungssensor.

## Bekannte Grenzen, so belassen
- **Automatisch aufnehmen:** Nach einer vergeblichen Suche sind 40 s Pause, nach fünf ohne Empfang 90 s, und der Wecker an ihrem Ende kann sich
  verspäten. Ergänzt wird der Anfang nur bis 500 m (Auto), 250 m (Fahrrad) oder 150 m (zu Fuß), darüber fehlt er ganz. Nach „Stopp“ startet 20 min lang nichts; wer mitten in einer langen Fahrt
  stoppt, bekommt danach eine neue Aufnahme.
- **Umstieg ohne Fußweg** (automatisch): Wer vom Auto ohne einen Weg von mindestens 60 s und 80 m in die Bahn steigt, dabei über 2 min steht und die
  Wegedaten erst später lädt, bekommt manchmal rund 1 km Bahnfahrt als Straße oder Feldweg daneben. Mit Fußweg dazwischen: 97 bis 98 % gefunden,
  0,4 bis 3 % falsch (je 40 simulierte Fahrten).
- **Karte bei Zoom 12 und 13:** Antippen trifft nur die Wege, die dort als fehlend gezeichnet werden; gesammelte Feld- und Fußwege
  (bei 12 auch Nebenstraßen) lassen sich erst näher dran antippen und entfernen.
- **Eigener Standort auf der Karte** ist nach dem Drehen und nach einem Seitenwechsel wieder aus.
- **Leuchten** ruckelt im Emulator (Debug-Build, Median 32 ms je Bild).
- **Widget:** Nach einem Wechsel der Systemsprache bleibt es bis zum nächsten Öffnen in der alten.
- **Export** läuft weiter, wenn man die Seite verlässt; die Meldung am Ende sieht man dann nicht.
- **Absturzbericht:** Die Karte zeigt die Uhrzeit; dass sie beim Senden fehlt, steht erst bei den Details.

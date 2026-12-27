<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Stand

**Als Nächstes:** Paket 11a committen und den Projektordner umbenennen, dann die **offenen Punkte aus 11** (Abschnitt unten) mit **Opus**, Effort high, neue Sitzung.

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
| 11a | Umbenannt in „Path Quest“; den Projektordner benennt der Inhaber selbst um | fertig |
| – | Offene Punkte aus 11 mit **Opus** ansehen (Abschnitt unten), Effort high | **als Nächstes** |
| 11b | Automatisch aufnehmen: Regeln und Fortbewegungsart (`core/`), mit **Opus**, Effort high | offen |
| 11c | Automatisch aufnehmen: Dienst, Rechte, Schalter (Effort high) | offen |
| – | Review von 11c mit **Opus**, Effort xhigh: Dienst, Rechte, Datenschutz, Akku | offen |
| 12 | Seite „Fortschritt“, Gebiete, Plakettenheft, Rang | offen |
| 12b | Bild teilen, Widget | offen |
| 13 | Einstellungen, Import & Export, Lizenzen, Neuigkeiten | offen |
| 13b | Absturzberichte | offen |
| 13c | Einführung, „Neu in dieser Version“ | offen |
| 14 | Abschlussprüfung | offen |

Nach jedem Paket: Zeile hier ändern, oben das nächste eintragen, dann `/clear`.

## Aufnahme: was nach dem Review gilt
- **Bündelung:** Der Emulator liefert gebündelt keine Position (Android 14 und 17). `Batching` meldet deshalb nach 90 s Stille ohne
  Bündelung neu an; der Wecker kam im Emulator erst nach 157 s. Kam schon ein Bündel an, bleibt es dabei. Auf einem Handy ungeprüft.
- **Ende nach 2 h** zählt ab der letzten Position, die Bewegung zeigt; der Bewegungssensor weckt nur. Auch eine Fahrt ganz ohne
  Empfang endet deshalb nach 2 h, obwohl `recording_ended` von fehlender Bewegung spricht.
- **Ohne Bewegungssensor**, oder wenn er sich nicht einschalten lässt, gibt es keine Pause (nichts könnte sie beenden).
- **Strecken speichern** nur über `app.saveTracks(on)` ändern: Ausschalten gilt sofort, Einschalten ab der nächsten Aufnahme.

## Für Opus zum Ansehen: Seite „Aufnehmen“ (11)
Stand: Commit `21cd8a7`. Jeden Punkt bewerten und dem Inhaber sagen, was sich zu ändern lohnt. Klassen statt Pfade, weil 11a
die Ordner umbenennt.

1. **Fremde Apps können eine Aufnahme starten** (Datenschutz). `AppActivity` ist exportiert und nimmt `ACTION_RECORD` von jedem
   an (`AppActivity.receive`). Sichtbar (App vorne, Benachrichtigung), nur mit erteilten Rechten, nichts verlässt das Gerät.
   Vorschlag: ein nicht exportierter `activity-alias` als Ziel für Kachel und `shortcuts.xml`, `ACTION_RECORD` nur über ihn.
   Nicht umgesetzt, weil das Paket `AppActivity` als Ziel nennt; ob Verknüpfungen so weiter gehen, ist zu prüfen.
2. **„Auf der Karte ansehen“ bei langen Fahrten.** `view(state, area)` in `MapPage.kt` geht nicht unter Zoom 10, weil es darunter
   keine Wege gibt. Ist die Fläche größer als der Bildschirm dort (etwa 20 × 45 km), sieht man nur ihre Mitte; bei Rundfahrten
   oder zwei getrennten Teilen ist sie leer (im Emulator so gesehen). Möglich: auf die vorgemerkte Linie nächst der Mitte fahren.
3. **Ein einzelner Punkt ohne Wegedaten** ist nicht „zu kurz“: `RecordingSession.leave` sieht den wartenden Teil, es erscheint
   eine Zusammenfassung mit „Wegedaten fehlen“, auch nach 0 m im Stand.
4. **Absturz in den ersten 5 Minuten** ohne Stillstand verliert die ganze Aufnahme: `RecordingSession.add` speichert erst je
   Block oder beim Wechsel in den Stillstand. So in `docs/steps/10-recording.md` festgelegt; der Inhaber kennt es evtl. nicht.
5. **Scheitert das Beenden**, setzt `RecordingService.finish` seit 11 kein `problem` mehr (die Seite hätte „konnte nicht gestartet
   werden“ gezeigt). Bei `StorageException` meldet sich die App, bei `IOException` erscheint nur die Karte „unterbrochen“.
6. **200 % Schrift:** Die untere Leiste trennt „Aufneh-men“ (`MainScreen`, bestand vorher, spätestens in 14).

## Für Opus zum Ansehen: Schreibfehler beim Speichern
`DataStore` wirft dafür `StorageException(failedWrite = true)`; die App zeigt `road_no_space`.
- Die Meldung nennt jede Ursache „voller Speicher“, auch andere Schreibfehler.
- Lässt sich eine vorhandene Datei nicht lesen (`file.readBytes()` in `DataStore.read`), kommt weiter eine rohe
  `IOException`, die niemand abfängt.
- Schreibfehler mitten in einer Änderung aus mehreren Schritten (`keepPending`, `removeLines` mit `recount`,
  `collectWaiting`, GPX-Import): nicht geprüft, ob der Stand danach stimmig bleibt. Beim GPX-Import fehlt die
  betroffene Strecke im Ergebnis, auch wenn ihre Wege schon gesammelt sind.
- Der Aufnahmedienst fängt Schreibfehler selbst ab; im Emulator beim Beenden mit schreibgeschütztem `tracks/` geprüft.
- Nicht ausprobiert: wirklich voller Speicher; im Emulator GPX-Import, Weg entfernen und Wegedaten laden mit
  Schreibfehler (nur Umbenennen und Löschen einer Strecke); frische Installation.

## Noch nicht geprüft
- Seite „Aufnehmen“ (11): TalkBack nicht angehört, Vibration und Konfetti nicht wahrgenommen, Android 10 und 17, nur ungefährer
  Standort, Verknüpfung nur per Intent und `dumpsys` (nicht über das lange Drücken am Symbol), Kachel bei gesperrtem Bildschirm.
- Wegedaten laden: im Emulator nur vom Rechner (`tools/emu.sh roads`), kein echter Server, keine Weiterleitung.
- Seite „Regionen“: „Aktualisieren“ bei neuer Fassung, „Alle laden“, „Jetzt löschen“ der wartenden Punkte und TalkBack nicht
  angesehen. Automatisches Laden mit importierten, simulierten Fahrten geprüft; mit Aufnahmen in 10.
- Strecken (9): TalkBack nicht angehört. Karte einer Strecke nur ohne Online-Karte (den Schalter bringt 13). Teilen nur bis
  zum Auswahlfenster, keine Ziel-App. Liste mit Hunderten Strecken: Tempo nicht gemessen (sie liest nach jeder Änderung alle).
- Voller Speicher: Schreibfehler des `DataStore` mit Tests in `core/`, aber nicht mit wirklich vollem Speicher.
- Kartentempo, Akkuverbrauch und eine echte Fahrt auf einem Handy.
- Wachsende Karte und Leuchten: Klang, Vibration und Akku auf einem Handy; TalkBack nur an den Beschriftungen, nicht angehört.
- Leuchten mit den Beispielwegen: läuft im Emulator, ruckelt dort aber (Debug-Build, Median 32 ms je Bild); Handy ungeprüft.
- Karte (8): Zeit bis die Linien gezeichnet sind nicht gemessen (nur die Rechenzeit: München erstes Mal 1,5 s, danach unter
  0,7 s), TalkBack nicht angehört, Zoomen nur per Tastatur, Ziehen und Fingergesten nicht ausprobiert. Kreisgrenze mitten im
  Bild und Kreise mit sehr viel Gesammeltem (über 10 000 Linien) nicht angesehen.
- Karte bei Zoom 12 und 13: Antippen trifft nur die Wege, die dort als fehlend gezeichnet werden; gesammelte Feld- und Fußwege
  (bei 12 auch Nebenstraßen) lassen sich erst näher dran antippen und entfernen.
- Android 17 (API 37): Der Debug-Build erreicht den Rechner (`tools/emu.sh roads`) nicht, weil die Berechtigung
  `ACCESS_LOCAL_NETWORK` fehlt; geprüft wurde auf API 34.
- GPS-Empfang im Zug und in Tunneln: nur simuliert.
- Abgleich über Kreisgrenzen mit fehlenden Wegedaten (`Collector`): nur mit simulierten Fahrten rund um München.
- Aufnahme (10): Akkuverbrauch, echte Bündel und `requestFlush` damit, Bewegungssensor und Pause samt Titel danach (der Emulator hat
  keinen Sensor), echter Empfang, Ende nach 2 h und 30 min ohne Empfang (nur Tests in `core/`), Benachrichtigung
  `recording_ended`, Android 10, TalkBack, automatisches Laden nach einer Aufnahme. Android 17 ist im Emulator geprüft.

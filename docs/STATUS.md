<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Stand

**Als Nächstes:** Paket **14**, Teil 1 bis 3 (`docs/steps/14-final-check.md`), mit **Sonnet**, Effort medium, neue Sitzung. Teil 0 ist erledigt.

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
| – | Großes Review von 12 bis 13c mit **Opus** (`docs/steps/14-review.md`); Befunde behoben, Ergebnis im Abschnitt unten | fertig |
| 14 | Abschlussprüfung | **als Nächstes** |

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
- **Leise Benachrichtigung** (`Standby` im Dienst): „Bereit“, nach „Stopp“ oder „Verwerfen“ `standby_held`, und `record_interrupted`, solange
  eine unterbrochene Aufnahme von Hand wartet. Nach 20 min Ruhe wechselt sie erst beim nächsten Auslösen oder Öffnen, denn in Bereitschaft
  gibt es keinen Wecker; der Text stimmt trotzdem.
- **„Verwerfen“** in der Benachrichtigung löscht direkt (`RecordingSession.discard`), ohne vorher abzuschließen.
- **Bewegungssensor:** neu gestellt schon in `onTrigger` und in `finish`, nicht erst im Faden des Dienstes; das Gerät könnte dazwischen
  einschlafen. Kein `WAKE_LOCK`.
- **Suche:** Auch ein Auslösen kann sie beenden, wenn der Wecker zu spät kommt; dann muss der Empfänger aus (`moved`).
- **Meldungen auf der Seite** gibt es für automatische Aufnahmen nur, wenn man sie in der App stoppt.
- **Im Review so belassen** und dem Inhaber genannt: Ausschalten beendet eine automatische Aufnahme sofort; die Sperre nach „Stopp“ steht nur im
  Speicher; Speicherfehler melden sich bei jedem Versuch wieder; ein Auto genau auf Straßenbahngleisen gilt als Bahn; beim Umstieg
  fehlen rund 50 m; die Art einer gespeicherten Strecke lässt sich (noch) nicht ändern.
- **Offene Art:** Ohne Wegedaten bleibt sie bei schnellen Teilen offen; die gespeicherte Strecke trägt dann „Auto“, auch wenn der
  spätere Abgleich „Bahn“ ergibt. Das Wegstück beim Umsteigen kann fehlen (rund 50 m).
- **Emulator:** kein Bewegungssensor. Der Debug-Build tut so (`hasMotionSensor`); auslösen mit `tools/emu.sh move` oder
  „Pretend to move“ in der Design-Galerie.

## Was seit dem Ansehen von 11 gilt
- **Start von außen:** Nur der nicht exportierte `activity-alias` `.StartRecording` startet eine Aufnahme (Kachel, Verknüpfung);
  `AppActivity` prüft den Namen des Eintrags, nicht die Aktion. Andere Apps können nur eine Seite öffnen.
- **„Auf der Karte ansehen“:** Passt die Fahrt bei Zoom 10 nicht auf den Bildschirm, fährt die Karte zum Punkt auf einem
  gesammelten Weg, der der Mitte am nächsten liegt (`MapTarget`).
- **Zu kurz** ist auch, wer ohne Wegedaten unter 100 m kam und sich dabei nie 40 m vom ersten Punkt entfernte.
- **Speicherfehler:** `StorageDialog` nennt den echten Grund und was hilft; die Meldung des Systems steht nur im Log, ohne Pfad.
  „Nicht genug Speicher“ steht nur noch da, wenn der Speicher wirklich voll ist, auch beim Laden von Wegedaten.
- **Schreibfehler mitten in einer Änderung:** `FailedWriteTest` lässt jeden einzelnen Schreibvorgang scheitern. Nach einem zweiten
  Versuch und dem nächsten Öffnen stimmt alles. Ausnahme: Scheitert „Behalten“ und wählt man danach „Verwerfen“, bleiben die schon
  übernommenen Wege gesammelt.

**Vom Inhaber so entschieden (27.12.2026):** Ein Absturz in den ersten 5 Minuten verliert die ganze Aufnahme, später höchstens die
letzten 5 Minuten (`docs/steps/10-recording.md`). Dasselbe gilt, wenn der Speicher beim Stoppen voll ist. Das bleibt so.

## Fortschritt: was gilt (12)
- **`app.overview`** wird erst mit der ersten Seite gelesen, nicht mit dem Prozess (Dienst, Widget): 12b muss das für das Widget selbst
  anstoßen. Auch Karte und Kreiskarte lesen jetzt dort.
- **„Noch nichts gesammelt“** heißt: weder Wege noch Aufnahmen. Mit Aufnahmen ohne Wegedaten stehen die Zahlen schon da.
- **Leere Gebiete** (kein Index, nichts gesammelt) zeigen `progress_empty` statt einer leeren Seite.
- **Plaketten** für Nacht und Grenze (nur eine Stufe) sind gold.
- **Serie aus:** ihre Plaketten fehlen auch in Dialog, Zusammenfassung und Konfetti; vergeben werden sie trotzdem.
- **Design-Galerie:** neuer Knopf „Hardcore“, bis die Einstellungen ihn haben.

## Einstellungen: was gilt (13)
- **Neue Einstellung:** Jede `stored`-Eigenschaft wird von `reset()` erfasst; wer bleiben soll, bekommt `reset = false`.
- **Genauigkeit** merkt sich `RecordingService` beim Start der Aufnahme.
- **Beschädigte Datei:** `DamagedDialog` in `MainScreen`; „Beiseitelegen“ benennt in `<Name>.damaged` um, gelöscht wird nichts.
- **Update-Prüfung:** im ersten `opened()` je Prozess, danach höchstens einmal in 24 h, nur wenn eingeschaltet.

## Absturzberichte: was gilt (13b)
- **`CrashLog.mark`** nur mit festen englischen Wörtern; neue Stellen nennen nie Daten des Nutzers.
- **Senden** (melden, teilen, kopieren) nur `forSending()`: ohne Meldungen der Ausnahmen, Zeit auf den Tag (UTC) gerundet.
- **Release:** `app/proguard-rules.pro` behält Klassennamen und Zeilennummern, sonst wären Berichte unlesbar.

## Einführung: was gilt (13c)
- **`app.intro`** gesetzt heißt: keine Bereitschaft (`autoAllowed`), kein automatisches Laden, keine Update-Prüfung. Entschieden wird erst,
  wenn die App nach vorn kommt, damit Neustart und Update die Bereitschaft weiter stellen. Läuft dann eine Aufnahme (oder wartet bei „Neu in
  dieser Version“ eine unterbrochene), entscheidet das nächste Mal, auch im selben Prozess.
- **Neue Seite** nach einem Update: in `IntroStep` mit `since` eintragen.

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

## Noch nicht geprüft
- Review von 12 bis 13c: halb geschriebenes Backup (Fehler mitten im Schreiben), die zweite Update-Suche nach 24 h, der Dialog, der auf eine
  Ankunft wartet, bevor die Zahlen neu gelesen sind. Alles nur im Code; kein Handy.
- Einführung (13c): siehe `docs/steps/14-review.md`, Punkte 61 bis 66.
- Absturzberichte (13b): siehe `docs/steps/14-review.md`, Punkte 58 bis 60.
- Einstellungen, Backup, Lizenzen, Neuigkeiten (13): siehe `docs/steps/14-review.md`, Punkte 44 und 45.
- Seite „Fortschritt“ (12): kein Handy, TalkBack nicht angehört. Im Emulator nicht ausprobiert: Gemeinden ohne Index; Sortierung mit
  Umlauten am Anfang.
- Automatisch aufnehmen, für die ersten echten Fahrten: Nach mehreren vergeblichen Suchen ruht der Sensor bis zu 15 min, so viel vom Anfang
  kann fehlen. Nach „Stopp“ verlängert jede Bewegung die 20 min; wer beim Einkaufen stoppt, wird auf dem Heimweg nicht aufgenommen.
- Automatisch aufnehmen, im Emulator nicht ausprobiert: Ausschalten während einer automatischen Aufnahme (dorthin führt erst 13),
  Ende nach 20 min Stillstand im Dienst (nur `RecorderTest`), Start von Hand während einer Suche, Rechte über die Systemeinstellungen
  entzogen (nur `pm revoke`).
- Automatisch aufnehmen (11c): kein Handy. Akku in Bereitschaft, wie schnell der echte Bewegungssensor meldet, ob das Gerät nach
  seinem Signal lange genug wach bleibt, Handys, deren Hersteller Dienste beenden, Android 10, TalkBack, Sperrbildschirm.
  Das Konfetti für die von selbst behaltene Aufnahme beim nächsten Öffnen nicht wahrgenommen.
- Automatisch aufnehmen (11b): nur Tests, simulierte Fahrten und der Emulator. Alle Schwellen in `AutoStart` und `MovementGuess` sind geschätzt oder
  an der Simulation eingestellt; echte Fahrten, Straßenbahnen im Straßenverkehr und Rechenzeit auf einem Handy fehlen. Im Speicher liegen bis zu
  drei Wegenetze gleichzeitig (München zusammen rund 60 MB, vorher höchstens 33).
- Seite „Aufnehmen“ (11): TalkBack nicht angehört, Vibration und Konfetti nicht wahrgenommen, Android 10 und 17, nur ungefährer
  Standort, Kachel bei gesperrtem Bildschirm.
- Wegedaten laden: im Emulator nur vom Rechner (`tools/emu.sh roads`), kein echter Server, keine Weiterleitung.
- Seite „Regionen“: „Aktualisieren“ bei neuer Fassung, „Alle laden“, „Jetzt löschen“ der wartenden Punkte und TalkBack nicht
  angesehen. Automatisches Laden mit importierten, simulierten Fahrten geprüft; mit Aufnahmen in 10.
- Strecken (9): TalkBack nicht angehört. Karte einer Strecke nur ohne Online-Karte (den Schalter bringt 13). Teilen nur bis
  zum Auswahlfenster, keine Ziel-App. Liste mit Hunderten Strecken: Tempo nicht gemessen (sie liest nach jeder Änderung alle).
- Speicherfehler: Weg entfernen mit Schreibfehler im Emulator. Voller Speicher ist nur beim Stoppen einer Aufnahme ausprobiert.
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

<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Notizen für die Anleitungen 7 bis 14

Für Opus. Daraus und aus `docs/plan.md` (Abschnitte 3 bis 6 und 9) je Paket eine Datei wie `05-progress.md` machen: Dateien,
Signaturen, Regeln, Testfälle, Texte en/de, „fertig wenn“. Vorher den fertigen Code der Pakete 1, 2, 5 und 6 ansehen.
Was hier steht, ist geprüft oder entschieden. Danach diese Datei löschen.

## Zuerst prüfen (Opus): offene Punkte aus Paket 6b
6b ist gebaut und im Emulator angesehen. Folgendes war in `06b-rank-map.md` unklar oder offen; so steht es im Code. Prüfen und
entscheiden; was das Aussehen oder den Klang betrifft, den Inhaber fragen. Muss der fertige Code geändert werden, das vor dem
Löschen dieser Datei als eigenes kleines Paket für Sonnet festhalten (`docs/steps/06c-….md`, Zeile in `docs/STATUS.md`).
- **Großes Leuchten ohne gesammelte Wege:** Nach der Formel in Teil 5 (`total = 1,1 × Ausdehnung`) füllt die kleine Karte am Ende
  etwa 91 % der Breite. Der Entwurf zoomt auf die ganze Karte (1000 Einheiten), dort sind es etwa 67 %. Code: Paket (`Glow.frame`).
  Vergleich im Entwurf: `rang-und-leuchten.html?light#ns5`.
- **`Glow.metres`:** Das Paket nennt als Bezug „ersten Punkt nach Sortierung“ und „Mittel der kleinsten und größten Werte“.
  Code: das Mittel, auch für den Kosinus.
- **Ankunft bei „Animationen aus“:** Das Paket nennt den Ton nur für den Tipp. Code: Er spielt auch bei der Ankunft, wie im Entwurf.
- **Unterbrochene Ankunft:** Tipp oder `ON_STOP` melden sie als gesehen (`onShown`), das Verlassen der Seite nicht, sie läuft beim
  nächsten Mal noch einmal. Für 12 so lassen?
- **Farbe des App-Symbols je Rang:** Die alte Rang-Straße zeigte sie mit `settings.rankIcon` als Punkt neben jedem Rang, `RankView`
  nicht (im Paket nicht erwähnt). Braucht 12 das wieder?
- **Grenze 12 000 Stücke (`Glow.net`):** Vergröbert wird nur das äußere Raster. Ein sehr dichtes Netz innerhalb von `1,5 · near`
  kann darüber bleiben. In 8 mit echten Linien messen (Ruckeln beim Leuchten).

## Zuerst prüfen (Opus): offene Punkte aus Paket 5
Noch **nicht** entschieden. Code und Tests folgen `05-progress.md`. Vor dem Löschen dieser Datei entscheiden und, falls nötig, ändern.
- `Progress.MUNICIPALITY_DONE` wird nirgends verwendet: `state` rechnet für jedes Gebiet mit `DISTRICT_DONE` (auch für Gemeinden,
  siehe 8 und 12), und die Plakettenstufe 95 steht fest in `StickerFamily`. Verwenden oder streichen?
- Fehlen darf je Gemeinde `2 m + 0,000001 × Gesamtlänge`. Gibt es von einer Wegart weniger als das, steht sie in `full`, auch wenn
  nichts davon gesammelt ist: `percent` zeigt dann 100 bei `share` 0, auch ohne Hardcore. Soll `full` etwas Gesammeltes verlangen?

## Aus Paket 6
Entschieden, wo `06-storage.md` offen war (so steht es im Code):
- `deleteTrack`, `deleteAllTracks` und `removeWaiting` löschen auch beschädigte Dateien, sonst würde man Positionsdaten nicht
  mehr los. Alle anderen Änderungen lassen eine beschädigte oder neuere Datei unangetastet.
- `applyDeadlines` löscht zuerst liegengebliebene temporäre Dateien (`write-*.tmp`), weil darin Positionen stehen können.
- Vor dem Umbenennen wird jede Datei mit `fsync` geschrieben, damit ein Stromausfall keine leere Datei hinterlässt.
- Kennungen von Strecken und Wartepunkten haben höchstens 100 Zeichen.

Grenzen:
- Eine einzige beschädigte Strecken- oder Wartedatei lässt `tracks()` bzw. `waiting()` ganz scheitern, bei den Wartepunkten
  damit auch `nextRecording()` und `applyDeadlines()`. In 10 und 13 entscheiden, wie die App damit umgeht.
- Bricht ein Import beim Schreiben ab (Speicher voll), kann er halb übernommen sein. Ein zweiter Import holt den Rest nach,
  ohne doppelt zu zählen. In 13 die Meldung darauf auslegen.
- Der Speicher ist nur mit Tests auf dem JDK geprüft, nicht unter Android: beim ersten Anschluss an die App im Emulator
  ansehen.

## Zuerst selbst bauen (Opus): `core/Collector.kt`
Eine Strecke kann über mehrere, teils nicht geladene Kreise gehen. Eingabe: Segmente, Fortbewegungsart, gewählte Wegarten, geladene
Dateien. Ergebnis: Linien je Kreis und wartende Segmente je fehlendem Kreis. Genutzt von 7 (wartende Punkte), 9 (GPX), 10 (Aufnahme).
- `Districts.near` je Punkt; leer heißt außerhalb Deutschlands: Punkt verwerfen, Grenzübertritt merken.
- Ein Punkt wartet auf einen fehlenden Kreis nur, wenn dieser höchstens 500 m entfernt ist (Fehler der Umrisse 440 m) **und** im
  geladenen Netz kein Weg im Umkreis von 25 m liegt (`RoadNetwork.near`). Sonst fragt die App an jeder Kreisgrenze nach dem Nachbarn.
- An wartenden Stellen das Segment teilen, sonst füllt der Abgleich Lücken quer durch das falsche Netz. Wartende Stücke an beiden
  Enden um 3 Punkte verlängern; doppelt Gesammeltes ist unschädlich.
- **Bahn:** Bei einem Tunnel liegen zwischen zwei Punkten bis zu 12 km und 20 Minuten. Der Abgleich füllt das nur, wenn beide Punkte im
  selben Segment stehen und alle Kreise dazwischen geladen sind; sonst müssen beide Tunnelenden auf den fehlenden Kreis warten.
- Das Netz je Dateimenge und Fortbewegungsart behalten, nicht je Block neu bauen. Nur gewählte Wegarten zurückgeben.
- Dazu `RoadFile`: gespeicherte `Set<Line>` → Nummern der Stücke.

## 7 Regionen
- `BuildConfig.ROADS_URL` (Debug: `tools/emu.sh roads` auf diesem Rechner, geprüft erreichbar). Index `index-1.json`, 404 heißt „App aktualisieren“.
- Weitere Länder (Plan, Abschnitt 2) nicht bauen, aber nicht verbauen: Kennungen nie zerlegen außer an **einer** Stelle, die Kreis und
  Land einer deutschen Gemeinde liefert. Texte sagen „noch keine Wegedaten für diese Gegend“ statt „außerhalb Deutschlands“.
- Der Index wird nur auf Knopfdruck oder mit „automatisch laden“ geladen, nie beim Öffnen der Seite. Ein Download nach dem anderen, abbrechbar, läuft beim
  Seitenwechsel weiter. In eine temporäre Datei, höchstens so viele Bytes wie im Index, SHA-256 prüfen, probelesen, dann atomar umbenennen.
- Aktualisieren: neu lesen → `Relocation.find(neu, linien, alt)` → speichern → **danach** Datei umbenennen. Ein Absturz dazwischen
  schadet nicht. Aktualität über die SHA-256 der Datei, kein Zusatzfeld.
- 401 Kreise brauchen eine `LazyColumn` (`SubPage` scrollt selbst): neuer Baustein `ListPage`. Suche, gruppiert nach Land; Ländernamen als Texte.
- Danach wartende Punkte abgleichen, `Progress.done` neu rechnen, `setDone`.
- Feld `files` im Index (`docs/data-format.md`) von Anfang an lesen und testen: fehlt es, liegen die Dateien neben dem Index; nur `https`, sonst
  Index ablehnen. Zeigt es auf einen anderen Rechner als `ROADS_URL`, nennt die Seite „Regionen“ dessen Namen, und automatisch wird erst
  nach einer neuen Zustimmung geladen.
- **Automatisch laden** (Plan 4.1): neuer Schalter in `AppSettings`, Schlüssel `"auto_roads"`, Standard aus, bis die Einführung gefragt hat.
  - Auslöser: Es gibt wartende Punkte, die App ist offen und keine Aufnahme läuft. Nie aus dem Dienst. Dann auch den Index laden.
    Fehler: Punkte bleiben liegen (30 Tage), Hinweis mit „Erneut versuchen“, keine Schleife.
  - Automatisch Geladenes in `cacheDir/roads` (Android darf es löschen, das muss überall wie „nicht geladen“ gelten), Behaltenes und
    von Hand Geladenes in `filesDir/roads`. „Behalten“ verschiebt nur.
  - Über 50 MB: löschen, was gerade weder für wartende Punkte noch für die Zusammenfassung oder den Kartenausschnitt nötig ist, sonst
    in zufälliger Reihenfolge. **Keine Zeit der letzten Nutzung speichern**, auch kein Dateidatum (auf 0 setzen): Es verriete, wann man wo war.
  - Kreis ohne Datei auf der Karte: Knopf „Wege laden“, nicht von selbst beim Verschieben.
  - Vorher messen: `Relocation.find` ohne `alt` über ein Jahr Kartenänderungen. Sind deutlich mehr als 2 % falsch, dem Inhaber zeigen.

## 8 Karte
- Fertig und im Emulator angesehen: Ebenen, Zoomgrenze, Schraffur, Antippen eines Kreises, hell/dunkel, online/offline, keine Kacheln auf dem Gerät.
- Es fehlen: Zustand der Kreise (`Progress.state`), Wege im sichtbaren Ausschnitt, Antippen eines Wegs, Entfernen, Lücken, eigener Standort.
- **Kreise zuerst liefern, Wege später.** Zusammen mit 19 000 Linien erschienen sie im Emulator erst nach 6 s. Vorbereitung der Linien
  dort rund 2 s, deshalb Ausschnitt, Verketten zusammenhängender Stücke und Vereinfachen auf 1 dp.
- Zoom 10 und 11 zeigen nur Gesammeltes: aus den gespeicherten Linien zeichnen, ohne Wegedateien zu lesen. Sonst höchstens die
  nötigen Dateien lesen und wenige im Speicher halten.
- Kamera: `MapState.isCameraMoving`, `viewport?.visibleBounds`, `cameraPosition.zoom`. `onClick` der Ebenen liefert Eigenschaften der Fläche.
  Das Antippen kommt wegen des Doppeltipps leicht verzögert an.
- `celebrations.roads` (Paket 6b) mit den gespeicherten Linien aller Kreise verbinden, erst beim Aufruf lesen.
- Kreise als Text für TalkBack: Die Karte ist nur ein Bild, dieselben Angaben stehen auf der Seite „Fortschritt“.

## 9 bis 14
- 10: Reine Logik in `core/Recorder.kt` (Blöcke 5 min mit 60 s Überlappung, Stillstand 2 min / 20 min / 2 h, Nacht, Grenze), der Dienst
  verbindet nur. Nach diesem Paket ein Review mit Opus.
- 10, Bahn: Die Überlappung der Blöcke muss immer den letzten Punkt vor einer Empfangslücke enthalten, sonst fehlt der Tunnel. Ein Block
  endet nie in einer Lücke. **Kein Empfang ist kein Stillstand:** In einem S-Bahn-Tunnel darf die Aufnahme nicht pausieren oder enden.
- 10 und 11: Fortbewegungsart „Bahn“ / “Train”, Symbol `train` von Pictogrammers (fehlt noch). Kurztext: „Zug, S-Bahn und Tram, keine U-Bahn“ /
  “Trains, suburban trains and trams, no underground”. Tipp dazu: am Fenster ist der Empfang besser.
- 9: Androids XML-Parser im Emulator mit GPX 1.0, 1.1 und DOCTYPE prüfen.
- 8 und 12: Zustand immer über `Progress.state(…, settings.kinds, settings.hardcore)`, Gemeinden mit `setOf(STREET)`. Prozente nur über `percent`.
- 13: Schalter „Hardcore-Modus“ / “Hardcore mode” bei den Wegarten, Standard aus. Kurz: „Abgeschlossen erst bei 100 %“ / “Complete only at 100 %”.
  Hinter dem (i): sonst reichen 95 %; gesperrte Wege und Empfangslücken können 100 % verhindern; neue Wegedaten können einen
  Kreis wieder öffnen; Plaketten und Ränge bleiben gleich. Nicht in die Einführung.
- 13: Texte des CHANGELOG über `Changelog.parse`; „Unreleased“ in der App nicht zeigen. Sprachwechsel: `recreate()`.
- 11: App-Verknüpfung „Aufnahme starten“ neben der Kachel. Zusammenfassung mit `celebrations`, erst wenn die App offen ist, nie aus
  dem Dienst.
- 12: Plakettenheft; Dialog bei neuer Plakette oder neuem Rang nach etwa 1,8 s; `showRankIcon` mit dem echten Rang; „Nächstes Ziel“;
  Teilen als Bild. Widget mit Rang und Kilometern ohne Orte, Vorlage in Plate Quest: `PlateWidget.kt`, `layout/widget.xml`, `layout-v31`.
  Rang-Seite: `RankView` aus Paket 6b mit `settings.shownRank`, dazu `rankName`.
- 13: Die Einstellungen sind eine Liste von Unterseiten (`SettingsPage.kt`, `SettingsGroup`), **gruppiert und benannt wie in Plate Quest**.
  Gebaut: `LOOK`, `COLLECTING` (Gamification, Tagesserie), `EFFECTS`, `ABOUT`, darunter `GALLERY` (`parent = ABOUT`). Neu dazu:
  - `COLLECTING`: oben Wegarten (vier; „Schienen“ / “Railways”, hinter dem (i): keine U-Bahn, weil es im Tunnel keinen Empfang gibt) und Hardcore-Modus.
  - `RECORDING` „Aufnahme“ / “Recording” nach `COLLECTING`: Fortbewegungsart, Genauigkeit, Strecken speichern. Gibt es in Plate Quest nicht.
  - `ONLINE` „Karten und Updates“ / “Maps and updates” vor `EFFECTS`: Wegedaten automatisch laden / “Load road data automatically”, Online-Karten, Nach Updates suchen, „Jetzt nach Updates suchen“.
  - `ABOUT`: vor der Galerie Import & Export, Lizenzen, Neuigkeiten (je `parent = ABOUT`), nach ihr GitHub, zuletzt die Version.
  - Unter der Liste mit `SectionTitle`: „Rückmeldung“ (Problem melden), „Einführung“ (erneut zeigen), „Zurücksetzen“ (Einstellungen, App).
- 13: **Texte aus Plate Quest übernehmen**, gleiche Schlüssel, nur „Kennzeichen“ und „Funde“ tauschen: `online_maps*`, `update_*`, `import_export`,
  `export_*`, `import_*`, `licences*`, `licence_*`, `changelog`, `github_link`, `report_problem*`, `feedback_section`, `introduction`,
  `repeat_welcome`, `reset_*`, `onboarding_*`, `welcome_*`. Die Anleitung listet sie fertig auf, damit Sonnet nicht nachschlagen muss.
- 11: Ist eine Aufnahme fertig, einmal `rememberTick()`; so steht es im Text der Vibration. 12: „Tagesserie“ / “Day streak” heißt sie überall.
- 13: Neuigkeiten, „Jetzt suchen“, Problem melden, Lizenzen, Einstellungen und App zurücksetzen, klare Meldung bei beschädigter Datei.
- 14: Breite Bildschirme. `tools/build.sh lint` ohne unbenutzte Symbole.
- 14: Screenshots ins README, in `docs/screenshots/`: Karte weit weg und nah, Aufnahme, Fortschritt mit wachsender Karte, Kartenleuchten; hell und
  dunkel. **Nur mit simulierten Fahrten im Emulator**, nie mit echten Wegen des Inhabers: Sie würden zeigen, wo jemand unterwegs ist.

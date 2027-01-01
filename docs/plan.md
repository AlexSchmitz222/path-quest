<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Wegeatlas (Path Quest) – Projektplan

Stand 2026-12-25. Dieser Plan ist ohne den Chat verständlich, in dem er entstanden ist. Die persönlichen Regeln des
Inhabers (`~/.claude/CLAUDE.md`) gelten zusätzlich und werden hier nicht wiederholt.

## 1. Ziel

Eine Android-App, die **gefahrene und gelaufene Straßen und Wege sammelt**, so wie die Karte in Forza Horizon 5
zeigt, wo man schon war. Gebiete (Gemeinden, Kreise, Länder) sind nur die Gliederung des Fortschritts; Gebiete
sammeln kann man im Kennzeichenatlas (`plate-quest`). Alles funktioniert offline, online kommt nur mehr Karte dazu.

**Leitlinien:** Datensparsamkeit und Batteriesparsamkeit gehen vor. Routenverläufe sollen möglichst nicht sichtbar
sein.

## 2. Entscheidungen

| Thema | Entscheidung |
|---|---|
| Name | Deutsch **Wegeatlas** (seit 29.12.2026, vorher „Streckensammler“), Englisch **Path Quest** (seit 27.12.2026, früher „Route Quest“); Abschnitt 11 |
| Application ID | `io.github.alexschmitz222.pathquest` |
| Ordner | `~/Documents/Projects/Android/path-quest` (`route-quest` und `route-atlas` sind nur noch Links darauf) |
| Repos | `path-quest` (App) und `path-quest-roads` (nur Wegedaten, ODbL) |
| Logo | Kachel Braun `#865e3c`, weißes MDI-Icon `map-marker-path` |
| Fortbewegung | Auto/Motorrad, Fahrrad, zu Fuß, Bahn (Zug, S-Bahn, Tram) |
| Wegedaten | je Region laden, von selbst nach der Aufnahme (Schalter) oder von Hand, danach offline; Version 1 nur Deutschland |
| Wegarten | der Nutzer wählt, was er sammelt: Straßen, Feld- und Waldwege, Fuß-, Rad- und Wanderwege, Schienen (ohne U-Bahn) |
| Karte | offline nur das Wegenetz; online zusätzlich eine vollständige Karte darunter |
| Online-Karte | Frage in der Einführung, bis zur Antwort aus |
| Fortschritt | nach Länge (je Wegart getrennt), dazu fertige Straßen je Gemeinde |
| Plaketten | viele, mit Rängen, nicht getrennt nach Fortbewegungsart |
| Strecken speichern | Schalter, **standardmäßig aus** |
| Sichtschutz (App-Sperre, Screenshot-Blockade, Zuhause-Zone) | keiner |
| GPS-Genauigkeit | Schieberegler: **Sparsam (Standard)**, Ausgewogen, Genau |
| Hardcore-Modus | Schalter, **standardmäßig aus**: Kreise und Gemeinden gelten erst bei 100 % als abgeschlossen |
| Karte weit weg | unter Zoom 10 keine Straßen mehr, nur noch Kreise: leer, schraffiert, farbig |
| Stillstand | nach 20 Minuten pausieren, erst nach 2 Stunden beenden; automatische Aufnahmen enden schon nach 20 Minuten |
| Automatisch aufnehmen | startet von selbst, auch bei geschlossener App, mit Benachrichtigung; **abschaltbar**, in der Einführung auf „An“ vorausgewählt |
| „Nebel“ (abgedunkelte Karte) | entfällt, die eingefärbten Wege zeigen, wo man war |

**Nicht in Version 1:** andere Länder, Routenplanung, Android Auto, Cloud oder Konto, Teilen von Karten oder
Strecken mit anderen, Austausch mit dem Kennzeichenatlas, Import aus anderen Apps (außer GPX).

**Langfristig: Europa, dann weltweit.** Version 1 bleibt bei Deutschland, soll aber nichts verbauen:
- **Schon offen:** Koordinaten, Abgleich, Wegarten, gesammelte Linien und das Dateiformat gelten überall.
- **Kennungen:** Ohne Kürzel heißt Deutschland (`09182`). Jedes weitere Land bekommt seinen ISO-Code davor (`AT-704`). Damit bleibt
  alles Gespeicherte gültig und nichts überschneidet sich.
- **Zu bauen, Land für Land:** Zuordnung zu Gemeinde und Region aus den OSM-Grenzen (jedes Land gliedert anders), eigene Umrisse, je
  Land ein Index und ein Release (GitHub erlaubt höchstens 1000 Dateien je Release).
- **Umrisse** anderer Länder aus OSM bauen und mit den Wegedaten laden, nicht in die App packen: BKG gibt es nur für Deutschland, und
  die App bliebe klein.
- **Reihenfolge:** zuerst Österreich und die Schweiz, dann Europa, dann der Rest. Vorher an einem Land messen: Größe, Bauzeit, Güte der
  OSM-Daten.
- **Später klären:** Linien über den 180. Längengrad, sehr große Regionen, Kreise als Einheit auf der Weltkarte.

**Warum eine eigene App:** Der Kennzeichenatlas verspricht, nie selbst den Standort zu verfolgen. Ein Rekorder
braucht einen Vordergrunddienst mit Standort, und die Wegedaten brauchen eine eigene Lizenz.

## 3. Datensparsamkeit

- GPS-Punkte werden während der Aufnahme in Blöcken (alle paar Minuten) abgeglichen und dann verworfen.
- **Wartende Punkte:** Fehlen Wegedaten, bleiben die Punkte dieser Region liegen, bis sie geladen und abgeglichen
  ist: ohne Uhrzeit (nur Sekunden seit Beginn), mit dem Tag, damit sie **nach 30 Tagen gelöscht** werden können. Die
  App zeigt sie an und kann sie auch sofort löschen. Punkte außerhalb Deutschlands werden sofort verworfen.
- **Gesammelte Wegstücke:** nur ihre Lage, **ohne Uhrzeit, Datum, Reihenfolge und Fortbewegungsart**. Die Datei ist
  nach Koordinaten sortiert, damit auch ihre Reihenfolge nichts verrät.
- **Nur gewählte Wegarten** werden gespeichert. Wer eine Art später einschaltet, fängt dort bei null an. Beim
  Abwählen fragt die App, ob das bisher Gesammelte dieser Art gelöscht wird.
- **Die letzte Aufnahme** (siehe 4.3) liegt bis zu 24 Stunden lang getrennt vom Rest, damit sie sich verwerfen lässt. Fristen werden beim
  Öffnen der App und beim Start einer Aufnahme geprüft, auch beim automatischen.
- **Summen für Plaketten:** Kilometer, Zahl der Aufnahmen, längste Aufnahme, Zahl der Aktivtage, aktuelle und längste
  Serie, letzter Aktivtag. Keine Liste der Tage.
- **Automatisch aufnehmen:** In Bereitschaft ist der Standort aus, nur der Bewegungssensor ist gestellt. Punkte der kurzen Suche danach
  liegen im Arbeitsspeicher und verschwinden, wenn niemand unterwegs ist. Nie ohne Benachrichtigung.
- **Strecken speichern** (aus): Gilt für eigene Aufnahmen; ein Import fragt selbst.
  Eingeschaltet gibt es zusätzlich Streckenliste, Detail und GPX-Export. Beim
  Ausschalten fragt die App, ob vorhandene Strecken gelöscht werden.
- Kein Cloud-Backup. Die direkte Übertragung auf ein neues Gerät durch Android ist erlaubt (Inhaber, 29.12.2026) und nimmt nur den Ordner
  `data` und `settings.xml` mit, dasselbe wie ein Backup; Regeln in `data_extraction_rules.xml` (ab Android 12) und `full_backup_content.xml`
  (Android 10 und 11). Sonst Sicherung nur als Export durch den Nutzer.
- Netz nur auf Wunsch: Region laden, von Hand oder mit dem Schalter automatisch (verrät GitHub grob die Gegend), Online-Karte (verrät dem Kartenserver den
  Ausschnitt), Update-Prüfung. Das steht so in der Einführung; Karte und automatisches Laden sind bis zur Antwort aus. Die Update-Prüfung
  ist standardmäßig an, sobald die Einführung ihren Schalter gezeigt hat.
- Der Kachel-Zwischenspeicher von MapLibre auf dem Gerät ist aus, weil er angesehene Gegenden verrät. Er
  liegt nur im Arbeitsspeicher (im Emulator geprüft: keine Dateien nach der Online-Karte).
- Grenze: Die eingefärbte Karte zeigt weiterhin, **wo** man war, auch rund ums Zuhause.

## 4. Wege sammeln

### 4.1 Wegedaten
`tools/roads/build.py` baut aus dem Geofabrik-Auszug (OpenStreetMap) je Kreis eine Datei und dazu einen Index. Format:
`docs/data-format.md`. Leser: `RoadFile.kt`.

- **Kennungen:** Gemeinde = 8-stelliger Amtlicher Gemeindeschlüssel, Kreis = die ersten 5 Stellen, Land = die ersten
  2. Dieselben 5 Stellen tragen die Kreisumrisse in der App. Die Zuordnung nutzt die genauen Grenzen aus OSM.
- **Vier Wegarten:** Straßen; Feld- und Waldwege (mit Wirtschafts- und Zufahrtswegen); Fuß-, Rad- und Wanderwege; Schienen.
- **Schienen:** Eisenbahn, S-Bahn, Tram, Schmalspur, Berg- und Museumsbahnen. **Keine U-Bahn:** In München liegen 176 von 196 km
  Gleis im Tunnel, ohne Empfang ließe sich ein Kreis nie abschließen. Ebenso nicht: Güter-, Werks- und Militärgleise, Rangiergleise,
  Stillgelegtes. Parallele Gleise bis 25 m Abstand sind eine Strecke, GPS kann sie nicht unterscheiden. Ausweichgleise und Weichen
  dienen nur dem Abgleich. Eine fünfte Wegart bräuchte ein neues Dateiformat.
- **Nebenlinien:** Bei getrennten Richtungsfahrbahnen ist eine Seite die Hauptlinie. Begleitende Rad- und Gehwege
  gehören zur Straße daneben. Der Abgleich nutzt alle Linien, **gesammelt, gezählt und eingefärbt wird nur das
  Hauptstück**. Eigenständige Wege bleiben eigene Wege.
- **Nicht enthalten:** Grundstückszufahrten, Fahrgassen auf Parkplätzen, Plätze, Wege in Gebäuden und alles, was man
  nicht betreten oder befahren darf.

**Immer alle Wegarten laden.** Die Auswahl des Nutzers bestimmt nur, was gesammelt, gezählt und hervorgehoben wird, nicht
was geladen wird. Fehlen die Wege, ordnet der Abgleich einen Spaziergang im Park der nächsten Straße zu: Gemessen wären
dann zu Fuß 11 bis 18 % der gesammelten Straßen falsch statt höchstens etwa 2 %. Gespart würden je Kreis nur 0,4 bis 0,9 MB.

**Verteilung.** Anhänge der Releases im eigenen Repo `path-quest-roads`. Es muss getrennt sein: Die Update-Prüfung
der App fragt nach dem neuesten Release und bekäme sonst die Wegedaten. Land und Formatversion stehen im Namen des Index
(`index-DE-1.json`); findet eine ältere App ihren Index nicht mehr, bittet sie um ein App-Update. Geladene Regionen
funktionieren weiter. Beide Repos müssen öffentlich sein. Neu gebaut wird etwa vierteljährlich.

**Weitere Länder** (Wunsch des Inhabers, 29.12.2026) gehen später, ohne Veröffentlichtes zu ändern: ein Index und eigene Releases je Land
(`DE-2026-12-27`), Schlüssel mit Länderkürzel (`AT-70416`). Das neueste Release trägt immer die Indexe aller Länder. Was ein neues Land
braucht, steht in `docs/data-format.md`.

**Warum Dateien statt JSON-API:** Miesbach hat als Datei 0,7 MB, dieselben Daten als JSON 1,7 MB gepackt und 9,2 MB entpackt. GitHub Pages
erlaubt je Seite 1 GB und etwa 100 GB Datenverkehr im Monat, Releases haben keine solche Gesamtgrenze. Die App braucht nur statische
Dateien über HTTPS; die Adresse des Index steht an einer Stelle (`ROADS_URL`).

**Umzug ohne App-Update:** Der Index bleibt auf GitHub und darf mit `files` auf einen anderen Speicherort zeigen (eigene Nextcloud, Webserver).
Die Prüfsummen kommen weiter von GitHub. Der Betreiber dieses Servers sieht dann IP-Adresse und Kreis, deshalb nennt die App ihn beim Laden.
Start mit GitHub, ein eigener Server erst bei Bedarf: Bei GitHub sieht der Inhaber keine IP-Adressen, nur die Zahl der Downloads je Datei.
GitHub Pages hilft davor nicht als Proxy: Es liefert nur feste Dateien, und nach einer Weiterleitung fragt das Handy den Server doch direkt.

**Automatisch laden** (Schalter „Wegedaten automatisch laden“, Frage in der Einführung, dort „An“ vorausgewählt):
- **An:** Nach einer Aufnahme lädt die offene App die fehlenden Kreise und gleicht die wartenden Punkte ab. Automatisch Geladenes belegt
  höchstens 50 MB, dann räumt die App auf. Jede Region lässt sich fest behalten.
- **Nachträglich eingeschaltet** holt sie das für alle wartenden Fahrten nach. Ein Fehlversuch beendet nur diesen Anlauf: Beim nächsten Öffnen,
  Einschalten oder Import versucht sie es wieder.
- **Aus:** Regionen lädt der Nutzer selbst, sie bleiben, bis er sie löscht.
- **Nie während der Aufnahme** (sonst sähe GitHub live den Kreis, und es kostet Akku) und **immer ganze Kreise** (kleinere Stücke
  verrieten den Ort genauer).
- Gesammeltes und Zahlen hängen nicht an der Datei. Sie dient dem Abgleich und zeigt die noch fehlenden Wege.
- Fehlt bei neuen Wegedaten die alte Datei, wird nur über die Lage neu zugeordnet. Gemessen über ein Jahr Kartenänderungen (09162, 09182,
  09184): 97,5 bis 100 % bleiben erhalten, 0,3 bis 2,3 % kommen fälschlich dazu, also fast so gut wie mit der alten Datei.

**Welche Region?** Die Kreisumrisse in der App sind stark vereinfacht (Abweichung bis etwa 440 m). Sie bestimmen nur,
welche Region **angeboten** wird: jede, deren Umriss höchstens 1 km von einem Punkt entfernt ist. 22 Kreisnamen gibt
es doppelt (etwa München), deshalb steht überall „Stadt“ oder „Landkreis“ dabei.

**Größe (gemessen):** Miesbach 0,7 MB, München 2,1 MB, alle 23 Kreise Oberbayerns 18,2 MB, davon Schienen 0,3 MB (1 830 km). Hochgerechnet auf ganz
Deutschland etwa 300 bis 360 MB. Der Bau dauert für Oberbayern rund eine Minute.

### 4.2 Abgleich (`core/`, `Matcher.kt`)
- Gesucht wird der **wahrscheinlichste zusammenhängende Weg im Netz** zur ganzen Punktfolge (Hidden-Markov-Modell,
  Viterbi). Eine einfache Abstandsregel reicht nicht: Bei 10 s und 130 km/h liegen rund 360 m zwischen zwei Punkten.
- Lücken bis 1,5 km (Bahn: 12 km, wegen der Tunnel) werden entlang des Netzes gefüllt, wenn der Weg höchstens etwa doppelt so lang ist wie die Luftlinie.
- Die Fortbewegungsart begrenzt die erlaubten Stücke: „Bahn“ nutzt nur Schienen, alle anderen nie. So landet eine Zugfahrt nicht auf
  der Straße daneben. Einbahnstraßen gelten nur fürs Auto.
- Ein Stück zählt, wenn mindestens 80 % seiner Länge auf dem gefundenen Weg liegen.
- **Blöcke von 5 Minuten, 60 Sekunden überlappend.** Ohne Überlappung gehen zu Fuß 5 bis 7 % verloren.

**Gemessen** mit simulierten Fahrten durch das echte Wegenetz (der wahre Weg ist bekannt), normaler Empfang:

| | Stadt gefunden | Stadt falsch | Land gefunden | Land falsch |
|---|---|---|---|---|
| Auto, 2 bis 10 s | 98–99 % | 0,4 % | 99 % und mehr | 0,2 % |
| Fahrrad, 1 bis 6 s | 99 % | 0,5 % | 99 % und mehr | unter 0,1 % |
| Zu Fuß, 1 bis 5 s | 96–98 % | 2–5 % | 99 % | 0,6 % |
| Bahn, 2 bis 10 s | 99 % und mehr | 0,2–0,3 % | 99 % und mehr | unter 0,1 % |

Bahn bei schlechtem Empfang: 98 % gefunden, 1 % falsch. Der Stammstreckentunnel der S-Bahn München wird bei 12 Minuten ohne Empfang zu
98 % richtig gefüllt (simuliert). **Offen:** Wie stark Zugfenster den Empfang dämpfen, zeigt erst eine echte Fahrt.

Bei schlechtem Empfang steigt der Fehler zu Fuß in der Stadt auf etwa 5 % (bis Paket 15d: 9 %). **Der Abstand der Messungen ändert die
Trefferquote kaum.** Rund 80 öffentliche echte Spuren passen zur angenommenen Ungenauigkeit (Median 2 bis 3,5 m).
Grenze: Die Simulation bleibt auf bekannten Wegen; eine echte Fahrt mit bekanntem Weg fehlt noch.
Wiederholen: `./gradlew -q :core:matchReport -PreportArgs="ORDNER 09162 110 walk 42"` (Wege, Fortbewegungsart oder `all`, Startwert).

### 4.3 Speichern und Zählen
- Gespeichert wird die Linie der gesammelten Hauptstücke mit ihrer Wegart, je Kreis (keine OSM-Nummern).
- **Neue Wegedaten:** `Relocation.find(neu, linien, alt)` ordnet über die Lage neu zu. Die alte Datei wird erst danach
  gelöscht: Was sich nicht geändert hat, behält so seinen Stand. Gemessen über ein Jahr Kartenänderungen bleiben 95 bis
  99 % erhalten, 0,3 bis 2 % kommen fälschlich dazu. Schienen: 99 % und mehr, höchstens 1 % falsch; sie dürfen bis 25 m entfernt liegen,
  weil nach einer Änderung ein anderes der parallelen Gleise zählen kann.
- Prozent = gesammelte Länge / Gesamtlänge. Gesammelte Länge zählt sofort, auch bei halb begangenen Straßen.
- Eine **Straße** ist ein Name innerhalb einer Gemeinde, fertig ab 90 % ihrer Länge („37 von 214 Straßen“). Wege und
  Straßen ohne Namen zählen nur nach Länge.
- Eine **Gemeinde** ist komplett ab 95 % ihrer Straßenlänge (im Hardcore-Modus erst bei 100 %). Die anderen Wegarten zählen dafür nicht.
- Wird eine Region gelöscht, bleiben Gesammeltes und erreichte Zahlen erhalten, nur die Karte zeigt sie nicht mehr.
- **Verwerfen:** Eine Aufnahme ist mit ihrem Ende gesammelt, ohne Bestätigung (Inhaber, 30.12.2026; vorher erst nach „Behalten“). Bis die
  nächste beginnt, höchstens 24 Stunden lang, lässt sie sich verwerfen. So lange liegt sie getrennt vom Rest und wird überall
  mitgezählt; beim Verwerfen ist also nichts zurückzurechnen. Ihre Plaketten, wartende Punkte und eine gespeicherte Strecke verschwinden mit.
- **Entfernen:** Auf der Karte lässt sich ein gesammelter Weg antippen und entfernen: das zusammenhängende gesammelte Stück der Straße, mit
  „Rückgängig“. Summen bleiben unverändert.

### 4.4 Karte
Eine bewegliche MapLibre-Karte für beide Modi. Offline: leerer Hintergrund, die Wege der gewählten Arten grau,
gesammelte farbig **und breiter** (nie nur über die Farbe), ohne Beschriftung; ein Antippen zeigt den Straßennamen.
Online: dieselben Linien über der Basiskarte (VersaTiles).

**Nie alles auf einmal zeichnen.** Die App liest aus den Wegedateien nur den sichtbaren Ausschnitt plus 25 % Rand und gibt
ihn als GeoJSON an MapLibre, auf 1 dp vereinfacht und außerhalb des Hauptthreads berechnet. Neu berechnet wird erst, wenn
die Karte still steht und der Rand verlassen oder die Zoomstufe gewechselt ist.

| Zoom (512er-Kacheln) | Graue Linien | Münchner Innenstadt, Linien / Punkte |
|---|---|---|
| ab 14 | alle gewählten Wegarten | 8 400 / 17 700 |
| 13 | alle Straßen | 10 200 / 20 600 |
| 12 | Hauptstraßen und Bahnstrecken ohne Tram (`RoadFile.major`) | 7 300 / 14 700 |
| 10 und 11 | keine, nur Gesammeltes | – |
| unter 10 | **gar keine Wege, auch nichts Gesammeltes: nur noch die Kreise** | 401 Flächen |

**Kreise (unter Zoom 10)**, wie im Kennzeichenatlas:

| Darstellung | Bedeutung |
|---|---|
| nicht farbig (nur Umriss) | nichts gesammelt |
| schraffiert (schräge Linien auf blasser Fläche) | mindestens ein Stück gesammelt, aber noch nicht abgeschlossen |
| farbig (voll gefüllt) | abgeschlossen: in **jeder** gewählten Wegart mindestens 95 % der Länge |

Genau 100 % wären praktisch nicht erreichbar (Empfangslücken, gesperrte Wege), deshalb dieselben 95 % wie bei der Gemeinde.
Wer es genau will, schaltet den **Hardcore-Modus** ein: Dann muss wirklich jedes Stück gesammelt sein, für Kreise wie für Gemeinden.
Fertige Straßen, Plaketten und Ränge bleiben davon unberührt, Umschalten kostet also nichts. „100 %“ zeigt die App in beiden
Modi nur, wenn nichts mehr fehlt.
Der Stand kommt aus den gespeicherten Zahlen je Gemeinde und dem Index, also auch ohne geladene Region. Ohne Index (nie
online gewesen) gibt es nur „leer“ und „schraffiert“. Antippen zeigt Name, Zustand als Wort und Prozent je Wegart. Unter
der Online-Karte gilt dasselbe, nur blasser, damit sie lesbar bleibt. Berechnung: `Progress.state` (`05-progress.md`).

Gesammeltes erscheint ab Zoom 10 immer, darunter nie. Die Grenzen stehen als Konstanten an einer Stelle. Auf einem echten Handy ist das
Tempo **nicht gemessen**; die Obergrenze von rund 10 000 Linien ist deshalb bewusst vorsichtig.

**Lücken in der Nähe** (zuschaltbar): fehlende Stücke in Straßen, die schon zu mindestens 70 % gesammelt, aber nicht
fertig sind, werden gestrichelt hervorgehoben. Der Standort wird dafür nur bei offener Karte genutzt und nicht
gespeichert.

## 5. App

### 5.1 Aufbau
`core/` ist reines Kotlin ohne Android-Importe und mit Unit-Tests, `app/` enthält alles Android-Eigene. Datentypen,
Filter und GPX stehen in `docs/steps/01-tracks.md` und `02-gpx.md`, Zählen und Speichern in `05-progress.md` und
`06-storage.md`.

### 5.2 Aufnahme und Batterie
- Vordergrunddienst `RecordingService` (Typ `location`), `LocationManager` mit GPS, keine Play-Dienste.
- Schieberegler mit drei beschrifteten Stufen und einem Satz zum Verbrauch. Startwerte:

  | Stufe | Auto, Bahn | Fahrrad | zu Fuß |
  |---|---|---|---|
  | Sparsam (Standard) | 10 s | 6 s | 5 s |
  | Ausgewogen | 5 s | 3 s | 3 s |
  | Genau | 2 s | 1 s | 1 s |

  **Tempo und Ladegerät** (29.12.2026, `Pace`): Auto und Bahn messen etwa alle 75 m, am Ladegerät alle 40 m, nie seltener als oben. Gemessen,
  Auto, Stufe „Sparsam“, normaler Empfang, fest → nach Tempo: gefunden 98,3 → 99,0 % (Stadt) und 97,8 → 99,6 % (Land), gezählte Strecke −6,6 → −0,9 %
  und −4,6 → −1,0 %. Am Ladegerät kaum mehr. Zu Fuß und mit dem Rad bleibt der Abstand: Jede Sekunde gemessen wäre die Strecke zu Fuß 2,5-mal so lang.

  Wann eine automatische Aufnahme beginnt, hängt nicht von der Stufe ab (30.12.2026). Mit der neuen Startregel hätten 60, 40 oder 30 s Pause
  9 von 10 Starts nach 72, 56 oder 50 s gebracht, bei fast gleich viel Empfänger; es gilt eine Pause von 40 s für alle.

  Die Trefferquote ist bei allen Stufen fast gleich (4.2), deshalb ist „Sparsam“ der Standard. Der Akkuverbrauch lässt sich ohne echtes Handy
  nicht messen und wird im README als ungemessen genannt.
- Punkte gebündelt liefern lassen (ab Android 12 möglich, vorher einzeln). Kein dauerhaftes Wachhalten, keine
  Live-Karte.
- **Stillstand:** Nach 2 Minuten nur noch eine Messung je Minute. Nach **20 Minuten** Pause: GPS aus, der
  Bewegungssensor weckt die Aufnahme wieder, die Benachrichtigung zeigt „Pausiert“. Nach **2 Stunden** endet die
  Aufnahme mit einem Hinweis (ungenauer Alarm, kein zusätzliches Recht). Ohne Bewegungssensor bleibt es bei einer
  Messung je Minute.
- **Kein Empfang ist kein Stillstand:** Im S-Bahn-Tunnel läuft die Aufnahme weiter. Erst nach 30 Minuten ohne jeden Punkt (Tiefgarage)
  pausiert sie.
- Laufende Benachrichtigung mit „Stopp“. Noch nicht abgeglichene Punkte werden blockweise gesichert; eine
  unterbrochene Aufnahme wird beim nächsten Öffnen angeboten („fortsetzen oder beenden“).
- **Schnellstart:** Kachel in den Schnelleinstellungen (`TileService`). Sie öffnet die App und startet dort die
  Aufnahme, ohne Standortrecht im Hintergrund.
- Rechte im Manifest: `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` (muss mit angefragt werden),
  `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`, `INTERNET`, dazu
  `ACCESS_NETWORK_STATE`, das MapLibre mitbringt und braucht. Nur für das automatische Aufnehmen:
  `ACCESS_BACKGROUND_LOCATION`, `RECEIVE_BOOT_COMPLETED` und `WAKE_LOCK` (30.12.2026: nur während einer Suche, höchstens 3 Minuten; sonst liefe
  der Empfänger bis zum verspäteten Wecker weiter). Von Hand braucht es alle drei nicht: Die Aufnahme beginnt bei sichtbarer App und läuft
  mit Bildschirm aus weiter.
- **Pflicht ist nur der genaue Standort.** Fehlt er oder wurde nur der ungefähre erlaubt, bleibt die Aufnahme aus, mit
  einem Satz Begründung. Ohne Benachrichtigungsrecht läuft sie trotzdem; die App weist einmal darauf hin.

**Automatisch aufnehmen** (entschieden am 27.12.2026, Pakete 11b und 11c; Startregel und Benachrichtigung neu entschieden am 30.12.2026, Pakete 16a bis 16c):
- **Ablauf:** Bereitschaft (Standort aus) → der Bewegungssensor meldet → kurze Suche mit GPS → wer sich wirklich entfernt, wird
  aufgenommen, und eine Benachrichtigung sagt es, mit „Stopp“ und „Verwerfen“ → Ende nach 20 Minuten Stillstand → Bereitschaft.
  Regel und Schwellen (30.12.2026): `docs/steps/16a-start-rule.md`. Messung: `docs/STATUS.md`, „Neue Startregel“.
- **Auch bei geschlossener App** und nach einem Neustart des Handys. Dafür verlangt Android den Standort „Immer zulassen“.
- **Preis:** Solange die App bereit ist, zeigt Android eine leise Dauerbenachrichtigung. Ohne sie gäbe es nur wenige Positionen je Stunde,
  und die meisten Fahrten begännen zu spät oder gar nicht. Google-Dienste, die es anders könnten, nutzt die App nicht.
- **Schalter** auf „Aufnehmen“, in den Einstellungen und in der Einführung, dazu „Ausschalten“ in der leisen Benachrichtigung. Aus heißt: kein
  Dienst, kein Sensor. Nach „Stopp“ von Hand beginnt 20 Minuten lang keine neue Aufnahme.
- **Fortbewegungsart** erkennt die App selbst, je Block von 5 Minuten: am Tempo (oberes Viertel über mindestens 30 s) und, wo das nicht
  reicht, daran, welches Netz besser zu den Punkten passt. Bis 9 km/h zu Fuß, bis 24 Fahrrad oder Bahn, bis 45 Auto, Fahrrad oder Bahn,
  darüber Auto oder Bahn. Straßen müssen 5 m besser passen als Schienen, weil neben Schienen fast immer irgendeine Straße liegt. Über
  31 km/h muss das Fahrrad 3 m besser passen als das Auto, weil es auch den Radweg daneben nehmen darf. Wechsel nur mit einem Fußweg
  dazwischen oder wenn ein anderes Netz klar besser passt. Startwert 32 km/h fürs Fahrrad verworfen: Autos in der Stadt und Straßenbahnen
  liegen oft darunter.
- **Gemessen** (nach dem Review von 11c, 27.12.2026) mit simulierten Fahrten, Stufe „Sparsam“, 100 je Zeile, jeweils von Hand gewählt →
  automatisch:

  | | Stadt (München) gefunden | falsch | Land (Miesbach) gefunden | falsch |
  |---|---|---|---|---|
  | Auto * | 99,1 → 98,9 % | 0,4 → 0,6 % | 99,7 → 99,6 % | 0,1 → 0,2 % |
  | Fahrrad, 13 bis 25 km/h | 98,7 → 98,7 % | 0,8 → 0,7 % | 99,4 → 99,4 % | 0,1 → 0,1 % |
  | Fahrrad, 23 bis 36 km/h | 98,4 → 97,9 % | 0,8 → 1,3 % | 99,1 → 99,1 % | 0,1 → 0,1 % |
  | Fahrrad, 29 bis 41 km/h | 98,1 → 96,7 % | 0,7 → 2,4 % | 98,7 → 98,5 % | 0,2 → 0,9 % |
  | zu Fuß | 97,3 → 97,3 % | 2,8 → 2,8 % | 99,2 → 99,2 % | 0,4 → 0,4 % |
  | Bahn * | 99,1 → 99,2 % | 0,6 → 0,6 % | 99,9 → 99,9 % | 0,0 → 0,0 % |
  | zu Fuß, Bahn, zu Fuß * | 99,1 → 98,8 % | 0,8 → 1,1 % | 100 → 99,7 % | 0,1 → 0,1 % |
  | zu Fuß, Auto * | 99,1 → 98,3 % | 0,7 → 1,0 % | 99,7 → 99,4 % | 0,1 → 0,4 % |

  \* neu gemessen am 29.12.2026 mit Abständen nach Tempo (`Pace`); die Zahlen im nächsten Absatz sind älter.

  Ziel: höchstens 3 Prozentpunkte weniger gefunden, höchstens 1 mehr falsch. **Verfehlt** bei Rennrädern (29 bis 41 km/h) in der Stadt:
  1,7 mehr falsch, bei schlechtem Empfang 2,9. Vor dem Review waren es dort gut 20 mehr falsch und 25 weniger gefunden, weil das Fahrrad
  über 31 km/h gar nicht in Frage kam. Bei schlechtem Empfang schwanken die Stichproben von 100 Fahrten um das Ziel: Auto in der Stadt 1,3
  mehr falsch, in 250 anderen Fahrten 0,2; „zu Fuß, Bahn, zu Fuß“ 0,6, in einer anderen Stichprobe 1,0. Kommen die Wegedaten erst nach der
  Fahrt, sind es bis 1,7 mehr falsch (schlechter Empfang, Stadt), bei Rennrädern 2,5. Bahnen mit Halten alle 1200 m bleiben im Ziel, mit
  Halten alle 600 m verfehlen sie es teils knapp (bis 1,9 mehr falsch bei schlechtem Empfang; mit den Regeln vor dem Review gemessen). Eine
  echte Fahrt fehlt noch.
  Wiederholen: `./gradlew -q :core:guessReport -PreportArgs="ORDNER 09162 100 bike 12001 8"`; die letzten drei Werte (Arten, erste
  Zufallszahl, langsamstes Fahrrad in m/s) dürfen fehlen.
- **Grenzen:** Die ersten paar Hundert Meter können fehlen, bis Sensor und GPS so weit sind (simuliert mit dem Auto bei normalem Empfang: bei der
  Hälfte 100 bis 180 m, bei 9 von 10 höchstens 350 m). Was davon nicht zu weit ist, wird ergänzt, siehe „Anfang ergänzen“. Handys ohne passenden
  Sensor können es nicht.
  Manche Hersteller beenden solche Dienste; dann geht es beim nächsten Öffnen weiter. Akkuverbrauch ungemessen.
- **Zeichen fürs Losfahren** (16b, 31.12.2026): Neben dem Bewegungssensor wecken das Ende der WLAN-Verbindung (nach 10 s ohne neue), ein neu
  verbundenes Bluetooth-Audiogerät und ein Ladegerät. Die App erfährt nur, dass es eine Verbindung gibt, nie mit wem.
- **Anfang ergänzen** (16b, 31.12.2026): Kommt die Suche zu spät, um den Aufbruch zu sehen, steht der Ort, an dem das Handy lag, vor dem ersten Punkt, und der
  Abgleich findet den Weg dazwischen. **Gemessen** mit simulierten Fahrten, normaler Empfang, Stufe „Sparsam“, zweimal 200 je Zeile, Mittel aus beiden:
  die ersten … m fehlen; gefunden und falsch ohne → mit Ergänzung.

  | | Stadt (München) gefunden | falsch | Land (Miesbach) gefunden | falsch |
  |---|---|---|---|---|
  | Auto, 250 m | 95,2 → 97,6 % | 0,5 → 0,9 % | 95,5 → 97,9 % | 0,3 → 0,4 % |
  | **Auto, 500 m** | 92,0 → 96,5 % | 0,5 → 1,4 % | 92,6 → 97,1 % | 0,4 → 0,8 % |
  | Auto, 750 m | 89,0 → 95,5 % | 0,6 → 2,2 % | 89,3 → 95,6 % | 0,4 → 1,5 % |
  | **Fahrrad, 250 m** | 92,5 → 96,9 % | 0,7 → 1,6 % | 93,4 → 97,9 % | 0,2 → 0,7 % |
  | Fahrrad, 500 m | 86,3 → 93,9 % | 0,7 → 3,9 % | 86,8 → 95,7 % | 0,2 → 1,5 % |
  | **zu Fuß, 150 m** | 91,4 → 96,3 % | 2,2 → 3,0 % | 93,0 → 98,0 % | 0,3 → 0,7 % |
  | zu Fuß, 250 m | 87,0 → 94,5 % | 2,2 → 4,3 % | 88,7 → 97,2 % | 0,3 → 1,2 % |

  Ziel: höchstens 1 Prozentpunkt mehr falsch. Die geplanten 750 m verfehlen es überall. Es gilt der größte Wert, der es hält: **500 m ab 24 km/h, 250 m ab
  11 km/h, sonst 150 m**; das Tempo steht für die Art, denn die ist am Anfang noch nicht bekannt. Von den ergänzten Wegen stimmen dort in der Stadt 82 bis 85 %, auf
  dem Land 90 bis 92 %. Wiederholen: `./gradlew -q :core:matchReport -PreportArgs="ORDNER 09162 200 all 42 beginning"`.
- **Selbstprüfung** (16b, 31.12.2026): etwa alle 30 min, ohne Empfänger. Bereit ist die App nur, wenn die Bereitschaft selbst antwortet.
- **Verwerfen** geht nur bei der letzten Aufnahme: Beginnt die nächste, bleibt die vorige endgültig.

### 5.3 Speicher
Alles liegt im privaten Speicher der App und wird atomar geschrieben. Format und Regeln: `docs/steps/06-storage.md`.
Alte Dateien bleiben nach jedem Update lesbar.

### 5.4 Seiten
- **Karte** (Startseite): siehe 4.4.
- **Aufnehmen:** Start, Schalter „Automatisch aufnehmen“, Fortbewegungsart, Länge, Dauer, Tempo, Stopp. Danach die **Zusammenfassung**: neue Kilometer,
  fertig gewordene Straßen, neue Plaketten, „Verwerfen“; nach dem ersten Ansehen ist sie eine Zeile zum Aufklappen.
- **Strecken** (nur bei eingeschaltetem Speichern): Liste und Detail (Karte, Zahlen, umbenennen, als GPX teilen,
  löschen mit „Rückgängig“).
- **Fortschritt:** Kilometer, Anteile je Gemeinde, Kreis, Land, fertige Straßen, Plaketten, Rang. **Teilen** als Bild
  nur mit Prozenten, Rang und Plaketten: keine Karte, keine Ortsnamen unterhalb des Landes.
- **Regionen:** laden, behalten, aktualisieren, löschen, Größe und Stand, wartende Punkte.
- **Einstellungen:** Sprache (System/Deutsch/English), Design, Wegarten, Hardcore-Modus, Online-Karte, automatisch aufnehmen, Strecken speichern, Genauigkeit,
  Export/Import, GPX-Import, Lizenzen, Update-Prüfung (eine Anfrage an GitHubs Release-API beim Öffnen, höchstens stündlich, Karte mit Link,
  kein Download). Aufgeteilt in Unterseiten wie in Plate Quest: Die Seite selbst ist nur eine kurze Liste von Gruppen (Darstellung und
  Sprache · Sammeln · Aufnahme · Karten und Updates · Töne und Effekte · Daten und Info), jede öffnet ihre eigene Seite. Gruppen,
  Schreibweisen und Texte sind dieselben wie dort. Unter der Liste: Rückmeldung, Einführung, Zurücksetzen.
- **Einführung:** Begrüßung, was aufgezeichnet wird und dass es auf dem Gerät bleibt, **Wegarten** (alle vier
  vorgewählt, mindestens eine; mit dem Hinweis „Je Landkreis lädst du einmal etwa 1 MB, egal was du wählst“),
  Standortrecht, automatisch aufnehmen, Wegedaten automatisch laden, Online-Karte, Update-Prüfung.

**GPX-Import** sammelt nur Wege und ändert keine Summen, sonst zählte eine zweimal importierte Datei doppelt. Die
Fortbewegungsart wählt der Nutzer. Ob die Strecke selbst gespeichert
wird, fragt jeder Import, bei GPX wie bei einem Backup mit Strecken; „Strecken speichern“ wählt nur vor.

### 5.5 Plaketten und Ränge
Unabhängig von der Fortbewegungsart. Eine erreichte Plakette bleibt, auch wenn neue Wegedaten den Anteil senken.
Genaue Regeln: `docs/steps/05-progress.md`.

| Plakette | Stufen |
|---|---|
| Aufnahmen | 1, 10, 50, 100, 500 |
| Kilometer gesamt | 10, 100, 500, 1 000, 5 000, 10 000 |
| Längste Aufnahme (km) | 10, 50, 100, 300, 500 |
| Gesammelte Wegkilometer | 10, 100, 500, 1 000, 5 000 |
| Fertige Straßen | 1, 10, 50, 100, 500, 1 000 |
| Straßen einer Gemeinde | 25 %, 50 %, komplett (95 %) |
| Besuchte Gemeinden (ab 500 m) | 1, 10, 50, 100, 500 |
| Tage in Folge | 3, 7, 30 |
| Aktivtage | 10, 50, 100 |
| Nachtfahrt | unterwegs zwischen 0 und 5 Uhr |
| Grenzübertritt | in einer Aufnahme innerhalb und außerhalb Deutschlands (später: in zwei Ländern) |

Die letzten beiden werden während der Aufnahme erkannt und nur als erreicht gemerkt.

| Rang ab | Deutsch | Englisch |
|---|---|---|
| 0 km | Erste Schritte | First steps |
| 10 km | Um die Ecke | Around the corner |
| 50 km | Ortskundig | Local knowledge |
| 200 km | Viel unterwegs | Out and about |
| 500 km | Fernweh | Wanderlust |
| 2 000 km | Karte im Kopf | Map in your head |
| 10 000 km | Lebender Atlas | Living atlas |

Es zählen die gesammelten Wegkilometer.

### 5.6 Kleine Extras (aus dem Kennzeichenatlas übernommen)

Alles einzeln abschaltbar, nichts davon läuft im Hintergrund.

| Extra | Stand |
|---|---|
| Systemfarben, hell/dunkel, Sprache (System, Deutsch, English), sanfte Übergänge | gebaut |
| Konfetti, Ton, Vibration, Rang als App-Symbol | Bausteine gebaut, Anschluss in 11 und 12 |
| Wachsende Karte (Rang-Seite), Kartenleuchten (Überraschung) | Paket 6b, Anschluss in 8 und 12 |
| Verknüpfung „Aufnahme starten“ am App-Symbol, neben der Schnelleinstellungs-Kachel | Paket 11 |
| Plakettenheft, Dialog bei neuer Plakette oder neuem Rang, „Nächstes Ziel“; Teilen als Bild | Paket 12, 12b |
| Widget für den Startbildschirm: nur Rang und Kilometer, keine Orte, keine Karte | Paket 12b |
| Neuigkeiten, Update-Hinweis, Problem melden, Zurücksetzen | Paket 13 |
| Absturzberichte: bleiben auf dem Gerät, nennen nie Orte, gesendet wird nur von Hand | Paket 13b |
| Einführung, „Neu in dieser Version“ | Paket 13c |
| Breite Bildschirme | Paket 14 |

**Bewusst nicht:** Android Auto, Sprachassistenten, Reisepass, Sprüche, automatische Kopie des vorigen Stands (Gelöschtes
soll gelöscht sein).

**Entschieden (25.12.2026):** Die Rang-Seite zeigt die **wachsende Karte** statt der Rang-Straße, die Überraschung ist das
**Kartenleuchten** statt der Fahrzeuge. Entwurf zum Ausprobieren: `docs/entwurf/rang-und-leuchten.html`. Das Leuchten richtet sich nur
nach der Entfernung zur Mitte, nie nach Zeit oder Reihenfolge.
Das Leuchten bringt seine Karte selbst mit: Die Seite wird dunkel (im hellen Design wie Papier, die Wege glühen dann orange), darüber leuchtet das eigene gesammelte Wegenetz, auf jeder Seite und
ohne Netz. 5-mal auf die Versionszeile: eine Welle, wo am meisten gesammelt ist. Wischfolge: das große Leuchten, das bis zu allem
Gesammelten herauszoomt (bei nur einer Gegend drei Wellen). Noch nichts gesammelt: die Wege der wachsenden Karte.
Jeder Rang bringt ein neues **Wahrzeichen** auf die wachsende Karte, sein Ton ist dessen Stimme. Es taucht erst beim Erreichen auf und
fehlt in der blassen Vorschau. Ein Tipp auf die Karte spielt es erneut, ein Tipp auf ein früheres Wahrzeichen dieses (seit 01.01.2027); etwa jedes fünfte Mal kommt stattdessen ein seltener Gast mit
eigenem Bild und Ton, nie zweimal hintereinander und nie beim ersten Erreichen.

| Rang | Wahrzeichen (Ton) | selten |
|---|---|---|
| 0 | Haus (Türklingel, zweimal) | Nachbar mäht den Rasen |
| 1 | Bauernhof (Hahn) | Kuh, der Hahn ist dann weg |
| 2 | Dorf (Kirche, die Turmuhr nur als hellgrauer Kreis ohne Zeiger) | Hochzeit: „Treulich geführt“ auf der Orgel |
| 3 | Wald (Eule) | Wolf |
| 4 | Stadt (Dampflok hält am Bahnsteig, mittig vor dem Bahnhof) | Schnellzug auf eigenem Gleis davor, die Dampflok bleibt stehen |
| 5 | Berge (Alphorn) | Gewitter mit Blitz und Regen |
| 6 | Meer (Schiff) | Flugzeug statt Schiff |

**Seltene Gäste** blenden in 0,7 s ein und nach ihrer Szene wieder aus, ebenso das Wahrzeichen, das ihnen Platz macht (Hahn, Eule, Schiff). Nichts ploppt auf.

**Musiknoten** steigen bei Türklingel und Alphorn auf und zeigen genau, was erklingt: eine Note je Ton, Achtel, Viertel oder Halbe nach der Dauer, Höhe in echten Notenstufen; das Alphorn spielt eine durchgehende, zum Ende hin verspielte Melodie; das kurze Echo mit blasseren Noten vom rechten Berg fällt immer zwischen ihre Töne.

**Ebenen der Karte:** Boden (Wasser, Felder, Garten, Gleise), darüber die Straßen, darüber alles, was steht, zuoberst Flugzeug und Punkt.

**Gleichlauf:** Alle Zeitpunkte stehen in `core/PlaceMotion.kt`, Ton und Bild lesen beide daraus. Das Bild folgt der Uhr des Tons
(`AudioTrack.getTimestamp`), ohne Ton einer eigenen. Vorlage für jede Bewegung: `pose()` im Entwurf. Beim Erreichen
eines Rangs zoomt erst die Karte (0,9 s), dann beginnen Ton und Bewegung zusammen.

Töne: `core/Sounds.kt`, je einer für beide Arten des Leuchtens und für jedes Wahrzeichen; abschaltbar, still bei lautlosem Handy.

## 6. Daten und Lizenzen

- Code: PolyForm-Noncommercial-1.0.0.
- Texte, Dokumentation und Logo: CC BY-SA 4.0, wie im Kennzeichenatlas (bewusste Abweichung von CC BY-NC).
- Kreisumrisse aus dem Kennzeichenatlas: „© BKG (VG250), dl-de/by-2-0; simplified“. Der Hinweis steht in der App.
- **Wegedateien: ODbL**, „© OpenStreetMap contributors“, als eigene Datenbank im eigenen Repo. Sie werden nur aus
  OSM-Daten gebaut, auch die Grenzen; die BKG-Umrisse fließen nicht ein. Das weicht von der Regel im Kennzeichenatlas
  („kein ODbL“) ab und steht deshalb in `CLAUDE.md` und README.
- `INTERNET` dient nur zum Laden der Regionen, für die Online-Karte und die Update-Prüfung.
- Projektsprache ist Englisch. Dieser Plan und die Anleitungen in `docs/steps/` sind für den Inhaber deutsch; Code,
  Kommentare, Tests, README und CHANGELOG sind englisch.

## 7. So wird mit Sonnet 5.6 Token gespart

1. Eine kurze `CLAUDE.md` (höchstens 60 Zeilen) ist der Dauerkontext. Sonnet liest diesen Plan nicht.
2. Je Arbeitspaket eine Datei `docs/steps/NN-name.md` mit Dateien, Signaturen, Regeln, Testfällen, Texten (en/de) und
   „fertig wenn“. Darin bleibt nichts zu entscheiden.
3. `docs/STATUS.md` nennt das nächste Paket. Eine Sitzung je Paket, danach `/clear`. Startsatz: „Setze das nächste
   Paket aus docs/STATUS.md um.“
4. Aus Plate Quest wird nur in der Vorbereitung übernommen; `docs/api.md` listet die Signaturen.
5. Knappe Ausgaben: `tools/build.sh test` zeigt nur Fehler; `tools/emu.sh` mit `install`, `shot` (540 px Breite),
   `ui` (kurze Textliste statt XML), `tap`, `log`.

## 8. Vorbereitung (Opus, Effort xhigh)

**0a – Daten und Abgleich, enthält die Pakete 3 und 4**
- Erledigt: Ordner umbenannt, Modul `core`, Bauskript, Format und Leser, Abgleich, Neuzuordnung, Messungen, Tests.
- Der geplante Kartentest auf dem Handy des Inhabers entfällt auf seinen Wunsch. Stattdessen begrenzt die Karte die
  Menge der Linien (4.4). **Kein Paket darf ein angeschlossenes Handy
  voraussetzen;** geprüft wird im Emulator.

**0b – Gerüst: erledigt.** Die Anleitungen für 7 bis 14 schrieb Opus nach den Paketen 1, 2, 5, 6 und 6b (erledigt am 26.12.2026),
damit sie zum fertigen Code passen.
- Modul `app`; Lizenzen, Logo, README, CHANGELOGs, `.gitignore`, `tools/build.sh`, `tools/emu.sh`, `tools/check_ui.py`
  mit leerer Baseline.
- Aus Plate Quest übernehmen (Paket umbenennen, SPDX anpassen):
  - `core/`: `Districts` (aus `GeoPack`), `AppLanguages`, `Versions`, `Dates`, `Changelog`
  - `app/`: `Theme`, `Controls` (samt `SymbolIcon`, `FilledRow`, `rowColors` aus `Components.kt`), aus `Motion.kt` nur
    der allgemeine Teil bis `softSize`, `UpdateCheck` (Repo-Adresse und User-Agent anpassen)
  - aus `VersaMap.kt` **nur** `rememberBaseStyle` und `MapAttribution`; der Rest ist ein Standbild und hängt an
    Dateien, die nicht gebraucht werden. Die bewegliche Karte entsteht neu in Paket 8.
  - `tools/map/` (Kartenstile, Straßen dort schon gedämpft), `data_extraction_rules.xml`, Kreisumrisse
    (`shapes.json` von DE)
  - Oberflächenregeln aus dessen `CLAUDE.md` (Pillen-Knöpfe, `ToolButton`, `Spacing`, `Motion`)
- `CLAUDE.md`, `docs/STATUS.md`, `docs/api.md`.
- Schon gebaut und im Emulator angesehen: Karte mit Zoomgrenze und den drei Kreiszuständen (`RoadMap.kt`).

**0c – Schienen: erledigt** (26.12.2026). Vierte Wegart und vierte Fortbewegungsart in Bauskript, Leser, Abgleich und Neuzuordnung,
gemessen und getestet. Straßen und Wege blieben dabei in allen 23 Kreisen unverändert. Die Anleitungen 1, 2, 5 und 6 sind angepasst.

## 9. Pakete

| Nr | Modell | Inhalt | Fertig wenn | Anleitung |
|---|---|---|---|---|
| 3 | Opus, in 0a | Bauskript, Dateiformat, Wegedateien lesen | **erledigt** | – |
| 4 | Opus, in 0a | Abgleich, Neuzuordnung nach neuen Wegedaten | **erledigt** | – |
| 1 | Sonnet, medium | Strecken: Länge, Filter, Vereinfachen, Enden kürzen | Kerntests grün | fertig |
| 2 | Sonnet, medium | GPX lesen und schreiben | Kerntests grün | fertig |
| 5 | Sonnet, medium | Fortschritt, fertige Straßen, Plaketten, Ränge | Kerntests grün | fertig |
| 6 | Sonnet, medium | Speicher, Vormerken, Fristen, Export/Import | Tests mit altem Stand | fertig |
| 6c | Sonnet, medium | Kleine Korrekturen an Karte, Leuchten, Fortschritt, Speicher | Kerntests grün | fertig |
| 7a | Sonnet, medium | Wegedaten laden, prüfen, ersetzen; Zählen (`core/`) | Kerntests grün | fertig |
| 7b | Sonnet, medium | Seite „Regionen“, automatisch laden | Emulator, auch mit Abbruch | fertig |
| 8 | Sonnet, high | Karte offline und online, Stück entfernen, Lücken in der Nähe | Emulator, höchstens rund 10 000 Linien | fertig |
| 9 | Sonnet, medium | Streckenliste und Detail, GPX-Import/-Export | Emulator | fertig |
| 10 | Sonnet, high | Aufnahme-Dienst, Abgleich in Blöcken, Stillstand | GPX-Wiedergabe im Emulator | fertig |
| 11 | Sonnet, medium | Seite „Aufnehmen“, Zusammenfassung, Kachel, Wiederaufnahme | Emulator | fertig |
| 11a | Sonnet, medium | Umbenennen in „Path Quest“: App-ID, Pakete, Texte, Repo, Ordner | Tests und Emulator, kein alter Name mehr | fertig |
| 11b | Opus, high | Automatisch aufnehmen: Beginn, Ende, Fortbewegungsart (`core/`) | Kerntests grün, Güte gemessen | fertig |
| 11c | Sonnet, high | Automatisch aufnehmen: Bereitschaft, Rechte, Schalter, Benachrichtigungen | Emulator, auch nach Neustart | fertig |
| 12 | Sonnet, medium | Seite „Fortschritt“, Gebiete, Plakettenheft, Rang | Emulator | fertig |
| 12b | Sonnet, medium | Bild teilen, Widget | Emulator | fertig |
| 13 | Sonnet, medium | Einstellungen, Import & Export, Update-Prüfung, Lizenzen | Emulator | fertig |
| 13b | Sonnet, medium | Absturzberichte | Emulator | fertig |
| 13c | Sonnet, medium | Einführung, „Neu in dieser Version“ | frische Installation und Update | fertig |
| 14 | Sonnet, medium | Abschlussprüfung: Update, Schrift 200 %, hell/dunkel, de/en, TalkBack | Liste abgehakt | fertig |

Jeder sichtbare Text kommt schon im jeweiligen Paket auf Englisch und Deutsch. Kartentempo, Akkuverbrauch und eine echte
Fahrt bleiben ungeprüft, bis der Inhaber die App selbst benutzt; das steht so im README. Nach den Paketen 10 und 11c und vor einem
Release lohnt ein Review mit Opus (Dienst, Rechte, Datenschutz).

## 10. Umgebung

- JDK 21 in `~/.local/share/jdk/jdk-21*`, Android SDK in `~/Android/Sdk`.
- AGP 9.5.3, Kotlin 2.5.0, Gradle 9.9.4, Compose BOM 2026.12.00, MapLibre Compose 0.21.0, `compileSdk` 37.2,
  `targetSdk` 37, `minSdk` 29.
- Emulatoren: `pq_test` (Android 16, Start mit `-gpu swiftshader_indirect`), `pq_test37` (Android 17).
- Neuer Release-Schlüssel `~/.android/pathquest-release.jks` (sichern, nie den von Plate Quest nehmen). Debug- und
  Release-Build sind verschieden signiert: einen vor dem anderen deinstallieren.
- Standort im Emulator: Extended Controls → Location → GPX laden, oder `adb emu geo fix <lon> <lat>`.
- Erfahrung aus Plate Quest: In einem ViewModel steht der `init`-Block mit Coroutinen am Ende der Klasse.
- Python-Umgebung für `tools/roads`: `~/.cache/path-quest/venv`. Dort liegen auch die OSM-Auszüge und gebauten Dateien;
  der Ordner kann jederzeit gelöscht und neu erzeugt werden.

## 11. Vor dem ersten Release

- **Namen, vom Inhaber entschieden am 29.12.2026:** Deutsch **Wegeatlas** (vorher „Streckensammler“), Englisch bleibt **Path Quest**. Gesucht
  wurde in App Store, Play Store, F-Droid, GitHub, Steam, bei Domains und im Netz:
  - **„Streckensammler“ ist vergeben:** seit Juni 2026 eine gepflegte App für iPhone und Android mit eigener Domain, mit der man unterwegs
    Bahnstrecken sammelt, mit Punkten und Lücken. Gleicher Name, gleiche Sprache, fast derselbe Zweck: nicht mehr verwenden.
  - **„Wegeatlas“** passt zu „Kennzeichenatlas“, und keine App heißt so. wegeatlas.de ist seit etwa November 2026 ein kostenpflichtiges
    Angebot einer GmbH, das Familiengeschichten auf einer Karte zeigt.
  - **„Streckenatlas“** erwogen und verworfen (Inhaber, 29.12.2026): keine App, aber mehrere Eisenbahnatlanten heißen so, streckenatlas.de führt
    zu einem Eisenbahn-Buchshop, und „Strecke“ heißt in der App die einzelne Fahrt.
  - **„Path Quest“** heißen auch „PathQuest: Walking Adventures“ (iPhone, seit Mai 2026, Schritte auf gezeichneten Routen), „PathQuest BI/AP“
    (Finanzen, laut Verzeichnissen mit US-Marke „PATHQUEST“) und Rätselspiele. Der Inhaber bleibt dabei, weil die Inhalte sich
    deutlich unterscheiden.
  - **Ausweichname „Route Quest“** (Inhaber, 29.12.2026), falls es mit „Path Quest“ Ärger gibt: keine gleichnamige App gefunden, nur Spiele wie
    „Draw Route Quest“. Auch nach dem Release ginge das, wenn nur der angezeigte Name wechselt und die App-ID bleibt.
- **Freiwillig, hält den Release nicht auf** (Hobbyprojekt ohne Gewinnabsicht): **die Markenregister** für „Wegeatlas“,
  „Path Quest“ und „PathQuest“. Sie lassen keine automatische Abfrage zu, das geht nur von Hand: `register.dpma.de`, Marken, Basisrecherche,
  mit deutschen, EU- und internationalen Marken; wichtig sind die Klassen 9, 39, 41 und 42.
- Kein Commit, Tag, Push, GitHub-Repo oder Release ohne ausdrückliche Bitte des Inhabers.

<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Stand

**Als Nächstes:** Paket **8** (`docs/steps/08-map.md`) mit **Sonnet 5.6**, Effort high, neue Sitzung:
„Setze das nächste Paket aus docs/STATUS.md um.“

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
| 8 | Karte mit Wegen, Lücken, Entfernen, Standort (Effort high) | **als Nächstes** |
| 9 | Strecken, GPX-Import und -Export | offen |
| 10 | Aufnahme (Effort high) | offen |
| – | Review von 10 mit **Opus**, Effort xhigh: Dienst, Rechte, Datenschutz, Akku | offen |
| 11 | Seite „Aufnehmen“, Zusammenfassung, Kachel | offen |
| 12 | Seite „Fortschritt“, Gebiete, Plakettenheft, Rang | offen |
| 12b | Bild teilen, Widget | offen |
| 13 | Einstellungen, Import & Export, Lizenzen, Neuigkeiten | offen |
| 13b | Absturzberichte | offen |
| 13c | Einführung, „Neu in dieser Version“ | offen |
| 14 | Abschlussprüfung | offen |

Nach jedem Paket: Zeile hier ändern, oben das nächste eintragen, dann `/clear`.

## Noch nicht geprüft
- Wegedaten laden: im Emulator nur vom Rechner (`tools/emu.sh roads`), kein echter Server, keine Weiterleitung.
- Seite „Regionen“: „Aktualisieren“ bei neuer Fassung, „Alle laden“, „Jetzt löschen“ der wartenden Punkte und TalkBack nicht
  angesehen. Automatisches Laden nur mit einer von Hand angelegten Wartedatei; mit echten Fahrten in 9 und 10.
- GPX lesen: nur mit dem Parser des JDK getestet, Androids Parser folgt in Paket 9.
- Kartentempo, Akkuverbrauch und eine echte Fahrt auf einem Handy.
- Wachsende Karte und Leuchten: Klang, Vibration und Akku auf einem Handy; TalkBack nur an den Beschriftungen, nicht angehört.
- Leuchten mit echten gesammelten Wegen: erst mit Paket 8; bisher nur die kleine Karte, `core` mit erfundenen Netzen.
- GPS-Empfang im Zug und in Tunneln: nur simuliert.
- Abgleich über Kreisgrenzen mit fehlenden Wegedaten (`Collector`): nur mit simulierten Fahrten rund um München.
- `tools/emu.sh gps`: Der Emulator nimmt die Punkte an; ob sie in der App ankommen, zeigt sich erst in Paket 10.

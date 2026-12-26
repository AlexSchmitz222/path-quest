<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Stand

**Als Nächstes:** die Anleitungen für 7 bis 14 schreiben, mit **Opus**, Effort xhigh, neue Sitzung:
„Schreibe die Anleitungen nach docs/steps/07-14-notes.md.“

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
| – | Anleitungen für 7 bis 14 schreiben | **als Nächstes** |
| 7–14 | Regionen, Karte, Strecken, Aufnahme, Seiten, Abschluss | offen |

Nach jedem Paket: Zeile hier ändern, oben das nächste eintragen, dann `/clear`.

## Noch nicht geprüft
- GPX lesen: nur mit dem Parser des JDK getestet, Androids Parser folgt in Paket 9.
- Kartentempo, Akkuverbrauch und eine echte Fahrt auf einem Handy.
- Wachsende Karte und Leuchten: Klang, Vibration und Akku auf einem Handy; TalkBack nur an den Beschriftungen, nicht angehört.
- Leuchten mit echten gesammelten Wegen: erst mit Paket 8; bisher nur die kleine Karte, `core` mit erfundenen Netzen.
- GPS-Empfang im Zug und in Tunneln: nur simuliert.
- `tools/emu.sh gps`: Der Emulator nimmt die Punkte an; ob sie in der App ankommen, zeigt sich erst in Paket 10.

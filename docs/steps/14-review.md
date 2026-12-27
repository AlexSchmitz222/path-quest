<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Großes Review in Paket 14: Pakete 12 bis 13c

**Modell:** Opus, Effort xhigh. Teil 0 von `14-final-check.md`, in eigener Sitzung.
**Stand:** Paket 12 ist Commit `2c2cb44`; 12b, 13, 13b und 13c kommen dazu. Jeden Punkt bewerten und dem Inhaber sagen, was sich zu ändern lohnt; erst dann ändern.
**Lies dazu** `12-progress-page.md`, `ProgressPage.kt`, `AreasPage.kt`, `StickerBook.kt`, `ReachedDialog.kt`, `PathQuestApp.kt` und
`git show 2c2cb44` für die übrigen Änderungen.

## Paket 12: Abweichungen und Lücken der Anleitung
Alle umgesetzt und dem Inhaber genannt (außer 7 bis 9), aber nicht einzeln von ihm entschieden.

1. **„Noch nichts gesammelt“** heißt: weder Wege noch Aufnahmen (`ProgressPage.Numbers`, `started`). Grund: Aufnahmen ohne Wegedaten
   sollen ihre Zahlen zeigen. *Preis:* Darüber steht dann „0 m Wege gesammelt“ statt des Hinweises.
2. **Design-Galerie:** Die Anleitung schaltet Hardcore dort um, den Knopf gab es nicht; er ist ergänzt.
3. **Leere Seite „Gebiete“** (kein Index, nichts gesammelt) zeigt `progress_empty` mit `ic_flag_outline`.
4. **Serie aus:** Ihre Plaketten fehlen auch in Dialog, Zusammenfassung und Konfetti (`AppSettings.shows`); vergeben werden sie.
5. **Nacht und Grenze** haben nur eine Stufe und sind gold, weil sie die höchste ihrer Familie ist. In Plate Quest wird nur bei mehr
   als einer Stufe gold.
6. **`Ranks.share`** ist neu in `core/`, mit Test; die Anleitung nannte dort nur `Stickers.next`.
7. **Geändert außerhalb der Dateiliste:** `VisibleRoads` und `MapCards` lesen jetzt `app.overview` („Karte … lesen es dort“).
8. **Zusätzliches:** Texte `expanded` und `collapsed` für TalkBack, Symbole `ic_chevron_down` und `ic_chevron_up`.
9. **`app.overview`** wird erst ab dem ersten `opened()` gelesen, nicht mit dem Prozess: Der Dienst braucht es nicht. 12b muss es für
   das Widget selbst anstoßen.

## Paket 12: mögliche Schwächen
Beim Schreiben aufgefallen, nicht nachgestellt.

10. **Dialog und Rang-Seite:** Er wartet nur, wenn `overview.rank` schon neu ist. Dauert das Lesen länger als 1,8 s, erscheint er vor
    der Ankunft.
11. **Gamification aus und wieder an:** `app.news` bleibt liegen und erscheint dann noch.
12. **Nächstes Ziel bei 100 %:** Plaketten vergibt nur `RoadBook` bei einer Änderung. Steigt ein Wert anders (neuer Index, andere
    Wegarten), kann eine offene Plakette mit vollem Balken stehen bleiben.
13. **Rechenzeit:** `AreasPage` rechnet `overview.areas(…)` beim Aufbau der Seite auf dem Hauptfaden über alle Gemeinden des Index.
    Gesehen nur mit 23 Kreisen; für ganz Deutschland (rund 11 000 Gemeinden) ungemessen. Die Kreiskarte rechnet ohne `remember`.
14. **Kontrast:** Der leere Teil des Rang-Balkens in der Karte auf `primaryContainer` ist hell kaum zu sehen (verlangt 3 : 1).
15. **Gemeinde nur mit anderen Wegarten:** Sie wird nach Straßen beurteilt, `Progress.state` gäbe `EMPTY`; angezeigt wird
    „Angefangen“.

## Paket 12: nicht geprüft
16. Ob der Dialog während einer laufenden Aufnahme und während einer Ankunft auf der Rang-Seite wartet.
17. Die Serien-Karte neben den Zahlen (nur ein Aktivtag), auch bei 200 % Schrift und großen Zahlen.
18. Ein fertiges Gebiet (Wort mit Haken), der Hardcore-Schalter, goldene Plaketten.
19. Gebiete ohne Index, mit Kennungen statt Namen; Sortierung mit Umlaut am Anfang.
20. TalkBack (nicht angehört) und ein echtes Handy.

Danach: Was entschieden ist nach `docs/STATUS.md`, diese Datei löschen, wenn nichts offen bleibt.

<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 14: Abschlussprüfung

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** 13c. **Lies nur** diese Datei, `CLAUDE.md`, `docs/STATUS.md`,
`docs/api.md` und was ein Punkt nennt. Es ist viel: Teil 0 ist eine eigene Sitzung, Teil 1 bis 3 und Teil 4 bis 6 dürfen zwei sein.

## Ziel
Die App ist bereit für den ersten Release-Versuch. Jeder Punkt wird **angesehen**, nicht aus dem Code geschlossen. Was nicht geht
oder nicht geprüft wurde, kommt nach `docs/STATUS.md`. Kleine Fehler gleich beheben; was das Verhalten ändert, nennen statt raten.

## Teil 0: Großes Review der Pakete 12 bis 13c (erledigt am 28.12.2026)
**Modell:** Opus, Effort xhigh. Vor allen anderen Teilen, damit Prüfung, Screenshots und Texte den endgültigen Stand zeigen.
`docs/steps/14-review.md` abarbeiten: jeden Punkt bewerten, dem Inhaber sagen, was sich zu ändern lohnt, und das Entschiedene
umsetzen. Danach die Datei löschen, wenn nichts offen bleibt.

## Teil 1: Breite Bildschirme (`MainScreen.kt`, `Theme.kt`)
- `ExpandedWidth = 840.dp`, `PageWidth = 720.dp`. Ab 840 dp Fensterbreite (`LocalWindowInfo.current.containerSize`)
  `NavigationRail` links statt `NavigationBar`, sonst unverändert.
- Alle Seiten außer der Karte bekommen höchstens `PageWidth`, zentriert, an **einer** Stelle in `MainScreen`; ebenso die Karten
  unten auf der Kartenseite und die Einführung.
- Ansehen: Handy quer, `adb shell wm size 1600x2560` mit `wm density 320` hoch und quer, geteilter Bildschirm. Danach
  `wm size reset`, `wm density reset`. Keine neue Abhängigkeit.

## Teil 2: Aufräumen
- `tools/build.sh lint` ohne unbenutzte Symbole, Texte und Farben. Unbenutztes löschen, nicht unterdrücken.
- Bleiben dürfen in der Design-Galerie: „Collect a sample“ (8) und „Crash“ (13b). Beide nur im Debug-Bau: im Release-Bau mit
  `grep` über die entpackte APK prüfen, dass ihre Texte fehlen (`tools/build.sh release` nur, wenn der Inhaber es erlaubt; sonst
  als ungeprüft nennen).
- Überall suchen und klären: `page_empty`, `TODO`, `Log.`. In Protokollen stehen keine Orte, Kreise, Längen oder Dateinamen.
- Manifest: nur die Rechte aus `docs/plan.md` 5.2, nichts exportiert außer Startsymbolen, Kachel und Widget; `allowBackup=false`.

## Teil 3: Jede Seite
Seiten: Karte (weit, mittel, nah), Aufnehmen (bereit, läuft, unterbrochen, Zusammenfassung), Strecken und eine Strecke, Regionen
und ein Kreis, Fortschritt, Gebiete, Plakettenheft, Rang, jede Einstellungsseite, Einführung, Absturzbericht, Widget. Eine Tabelle
im Bericht, je Seite abgehakt:

| Prüfung | So |
|---|---|
| Deutsch und Englisch | Sprache in der App wechseln; nichts abgeschnitten, keine gemischten Sprachen |
| 200 % Schrift | `adb shell settings put system font_scale 2.0`, danach `1.0`; alles erreichbar, Zahlen nie gekürzt |
| Hell, dunkel, dynamische Farben | Kontrast von Text und Zuständen; kein Zustand nur über Farbe |
| Beschriftungen | `tools/emu.sh ui`: Jedes antippbare Element (`*`) hat einen Text; Ziele ab 48 dp |
| Animationen aus | `settings put global animator_duration_scale 0`, danach `1`: alles bedienbar, keine Bewegung |
| Drehen, App im Hintergrund beenden (`am kill`) | Zustand bleibt, laufende Aufnahme geht weiter |

## Teil 4: Alte Daten
- Der Test mit dem alten Datensatz (`core/src/test/resources/storage-v1`) ist grün und unverändert.
- Vor Beginn die Debug-APK des Stands vor diesem Paket beiseitelegen. Mit ihr sammeln, die neue darüber installieren: gleiche
  Zahlen, Plaketten, Einstellungen, Regionen.
- Export aus dem alten Stand in eine frische Installation: gleiche Zahlen.
- Neue Wegedaten: `tools/roads` einen Kreis mit geändertem Datum neu bauen lassen, „Aktualisieren“, Gesammeltes bleibt.

## Teil 5: Ein ganzer Tag, simuliert
`journeyGpx` (9) mit `tools/emu.sh gps`: Auto über eine Kreisgrenze mit fehlendem Kreis, Pause über 2 Minuten, Bahn mit Tunnel, zu
Fuß. Automatisch laden an. Prüfen: neue Wege plausibel, nichts doppelt gefragt, Plaketten erst nach „Behalten“, Verwerfen lässt
nichts zurück (`run-as … ls -R files cache`), `tools/emu.sh log` leer. Flugmodus: Alles außer Laden, Online-Karte und Update-Suche
geht.

Automatisch aufnehmen (11c): dieselbe Fahrt bei geschlossener App und nach einem Neustart; danach ausschalten: kein Dienst, kein Recht mehr
nötig, von Hand geht alles weiter.

## Teil 6: Texte des Projekts
- README: „in development“ durch eine kurze Einleitung ersetzen, Funktionen, „Planned“ streichen, Grenzen aktualisieren. **Es
  bleibt stehen**, dass Akkuverbrauch, Kartentempo auf einem Handy und eine echte Fahrt ungemessen sind.
- Screenshots nach `docs/screenshots/` (`01-map.png` …): Karte weit und nah, Aufnahme, Fortschritt, wachsende Karte, Leuchten;
  hell und dunkel, Englisch. **Nur simulierte Fahrten aus `journeyGpx` im Emulator, nie echte Wege des Inhabers.** Vorher die
  Uhrzeit und Symbole der Statusleiste über den Demo-Modus vereinheitlichen, Metadaten der Bilder entfernen.
- `CHANGELOG.md` und `CHANGELOG.de.md`: „Unreleased“ für Leser ordnen, die die App noch nicht kennen.
- `docs/api.md` gegen den Code prüfen: Jede genannte Signatur gibt es noch.

## Danach, nur mit dem Inhaber
Nichts davon von selbst tun; im Bericht als nächste Schritte nennen:
1. Review mit Opus, Effort xhigh: Dienst, Rechte, Datenschutz, Speicher.
2. Eine echte Fahrt, dabei Akku und Kartentempo auf einem Handy ansehen.
3. Name „Path Quest“ gründlich prüfen (Plan, Abschnitt 11).
4. Repo `path-quest-roads` mit Index und allen Kreisen veröffentlichen: ohne es lädt der Release-Bau keine Wegedaten.
5. Repo `path-quest`, Version 0.1.0, Tag, Release.

## Fertig wenn
Alle Teile (auch Teil 0) abgehakt oder als ungeprüft genannt, `tools/build.sh test` und `lint` grün, `docs/STATUS.md` aktuell. Nicht committen.

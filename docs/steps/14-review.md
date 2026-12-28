<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Großes Review in Paket 14: Pakete 12 bis 13c

**Modell:** Opus, Effort xhigh. Teil 0 von `14-final-check.md`, in eigener Sitzung.
**Stand:** Paket 12 ist Commit `2c2cb44`; 12b und 13 sind zusammen im Commit „Add sharing, the widget and the settings pages“,
13b und 13c kommen dazu. Jeden Punkt bewerten und dem Inhaber sagen, was sich zu ändern lohnt; erst dann ändern.
**Lies dazu** `12-progress-page.md`, `ProgressPage.kt`, `AreasPage.kt`, `StickerBook.kt`, `ReachedDialog.kt`, `PathQuestApp.kt` und
`git show 2c2cb44` für die übrigen Änderungen. Für 12b und 13 zusätzlich `12b-share-widget.md`, `13-settings.md` und
`git show` des Commits oben.

## Ergebnis der Bewertung (28.12.2026)
Geprüft im Code, mit Proben gegen `core/` und im Emulator (Android 14). „Neu“ stand vorher nicht in der Liste. **Der Inhaber hat A, B und C
am 28.12.2026 beschlossen, alles ist umgesetzt** und im Emulator nachgeprüft; was jetzt gilt und was davon ungeprüft ist, steht in
`docs/STATUS.md`. Offen sind hier nur noch die ungeprüften Punkte am Ende dieses Abschnitts.

**A. Fehler, nachgestellt**
- **A1 (neu, zu 35):** Ein gescheiterter Export löscht das Dokument auch dann, wenn man ein vorhandenes Backup überschreiben wollte
  (`BackupPage.export`). Mit einer beschädigten Datei in der Sammlung war das alte Backup weg. Löschen nur, was vorher leer war.
- **A2 (neu, zu 31):** „Rang als App-Symbol“ beendet die App, wenn sie über ihr Symbol geöffnet wurde: beim Umschalten, bei „Los geht's“
  und bei einem neuen Rang, denn Android beendet, was über den abgeschalteten Alias gestartet ist. Eine Aufnahme läuft weiter.
  Erst wechseln, wenn die App im Hintergrund ist; Dateiauswahl löst auch `onStop` aus. Mit `.AppActivity` (`emu.sh open`) unsichtbar.
- **A3 (42, 48):** Import stürzt ab bei tief verschachteltem JSON (ab rund 5000 Ebenen) und bei großen Backups: 8 MB gehen, 25 MB
  (18 000 km ohne Strecken) nicht (192 MB Speicher je App). Tiefe begrenzen, Kreis für Kreis lesen, sonst eine Meldung.
- **A4 (47):** Eine gelöschte Wegart kommt mit einer laufenden oder unterbrochenen Aufnahme zurück (ausgeblendet).

**B. Klein, lohnt sich**
- **B1 (15):** Gemeinden ohne Straßen (in Oberbayern 1 von 565, Rotter Forst Süd) bleiben bei 100 % „Angefangen“.
- **B2 (12):** Nach neuem Index ohne `settle()` steht ein erreichtes Ziel als offen da, bis die App das nächste Mal nach vorn kommt.
- **B3 (neu):** Nächstes Ziel „25 % der Straßen“: Der Balken ist fast voll, darunter steht nur „23 %“. Besser „23 % von 25 %“.
- **B4 (neu, nur im Code):** Update-Suche und „Neu in dieser Version“ hängen am Prozess. Mit automatischem Aufnehmen lebt er tagelang.
- **B5 (38, 49):** `reset_settings_text` nennt weder die Strecken, die bleiben, noch das Ende des automatischen Aufnehmens.
- **B6 (40, 41):** Eigene Überschrift für die nächste Fahrt; „simplified“ übersetzen.
- **B7 (50):** Nach „Schließen“ des Dialogs zur beschädigten Datei ist die Seite „Fortschritt“ leer, ohne Erklärung.
- **B8 (neu, nur im Code):** Fahrten, die auf Wegedaten warten, fehlen im Backup, ohne dass die Karte es sagt.
- **B9 (63):** „Einführung erneut zeigen“ während einer Aufnahme sperren.
- **B10 (10, 11, 13, 54, 66):** Dialog wartet auch nach `news.rank`; `news` leeren, wenn Gamification ausgeht; Gebiete nur für die offene
  Ebene rechnen (`AreasPage`, 11 000 Gemeinden: am Rechner 3 bis 30 ms); gleiche Marken nacheinander nur einmal; `emu.sh ui`
  löscht den alten Stand vorher.

**C. Geschmack:** 24, im geteilten Bild unter 1 % die Länge statt „0 %“.

**D. So lassen:** 1 bis 9, 14 (Ende des Balkens ist als Punkt mit 3,9 : 1 markiert), 21 bis 23, 25 bis 30, 33, 34, 36, 37, 39, 43, 51 (kein
Befund), 52, 53, 55 bis 57, 61, 62.

**Jetzt geprüft und in Ordnung:** 16, 17, 18; aus 45 `import_newer`, `export_unreadable`, Export mit Strecken, „Behalten“ und „Abbrechen“;
aus 46 Hardcore und Zurücksetzen mit automatischem Aufnehmen; 50 (zwei Dateien nacheinander, `recording.json` bei laufendem Dienst);
aus 59 der Absturz mit automatischem Aufnehmen. **Weiter ungeprüft:** 19, 20, 32, 44, 58, 60, 64, 65 und der Rest von 45, 46, 59.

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

## Paket 12b: Abweichungen und Lücken der Anleitung
21. **Unter der großen Zahl** steht zusätzlich `progress_collected`, sonst wäre sie ohne Beschriftung. „Unterwegs“ und Aufnahmen
    stehen als zwei Zahlen nebeneinander, nicht als Satz.
22. **Land ohne Gesamtzahl** (kein Index, oder Straßen nicht gewählt): gesammelte Länge statt Prozent, ohne Balken. Die Länder
    heißen nach `Locale`, sortiert nach Namen.
23. **Mehr als 8 Plaketten:** die ersten 8 Familien in der Reihenfolge des Hefts.
24. **Prozent eines Landes** sind abgerundet wie überall: Mit dem ganzen Index steht für Deutschland lange „0 %“ da.
25. **Zu lange Zeilen** im Bild werden kleiner gezeichnet statt mit „…“ gekürzt (Texte mit Zahlen werden nie gekürzt).
26. **Widget und Dienst:** `app.overview` wird jetzt auch ab der ersten Änderung gelesen; `Snapshot.sendApplyNotifications()`,
    weil ohne Oberfläche niemand Compose-Zustand meldet. Im Emulator (Android 14) mit zwei Änderungen in einem Prozess ohne
    Oberfläche geprüft, die Sperre nach „Stopp“ dafür in einem Wegwerf-Build auf 1 min verkürzt.
27. **Widget zählt nur Behaltenes**, wie die Seite „Fortschritt“: Eine per Benachrichtigung gestoppte Aufnahme erscheint erst,
    wenn sie in der App behalten wird oder die nächste beginnt.
28. **Sprache des Systems** geändert, während die App nicht läuft: Das Widget bleibt bis zum nächsten Öffnen in der alten.
29. **`minHeight` des Widgets ist 110 dp** statt 70 dp wie in der Vorlage (mit dem Inhaber am 28.12.2026 verglichen und so
    entschieden): Mit 70 dp bot Android 17 eine Zeile an, in der bei 130 % Schrift das letzte Wort und bei 200 % die dritte Zeile
    fehlte. Der Text ist senkrecht zentriert (vom Inhaber gewünscht, anders als in der Vorlage).
30. **Mehr im Widget** (vom Inhaber am 28.12.2026 gewünscht, über die Anleitung hinaus): Balken zum nächsten Rang und nächstes
    Ziel, ohne Gamification Aufnahmen und Strecke. `RankWidget` misst, was in die aktuelle Größe passt, und lässt zuerst das Ziel,
    dann den Balken weg. `widget_lines` hat dafür sechs Zeilen. Neuer Text `widget_goal`.
31. **Rang als App-Symbol** wechselt jetzt auch, während nur der Dienst läuft (nicht ausprobiert).

## Paket 12b: nicht geprüft
32. Android unter 12 und Android 16 (geprüft auf 14, die Widget-Höhe auch auf 17), echtes Handy, TalkBack, das Teilen bis in eine Ziel-App.

## Paket 13: Abweichungen und Lücken der Anleitung
Mit Sonnet 5.6 gebaut; nicht einzeln vom Inhaber entschieden.

33. **Update-Karte** ist die letzte in der Reihe „eine Karte zur Zeit“: Sie erscheint nur, wenn weder Weg noch Kreis angetippt ist
    und kein Hinweis auf fehlende Wege steht. „Unterste der Karten unten“ ließe sich auch als zusätzliche Karte darunter lesen.
34. **Import, beschädigte eigene Datei:** statt `import_failed` erscheint der Dialog zur Datei (`e.file != DataBundle.NAME`);
    „Diese Datei ist kein bekanntes Backup“ wäre falsch. Zu groß oder nicht lesbar: `import_failed`.
35. **Export gescheitert:** Das leere Dokument wird gelöscht, soweit der Anbieter das kann.
36. **App zurücksetzen** leert vorher auch die Zeilen des Widgets (es behielte sonst die alten Zahlen). Gesperrt mit neuem Text
    `reset_blocked`.
37. **Problem melden** hat rechts kein Symbol: Bei 200 % trennte es „mel-den“.
38. **Einstellungen zurücksetzen** ruft auch `RecordingService.refresh` auf: Es schaltet damit das automatische Aufnehmen aus
    und beendet eine laufende automatische Aufnahme.
39. **Zusätzlich:** `UpdateCheck.NEW_ISSUE`, `DataBundle.NAME`, Symbole der Wegarten (`ic_road_variant`, `ic_vector_line`,
    `ic_walk`, `ic_train`), `ic_shield_check_outline` für Hardcore. Beim Import wird gefeiert wie beim GPX-Import.

## Paket 13: mögliche Schwächen
40. **`movement_title`** auf der Seite „Aufnahme“ heißt „Womit warst du unterwegs?“, gemeint ist dort die nächste Fahrt (Text
    aus der Anleitung).
41. **Umrisse der Kreise:** `districts.attribution` endet auch auf Deutsch mit „simplified“.
42. **Großes Backup:** Bis 100 MB wird als ein Text gelesen; auf einem Handy könnte der Speicher vorher ausgehen.
43. **Verlassen der Seite** während Export oder Import: Die Arbeit läuft weiter, die Meldung sieht man nicht mehr.

## Paket 13: nicht geprüft
44. Echtes Handy, Android 10, TalkBack. Update-Karte und Neuigkeiten nur mit Testwerten, es gibt noch keine Version.
    „Auf GitHub ansehen“ und der Quellcode-Link nicht angetippt; bei „Problem melden“ nur gesehen, dass der Browser aufgeht.
45. Genauigkeit während einer Aufnahme ändern (nur im Code). `import_newer`, `import_partial`, `export_failed`,
    `export_unreadable` und Export mit Strecken. „Behalten“ und „Abbrechen“ beim Ausschalten von „Strecken speichern“.
    Rang als App-Symbol und Widget nach „App zurücksetzen“.
46. Hardcore nur umgeschaltet, die Wirkung nicht gesehen. Update-Suche beim Start mit eingeschaltetem Schalter; die Schalter
    Online-Karten, Updates und automatisches Laden nicht angetippt. Einstellungen zurücksetzen mit eingeschaltetem
    automatischem Aufnehmen. Das (i) bei Schienen nicht geöffnet. Hell auf Deutsch nicht angesehen.

## Paket 13: Prüfaufträge
Nicht nachgestellt und nicht bewertet.

47. **Wegart löschen und offene Aufnahme:** `removeKind` räumt Kreise und die vorgemerkte Aufnahme, nicht `recording.json`. Eine
    laufende oder unterbrochene Aufnahme bringt die gelöschte Art beim Beenden vermutlich wieder mit (ausgeblendet).
48. **Fremde oder kaputte Backup-Datei:** Kommt jede als `JsonException` oder `StorageException` an? Ansehen:
    `IllegalArgumentException` aus `DataStore` bei falschen Kennungen, sehr tief verschachteltes JSON, sehr große Datei.
49. **Einstellungen zurücksetzen:** „Strecken speichern“ geht aus, vorhandene Strecken bleiben ohne Nachfrage; der Dialogtext
    nennt sie nicht.
50. **Beschädigte Datei:** `setDamagedAside` bei laufendem Dienst (`recording.json`, `pending.json`); nach „Schließen“ kommt der
    Dialog erst beim nächsten Lesen wieder; mehrere beschädigte Dateien nacheinander.
51. **Datenschutz und Netz:** Update-Prüfung nur mit Schalter oder Knopf, der Text von „Problem melden“, Backup mit und ohne
    Strecken, keine Pfade oder Kreise in Meldungen und Log.

## Paket 13b: Abweichungen, Schwächen, nicht geprüft
Mit Sonnet 5.6 gebaut; nicht einzeln vom Inhaber entschieden.

52. **Über die Anleitung hinaus:** `app/proguard-rules.pro` (`-dontobfuscate`, Zeilennummern, wie Plate Quest), sonst wären
    Berichte eines Release unlesbar. `RecordingSession.add` hat dafür, dass „recording block“ vor dem Abgleich steht, den neuen
    Parameter `onBlock`.
53. **Abweichungen von Plate Quest:** Der Hinweis zu Meldungen und Uhrzeit steht immer bei den Details. In der Liste ist nur der
    Knopf des neuesten Berichts hervorgehoben. `CrashLog.note` schreibt nur den Namen der Ausnahme ins Log.
54. **Seitenmarken** wiederholen sich, wenn die Activity neu entsteht (Design, Sprache, Schriftgröße, Drehen). Bei einem Absturz
    in nativem Code bleiben nur die letzten drei Einträge; im Emulator waren es dreimal „page SETTINGS“.
55. **Art und Zeit** im Bericht: Ein Absturz in nativem Code und „Keine Reaktion“ gehen mit dem Text von Android hinaus (wie in
    Plate Quest); gesehen nur „NATIVE_CRASH: crash“.
56. **Uhrzeit:** Die Karte zeigt die Uhrzeit des Absturzes; dass sie beim Senden fehlt, steht erst bei den Details.
57. **Nebenbei gesehen (13):** „Einstellungen zurücksetzen“ bricht auf Deutsch bei 200 % als „zurückset-zen“ um.
58. Nicht geprüft: „Keine Reaktion“, Android 10 (merkt sich keine Abstürze), Teilen, ob GitHub das Formular gefüllt zeigt (im
    Emulator nur bis zur Begrüßung von Chrome), TalkBack, echtes Handy.
59. Nicht geprüft: Absturz beim Start selbst, ungelesener Bericht während einer laufenden Aufnahme, Absturz bei eingeschaltetem
    automatischem Aufnehmen; die Marken „recording block“, „recording finished“, „road data …“ und „import“ nur im Code.
60. Ein Release wurde nicht gebaut; geprüft ist nur, dass R8 die Klassennamen behält.

## Paket 13c: Abweichungen, offene und ungeprüfte Punkte
Mit Sonnet 5.6 gebaut; nicht einzeln vom Inhaber entschieden.

61. **Über die Anleitung hinaus:** Läuft beim App-Start eine Aufnahme, kommt auch die erste Einführung erst beim nächsten Start (die
    Aufnahme braucht ihre Seite). Fragt Android nach dem zweiten Nein nicht mehr nach dem Standort, öffnet der Knopf den
    `LocationDialog`, statt nichts zu tun. `DataStore.hasOpenRecording` ist neu.
62. **Update und Bereitschaft:** Solange die Seite „Neu in dieser Version“ offen ist, läuft keine Bereitschaft.
63. **„Erneut zeigen“ während einer Aufnahme:** Die Aufnahme läuft weiter, ist aber bis zum Ende der Einführung nicht zu sehen;
    AUTO mit „Aus“ und „Weiter“ beendet eine automatische.
64. Nicht geprüft: ein Update während einer unterbrochenen Aufnahme (soll erst beim nächsten Start kommen), Import in der
    Einführung, Konfetti bei „Los geht's“, TalkBack, echtes Handy, Android 10, Gerät ohne Bewegungssensor, ein Update über
    die Version vor 13c (dort kommt die volle Einführung, weil `introduced` nie gesetzt war).
65. Nicht geprüft: dynamische Farben und Sprache Englisch bei 200 %, Drehen auf anderen Seiten als „Standort“, „Nein“ bei
    Benachrichtigungen und bei „immer“ (nur Abbrechen und Nein beim Standort).
66. **Werkzeug:** Scheitert `uiautomator dump`, zeigt `tools/emu.sh ui` den alten Stand von `/sdcard/ui.xml`.

Danach: Was entschieden ist nach `docs/STATUS.md`, diese Datei löschen, wenn nichts offen bleibt.

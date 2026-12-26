<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 12b: Fortschritt als Bild teilen, Widget (`app/`)

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** 12. **Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`,
`ProgressPage.kt`, `StickerBook.kt`, `ShareFile.kt`, `AppLanguage.kt`, `RouteQuestApp.kt` und als Vorlage aus Plate Quest (nur
lesen, `../plate-quest/app/src/main/`): `kotlin/io/github/alexschmitz222/platequest/ShareImage.kt` (`renderOverall`, `drawBar`,
`drawPlaque`, `drawGoals`, `fit`), `PlateWidget.kt`, `res/layout/widget.xml`, `res/layout-v31/widget.xml`,
`res/xml/widget_info.xml`, die drei Farben `widget_*` und den `receiver` im Manifest.

## Bild (`ShareImage.kt`)
- `ToolButton` Teilen (`ic_share_variant_outline`, `share_progress`) ganz rechts in der Kopfzeile von „Fortschritt“, aktiv, sobald
  etwas gesammelt ist.
- Inhalt: Name der App, gesammelte Kilometer groß, darunter „unterwegs“ und Aufnahmen, dann Rang, je Land mit Gesammeltem eine
  Zeile mit Balken und Prozent der Straßen, zuletzt die erreichten Plaketten (je Familie die höchste, höchstens 8). Ohne
  Gamification ohne Rang und Plaketten.
- **Nie** eine Karte und nie ein Ort unterhalb des Landes. Unter dem Bild `map_attribution` ohne „BKG“ ist nicht nötig, weil keine
  Kartendaten zu sehen sind.
- Farben der App statt Türkis: Braun `R.color.ic_launcher_background`, Text und Flächen aus `LightColors`; das Bild ist immer
  hell. Als `ShareColours` in `Theme.kt`.
- Datei über `ShareFile.kt` als `cacheDir/share/route-quest-progress.png`. Zeichnen auf `Dispatchers.Default`.

## Widget (`RankWidget.kt`)
- `RankWidget : AppWidgetProvider`, 3 Zeilen wie in der Vorlage: Rang, gesammelte Kilometer, was bis zum nächsten Rang fehlt. Ohne
  Gamification: Name der App, Kilometer, leer. **Keine Orte.** Tippen öffnet die App.
- Die drei fertigen Zeilen liegen in den Einstellungen (`"widget_lines"`, mit Zeilenumbruch getrennt), damit das Widget nie die
  Sammlung lesen muss. Neu geschrieben, wenn sich `overview`, Sprache oder Gamification ändern. `updatePeriodMillis = 0`.
- Farben: `widget_background` `#F3E3D3`, `widget_text` `#3B2410`, `widget_text_soft` `#5E4630` in `values/colors.xml`; ab Android
  12 die Systemfarben wie in der Vorlage. Kontrast mindestens 4,5 : 1 (nachrechnen).

## Texte

| Schlüssel | en | de |
|---|---|---|
| `share_progress` | Share progress | Fortschritt teilen |
| `widget_description` | Your rank and how far it is to the next one. | Dein Rang und wie weit es bis zum nächsten ist. |
| `widget_missing` | %1$s to the next rank | Noch %1$s bis zum nächsten Rang |
| `widget_top` | Top rank reached | Höchster Rang erreicht |

Kilometer im Widget: `rank_collected`.

## Im Emulator ansehen
Bild aus der App ziehen (`run-as … cat cache/share/route-quest-progress.png`) und ansehen: deutsch, englisch, mit einem und mit
mehreren Ländern, lange Namen, ohne Gamification. Widget auf dem Startbildschirm, klein und groß gezogen, nach einer Aufnahme und
nach einem Sprachwechsel. Android 16 und, falls vorhanden, `RQ_AVD` mit einer Version unter 12 (sonst als ungeprüft melden).

## Fertig wenn
`tools/build.sh test` und `lint` grün, Liste angesehen. `docs/api.md`, `docs/STATUS.md`, `CHANGELOG.md`, `CHANGELOG.de.md`. Nicht
committen.

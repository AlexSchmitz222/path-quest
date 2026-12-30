<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 6b: Wachsende Karte und Kartenleuchten (`core/` und `app/`)

**Modell:** Sonnet 5.6, Effort high. **Vorher nötig:** 0b, sonst nichts. **Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`,
`docs/entwurf/vorlage.js`, `PlaceMotion.kt`, `Celebrations.kt`, `MainScreen.kt`, `SettingsPage.kt`, `DesignGallery.kt`, `CelebrationSound.kt`
und aus `Ride.kt` die Funktionen `Ride` (Ton-Uhr) und `swipeCode`. **Nicht lesen:** `rang-und-leuchten.html` (1 MB) und `rank_map.tsv`
(nur Zeilen daraus mit `head` oder `grep`).

## Ziel
1. **Wachsende Karte:** `RankView` ersetzt die Rang-Straße. Eine erfundene Landkarte wächst mit jedem Rang um ein Wahrzeichen mit eigener Stimme.
2. **Kartenleuchten:** Die versteckte Überraschung ersetzt die Fahrzeuge. Das eigene gesammelte Wegenetz leuchtet auf, im dunklen Design wie Licht in der Nacht, im
   hellen wie Glut auf Papier.

Der Inhaber hat Aussehen, Bewegung und Töne Stück für Stück abgenommen. **Nichts daran ändern oder „verbessern“**, auch nicht `Sounds.kt`,
`PlaceMotion.kt` und `rank_map.tsv`. Passt etwas nicht, nachfragen.

## Schon fertig
- `Sounds.glow()`, `greatGlow()`, `place(rank, rare)`: 22 050 Hz, mono. `PlaceMotion`: alle Zeitpunkte, Ton und Bild lesen beide daraus.
- `app/src/main/assets/rank_map.tsv`: die ganze Zeichnung, 473 Formen in Zeichenreihenfolge, alle festen Verschiebungen eingerechnet, geprüft gegen
  den Entwurf (hell und dunkel ohne Abweichung). `CelebrationSound.playSamples` achtet auf „lautlos“ und gibt dann `null` zurück.

## Dateien
- **Neu in `core/`:** `RankMap.kt`, `PlacePose.kt`, `Glow.kt` und je ein Test.
- **Neu in `app/`:** `RankMapView.kt` (`RankMapPicture`, `RankView`), `GlowLayer.kt`, `SoundClock.kt`.
- **Löschen:** `VehicleSounds.kt`, `VehicleMotion.kt` (core), `Ride.kt`, `RankRoad.kt` (app). `swipeCode` zieht nach `GlowLayer.kt` um,
  `rankName` nach `RankMapView.kt`. Danach darf `grep -rniE "vehicle|RankRoad|Rides" app/src core/src` nur noch den Schlüssel `"vehicle_sounds"` finden.

## Teil 1: `core/RankMap.kt`

```kotlin
enum class MapPart { FOLD, GROUND, SIDE, MAIN, STAND, TOP }

/** One line of rank_map.tsv. [width] null means filled, otherwise the path is a line. */
class MapShape(
    val part: MapPart, val rank: Int?, /** Drawn only with (true) or only without (false) the rare guest. */ val rare: Boolean?,
    /** Moves with this group of [PlacePose]. */ val group: String?, /** Missing in the pale preview. */ val landmark: Boolean,
    /** Where it stands: it grows from here. */ val footX: Float?, val footY: Float?,
    val paint: String, val width: Float?, val round: Boolean, val dash: List<Float>, val path: String,
)

class MapBox(val x: Float, val y: Float, val width: Float)   // middle and width of the square

object RankMap {
    const val SIZE = 1000f
    val boxes: List<MapBox>                       // "box" in vorlage.js
    fun parse(text: String): List<MapShape>       // skips lines starting with #; "-" means null
    /** How far (0 to 1) road [index] of [count] of the roads of rank [road] is coloured. The main road is the last. */
    fun coloured(road: Int, index: Int, count: Int, rank: Int, share: Float): Float
    /** Every fourth tap brings the rare guest, never twice in a row. [roll] is 0 to 1. */
    fun rare(last: Boolean, roll: Float): Boolean = !last && roll < 0.25f
}
```

## Teil 2: `core/PlacePose.kt`
Überträgt `pose()` aus `vorlage.js` ohne Android. Zeiten, die es in `PlaceMotion` gibt, von dort nehmen, nicht abschreiben.

```kotlin
/** A point p of the group goes to: pivot + move + rotate(angle) * scale * (p - pivot). [angle] in degrees, clockwise. */
data class Pose(val dx: Float = 0f, val dy: Float = 0f, val angle: Float = 0f, val sx: Float = 1f, val sy: Float = 1f,
    val pivotX: Float? = null, val pivotY: Float? = null, val alpha: Float = 1f)      // pivot null: the foot of the shape
class Puff(val x: Float, val y: Float, val radius: Float, val alpha: Float)
/** One of the arcs of the howling wolf around 214, 440 from -2.9 to -1.7 rad. */
class Arc(val radius: Float, val alpha: Float)
/** A floating music note; [angle] in degrees, [scale] per unit of the 24 x 24 symbol, [eighths] the written length: 1, 2 or 4. */
class Note(val x: Float, val y: Float, val angle: Float, val scale: Float, val alpha: Float, val step: Int, val eighths: Int)
class Drop(val x: Float, val y: Float, val alpha: Float)
class Scene(val groups: Map<String, Pose>, val notes: List<Note> = emptyList(), val rain: List<Drop> = emptyList(), val smoke: List<Puff> = emptyList(), /** Moves with "ship". */ val horn: List<Puff> = emptyList(),
    val arcs: List<Arc> = emptyList(), /** The lawn is mown from x 441 to here. */ val mownTo: Float? = null)
object PlacePose {
    fun seconds(rank: Int, rare: Boolean): Float      // LENGTH
    /** [t]: seconds of the sound, below 0 before it, null when nothing happens. */
    fun of(rank: Int, rare: Boolean, t: Float?): Scene
}
```

- Gruppen: `home`, `mower`, `cock`, `cow`, `church`, `heart0` bis `heart2`, `owl`, `wolf`, `steam`, `express`, `bolt`, `ship`, `plane`.
- `grow(k)` heißt `sx = 1 + 0,07 k`, `sy = 1 + 0,16 k` um den Fuß der Form.
- Drehpunkte: `home` 488/556, `church` 462/424, `wolf` 236/512, `ship` 120/96, `plane` 0/0.
- **Musiknoten** (`BELL`, `HORN`, `float` in `vorlage.js`): bei der Türklingel (Rang 0), der Kirchenglocke (Rang 2) und beim Alphorn (Rang 5), nie mit Gast. Dem Inhaber ist wichtig, dass sie **genau das zeigen, was erklingt**:
  - Kirche (nach dem Entwurf vom Inhaber ergänzt, fehlt in `vorlage.js`): je Schlag aus `PlaceMotion.churchStrokes` eine halbe Note, alle gleich hoch.
  - Ein Ton ist eine Note. Zeiten und Tonhöhen aus `PlaceMotion.doorBell` und `alphornNotes`, nichts abschreiben. Das Alphorn spielt **eine** Melodie aus 13 Tönen; die blassere, kleinere Reihe am rechten Berg
    ist das Echo (`ALPHORN_ECHO` später). Es fällt nie auf einen Ton der Melodie, ein Test in `PlaceMotionTest` sichert das.
  - Höhe in Notenstufen über dem tiefsten Ton: `round(7 · log2(f / tiefster))`. Klingel (Gis, E): 2, 0, 2, 0. Alphorn: 0, 3, 5, 7, 3, 7, 10, 7, 5, 7, 5, 0, 3. Eine Stufe ist ein halber Notenkopf. Alle Noten einer
    Szene heben und senken sich gemeinsam, damit die Höhen zueinander stimmen.
  - Achtel, Viertel oder Halbe nach der Länge (`HornTone.eighths`; Klingel: 2, 4, 2, 4). Beim Alphorn entstehen die Noten am Gipfel und ziehen gleichmäßig nach links weg, bei der Klingel fächern sie auf.
  - Nur sichtbare Noten zurückgeben, bei `t = null` keine.
- **Regen** (`rain` in `vorlage.js`): nur beim Gewitter, so lange wie im Ton (`PlaceMotion.RAIN`, `RAIN_IN`, `RAIN_OUT`), bei `t = null` keiner.
- Hupenwolken stehen im Entwurf relativ zum Schiff: 120 und 96 addieren.
- Rauch und Hupe: Anteil und Radius wie `puff()`. Rauch gibt es nur ohne Gast. `t = null` ist die Ruhelage; bei Gästen das Standbild
  (Schnellzug mittig, Flugzeug bei `AEROPLANE_PASS`, Herzen und Wolke sichtbar, Blitz aus).

## Teil 3: `app/SoundClock.kt`

```kotlin
/** Plays samples and says how far they are; without sound (switched off, silent phone) the clock runs on its own. */
class SoundClock(context: Context, samples: ShortArray?, volume: Float = 1f) { fun seconds(frameNanos: Long): Float; fun stop() }
```
Vorgehen wie in `Ride`: `AudioTrack.getTimestamp`, bis dahin 0, nach 600 ms ohne Zeitstempel ab Start zählen. Beides in `runCatching`, weil der Track sich selbst
freigibt. Töne **nicht auf dem Hauptthread** berechnen (`Dispatchers.Default`) und je Ton im Speicher behalten.

## Teil 4: `app/RankMapView.kt`

```kotlin
/** The map alone, square. Plays the arrival when [rank] is above [shown], then calls [onShown]. */
@Composable fun RankMapPicture(rank: Int, share: Float, shown: Int, onShown: (Int) -> Unit, modifier: Modifier = Modifier)
/** Map, name of the rank, [collected] ("140 km collected"), bar, [missing] and the seven dots. */
@Composable fun RankView(rank: Int, share: Float, collected: String, missing: String?, shown: Int, onShown: (Int) -> Unit, modifier: Modifier = Modifier)
@StringRes fun rankName(rank: Int): Int
```

**Zeichnen**
- Datei einmal abseits des Hauptthreads lesen, Pfade mit `PathParser().parsePathString(d).toPath()` bauen und behalten. Bis dahin nur der Grund.
- Quadrat (`aspectRatio(1f)`), `MaterialTheme.shapes.large`, Grund `MapColours.card`. In der Reihenfolge der Datei zeichnen, danach der Punkt „ich“.
- **Sichtbar:** `FOLD` immer. Straßen (`SIDE`, `MAIN`) mit Rang ≤ eigenem Rang. Alles andere mit Rang ≤ eigenem Rang voll; Rang + 1 blass; höhere gar nicht.
- **Blasse Vorschau:** Formen des nächsten Rangs ohne `landmark`, je Block (Boden, Stehendes) in einem `saveLayer` mit Alpha 0,22 und Farbsättigung 0.
- **Straßen:** erst ganz in `road` mit `width`, darüber der gesammelte Anteil (`PathMeasure.getSegment`) in `got` mit `width × 1,15`; runde Enden und Ecken.
- **Gäste:** `rare = true` nur, wenn der Gast da ist, `false` nur, wenn nicht. Beide Seiten blenden in 700 ms über, nichts ploppt auf. Beim Gehen behält der Gast
  seine letzte Stellung, bis er unsichtbar ist. Gäste gibt es nur beim eigenen Rang; frühere Ränge zeigen immer die Ruhelage ohne Gast.
- **Bewegliches ohne Zeile in der Datei:** Rauch (`rock`), Hupe (`snow`, Rand `rock` 0,6), Bögen des Wolfs (`moon`, Breite 3, runde Enden), gemähter Rasen (Rechteck
  441/590 bis x/604, `mown`, blendet mit dem Gast). Rauch über dem Zug, Rasen unter dem Mäher.
  Regentropfen (`rain`, Form in `vorlage.js` über `rain`, um 8° gedreht) über den Bergen, aber unter Blitz und Wolke: direkt vor der ersten Form von Rang 5 mit `rare = true`.
  Musiknoten über allem, nur unter dem Punkt: `got` mit Rand `card` (2,5 Einheiten, unter der Füllung), Pfade `NOTE` in `vorlage.js` als Konstanten, `x` und `y` sind die Mitte des Notenkopfs (12/17).
- **Punkt:** auf der Hauptstraße von Rang `min(5, rank)` beim Anteil, bei Rang 6 am Ende; `got`, Rand `app`, Maße in `vorlage.js`.

**Farben** (`paint`): `got` → `primary`, `road` → `outlineVariant`, `app` → `surface`, `ink` → `onSurface`. Der Rest kommt als `MapColours` (hell, dunkel) nach `Theme.kt`,
fest und unabhängig von den Systemfarben. Ein `#…` in der Datei ist eine feste Farbe.

| Name | hell | dunkel | Name | hell | dunkel |
|---|---|---|---|---|---|
| `card` | F4EAD9 | 211B14 | `fold` | 0D000000 | 0DFFFFFF |
| `water` | 8FC3DC | 24505F | `shore` | E9D29A | 6A5937 |
| `field` | DFD58F | 4A4526 | `field2` | C9D79A | 38452A |
| `tree` | 6F9B5A | 4C7446 | `tree2` | 55824A | 3A5C38 |
| `wall` | FFFDF8 | D8C7B6 | `wall2` | E2D2C2 | A08D7C |
| `roof` | C4553A | B5553C | `roof2` | 9D3F2A | 8A3C29 |
| `rock` | A99C94 | 6E655F | `rock2` | 877B75 | 524A46 |
| `snow` | FFFFFF | E6E1DC | `moon` | F0B93A | FFD97A |
| `glow` | FF9D2E | FFF0C9 | `rain` | 4A93BB | 8FC3DC |
| `mown` | E0F2B2 | 546C3C | | | |

**Ablauf**
- **Erreichen** (`rank > shown`): Kamera in 1,1 s von `boxes[shown]` nach `boxes[rank]` (Smoothstep `u²(3−2u)`). Nach 0,55 s wachsen die Wahrzeichen in 0,7 s aus ihrem Fuß (Skala 0 → 1,
  `CubicBezierEasing(.3f, 1.5f, .5f, 1f)`). Nach **0,9 s** beginnen Ton und Bewegung zusammen, davor `t = -1`. Nie mit Gast. Bei mehreren neuen Rängen nur der letzte. Danach `onShown(rank)`.
- `rank < shown` (nach Zurücksetzen): sofort zeigen, ohne Ton, `onShown(rank)`.
- **Tipp auf die Karte:** Szene erneut oder Gast (`RankMap.rare`, Zufall aus `Random`). Der vorige Ton endet sofort. Die stehenden Tiere (Hahn, Kuh, Eule, Wolf) hüpfen dabei in 0,4 s wie beim Wachsen.
- Nach seiner Szene blendet jeder Gast wieder aus, und das Wahrzeichen (Hahn, Eule, Schiff) kommt zurück. Das gilt auch bei „Animationen aus“, dort ohne Überblenden.
- `withFrameNanos` nur, solange sich etwas bewegt. Verlassen der Seite oder `ON_STOP` beendet Ton und Szene, die Ruhelage steht dann da.
- **Animationen aus** (`rememberMotion()` ist `false`): keine Bewegung. Karte sofort in der neuen Größe, beim Tipp das Standbild (`t = null`) und der Ton.
- Töne nur mit `settings.game && settings.surpriseSounds`: Ohne Gamification ist der Schalter nicht zu sehen.

**Bedienung:** Die Karte ist ein Knopf (`Role.Button`, ohne Ripple) mit Beschreibung und `onClickLabel`. Unter der Karte: Name (`headlineSmall`), `collected`, `ProgressBar`, `missing`, dann sieben Punkte
mit Häkchen (`ic_check`) für erreichte Ränge in einer `AppCard`. Die Punkte sind für TalkBack **ein** Text („Rang 3 von 7“). Bei 200 % Schrift wird nichts abgeschnitten.

**Neue Einstellung:** `var shownRank: Int`, Schlüssel `"shown_rank"`, Standard 0, unlesbare Werte zählen als 0. Paket 12 reicht sie an `RankView` weiter.

## Teil 5: `core/Glow.kt`

```kotlin
/** The net in rings around the middle of the densest area. All lengths in metres (or units of the rank map). */
class GlowNet(val near: Float, val midX: Float, val midY: Float, val minX: Float, val minY: Float, val maxX: Float, val maxY: Float,
    /** Per ring: x1, y1, x2, y2, … of its pieces; may be empty. */ val rings: List<FloatArray>)
/** [x], [y], [width]: what the screen shows. [fronts]: how far each wave has come. */
class GlowFrame(val dark: Float, val x: Float, val y: Float, val width: Float, val fronts: List<Float>, val tail: Float, val all: Float)
object Glow {
    const val NEAR_METRES = 12_000f; const val SECONDS = 3.2f; const val GREAT_SECONDS = 6.8f
    fun metres(lines: Collection<Line>): List<FloatArray>             // x to the east, y to the SOUTH, around the first point
    fun net(lines: List<FloatArray>, near: Float): GlowNet?           // null without any piece
    fun ring(distance: Float, near: Float): Int;  fun distance(ring: Int, near: Float): Float
    fun frame(net: GlowNet, great: Boolean, t: Float, aspect: Float): GlowFrame?   // aspect = height / width; null after the end
    fun light(frame: GlowFrame, distance: Float): Float               // 0 to 1
}
```

**Privatsphäre:** Das Licht hängt nur von der Entfernung zur Mitte ab. `lines` nie in ihrer Reihenfolge auswerten; ein Test sichert, dass eine gemischte Liste dasselbe Ergebnis hat.

- `metres`: x = Δlon · cos(lat des ersten Punkts nach Sortierung), Erdradius aus `Geo`. Den Bezugspunkt aus dem Mittel der kleinsten und größten Werte nehmen, nicht aus der Reihenfolge.
- **Mitte:** Raster mit `near / 3`; Länge jedes Stücks der Zelle seiner Mitte zuschlagen; der 3×3-Block mit der größten Summe gewinnt (bei Gleichstand der kleinste x-, dann y-Index).
  Mitte = nach Länge gewichteter Mittelpunkt der Stücke im Block.
- **Ringe:** `ring = floor(ln(1 + 1,5 · d / near) / ln 1,03)`, `distance` ist die Umkehrung. d = Abstand der Stückmitte.
- **Menge begrenzen:** Punkte auf ein Raster runden (`near / 800` bis zum Abstand `1,5 · near`, sonst Gesamtbreite / 800), gleiche Stücke (auch umgekehrt) und Stücke der Länge 0 weglassen.
  Bleiben mehr als 12 000, das äußere Raster verdoppeln, bis es passt, höchstens 6-mal.
- **`frame`**, mit `lim(u)` = auf 0 bis 1 begrenzt, `ease(u) = u²(3−2u)`:
  - `dark = min(lim(t / 0,35), lim((Ende − t) / 0,6))`.
  - Eine Welle: `width = near`, Mitte wie oben, `fronts = [1,645 · near · lim(t / 2,6)]`, `tail = 0,61 · near`, `all = 0`.
  - Großes Leuchten: `total = max(near, 1,1 · max(maxX − minX, (maxY − minY) / aspect))`, `p = ease(lim((t − 1) / 3,6))`, `width = near · (total / near)^p`,
    Mitte wandert mit `p` zur Mitte des Ganzen, `fronts = [1,44 · width · lim(t / 4,9)]`, `tail = width · (0,6 − 0,3 · p)`,
    `all = lim((t − 4,7) / 0,35) · (1 − 0,45 · lim((t − 5,2) / 1,2))`.
  - Großes Leuchten bei nur einer Gegend (`total ≤ 1,5 · near`): drei Wellen, `fronts[k] = 1,645 · near · lim((t − 1,7 k) / 2,6)`, `tail` wie bei einer Welle; Zoom und `all` wie oben.
- **`light`**: je Welle `x = (front − d) / tail`; bei `x ≤ 0` ist sie 0, sonst `max(min(1, 8x) · max(0, 1 − x), 0,28)`. Ergebnis ist das Größte aus allen Wellen und `all`.

## Teil 6: `app/GlowLayer.kt` und Anschluss
- `Celebrations`: `rides`, `ridesPlayed`, `ride()` weg. Neu `fun glow(great: Boolean = false)` und `var roads: suspend () -> Collection<Line> = { emptyList() }` („Paket 8 liefert die gesammelten Linien“). Ein Aufruf,
  während es leuchtet, tut nichts.
- `GlowLayer()` steht in `CelebrationLayer()` an der Stelle von `Rides`. Linien und Netz abseits des Hauptthreads vorbereiten, dann starten Dunkelheit und Ton (`glow`/`greatGlow` über `SoundClock`, nur mit `game && surpriseSounds`) zusammen.
  Das vorbereitete Netz nicht behalten.
- **Nichts gesammelt:** die Straßen aus `rank_map.tsv` mit `PathMeasure` alle 7 Einheiten abtasten, `near = 526`.
- **Zeichnen** (`vorlage.js`, `GLOW`, `mix`, `frame`): erst die ganze Fläche, dann alle Ringe, dann je Ring mit `light = a > 0` zwei Höfe und der Kern. Alle Deckkräfte mal `dark`. Hell oder dunkel nach dem Design der App
  (`isDark(settings.theme)`), nicht nach dem System.

  | | dunkel | hell |
  |---|---|---|
  | Fläche | `#130D09`, 0,985 | `#FFF8EC`, 1 |
  | alle Ringe, 1,8 dp | `#7A5636`, 0,55 | `#C9A888`, 0,7 |
  | Höfe | `#FF9D2E`: 12 dp mit `0,10 a`, 6 dp mit `0,25 a` | `#FF8A1F`: 14 dp mit `0,14 a`, 7 dp mit `0,38 a` |
  | Kern | `#FFE2B0`, 2,4 dp, Deckkraft `a` | 2,6 dp, **deckend**, Farbe von `#FFB768` (a = 0) bis `#C23C00` (a = 1) gemischt |

  Der Kern ist im Hellen deckend, weil sich sonst die runden Enden zweier Ringe als dunkle Punkte zeigen. Die grauen nicht gesammelten Wege des Entwurfs entfallen. Je Ring ein `Path`, einmal gebaut; Strichbreiten durch den Maßstab teilen. Farben nach `Theme.kt`.
- Ein Tipp beendet das Leuchten mit dem Ton. Darunterliegendes ist solange nicht bedienbar. Beim Abspielen einmal für TalkBack ansagen (`liveRegion`).
- **Animationen aus:** ein Standbild 2 s lang (`t = 1,8`, groß `t = 5`), mit Ton.
- `MainScreen`: `Modifier.swipeCode { tick(); app.celebrations.glow(great = true) }`, Kommentar anpassen.
- `SettingsPage`: Die Zeile mit der Version steht schon auf der Unterseite „Daten und Info“ (`AppVersion()`). Fünf Tipps mit höchstens 900 ms Abstand: `tick()` und `glow()`.
  Mit `pointerInput`/`detectTapGestures`, nicht `clickable`: Es bleibt ein Geheimnis, TalkBack soll keinen Knopf ohne Wirkung ansagen.
- `AppSettings`: `vehicleSounds` heißt jetzt `surpriseSounds`. **Der gespeicherte Schlüssel bleibt `"vehicle_sounds"`** (Kommentar dazu).
- `DesignGallery`: statt „Danger“-Fahrt und `RankRoad`: `RankView` mit „Next rank“ sowie Knöpfe „Glow“ und „Great glow“.

## Texte

| Name | Englisch | Deutsch |
|---|---|---|
| `surprise_sounds`, `_short`, `_hint` (statt `vehicle_sounds…`) | Text unverändert | Text unverändert |
| `play_sound` (statt `vehicle_play`) | Play the sound | Ton abspielen |
| `rank_map` | Imaginary map, newest landmark: %1$s | Erfundene Landkarte, neuestes Wahrzeichen: %1$s |
| `landmark_0` … `landmark_6` | House, Farm, Village, Forest, Town, Mountains, Sea | Haus, Bauernhof, Dorf, Wald, Stadt, Berge, Meer |
| `rank_of` | Rank %1$d of %2$d | Rang %1$d von %2$d |
| `glow_running` | Your collected roads light up | Deine gesammelten Wege leuchten auf |
| `glow_running_empty` | A little map lights up | Eine kleine Karte leuchtet auf |

`rank_here` entfällt. Symbol der Einstellung: `ic_image_filter_hdr` statt `ic_car`; `ic_car` löschen, falls danach unbenutzt.

## Testfälle (`core`)

| Test | Erwartet |
|---|---|
| `parse` der echten Datei (`../app/src/main/assets/rank_map.tsv`) | 473 Formen; jeder Pfad beginnt mit `M`; alle Gruppen aus Teil 2 kommen vor, keine andere |
| Alle `paint` der Datei | aus der Farbtabelle, `got`, `road`, `app`, `ink` oder `#…` |
| Straßen | Rang 0 bis 5 haben je genau eine `MAIN`, Rang 6 keine |
| `coloured`: früherer Rang / späterer Rang | 1 / 0 |
| `coloured`: eigener Rang, Anteil 0,5, 4 Straßen | 1, 1, 0 für die Nebenstraßen, Hauptstraße 0,5 |
| `rare(true, 0f)`, `rare(false, 0.24f)`, `rare(false, 0.25f)` | nein, ja, nein |
| `of(4, false, 0f)`, `of(4, false, 5.4f)`, `of(4, true, 1f)`: `steam.dx` | −531, 0, 0 (die Dampflok bleibt für den Schnellzug stehen) |
| `of(4, true, 1.7f)` / `1.2f`: `express.dx` | 0 / −410 |
| Rauch bei `of(4, true, 2f)` / `of(4, false, 2f)` | leer / nicht leer, höchstens 12 |
| `of(6, true, 2.4f).plane` | `dx` 430, `dy` 250, Winkel −12, Skala 2,7 |
| `of(6, false, -1f)` / `of(6, false, null)`: `ship.dx` | −190 / 0 |
| `of(5, true, …).bolt.alpha` bei 0,65 / 0,75 / null | 1 / 0 / 0 |
| Noten bei `of(0, false, 0.6f)` / `of(0, true, 0.6f)` / `of(0, false, null)` | 2 / 0 / 0 |
| Noten bei `of(0, false, 2.2f)`: Stufen und `eighths` | 2, 0, 2, 0 und 2, 4, 2, 4 |
| Noten bei `of(5, false, 0.5f)` / `1.6f` / `8.15f` | 2 / 7, davon 3 blasse / 0 |
| Alphorn bei `of(5, false, 1.6f)`, linker Berg ohne den neuesten Ton: Abstände der `y` | im Verhältnis der Stufen 0, 3, 5 |
| Regen bei `of(5, true, …)`: 0 / 3 / 6,4 / null; `of(5, false, 3f)` | keiner sichtbar / alle 36, y zwischen 438 und 710 / keiner sichtbar / leer; leer |
| Jeder Rang, mit und ohne Gast, `t` von −1 bis `seconds` in 0,05 | keine Ausnahme, alle Werte endlich, Alpha und Radien ≥ 0 |
| Jeder Ton ist höchstens 0,5 s länger als `seconds` | gilt für alle 14 |
| `metres`: zwei Punkte 0,01° nach Norden | y sinkt um 1 112 m (± 2) |
| `net(emptyList())` | `null` |
| `net`: 20 km Wege in A, 5 km Wege 100 km entfernt | Mitte in A |
| `net` mit gemischter und umgedrehter Linienliste | gleiche Mitte, gleiche Ringe (als Mengen) |
| Dasselbe Stück doppelt, einmal rückwärts | einmal im Netz |
| `ring(distance(n) + ein wenig)` für n = 0 bis 200 | n |
| 100 000 zufällige Stücke in 500 km (fester Startwert) | höchstens 12 000 Stücke, unter 2 s |
| `frame` eine Welle bei 0 / 1 / 3,3 s | `dark` 0 / 1 / `null` |
| Großes Leuchten, 500 km Ausdehnung | `width` wächst nie rückwärts von 12 km bis 550 km, `fronts` wächst nie rückwärts |
| Großes Leuchten, eine Gegend | drei `fronts` |
| `light` vor der Welle / weit dahinter / bei `all = 1` | 0 / 0,28 / 1 |

## Im Emulator ansehen (`tools/emu.sh`, immer mit Fenster)
Über die Design-Galerie (Einstellungen, „Daten und Info“): alle 7 Ränge, jeder Gast mindestens einmal, Ankunft mit Zoom; hell, dunkel, Systemfarben; 200 % Schrift; Animationen aus
(`settings put global animator_duration_scale 0`, danach zurück auf 1); beide Leuchten ohne gesammelte Wege, **hell und dunkel**; 5-mal auf „Version“; Wischfolge hoch, hoch, runter, runter, links, rechts, links, rechts; App währenddessen
verlassen (kein Ton läuft weiter). Bilder mit dem Entwurf vergleichen: `docs/entwurf/rang-und-leuchten.html?light#r4.6` (`?dark`; Zahl = Rang und Anteil, `b` dahinter = Gast, `@1.7` = Sekunde).
Update prüfen: Vorversion installieren, „Überraschungstöne“ ausschalten, neue Version darüber: bleibt aus.

## Nicht in diesem Paket
Die Seite „Fortschritt“ mit echtem Rang (Paket 12), echte gesammelte Linien (Paket 8). Nicht prüfbar ohne Handy: Klang, Vibration, Akku. Das so in `docs/STATUS.md` schreiben.

## Fertig wenn
`tools/build.sh test` und `tools/build.sh lint` sind grün, jede Zeile der Tabelle hat einen Test, alles Obige ist angesehen. `python3 tools/check_ui.py --update` (die Zahl sinkt). `docs/api.md`, `docs/STATUS.md`,
`CHANGELOG.md` und `CHANGELOG.de.md` ergänzen; das Leuchten dort nur als „versteckte Überraschung“ nennen. Nicht committen.

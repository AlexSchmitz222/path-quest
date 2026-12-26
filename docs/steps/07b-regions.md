<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 7b: Wegedaten laden und die Seite „Regionen“ (`app/`)

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** 7a. **Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`,
`RouteQuestApp.kt`, `AppSettings.kt`, `MainScreen.kt`, `SettingsPage.kt` (Aufbau der Unterseiten), `Components.kt`,
`UpdateCheck.kt`.

## Ziel
Wegedaten für die 401 Kreise laden, behalten, aktualisieren und löschen, von Hand oder (Schalter) automatisch, wenn wartende
Punkte sie brauchen.

## Dateien
- **Neu:** `RoadServerHttp.kt`, `RoadLoader.kt`, `RegionsPage.kt`.
- **Ändern:** `RouteQuestApp.kt`, `AppSettings.kt`, `Components.kt` (`ListPage`), `MainScreen.kt`, `DesignGallery.kt` (`ListPage`
  braucht dort keinen Platz).
- **Neue Symbole** (Pictogrammers, `ic_<name>.xml` in der Form der vorhandenen): `magnify`, `refresh`, `pin-outline` →
  `ic_pin_outline`. `magnify` gibt es in Plate Quest (`../plate-quest/app/src/main/res/drawable/`), die anderen beiden mit diesen
  Pfaden:
  - `refresh`:
    `M17.65,6.35C16.2,4.9 14.21,4 12,4A8,8 0 0,0 4,12A8,8 0 0,0 12,20C15.73,20 18.84,17.45 19.73,14H17.65C16.83,16.33 14.61,18 12,18A6,6 0 0,1 6,12A6,6 0 0,1 12,6C13.66,6 15.14,6.69 16.22,7.78L13,11H20V4L17.65,6.35Z`
  - `pin-outline`: `M16,12V4H17V2H7V4H8V12L6,14V16H11.2V22H12.8V16H18V14L16,12M8.8,14L10,12.8V4H14V12.8L15.2,14H8.8Z`

## Teil 1: Gemeinsames in `RouteQuestApp`

```kotlin
/** For work that goes on when the page changes. */
val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
val store by lazy { DataStore(File(filesDir, "data")) }
val library by lazy { RoadLibrary(File(filesDir, "roads"), File(cacheDir, "roads"), BuildConfig.ROADS_URL, RoadServerHttp) }
val book by lazy { RoadBook(store, districts, library, { settings.kinds }, { settings.hardcore }) { scope.launch { changes++ } } }
/** Grows with every change of the collected roads or the road files; a key for what pages compute. */
var changes by mutableIntStateOf(0); internal set
val loader by lazy { RoadLoader(this) }
/** Confetti for what a change brought; package 12 adds the dialog. */
fun celebrate(gain: Gain)
```
- `celebrate`: `celebrations.big()` bei Plakette, Rang oder abgeschlossenem Kreis, sonst `small()` bei fertigen Straßen, sonst
  nichts.
- `book`, `store` und `library` nie auf dem Hauptthread benutzen. Seiten lesen und ändern immer über
  `suspend fun <T> read(default: T, block: () -> T): T` in `RouteQuestApp`: `Dispatchers.IO`, fängt nur `StorageException`, merkt
  sie in `damaged: StorageException?` (Compose-Zustand) und gibt `default` zurück. Paket 13 zeigt `damaged` an; bis dahin `Log.w`
  nur mit dem Klassennamen.
- `MainScreen`: `Page.REGIONS` zeigt `RegionsPage(back)` statt der leeren Seite.
- `MainScreen`: `LifecycleEventEffect(ON_START)` ruft `app.opened()`: auf `IO`
  `book.open(System.currentTimeMillis(), LocalDate.now().toEpochDay())`, dann `celebrate`, dann `loader.automatic()`.

`RoadServerHttp`: `object : RoadServer`, `HttpURLConnection`, 15 s Verbindungs- und 30 s Lesezeit, `User-Agent: RouteQuest`, sonst
keine Kopfzeilen. 404 → `FileNotFoundException`, anderes als 200 → `IOException("HTTP …")` ohne Adresse. Schließen des Stroms
trennt die Verbindung.

`AppSettings`: `autoRoads` (`flag("auto_roads")`, Standard aus) und `roadsHost: String?` (`"roads_host"`, der Rechner, dem zuletzt
zugestimmt wurde).

## Teil 2: `RoadLoader`

```kotlin
/** Loads road data, one district after the other, also while other pages are open. Use it on the main thread. */
class RoadLoader(private val app: RouteQuestApp) {
    val queue: List<String>          // the one being loaded first
    val progress: Float              // of the first one, 0 to 1
    val problem: RoadProblem?        // why the last try ended
    val failed: List<String>         // what is still missing because of it
    val searching: Boolean           // refreshIndex is running
    fun load(districts: Collection<String>, keep: Boolean)
    fun cancel();  fun retry();  fun dismiss()
    fun refreshIndex()
    fun automatic()
}
```
- Alle `val` sind Compose-Zustand. Ein Kreis nach dem anderen:
  `library.load(id, keep, progress) { before, after -> book.replace(before, after) }`, danach `book.settle()`,
  `app.celebrate(gain)`, `app.changes++`, `library.tidy(book.needed())`. Doppelte Kreise nicht einreihen.
- `progress` ruft `ensureActive()` auf und meldet den Anteil höchstens alle 100 ms. `cancel()` leert die Schlange sofort; das
  laufende Laden endet spätestens nach dem nächsten Block. Ein neues Laden wartet darauf (`Mutex`).
- Ein Fehler beendet die ganze Schlange: `problem` und `failed` setzen, **nicht** von selbst wiederholen. `retry()` lädt `failed`.
- `automatic()` tut nur etwas, wenn alles gilt: `settings.autoRoads`;
  `library.host == (settings.roadsHost ?: Rechner von ROADS_URL)`; `book.needed()` nicht leer; Schlange leer; seit dem App-Start
  noch kein automatischer Versuch gescheitert. Dann `load(needed, keep = false)`. Aufgerufen in `opened()` und beim Einschalten
  des Schalters; Paket 11 ergänzt „nach der Aufnahme“ und „nie, solange aufgenommen wird“. **Nie aus einem Dienst.**
- `refreshIndex()`: `library.loadIndex()`, `changes++`. Nur auf Knopfdruck. Der Index wird nie beim Öffnen einer Seite geladen.

## Teil 3: `ListPage` (`Components.kt`)
`ListPage(title, onBack, modifier, actions) { … LazyListScope }`: Kopfzeile wie `SubPage` (gemeinsame private Funktion), darunter
eine `LazyColumn` mit Abstand `Spacing.small`. Für Seiten mit vielen Zeilen; alle anderen bleiben bei `SubPage`.

## Teil 4: `RegionsPage(onBack)`
Zwei Ansichten wie in `SettingsPage`: Liste und ein Kreis (`rememberSaveable`, `BackHandler`, `slideTransition`). Daten:
`produceState` mit `changes`, `queue` und `settings.kinds` als Schlüssel, auf `IO`: `library.loaded()`, `library.index`,
`book.needed()`, `store.waiting()`, `store.unreadable()`.

**Liste**, Kopfzeile mit `ToolButton` `refresh` „Nach neuen Wegedaten suchen“ (`active`, solange `searching`). Von oben:
1. Anderer Rechner: Ist `library.host` nicht der, dem zugestimmt wurde, `AppCard` mit `regions_host` und `PillButton`
   „Einverstanden“ (setzt `roadsHost`).
2. Beim Laden: `AppCard` mit Name, `ProgressBar`, „noch %d Kreise“ und `PillButton` „Abbrechen“.
3. Nach einem Fehler: `AppCard` mit Symbol `alert_outline`, Text zu `problem`, „Erneut versuchen“ und „Schließen“. `NO_DATA` und
   `APP_TOO_OLD` ohne „Erneut versuchen“.
4. Fehlende Wegedaten (nur wenn `needed` nicht leer): `SectionTitle`, `regions_needed_text`, die Zeilen, `PillButton` „Alle laden“
   (`Primary`, `keep = !autoRoads`).
5. Unlesbare Wartedateien: `InfoRow` mit `waiting_unreadable` und Knopf „Löschen“ (`removeUnreadable`).
6. Schalter „Wegedaten automatisch laden“ (`SettingToggle`, Texte unten).
7. Suchfeld (`OutlinedTextField`, eine Zeile, Symbol `magnify`, Löschkreuz). Sucht ohne Rücksicht auf Groß- und Kleinschreibung in
   Kreisname und Kennung.
8. Geladen: `SectionTitle`, die Zeilen.
9. Alle übrigen Kreise nach Land, Länder in der Reihenfolge ihrer Namen, darin nach Namen (`Collator` der Sprache).

**Zeile:** `FilledRow` mit `ListItem`: `districtName(district)`; darunter bei geladenen „2,1 MB“
(`Formatter.formatShortFileSize`), „ · automatisch geladen“ und gegebenenfalls „ · neue Wegedaten verfügbar“ (`current == false`);
bei anderen die Größe aus dem Index oder nichts. Geladene tragen `ic_check_circle`.

**Ein Kreis** (`SubPage`, Titel `districtName`):
- `InfoRow` Zustand (geladen, automatisch geladen, nicht geladen) und Größe, bei nicht geladen und ohne Index
  `region_size_unknown`.
- Wartende Punkte: `InfoRow` `region_waiting` mit dem Tag, an dem sie gelöscht werden (`epochDay + 30`, `formatDate`), und Knopf
  „Jetzt löschen“ mit Rückfrage.
- Knöpfe: nicht geladen „Wege laden“ (`Primary`, `keep = true`); neue Fassung „Aktualisieren“ (`Primary`, behält den Zustand);
  automatisch geladen „Behalten“ (`ic_pin_outline`); geladen „Löschen“ (`Danger`) mit Rückfrage. Läuft das Laden dieses Kreises,
  statt der Knöpfe Balken und „Abbrechen“.
- `InfoLink` „Mehr dazu“ mit `region_privacy`.

## Texte

| Schlüssel | en | de |
|---|---|---|
| `regions_search_new` | Look for new road data | Nach neuen Wegedaten suchen |
| `regions_host` | The road data now comes from %1$s. Its operator sees your IP address and which district you load. | Die Wegedaten kommen jetzt von %1$s. Der Betreiber sieht deine IP-Adresse und welchen Kreis du lädst. |
| `regions_host_agree` | Agree | Einverstanden |
| `regions_loading` | Loading %1$s | %1$s wird geladen |
| `regions_left` (Mehrzahl) | %d more district / %d more districts | noch %d Kreis / noch %d Kreise |
| `cancel` | Cancel | Abbrechen |
| `retry` | Try again | Erneut versuchen |
| `road_offline` | The road data could not be loaded. Check your connection and try again. | Die Wegedaten konnten nicht geladen werden. Prüfe deine Verbindung und versuche es noch einmal. |
| `road_no_data` | There is no road data for this area yet. | Für diese Gegend gibt es noch keine Wegedaten. |
| `road_app_too_old` | The new road data needs a newer version of the app. What you have loaded keeps working. | Die neuen Wegedaten brauchen eine neuere Version der App. Was du geladen hast, funktioniert weiter. |
| `road_damaged` | The road data arrived damaged. Try again later. | Die Wegedaten kamen beschädigt an. Versuche es später noch einmal. |
| `road_no_space` | There is not enough free space on this device. | Auf diesem Gerät ist nicht genug Speicher frei. |
| `regions_needed` | Missing road data | Fehlende Wegedaten |
| `regions_needed_text` | Without them, part of your journeys cannot be counted. | Ohne sie lässt sich ein Teil deiner Fahrten nicht zählen. |
| `regions_load_all` | Load all | Alle laden |
| `waiting_unreadable` (Mehrzahl) | %d file with waiting points is damaged / %d files with waiting points are damaged | %d Datei mit wartenden Punkten ist beschädigt / %d Dateien mit wartenden Punkten sind beschädigt |
| `delete` | Delete | Löschen |
| `auto_roads` | Load road data automatically | Wegedaten automatisch laden |
| `auto_roads_short` | When a journey needs them | Wenn eine Fahrt sie braucht |
| `auto_roads_hint` | After a recording, the app loads the districts you came through, about 1 MB each, and only while it is open. GitHub, where the data lies, then sees your IP address and which districts you load. Automatically loaded data takes up at most 50 MB; what you do not keep is cleared away again. Your collection stays. | Nach einer Aufnahme lädt die App die Kreise, durch die du gekommen bist, je etwa 1 MB und nur, solange sie offen ist. GitHub, wo die Daten liegen, sieht dann deine IP-Adresse und welche Kreise du lädst. Automatisch Geladenes belegt höchstens 50 MB; was du nicht behältst, wird wieder aufgeräumt. Deine Sammlung bleibt. |
| `search` | Search | Suchen |
| `search_clear` | Clear the search | Suche leeren |
| `search_none` | Nothing found. | Nichts gefunden. |
| `regions_loaded` | Loaded | Geladen |
| `region_loaded` | Loaded | Geladen |
| `region_automatic` | Loaded automatically | Automatisch geladen |
| `region_not_loaded` | Not loaded | Nicht geladen |
| `region_newer` | New road data available | Neue Wegedaten verfügbar |
| `region_size_unknown` | About 1 MB | Etwa 1 MB |
| `region_load` | Load roads | Wege laden |
| `region_update` | Update | Aktualisieren |
| `region_keep` | Keep | Behalten |
| `region_delete_title` | Delete road data? | Wegedaten löschen? |
| `region_delete_text` | Your collected roads and all numbers stay. The map no longer shows what is still missing here. | Deine gesammelten Wege und alle Zahlen bleiben. Die Karte zeigt hier nicht mehr, was noch fehlt. |
| `region_waiting` | Points of a journey wait here for road data. They are deleted on %1$s. | Hier warten Punkte einer Fahrt auf Wegedaten. Am %1$s werden sie gelöscht. |
| `region_waiting_delete` | Delete now | Jetzt löschen |
| `region_waiting_title` | Delete waiting points? | Wartende Punkte löschen? |
| `region_waiting_text` | This part of the journey is then not collected. | Dieser Teil der Fahrt wird dann nicht gesammelt. |
| `region_privacy` | Road data is always loaded for a whole district, so nobody learns more than that. GitHub sees your IP address and the district. Afterwards everything works offline. | Wegedaten werden immer für einen ganzen Kreis geladen, mehr erfährt niemand. GitHub sieht deine IP-Adresse und den Kreis. Danach funktioniert alles offline. |

Länder `state_01` bis `state_16` (en / de): Schleswig-Holstein · Hamburg · Lower Saxony / Niedersachsen · Bremen · North
Rhine-Westphalia / Nordrhein-Westfalen · Hesse / Hessen · Rhineland-Palatinate / Rheinland-Pfalz · Baden-Württemberg · Bavaria /
Bayern · Saarland · Berlin · Brandenburg · Mecklenburg-Western Pomerania / Mecklenburg-Vorpommern · Saxony / Sachsen ·
Saxony-Anhalt / Sachsen-Anhalt · Thuringia / Thüringen. Zuordnung in `stateName(id): String` (`Components.kt`, `when` über die
zwei Ziffern; unbekannt: die Kennung selbst).

## Im Emulator ansehen
Zwei Fenster: `tools/emu.sh roads` und `tools/emu.sh fresh`. Erster Anschluss des Speichers unter Android, deshalb auch
`tools/emu.sh log` ansehen.
1. Ohne Index: alle Kreise, nach Ländern. Miesbach suchen, laden, Zeile „Geladen“ mit Größe. App beenden, öffnen: noch da.
2. München (Stadt) laden und sofort abbrechen; Seite wechseln, während geladen wird: läuft weiter. In `files/roads` und
   `cache/roads` liegt keine `.part` (`tools/emu.sh adb shell run-as io.github.alexschmitz222.routequest ls -la files/roads`), das
   Dateidatum ist 1970.
3. `roads` beenden, laden: Fehlerkarte, „Erneut versuchen“ nach dem Neustart des Servers. Ein Kreis außerhalb Oberbayerns: „noch
   keine Wegedaten“.
4. Behalten, löschen, Rückfragen. Dunkel, 200 % Schrift, Deutsch und Englisch (`ui` genügt).

## Nicht in diesem Paket
Wartende Punkte entstehen erst mit 9 und 10; dort das automatische Laden im Emulator prüfen. Laden von der Karte aus: Paket 8.

## Fertig wenn
`tools/build.sh test` und `lint` grün, Liste oben angesehen, `docs/api.md`, `docs/STATUS.md`, `CHANGELOG.md`, `CHANGELOG.de.md`
ergänzt. Nicht committen.

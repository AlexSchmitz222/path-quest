<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 13c: Einführung und „Neu in dieser Version“

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** 13b. **Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`,
`AppActivity.kt`, `AppSettings.kt`, `RouteQuestApp.kt`, `SettingsPage.kt`, `BackupPage.kt`, `LocationAccess.kt` und aus Plate
Quest (nur lesen): `app/src/main/kotlin/io/github/alexschmitz222/platequest/Onboarding.kt` ganz.

## Ziel
Beim ersten Start richtet man die App in kleinen Schritten ein, eine Entscheidung je Seite. **Bis zur Antwort bleibt alles aus,
was ins Netz geht.** Nach einem Update zeigt sie nur, was neu ist.

## Umsetzung
- `Onboarding.kt` nach der Vorlage: Wischen, „Überspringen“, „Zurück“, „Weiter“, Punkte, Zusammenfassung mit «Hervorhebung». Statt
  des ViewModels `context.app.settings`. Feste Maße (72, 80, 36, 8, 16 dp) als `IntroSizes` nach `Theme.kt`; `FilledTonalButton`
  durch `PillButton` ersetzen.
- Schalter und Auswahlen nicht nachbauen: aus `SettingsPage.kt` als Funktionen herausziehen und an beiden Stellen benutzen
  (`LanguageChoice`, `ThemeChoice`, `KindToggles`, `OnlineMapToggle`, `UpdateToggle`, `GameToggles`).
- `AppSettings.lastVersion: String?` (`stored("last_version", null, …)`), auch von `reset()` ausgenommen.
- Entscheidung einmal je App-Start in `RouteQuestApp`, Zustand `intro: Intro?` (überlebt den Neuaufbau beim Sprachwechsel; die
  Seite hält `rememberPagerState`):

| Lage | Folge |
|---|---|
| `!introduced` | `Intro.First`, alle Schritte außer `UPDATED` |
| `introduced`, `lastVersion` älter als `versionName` | `Intro.Update(lastVersion)`: `UPDATED` und Schritte, deren `since` neuer als `lastVersion` ist. Gibt es dazu weder Neuigkeiten noch Schritte: nichts zeigen, `lastVersion` setzen |
| `introduced`, `lastVersion` fehlt oder ist gleich | nichts, `lastVersion` setzen |
| Knopf „Einführung erneut zeigen“ | `Intro.Again`, wie `First` |

- `AppActivity` zeigt `Onboarding` statt `MainScreen`, nach `CrashScreen` (13b). Eine wartende `app.request` (11) wird danach
  ausgeführt. Läuft oder wartet eine Aufnahme, kommt `Update` erst beim nächsten Start.
- Ende und „Überspringen“: `introduced = true`, `lastVersion = versionName`, `intro = null`. Nur am Ende über „Los geht's“
  `celebrations.small()`. Während der Einführung keine Update-Prüfung und kein `loader.automatic()`; danach `opened()`.
- Zurück auf der ersten Seite: bei `First` schließt die App, sonst endet die Einführung.

## Schritte (`Step`, in dieser Reihenfolge)
| Schritt | Symbol | Inhalt |
|---|---|---|
| `UPDATED` | App-Symbol | Neuigkeiten seit `lastVersion` (gleiche Bausteine wie die Seite „Neuigkeiten“), ohne „Unreleased“ |
| `WELCOME` | App-Symbol | `welcome_text`, darunter **sichtbar** (nicht hinter „Mehr dazu“) `onboarding_welcome_privacy`, Sprache |
| `KINDS` | `ic_road_variant` | vier Wegarten, alle an, mindestens eine; `onboarding_kinds_size`. Hardcore-Modus hier **nicht** erwähnen |
| `LOCATION` | `ic_crosshairs_gps` | was aufgezeichnet wird; `PillButton` „Standort erlauben“ (`rememberLocationRequest`), nach der Zusage stattdessen `onboarding_location_ok` mit `ic_check_circle`. Ablehnen ist in Ordnung |
| `AUTO` | `ic_record_circle_outline` | Schalter „Automatisch aufnehmen“, siehe unten; fehlt auf Geräten ohne Bewegungssensor |
| `ROADS` | `ic_download` | Schalter „Wegedaten automatisch laden“, siehe unten |
| `MAPS` | `ic_map` | `OnlineMapToggle`, aus |
| `UPDATES` | `ic_update` | `UpdateToggle`, aus |
| `LOOK` | `ic_palette` | Design, dynamische Farben |
| `PLAY` | `ic_gamepad_variant_outline` | Gamification, Tagesserie, Rang als App-Symbol |
| `IMPORT` | `ic_import` | Import eines Backups (Karte 2 aus `BackupPage`) und `GpxImportCard`; nur, wenn noch nichts gesammelt ist (beim Öffnen einmal feststellen, damit der Schritt nach dem Import nicht verschwindet) |
| `TIPS` | `ic_information_outline` | vier Tipps |
| `DONE` | `ic_flag_outline` | `onboarding_done_text`, Zusammenfassung; jede Zeile führt zu ihrem Schritt |

**`AUTO`:** Der Schalter steht bei `First` auf „An“, sonst auf `settings.autoRecord`, und ist wie bei `ROADS` nur ein Vorschlag. „Weiter“ mit
„An“ fragt nach den Rechten (Ablauf aus 11c) und schaltet erst ein, wenn alle da sind; bei einem Nein bleibt es aus, und es geht trotzdem
weiter. Wischen auf eine spätere Seite und „Überspringen“ fragen nichts und lassen die Einstellung unverändert. Die Bereitschaft beginnt erst
nach der Einführung.

**`ROADS`:** Der Schalter steht bei `First` auf „An“, sonst auf `settings.autoRoads`. Er ist nur ein Vorschlag im Zustand der
Seite (`rememberSaveable`); gespeichert wird erst, wenn man **weitergeht** (Knopf oder Wischen auf eine spätere Seite).
„Überspringen“ davor oder auf dieser Seite lässt die Einstellung unverändert, also beim ersten Mal aus. Was GitHub sieht, steht
sichtbar im Text.

## Texte
`back` gibt es schon, `introduction` steht als `SectionTitle` in den Einstellungen zwischen „Rückmeldung“ und „Zurücksetzen“.

| Schlüssel | en | de |
|---|---|---|
| `introduction` | Introduction | Einführung |
| `repeat_welcome` | Show the introduction again | Einführung erneut zeigen |
| `onboarding_skip` | Skip | Überspringen |
| `onboarding_next` | Next | Weiter |
| `onboarding_step` | Step %1$d of %2$d: %3$s | Schritt %1$d von %2$d: %3$s |
| `onboarding_new` | New in this version | Neu in dieser Version |
| `onboarding_update_title` | Welcome to version %1$s | Willkommen in Version %1$s |
| `onboarding_update_text` | Here is what changed since you last opened the app. | Das hat sich geändert, seit du die App zuletzt geöffnet hast. |
| `welcome_title` | Welcome to Route Quest | Willkommen beim Streckensammler |
| `welcome_text` | Collect the roads and paths you travel, by car, by train, by bicycle or on foot: every new one colours your map. | Sammle die Wege, auf denen du unterwegs bist, mit Auto, Bahn, Fahrrad oder zu Fuß: Jeder neue färbt deine Karte. |
| `welcome_start` | Let\'s go | Los geht\'s |
| `onboarding_welcome_privacy` | Everything stays on this device: no account, no cloud, no tracking. The next steps set up the app, one decision each. All of them are optional and can be changed later. | Alles bleibt auf diesem Gerät: kein Konto, keine Cloud, kein Tracking. Die nächsten Schritte richten die App ein, eine Entscheidung pro Seite. Alle sind freiwillig und später änderbar. |
| `onboarding_kinds_text` | Choose what counts. If you switch a kind on later, it starts at zero. | Wähle, was zählt. Schaltest du eine Wegart später ein, beginnt sie bei null. |
| `onboarding_kinds_size` | For each district you load about 1 MB once, whatever you choose. | Je Landkreis lädst du einmal etwa 1 MB, egal was du wählst. |
| `onboarding_location_title` | Your location | Dein Standort |
| `onboarding_location_text` | The app only uses it while you record or look at your position on the map. It compares the recording with the map and keeps which roads you travelled, without time or order. | Die App nutzt ihn nur, solange du aufnimmst oder auf der Karte deinen Standort ansiehst. Sie vergleicht die Aufnahme mit der Karte und merkt sich, welche Wege du genommen hast, ohne Zeit und Reihenfolge. |
| `onboarding_location_details` | Recording needs the precise location; Android asks for it. A running recording always shows a notification. The app only needs the location in the background if you choose automatic recording on the next page. If road data is missing, points wait without their time of day until it is loaded, at most 30 days. Complete tracks are only kept if you switch that on in the settings. | Zum Aufnehmen braucht die App den genauen Standort; Android fragt danach. Eine laufende Aufnahme zeigt immer eine Benachrichtigung. Den Standort im Hintergrund braucht die App nur, wenn du auf der nächsten Seite das automatische Aufnehmen wählst. Fehlen Wegedaten, warten Punkte ohne Uhrzeit, bis sie geladen sind, höchstens 30 Tage. Ganze Strecken bewahrt die App nur auf, wenn du das in den Einstellungen einschaltest. |
| `onboarding_location_allow` | Allow location | Standort erlauben |
| `onboarding_location_ok` | Location is allowed | Standort ist erlaubt |
| `onboarding_auto_title` | Record automatically? | Automatisch aufnehmen? |
| `onboarding_auto_text` | The app can start by itself when you set off, even when it is closed. A notification tells you every time. Android then asks for the location “all the time” and shows a quiet notification while the app waits. | Die App kann von selbst starten, wenn du aufbrichst, auch wenn sie geschlossen ist. Eine Benachrichtigung sagt es dir jedes Mal. Android fragt dafür nach dem Standort „immer“ und zeigt eine leise Benachrichtigung, solange die App wartet. |
| `onboarding_roads_title` | Load road data? | Wegedaten laden? |
| `onboarding_roads_text` | To know which roads you travelled, the app needs the road data of the district, about 1 MB each. If you like, it loads it by itself after a recording. GitHub then sees your IP address and which districts you load. Otherwise you load it yourself under “Regions”. | Um zu wissen, welche Wege du genommen hast, braucht die App die Wegedaten des Kreises, je etwa 1 MB. Auf Wunsch lädt sie sie nach einer Aufnahme selbst. GitHub sieht dann deine IP-Adresse und welche Kreise du lädst. Sonst lädst du sie selbst unter „Regionen“. |
| `onboarding_maps_title` | Online maps? | Online-Karten? |
| `onboarding_maps_text` | Without them, the map shows only the districts and your roads. With them, a detailed map with rivers, forests and towns lies beneath. | Ohne sie zeigt die Karte nur die Kreise und deine Wege. Mit ihnen liegt darunter eine genaue Karte mit Flüssen, Wäldern und Orten. |
| `onboarding_maps_details` | The map comes from VersaTiles, with data from OpenStreetMap. Their server then sees your IP address and which area you look at. | Die Karte kommt von VersaTiles, mit Daten von OpenStreetMap. Deren Server sieht dann deine IP-Adresse und welche Gegend du ansiehst. |
| `onboarding_updates_title` | Check for updates? | Nach Updates suchen? |
| `onboarding_updates_text` | Route Quest is not in an app store, so it cannot tell you about new versions by itself. If you like, it asks GitHub at every start whether a newer release exists and shows a card with a link. You can also look by hand in the settings. | Der Streckensammler liegt in keinem App-Store und kann dir deshalb nicht von selbst sagen, dass es eine neue Version gibt. Auf Wunsch fragt er bei jedem Start bei GitHub nach einer neueren Version und zeigt dann eine Karte mit Link. In den Einstellungen kannst du auch von Hand nachsehen. |
| `onboarding_updates_details` | GitHub then sees your IP address. Nothing is downloaded or installed: you install an update yourself from the release page. | GitHub sieht dann deine IP-Adresse. Es wird nichts heruntergeladen oder installiert: Ein Update installierst du selbst von der Release-Seite. |
| `onboarding_look_title` | How it looks | Aussehen |
| `onboarding_look_text` | Light, dark or like the system, and if you like, with the colours of your wallpaper (Android 12 and newer). | Hell, dunkel oder wie das System, und auf Wunsch mit den Farben deines Hintergrundbilds (ab Android 12). |
| `onboarding_play_title` | Your way of playing | Dein Spielstil |
| `onboarding_play_text` | Collecting comes with ranks, stickers and a day streak. Switch all of it off if you only want the map, or keep the game and drop just the streak. | Beim Sammeln gibt es Ränge, Plaketten und eine Tagesserie. Schalte alles aus, wenn du nur die Karte willst, oder behalte das Spiel und lass nur die Serie weg. |
| `onboarding_import_title` | Bring your roads along | Bring deine Wege mit |
| `onboarding_import_text` | Do you already have a backup of Route Quest or tracks from another app as GPX? Import them now and your collection starts filled. You can also do this at any time in the settings. | Hast du schon ein Backup vom Streckensammler oder Strecken aus einer anderen App als GPX? Importiere sie jetzt, dann beginnt deine Sammlung gefüllt. Das geht auch jederzeit in den Einstellungen. |
| `onboarding_tips_title` | Tips | Tipps |
| `tip_shortcut` | Long-press the app icon and choose “%1$s”, or add the tile to the quick settings, to start right away. | Halte das App-Symbol gedrückt und wähle „%1$s“ oder füge die Kachel zu den Schnelleinstellungen hinzu, um gleich loszulegen. |
| `tip_train` | On a train, sit by the window: reception is better there. | Setz dich in der Bahn ans Fenster: Dort ist der Empfang besser. |
| `tip_backup` | There is no cloud: save a backup now and then under Settings, Data and about, Import & export. | Es gibt keine Cloud: Sichere deine Sammlung ab und zu unter Einstellungen, Daten und Info, Import & Export. |
| `tip_settings` | Everything from these steps can be changed in the settings, where you can also show them again. | Alles aus diesen Schritten lässt sich in den Einstellungen ändern; dort kannst du sie auch noch einmal ansehen. |
| `onboarding_done_title` | All set | Alles bereit |
| `onboarding_done_text` | Start a recording on the page “Record” and set off. | Starte auf der Seite „Aufnehmen“ eine Aufnahme und zieh los. |
| `onboarding_summary` | Your settings | Deine Einstellungen |
| `sum_change` | Change | Ändern |
| `sum_lang_system` | The app uses «your phone\'s language». | Die App nutzt «die Sprache deines Handys». |
| `sum_lang_de` | The app is in «German». | Die App ist auf «Deutsch». |
| `sum_lang_en` | The app is in «English». | Die App ist auf «Englisch». |
| `sum_kinds` | You collect «%1$s». | Du sammelst «%1$s». |
| `sum_location_on` | The location is «allowed». | Der Standort ist «erlaubt». |
| `sum_location_off` | The location is «not allowed yet». Android asks when you record. | Der Standort ist «noch nicht erlaubt». Android fragt beim Aufnehmen. |
| `sum_auto_on` | Recordings start «automatically». | Aufnahmen starten «automatisch». |
| `sum_auto_off` | You start recordings «yourself». | Aufnahmen startest du «selbst». |
| `sum_roads_on` | Road data is loaded «automatically». | Wegedaten werden «automatisch» geladen. |
| `sum_roads_off` | You load road data «yourself». | Wegedaten lädst du «selbst». |
| `sum_maps_on` / `sum_maps_off` | Online maps are «on». / Online maps are «off». | Online-Karten sind «an». / Online-Karten sind «aus». |
| `sum_updates_on` | Updates are checked «at every start». | Nach Updates wird «bei jedem Start» gesucht. |
| `sum_updates_off` | Updates are «not» checked. | Nach Updates wird «nicht» gesucht. |
| `sum_look_system` | The look follows «your phone». | Das Aussehen folgt «deinem Handy». |
| `sum_look_light` / `sum_look_dark` | The app is «light». / The app is «dark». | Die App ist «hell». / Die App ist «dunkel». |
| `sum_dynamic_on` | It uses «the colours of your wallpaper». | Sie nutzt «die Farben deines Hintergrundbilds». |
| `sum_streak_on` | The day streak is «on»: it counts. | Die Tagesserie ist «an»: sie zählt. |
| `sum_streak_off` | The day streak is «off»: it is not shown. | Die Tagesserie ist «aus»: sie wird nicht angezeigt. |
| `sum_game_off` | Gamification is «off»: no ranks, stickers or streak. | Gamification ist «aus»: keine Ränge, Plaketten oder Serie. |
| `sum_rankicon_on` | The app icon shows «your rank». | Das App-Symbol zeigt «deinen Rang». |
| `sum_rankicon_off` | The app icon keeps «its colour». | Das App-Symbol behält «seine Farbe». |

Titel von `KINDS` ist `kinds_title` (13). Die Wegarten in `sum_kinds` verbindet `ListFormatter` (`android.icu`) der gewählten
Sprache. „%1$s“ in `tip_shortcut` ist `shortcut_record_short` (11).

## Im Emulator ansehen
1. **Frisch** (`tools/emu.sh fresh`): alles auf „Weiter“; danach in den Einstellungen prüfen: automatisch laden an, Karte und
   Updates aus. Noch einmal frisch, sofort „Überspringen“: alle aus, auch das automatische Aufnehmen. Noch einmal frisch, bei `ROADS` ausschalten.
2. **Ohne Netz vor der Antwort:** frisch starten, `tools/emu.sh roads` laufen lassen und bis `ROADS` blättern: Der Rechner darf
   keine Anfrage sehen.
3. **Update:** `versionName` und `CHANGELOG*.md` nur vorübergehend auf 0.2.0 mit einem erfundenen Abschnitt, darüber installieren
   (`install`): nur „Willkommen in Version 0.2.0“, Gesammeltes noch da, beim nächsten Start nicht mehr. **Danach zurückändern**
   (`git diff` zeigt es).
4. Sprache in Schritt 1 wechseln: Die Seite bleibt stehen. Drehen in der Mitte. Zurück auf jeder Seite. 200 % Schrift, beide
   Sprachen, hell/dunkel.
5. Über die Kachel starten, bevor die Einführung fertig ist: Die Aufnahme beginnt erst danach.

## Fertig wenn
`tools/build.sh test` und `lint` grün, Liste angesehen. `docs/api.md`, `docs/STATUS.md`, `CHANGELOG.md`, `CHANGELOG.de.md`. Nicht
committen.

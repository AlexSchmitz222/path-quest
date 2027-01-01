<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 16c: Automatik, Benachrichtigung und Seite (`app/`, etwas `core/`)

**Modell:** Sonnet 5.6, Effort high. **Vorher nötig:** 16b. **Danach:** Review von 16a bis 16c mit Opus, Effort xhigh (Dienst, Rechte, Datenschutz, Akku).
**Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`, `RecordingService.kt`, `RecordPage.kt`, `RecordingSettings.kt`, `MainScreen.kt`, `AutoRecordToggle.kt`,
`Components.kt` und die Texte `standby_*`, `auto_*`, `background_*`.

## Ziel
Der Inhaber bekam rund um die Uhr „Bereit, startet, wenn du aufbrichst“ und wusste nicht, ob es stimmt. **Gewünscht:** leise und ausblendbar. Die
Benachrichtigung zeigt nur geprüfte Zustände (`Readiness` aus 16b), echte Störungen melden sich einzeln, und eine Seite „Automatik“ zeigt, was heute war.

## Aus 16b zu beachten
- Der Zustand steht in `app.recording.checked` (`Checked`: Zustand, Zeitpunkt, bei `ENDED` der Grund `exit` aus `ApplicationExitInfo`), auch wenn der Dienst nicht läuft; `null` heißt
  ausgeschaltet oder noch nicht geprüft. `standbyText` im Dienst zeigt für `LOCATION_OFF`, `LOCATION_ASLEEP` und `ENDED` noch den Text von `READY`.
- Die Benachrichtigung des Dienstes immer unter `foregroundId` schicken: Endet eine Aufnahme bei ausgeschaltetem Standort im Hintergrund, behält er deren Nummer.
- Eine Störung ohne Dienst (`ENDED`, `NOT_ALLOWED`, `LOCATION_OFF` nach Neustart oder Update) meldet niemand sonst: Die Benachrichtigung muss vom `StandbyReceiver` aus gehen. Nach
  Neustart oder Update mit ausgeschaltetem Standort kommt die Bereitschaft auch dann erst beim Öffnen, wenn er wieder an ist; der Text darf nichts anderes versprechen.
- Welches Zeichen eine Suche auslöste, weiß bisher nur `AutoStart`; für „Heute“ muss es heraus.
- `tools/emu.sh verify` löst die Selbstprüfung sofort aus, `wifi`, `charge` und `audio` die Zeichen.

## Abweichungen bei der Umsetzung (01.01.2027)
- Kein `setDeleteIntent`: Gleicher Inhalt wird nie neu geschickt, also bleibt eine weggewischte Benachrichtigung von selbst weg.
- Solange eine Störung gemeldet ist, sagt der leise Hinweis „Automatik pausiert“ (`standby_paused`), sonst widersprächen sich beide.
- Die gemeldete Störung steht in den Einstellungen (`told_problem`), sonst käme sie nach jedem Neustart des Prozesses noch einmal.
- `Checked.exit` und `checkInBackground` sind entfallen; der Grund half niemandem, und `standByInBackground` genügt.
- Der Dienst hört auf Standort und Energiesparmodus, damit eine Meldung sofort verschwindet und nicht erst nach bis zu 30 min.
- Die Meldungen haben keinen Titel: Android setzt den Namen der App darüber.

## Benachrichtigungen
Ganz ohne geht es nicht: Ohne Google-Dienste darf eine App nur mit einem Dienst samt Benachrichtigung auf Bewegung warten.

| Zustand | Kanal | Inhalt |
|---|---|---|
| `READY` | `standby` (Id bleibt, `MIN`) | `standby_title`, darunter `standby_last` (Wochentag und Uhrzeit, ab 6 Tagen das Datum), ohne Start seit dem Einrichten nichts |
| `HELD` | `standby` | `standby_held` |
| `INTERRUPTED` | `standby` | wie bisher |
| Störung | `standby_problem` (neu, `DEFAULT`, ohne Ton und Vibration) | `problem_*`, Knopf „Beheben“; einmal je Störung, verschwindet, sobald es wieder geht |

- **Dauerhinweis:** `VISIBILITY_SECRET` (nicht auf dem Sperrbildschirm), kein Punkt am Symbol, keine Orte und Kilometer. Nur neu schicken, wenn sich der Inhalt ändert.
  Hat jemand sie weggewischt (`setDeleteIntent`), kommt sie erst mit dem nächsten neuen Inhalt wieder. Knöpfe `standby_hide` (öffnet
  `ACTION_CHANNEL_NOTIFICATION_SETTINGS` dieses Kanals) und `standby_off`.
- **Störungen:** `LOCATION_OFF` und `LOCATION_ASLEEP` erst melden, wenn eine Suche ansteht; wer den Standort nachts ausschaltet, soll nichts hören. `NOT_ALLOWED`, `NO_SENSOR` und
  `ENDED` sofort. „Beheben“ führt zur passenden Einstellung oder zur Seite „Automatik“, dort hilft `rememberAutoRequest`.
- Ist der Kanal `standby` ausgeblendet, läuft alles weiter; `canTellStart` prüft weiter nur `recording_started`.

## Seite „Automatik“
`AutomaticPage.kt`, `Page.AUTOMATIC` (`tab = false`), geöffnet über die Statuszeile auf „Aufnehmen“ (`StandbyNow` wird zu **einer** antippbaren Zeile `FilledRow`) und aus den
Einstellungen. Hauptaufgabe: zeigen, ob es läuft.
1. **Zustand** groß, darunter „geprüft um …“. Dann die vier Voraussetzungen: Standort, Berechtigungen, Bewegungssensor, läuft seit. Jede mit Symbol **und** Wort,
   bei einer Störung mit „Beheben“.
2. **Heute:** `StandbyLog` (neu in `core/`, mit Tests): höchstens 30 Einträge, gleiche in Folge zusammengefasst („7:10 bis 7:55: 3-mal gesucht, nicht unterwegs“). Arten:
   gestartet (mit dem Zeichen, das es auslöste), gesucht und nicht unterwegs, gesucht ohne Empfang, nicht bereit von … bis …. **Nur im Arbeitsspeicher**, keine Orte, kein Log. Leer: `EmptyState`.
3. **Benachrichtigung:** Knopf „Ausblenden“ oder „Wieder zeigen“, je nach Zustand des Kanals; ein Satz, warum es ganz ohne nicht geht (`InfoButton`).
4. **Akku im Hintergrund:** `BackgroundUse` zieht aus den Einstellungen hierher. Hat Android die App beendet, dazu ein Link zu den Akku-Einstellungen (nur öffnen, keine Berechtigung).

## Texte

| Schlüssel | en | de |
|---|---|---|
| `standby_channel` | Automatic recording is on | Automatik an |
| `standby_title` | Automatic recording is on | Automatik an |
| `standby_last` | Last started: %1$s | Zuletzt gestartet: %1$s |
| `standby_held` | Automatic recording takes a break until %1$s | Automatik macht Pause bis %1$s |
| `standby_hide` | Hide | Ausblenden |
| `problem_channel` | Automatic recording: problems | Automatik: Störungen |
| `problem_location_off` | Automatic recording is paused: location is off | Automatik pausiert: Standort ist aus |
| `problem_saver` | Automatic recording is paused: battery saver turns the location off while the screen is dark | Automatik pausiert: Der Energiesparmodus schaltet den Standort bei dunklem Bildschirm aus |
| `problem_permission` | Automatic recording is paused: a permission is missing | Automatik pausiert: Eine Berechtigung fehlt |
| `problem_sensor` | Automatic recording is paused: the motion sensor cannot be switched on | Automatik pausiert: Der Bewegungssensor lässt sich nicht einschalten |
| `problem_ended` | Automatic recording is off: Android ended the app. Tap to start it again. | Automatik ist aus: Android hat die App beendet. Tippe, um sie wieder zu starten. |
| `page_automatic` | Automatic recording | Automatik |

Die Texte der Seite kommen dazu, jeweils en und de, Zahlen über `plurals`. „Automatik“ (en „automatic recording“) ist der eine Begriff dafür; der Schalter heißt weiter „Automatisch
aufnehmen“. Nicht mehr gebrauchte `standby_*` löschen.

## Im Emulator ansehen
1. Jede Störung einmal (Standort aus, Energiesparmodus, Berechtigung, `cmd activity stop-app`): genau eine Meldung, „Beheben“ führt ans Ziel, danach ist sie weg.
2. Dauerhinweis wegwischen und ausblenden: Er bleibt weg, Bewegung und Fahrt starten trotzdem eine Aufnahme. Sperrbildschirm: nichts davon zu sehen.
3. Seite „Automatik“ leer, nach mehreren Suchen, nach einem Start, bei einer Störung. Android 14 und die neueste Fassung.
4. Frische Installation, Update über 0.1.7 (der alte Kanal behält seine Einstellung), Neustart. 200 % Schrift, dunkel, beide Sprachen, TalkBack-Beschriftungen.

## Fertig wenn
`tools/build.sh test` und `lint` grün, `tools/check_ui.py` und `check_texts.py` nicht gestiegen, Liste angesehen. `docs/api.md`, `docs/STATUS.md`, `CHANGELOG.md`, `CHANGELOG.de.md`,
README. Nicht committen.

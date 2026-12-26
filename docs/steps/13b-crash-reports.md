<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 13b: Absturzberichte

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** 13. **Lies nur** diese Datei, `CLAUDE.md`, `RouteQuestApp.kt`,
`AppActivity.kt`, `SettingsPage.kt`, `UpdateCheck.kt`, `SafeStart.kt` und aus Plate Quest (nur lesen):
`app/src/main/kotlin/io/github/alexschmitz222/platequest/CrashLog.kt`, `CrashScreen.kt`,
`core/src/main/kotlin/io/github/alexschmitz222/platequest/core/CrashReport.kt`, `core/src/test/kotlin/…/CrashReportTest.kt`.

## Ziel
Nach einem Absturz zeigt der nächste Start einen Bericht, den man auf GitHub melden, teilen oder kopieren kann. **Nichts wird von
selbst gesendet, und nie steht ein Ort darin.**

## Umsetzung
- `CrashReport.kt` samt Test nach `core/`, `CrashLog.kt` und `CrashScreen.kt` nach `app/` übernehmen: Paketnamen in `OWN_FRAME`,
  SPDX, Texte. `CrashLog.install(this)` steht in `RouteQuestApp.onCreate` **zuerst**. `UpdateCheck.ISSUES_NEW` = `NEW_ISSUE` aus
  13 (nur eine Konstante).
- `AppActivity`: gibt es `CrashLog.files.unseen()`, zeigt sie `CrashScreen` statt der App, ohne `RouteQuestApp.store`, `book` oder
  `library` anzufassen. Damit kommt man auch aus einem Absturz beim Start heraus. Läuft gerade eine Aufnahme, zuerst die App.
- `SettingsGroup.CRASHES` („Absturzberichte“, `ic_bug_outline`), Zeile unter „Problem melden“, kein `parent`-Umbau nötig:
  `parent = null`, aber nicht in der Liste oben.
- `openLink` ruft wieder `CrashLog.note` auf.

## Strenger als in Plate Quest
- Meldungen von Ausnahmen fehlen beim Senden schon (`withoutMessages`). Zusätzlich rundet `forSending()` die Zeit auf den Tag
  (UTC): Ein öffentlicher Bericht soll nicht sagen, wann jemand unterwegs war.
- `mark` nur mit festen englischen Wörtern, nie mit Kreis, Gemeinde, Länge, Fortbewegungsart oder Dateiname: Seite geöffnet
  (`"page MAP"`), `"recording started"`, `"recording block"`, `"recording finished"`, `"road data loading"`, `"road data loaded"`,
  `"import"`.
- `RoadFileException`, `StorageException` und `RoadLoadException` dürfen ihren Text behalten: Er bleibt auf dem Gerät.
- „App zurücksetzen“ löscht die Berichte mit (13 löscht alles).

## Texte

| Schlüssel | en | de |
|---|---|---|
| `crash_title` | Route Quest crashed last time | Der Streckensammler ist zuletzt abgestürzt |
| `crash_text` | You can report it, so it gets fixed. The app sends nothing by itself: you see the report first. It names your device, the Android version and what the app was doing, but no roads, tracks or places. An issue on GitHub is public. | Du kannst den Absturz melden, damit er behoben wird. Die App sendet selbst nichts: Du siehst den Bericht vorher. Er nennt dein Gerät, die Android-Version und was die App gerade getan hat, aber keine Wege, Strecken oder Orte. Ein Issue auf GitHub ist öffentlich. |
| `crash_continue` | Continue to the app | Weiter zur App |
| `crash_reports` | Crash reports | Absturzberichte |
| `crash_none` | No crash has been recorded. | Es wurde kein Absturz aufgezeichnet. |
| `crash_delete` | Delete all reports | Alle Berichte löschen |
| `crash_report_github` | Report on GitHub | Auf GitHub melden |
| `crash_share` | Share the report | Bericht teilen |
| `crash_copy` | Copy the report | Bericht kopieren |
| `crash_show` / `crash_hide` | Show details / Hide details | Details anzeigen / Details ausblenden |
| `crash_messages_stay` | The text after the name of an error stays on this device, and so does the time of day. Both are left out when you report, share or copy. | Der Text hinter dem Namen eines Fehlers bleibt auf diesem Gerät, ebenso die Uhrzeit. Beides fehlt beim Melden, Teilen und Kopieren. |
| `crash_kind_crash` | Crash | Absturz |
| `crash_kind_native` | Crash in native code | Absturz in nativem Code |
| `crash_kind_frozen` | Not responding | Keine Reaktion |

## Testfälle
Alle aus `CrashReportTest.kt`, dazu: `forSending()` eines Berichts von 14:37 Uhr hat Mitternacht UTC;
`StorageException("regions/09162.json", …)` als Ursache: die Kennung steht in `text()`, aber nicht in `forSending().text()` und
nicht in `issueUrl`.

## Im Emulator ansehen
Knopf „Crash“ in der Design-Galerie (nur Debug). Absturz, Neustart: Bericht, Details, kopieren, weiter; danach nicht noch einmal.
Absturz während einer Aufnahme: danach auch „unterbrochen“ (11). „Auf GitHub melden“ nur bis zum Browser, **nichts absenden**.

## Fertig wenn
`tools/build.sh test` und `lint` grün, Liste angesehen. `docs/api.md`, `docs/STATUS.md`, `CHANGELOG.md`, `CHANGELOG.de.md`, README
(Abschnitt „Data and privacy“: Berichte bleiben auf dem Gerät). Nicht committen.

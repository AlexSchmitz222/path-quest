<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 11a: Aus „Route Quest“ wird „Path Quest“

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** 11, **committet**, und keine andere Sitzung arbeitet im Projekt. **Lies nur** diese
Datei, `CLAUDE.md`, `settings.gradle.kts`, `app/build.gradle.kts`, das Manifest, `LauncherIcon.kt`, `UpdateCheck.kt` und `tools/emu.sh`.

## Ziel
Die App heißt auf Englisch überall **Path Quest**. Auf Deutsch bleibt sie der **Streckensammler** (seit 29.12.2026 „Wegeatlas“). Am Verhalten ändert sich nichts.
Der Zeitpunkt ist bewusst vor dem ersten Release: Danach wäre eine andere App-ID für Android eine andere App.

## Teil 1: Im Projekt
| Alt | Neu | Wo |
|---|---|---|
| `Route Quest` | `Path Quest` | Texte, README, CHANGELOG, GPX-`creator`, Anleitungen |
| `routequest` | `pathquest` | App-ID, `namespace`, Pakete, Ordner der Pakete in `app/` und `core/`, Aktionen, `LauncherIcon.kt`, `tools/emu.sh` |
| `RouteQuest` | `PathQuest` | `PathQuestApp` (auch der Dateiname), `PathQuestTheme`, `Theme.PathQuest`, Protokoll-Kennung, `User-Agent` |
| `route-quest` | `path-quest` | `rootProject.name`, GitHub-Adressen, Dateinamen beim Teilen, APK, `tools/map`, `~/.cache/path-quest` |
| `route-quest-data` | `path-quest-data` | Kennung des Exports |

- Erst die Ordner mit `git mv`, dann ersetzen, damit die Geschichte der Dateien erhalten bleibt. Verschieben und Ersetzen nur bei Dateien, die git
  kennt; `build/`, `.gradle/` und `.kotlin/` nicht anfassen. Danach einmal sauber bauen.
- **Nicht ersetzen:** diese Datei, `route-atlas` im Plan und den Eintrag „Name“ in den Entscheidungen (dort den alten Namen als früheren
  nennen).
- **Keine Umstellung alter Daten:** Es gibt keinen Release, und exportieren kann die App erst ab Paket 13. Die Schlüssel in `AppSettings` und
  die Dateien im Speicher enthalten den Namen nicht und bleiben, wie sie sind. `storage-v1` bleibt unverändert und grün.
- Das Wort „path“ als Wegart (Fuß-, Rad- und Wanderwege) und „route“ in anderer Bedeutung bleiben.
- Am Ende darf `git grep -iE 'route.?quest'` nur noch die Ausnahmen oben finden und die Adresse des Projektordners, bis Teil 2 erledigt ist.

## Teil 2: Außerhalb des Projekts, **nur nach ausdrücklicher Freigabe**
Vorher auflisten, was geschieht, und fragen. Reihenfolge:
1. `~/.cache/route-quest` in `path-quest` umbenennen (Python und Wegedaten; ohne das laufen die Python-Tests nicht). Prüfen, dass
   `venv/bin/python` noch startet, sonst die Umgebung neu anlegen.
2. GitHub-Repo `route-quest` in `path-quest` umbenennen (`gh repo rename`), danach `git remote set-url origin`. GitHub leitet die alte Adresse
   weiter, solange kein neues Repo so heißt.
3. **Projektordner:** macht der Inhaber selbst, wenn alle Sitzungen und VS Code geschlossen sind. Die Befehle dafür ausgeben:
   Ordner umbenennen, `*.code-workspace` umbenennen, Links `route-quest` und `route-atlas` auf den neuen Ordner setzen, den Ordner
   `memory` von Claude Code in den zum neuen Pfad gehörenden kopieren.

## Im Emulator ansehen
Alte Debug-App zuerst stehen lassen: Die neue erscheint daneben als eigene App. Dann die alte deinstallieren.
1. Frisch installiert: Name unter dem Symbol, englisch „Path Quest“, deutsch „Streckensammler“. 2. „Rang als App-Symbol“ ein und aus: genau ein
Symbol. 3. Verknüpfung am App-Symbol und Kachel starten eine Aufnahme. 4. Aufnahme mit `tools/emu.sh gps`, Benachrichtigung antippen.
5. GPX teilen: Dateiname und `creator`. 6. `tools/emu.sh roads` und `log` arbeiten mit der neuen App-ID.

## Fertig wenn
`tools/build.sh test`, `lint` und `debug` grün, gleich viele Tests wie vorher, Liste angesehen, Suche ohne Treffer. `docs/STATUS.md`,
`docs/plan.md` (Tabelle in Abschnitt 2, Abschnitt 11). Kein Eintrag im CHANGELOG: Den alten Namen kannte noch niemand. Nicht committen.

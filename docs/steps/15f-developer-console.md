<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Anmeldung bei Google (Android Developer Console)

Vorbereitet am 29.12.2026 für den Inhaber. Nichts davon ist schon eingetragen. Regeln vor dem Anmelden kurz gegenlesen, Google ändert sie noch
(Quellen unten). Name, Anschrift, Telefon und Passwörter gehören nicht in diese Datei: Das Repo wird öffentlich.

## Worum es geht

Android installiert bald nur noch Apps, deren Entwickler sich bei Google ausgewiesen und Paketname und Schlüssel eingetragen haben. Das gilt auch
für eine APK von GitHub, auf zertifizierten Geräten ab Android 8.

| Wann | Was |
|---|---|
| seit 30.9.2026 | Brasilien, Indonesien, Singapur, Thailand, nur sieben App-Stores |
| Januar 2027 | Beginn weltweit, wieder zuerst in diesen sieben Stores |
| bis März 2027 | andere App-Stores; Google nennt ihnen den 1.3.2027 als Ziel |
| „über mehrere Monate“ | alle Länder und alle Quellen. **Ein Datum für direkt installierte APKs in Deutschland nennt Google nicht** |

Ohne Anmeldung kann man die App weiter installieren, muss es aber einmal freischalten (Neustart, ein Tag Wartezeit). Solange das aus ist, scheitern
auch Updates. Mit Anmeldung ändert sich für die Nutzer nichts.

## Vorher

1. **Paketname endgültig?** Er ist es, auch wenn der angezeigte Name einmal wechselt (`docs/plan.md`, Abschnitt 11). Ein anderer
   Paketname wäre für Android eine andere App.
2. **Release-Schlüssel erstellen. Erledigt am 29.12.2026** (auf Wunsch des Inhabers von der Sitzung, Passwort zufällig), nicht noch einmal ausführen. Nicht den von
   Plate Quest nehmen. `keytool` fragt nach einem neuen Passwort. Im Zertifikat steht nur der Name der App, denn jeder kann es aus der APK lesen.

   ```
   cd ~/.android
   ~/.local/share/jdk/jdk-21*/bin/keytool -genkeypair -keystore pathquest-release.jks -alias pathquest \
       -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Path Quest"
   chmod 600 pathquest-release.jks
   ```
3. **`keystore.properties`, erledigt am 29.12.2026:** im Projektordner anlegen (steht in `.gitignore`), dann `chmod 600 keystore.properties`. Beide Passwörter sind dasselbe:

   ```
   storeFile=/home/NAME/.android/pathquest-release.jks
   storePassword=…
   keyAlias=pathquest
   keyPassword=…
   ```
4. **Schlüssel und Passwort sichern (offen, macht der Inhaber)**, an zwei Orten. Ohne sie gibt es weder Updates noch eine Anmeldung; Google kann einen verlorenen Schlüssel nicht
   ersetzen.

## Werte zum Eintragen

| Feld | Wert |
|---|---|
| Distribution | **Full distribution**, einmalig 25 $. „Limited“ ist kostenlos, reicht aber nur für 50 einzeln freigegebene Geräte |
| Account type | **Personal** |
| Developer name | frei wählbar, z. B. `Alex Schmitz` wie im README. Er dient laut Hilfe vor allem dazu, eigene Konten zu unterscheiden |
| Package name | `io.github.alexschmitz222.pathquest` |
| Friendly name | `Path Quest` |
| SHA-256 certificate fingerprint | `E0:00:86:6C:DC:98:F6:90:DC:BC:72:C9:12:7D:A1:66:03:E4:54:3B:DA:E3:64:8C:B3:54:C9:2F:D4:E5:FA:70` |

Den Fingerabdruck zeigt dieser Befehl in der Zeile `SHA256:`. Er ist nicht geheim.

```
~/.local/share/jdk/jdk-21*/bin/keytool -list -v -keystore ~/.android/pathquest-release.jks -alias pathquest
```

Dieselbe Zahl, ohne Doppelpunkte, muss in der fertigen APK stehen:

```
~/Android/Sdk/build-tools/36.0.0/apksigner verify --print-certs dist/path-quest-0.1.0.apk
```

## Konto anlegen

Google rechnet mit etwa 10 Minuten, wenn alles bereitliegt:

- Google-Konto, am besten mit Bestätigung in zwei Schritten (für das kleine Konto ist sie Pflicht, beim vollen nennt Google sie nicht).
- Kredit- oder Debitkarte, keine Prepaid-Karte. **Stimmen Ausweis oder Karte nicht, gibt es die 25 $ nicht zurück.**
- Ausweis: Personalausweis, Reisepass, Führerschein oder Aufenthaltstitel aus dem EWR oder der Schweiz.
- Nachweis der Anschrift: Ausweis mit Anschrift, Rechnung für Strom, Wasser oder Internet, Versicherungsschein oder Kontoauszug, höchstens
  90 Tage alt. Ob der Personalausweis für beides reicht, sagt die Hilfe nicht eindeutig; eine aktuelle Rechnung bereithalten.
- E-Mail und Telefon, beide werden mit einem Code geprüft.

1. <https://android.google.com/developerconsole> öffnen, „Full distribution“ und „Personal“ wählen. Gleich richtig wählen: Die Hilfe sagt, der Plan
   lasse sich später nicht ändern (die FAQ nennt einen Wechsel von „Limited“ zu „Full“).
2. Bedingungen annehmen, 25 $ zahlen, Zahlungsprofil verknüpfen. Name und Anschrift darin müssen **genau** wie im Ausweis stehen.
3. Ausweis hochladen und auf die Bestätigung warten. Vorher lässt sich kein Paketname eintragen.

Ein Konto reicht für beide Apps. Plate Quest wird darin genauso eingetragen, mit `io.github.alexschmitz222.platequest` und seinem eigenen Schlüssel.

## Paketnamen eintragen

„Package names“ → „Register package name“ → Paketname und Friendly name → „Next“. Was dann kommt, hängt davon ab, ob Android die App schon kennt:

- **Noch nie verteilt:** „Add key“, Fingerabdruck einfügen, „Add key“. Fertig, ein Nachweis ist nicht nötig. Das ist der kürzeste Weg, also am
  besten **vor** dem Release 0.1.0. Pflicht ist das nicht.
- **Schon verteilt:** den Fingerabdruck unter „Select key“ wählen, „Add key“, dann „Upload APK“ und den Nachweis unten.

Ist alles geprüft, kommt eine E-Mail, und der Status wird „Registered“. Jeder weitere Schlüssel müsste einzeln dazu.

### Nachweis, dass der Schlüssel dir gehört

Google zeigt einen kurzen Text („snippet“), der in einer mit dem Schlüssel signierten APK stehen muss. Diese APK geht nur an Google, nie ins Release.

```
nano app/src/main/assets/adi-registration.properties     # den Text einfügen, sonst nichts
export JAVA_HOME=$(ls -d ~/.local/share/jdk/jdk-21*) ANDROID_HOME=~/Android/Sdk
./gradlew :app:assembleRelease
unzip -p app/build/outputs/apk/release/app-release.apk assets/adi-registration.properties
rm app/src/main/assets/adi-registration.properties
```

Der vorletzte Befehl muss den Text wieder zeigen. Dann `app/build/outputs/apk/release/app-release.apk` hochladen. Am 29.12.2026 in einer Kopie mit einem
Wegwerf-Schlüssel und einem Beispieltext so gebaut; das Hochladen ist nicht ausprobiert.

## Bis dahin: Text für das README

Erst einfügen, wenn die Regel für APKs in Deutschland gilt **und** die App nicht angemeldet ist, unter „Needs Android 10 or later“:

> Android installs apps of unregistered developers, and their updates, only after you allowed it once: *Settings → System → Developer options → Allow apps
> from unverified developers*, which takes a restart and a day of waiting. Installing with `adb` works without it.

## Quellen, gelesen am 29.12.2026

- Zeitplan: [Ankündigung vom 19.11.2026](https://developer.android.com/blog/posts/android-developer-verification-2027),
  [Übersicht](https://developer.android.com/developer-verification/guides), [Hinweise für App-Stores](https://developer.android.com/developer-verification/guides/distributor-resources) (März 2027)
- Konto: [Anmelden](https://support.google.com/android-developer-console/answer/16604405), [Plan wählen](https://support.google.com/android-developer-console/answer/16640817),
  [Angaben](https://support.google.com/android-developer-console/answer/16640818), [Ausweise für Deutschland](https://support.google.com/android-developer-console/answer/16501669?co=GENIE.CountryCode%3DDE)
- Paketname: [Eintragen und Nachweis](https://support.google.com/android-developer-console/answer/16640821), [Fingerabdruck](https://support.google.com/android-developer-console/answer/16641489)
- Ohne Anmeldung: [FAQ](https://developer.android.com/developer-verification/guides/faq), [Freischalten](https://support.google.com/android/answer/17588095)

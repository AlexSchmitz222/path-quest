<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Datenschutzerklärung des Wegeatlas

Stand 31. Dezember 2026, für Version 0.1.7. [English version](PRIVACY.md)

**Kurz gesagt:** Was du sammelst, bleibt auf deinem Gerät. Es gibt kein Konto, keine Werbung und keine Auswertung, und die App schickt ihrem
Entwickler nichts. Ins Internet geht sie nur für drei Dinge: für Wegedaten und die Online-Karte, wenn du es willst, und für die Suche nach
Updates, solange du sie nicht ausschaltest.

Der Wegeatlas (englisch: Path Quest) ist ein Hobbyprojekt von Alex Schmitz. Fragen stellst du am besten als
[Issue auf GitHub](https://github.com/AlexSchmitz222/path-quest/issues). Issues sind öffentlich, schreib dort also nichts Persönliches hinein.

## Was die App auf deinem Gerät speichert

| Was | Was darin steht | Wie lange |
|---|---|---|
| Gesammelte Wege | Welche Wege, je Kreis. Keine Zeit, keine Reihenfolge, keine Fortbewegungsart | Bis du sie entfernst |
| Summen | Anzahl und Länge deiner Aufnahmen, die längste, Aktivtage und Serie mit dem letzten aktiven Tag, ob du nachts oder über die Grenze unterwegs warst, Plaketten | Bis du die App zurücksetzt |
| Laufende Aufnahme | Deine Positionen mit Uhrzeit | Bis sie endet und ihre Wege gesammelt sind. Eine durch einen Absturz unterbrochene kannst du fortsetzen; spätestens nach einem Tag beendet die App sie |
| Letzte Aufnahme | Ihre neuen Wege, Länge und Tag, wann sie endete, die Plaketten, die sie gebracht hat, und die Zahlen ihrer Kreise | Getrennt vom Rest, bis die nächste Aufnahme beginnt oder ein Tag vorbei ist, damit du sie verwerfen kannst. Dann kommen ihre Wege und Zahlen zu den ersten beiden Zeilen, und der Zeitpunkt ihres Endes wird gelöscht |
| Punkte, die auf Wegedaten warten | Positionen mit dem Tag und den Sekunden seit dem Start, aber ohne Uhrzeit | Bis die Wegedaten da sind, höchstens 30 Tage |
| Gespeicherte Strecken | Positionen mit Uhrzeit, Fortbewegungsart, ein Name, falls es einen gibt | Nur wenn du „Strecken speichern“ einschaltest oder beim Import zustimmst; bis du sie löschst |
| Wegedaten | Die Dateien der geladenen Kreise | Bis du sie löschst; von selbst geladene räumt die App zum Teil wieder weg |
| Suchen beim automatischen Aufnehmen | Wie viele es waren und wie lange sie zusammen dauerten, für den letzten Tag mit einer Suche und den Tag davor. Keine Uhrzeit, kein Ort | Bis spätere Tage sie ersetzen oder du die App zurücksetzt |
| Einstellungen | Deine Auswahl und was die App sich merken muss, etwa Kreise, deren Wegedaten du gelöscht hast | Bis du die App zurücksetzt |
| Absturzberichte | Siehe [unten](#absturzberichte) | Die letzten fünf |

Diese Fristen prüft die App, wenn du sie öffnest oder eine Aufnahme beginnt. Auch eine beschädigte laufende Aufnahme, die du beiseitelegst,
wird nach 30 Tagen gelöscht; andere beschädigte Dateien, die du beiseitelegst, bleiben, bis du die App zurücksetzt.
Was du in die Suche eintippst und welchen Teil der Karte du ansiehst, wird nicht gespeichert.

## Dein Standort

- Die App nutzt deinen Standort, solange eine Aufnahme läuft, solange die Karte offen ist und deinen Standort zeigt, und beim automatischen
  Aufnehmen, wenn etwas darauf hindeutet, dass du aufbrichst, jedes Mal höchstens drei Minuten lang. So findet sie heraus, ob du wirklich
  unterwegs bist. Diese Positionen, und wo das Handy zuletzt lag, stehen nur im Arbeitsspeicher. Gespeichert werden sie nur, wenn eine
  Aufnahme mit ihnen beginnt.
- Darauf deutet hin: Der Bewegungssensor hat Bewegung bemerkt, das WLAN ist weg, oder Bluetooth-Kopfhörer, ein Auto oder ein Ladekabel haben
  sich verbunden. Die App erfährt nur, dass es eine Verbindung gibt oder dass sie geendet hat, nie Namen oder Adresse, und speichert davon
  nichts. Etwa alle 30 Minuten prüft sie, ob das noch funktioniert, ohne deinen Standort zu nutzen.
- Im Hintergrund nutzt sie den Standort nur zum automatischen Aufnehmen. Das ist aus, bis du es einschaltest, und Android fragt dich vorher
  nach „Immer zulassen“.
- Was das automatische Aufnehmen heute getan hat, mit Uhrzeiten, aber ohne Orte, zeigt seine Seite. Das steht nur im Arbeitsspeicher und ist weg,
  wenn die App endet.
- Eine Benachrichtigung zeigt, dass eine Aufnahme läuft oder dass die App darauf wartet, dass du aufbrichst. Die zweite kannst du allein
  ausblenden, das automatische Aufnehmen läuft dann weiter. Sperrst du alle Benachrichtigungen, startet es gar nicht, und eine Aufnahme, die du selbst startest, läuft ohne sie.
- Die App schickt deine Position an niemanden. Siehst du dir auf der *Online*-Karte deine Umgebung an, erfährt deren Server aber, welche
  Gegend das ist.

## Wann die App ins Internet geht

Bevor du die Einführung beendet oder übersprungen hast, geht nichts ins Internet. Danach:

| Wofür | Wann | Wer was erfährt |
|---|---|---|
| Wegedaten | Wenn du sie lädst oder aktualisierst, oder von selbst, wenn „Wegedaten automatisch laden“ an ist. Die Einführung schlägt vor, das einzuschalten | GitHub: deine IP-Adresse und welche Kreise du lädst. Beim automatischen Laden sind das Kreise, durch die du gekommen bist |
| Online-Karte | Solange „Online-Karten“ an ist und du eine Karte offen hast | Der Kartenserver von VersaTiles: deine IP-Adresse und welche Gegend du ansiehst |
| Suche nach Updates | Solange sie an ist, beim Öffnen der App und beim Einschalten, aber nicht noch einmal innerhalb einer Stunde, nachdem GitHub geantwortet hat; außerdem, wenn du „Jetzt nach Updates suchen“ antippst. Sie ist standardmäßig an, aber erst, nachdem die Einführung den Schalter gezeigt hat; überspringst du die Einführung vorher, bleibt sie aus | GitHub: deine IP-Adresse |

- Die Verbindungen sind verschlüsselt. Die Anfragen nennen die App oder ihre Kartenbibliothek, enthalten aber nichts, woran man dich oder dein
  Gerät erkennt.
- Was die Betreiber damit tun, steht in der [Datenschutzerklärung von GitHub](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement)
  (GitHub, Inc., USA) und der [Datenschutzerklärung von VersaTiles](https://versatiles.org/privacy/) (Michael Kreil, Berlin), beide auf Englisch.
- Der Entwickler erfährt von GitHub nur, wie oft jede Datei geladen wurde, nicht von wem.
- Ziehen die Wegedaten auf einen anderen Server um, fragt die App dich, bevor sie dort etwas lädt.
- Links, etwa zum Quellcode, öffnen sich im Browser. Dort gelten die Regeln der jeweiligen Website.

## Was du selbst weitergibst

- **Eine Strecke als GPX** enthält Positionen, Uhrzeiten, die Fortbewegungsart und ihren Namen. Alles im Umkreis von 200 m um Anfang und Ende
  fehlt darin, außer du schaltest das aus.
- **Ein Backup** enthält deine gesammelten Wege, Summen und Plaketten, gespeicherte Strecken nur auf Wunsch. Wo es liegt, bestimmst du.
- **Dein Fortschritt als Bild** zeigt Kilometer, Zahl der Aufnahmen, Rang, Staaten und Plaketten, aber keine Karte und keine kleineren Orte.

Zum Teilen legt die App eine Kopie der Strecke oder des Bildes an. Sie löscht sie, wenn du das nächste Mal etwas teilst oder die App startet.

## Absturzberichte

Nach einem Absturz bewahrt die App einen Bericht auf deinem Gerät auf: Zeit, App-Version, Android-Version, Gerätemodell, die letzten Schritte in
der App und den technischen Fehlertext. Von selbst sendet sie nichts. Du kannst den Bericht lesen und dann entscheiden:

- **Auf GitHub melden** öffnet GitHub in deinem Browser und füllt den Bericht schon ein. GitHub bekommt ihn, sobald die Seite aufgeht;
  öffentlich wird er erst, wenn du ihn abschickst.
- **Teilen** oder **Kopieren** gibt ihn an eine App deiner Wahl.

In allen drei Fällen fehlen die Meldungen der Fehler, die gespeicherte Daten zitieren könnten, und die Uhrzeit. Auch „Problem melden oder etwas
vorschlagen“ in den Einstellungen öffnet GitHub, ausgefüllt mit App-Version, Android-Version und Gerätemodell.

## Cloud und neues Gerät

Aus dem Cloud-Backup von Android hält die App ihre Daten heraus. Richtest du ein neues Gerät ein und überträgst deine Daten direkt vom alten, nimmt
Android Sammlung, Aufnahmen, gespeicherte Strecken und Einstellungen mit, aber weder Wegedaten noch Absturzberichte.

## Was du in der Hand hast

- Entferne einzelne Wege auf der Karte, lösche einzelne Strecken oder alle, wenn du „Strecken speichern“ ausschaltest.
- „App zurücksetzen“ in den Einstellungen löscht alles, was die App auf diesem Gerät gespeichert hat, ebenso das Deinstallieren. Exportierte und
  geteilte Dateien bleiben, wo sie sind.
- Jede Berechtigung kannst du in den Einstellungen von Android zurücknehmen.
- Der Entwickler hat keine deiner Daten und kann sie deshalb weder nachsehen noch für dich ändern oder löschen.

## Berechtigungen

| Berechtigung | Wofür |
|---|---|
| Standort, genau und ungefähr | Zum Aufnehmen und um deinen Standort zu zeigen. Genutzt wird nur der genaue; Android fragt immer nach beiden zusammen |
| Standort immer | Nur zum automatischen Aufnehmen |
| Benachrichtigungen | Um zu zeigen, dass eine Aufnahme läuft oder von selbst begonnen hat |
| Dienst im Vordergrund, Start nach einem Neustart | Um bei ausgeschaltetem Bildschirm aufzunehmen und, wenn das automatische Aufnehmen an ist, nach einem Neustart wieder auf dich zu warten |
| Handy wach halten | Nur solange das automatische Aufnehmen deinen Standort sucht, jedes Mal höchstens drei Minuten, damit die Suche pünktlich endet, und zehn Sekunden lang, nachdem das WLAN weg ist, um zu sehen, ob es wiederkommt |
| Internet | Für die drei Dinge oben |
| Netzwerkstatus | Um zu sehen, ob es dafür eine Verbindung gibt, und beim automatischen Aufnehmen, ob das WLAN weg ist |

## Änderungen

Geht eine neue Version anders mit deinen Daten um, ändert sich diese Seite mit ihr. Alle früheren Fassungen stehen im
[Verlauf dieser Datei](https://github.com/AlexSchmitz222/path-quest/commits/main/PRIVACY.de.md).

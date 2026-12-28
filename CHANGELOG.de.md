<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Änderungen (Kurzfassung auf Deutsch)

Die vollständige, englische Liste steht in `CHANGELOG.md`. Hier steht pro Version nur, was man als Nutzer merkt.

## [Unreleased]

### Neu

- Einführung beim ersten Start: eine Entscheidung pro Seite, am Ende eine Zusammenfassung. Vor der Antwort geht nichts ins
  Internet, „Überspringen“ lässt alles aus. Nach einem Update zeigt sie nur, was neu ist; in den Einstellungen lässt sie
  sich erneut ansehen.
- Absturzberichte: Nach einem Absturz zeigt der nächste Start einen Bericht, den man auf GitHub melden, teilen oder kopieren
  kann; die Einstellungen heben die letzten fünf auf. Von selbst wird nichts gesendet, und kein Bericht nennt Wege oder Orte.
- Grundgerüst der App mit den Seiten Karte, Aufnehmen und Fortschritt, hell und dunkel, deutsch und englisch.
- Deutschlandkarte, die von weit weg nur die Kreise zeigt: leer, schraffiert oder farbig.
- Tippst du bei offener Karte auf „Karte“, zeigt sie wieder ganz Deutschland.
- Einstellungen in Gruppen, jede auf einer eigenen Seite: Design, dynamische Farben, Sprache, Gamification, Tagesserie, Konfetti,
  Töne und Vibration. Das App-Symbol kann den Rang zeigen.
- Eine erfundene Landkarte, die mit jedem Rang um ein Wahrzeichen mit eigener Stimme wächst.
- Eine versteckte Überraschung.
- Zeigt das App-Symbol den Rang, tragen die Punkte der Ränge die Farben des Symbols.
- Seite „Regionen“: Wegedaten je Kreis laden, behalten, aktualisieren und löschen, mit Suche, Fortschritt und Abbrechen. Auf
  Wunsch lädt die App selbst, was einer Fahrt noch fehlt. Die Suche nach neueren Wegedaten sagt, was sie gefunden hat.
- Karte aus der Nähe mit gesammelten und fehlenden Wegen. Kreise und Wege lassen sich antippen, falsch Gesammeltes lässt sich
  entfernen (mit „Rückgängig“). Dazu Lücken in fast fertigen Straßen, der eigene Standort und „Wege laden“ direkt auf der Karte.
- GPX-Dateien importieren: Ihre Wege werden gesammelt, ohne zu den Summen zu zählen.
- Seite „Strecken“: gespeicherte Strecken auf der Karte ansehen, umbenennen, löschen (mit „Rückgängig“) und als GPX teilen,
  auf Wunsch ohne die 200 m um Start und Ziel (vorausgewählt).
- Lässt sich etwas nicht speichern oder lesen, nennt die App den Grund (etwa voller Speicher oder verweigerter Zugriff) und was
  hilft, statt abzustürzen.
- Auch eine Einstellung, die sich nicht speichern lässt, meldet die App, und versucht es erneut, wenn du zurückkommst.
- Aufnahme: sammelt auch bei ausgeschaltetem Bildschirm, spart im Stillstand Akku, endet nach 2 Stunden ohne Bewegung von selbst
  und übersteht einen Absturz. Eine Benachrichtigung mit „Stopp“ zeigt, dass sie läuft.
- Seite „Aufnehmen“: Fortbewegungsart wählen, starten, Länge, Dauer und Tempo verfolgen, stoppen. Danach zeigt eine
  Zusammenfassung, was neu ist: behalten, auf der Karte ansehen oder verwerfen. Eine unterbrochene Aufnahme lässt sich
  fortsetzen oder beenden.
- Automatisch aufnehmen (aus, bis du es einschaltest): Die App merkt, dass du losfährst oder losgehst, und nimmt auf, auch
  bei geschlossener App und nach einem Neustart. Jeden Start meldet eine Benachrichtigung mit „Stopp“ und „Verwerfen“.
  Sie endet nach 20 Minuten ohne Bewegung und erkennt, ob du zu Fuß, mit dem Rad, im Auto oder mit der Bahn unterwegs warst.
  Dafür braucht es „Standort immer zulassen“ und Benachrichtigungen. Nach „Stopp“ startet die nächste erst, wenn du 20 Minuten
  still warst; die leise Benachrichtigung sagt es.
- Schnellstart: eine Kachel in den Schnelleinstellungen und eine Verknüpfung am App-Symbol. Andere Apps können keine Aufnahme
  starten.
- Schaltest du das Speichern von Strecken aus, gilt das sofort, auch für eine laufende Aufnahme.
- Seite „Fortschritt“: gesammelte Kilometer, Rang mit dem Weg zum nächsten, Aufnahmen, Strecke, Aktivtage, Serie und nächstes
  Ziel. Dazu Gebiete mit dem Anteil je Land, Kreis und Gemeinde, das Plakettenheft und der Rang mit seiner wachsenden Karte.
- Ein Dialog nennt neue Plaketten, einen neuen Rang und abgeschlossene Kreise; nach einer Aufnahme stehen die Plaketten mit
  Namen da.
- Deinen Fortschritt als Bild teilen: Kilometer, Rang, Länder und Plaketten, ohne Karte und ohne Orte.
- Ein Widget für den Startbildschirm mit Rang, gesammelten Kilometern und dem, was zum nächsten Rang fehlt; wo Platz ist, auch
  mit einem Balken dafür und dem nächsten Ziel.
- Das Widget wird dunkel, wenn das Gerät im Dunkelmodus ist.
- Einstellungen dafür, was du sammelst (vier Wegarten, Hardcore-Modus), wie aufgenommen wird (Fortbewegungsart,
  Genauigkeit, automatisch aufnehmen, Strecken speichern) und was ins Internet geht (Wegedaten, Online-Karte, Updates).
- Seite „Import & Export“: die Sammlung als Backup-Datei sichern und wieder einspielen, ohne dass etwas doppelt zählt, und
  GPX importieren.
- Breite Fenster (Handy quer, Tablet, geteilter Bildschirm): Die Leiste steht am Rand, Seiten bleiben schmal genug zum Lesen,
  und auf der Karte stehen die Hinweise neben den Knöpfen.
- Die Knöpfe für Standort und Lücken zeigen auch an ihrer Form, dass sie an sind, und sagen es TalkBack.
- TalkBack liest jede Zeile als ein Element mit Name und Zustand, nennt Prozente nur einmal und sagt die Karte unten auf der
  Landkarte an.
- Die Liste der Strecken öffnet sich auch mit Hunderten Strecken sofort, außer beim ersten Mal nach dem Start der App.
- Seiten „Lizenzen“ und „Neuigkeiten“, ein Link zum Melden von Problemen und Zurücksetzen der Einstellungen oder der App.
- Ein Hinweis auf der Karte, wenn es eine neuere Version gibt, nur mit eingeschalteter Update-Suche.
- Ist eine Datei der Sammlung beschädigt, lässt sie sich beiseitelegen, statt im Weg zu stehen.
- Scheitert ein Backup, etwa auf einer vollen Speicherkarte, sagt es die App, und ein älteres an derselben Stelle bleibt
  erhalten. Auch große Backups lassen sich einspielen; ist eines zu groß oder kaputt, sagt es die App. Warten Fahrten noch auf
  Wegedaten, steht dabei, dass sie im Backup fehlen.
- Zeigt das App-Symbol den Rang, wechselt es, sobald du die App verlässt.
- Löschst du das Gesammelte einer Wegart, gilt das auch für eine laufende oder unterbrochene Aufnahme.

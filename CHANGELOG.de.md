<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Änderungen (Kurzfassung auf Deutsch)

Die vollständige, englische Liste steht in `CHANGELOG.md`. Hier steht pro Version nur, was man als Nutzer merkt.

## [Unreleased]

## [0.1.11] - 2027-01-02

### Behoben

- Auf dem Weg zu einem Ort oder Kreis war die Karte ein bis zwei Sekunden lang leer. Jetzt sind die Wege schon da, bevor sie stillsteht.
- „Ansehen“ auf der Karte eines Kreises führte ins Leere, wenn du dort noch nichts oder kaum etwas gesammelt hast. Jetzt siehst du deine gesammelten Wege
  oder, wenn es noch keine gibt, die fehlenden.
- Auf Android 10 war der obere Rand der Kartenseite schwarz: Der Titel und die Knöpfe „Regionen“ und „Einstellungen“ fehlten.

## [0.1.10] - 2027-01-02

### Neu

- „So benutzt du die App“: eine kurze animierte Anleitung mit einem Handgriff pro Seite, vom Start einer Aufnahme bis zu deinem Fortschritt. Sie kommt bei
  einer neuen Installation einmal nach der Einführung, lässt sich jederzeit überspringen und steht immer in den Einstellungen unter „Hilfe“.

### Behoben

- Die Seiten nach einem Update verdeckten eine Aufnahme, die währenddessen von selbst begann, und auch über Kachel, Verknüpfung und Benachrichtigung kam
  man nur dorthin. Jetzt gehen die Aufnahme und das, wofür du die App öffnest, vor. Die Seiten kommen, wenn du die App neu öffnest.

## [0.1.9] - 2027-01-01

### Behoben

- Wer die App nach einem Update auf der Seite „Willkommen in Version …“ verließ, hatte ohne jeden Hinweis kein automatisches Aufnehmen mehr, bis er
  diese Seite geschlossen hat. Jetzt läuft es weiter.
- Eine Meldung, dass das automatische Aufnehmen nicht funktionieren kann, ging bei einem Update der App verloren. Jetzt kommt sie wieder, solange die Störung besteht.
- Standst du gerade still, als zu Fuß eine automatische Aufnahme begann, konnten Uhrzeit und Dauer völlig falsch sein.
- Ein Ladekabel mit Wackelkontakt konnte die Suche nach deinem Standort endlos verlängern. Jetzt endet sie wie zugesagt nach drei Minuten.
- Schaltet der Energiesparmodus den Standort mit dem Bildschirm aus, sucht das automatische Aufnehmen nicht mehr vergeblich danach.

## [0.1.8] - 2027-01-01

### Neu

- Seite „Automatik“, erreichbar über „Aufnehmen“ und die Einstellungen: ob das automatische Aufnehmen bereit ist und wann das geprüft wurde, was
  fehlt und wie du es behebst, was es heute getan hat und was es im Hintergrund kostet. Was heute war, steht nur im Arbeitsspeicher und nennt
  nie einen Ort.
- Eine Meldung, wenn das automatische Aufnehmen nicht funktionieren kann: Standort aus, Energiesparmodus, fehlende Berechtigung, Bewegungssensor,
  oder Android hat die App beendet. Sie kommt einmal je Störung, ohne Ton, führt zur passenden Einstellung und verschwindet, wenn es wieder geht.
  Wer den Standort nachts ausschaltet, hört davon nichts bis zur nächsten Bewegung.
- Tippst du auf der Karte deines Rangs auf ein früheres Wahrzeichen, etwa das Haus oder das Dorf, siehst und hörst du seine Szene noch einmal. Überall
  sonst spielt ein Tipp wie bisher die deines Rangs.

### Geändert

- Der Hinweis „Automatik an“ sagt nur noch, was geprüft ist, und wann zuletzt eine Aufnahme begann. Er steht nicht mehr auf dem Sperrbildschirm
  und bleibt weg, wenn du ihn wegwischst. „Ausblenden“ führt zur Android-Einstellung, die ihn ganz ausblendet; das automatische Aufnehmen läuft weiter.

## [0.1.7] - 2026-12-31

### Neu

- Automatische Aufnahmen beginnen früher: Die App sucht deinen Standort jetzt nicht nur, wenn der Bewegungssensor etwas merkt, sondern auch,
  wenn das WLAN weg ist oder sich Bluetooth-Kopfhörer, ein Auto oder ein Ladekabel verbinden. Sie erfährt nur, dass es eine Verbindung gibt,
  nie Namen oder Adresse.
- Beginnt eine automatische Aufnahme erst unterwegs, wird der fehlende Anfang entlang der Wege ergänzt: im Auto bis 500 m, mit dem Fahrrad bis
  250 m, zu Fuß bis 150 m.
- Etwa alle 30 Minuten prüft die App, ob das automatische Aufnehmen noch funktioniert, und startet es wieder, wo Android das erlaubt.

### Geändert

- Zu Hause im selben WLAN sucht die App immer seltener nach deinem Standort. Das spart Akku.
- Ist der Standort ausgeschaltet, löst Bewegung keine Suche mehr aus, die nichts finden kann.

### Behoben

- Das automatische Aufnehmen konnte ganz aufhören, während der Standort ausgeschaltet war, und kam erst beim Öffnen der App wieder. Jetzt
  wartet es weiter und funktioniert wieder, sobald der Standort an ist.

## [0.1.6] - 2026-12-31

### Geändert

- „Regionen“ ist jetzt ein Knopf oben auf der Karte, neben den Einstellungen, statt ein Eintrag in den Kartenoptionen.

### Behoben

- „Wegedaten automatisch laden“ gab nach einem einzigen Fehlversuch auf, etwa ohne Internet: Wartende Fahrten wurden dann nicht mehr
  zugeordnet, auch nicht nach Aus- und Einschalten. Jetzt versucht es die App bei jedem Öffnen und beim Einschalten noch einmal.
- Unter dem Schalter in den Einstellungen steht jetzt, von wie vielen Kreisen noch Wegedaten fehlen und ob das Laden gescheitert ist, dazu
  ein Knopf zum Laden.

## [0.1.5] - 2026-12-30

### Geändert

- Aufnahmen sind sofort gesammelt, ohne „Behalten“: Wege, Zahlen, Rang und Plaketten zählen, sobald die Aufnahme endet, auch bei
  automatischen und im Widget. Verwerfen geht weiter bis zur nächsten Aufnahme, höchstens 24 Stunden lang; ihre Plaketten gehen dann mit.
- Was eine Aufnahme gebracht hat, zeigt die Seite „Aufnehmen“ einmal ganz, danach als eine Zeile zum Aufklappen.
- Beim Rasenmäher auf der Rangkarte ist der gemähte Streifen jetzt hellgrün statt braun.

## [0.1.4] - 2026-12-30

### Geändert

- Automatisch aufnehmen startet viel früher. Nach einer vergeblichen Suche, etwa für den Weg in die Küche, macht die App nur noch 40
  Sekunden Pause statt 2 bis 5 Minuten, und bist du dann noch in Bewegung, sucht sie sofort weiter. Fahrten erkennt sie schon ab 11 km/h.
- Zu Hause ist der Standort meist kürzer an als bisher: Merkt die App, dass du noch am selben Ort bist, hört sie nach Sekunden auf zu
  suchen. Auf der Seite „Aufnehmen“ stehen deshalb mehr Suchen als früher, zusammen dauern sie aber weniger lang.
- Die „Genauigkeit“ ändert nichts mehr daran, wann eine automatische Aufnahme beginnt: Auf jeder Stufe geht es gleich früh los.

## [0.1.3] - 2026-12-29

### Neu

- Die Seite „Aufnehmen“ sagt, wie oft und wie lange das automatische Aufnehmen heute nach deinem Standort gesucht hat. In den Einstellungen
  unter „Aufnahme“ steht auch gestern, dazu ein Knopf zu den App-Einstellungen von Android mit dem Akkuverbrauch in Prozent.

### Geändert

- Automatisches Aufnehmen braucht zu Hause weniger Akku: Nach einer vergeblichen Suche löst ein kurzer Weg, etwa in die Küche, keine neue
  mehr aus, erst eine Bewegung, die anhält. Dafür beginnt eine Aufnahme danach etwas später. Wie lange, wählst du mit der „Genauigkeit“:
  „Sparsam“ (Standard) wartet etwa eine Minute, „Ausgewogen“ eine halbe, „Genau“ startet so früh wie bisher.

## [0.1.2] - 2026-12-29

### Geändert

- „Nach Updates suchen“ ist jetzt standardmäßig an. Die Einführung zeigt dir den Schalter, bevor GitHub zum ersten Mal gefragt wird, auch
  einmal nach diesem Update. Hast du schon selbst gewählt, bleibt es dabei.

### Behoben

- Der Hinweis auf eine neue Version kommt jetzt auch, wenn die App nie ganz beendet wurde, etwa beim automatischen Aufnehmen. „Nach Updates
  suchen“ fragt beim Öffnen der App, höchstens einmal in der Stunde, statt nur einmal am Tag.

## [0.1.1] - 2026-12-29

### Neu

- Die Seite „Aufnehmen“ sagt, was das automatische Aufnehmen gerade tut: warten, prüfen, ob du unterwegs bist, oder Pause machen und bis
  wann. Dazu, wann der Bewegungssensor zuletzt etwas bemerkt hat und wie die letzte Suche ausging.
- Mit Auto und Bahn fragt eine Aufnahme umso öfter nach der Position, je schneller du bist, und am Ladegerät noch öfter. Kurven werden nicht
  mehr abgeschnitten: Es fehlen weniger Wege, und die Kilometer stimmen besser.

### Geändert

- Nach „Stopp“ startet die nächste automatische Aufnahme frühestens 20 Minuten später, auch wenn du dich dazwischen bewegst. Bisher
  verlängerte jede Bewegung die Pause.

### Behoben

- Automatisch aufnehmen startet auch bei kurzen Wegen, etwa einmal um den Block. Die App sucht weiter, solange du dich bewegst, und nach einer
  vergeblichen Suche spätestens nach 5 statt 15 Minuten wieder.

## [0.1.0] - 2026-12-29

### Neu

- **Karte** von Deutschland, die sich füllt, während du unterwegs bist. Von weit weg zeigt sie die Kreise: leer (nichts gesammelt),
  schraffiert (angefangen) oder farbig (abgeschlossen). Aus der Nähe zeigt sie die Wege selbst, gesammelte und fehlende.
- Auf der Karte tippst du Kreise und Wege an, markierst Wege als gesammelt, die eine Aufnahme nicht erkannt hat, oder entfernst falsch
  Gesammeltes (beides mit „Rückgängig“), siehst Lücken in fast fertigen Straßen und
  deinen Standort und lädst fehlende Wege. Tippst du auf „Karte“, zeigt sie wieder ganz Deutschland.
- **Ort suchen:** Kreise und Gemeinden findest du mit ihrem Namen, auch ohne Netz. Was du eintippst, bleibt auf deinem Gerät.
- Wenige Knöpfe auf der Karte: Ort suchen, dein Standort und die Kartenoptionen mit den Lücken, den Regionen und einer Erklärung, was
  die Karte zeigt. Dort schaltest du auch Knöpfe zum Zoomen mit einer Hand ein; mit TalkBack sind sie immer da.
- **Vier Wegarten** zum Sammeln: Straßen, Feld- und Waldwege, Fuß-, Rad- und Wanderwege und Schienen. Jede lässt sich weglassen. Zu den
  Schienen gehören Züge, Straßenbahnen und Schmalspurbahnen, aber keine U-Bahnen.
- **Aufnahme** mit Auto, Fahrrad, Bahn oder zu Fuß, auch bei ausgeschaltetem Bildschirm. Im Stillstand spart sie Akku, nach 2 Stunden ohne
  Bewegung endet sie von selbst. Eine Benachrichtigung mit „Stopp“ zeigt, dass sie läuft.
- Zu Fuß bei schlechtem Empfang sammelt die App kaum Seitenwege, die du nicht gegangen bist. Dafür kann dann eine kurze Sackgasse
  fehlen, in der du warst.
- Nach einer Aufnahme zeigt eine Zusammenfassung, was neu ist: behalten, auf der Karte ansehen oder verwerfen. Eine unterbrochene
  Aufnahme lässt sich fortsetzen oder beenden.
- Schnellstart mit einer Kachel in den Schnelleinstellungen und einer Verknüpfung am App-Symbol. Andere Apps können keine Aufnahme starten.
- **Automatisch aufnehmen**, aus, bis du es einschaltest: Die App merkt, dass du losfährst oder losgehst, und nimmt auf, auch bei
  geschlossener App und nach einem Neustart. Sie erkennt, ob du zu Fuß, mit dem Rad, im Auto oder mit der Bahn unterwegs bist.
- Jeden automatischen Start meldet eine Benachrichtigung mit „Stopp“ und „Verwerfen“; am gesperrten Handy verlangt „Verwerfen“ ab
  Android 12 erst das Entsperren. Die Aufnahme endet nach 20 Minuten ohne Bewegung.
  Nach „Stopp“ startet die nächste erst, wenn du 20 Minuten still warst. Dafür braucht es „Immer zulassen“ und Benachrichtigungen.
- **Fortschritt:** gesammelte Kilometer, Aufnahmen, Strecke, Aktivtage, Serie und nächstes Ziel, dazu der Anteil je Land, Kreis und
  Gemeinde. Ein Gebiet ist ab 95 % abgeschlossen, im Hardcore-Modus erst bei 100 %.
- **Sieben Ränge** mit einer erfundenen Landkarte, die mit jedem Rang um ein Wahrzeichen mit eigener Stimme wächst, und ein Plakettenheft.
  Ein Dialog nennt neue Plaketten und abgeschlossene Kreise. Das App-Symbol kann den Rang zeigen.
- Eine versteckte Überraschung.
- **Wegedaten** aus OpenStreetMap, je Kreis etwa 1 MB. Die Seite „Regionen“ lädt, aktualisiert und löscht sie und zeigt, von wann sie sind; auf Wunsch lädt die App von
  selbst, was einer Fahrt noch fehlt. Fahrten ohne Wegedaten warten 30 Tage darauf.
- **GPX importieren:** Strecken aus anderen Apps und Geräten; ihre Wege werden gesammelt, ohne zu den Summen zu zählen. Ob auch
  die Strecken selbst gespeichert werden, entscheidest du. GPX-Dateien kannst du auch direkt aus einer anderen App öffnen oder an
  Wegeatlas teilen.
- **Gespeicherte Strecken**, aus, bis du es einschaltest: ansehen, umbenennen, löschen (mit „Rückgängig“) und als GPX teilen, auf Wunsch
  ohne die 200 m um Start und Ziel (vorausgewählt). Ausschalten gilt sofort.
- **Backup:** die Sammlung als Datei sichern und wieder einspielen, ohne dass etwas doppelt zählt. Sind Strecken darin, fragt die App,
  ob sie auch gespeichert werden sollen.
- Deinen Fortschritt als Bild teilen: Kilometer, Rang, Länder und Plaketten, ohne Karte und ohne Orte.
- Ein Widget für den Startbildschirm mit Rang, gesammelten Kilometern und dem, was zum nächsten Rang fehlt.
- **Einführung** beim ersten Start mit einer Entscheidung pro Seite. Vor der Antwort geht nichts ins Internet, „Überspringen“ lässt alles
  aus. Nach einem Update zeigt sie nur, was neu ist.
- Einstellungen, von jedem Reiter aus mit einem Tipp erreichbar: dafür, was du sammelst, wie genau aufgenommen wird, was ins Internet
  geht, für die Darstellung (hell, dunkel, Farben des Hintergrundbilds, Sprache) und das Spiel. Ränge und Plaketten, Serie, Konfetti, Töne und
  Vibration lassen sich einzeln ausschalten.
- Ins Internet geht die App nur, wenn du es willst: für Wegedaten, eine Online-Karte unter deinen Wegen und die Suche nach Updates. Es gibt
  kein Konto und keine Auswertung.
- Deine Sammlung bleibt bei dir: Nichts davon geht in eine Cloud. Richtest du ein neues Gerät ein, kann Android sie direkt vom alten
  übertragen; auch eine Backup-Datei nimmt sie mit. In beiden Fällen lädt die App danach mit einem Tipp alle Wegedaten, die für deine Sammlung
  fehlen. Kommen die Wegedaten einmal von einem anderen Server, fragt die App, bevor sie dort etwas lädt.
- Eine Datenschutzerklärung auf Deutsch und Englisch (`PRIVACY.de.md`): was die App wie lange speichert, wann sie ins Internet geht und wer
  dabei was erfährt.
- **Absturzberichte** bleiben auf dem Gerät. Du kannst sie auf GitHub melden, teilen oder kopieren; sie nennen keine Wege oder Orte.
- Lässt sich etwas nicht speichern oder lesen, etwa bei vollem Speicher, nennt die App den Grund und was hilft. Eine beschädigte Datei
  lässt sich beiseitelegen, und ein misslungenes Backup löscht nie ein älteres.
- Breite Fenster (Handy quer, Tablet, geteilter Bildschirm): Die Leiste steht am Rand, und Seiten bleiben schmal genug zum Lesen.
  Beim Drehen geht keine Erklärung und keine Frage zu. Bei der Zurück-Geste (ab Android 14) folgt die Seite deinem Finger.
- Alles hat Namen für TalkBack, Zustände stehen nie nur in der Farbe, und große Schrift bleibt lesbar.
- Deutsch und Englisch.

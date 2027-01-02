## 0.9.137 - 2027-01-02

> Nichts geht verloren, zweiter Teil: ungespeicherte Texte, Chats, Notizen und Updates

### Improved
- **Nach einem Absturz oder erzwungenem Beenden kommen die Tabs zurück**, auch die gespeicherter Dateien, mit demselben im Vordergrund.
- **Update:** Wird es unterbrochen, kehrt ScreepT zur alten Version zurück oder schließt die neue ab. Im letzten Augenblick kann es noch mit dem Link zum erneuten Herunterladen anhalten: Ihre Daten bleiben erhalten.
- Das Überschreiben einer Datei wird nun auch bei PDF, Logs, Notizen und Aufnahmen nachgefragt, und ScreepT meldet, wenn ein anderes Programm eine Datei geändert hat.
- Öffnen, Speichern, Formatieren und Ersetzen sind bei großen Dateien schneller; geschlossene Tabs, Logs und Fenster belegen weniger Speicher.

### Fixed
- **Nie gespeicherte Texte** in einem neuen Tab konnten beim nächsten Start ohne Rückfrage gelöscht werden, wenn dazwischen eine andere Kopie von ScreepT geöffnet wurde, eine andere Einstellungsdatei benutzt wurde oder die Einstellungen nicht geschrieben werden konnten.
- **Sicherer Chat:** Nachrichten, die beim Schließen ankamen, konnten verloren gehen, obwohl sie als zugestellt galten; von mehr als 200 wartenden Nachrichten wurden nicht alle behalten; die Reihenfolge konnte nach dem Öffnen falsch sein.
- **Sicherer Chat, Privatsphäre:** Das Profilbild konnte den Aufnahmeort enthalten. Auch das bereits gewählte wird bereinigt.
- **Shell-Bereich:** Erneutes Ausführen ohne Klick in den Text konnte den Befehl ohne den letzten Buchstaben starten. Antworten an ein fragendes Programm kommen nun genau einmal an.
- **Schlüsselbilder:** Beim Neuerzeugen mit „Überschreiben“ wurde das alte gelöscht, bevor das neue fertig war.
- **Sicherheit der Updates:** Eine nicht lesbare Datei bestand die Prüfung ihres Fingerabdrucks, und beim Start konnten andere Programmdateien im Ordner geladen werden. Jetzt werden nur die geprüften benutzt.
- **Einstellungen:** ScreepT startete nicht bei fehlender oder beschädigter Einstellungsdatei oder nach dem Import aus einer anderen Version. Zwei offene Kopien löschen sich nicht mehr gegenseitig Vault-Einträge und Notizen.
- **Formatieren** konnte in einigen Sprachen den Text ändern (mehrzeilige Zeichenketten, yml, SQL, JSP...). Im Zweifel bleibt er nun unverändert.
- **Base64** verlor Emojis und Akzente; beim Verschlüsseln oder Dekodieren gingen Leerzeichen am Anfang und Ende verloren.
- **LogSearch:** `"-Xmx"` in Anführungszeichen blendete die Zeilen aus, statt sie zu finden; einige Ausdrücke mit eckigen Klammern übersahen Zeilen.
- **Dateibaum:** Löschen im Kontextmenü konnte die zuvor gewählte Datei treffen.
- **Schnellnotizen, Markdown, Makros, Rechner:** mehrere Fälle mit verlorenem Text oder falschem Ergebnis.
- **Bilder:** Stapelkonvertierung und Metadaten-Bereinigung konnten andere Originale ersetzen; mehrseitige TIFF- und transparente PSD-Dateien.
- „Zufällig erzeugen“ aus einem Wort tat oft nichts. Auf fremden Tastaturen konnte AltGr mit einem Buchstaben beim Schreiben ein Werkzeug öffnen.
- Das Ende einer Datei mit einer einzigen sehr langen Zeile blockiert den Editor nicht mehr. Das Öffnen einer solchen Datei mit 1 MB ist noch langsam.

## 0.9.136 - 2027-01-01

> Sicherer Chat: Antworten, Reaktionen, vorbereitete Fotos, und niemand muss gleichzeitig online sein

### New
- **Sicherer Chat: auf eine Nachricht antworten und mit einem Emoji reagieren.** Rechtsklick auf eine Nachricht. Geht auch mit der Android-App; ältere Versionen sehen es als Text.
- **Sicherer Chat: Fotos und Videos werden vor dem Senden vorbereitet**: auf Wunsch kleiner, und ohne Ort, Datum und Kamera.
- **Sicherer Chat: Dateien und Einladungen warten auf den, der nicht online ist**, und gehen von selbst raus, auch nachdem ScreepT geschlossen war. Eine wartende Datei oder Nachricht lässt sich stoppen.
- **Als Administrator (Windows) lassen sich Dateien aus dem Explorer hineinziehen**, und die Suche nach Name und Inhalt sowie der Baumfilter sind auf großen NTFS-Laufwerken schneller.
- Der Titel und ein Schild oben rechts zeigen, mit welchen Rechten ScreepT läuft.

### Improved
- Code Comparator funktioniert mit Java 17 und neuer.
- Sicherer Chat: viele Nachrichten auf einmal blockieren das Fenster nicht mehr, und die Dateien eines gespeicherten Chats werden nur bei Bedarf gelesen: weniger Speicher.
- Sicherer Chat: alte Adressen eines Kontakts, der oft das Netz wechselt, sammeln sich nicht mehr an, die Verbindung klappt also schneller.

### Fixed
- **Sicherer Chat, Privatsphäre:** HEIC-, WebP-, AVIF-, TIFF- und RAW-Fotos konnten mit dem Aufnahmeort rausgehen. Jetzt werden sie bereinigt, oder ScreepT sagt, dass es nicht geht. Für die nächsten Dateien ist das Bereinigen immer wieder an.
- **Sicherer Chat:** eine Datei ging verloren, wenn der Chat beim Senden geschlossen wurde; Dateien kamen in anderer Reihenfolge an; ein langer Link machte die ganze Nachricht unlesbar; eine wartende Nachricht ging trotz Löschen raus.
- **Sicherer Chat:** "Für alle löschen" konnte eine andere Nachricht mit denselben Worten entfernen; eine Reaktion konnte zu einer anderen Nachricht springen; eine Antwort verlor ihr Zitat, wenn man einen anderen Chat ansah.
- **Sicherer Chat:** ein beschädigter gespeicherter Chat wird repariert, ohne das Folgende zu verlieren.
- **Neustart und dann Abbrechen** bei ungespeicherten Dateien startete trotzdem neu. Wer die Administratorrechte ablehnt, bekommt ScreepT zurück, wie es war.
- **Nach einem Absturz wiederhergestellte Texte** überdecken keine inzwischen geänderte Datei mehr: sie öffnen sich in einem eigenen Tab.
- Image Studio: ein beschädigtes JPEG konnte als sauber gelten, obwohl es noch Metadaten hatte.
- LogSearch: meldet, wenn ein UTF-16-Log wegen voller Festplatte nur zum Teil gezeigt wird, und löscht temporäre Kopien eines Absturzes.

## 0.9.135 - 2026-12-31

> Nichts geht mehr verloren: ungespeicherte Texte, Chats, Namen und Akzente

### New
- **Dateieditor: ungespeicherte Texte kommen nach einem Absturz zurück.** Alle 30 Sekunden werden sie im ScreepT-Datenordner Ihres Benutzers beiseitegelegt (als Klartext, nie die verschlüsselten Tabs); ein normales Beenden löscht die Kopien. Es folgt der Option zum automatischen Speichern temporärer Dateien.
- **LogSearch liest UTF-16-Logs** (PowerShell, SQL Server...), auch während sie wachsen. Auch die Suche in Dateien findet Texte in UTF-16-Dateien.
- Ein Doppelklick auf eine PDF-Datei öffnet sie im Betrachter, wenn der PDF-Betrachter und Tesseract installiert sind.
- CreepT: Wichtige Eigenschaften des Dateiformats haben jetzt einen maschinell geprüften Beweis in Lean 4 (der Entwurf, nicht der Code). Siehe das Paper in der Anleitung.

### Improved
- **Sicherer Chat: Neue Chats werden von Anfang an auf diesem PC gespeichert**, verschlüsselt, und Empfangenes wird sofort geschrieben. Würde ein nicht gespeicherter Chat Nachrichten verlieren, fragt ScreepT vor dem Schließen.
- Viel mehr Texte in allen Sprachen übersetzt und klarere Fehlermeldungen: Fehlt das Internet, sagen es der Chat und die Plugins.
- Texte, die im hellen Design schwer oder gar nicht lesbar waren, chinesische und japanische Zeichen als Kästchen, abgeschnittene Namen ab 125 % Zoom.
- Gefährliche Fragen (endgültig gelöschte Dateien, Schlüsselbilder) haben Nein als vorgewählte Antwort.

### Fixed
- **Speichern unter** änderte den eingegebenen Namen (aus `app.properties` wurde `app.txt`), und der Editor fügte ein nicht vorhandenes Zeilenende hinzu.
- **Dateieditor:** sehr langsames Tippen bei offener Übersichtskarte; ein Fenster, das nie erschien, wenn eine Datei der letzten Sitzung nicht lesbar war; Namen mit Komma fehlten bei den zuletzt geöffneten Dateien; dieselbe Datei in zwei Tabs.
- **CreepT:** Das Unterbrechen stoppte die modernen Modi nicht; unter Linux und Mac geschah ab dem zweiten Mal nichts; der Import eines verschlüsselten Arbeitsbereichs funktionierte nicht.
- **In anderen Sprachen als Englisch konnten Daten übersetzt erscheinen:** Zellen einer Tabelle, Dateinamen, Ergebnisse von Befehlen.
- **Rechner:** falsche Ergebnisse bei Ketten wie 8-3-2, bei Gleichungen und bei der Differenz zweier Daten.
- **Image Studio:** Speicherfehler bei Handyfotos, ein immer schwarzer Filter.
- **Konfiguration laden** nahm jede Datei an und setzte alle Optionen zurück.
- **Konsole:** beschädigte Akzente in Namen und Fehlern; Stopp ließ das Programm weiterlaufen.
- LogSearch: Beim Tippen sprang jeder Buchstabe zum nächsten Treffer.
- Sicherer Chat: Der Name des Windows-Kontos wurde als Ihr Name vorgeschlagen und an die Gruppen gesendet.
- Markdown Viewer und Code Comparator (Plugins aktualisieren): Das Speichern einer Datei in der alten Windows-Kodierung zerstörte ihre Akzente.

## 0.9.134 - 2026-12-30

> Ein neues Zuhause für den Chat, gemeinsame Notizen, Google Drive wiedergefunden

### New
- **Schnellnotizen, Workspaces in Workspaces.** Bis zu vier Ebenen, wie Ordner, in einem Baum wählbar, mit Favoriten und zuletzt verwendeten ganz oben.
- **Schnellnotizen, geteilte Workspaces.** Mehrere Personen schreiben in denselben Notizen über einen Ordner, den alle sehen (Google Drive, OneDrive, Dropbox, Netzlaufwerk), ohne ScreepT ein Konto zu geben. Es geht auch ohne Verbindung und wird später zusammengeführt; ändern zwei dieselbe Notiz, bleiben beide Texte. Die Notizen sind dort einfacher Text: Wer den Ordner sieht, kann sie lesen.
- Datei-Editor: Favoriten für Workspaces, oben im Workspace-Menü.
- Sicherer Chat: Sicherung und Wiederherstellung von Schlüsseln, Kontakten, Gruppen und gespeicherten Chats in einer verschlüsselten Datei, gleich auf PC und Android.
- Sicherer Chat: Lesebestätigungen, die man abschalten kann.
- Sicherer Chat: wie viel vom Tagesverkehr auf dem Server verbraucht ist, in den Einstellungen und vor dem Senden einer Datei. Datenschutzerklärung mit einem Klick.

### Improved
- **Sicherer Chat, neuer und viel schnellerer Server:** `https://chat.am-design-development.com/v1`, offen für alle, mit [Open-Source-Code](https://github.com/AlessioMoraschini/scpt-link-relay). Wer den Server von ScreepT hatte, wechselt von selbst, jede andere Adresse bleibt. **Du und deine Kontakte müsst denselben Server nutzen: Auch sie müssen aktualisieren** (0.6.7 oder neuer auf Android).
- Sicherer Chat: Für alle löschen geht auch mit Dateien und Gruppen. Ein neuer Schlüssel verlangt ein Passwort mit mindestens 16 Zeichen und zeigt, wie stark es ist.
- Die Danksagung nennt Agostino Buttarelli, Freund und erster echter Tester von ScreepT.

### Fixed
- **Google Drive und andere Laufwerke, die spät kommen.** Ist das Laufwerk beim Start von ScreepT nicht bereit, gehen Workspace, letzte Workspaces und offene Dateien nicht mehr verloren: Sie öffnen sich von selbst, sobald es da ist, auch wenn sich der Buchstabe oder der Pfad eines geteilten Ordners geändert hat.
- Sicherer Chat: Eine Datei, die genau in dem Moment gesendet wurde, in dem die andere Seite die Leitung zurückgab, konnte verloren gehen.
- Datei-Editor: Das Einfügen von Blöcken funktioniert wieder mit Java 9 und neuer.

## 0.9.133 - 2026-12-29

> Platz für viel mehr Menschen auf demselben Server

### Improved
- **Sicherer Chat, Leitungen nur bei Bedarf.** Ein Chat über den Server belegt eine Leitung nur, während du schreibst, eine Datei sendest oder eine Gruppe Neuigkeiten hat, und gibt sie nach etwa drei Minuten Stille zurück. Vorher hielt jedes Paar von Kontakten mit offenem ScreepT eine, auch ohne ein Wort zu wechseln. Du siehst weiterhin, wer da ist, die erste Nachricht nach einer Pause kann ein bis zwei Sekunden länger brauchen, und eine Datei wartet von selbst auf die Leitung.
- **Gruppen.** Neuigkeiten erreichen auch Mitglieder, die gerade keine Leitung haben, auch über einen gemeinsamen Freund.
- **Für alle löschen** funktioniert auch ohne Leitung.
- Funktioniert mit älteren Versionen: Die Leitung wird nur zwischen zwei Geräten frei, die beide diese Version haben (0.6.4 unter Android).

## 0.9.132 - 2026-12-28

> Immer in Verbindung

### New
- Sicherer Chat: Schreib auch, wenn der andere nicht da ist. Darf der Chat den Server benutzen, warten deine Nachrichten dort, versiegelt (er kann sie nicht lesen), und dein Kontakt findet sie gleich nach dem Öffnen von ScreepT, auch wenn dein PC dann aus ist. Sie werden vom Server gelöscht, sobald sie ankommen, spätestens nach 30 Tagen. Beide brauchen diese Version (0.6.2 unter Android), den für diesen Chat erlaubten Server und müssen seit dem Update einmal gleichzeitig online gewesen sein. Dateien und Gruppen brauchen weiterhin beide online oder das Relay der Gruppe.

### Improved
- Dateieditor: Die Standardschrift ist wieder Consolas. Wer mit 0.9.131 auf die neue umgestellt wurde, bekommt sie zurück; jede andere Schrift bleibt.
- Sicherer Chat: Jede Nachricht sagt, wo sie ist (noch nicht gesendet, auf dem Server, angekommen), und ein Chat mit wartenden Nachrichten erklärt, warum und was zu tun ist, mit einem Knopf.
- Das aus ScreepT gestartete Relay erklärt in seinem Fenster, was es ist, wie man es benutzt und wer es benutzen kann, und zeigt, wie viele Chats darüber laufen. Es hat auch Grenzen pro Adresse, damit niemand allein es füllt.
- Sicherer Chat: Von Hand neu verbinden ist nicht mehr nötig. Beim Öffnen des Chats, beim Wählen eines Kontakts oder wenn der PC aufwacht, werden Leitungen, die nur scheinbar bestehen, gefunden und in wenigen Sekunden erneuert, auch wenn der andere Netz oder Adresse gewechselt hat. Ohne dein Zutun merkt er es in etwa einer halben Minute (beide brauchen diese Version, dazu Server 0.1.4).
- Sicherer Chat: Lässt der Server nur Personen mit Zugangscode hinein (er ist noch in Entwicklung), sagt ScreepT das, wo der Code hingehört und was ohne ihn hilft. Ist der Server ausgelastet, wartet der Chat, statt abzubrechen.
- Sicherer Chat: Das auf diesem PC gestartete Relay zeigt die Adressen zum Verschicken, fürs gleiche Netz und von außen, jede mit Kopieren-Knopf. Mit UPnP bittet es auch den Router, den Port zu öffnen.
- Auf der Startseite gibt es auch einen Knopf für den sicheren Chat.

### Fixed
- Sicherer Chat: Zwei Kontakte, deren Leitung im falschen Moment abbrach, konnten sich am Server suchen, ohne sich je zu treffen.

## 0.9.131 - 2026-12-28

> Alles auf einen Blick

### New
- Sicherer Chat: Neue Chats und Einladungen funktionieren auch unterwegs, selbst mit mobilen Daten. Zuerst verbindet ihr euch direkt; klappt das nicht, läuft der Chat von selbst über den SCPT Link Server, der nie sieht, was ihr schreibt. Um ihn nie zu benutzen, genügt ein Häkchen unter Einstellungen > Server. Bestehende Chats bleiben, wie du sie eingestellt hast. Wer auf demselben Server einen Benutzernamen hat, lässt sich per Name einladen, ohne etwas zu kopieren. Benutzernamen behalten ihre Großbuchstaben.
- Sicherer Chat, Einstellungen > Verbindung: Ein Knopf startet ein Relay auf diesem PC, in einem eigenen Fenster. Es läuft, bis du das Fenster schließt, auch ohne ScreepT, und nie mehr als eines.
- Sicherer Chat: Scheitert eine Verbindung, sagt er warum (Chat geschlossen, anderes Netzwerk, niemand antwortet, Einladung ungültig, nicht erkannt) und was zu tun ist. Er meldet auch, wenn ein Gerät deines Netzwerks immer wieder anruft, ohne in den Kontakten zu sein.
- Sicherer Chat: Einstellungen > Verbindung zeigt, ob die Firewall dieses PCs den Chat hereinlässt, und öffnet sie (oder entfernt die Regeln) mit einem Knopf, unter Windows und Linux (ufw, firewalld). Ohne deinen Wunsch ändert sich nichts.
- Dateieditor, Strukturbereich (Alt+O): Klassen, Funktionen und Überschriften der Datei immer neben dem Text, mit Filter; er folgt dem Cursor. Auch für JSON, XML und HTML.
- JSON und XML: Der erste Fehler wird beim Schreiben unterstrichen, mit Zeile, Spalte und Grund. Im Textmenü: prüfen, formatieren und auf eine Zeile kürzen.
- ScreepT begleitet dich ab der ersten Minute: eine Begrüßung mit den besten Funktionen, dann eine kleine Karte beim ersten Öffnen jedes Bereichs oder Werkzeugs. Mit den Pfeilen blätterst du durch alle, die nützlichste zuerst. Abschaltbar auf der Karte oder in den allgemeinen Optionen.
- Hilfe, Zeig mir etwas Neues über ScreepT: alle wichtigen Funktionen nach Bedeutung geordnet, mit Zurück und Weiter, gleich zum Ausprobieren.
- Neues Design ScreepT Neon, Cyberpunk und doch angenehm: in den Oberflächeneinstellungen, mit eigenem Editor-Design (screept-neon).

### Improved
- Weniger Speicher während der Arbeit: Nach einer großen Datei oder langen Suche gibt ScreepT den Speicher bei einer Pause oder beim Minimieren an das System zurück.
- Hilfemenü aufgeräumt: Handbuch, Lizenz und Neuigkeiten zusammen, dann Updates, die Protokolle in einem eigenen Menü. Startseite, Neustart und Beenden stehen jetzt unter Datei.
- Gehe zu Symbol: TypeScript wird besser erkannt, und ein "if" gilt nicht mehr als Funktion.
- Das Öffnen einer Datei über das Kontextmenü von Windows ist schneller, und bei verstecktem Launcher erscheint nur noch ein Ladefenster statt zwei.
- Dateieditor: neue Standardschrift, etwas kräftiger und weicher (Source Code Pro, falls vorhanden), so groß wie der Text im Windows-Terminal. Wer die alte Standardschrift nutzte, wechselt einmalig; jede andere Schrift bleibt.
- Dateieditor: Der Zoom hält den Text unter der Maus fest; ist die Maus woanders, die Zeile des Cursors.
- Kleinere Symbole rechts in der Menüleiste.
- Mehrere Dateien, die bei geschlossenem ScreepT zusammen aus Windows geöffnet werden, landen in einem Fenster.

### Fixed
- Windows: Auch Dateien mit einem % im Namen öffnen sich über das Kontextmenü.
- Gehe zu Symbol: Namen aus der Datei werden nicht mehr übersetzt.
- Dateieditor: Ein geschlossener Tab gibt seinen Speicher frei; vorher blieb der Text bis zum Beenden im Speicher.
- Dateieditor: Die Zeilennummern ändern nach dem Zoomen nicht mehr ihre Größe.
- Anzeige für Word, Excel und OpenDocument: auch mit dunklen Designs lesbar, und die Farben folgen dem Design beim Wechsel.
- Erster Start: Die Begrüßung konnte ausbleiben.
- ScreepT Light: Die Hauptschaltfläche der Dialoge hatte weißen Text auf Weiß.
- Updates: Lizenzen nicht mehr verwendeter Bibliotheken werden entfernt, die Liste entspricht der installierten Version.

## 0.9.130 - 2026-12-28

> Lesezeichen und Änderungen immer zur Hand

### New
- Dateieditor, Lesezeichen: Strg+Umschalt+F2 entfernt alle, der Rechtsklick am Rand öffnet die Liste mit einer Vorschau jeder Zeile, und wer mit der Maus auf einem Fähnchen verweilt, sieht Position und Tasten.
- Dateieditor: F7 und Umschalt+F7 springen zur nächsten und vorherigen Änderung seit dem letzten Speichern. Alle diese Tasten lassen sich unter Text, Tastenkürzel ändern.
- Dokumentkarte: Sie zeigt die geänderten Zeilen in den Farben des Editors, aktualisiert beim Schreiben, und die Lesezeichen. Der Streifen daneben fasst die ganze Datei zusammen: Ein Klick springt zur Stelle.

### Fixed
- Lesezeichen bleiben auf ihren Zeilen, wenn eine Datei neu von der Festplatte gelesen wird; vorher landeten alle auf der ersten Zeile.
- Linux: Ordner, Dateien und Webseiten öffnen sich auch auf Desktops ohne Java-Integration, das Netzwerkfenster findet das Gateway ohne netstat, die Schaltfläche für den Autostart-Ordner öffnet den richtigen, und der Neustart als Administrator, nur für Windows, kann ScreepT nicht mehr halb geschlossen zurücklassen.

## 0.9.129 - 2026-12-28

> Stimme und Diktat, alles auf deinem PC, und klarere Worte zu dem, was noch Beta ist

### New
- Diktat: Du sprichst und ScreepT schreibt, mit Satzzeichen, im Dateieditor, in den Schnellnotizen und im sicheren Chat (Strg+Alt+Umschalt+Leertaste).
- Vorlesen mit natürlichen Stimmen in sieben Sprachen, 17 zur Auswahl: Der Satz wird hervorgehoben, mit Pause, Sprung, Tempo und Lautstärke in einer Leiste unter dem Text.
- Stimmen und Modelle werden nur auf Wunsch geladen und laufen dann ohne Internet: Kein Text und keine Aufnahme verlässt den PC. Nötig ist Version 2 des Plugins TextToSpeech.
- Oberfläche und Werkzeuge anpassen, Stimme und Diktat: Stimme, Lautsprecher, Mikrofon, Lautstärken, Tests und erweiterte Optionen.
- Sprachstudio (Plugins, Speech Plugin): wandelt einen Text in eine Audiodatei um, mit Stimme, Geschwindigkeit und Format nach Wahl, oder Aufnahmen und Videos in Text oder Untertitel (.srt), auch viele Dateien nacheinander. Es zeigt immer, wie weit es ist und wie lange es noch dauert; bereits Geschriebenes geht nicht verloren.

### Improved
- Menü Einstellungen: Die Launcher-Einstellungen haben ein eigenes Symbol.
- Leiste des Datei-Editors: Die Base64-Schaltfläche ist so groß wie die anderen und öffnet ein Menü zum Kodieren oder Dekodieren.
- Zwischenablage-Panel: Der Text verwendet Schriftart und Größe der Oberfläche statt einer eigenen, größeren.
- Weniger Speicher: rund 80 MB weniger im Ruhezustand und deutlich weniger, nachdem viele Dateien geöffnet und geschlossen wurden. Geschlossene Tabs, die Übersichtskarte des Editors und die Dateisuche nach Namen geben jetzt alles frei, was sie belegt haben.
- Schnellerer Start, vor allem wenn sich ScreepT im Datei-Editor öffnet.
- Neuer Standard für den Anfangsspeicher, 48 MB statt 128: Er wächst nur bei Bedarf. Ein selbst gewählter Wert bleibt unverändert.
- Crypter und sicherer Chat sagen vor der Nutzung und in der Lizenz deutlicher, dass sie Beta, nicht von unabhängigen Experten geprüft und ohne Gewähr sind; der Code ist offen auf GitHub.
- Das Creepter-Symbol im Menü ist auch in den dunklen Designs gut zu sehen.
- Launcher: Die Schaltflächen stehen jetzt in gleichmäßigen, symmetrischen Reihen, und die Netzwerk- und Proxy-Einstellungen haben eine beschriftete Schaltfläche.
- Launcher: Die Schaltflächen für Desktop-Symbol und Startmenü sagen, was sie tun. Sie erstellen oder entfernen die Verknüpfung; gehört sie zu einer anderen Kopie von ScreepT, übernimmt sie diese, sodass es nie mehr als eine gibt (Windows).
- Allgemeine Optionen und Oberfläche und Werkzeuge anpassen haben links einen Baum der Bereiche; die Suche filtert Baum und Seite während der Eingabe.
- „Darstellung anpassen“ heißt jetzt im Menü und im Fenster „Oberfläche und Werkzeuge anpassen“: Dort stehen auch die Optionen von Editor und Stimme. Deine Einstellungen bleiben gleich.
- Diktat: Geräusche wie (keyboard clicking) werden nicht mehr geschrieben, außer auf Wunsch in den Optionen. Die Lesegeschwindigkeit der Optionen gilt am Anfang jedes Vorlesens.
- Diktat: „neue Zeile“ oder „newline“ beginnt eine neue Zeile; die Wörter lassen sich in den Optionen je Sprache ändern. Lautsprecher- und Mikrofonsymbol sind rot, solange sie arbeiten.

### Fixed
- Ein bei ausgeblendetem Launcher installiertes oder aktualisiertes Plugin verschwand nach dem Neustart: Die Anwendung startet jetzt immer mit den wirklich installierten Plugins.
- Im Editor geöffnete und geschlossene Dateien blieben bis zum Beenden von ScreepT im Speicher, und jede hielt einen System-Thread und ihren Ordner in Benutzung.
- Dateien nach Namen suchen: Das Schließen des Fensters beendet jetzt das Einlesen des Ordners.

## 0.9.128 - 2026-12-27

> Neue Symbole, neue Klänge und eine bessere italienische Rechtschreibprüfung, sicherere Links und Namen, und kein ungespeicherter Tab geht mehr stillschweigend verloren

### New
- Symbole in der ganzen App neu, aus der freien Sammlung Tabler.
- Puppynoid hat neue Grafik, Musik und Klänge; Snake und der Rechner haben neue Bilder, die App neue Klänge.

### Improved
- Startseite: Die Schaltflächen sind oben und immer sichtbar. Der Assistent öffnet sich unten, wächst bis zu den Schaltflächen und lässt sich dann scrollen (Mausrad, Bild auf, Bild ab).
- Italienische Rechtschreibprüfung: ein viel reicheres Wörterbuch, und Wörter mit Apostroph (l'amico, dell'acqua) werden erkannt.
- Links in Dokumenten öffnen nur Seiten, E-Mails und Dokumente, nie Programme oder Netzwerkordner.
- Namen aus dem sicheren Chat werden vor der Anzeige bereinigt; das Relay hat Speichergrenzen und ordnet Wiederverbindungen richtig zu.
- Updates und Neustart verwenden das Java, mit dem ScreepT läuft: Auf dem PC muss keines installiert sein.
- Vollständige Anleitung auf Italienisch; vollständige Liste der Bibliotheken und ihrer Lizenzen.

### Fixed
- Beim Schließen konnte ein neuer, nie gespeicherter Tab ohne Nachfrage verloren gehen.
- Rechner: Im dunklen Design waren die Fehlermeldungen nicht lesbar; auch ihre Texte sind klarer.
- Puppynoid: Das Fenster war abgeschnitten, und der Ton konnte eingeschaltet wirken, obwohl er aus war.
- Das Proxy-Passwort wird nur dem Proxy übergeben.
- XML: Die Formatierung behält gemischten Text und Leerzeichen, und eine Datei kann keine anderen mehr lesen.
- Pfade mit doppelten Leerzeichen sowie Skripte, Links und Terminal unter Linux und macOS.
- Eigene Sprachen: C++ und C# teilen sich nicht mehr dieselbe Datei.

## 0.9.127 - 2026-12-26

> Fenster öffnen sich viel schneller, ein helles Design ergänzt das dunkle, und mehrere Wege, eine Notiz zu verlieren oder die falschen Dateien zu treffen, sind beseitigt

### New
- **ScreepT Light**: der helle Zwilling von ScreepT Dark, unter Einstellungen > Darstellung anpassen > Oberflächenstil. Der Standard bleibt gleich.
- Sicherer Chat: Wer einlädt, wählt die Gültigkeit der Einladung, von 10 Minuten bis 24 Stunden.

### Improved
- Fenster öffnen sich beim ersten Mal viel schneller: Editor, Creept, Einstellungen, Image Studio, Speicherplatz. Minimiert braucht ScreepT fast keine Prozessorleistung.
- In Dateien suchen: ein klareres Fenster (was, wo, Optionen). Die Suche nach Namen antwortet schon, während der Ordner gelesen wird, und sagt, wenn nichts gefunden wurde.
- „Speichern unter“ arbeitet mit der neuen Datei weiter: Spätere Speicherungen gehen dorthin, die erste Datei bleibt unverändert. Eine in einem anderen Tab geöffnete Datei wird nicht überschrieben.
- Löschen nach Endung ignoriert Groß- und Kleinschreibung: jpg gilt auch für JPG.
- Medienkonverter und untere Leiste des Editors sind besser lesbar; Fenstertitel und viele noch englische Texte sind übersetzt.

### Fixed
- Schnellnotizen: Eine Notiz mit bestimmten aus dem Web eingefügten Zeichen verschwand beim nächsten Start; eine unlesbare Notizdatei wird beiseitegelegt statt überschrieben.
- Zwischenablage: Ein Text, der nicht gespeichert werden konnte, ging beim Wechsel der Datei verloren.
- In Dateien suchen: Die Filter konnten falsche Dateien einschließen oder überspringen.
- Export eines Arbeitsbereichs: Gab es ihn nicht mehr, wurde der zuvor gewählte exportiert.
- Zip-Dateien: Eine unlesbare Datei wurde stillschweigend übersprungen.
- Sicherer Chat: Auch wer über ein Relay einlädt, merkt es sich, sodass sich beide nach einem Abbruch wiederfinden.

## 0.9.126 - 2026-12-26

> Schneller gestartet und von der ersten Minute an einfacher: Die Startseite öffnet, was Sie brauchen, Menüs und Optionen sind klar formuliert, und falsche Passwörter werden erklärt

### New
- Startseite: sechs Schaltflächen zum Schreiben, Datei öffnen, Suchen in Dateien, Verschlüsseln, Öffnen der Passwörter und Lesen der Anleitung.
- Menü Datei: neue Datei, öffnen, speichern und speichern unter (Strg+O funktioniert auf jeder Seite). Die Konfigurationseinträge sind jetzt in den Einstellungen unter Konfiguration (erweitert).
- Passwort-Tresor: Gibt es noch keinen Tresor, erklärt das Fenster, was er ist und wie man den ersten anlegt.

### Improved
- ScreepT und sein Launcher starten viel schneller: Auf unserem Test-PC ist das Fenster in etwa der Hälfte der Zeit bereit.
- Launcher: Die Startoptionen zeigen nur das Wichtige, der Rest steht unter den erweiterten Optionen; das Fenster der Voraussetzungen sagt klar, ob etwas fehlt.
- Creept: Vor dem Entschlüsseln wählen Sie zwischen einem Ordner und "nur bis ScreepT geschlossen wird"; schlägt es fehl, nennt die Meldung den Grund (zum Beispiel falsches Passwort), und es bleibt kein leerer Ordner zurück.
- Creept: Lange Sätze gelten als gute Passwörter; "Password1234" wirkt nicht mehr stark.
- Optionen: klarere Namen.
- Texteditor: Neue Dateien beginnen als reiner Text; das leere Passwortfeld ist nicht mehr rot.

### Fixed
- Änderungen an Dateien, die nur bis zum Schließen von ScreepT entschlüsselt waren, gingen beim Beenden ohne Warnung verloren.
- Texteditor: Das Passwort war lesbar, wenn das Feld mit der Tastatur erreicht wurde.
- Das Öffnen einer Datei konnte in der Konfigurationsdatei die Optionen vom Start von ScreepT wiederherstellen.
- Texteditor: Eine nicht lesbare Datei (zum Beispiel von einem anderen Programm gesperrt) wird gemeldet, statt als leerer Tab zu öffnen.
- Einfügen von Dateien im Baum fragt vor dem Ersetzen vorhandener Dateien; eine unvollständige Kopie wird gemeldet.
- Image Studio: Beim Speichern eines kleineren Bildes über ein größeres blieben Reste des alten; beim Beenden wird nach nicht gespeicherten Bildern gefragt.
- Das Öffnen einer Datei bei laufendem ScreepT bringt das Fenster nach vorn, und nach einem Absturz öffnet sich ScreepT wieder normal.
- Launcher: Dateien mit Akzenten oder % im Namen werden geöffnet; das von Hand gewählte Java und der Proxy werden gemerkt.
- Launcher: Eine Rückfrage konnte hinter dem Fenster erscheinen; "Zurücksetzen" stellte den Garbage Collector nicht wieder her.
- Aktualisierungen: Ist eine Datei in Benutzung, können Sie es erneut versuchen, statt eine unvollständige Aktualisierung zu erhalten.
- Plugins: Ein Download konnte auf einem ausgelasteten PC fehlschlagen.
- Mehrzeilige Meldungen verloren ihre Zeilenumbrüche.
- Die Geschwindigkeit der Vorlesefunktion ging bei jedem Start auf 100 zurück.

## 0.9.125 - 2026-12-26

> Dateien sind sicherer: Speichern, Umbenennen und Löschen können keine Daten mehr verlieren, und OneDrive löst keine falschen Fragen "Datei geändert" mehr aus

### Improved
- Passwort-Tresor: Das Fenster der gelben Tresor-Schaltflächen ist neu: klare Felder, Fortschritt beim Entsperren, Titel und Benutzer jedes Eintrags, Suche mit Pfeiltasten und Enter.
- Texteditor: Beim Speichern von Zeichen, die die Kodierung der Datei nicht enthält, wird nun nach UTF-8 gefragt, statt "?" zu schreiben.
- Nebentexte sind in allen Fenstern besser lesbar, im dunklen und hellen Design; abgeschnittene Texte in einigen Fenstern (Metadaten-Bereinigung, Dateieigenschaften, Farbschemata) sind nun vollständig sichtbar.
- Beim Löschen von Dateien im Baum wird angezeigt, welche nicht gelöscht werden konnten.

### Fixed
- Texteditor: Mit OneDrive und ähnlichen Programmen kam die Frage "Datei geändert, neu laden?" auch bei unverändertem Inhalt immer wieder.
- Texteditor: Ein fehlgeschlagenes Speichern (etwa bei voller Festplatte) konnte die Datei verlieren und als erfolgreich gelten. Der alte Inhalt bleibt nun, bis der neue vollständig geschrieben ist.
- Das Umbenennen einer Datei nur in Groß- und Kleinschreibung konnte sie unter Windows löschen.
- Nach Erweiterung löschen: Ein leerer Eintrag in der Liste löschte alle Dateien; Abbrechen ergab einen Fehler.
- Das Löschen eines Ordners folgt keinen Verknüpfungen und Junctions in andere Ordner mehr.
- Texteditor: Das Anwenden der Optionen schaltete die Rechtschreibprüfung aus, und hinzugefügte Wörter gingen bei jedem Beenden verloren.
- Das Schließen nach einem fehlgeschlagenen "Alles speichern" verliert ungespeicherten Text nicht mehr stillschweigend.
- Nach einigen Fehlern zeigte die Anwendung die folgenden nicht mehr an.

## 0.9.124 - 2026-12-24

> Sicherer Chat neu gemacht: ein einfaches Fenster für Personen und Gruppen, Chats löschen, Ungelesenes bleibt erhalten, und Chats überstehen einen Adresswechsel

### New
- Sicherer Chat: Rechtsklick auf einen Chat löscht ihn mit allem, was er auf diesem PC hat; bei einer Gruppe verlässt du sie damit. Eine Rückfrage sagt, was verloren geht.
- Sicherer Chat: Ungelesene Nachrichten stehen fett mit einer Zahl in der Liste, auch nach dem Schließen und erneuten Öffnen; das Fenster zeigt, wann eine Person zuletzt da war.
- Sicherer Chat: Bei jedem Zugang sagt ein Hinweis, wo die Daten auf diesem PC liegen, und warnt, dass derselbe Ordner auch deinen privaten Schlüssel enthält. „Was ist darin?“ erklärt Datei für Datei, was nie gelöscht werden darf.
- Sicherer Chat: In den Einstellungen kannst du eine Kopie deines privaten Schlüssels exportieren, nach einem Hinweis, wie du ihn sicher aufbewahrst. Die Kopie bleibt durch ihr Passwort geschützt.
- Sicherer Chat: Bis zu 6 Personen oder Gruppen können mit einem Stern oben in der Liste bleiben. Rechtsklick auf einen Chat > Zu Favoriten hinzufügen.
- Sicherer Chat: Die Hinweise zu nicht erreichbaren Personen sagen, wann nichts zu tun ist und wann eine neue Einladung nötig ist, mit Namen und auch für Gruppen. Mit einem Server oder Relay verlangen sie nie eine Einladung.
- Sicherer Chat: Die Anleitung gibt es auch auf Italienisch, und Meldungen, die auf Englisch erschienen, folgen jetzt der Sprache der Anwendung, auch wenn sie bei geöffnetem Chat geändert wird.
- Sicherer Chat: Ändert sich die Adresse dieses PCs, wirst du informiert und deine Kontakte lernen die neue von selbst. Eine neue Einladung an jemanden, den du schon kennst, setzt denselben Chat fort, erkannt am Schlüssel.

### Improved
- Sicherer Chat: Personen und Gruppen in einem Fenster und einer Liste, mit klaren Schaltflächen; eine einzige Stelle nimmt jede Art von Einladung an, und Fenster öffnen sich groß genug. Was nur wenige brauchen, steht unter den erweiterten Optionen.
- Sicherer Chat: Beitrittsanfragen und Abstimmungen der Gruppen bleiben oben sichtbar, bis du antwortest; eine Gruppe sagt immer, worauf sie wartet.
- Sicherer Chat: Eine mit der Verbindung verlorene Nachricht wird erneut gesendet, nie doppelt.
- Sicherer Chat: Die Anleitung ist neu geschrieben, kurz und Schritt für Schritt, mit Hilfe bei Problemen.
- Die aus einem Fenster geöffnete Anleitung hat eine Schaltfläche Maximieren (F11) und ist größer; die Bilder zum sicheren Chat sind größer und schärfer.

### Fixed
- Gruppenchats: Anfragen zum Beitritt und zum Lesen früherer Nachrichten kamen nicht immer an, und über ein Relay wurden Stimmen nicht zusammengezählt.
- Gruppenchats: Wer ging und zurückkam, konnte manchmal weder alte noch neue Nachrichten lesen.
- Texteditor: Nach dem Öffnen eines Treffers der Dateiinhaltssuche konnte die gefundene Zeile über den Tabs und dem Rest des Fensters schweben bleiben.
- Texteditor: Bei einer sehr langen Zeichenkette in einer Zeile, wie in vielen JSON-Dateien, konnte eine Auswahl oder ein Suchtreffer den Text über den Dateibaum zeichnen.

## 0.9.123 - 2026-12-21

> Neu: PDF zusammenführen kann den Dateinamen auf jede Seite schreiben und ganze Ordner übernehmen; animierte Anleitungen für den sicheren Chat

### New
- PDF-Editor, Zusammenführen: schreibt auf Wunsch den Namen der Quelldatei auf jede Seite des Ergebnisses, oben oder unten und links, zentriert oder rechts (Word-ähnliche Symbole im Fenster).
- PDF-Editor, Zusammenführen: Hinzufügen... akzeptiert auch Ordner und übernimmt alle gefundenen PDF, optional mit Unterordnern. Ein PDF, das schon in der Liste steht, wird nie doppelt hinzugefügt.

### Improved
- Sicherer Chat: Die Anleitung öffnet sich beim ersten Öffnen des Chats von selbst und beginnt jetzt mit vier animierten Anleitungen aus echten Screenshots (einzelner Kontakt, Gruppe, Relay, SCPT Link Server).
- Die Anleitungsansicht spielt jetzt animierte GIF-Bilder ab.

## 0.9.122 - 2026-12-21

> Behoben: Startblockade unter Linux und macOS, wenn ein Update verfügbar war

### Fixed
- Der Start bleibt unter Linux und macOS nicht mehr am Ladebildschirm (98-99 %) hängen, wenn ein Update für ScreepT oder ein Plugin verfügbar ist oder der Update-Server nicht erreichbar ist: Die Prüfung beim Start blockiert den Fenster-Thread nicht mehr.

## 0.9.121 - 2026-12-20

> Neu: optionaler SCPT Link Server für den Chat (pro Chat wählbar), ein Datenschutz-Abschnitt und Nachrichten, die auf Offline-Kontakte warten

### New
- Sicherer Chat, SCPT Link Server (optional): Für jeden Chat wählst du zwischen „Nur direkt (Peer-to-Peer)“, der Standard, und „Auch über den SCPT Link Server“. Die Wahl wird verständlich erklärt (wann es funktioniert, was der Server sieht, wie lange Daten bleiben) und zeigt ein Warnsymbol, wenn der Server aktiv ist. Der Server dieser Website ist in den Einstellungen schon eingetragen; es wird nichts gesendet, bis ein Chat ihn nutzt. Der Server leitet verschlüsselte Nachrichten weiter und liest sie nie; deine Netzwerkadresse wird nur versiegelt gespeichert, nur von erlaubten Personen lesbar, und nach etwa 10 Minuten vergessen.
- Sicherer Chat: ein optionaler Benutzername (3-24 Zeichen, wer zuerst kommt) lässt erlaubte Kontakte dich über den Server finden. Der Name wird beim Speichern der Einstellungen sofort beim Server geprüft.
- Sicherer Chat: eine Nachricht an einen Offline-Kontakt wartet auf diesem PC, erscheint blass mit orangem Streifen und „Noch nicht gesendet“, und bleibt (verschlüsselt) auch nach dem Schließen von ScreepT erhalten; sie geht raus, sobald der Kontakt online ist.
- Hilfe > Datenschutzerklärung öffnet die Erklärung der Website, und die Anleitung hat einen neuen Abschnitt „Datenschutz: was deinen PC verlässt“.

### Improved
- Sicherer Chat: der Fenstertitel zeigt deinen öffentlichen Namen, und die Statuszeile meldet, wenn ein Kontakt seinen ändert. Ein neuer Name wird auch sofort auf dem Server aktualisiert.
- Sicherer Chat: empfangene Dateien zählen als ungelesen, ebenso Nachrichten im offenen Chat, solange das Fenster im Hintergrund ist.
- Sicherer Chat: gespeicherte Unterhaltungen werden alle 30 Sekunden geschrieben, ein Absturz verliert also fast nichts.

## 0.9.120 - 2026-12-19

> Neu: Name und Bild im Chat, Benachrichtigungen, Nachrichten löschen, mehrere Plugins auf einmal

### New
- Sicherer Chat, Mein Profil: Name und Bild wählen, die deine Kontakte sehen. Das Bild darf bis 1 MB groß sein; ein größeres wird automatisch als JPEG komprimiert und das komprimierte verwendet. Die Kontakte aktualisieren sich selbst, außer du hast sie umbenannt (Namen in den Details leer lassen, um wieder ihrem zu folgen).
- Sicherer Chat, Benachrichtigungen: Ist das Fenster nicht im Vordergrund, blinkt die Taskleistenschaltfläche und ein kleines Pop-up zeigt, wer geschrieben hat; ein roter Punkt am Symbol markiert ungelesene Nachrichten. In den Einstellungen abschaltbar.
- Sicherer Chat: Das Kontrollkästchen „Immer im Vordergrund“ hält das Fenster über den anderen.
- Sicherer Chat: Eigene Nachrichten können gelöscht werden, nur für dich oder für alle (bei Texten, und nur solange der Kontakt online ist).
- Plugin-Verwaltung: Ein Kontrollkästchen pro Zeile und „Auswahl anwenden“ installieren, aktualisieren und entfernen mehrere Plugins auf einmal. Jedes Plugin wird einzeln behandelt: Ein fehlgeschlagenes wird mit Warnung gemeldet, die anderen laufen weiter. Die Änderungen gelten ab dem nächsten Start.

## 0.9.119 - 2026-12-19

> Neu: Gruppenchat, ein Chat, der sich selbst erklärt und wie ScreepT aussieht, ein Notfall-Stopp, ein schnellerer und robusterer Start

### New
- Sicherer Chat, Gruppen (Beta): bis zu 8 Personen, Ende-zu-Ende, ohne Server dazwischen. Die Schaltfläche "Gruppen..." im Chat erstellt eine Gruppe, lädt per Text oder QR-Code ein, und man tritt über ein beliebiges Mitglied bei. Jede Änderung der Gruppe (wer beitritt, wer austritt, Schlüsseländerungen) ist ein signiertes Ereignis, daher sieht jedes Mitglied dieselbe Gruppe. Wer beitritt, kann die früheren Nachrichten anfordern: die Hälfte der Mitglieder muss zustimmen; spätere Anfragen brauchen bis zu 4 Freigaben. Wer das Häkchen bei "Diesen Chat behalten" entfernt, verlässt die Gruppe und verliert die Nachrichten, und für die Rückkehr braucht es die Hälfte der Mitglieder. Eine Gruppe kann ein Relay nutzen (Details > Relay), um Mitglieder zu erreichen, die nie gleichzeitig online sind: Es speichert nur signierte Ereignisse, nie Schlüssel, ist aber einfaches TCP und sieht daher, wer mit ihm spricht.
- Die Gruppensignaturen sind post-quantensicher: ECDSA P-256 und ML-DSA-65 (FIPS 204) zusammen, beide müssen gültig sein. ML-DSA ist in ScreepT selbst geschrieben, ohne neue Bibliothek, und gegen die offiziellen NIST-Testvektoren geprüft; bisher hat es niemand sonst überprüft.
- Eine "?"-Schaltfläche im Chat öffnet den neuen Abschnitt der Anleitung "Sicherer Chat: wie die Verschlüsselung funktioniert und wie man sie benutzt", ebenfalls in der Anleitung und im README.
- Notfall-Stopp: Ctrl+Shift+Alt gedrückt halten und innerhalb von 3 Sekunden viermal F4 drücken, um ScreepT zum Beenden aufzufordern. Ein kleiner separater Wächter zeigt die Frage im Stil der App und beendet den Prozess, wenn du bestätigst.

### Improved
- Der Chat hat ein eigenes Aussehen, näher an der Startseite: flache Karten mit einem Streifen an der Seite des Absenders, Mint-Akzent, abgerundete Quadrate für Avatare, weniger wie ein Messenger.
- Meldungen wie "Zum Empfangen von Dateien muss man online sein" erscheinen als farbiges Band unten (rot für Fehler, Bernstein für Warnungen, grün für Erledigtes), das von selbst oder mit seinem Kreuz verschwindet; die Farben sind in das Theme gemischt, damit sie in jedem Look lesbar sind.
- Anhänge: Ist der Kontakt nicht online, sagt ScreepT es, bevor sich der Dateiauswahldialog öffnet, nicht erst nachdem du eine Datei gewählt hast.
- Chat-Kontakte: Rechtsklick-Menü mit Details und Kontakt entfernen, Handcursor auf Schaltflächen und Textcursor in Feldern, und ein Kontakt, dessen IP wechselt, verbindet sich von selbst neu.
- Das Werkzeug, das du für den Start gewählt hast (Dateieditor usw.), lädt, bevor die Startseite erscheint; Fenster zeigen sich beim Öffnen nicht mehr kurz ungestylt.
- Der Start unter Linux und Mac ist robuster: Eine fehlgeschlagene Zusatzprüfung blockiert den Start nicht mehr.
- LogSearch: Die Datumsfelder zeigen das Format mit Stunden, Minuten und Sekunden, und der Filter berücksichtigt sie.
- Dateieditor: Tabs mit PDF oder Bildern laden neu, wenn sich die Datei auf der Festplatte ändert, und der Editor ist bei vielen offenen Dateien schneller.

### Fixed
- Der "Lade"-Cursor konnte nach dem Öffnen des Crypters auf dem Bildschirm bleiben.

## 0.9.118 - 2026-12-18

> Neu: sicherer Peer-to-Peer-Chat (post-quantum), Formen und Tempo der Animationen im Image Studio, ein Crypter mit sechs Modi

### New
- Sicherer Chat (Beta), unter Various: Zwei Personen sprechen direkt, Ende-zu-Ende, ohne Server dazwischen. Der erste Kontakt ist eine Einladung (Text oder QR-Code) mit einer Sicherheitsnummer zum Vergleichen; danach wird der Kontakt gemerkt und verbindet sich selbst wieder. Der Handshake verbindet X25519 und ML-KEM-768 (post-quantum). Texte können **fett**, *kursiv* und `Code` enthalten, und ein Text, der geschrieben wird, während die Gegenseite offline ist, wird bei ihrer Rückkehr gesendet. Es funktioniert im selben Netz, über IPv6, mit UPnP oder über ein eigenes Relay (`scpt crypt relay`) und optional einen SOCKS5-Proxy. Die Kontakte liegen mit deinem Schlüssel versiegelt im Schlüsselordner; Unterhaltungen nur im Speicher. Es wurde nicht unabhängig geprüft.
- CreepT > Keys... öffnet das Fenster mit deinem Schlüsselpaar und den Kontakten auch allein, nicht nur im Crypter.

### Improved
- Sechs Modi zur Auswahl: Sicher AES-256, Sicher AES-128, Maximum, Ultra, Öffentliche Schlüssel und Benutzerdefiniert. Das Schlüsselbild ist jetzt eine Option der Passwort-Modi („Mit Schlüsselbild“), und die Legacy-Modi erscheinen nur, wenn eine alte Datei zu öffnen ist. Sie öffnen nur alte Dateien und sagen das, wenn man sie wählt.
- Verschlüsselte Dateien enthalten ein Key Commitment: Eine Datei öffnet sich nur mit einem Schlüssel, und ein falsches Passwort wird abgelehnt, bevor etwas entschlüsselt wird. Mit dieser Version verschlüsselte Dateien lassen sich in 0.9.117 oder älter nicht öffnen; Dateien älterer Versionen lassen sich weiterhin öffnen.
- Dateiweise verschlüsselte Ordner und Zips verschlüsselter Dateien merken sich Namen und Anzahl der Dateien: Umbenannte oder vertauschte Dateien kommen unter ihrem ursprünglichen Namen zurück, fehlende und fremde Dateien werden gemeldet.
- Beim Verschlüsseln eines Ordners warnt ein Hinweis vor Links, die aus ihm hinausführen: Auch das, worauf sie zeigen, würde verschlüsselt.
- Programmdateien, die nicht die signierten oder unsigniert sind, stoppen ScreepT beim Start und die Installation eines Updates, ohne „Trotzdem fortfahren“. Die eigenen Builds des Autors starten mit der Umgebungsvariable SCREEPT_DEV.
- Der Modus Öffentliche Schlüssel ist jetzt post-quantum: neue Schlüsselpaare verbinden X25519 mit ML-KEM-768 (der Post-Quanten-Standard des NIST, FIPS 203), danach wie bisher AES-256-GCM und ChaCha20-Poly1305. Wo: Crypter, Modus Öffentliche Schlüssel, Schaltfläche Keys... Neue Schlüssel sind von selbst hybrid. Schlüssel älterer Versionen zeigen "Post-quantum protection: off" und eine Schaltfläche Add post-quantum protection: Sie erzeugt einen neuen öffentlichen Schlüssel für alle, die dir Dateien schicken; bereits empfangene Dateien lassen sich weiter öffnen, und eine datierte Kopie der alten Schlüsseldatei bleibt im selben Ordner. Eine Datei ist nur dann hybrid, wenn alle Empfänger einen Post-Quanten-Schlüssel haben (das Fenster sagt es vor dem Verschlüsseln). Dateien und Schlüssel mit dem Post-Quanten-Teil lassen sich in 0.9.117 oder älter nicht öffnen. Die Passwort-Modi brauchen nichts: Sie nutzen nur symmetrische Kryptografie.
- Image Studio, Animationen: Jeder Bereich kann eine eigene Form (Kosinus, Sinus, linear, Stufen, Hyperbel, Wurzel, Quadrat, Sägezahn) und ein eigenes Tempo (von x 1/4 bis x 4) haben, mit einer kleinen Grafik, wie sich der Effekt über den Zyklus bewegt. In Psychedelia ist die Form die Drehgeschwindigkeit.
- Image Studio, Export: Neben Exportieren wählt eine Liste Bild oder Animation. Das Animationsfenster zeigt ein Kästchen je Bereich, angehakt wo etwas eingestellt ist, mit der geschätzten Dateigröße. Die Schaltfläche Animation exportieren entfällt: Eine Animation muss nicht mehr laufen, um sie zu exportieren.
- Image Studio, Psychedelia: Der alte Regler Strength heißt jetzt Opacity, und ein neuer Regler Distortion verringert jede Verzerrung (Form, Krümmung, Drehung, Wellen, Zoom, RGB-Versatz) vom Maximum aus: Bei 10 % haben sie ein Zehntel ihrer Größe.
- Image Studio, Vorschau: Eine Liste Schnell / Ausgewogen / Scharf legt fest, wie früh und wie grob der erste Blick ist. Bei großen Bildern zeigt jede Änderung sofort einen Entwurf und danach das volle Bild; die Dateigröße wird erst geschätzt, wenn das Bild fertig ist.

### Fixed
- Eine unterbrochene Verschlüsselung konnte eine abgeschnittene Datei hinterlassen, die verschlüsselt aussah. Das Ergebnis erhält seinen Namen jetzt erst, wenn es vollständig ist.
- In einem Bild versteckte Daten hinterließen Spuren, die beim Vergleich mehrerer Bilder mit demselben Passwort sichtbar wurden. Mit älteren Versionen erstellte Bilder lassen sich weiterhin öffnen.
- Im Image Studio blieb die Animation stehen, wenn das Bild im Vollbild gezeigt wurde. Sie läuft jetzt weiter.

## 0.9.117 - 2026-12-16

> Korrekturen: Versionshinweise nach einem Update, Plugins in der Echtheitsprüfung, die Vault-Schaltfläche an ihrem Platz

### Improved
- Die Vault-Schaltfläche steht neben dem Passwortfeld, beim Passwortgenerator, im Crypter und im File Editor. Sie ist nicht mehr im Generator.
- Wird die Plugin-Liste abgelehnt, weil sie nicht signiert ist, sagt die Meldung das.

### Fixed
- Die Versionshinweise einer neuen Version wurden nach einem Update nicht angezeigt. Sie erscheinen jetzt einmal, nach der Updateprüfung beim Start.
- Von Plugins installierte Bibliotheken ließen die Anwendung bei der Echtheitsprüfung als verändert erscheinen. Sie werden jetzt separat aufgeführt.

## 0.9.116 - 2026-12-16

> Neu: ein Passwort-Tresor, ein Office-Betrachter, ein erweiterter Mediaplayer und signierte Updates

### New
- Passwort-Tresor (Tools, Alt+Shift+V): Zugänge, Passwörter, Notizen und Schlüsselbilder in einem verschlüsselten Tresor mit Master-Passphrase, mit Export und Import. Passwortfelder haben eine Tresor-Schaltfläche zum Ausfüllen.
- Office-Betrachter (Tools, Alt+Shift+F oder als Editor-Tab): docx, odt, xlsx und ods lesen, csv und tsv bearbeiten. Zeilenumbruch für Dokumente.
- Mediaplayer: Warteschlange, Wiederholung, Geschwindigkeit, Bedienelemente im Vollbild, Lautstärke mit dem Mausrad und Export eines Abschnitts, der mit einem Bereichsregler gewählt wird.
- Automatische Updates werden nur installiert, wenn sie vom Autor von ScreepT signiert sind.
- Hilfe > Echtheit dieser Kopie prüfen: vergleicht die Programmdateien mit der vom Autor signierten Liste, um veränderte oder beschädigte Dateien zu erkennen.

### Improved
- Der Passwortgenerator, geöffnet aus Tresor, Datei-Editor oder Crypter, hat eine Schaltfläche zum Einfügen in das Feld.
- Crypter: Temporäre entschlüsselte Dateien liegen im privaten Datenordner statt auf dem Desktop und werden vor dem Löschen überschrieben.
- Neue Tastenkürzel: Mediaplayer Alt+Shift+A, Medienkonverter Alt+Shift+B, Speicherplatz Alt+Shift+G. Neue Symbole für LogSearch, Passwort-Tresor und Key Image Vault.

### Fixed
- Crypter: Ein Vorgang mit mehreren Dateien konnte als erfolgreich gelten, obwohl einige fehlgeschlagen waren. Diese Dateien werden jetzt aufgelistet.
- Der Import eines Schlüsselbilds, das kein PNG war, funktionierte nicht.
- Die Versionshinweise konnten für eine ältere als die zuletzt gesehene Version erneut erscheinen.

## 0.9.115 - 2026-12-16

> Neu: eine Sicherheitsnote für jeden Crypter-Modus, die Ausgabedateien griffbereit und eine Speicherplatzansicht, die sich selbst aktualisiert

### New
- Crypter: Jeder Modus hat eine Sicherheitsnote von 1 bis 10 (Verschlüsselungsebenen, Passwort-Hashing, Schlüsselbild, Verstecken in einem Bild). Die Modi sind vom stärksten zum schwächsten sortiert, ein schwaches Passwort senkt die Note, und der Tab Anleitung erklärt die Skala.
- Crypter: neuer Tab Ausgabedateien mit den Ordnern, die Creept und DeCreept in dieser Sitzung erstellt haben. Rechtsklick, um eine entschlüsselte Datei in ScreepT oder ihren Ordner als Arbeitsbereich zu öffnen oder eine passwortgeschützte .scpt entschlüsselt im Datei-Editor zu öffnen (beim Speichern wird sie wieder verschlüsselt). Dateien lassen sich von dort in die zwei Listen ziehen.
- Speicherplatz: Erstellte oder gelöschte Dateien und Ordner werden bei geöffnetem Fenster erkannt, und eine Leiste oben zeigt belegten und freien Platz jedes Datenträgers.
- Eine Schaltfläche neben dem Passwortfeld, im Crypter und im Datei-Editor, öffnet den Passwortgenerator.

### Improved
- Crypter: getrennte Listen für zu verschlüsselnde (links) und zu entschlüsselnde Dateien (rechts); Anleitung, Ausgabe, Bildwörterbuch, Vorschau und Log sind Tabs in der Mitte.
- Crypter: Ergebnisse erscheinen am Ende in ScreepT, ohne den Dateimanager zu öffnen. Creept merkt sich den letzten Zielordner, DeCreept nie. Keine Meldung mehr bei jeder hinzugefügten Datei.
- Speicherplatz: klarerer Scan-Fortschritt und klarere Ordner-Prozentwerte.

### Fixed
- Das Öffnen eines Dateidialogs konnte das dunkle Design halb angewendet hinterlassen.
- Beim Bearbeiten einer verschlüsselten Datei mit Windows-Zeilenenden im Datei-Editor konnten die Zeilen beim Speichern zerteilt werden.

## 0.9.114 - 2026-12-16

> Verbessert: kompakte Frage vor der Installation eines Updates

### Improved
- Die Frage, ob vor einem Update eine Sicherung der aktuellen Installation erstellt werden soll, ist jetzt kompakt und mehrzeilig, statt einer Zeile in Bildschirmbreite.

## 0.9.113 - 2026-12-15

> Behoben: Updates und Plugin-Downloads bleiben nicht mehr bei 100% hängen

### Improved
- Download-Fenster zeigen den echten Fortschritt: Text "Downloading..." und ein Balken, der den empfangenen Bytes folgt, nie 100% vor dem Ende der Datei.
- Verbindungen zum Update-Server geben nach 30 Sekunden auf, statt ewig zu warten (VPN, Proxy).

### Fixed
- Beim Aktualisieren von ScreepT oder eines Plugins blieb es manchmal bei 100% hängen, bis das Fortschrittsfenster von Hand geschlossen wurde.
- Ein fehlgeschlagener oder abgebrochener Download wird als Fehler gemeldet und die Teildatei gelöscht, statt abgeschlossen zu wirken.
- Installation eines Plugins mit nicht prüfbarer Prüfsumme: "Nein" bricht die Installation jetzt ab und "Ja" installiert (vorher umgekehrt).
- Eine soeben geprüfte Plugin-Datei konnte unter Windows gesperrt bleiben und nicht durch ein Update ersetzt werden.
- Die Meldungen "Server nicht erreichbar" und "Updates nicht verfügbar" erscheinen beim Herunterladen eines Updates wieder.

## 0.9.112 - 2026-12-13

> Neu: Bilder animieren und als GIF oder Video exportieren

### New
- Image Studio: Animieren in Zuschneiden, Anpassungen, Effekte, Filter, Psychedelie, Drehen und spiegeln, Rahmen und Text, mit Live-Vorschau.
- Image Studio: Animation exportieren speichert ein GIF oder ein Video (MP4, MKV, MOV, WebM, AVI) mit dem Plugin Medienformate und FFmpeg. Animationen, Länge, Bildrate und Größe wählen, mit geschätzter Dateigröße.
- Image Studio: die Seitenleiste lässt sich breiter ziehen, zu einem schmalen Streifen einklappen und wieder öffnen.

### Improved
- Beim Speichern oder Exportieren auf eine vorhandene Datei: überschreiben, neuer nummerierter Name oder abbrechen.
- Plugin-Warnungen erscheinen vor dem Herunterladen oder Aktualisieren.

### Fixed
- Medienplayer: große Videos bleiben nicht mehr auf einem Standbild stehen, während der Ton läuft (Plugin Medienformate auf 1.0.1 aktualisieren).
- Image Studio: Listen und Felder werden in der Seitenleiste nicht mehr abgeschnitten.
- Image Studio: Export und Speichern melden bei einem neuen Dateinamen nicht mehr "Datei nicht gefunden".
- Dunkler Modus: Texte werden nach dem Öffnen einer HTML-Ansicht nicht mehr dunkel.

## 0.9.111 - 2026-12-13

> Neu: Medienplayer und Stapelkonverter

### New
- Medienplayer (Werkzeuge > Medienplayer oder als Tab im Dateieditor): Abspielen, Pause, Spulen, Lautstärke, Vollbild, Drag and Drop.
- Medienkonverter: eine oder viele Dateien in ein anderes Format, mit Fortschritt und Abbrechen; Originale werden nie überschrieben.
- Eingebaut: die Formate, die Java kennt (WAV, AIFF, AU, MIDI, animierte GIF und gängige Bilder).
- MP4, MKV, WebM, AVI, MOV, MP3, FLAC und mehr bringt das Plugin Medienformate (FFmpeg), separat veröffentlicht.

## 0.9.110 - 2026-12-13

> Psychedelie und Rückgängig/Wiederholen im Image Studio, eine Symbolleiste, die dem vorderen Tab folgt, und OCR funktioniert wieder

### New
- Image Studio: Abschnitt Psychedelie (Modi Classic und Nerd): Kaleidoskop, endloses Mandala, Tunnel, Wirbel, Flüssig, Glasblasen und fraktale Faltungen, mit Live-Reglern, Animieren und Überrasch mich.
- Image Studio: Änderungen rückgängig machen und wiederholen (Strg+Z, Strg+Y oder Strg+Umschalt+Z sowie zwei Schaltflächen).

### Improved
- Editor: die Symbolleiste folgt dem vorderen Tab: Betrachter-Tabs behalten nur die dort nutzbaren Funktionen, und Bild zu Text und PDF zu Text beginnen mit der angezeigten Datei.
- Image Studio: schnellere Filter.

### Fixed
- Bild zu Text und PDF zu Text (OCR) funktionierten nicht.
- Menü Plugins: es wird vor dem Öffnen gefüllt.
- Betrachter-Tabs zeigen die Zeilennummernleiste nicht mehr.

## 0.9.109 - 2026-12-13

> Suchen und Ersetzen in einem Werkzeug mit Treffern auf einen Blick in der Karte und Ergebnis-Tabs als Verlauf, ein aufgeräumteres CreepT, ein reicheres LogSearch und nur Ordnergrößen in der Speicherbelegung

### New
- Speicherbelegung: „Nur Ordnergrößen“, nur der Baum mit der Größe jedes Ordners und Unterordners.
- Speicherbelegung: ein Ordner, der bereits gescannte enthält, verwendet deren Größen weiter; ein bereits enthaltener wird im Baum gezeigt.
- Dateieditor: Suchen und Ersetzen in der aktuellen Datei in einem Werkzeug: jeder Treffer wird in der Dokumentkarte hervorgehoben, die sich von selbst öffnet. Zeilen mit einem Treffer sind in der Karte farbig, und die Marken daneben zeigen ihre Lage in der ganzen Datei: ein Klick springt dorthin.
- Dateieditor: „Ergebnisse im Bereich anzeigen“ listet die Treffer des aktuellen oder aller geöffneten Dokumente nach Dateien gruppiert unter dem Editor auf; ein Klick springt zur Stelle. Ersetzt das Fenster „Alle suchen“.
- LogSearch: freie Textauswahl mit der Maus (Teil einer Zeile oder mehrere Zeilen, Doppelklick für das Wort) über den hervorgehobenen Zeilen; Strg+C kopiert den markierten Text.
- LogSearch: Rechtsklick auf die Auswahl, um sie zu suchen, Zeilen damit auszuschließen oder sie farbig zu markieren (6 Farben, in beiden Ansichten).
- LogSearch: Zeilen mit ihren Nummern kopieren.
- LogSearch: letzte Suchen mit Pfeil nach unten oder Klick auf die Lupe.
- Dateieditor: jede im Ergebnisbereich angezeigte Suche bleibt als Tab erhalten: anheften, umbenennen oder schließen, um mehrere Ergebnisse griffbereit zu haben. Der Verlauf besteht, solange ScreepT läuft: seine temporären Dateien werden beim Beenden gelöscht, und Treffer aus entschlüsselten Dokumenten werden nie auf die Festplatte geschrieben.

### Improved
- Drittanbieter-Bibliotheken mit bekannten Sicherheitsproblemen aktualisiert (jsoup, Rhino).
- CreepT: klareres und kompakteres Fenster: Abschnitte mit Titel, Creept links und DeCreept rechts mit dem, was jeweils noch fehlt, Seitenbereiche als Karten, Farben passend zum gewählten Look and Feel.
- Dateieditor: die von einer Suche geöffnete Dokumentkarte schließt sich mit dem Suchfenster oder dem Ergebnisbereich; eine selbst geöffnete Karte bleibt.

## 0.9.108 - 2026-12-11

> Speicherbelegung zeigt in Sekunden, was die Laufwerke füllt, ScreepT spricht deine Sprache und der Editor passt sich jeder Fensterbreite an

### New
- Speicherbelegung (Werkzeuge > Speicherbelegung): die größten Dateien der gewählten Ordner oder ganzer Laufwerke schon während des Scans, der Platz pro Dateityp, die Ordner nach Größe, Suche nach Namen und endgültiges Löschen der ausgewählten Dateien. Ordner lassen sich auch per Drag and Drop hinzufügen.
- Tempo der Speicherbelegung: Basis, Ausgewogen, Schnell und Ultra. Mit Administratorrechten liest Ultra ganze NTFS-Laufwerke direkt aus der MFT: ein ganzes C: in etwa 6 Sekunden, auch bei kaltem Laufwerk. Scan-Tempo jetzt, zuletzt, im Durchschnitt und als Bestwert, in Dateien/s oder Bytes/s.
- In einem Bild verstecken: Daten, die zu groß für das Bild sind, können nach Bestätigung auf mehrere Kopien davon verteilt werden (alle werden zum Wiederherstellen gebraucht).
- Sprachauswahl im Launcher: Er startet in der in ScreepT gewählten Sprache, die Wahl gilt für beide.
- Lizenz und Nutzungsbedingungen werden in der gewählten Sprache angezeigt (maßgeblich ist der englische Text), mit Sprachwahl im Zustimmungsfenster.
- Versionshinweise in der gewählten Sprache, ab Version 0.9.98.
- Werkzeugleiste des Dateibaums: Menüs für Arbeitsbereich, Reihenfolge und Ansicht, Sperre und Filter. Standardmäßig stehen die neuesten Dateien oben.
- Ctrl +, Ctrl - und Ctrl 0 zoomen den Editor.

### Improved
- Der File Editor passt sich der Fensterbreite an: Werkzeugleisten brechen um, statt abgeschnitten zu werden.
- In schmalen Fenstern werden die Speicher- und Java-Angaben der Menüleiste ausgeblendet und erscheinen wieder, sobald sie passen.
- Viele weitere Texte der Oberfläche und des Launchers sind übersetzt.
- Die Oberflächengröße ist standardmäßig Small, auch wenn bisher Medium eingestellt war. Mini, Big, XXL und Custom bleiben erhalten.
- "Remove spaces" liegt jetzt auf Ctrl+Alt+-.

### Fixed
- Chinesische Texte zeigen keinen überflüssigen Backslash mehr.
- Launcher-Optionen: Schaltflächen überlappen sich in längeren Sprachen nicht mehr.
- Dateibaum: Geöffnete Ordner und Auswahl werden korrekt wiederhergestellt.
- Keine Markierung bei Dateien ohne abschließenden Zeilenumbruch und auf der BOM-Zeile.

## 0.9.107 - 2026-12-10
> Hilfe genau dort, wo du bist: ein "?", das direkt die passende Seite der Anleitung öffnet, ein How-to für jeden scpt-Befehl und verständlichere öffentliche Schlüssel

### New
- Ein blaues "?" neben der Stecknadel (oder F1) öffnet den Teil der Anleitung zu der Seite, auf der du gerade bist; die Werkzeugfenster haben ihr eigenes. Esc schließt es.
- How-to zur Kommandozeile: eine Seite für jeden scpt-Befehl, mit Optionen und Beispielen zum Kopieren; über Help > Command line (scpt) oder das "?" der Shell.
- Öffentliche Schlüssel: "Aus Sicherung wiederherstellen..." setzt einen gesicherten privaten Schlüssel wieder an seinen Platz, "Im Dateisystem öffnen" zeigt seinen Ordner, und ein Kasten erklärt, wie du ihn sicher aufbewahrst.

### Improved
- CreepT: Wähle zuerst den Modus, dann erscheint nur, was er braucht: "Keys..." bei Public keys, kein Passwort beim Key Image allein, "Key password", um an dich gesendete Dateien zu öffnen.
- Das Keys-Fenster ist in drei Schritte gegliedert und sagt, wer die nächste Datei öffnen kann; du kannst mehrere Personen ankreuzen.
- Das Passwortfeld von CreepT ist mit dem dunklen und dem hellen Theme lesbar; die Stärkeanzeige spricht wie der Password Generator, Mr. Robot inklusive.
- Italienische Übersetzung des Password Generator, des Hash Checker, der CreepT-Statuszeilen und der Keys-Meldungen.
- Key Image Generator: lesbare Bildtypen, klarere Texte. Image Studio: "Before" heißt jetzt "Original". Die Buttons der Kommandozeile sagen, was sie im PATH ändern.

### Fixed
- Shell-Kopfzeile: "Interaktiv" überlappt die Liste nicht mehr, und im interaktiven Modus bleiben die Buttons links beisammen.
- Search in files: Die Beschriftungen folgen der Sprache von ScreepT, nicht der von Java.
- Abgeschnittene Texte in Image Studio, im Hash Checker und auf den CreepT-Buttons.
- scpt hash -c liest von PowerShell gespeicherte Prüfsummendateien (UTF-16); das Beispiel von scpt log --help hat die Argumente in der richtigen Reihenfolge.

## 0.9.106 - 2026-12-08
> Der Editor wird erwachsen: mehrere Cursor, benannte Makros, Drucken, eigene Sprachen, Lesezeichen und änderbare Tastenkürzel

### New
- Mehrere Cursor: Ctrl+Shift+click fügt einen Cursor hinzu; Tippen, Einfügen, Backspace, Delete, Enter und die Pfeiltasten wirken auf alle, Esc kehrt zu einem zurück. Alt+N wählt das nächste Vorkommen des markierten Wortes, sodass du in allen gleichzeitig tippen kannst (ein Ctrl+Z macht es rückgängig).
- Benannte Makros: Ctrl+F9 nimmt auf, F9 spielt das letzte ab; Text > Macros... speichert sie unter einem Namen, spielt eines N-mal ab (ein einziges Ctrl+Z macht es rückgängig), weist ihm eine Taste zu oder löscht es.
- Text > Insert numbers...: 1, 2, 3... (erste Zahl, Schrittweite, Zeilen pro Zahl, Basis 10/16/8/2, führende Nullen) auf einer Spaltenauswahl (Alt+drag), an den Cursorn oder in den markierten Zeilen.
- Drucken: Ctrl+P (oder Text > Print...) druckt auf einen Drucker oder als PDF, schwarz auf weiß mit den Farben der Sprache, auch mit dem dunklen Theme.
- Eigene Sprachen: Text > User languages... definiert deine eigene Sprache (Dateiendungen, zwei Gruppen von Schlüsselwörtern, Zeilen- und Blockkommentare, Zeichenketten); Dateien mit diesen Endungen werden damit geöffnet, Apply to this tab wendet sie auf den aktuellen Text an.
- Lesezeichen: Ein Klick in den Randbereich oder Ctrl+F2 markiert eine Zeile mit einem blauen Fähnchen, F2 / Shift+F2 springen zum nächsten / vorherigen.
- Alle finden: Das Find-Fenster listet jeden Treffer mit seiner Zeile auf; Doppelklick oder Enter springt dorthin. Zu Symbol springen: Ctrl+Shift+O listet Funktionen, Klassen und Überschriften der Datei auf.
- Text > Keyboard shortcuts...: Ändere die Tasten der Editor-Aktionen; sie bleiben auch nach einem Neustart erhalten.

### Fixed
- Dateitypen: .asm wurde als 6502-Assembler geöffnet, .json als JSON mit Kommentaren und .yml als Dockerfile; jetzt ist 6502 .a65, JSON mit Kommentaren .jsonc und Dockerfile .dockerfile (oder die Datei mit dem Namen Dockerfile)
- Ctrl+Del (Text leeren) löschte im Editor auch den Rest der Zeile
- Kopieren und Einfügen: Wenn ein anderes Programm die Zwischenablage belegte, konnte das Kopieren mit einem Fehler scheitern; jetzt wird es kurz erneut versucht

## 0.9.105 - 2026-12-07
> Eine Kommandozeile für ScreepT: scpt <tool> durchsucht Dateien und Logs, verschlüsselt, bearbeitet Bilder und erzeugt Passwörter aus jedem Terminal; der Start bei der Anmeldung funktioniert jetzt unter Linux und macOS

### New
- Kommandozeile: scpt <tool> [options] führt die Werkzeuge von ScreepT aus jedem Terminal aus, ohne das Fenster zu öffnen. scpt --help listet die Werkzeuge auf, scpt <tool> --help erklärt eines davon. Bisherige Werkzeuge: scpt search (Suche in Dateien, die Engine von Search in files), scpt log (Suche in einer riesigen Logdatei nach Wörtern, Level und Tagen, die Engine von LogSearch), scpt pass (zufällige Passwörter und Passwortstärke), scpt crypt (Ver- und Entschlüsseln mit der Engine des Crypter: Passwort an einer verdeckten Eingabeaufforderung, nie im Befehl; öffentliche Schlüssel, Key Image, in einem Bild verstecken), scpt image (Bilder bearbeiten, konvertieren und bereinigen mit der Engine von Image Studio: Größe ändern, Filter, Entfernen von Metadaten ohne Qualitätsverlust), scpt hash (md5, sha1, sha256, sha512 im Format von sha256sum, mit Prüfung), scpt text (Umwandlung von Groß-/Kleinschreibung und Bezeichnern, base64), scpt path. Anleitung: 2.18.
- scpt aus der Shell zum PATH hinzufügen: Der neue Konsolen-Button in der Kopfzeile des Shell-Fensters (und des Shell-Panels) öffnet das Fenster Command line mit Add to PATH, Update PATH, Remove from PATH und der Anleitung. Genauso aus einem Terminal: scpt path add|remove|status. Windows: Benutzer-PATH (keine Administratorrechte); Linux und macOS: ~/.local/bin/scpt. Die Terminals von ScreepT haben scpt bereits.

### Improved
- screept-search heißt jetzt scpt search (die Starter screept-search.bat und screept-search.sh werden durch bin/scpt.bat und bin/scpt ersetzt).

### Fixed
- Start bei der Anmeldung unter Linux und macOS: ScreepT startet jetzt über sein eigenes ScreepT.sh mit einem Eintrag deines Benutzers (Autostart-Ordner oder LaunchAgent), ohne Administratorrechte; vorher versuchte es, in /etc/init.d zu schreiben, was auf einem Desktop nichts bewirkt
- Zippen eines Ordners (Updater-Werkzeuge, Release): Ein leerer Ordner ließ die Zip-Datei unter Windows gesperrt zurück, und das Fortschrittsfenster konnte das Werkzeug hin und wieder blockieren

## 0.9.104 - 2026-12-06
> Vorlagen griffbereit: Ctrl+T öffnet ein durchsuchbares Panel am Cursor, Ctrl+Shift+T speichert die Auswahl als Vorlage

### New
- Vorlagen-Panel: [Ctrl + T], der Button Templates oder Rechtsklick > Insert template öffnet ein Panel am Cursor. Tippen zum Filtern (Name, Anfangsbuchstaben oder Text), Pfeiltasten zum Bewegen, Enter oder Klick zum Einfügen. Eine Vorschau zeigt die Vorlage, die zuletzt benutzten stehen oben.
- [Ctrl + Shift + T] oder Rechtsklick > Save selection as template: Gib einen Namen ein und drücke Enter. Umbenennen (F2), Löschen, in einem Tab bearbeiten, eine Datei importieren und den Ordner öffnen geht im selben Panel, ohne Dialoge.
- Vorlagenvariablen: ${cursor} setzt den Cursor, ${selection} umschließt den markierten Text, dazu ${clipboard}, ${date}, ${time}, ${datetime}, ${file} und ${user}. Eingefügte Zeilen behalten die Einrückung der Zeile.
- Kurzwörter: Tippe zum Beispiel "html", drücke [Ctrl + T], und Enter ersetzt das Wort durch die passende Vorlage.

### Improved
- Das alte Fenster zur Vorlagenverwaltung wird durch das neue Panel ersetzt.
- Die italienische Anleitung ist auf dem Stand der englischen.
- Schnelleres Logging und schlankeres Innenleben: ungenutzter Code aus den gemeinsamen Bibliotheken entfernt, Übersetzung der Oberfläche in kleinere, vollständig getestete Teile aufgeteilt.

### Fixed
- Esc bei kleinen Popup-Fenstern: Jede losgelassene Taste schloss sie, jetzt tut das nur noch Esc.
- Das CRLF-Vorschau-Popup des Editors konnte sich beim Bewegen der Maus von selbst schließen und ließ bei jedem Öffnen Listener zurück.
- Das Duplizieren der letzten Zeile einer Datei ergab "abcabc"; das Duplizieren mehrerer markierter Zeilen nach oben fügte sie innerhalb der Auswahl ein.
- Transparente Symbole wurden in manchen Dialogen schwarz.
- Beim Ziehen des Update-Fortschrittsfensters wurde der zweite Monitor ignoriert.
- Dateiüberwachung: neue Dateien mehrfach gemeldet, Löschungen im Ordner des Key Image Vault ignoriert, Absturz, wenn der überwachte Ordner fehlt.
- Die Suche nach Dateinamen brach bei nicht lesbaren Ordnern ab; kommentierte Einstellungsdateien verloren beim Speichern neu hinzugefügte Schlüssel.
- Hardware-Infos: GPU-Speicher mit Nachkommastellen falsch angezeigt; x86_64-Systeme als 32 Bit erkannt.
- Logdatei des eigenständigen Updaters im Systemzeichensatz statt in UTF-8 geschrieben; Meldungen gingen verloren, wenn der Logger ausfiel.
- Optionshilfe: Beim Wechsel von einer Option mit geöffneter Karte zu einer anderen konnte die neue Karte geschlossen bleiben.
- Dateieigenschaften: Der Hash mancher Dateien war abgeschnitten, bei riesigen Bildern lief die Größe über, Daten in der Zukunft wurden als "now" angezeigt.
- Find-Dialog: Das Kästchen "Mark All" zeigte nicht den tatsächlichen Anfangszustand.
- Syntaxfarben: Fett/kursiv, gewählt für einen Stil ohne eigene Schriftart, ging stillschweigend verloren.
- Spaltenauswahl (rechteckig): Das Ersetzen einer normalen Auswahl entfernte den falschen Text, und ohne Auswahl trat ein Fehler auf.
- Plugin-Manager: Wurde das Fenster während der Installation eines Plugins geschlossen, schloss es sich trotzdem (die Frage kam erst danach); die Spalte "Description" trug den Titel "DeScreepTion"; der Tabellenkopf konnte fehlschlagen, wenn die Liste in derselben Tabelle neu aufgebaut wurde.

## 0.9.103 - 2026-12-05
> Dreimal Alt+F4 schließt ScreepT auch dann, wenn es hängt, das Hauptfenster erscheint erst, wenn es bereit ist, und die Markierungen geänderter Zeilen stimmen bei Windows-Dateien genau

### New
- Notfall-Beenden: Dreimal hintereinander [Alt + F4] schließt ScreepT auch dann, wenn es nicht mehr reagiert (auch beim Windows-Fenster "Keine Rückmeldung"): Die entschlüsselten temporären Dateien werden zuerst gelöscht. Wenn ScreepT reagiert, erscheint die gewohnte Frage zum Schließen.
- Ein versteckter Weg, auf der Startseite eine brandneue Startmelodie zu hören (siehe die Liste der Easter Eggs).

### Improved
- Start: Das Hauptfenster erscheint erst maximiert, wenn es bereit ist, mit kurzem Einblenden, statt eines kleinen oder weißen Fensters während des Ladens.
- Markierungen geänderter Zeilen: Nach dem Speichern bleiben die Markierungen der gespeicherten Änderungen bis zur nächsten Bearbeitung blass sichtbar.
- Über 140 Meldungen der Dialoge (Image Studio, Quick Notes, Plugin-Manager, Dateibäume, Dateimonitor, Konfiguration und mehr) sind jetzt in jede Sprache übersetzt.
- Hauptfenster, Menü und Start in kleinere Teile mit eigenen Tests aufgeteilt: gleiche Funktionen, weniger versteckte Abhängigkeiten.

### Fixed
- Dateieditor: Bei Dateien mit Windows-Zeilenenden markierte ein am Zeilenende getipptes Leerzeichen die nächste Zeile als neu und konnte beim Speichern eine Leerzeile hinzufügen.
- Markierungen geänderter Zeilen: Eine Änderung zwischen zwei gleichen Zeilen wurde als neue Zeile angezeigt, um eine Zeile versetzt.
- Dateisuche: Im Dateinamen sind jetzt nur noch * und ? Platzhalter; Punkte, Klammern und andere Zeichen werden so gesucht, wie sie sind.
- "Replace spaces with tabs" hängt keine Zeile mehr ans Textende an.
- Farbwähler: Das HSB-Feld verschob die Farbe leicht (gerundete Werte und bei manchen Sprachen ein Dezimalkomma).
- Der rechte Teil des Fenstertitels sammelte zusätzliche Leerzeichen an und schlug bei kurzen Titeln fehl.

## 0.9.102 - 2026-12-05
> Der Dateieditor zeigt neben den Zeilennummern, was sich seit dem letzten Speichern geändert hat, vergleicht den Text in JMeld mit der gespeicherten Datei und formatiert Code in allen gängigen Sprachen mit einer Taste

### New
- Dateieditor: Die Spalte mit den Zeilennummern markiert die seit dem letzten Speichern geänderten Zeilen: blau für geänderte Zeilen, grün für neue Zeilen, eine rote Markierung, wo Zeilen entfernt wurden. Das funktioniert in jedem Text-Tab (nicht bei verschlüsselten Dateien, Betrachtern, im Tail-Modus und bei Dateien über 8 MB) und läuft im Hintergrund.
- Dateieditor: "Compare with saved file" im Rechtsklick-Menü und in der Werkzeugleiste öffnet JMeld mit der Datei auf der Festplatte und dem Text des Tabs (sichtbar, wenn das Plugin Code Comparator installiert ist).
- Dateieditor: Der Button Format in der Werkzeugleiste und Ctrl+Shift+F formatieren die markierten Zeilen oder den ganzen Text, mit einem Schritt rückgängig zu machen: JSON, XML und HTML, SQL und PL/SQL, Java, JavaScript, C, C#, CSS und die anderen Sprachen mit geschweiften Klammern, Lua, Bash, Batch, Visual Basic und Delphi; bei Python, YAML und Markdown werden Leerzeichen und Leerzeilen aufgeräumt.
- Ein kurzer Startsound, bei jedem Start neu erzeugt (General Options > Startup sound, Lautstärke über die allgemeine Lautstärke). Alle anderen Sounds der Anwendung wurden entfernt.

### Improved
- Hauptfenster, Start und Dateieditor in kleineren, dokumentierten Teilen neu geschrieben: gleiche Funktionen, weniger Threads (ein Autosave-Thread statt zwei) und Menüeinträge, die nach einem Fehler nie gesperrt bleiben.
- Dialoge: Die Korrekturen für Esc und Fokus sind jetzt in jedem Dialog von ScreepT aktiv; Informationsmeldungen zeigen kein Fehlersymbol mehr.
- Crypter: Ein ganzer Ordner wird als fehlgeschlagen gemeldet, wenn irgendeine seiner Dateien fehlschlägt (vorher zählte nur die letzte Datei); der genaue Grund eines Fehlers wird behalten und angezeigt.
- Puppynoid: Die Sounds bremsen das Spiel nicht mehr aus, und die Soundeinstellung schaltet sich nicht mehr bei jedem neuen Level von selbst um.

### Fixed
- Dateieditor: "Alle schließen" schloss nach einem "Abbrechen" nicht mehr; bei zwei Panels konnte die Speicherabfrage den Tab im Vordergrund speichern und den geänderten schließen, wobei dessen Änderungen verloren gingen.
- Dateieditor: Ein fehlgeschlagenes Öffnen konnte die Datei an den Tab im Vordergrund binden, sodass ein späteres Speichern die falsche Datei überschrieb; das Dateisymbol erschien nie auf dem ersten Tab; das Auge des Tail-Modus wurde auf jeden Tab kopiert.
- Dateieditor: "Speichern unter" mit abgelehntem Überschreiben zeigte einen Fehler, statt abzubrechen; die Syntax-Einstellung wurde mit dem vorherigen Wert gespeichert.
- Konfiguration: "Save current configuration as default" verschob die Konfiguration auch bei Abbruch in die Standarddatei; Neuladen und Zurücksetzen der Konfiguration liefen nach einem Lesefehler weiter; das Standardintervall für das automatische Speichern war 5 Millisekunden statt 5 Minuten; eine Konfigurationsdatei mit defekten Zeilenenden konnte nicht geladen werden.
- Crypter: Namen von Dateien ohne Endung bekamen einen Punkt am Ende, und Ordner mit einem Punkt im Pfad bekamen falsche Namen; das Legacy-AES akzeptierte ein leeres Passwort und verschlüsselte mit einem festen Schlüssel: Ein leeres Passwort wird beim Verschlüsseln jetzt abgelehnt (alte Dateien lassen sich weiterhin öffnen).

## 0.9.101 - 2026-12-05
> LogSearch ist bis zu 15-mal schneller, mit einer neuen Engine für reguläre Ausdrücke und einer Speed-Auswahl von Base bis Ultra: 2- bis 6-mal schneller als klogg bei jeder Suche, die wir gemessen haben

### New
- LogSearch: Auswahlfeld Speed in der Kopfzeile (Base, Balanced, Fast, Ultra), um festzulegen, wie viel vom PC eine Suche nutzt; Ultra nutzt jeden Thread, bis zu 128, für sehr große Prozessoren.
- Search in files: Im Terminal-Modus hat das Fenster den Maximieren-Button in der Titelleiste, und das Terminal füllt den Bildschirm.

### Improved
- LogSearch-Engine: Text wird im gesamten gelesenen Block gesucht, jeweils 8 Bytes auf einmal, und nur die Zeilen, die ihn enthalten, werden geprüft; reguläre Ausdrücke ohne festen Teil laufen auf einer neuen Engine, die jedes Byte nur einmal liest, und Alternativen wie ERROR|WARN suchen nach jedem Wort. Gemessen an einem 2-GB-Log: 4 bis 5 GB/s bei Text (1,6- bis 2,3-mal schneller als vorher), 2 bis 5 GB/s bei regulären Ausdrücken (bis zu 15-mal schneller), 2- bis 6-mal schneller als klogg; die Ergebnisse sind dieselben wie vorher.
- LogSearch: Die Threads werden zwischen den Suchen wiederverwendet, und die Lesepuffer sind auf ein Achtel des Speichers begrenzt, damit bei sehr großen Prozessoren nicht der Speicher ausgeht.

### Fixed
- ScreepT fror ein, wenn Search files by name (oder eine aus einer Suche geöffnete Datei) startete, während der Dateieditor noch nicht geladen war.

## 0.9.100 - 2026-12-04
> Search in files ist bei vielen Dateien und bei riesigen Dateien schneller als ripgrep, mit Terminal-Modus im Fenster, Fortschritt und Stop überall und Geschwindigkeitsstatistiken

### New
- Search in files: "Results in: Window | Terminal". Terminal öffnet die interaktive Shell von ScreepT im Fenster (es wird größer und bei Window wieder kleiner) und führt die Suche dort mit screept-search aus; die Shell bleibt für die nächsten Suchen offen (Pfeil nach oben ändert die letzte, Help zeigt alle Optionen).
- Search in files: Fortschrittsbalken und Stop auch im Terminal; auf einer Konsole zeigt screept-search unten eine Fortschrittszeile, und Ctrl+C gibt aus, was gefunden wurde, und den erreichten Prozentsatz.
- Search in files: Geschwindigkeitsstatistiken wie bei LogSearch (Durchschnitt, Median, Bestwert, schlechtester Wert, nach Typ, Terminal-Suchen eingeschlossen) mit einem HTML-Bericht zum Teilen.
- Calculator: Modus Compound Interest (Mode > Accessories) mit vier Stufen, Diagramm, Tabelle Jahr für Jahr und Sensitivität.

### Improved
- Engine von Search in files: Eine große Datei wird in Teile zerlegt, die von allen Threads gleichzeitig durchsucht werden, schnelleres Durchsuchen und Zeilenzählen, reguläre Ausdrücke laufen nur auf den Zeilen, die ihren festen Teil enthalten. Gemessen an 2 GB: eine riesige Datei 1,4x schneller als ripgrep von der Kommandozeile; 120.000 kleine Dateien 1,9x schneller.
- Search in files: Der Fortschritt richtet sich nach den gelesenen Daten (auch innerhalb einer großen Datei flüssig); eine gestoppte Suche sagt, wo sie angehalten hat ("Interrupted at 47% with ...").
- screept-search: Hilfe mit Abschnitten und Beispielen, --args-file, --no-progress, Farben nur auf einer echten Konsole, schnellerer Start.

### Fixed
- screept-search: Bei riesigen Dateien mit sehr vielen passenden Zeilen konnte der Speicher ausgehen, und sie wurden ohne Fehlermeldung ausgelassen; jetzt kommen die Ergebnisse stückweise, und jedes Problem wird gemeldet (Exit-Code 2).
- Die Geschwindigkeitsstatistiken öffneten sich hinter dem Fenster von Search in files.
- Search files by name schlug fehl, wenn der Dateieditor noch nicht geladen war.
- Calculator: Basis- und Einheitenumrechnungen mit großen Zahlen, Dezimalzahlen mit Komma, dunkler Text im dunklen Theme.

## 0.9.99 - 2026-11-28
> ScreepT ist Open Source (Apache License 2.0), und Search in files läuft von der Kommandozeile mit voller Geschwindigkeit

### New
- ScreepT ist Open Source unter der Apache License 2.0: Du darfst es nutzen, studieren, ändern und weitergeben. Die Texte stehen in LICENSE.txt und NOTICE.txt im ScreepT-Ordner; Name und Logo bleiben beim Autor.
- Nutzungsbedingungen: Beim ersten Start dieser Version akzeptierst du die neuen "License and Terms of Use" (Help > License zeigt sie erneut).
- Search in files von der Kommandozeile: screept-search.bat (Linux und macOS: screept-search.sh) im ScreepT-Ordner sucht mit allen Kernen und ohne Begrenzung der Ergebnisse und gibt file:line:column:text aus; -i, -w, -e (regulärer Ausdruck), -g (Dateifilter), -c, -l, --sort und --stats, siehe --help.
- Search in files: Run in terminal führt dieselbe Suche von der Kommandozeile in einem Terminal von ScreepT aus, mit Farben und den Summen am Ende; Enter führt sie erneut aus.

### Improved
- Das Terminal kann anstelle der Shell ein Programm ausführen, mit dessen Live-Ausgabe und Farben.

## 0.9.98 - 2026-11-27
> Crypter: öffentliche Schlüssel, in einem Bild verstecken, Ultra-Modus und Argon2id überall

### New
- Crypter: Modus "Ultra". Das Passwort wird mit Argon2id (256 MB Speicher, der moderne Standard) zum Schlüssel, und die Daten werden durch zwei Chiffren verschiedener Familien geschützt, AES-256-GCM und ChaCha20-Poly1305, jede mit eigenem Schlüssel.
- Crypter: ChaCha20-Poly1305-Schicht und Schlüsselableitung mit Argon2id in Options... (Custom).
- Crypter: Modus "Öffentliche Schlüssel", um Dateien zu teilen, ohne ein Passwort zu teilen. Keys... erzeugt dein Schlüsselpaar (der private Schlüssel wird in einer durch dein Passwort geschützten Datei aufbewahrt) und verwaltet die öffentlichen Schlüssel der Personen, denen du Dateien schickst; jede von ihnen öffnet die Datei mit ihrem eigenen Passwort.
- Crypter: Verstecke die verschlüsselten Daten in einem Bild ("In einem Bild verstecken" und "Picture..." unter den Bedienelementen, wird gemerkt). Das Ergebnis ist ein normal aussehendes PNG; ohne das Passwort kann niemand die Daten finden. Beim Entschlüsseln wird das PNG von selbst erkannt.
- Dateieditor: Die Textverschlüsselung nutzt die authentifizierte Engine (Argon2id + AES-256-GCM): Das ganze Passwort zählt, falsche Passwörter und Änderungen werden erkannt, Zeilenumbrüche bleiben erhalten, und der verschlüsselte Block kann überall eingefügt werden. Mit älteren Versionen verschlüsselte Texte werden weiterhin entschlüsselt.

### Improved
- Crypter: Zwei Zeilen unter den Bedienelementen sagen, was Crypt und Decrypt gerade brauchen (Dateien, Passwort, Key Image, Bild, Schlüssel) und was noch fehlt; beim Entschlüsseln lesen sie die ausgewählten Dateien und sagen so, welche Datei das Key Image oder deinen privaten Schlüssel braucht.
- Crypter: Die Legacy-Modi entschlüsseln jetzt nur noch alte Dateien (das Verschlüsseln damit wird mit Angabe des Grundes abgelehnt).
- Crypter: Die Secure-Modi verwenden Argon2id (64 MB) statt PBKDF2: viel schwerer anzugreifen, und Dateien öffnen sich schneller. Ältere Dateien lassen sich wie bisher öffnen.
- Crypter: Passwörter und Schlüssel werden viel gründlicher aus dem Speicher gelöscht (eigenes SHA-2/HMAC/PBKDF2 mit löschbaren Puffern, keine von den Passwortfeldern zurückgelassenen Kopien des Passworts mehr).
- Passwortgenerator: schlägt 20 Zeichen vor; nur die Legacy-Modi sind auf 16 begrenzt.

### Fixed
- Crypter: "Zip of encrypted files" behält jetzt leere Ordner.
- Crypter: Ein beschädigtes Ordnerarchiv (.dir.scpt) zeigt den echten Fehler und lässt nie Dateien zurück.
- Crypter: Bei einer Neuinstallation (noch kein Ordner für das Key-Image-Wörterbuch) wurde jede Sekunde ein Fehler ins Log geschrieben.

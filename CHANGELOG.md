# Changelog

Alle nennenswerten Änderungen an **Zuendr** (Paket `de.patri.ck.zuendr`).
Format angelehnt an [Keep a Changelog](https://keepachangelog.com/de/1.1.0/).

## [Unveröffentlicht]

### Geändert (Startseite, Raster)
- Collections stehen zu dritt nebeneinander als Kacheln: quadratisches Foto, Zähler oben links, rechts ein senkrechter "Gasstand" (Pink, vollständig = Grün). Sets ohne Besitz: Foto abgeblendet. Keine Unterzeile in den Kacheln.

### Geändert (Startseite)
- Hero-Karte: Titel "clipperdb", darunter die Anzahl der Clipper im Besitz. Die Flammen-Grafik ist entfernt.
- Die Einzelübersicht samt Tabs ist entfernt; die Startseite zeigt nur noch die Collections. Clipper ohne Set liegen im Eintrag "Kein Set" am Listenende.
- Die Suche findet Collections auch über Name oder Farbe der enthaltenen Clipper.

### Hinzugefügt / Entfernt (Hinzufügen-Button)
- **Hinzufügen-Button** in der Hero-Karte (Plus-Symbol) mit "Neues Clipper" und "Neue Collection". Formular mit optionalem Foto (aufnehmen oder vom Gerät), Clipper: Name (leer = automatisch `#n`), Set, Farbe, Kappe, roter Pin, Besitz; Collection: Name, Größe (4er/8er/frei), Besitz. Nach dem Speichern wird neu vom Server geladen.
- Schreiben läuft über `server/_api/clipper/add/index.php` (PHP 7+, PDO + GD): Token-Prüfung, legt den Datensatz an und speichert das Foto als PNG unter `img/items|sets/`. Dort Konfigurationsblock (Token, DB, Tabellennamen, Bildordner) anpassen; dasselbe Token in `Api.TOKEN`.
- Der Share-Button (CSV-Export) ist entfernt, samt `CsvExporter`.

### Geändert (Server-Anbindung, DB-Version 3)
- **Daten kommen jetzt vom Server** (MySQL → JSON): `https://pfaucms.bplaced.net/_api/clipper/sets/` und `/items/`. Beim App-Start (einmal pro Prozess) und über das Aktualisieren-Symbol in der Hero-Karte werden beide Endpoints geladen und der lokale Cache (SQLite) komplett ersetzt. Ohne Netz bleibt der letzte Stand sichtbar.
- Die App ist dadurch **nur lesend**: Bearbeiten, Anlegen, Löschen, Foto-Zuordnung und Wischen-zum-Löschen sind entfernt (kein Schreib-Endpunkt vorhanden). Einträge und Sets haben Nur-Lesen-Ansichten (`Detail`, `Collection`).
- Felder wie in der Server-Tabelle: Einträge `_id, set_id, name, image, own, farbe, cap, pin, datum`; Sets `_id, name, image, anz_items, own, tags, datum`. `farbe` ist wieder da. `cap` wird als `sc`/`bc`/`gc` = Silber/Schwarz/Gold angezeigt (Annahme), andere Werte roh. Numerische `tags` der Sets werden nicht angezeigt.
- **Bilder** werden von `RemoteImages.BASE` (`https://pfaucms.bplaced.net/_app/clipperdbx/img/sets|items/<image>.png`) geladen und im Cache-Ordner gespeichert.
- Die lokale Datenbank wird bei diesem Update verworfen und neu vom Server gefüllt. Berechtigung `INTERNET` ergänzt.
- FAB heißt "Prüfen" und öffnet direkt "Clipper prüfen". Die Hero-Karte hat Aktualisieren und CSV-Export.
- "Clipper prüfen" vergleicht mit den Server-Bildern der Einträge (transparente PNGs auf Weiß, nur bunte Pixel im Farbvergleich) und unterscheidet "eingetragen, aber nicht im Besitz".

### Hinzugefügt
- **Clipper prüfen** (FAB-Menü): Foto aufnehmen oder vom Gerät laden, die App vergleicht es lokal mit den Fotos der Sammlung (Farbverteilung + grobe Struktur, kein Online-Dienst) und sagt "Wahrscheinlich schon in der Sammlung", "Ähnliche Einträge gefunden" oder "Nicht in der Sammlung". Treffer (max. 3) mit Ähnlichkeit in % sind antippbar; bei "nicht vorhanden" kann das Foto direkt als neuer Eintrag übernommen werden. Schwellen: `Check.STRONG` / `Check.WEAK`.

### Entfernt
- **Barcode-Funktion komplett**: Scanner (CameraX/ML Kit), Strichcode-Felder in Feuerzeug und Collection, Duplikat-Dialoge, Suche und CSV-Spalte nach Barcode. Der FAB heißt jetzt "Neues Feuerzeug" und öffnet direkt das Formular; freie Slots in einer Collection tun dasselbe.
- Menüeintrag "Feuerzeug ohne Scan hinzufügen" (überflüssig).
- Die Spalte `barcode` bleibt als Altbestand in der Datenbank (keine Migration nötig, vorhandene Werte gehen nicht verloren), wird aber nicht mehr gelesen oder geschrieben. Die Kamera-Berechtigung bleibt für Fotos.

### Geändert
- Suchleiste sitzt jetzt in der Hero-Karte unter der Statistik; der Tab "Feuerzeuge" heißt "Einzelne".
- App-Titel entfernt; das Menü (CSV-Export) sitzt oben rechts in der Hero-Karte. Abstand zwischen Statistik und Suchleiste verkleinert.
- FAB "Neu" öffnet ein Menü mit "Neues Clipper" und "Neue Collection" (unabhängig vom Tab); "Neue Collection" ist deshalb nicht mehr im Menü.
- **Design eckiger**: alle Ecken 0 dp (Karten, Hero, Fotos, Slots, Eingabefelder, Buttons, Chips, FAB, Dialoge, Fortschrittsbalken), App-Icon quadratisch.

## [1.1.0] – 2026-11-11

### Geändert
- **Datenbank-Felder umgestellt** (DB-Version 2, automatische Migration von Version 1):
  - Feuerzeuge: `_id, set_id, name, image, own, tags, cap, redpin, datum` (+ `barcode` als Zusatzfeld für den Scan).
  - Collections: `_id, name, image, anz_items, own, tags, datum` (+ `barcode` als Zusatzfeld für den Scan).
- `own` = Besitze ich (Schalter), `redpin` = roter Pin vorhanden (Schalter), `cap` = Kappe (Schwarz / Silber / Gold / keine Angabe, gespeichert als `black`/`silver`/`gold`), `tags` = Freitext mit Komma.
- Formular, Listen, Suche (Name, Tags, Barcode, Collection-Name) und CSV-Export auf die neuen Felder umgebaut. Die Statistik zeigt jetzt Anzahl im Besitz, Feuerzeuge mit rotem Pin und Einträge nicht im Besitz.
- Duplikat-Dialog ohne "+1 Stück" (die Menge gibt es nicht mehr).

### Entfernt
- Felder Marke, Modell, Farbe, Herkunft, Zustand, Stückzahl, Notiz, Barcode-Format sowie Marke und Notiz bei Collections.
- Bei der Migration bleiben id, Collection-Zuordnung, Foto, Datum und Barcode erhalten; `name` wird aus "Marke Modell" gebildet. Alles andere geht verloren.

## [1.0.0] – 2026-11-09

### Hinzugefügt
- **Fotos** für Feuerzeuge und Collections: aufnehmen oder aus der Galerie wählen, ersetzen, entfernen.
  - Bilder werden auf max. 1280 px verkleinert, nach EXIF gedreht und als JPEG (Qualität 85) im privaten App-Ordner gespeichert. In der Datenbank steht nur der Dateiname.
  - Miniaturen in den Listen werden im Hintergrund geladen und gecacht.
  - Verwaiste Fotodateien werden beim Start aufgeräumt (nur Dateien älter als 24 h).
- **Collections** (Sets, z. B. 4er oder 8er):
  - Eigener Tab mit Name, Marke/Serie, Foto, Notiz und Set-Größe (Schnellwahl 4er/8er oder frei von 1 bis 99).
  - Optionaler Packungs-Strichcode, per Kamera einlesbar. Beim Scannen eines solchen Codes öffnet sich direkt die Collection.
  - Slot-Raster pro Collection: belegte Slots zeigen das Foto des Feuerzeugs, freie Slots starten per Tipp den Scanner.
  - Fortschrittsbalken und Zähler ("5/8"); vollständige Collections werden grün markiert.
  - Zuordnung eines Feuerzeugs über ein Dropdown im Formular oder direkt aus dem Slot-Raster.
  - Statistik im Hero-Bereich: Anzahl Collections, davon komplett, und zugeordnete Feuerzeuge.
- Suche berücksichtigt jetzt auch den Collection-Namen.
- CSV-Export enthält eine Spalte **Collection**.
- Dunkelmodus (folgt der Systemeinstellung).

### Geändert
- **Paketname** von `de.pfau.feuerzeuge` auf `de.patri.ck.zuendr`. Android behandelt das als neue App; Daten der Vorversion werden nicht übernommen.
- **Design** komplett auf modernes Pink umgestellt: Blush-Hintergrund, stark gerundete Karten, Hero-Karte mit Pink-Verlauf, Pillen-Suchfeld, pinkes FAB, neues App-Icon.
- Dialog bei einem bereits bekannten Strichcode bietet jetzt zusätzlich **Neu anlegen** (gleicher Code, anderes Motiv, typisch bei Sets mit gemeinsamem Packungs-Code) neben "+1 Stück" und "Bearbeiten".
- Beim Wischen-zum-Löschen wird das Foto erst gelöscht, wenn "Rückgängig" nicht gedrückt wurde.
- Das Feuerzeug-Formular lässt sich auch nur mit Foto speichern.
- Das Formular behält Foto, Stückzahl und Collection-Auswahl beim Drehen des Geräts.
- Datenbank neu aufgebaut (`zuendr.db`) mit Tabelle `collections` sowie den Spalten `photo` und `collection_id` bei den Feuerzeugen.

### Hinweise
- `buildToolsVersion "34.0.0"` ist in `app/build.gradle` fest eingetragen (Code On the Go sucht sonst `build-tools/36.0.0`, das dort nicht installiert ist).
- Noch **nicht auf einem Gerät getestet**; der Projektstand wurde nur statisch geprüft (XML, Ressourcen-Referenzen, Java-Syntax).
- Build-Versionen an Code On the Go angepasst: Android-Gradle-Plugin 9.3.1, Gradle 9.6.1 (statt AGP 8.5.2 / Gradle 8.7). Mit AGP 9 ungetestet, die Gruppe `android { ... }` nutzt noch die klassische Schreibweise.
- Die `gradle-wrapper.jar` liegt nicht bei. Falls Android Studio Gradle 9.6.1 nicht selbst lädt: `gradle wrapper` im Projektordner ausführen.
- Wird die Kamera-App beim Foto-Aufnehmen vom System beendet (wenig Speicher), geht diese eine Aufnahme verloren.
- Excel wandelt lange Barcodes beim CSV-Import evtl. in wissenschaftliche Notation um; die Spalte beim Import als Text einlesen.

## [0.1.0] – 2026-11-09 (Prototyp, Paket `de.pfau.feuerzeuge`)

### Hinzugefügt
- Barcode-Scanner (CameraX + ML Kit, offline) mit Doppelbestätigung über zwei Frames, Taschenlampe und "Ohne Code".
- Erfassung mit Marke (Autovervollständigung), Modell/Motiv, Farbe, Herkunft, Zustand, Stückzahl und Notiz in SQLite.
- Duplikat-Erkennung per Strichcode mit "+1 Stück".
- Liste mit Freitextsuche, Statistik und Wischen zum Löschen mit "Rückgängig".
- CSV-Export (UTF-8 mit BOM, Semikolon-getrennt) über das Teilen-Menü.

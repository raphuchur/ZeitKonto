# Changelog

Alle wesentlichen Änderungen an **ZeitKonto** werden in dieser Datei dokumentiert.

Das Format basiert auf [Keep a Changelog](https://keepachangelog.com/de/1.1.0/) und das Projekt folgt [Semantic Versioning](https://semver.org/lang/de/).

## [Unreleased]

## [2.6.0] - 2026-12-12

### Hinzugefügt
- **Sicherheitsabfrage bei negativem SD-Guthaben:** Reicht das aktuelle Zeitguthaben für eine SD-Buchung nicht aus, fragt ZeitKonto vor dem Abbuchen (und beim Bearbeiten) nach, ob du wirklich fortfahren möchtest – inklusive direktem Hinweis auf das resultierende negative Guthaben.

## [2.5.0] - 2026-12-05

### Hinzugefügt
- **Benutzerdefinierter SD- & Pausenabzug:** Unter *Einstellungen → Standardwerte & Darstellung* lassen sich nun beliebige eigene Werte für den Standard-SD-Abzug (Stunden & Minuten) sowie den Standard-Pausenabzug (0–240 Minuten) festlegen.
- **Schalter für Stempeluhr-Benachrichtigung:** Die Statusleisten-Benachrichtigung der Stempeluhr lässt sich jetzt direkt in den Einstellungen ein- und ausschalten.

### Geändert
- **Standard-SD-Auswahl aufgeräumt:** Die Vorauswahl `7,7 h` wurde entfernt und durch die flexible Option *Benutzerdefiniert* ersetzt.

## [2.4.0] - 2026-12-05

### Geändert
- **Release v2.4.0:** Enthält das automatische Ausstempeln nach 10:45 Std. inkl. Abfrage zur tatsächlichen Arbeitszeit, die konfigurierbare Update-Abfragehäufigkeit (Standard 24 Std., z. B. auch 5 Min.), die Anzeige voller Arbeitstage im Zusatzzeit-Guthaben sowie die dynamische Amber-Hervorhebung für *SD buchen* ab 1 vollem Arbeitstag.

## [2.3.1] - 2026-12-05

### Geändert
- **Volle Arbeitstage im Zusatzzeit-Guthaben:** Die Guthaben-Karte zeigt nun zusätzlich die vollen Arbeitstage entsprechend der eingestellten SD-Zeit an (z. B. bei 7,5 h SD: 6 h → `0 Tage`, 9 h → `1 Tag`).
- **Kontextabhängige Farbe für „SD buchen“:** Die Karte *SD buchen* nutzt standardmäßig dieselbe Farbgebung wie *Manuell erfassen* und hebt sich erst dann in Amber hervor, wenn mindestens 1 voller Arbeitstag Zusatzzeit-Guthaben vorhanden ist.

## [2.3.0] - 2026-12-05

### Hinzugefügt
- **Automatisches Ausstempeln nach 10:45 Std.:** Aktive Stempelsitzungen werden nach maximal **10 Stunden Arbeitszeit inkl. 45 Minuten Pause (10:45 Std.)** automatisch beendet (auch im Hintergrund) und informieren per Benachrichtigung. Beim nächsten Öffnen der App fragt ZeitKonto direkt nach der tatsächlichen Arbeitszeit – diese lässt sich sofort anpassen, unverändert übernehmen oder verwerfen.
- **Konfigurierbare Update-Abfragehäufigkeit:** Unter *Einstellungen → App-Updates & Changelog* lässt sich das Prüfintervall nun frei einstellen (**Standard: 24 Stunden**, Schnellauswahl inkl. **5 Min.**, **15 Min.**, **1 Std.**, **6 Std.**, **24 Std.** sowie eigenes Minuten-Intervall).

## [2.2.0] - 2026-12-05

### Hinzugefügt
- **Automatische gesetzliche Mindestpause (ArbZG § 4):** Der Standard-Pausenabzug richtet sich nun automatisch nach der erfassten Arbeitszeit (**bis 6 Std.: 0 Min.**, **über 6 bis 9 Std.: 30 Min.**, **über 9 Std.: 45 Min.**) – sowohl beim *Ausstempeln* als auch bei *manuellen Einträgen* und aktualisiert sich dynamisch bei Zeitänderungen. Die Pause bleibt jederzeit per Tipp oder Freitext manuell überschreibbar und lässt sich unter *Einstellungen → Standardwerte & Darstellung* auch auf einen festen Minutenwert umstellen.

## [2.1.1] - 2026-12-05

### Geändert
- **Neues App-Symbol:** ZeitKonto nutzt nun ein modernes, blaues **Stempeluhr**-Symbol (adaptives Launcher-Icon inklusive runder und hochauflösender Varianten für alle Bildschirmgrößen).

## [2.1.0] - 2026-12-05

### Hinzugefügt
- **Anleitung & README in „Über ZeitKonto“:** Unter *Einstellungen → Über ZeitKonto* stehen nun eine strukturierte **Anleitung & Nutzung** zu allen App-Funktionen (Stempeluhr, Benachrichtigung, Homescreen-Widget, SD-Buchung, PDF-Berichte, GFS-Backup & Updates) sowie die formatierte **README** direkt offline in der App zur Verfügung.

## [2.0.1] - 2026-12-05

### Hinzugefügt
- **GitHub-Repository-Link in „Über ZeitKonto“:** Neuer ausklappbarer Bereich *Über ZeitKonto* in den Einstellungen mit installierter Versionsnummer und direkter Verlinkung zum GitHub-Repository (`github.com/raphuchur/ZeitKonto`).

### Geändert
- **Aufgeräumtere Oberfläche & PDF-Kopfzeile:** Das „100 % lokal“-Banner in den Einstellungen, die Unterzeile „Rein lokale Zeiterfassung“ im PDF-Kopf sowie nicht funktionale Hinweistexte wurden entfernt.

## [2.0.0] - 2026-12-05

### Hinzugefügt
- **Laufende Stempeluhr-Benachrichtigung:** Solange du eingestempelt bist, zeigt eine stille Statusleisten-Benachrichtigung deine **Startzeit** (*Seit HH:mm Uhr*), eine nativ mitlaufende **Live-Stoppuhr** sowie einen **Ausstempeln**-Button, der ZeitKonto direkt mit dem bekannten Dialog *Ausstempeln abschließen* öffnet.
- **Adaptives Homescreen-Widget:** Neues größenadaptives Widget (Kompakt, Mittel, Groß) für Hell- und Dunkelmodus mit **laufender Zeit**, aktuellem **Zusatzzeit-Guthaben** und direktem Stempel-Button – **Einstempeln** startet lautlos direkt am Homescreen, **Ausstempeln** öffnet unmittelbar den gewohnten Abschluss-Dialog in der App.
- **Automatische Wiederherstellung nach Neustart:** Aktive Stempelsitzungen stellen Benachrichtigung und Homescreen-Widget nach einem Geräte-Neustart oder App-Update automatisch wieder her.
- **Benachrichtigungsstatus in den Einstellungen:** Unter *Einstellungen → Standardwerte & Darstellung* lässt sich der Status der Stempeluhr-Benachrichtigung prüfen und bei Bedarf direkt freigeben.

## [1.4.1] - 2026-12-05

### Hinzugefügt
- **PDF direkt in der App ansehen:** Im Reiter *Berichte* steht nun zusätzlich zu *PDF speichern* und *PDF teilen* die Option **PDF ansehen** bereit – inklusive mehrseitiger In-App-Vorschau, Zoom-Steuerung sowie Schnellzugriff zum Öffnen in einer externen PDF-App, Speichern oder Teilen.

## [1.4.0] - 2026-12-05

### Hinzugefügt
- **Jährlicher & Gesamt-PDF-Export:** Im Reiter *Berichte* lässt sich nun per Auswahl zwischen **Monat**, **Jahr** und **Gesamt** wechseln – inklusive passender Auswertung und mehrseitigem A4-PDF-Export zum Speichern oder Teilen.
- **Optionale PDF-Kopfzeile (Name, Unternehmen, Abteilung):** Ausgefüllte Angaben werden übersichtlich als Kopfbereich auf jeder exportierten PDF-Datei angezeigt; unausgefüllte Felder bleiben vollständig ausgeblendet.
- **Neuer Bereich „Profil & PDF-Angaben“ in den Einstellungen:** Name, Unternehmen und Abteilung lassen sich jederzeit freiwillig hinterlegen, ändern oder leeren und werden auch im lokalen JSON-Backup mitgesichert.
- **Einmalige optionale Abfrage beim App-Start:** Beim nächsten Start fragt ein überspringbarer Dialog einmalig nach den optionalen PDF-Angaben – ohne Zwang zur Eingabe.

## [1.3.2] - 2026-12-05

### Geändert
- **Aufgeräumter Reiter „Einstellungen“:** Der vierte Navigationsreiter heißt nun *Einstellungen* (mit Zahnrad-Symbol) und bündelt *Datensicherung*, *Standardwerte & Darstellung* sowie *App-Updates & Changelog* übersichtlich in ausklappbaren Bereichen mit kompakter Statusvorschau.
- **Kein überflüssiger Backup-Hinweis beim Update:** Ist das automatische lokale Backup aktiv und freigegeben, blendet der Update-Dialog den manuellen Backup-Tipp automatisch aus.

## [1.3.1] - 2026-12-05

### Hinzugefügt
- **Ein- & Ausstempelzeit beim Ausstempeln bearbeitbar:** Im Dialog *Ausstempeln abschließen* lassen sich Einstempel- und Ausstempelzeit direkt per Uhrzeit-Auswahl korrigieren (z. B. wenn das Ausstempeln vergessen wurde); die Arbeitsdauer wird automatisch synchronisiert.

## [1.3.0] - 2026-12-05

### Hinzugefügt
- **GFS-Backup-Retention (Grandfather-Father-Son):** Das automatische lokale JSON-Backup nutzt nun eine mehrstufige Aufbewahrungsstrategie nach dem Union-Prinzip und behält die **5 neuesten Änderungen**, **7 tägliche**, **4 wöchentliche** (ISO-Kalenderwochen) und **12 monatliche** Sicherungen (Zeitstempel werden stabil aus dem Dateinamen gelesen).
- **Formatiertes Multi-Version-Changelog:** Steht ein App-Update an, zeigt der Update-Dialog nun alle übersprungenen Versionen seit der installierten Version sauber formatiert mit Kategorie-Badges (`Hinzugefügt`, `Geändert`, `Behoben`) und Stichpunkten an.
- **Versionsverlauf in den Einstellungen:** Über den neuen Button *Changelog* unter *Sicherung & Einstellungen → App-Updates* lässt sich das vollständige Release-Changelog jederzeit online abrufen – inklusive lokal eingebettetem Offline-Fallback.

### Geändert
- **Zeitnahe APK- & Cache-Bereinigung:** Heruntergeladene Update-APKs werden sofort gelöscht, sobald ein Download abgebrochen, der Update-Dialog ohne Installation geschlossen oder die App neu gestartet wird; zusätzlich werden veraltete temporäre PDF-/Backup-Share-Dateien (> 24 Std.) automatisch bereinigt.

## [1.2.0] - 2026-12-05

### Hinzugefügt
- **Automatisches lokales JSON-Backup:** Einmalige Auswahl eines lokalen Zielordners über Androids Storage Access Framework (ohne breite Speicherberechtigungen und ohne Cloud-Anbindung).
- **Auslöser nach jeder Änderung & täglich:** Sichert automatisch nach jeder neuen, geänderten oder gelöschten Buchung (kurz entprellt) sowie zusätzlich einmal täglich beim App-Start.
- **Automatische 7-Dateien-Rotation:** Behält stets die 7 neuesten `ZeitKonto_AutoBackup_*.json`-Dateien im gewählten Ordner und bereinigt ältere Auto-Backups erst nach erfolgreichem Schreiben der neuen Sicherung; fremde Dateien bleiben unberührt.
- **Auto-Backup-Statuskarte:** Ein-/Aus-Schalter, Ordneranzeige, Zeitstempel, Zähler (`X / 7`), Sofort-Sichern-Button und klare Wiederherstellung bei entzogener Ordner-Freigabe.

### Geändert
- **Kein Android-System-Backup:** `android:allowBackup` wurde deaktiviert, da Androids Cloud-Gerätesicherung bei Sideload-APKs außerhalb des Play Stores nicht zuverlässig wiederherstellt; die Datensicherung erfolgt vollständig transparent und lokal per JSON.

## [1.1.0] - 2026-12-05

### Hinzugefügt
- **In-App Auto-Update über GitHub Releases:** Automatische Prüfung auf neue Releases von `raphuchur/ZeitKonto` maximal einmal täglich beim App-Start sowie jederzeit manuell unter *Sicherung & Einstellungen*.
- **Startseiten-Banner & Update-Dialog:** Dezentes, ausblendbares Update-Banner auf der Startseite und detaillierter Update-Dialog mit Versionsvergleich, Changelog-Notizen, APK-Dateigröße und direktem JSON-Backup-Tipp vor dem Update.
- **Direkter APK-Download & System-Installation:** Streaming-Download der signierten Release-APK mit Fortschrittsanzeige und Abbruch-Option direkt im privaten App-Cache sowie Übergabe an den nativen Android-Installer (inkl. geführtem Hinweis zur einmaligen Installationsfreigabe).

## [1.0.1] - 2026-12-05

### Hinzugefügt
- **Automatische GitHub-Release-Seite:** Bei jedem Push auf `main` wird automatisch die aktuelle signierte Release-APK (`ZeitKonto-vX.Y.Z.apk`) samt Changelog-Notizen als neuestes Release veröffentlicht.
- **Signatur-Verifikation vor Veröffentlichung:** Jede erzeugte Release-APK wird vor dem Upload per `apksigner verify` geprüft und gegen Debug-Zertifikate abgesichert.
- **Kurzanleitung in der README:** Kompakte Anleitung zum Installieren, verlustfreien Aktualisieren und Veröffentlichen neuer Versionen ergänzt.

### Geändert
- **Ausschließlich signierte Release-APKs:** Debug-APKs werden nicht mehr gebaut, hochgeladen oder auf der Release-Seite veröffentlicht, damit direkte Updates auf dem Smartphone ohne Datenverlust gewährleistet sind.
- **Monoton steigender `versionCode`:** Der Android-`versionCode` steigt bei jedem Release-Build automatisch an, sodass Updates direkt über bestehende Installationen möglich sind.
- **CI-Laufzeit auf JDK 21 aktualisiert:** GitHub Actions nutzt nun Temurin JDK 21 (`actions/setup-java@v5`), sodass Robolectric-Tests für Android SDK 36 stabil durchlaufen.

### Behoben
- **GitHub-Actions-Secrets & Keystore-Signierung:** Ungültigen `secrets`-Ausdruck im Workflow behoben, Secret-Namen (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) abgestimmt sowie tolerante Alias-Auflösung und Base64-Bereinigung ergänzt.

## [1.0.0] - 2026-12-05

### Hinzugefügt
- **Live-Stempeluhr:** Ein- und Ausstempeln mit lokal persistierter Sitzung, laufendem Timer, Pausenabzug und Notizfeld.
- **Zusatzzeit-Guthaben:** Live-Berechnung des gesamten Zusatzzeit-Saldos und des aktuellen Monatssaldos auf dem Startbildschirm.
- **Manuelle Zeiteinträge:** Eingabe über Stunden/Minuten oder Start-/Endzeit, anpassbarer Pausenabzug sowie Notizen; nachträgliches Bearbeiten und Löschen aller Einträge.
- **SD buchen:** Dedizierte Buchungsfunktion mit Standardabzug von 7,5 Stunden (frei anpassbar) und direkter Saldo-Vorschau.
- **Monatsübersicht & PDF-Export:** Monatswechsel, Kennzahlen (Arbeitszeit, SD gebucht, Monatssaldo, Gesamtsaldo) sowie mehrseitiger A4-PDF-Export zum Speichern und Teilen.
- **Rein lokale Datenhaltung & JSON-Backup:** Speicherung per Room (SQLite) und DataStore ohne Cloud/Login; JSON-Export und -Import (Zusammenführen oder Vollständig ersetzen) für Datensicherung und Gerätewechsel.
- **Design & Einstellungen:** Modernes Schieferblau-Theme (System/Hell/Dunkel), konfigurierbarer Standard-SD-Abzug und Standard-Pausenabzug sowie eigenes adaptives App-Icon.
- **GitHub CI & Release-Automatisierung:** GitHub-Actions-Workflow für automatische Builds, Unit-Tests, SemVer-Versionierung und GitHub-Release-Seiten mit APK-Download.

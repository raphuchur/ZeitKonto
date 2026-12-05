# ZeitKonto

> **Hinweis – Privates KI-Projekt**
>
> Bei **ZeitKonto** handelt es sich um ein **rein privates, mit KI erstelltes Projekt** für den persönlichen Gebrauch. Die App erhebt keinen Anspruch auf Vollständigkeit, rechtliche Verbindlichkeit im Sinne einer offiziellen Arbeitszeiterfassung oder professionellen Support. Die Nutzung erfolgt eigenverantwortlich.

**ZeitKonto** ist eine moderne, vollständig lokal arbeitende Android-App zur Erfassung von zusätzlicher Arbeitszeit im Homeoffice und unterwegs – ergänzend zur regulären Firmen-Zeiterfassung.

---

## Download, Installation & Update

Die jeweils neueste APK-Version steht auf der **[GitHub-Release-Seite (Latest)](https://github.com/raphuchur/ZeitKonto/releases/latest)** zum Download bereit.

### Kurzanleitung
1. Öffne die **[GitHub-Release-Seite](https://github.com/raphuchur/ZeitKonto/releases/latest)** und lade unter **Assets** die Datei `ZeitKonto-vX.Y.Z.apk` herunter.
2. Tippe auf deinem Android-Gerät auf die heruntergeladene Datei und erlaube bei der Erstinstallation einmalig die Installation aus dieser Quelle.
3. **Aktualisieren ohne Datenverlust:** **ZeitKonto** prüft auf Wunsch täglich beim App-Start oder manuell unter *Einstellungen → App-Updates* auf neue Versionen, zeigt die Änderungen im Changelog an und lädt das Update direkt in der App herunter. Alternativ kann jede neue Version auch einfach über die bestehende App installiert werden – alle lokalen Arbeitszeiten und SD-Buchungen bleiben dabei erhalten.

---

## Funktionsumfang

- **Live-Stempeluhr & Status-Benachrichtigung:** Jederzeit ein- und ausstempeln mit sekundengenauer Stoppuhr. Während du eingestempelt bist, zeigt eine stille Benachrichtigung in der Android-Statusleiste Startzeit, laufende Stoppuhr und eine direkte **Ausstempeln**-Aktion – auch nach einem App- oder Geräte-Neustart.
- **Adaptives Homescreen-Widget:** Direkt vom Startbildschirm ein- und ausstempeln – je nach gewählter Widget-Größe mit laufender Stoppuhr und aktuellem Zusatzzeit-Guthaben. Einstempeln startet lautlos am Homescreen, Ausstempeln öffnet direkt den gewohnten Abschluss-Dialog.
- **Zusatzzeit-Guthaben:** Übersichtliche Live-Berechnung aller geleisteten Zusatzstunden abzüglich gebuchter SD-Zeiten.
- **Manuelle Zeiteinträge:** Schnelle Eingabe über **Stunden & Minuten** oder **Start- & Endzeit** mit **anpassbarem Pausenabzug** und **Notiz**.
- **SD buchen:** Eigene Buchungsaktion zum Abziehen von Überstunden (standardmäßig **7,5 Stunden**, frei anpassbar) inklusive direkter Saldo-Vorschau.
- **Berichte & A4-PDF-Export (Monat, Jahr & Gesamt):** Auswertung nach **Monat**, **Jahr** oder **Gesamtzeitraum** mit Einzelliste aller Arbeitszeiten und SD-Buchungen, Perioden- und Gesamtsaldo – direkt in der App als mehrseitiges A4-PDF (optional mit **Name, Unternehmen und Abteilung** im Kopf) ansehbar, speicherbar oder teilbar.
- **100 % Lokal & Automatisches GFS-Backup:** Alle Zeitdaten bleiben ausschließlich auf dem eigenen Gerät (keine Cloud, kein Login). Optional sichert die App nach jeder Änderung sowie täglich automatisch als JSON in einen selbst gewählten lokalen Ordner mit **GFS-Aufbewahrung** (**5 aktuell · 7 täglich · 4 wöchentlich · 12 monatlich**). Zusätzlich stehen manueller JSON-Export und -Import (*Zusammenführen* oder *Vollständig ersetzen*) für Gerätewechsel bereit.
- **In-App Auto-Update & Changelog:** Dezentes Update-Banner auf der Startseite, formatiertes Changelog aller neuen Versionen, jederzeit abrufbarer Versionsverlauf in den Einstellungen (auch offline) und automatische Bereinigung nicht mehr benötigter Update-Dateien.
- **Modernes Design:** Material Design 3 in Schieferblau mit Hell-, Dunkel- und Systemmodus.

---

## Kurzer technischer Hintergrund

- **Plattform & Oberfläche:** Native Android-App entwickelt mit **Kotlin**, **Jetpack Compose** und **Material Design 3**.
- **Datenhaltung & Datenschutz:** Reine Offline-Architektur auf Basis von **Room (SQLite)** und **DataStore** – keine Server, kein Tracking, keine Nutzerkonten.
- **Dateien & Exporte:** Versionierte **JSON-Backups** und direkt auf dem Gerät erzeugte **A4-PDFs** über das Android **Storage Access Framework** ohne breite Speicherberechtigungen.
- **Änderungshistorie:** Alle Versionsänderungen sind im [Changelog](https://github.com/raphuchur/ZeitKonto/blob/main/CHANGELOG.md) dokumentiert.

---

## Lizenz

Privates Projekt unter der [MIT-Lizenz](https://github.com/raphuchur/ZeitKonto/blob/main/LICENSE).

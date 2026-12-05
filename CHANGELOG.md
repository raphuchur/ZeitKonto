# Changelog

Alle wesentlichen Änderungen an **ZeitKonto** werden in dieser Datei dokumentiert.

Das Format basiert auf [Keep a Changelog](https://keepachangelog.com/de/1.1.0/) und das Projekt folgt [Semantic Versioning](https://semver.org/lang/de/).

## [Unreleased]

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

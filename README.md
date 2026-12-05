# ZeitKonto

> **Hinweis – Privates KI-Projekt**
>
> Bei **ZeitKonto** handelt es sich um ein **rein privates, mit KI erstelltes Projekt** für den persönlichen Gebrauch. Die App erhebt keinen Anspruch auf Vollständigkeit, rechtliche Verbindlichkeit im Sinne einer offiziellen Arbeitszeiterfassung oder professionellen Support. Die Nutzung erfolgt eigenverantwortlich.

**ZeitKonto** ist eine moderne, vollständig lokal arbeitende Android-App (Kotlin & Jetpack Compose) zur Erfassung von zusätzlicher Arbeitszeit im Homeoffice und unterwegs – ergänzend zur regulären Firmen-Stechuhr.

---

## Download, Installation & Update (GitHub Releases)

Die jeweils neueste **signierte Release-APK** steht direkt auf der **[GitHub-Release-Seite (Latest)](https://github.com/raphuchur/ZeitKonto/releases/latest)** zum Download bereit.

### Kurzanleitung
1. Öffne die **[GitHub-Release-Seite](https://github.com/raphuchur/ZeitKonto/releases/latest)** und lade unter **Assets** die signierte Datei `ZeitKonto-vX.Y.Z.apk` herunter.
2. Tippe auf deinem Android-Gerät auf die heruntergeladene APK-Datei und erlaube bei der Erstinstallation die Installation aus dieser Quelle.
3. **Verlustfreies Update (manuell oder direkt in der App):** Ab Version `1.1.0` prüft **ZeitKonto** täglich beim App-Start sowie auf Wunsch manuell unter *Sicherung → App-Updates* automatisch auf neue GitHub-Releases, lädt die signierte APK direkt in der App herunter und bietet sie zur Installation an. Alternativ kannst du die aktuelle `ZeitKonto-vX.Y.Z.apk` jederzeit von der Release-Seite laden und über die bestehende App installieren – alle lokalen Arbeitszeiten und SD-Buchungen bleiben dabei erhalten. *(Tipp: Vor größeren Updates kannst du direkt im Update-Dialog ein JSON-Backup exportieren.)*

---

## Funktionsumfang

- **Live-Stempeluhr:** Jederzeit ein- und ausstempeln mit sekundengenauer Stoppuhr. Die laufende Sitzung wird lokal gespeichert und überlebt App- und Geräte-Neustarts.
- **Zusatzzeit-Guthaben:** Automatische Summierung aller geleisteten Zusatzstunden abzüglich gebuchter SD-Zeiten.
- **Manuelle Zeiteinträge:** Erfassung über **Stunden & Minuten** oder **Start- & Endzeit**, inklusive **anpassbarem Pausenabzug** und **Notiz**.
- **SD buchen:** Eigene Buchungsaktion zum Abziehen von Überstunden beim Übertrag in die Firmen-Zeiterfassung – standardmäßig **7,5 Stunden**, jederzeit frei anpassbar.
- **Monatliche Übersicht & A4-PDF-Export:** Monatsweise Auswertung mit Einzelliste aller Arbeitszeiten, allen SD-Buchungen, Monatssaldo sowie Gesamtsaldo. Direkt als A4-PDF speicherbar oder teilbar (ohne Speicherberechtigungen).
- **100 % Lokal & Automatisches JSON-Backup (Export / Import):** Keine Cloud, kein Login, keine Server für deine Zeitdaten. Optionales **automatisches lokales Ordner-Backup** (nach jeder Änderung & täglich, Rotation der letzten 7 Sicherungen via Android Storage Access Framework) sowie manueller JSON-Export und -Import (*Zusammenführen* oder *Vollständig ersetzen*) für Gerätewechsel.
- **In-App Auto-Update:** Tägliche (abschaltbare) und manuelle Prüfung auf neue signierte GitHub-Releases von `raphuchur/ZeitKonto` mit Startseiten-Banner, Changelog-Vorschau, Download-Fortschritt und direktem Start des Android-Installers.
- **Modernes Design:** Material Design 3 in Schieferblau mit Hell-, Dunkel- und Systemmodus.

---

## Neue Version veröffentlichen (Automatisches Release)

Das Projekt nutzt **Semantic Versioning** (`MAJOR.MINOR.PATCH`) und pflegt alle Änderungen im [Changelog](CHANGELOG.md).

1. Trage deine Änderungen oben in `CHANGELOG.md` unter einer neuen Versionsüberschrift ein (z. B. `## [1.0.2] - YYYY-MM-DD`).
2. Committe und pushe auf den Branch `main`:

```bash
git add CHANGELOG.md
git commit -m "chore: release v1.0.2"
git push origin main
```

3. Der GitHub-Actions-Workflow (`.github/workflows/android-release.yml`) läuft automatisch an:
   - führt alle Unit- und Robolectric-Tests auf JDK 21 aus,
   - liest die aktuelle Version und die Release-Notes aus `CHANGELOG.md` aus,
   - baut und signiert **ausschließlich** die Release-APK (`ZeitKonto-vX.Y.Z.apk`) mit einem automatisch erhöhten `versionCode`,
   - prüft die APK-Signatur (`apksigner verify`) und verhindert jede Debug-APK-Veröffentlichung,
   - veröffentlicht bzw. aktualisiert automatisch die **[GitHub-Release-Seite](https://github.com/raphuchur/ZeitKonto/releases/latest)** als *Latest*.

> **Erforderliche Repository-Secrets für signierte Releases:**
> Unter *Settings → Secrets and variables → Actions* müssen `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` (tolerant abgeglichen / automatisch erkannt) und `KEY_PASSWORD` hinterlegt sein. Fehlen diese Secrets bei einem Release-Lauf, bricht der Workflow bewusst ab, damit niemals eine inkompatible Debug-APK veröffentlicht wird.

---

## Technologie-Stack

- **Sprache & UI:** Kotlin, Jetpack Compose, Material Design 3
- **Lokale Persistenz:** Room (SQLite) & Jetpack DataStore Preferences
- **Backup-Format:** Versioniertes JSON (`schemaVersion = 1`) via Moshi
- **PDF-Erzeugung:** Natives Android `PdfDocument` (A4, mehrseitig)
- **Dateizugriff:** Android Storage Access Framework (`CreateDocument` / `OpenDocument`) & `FileProvider` (keine kritischen Speicherberechtigungen)

---

## Lokaler Build & Tests

Voraussetzungen: JDK 21+ und Android SDK (API 36).

```bash
# Unit-Tests ausführen
gradle :app:testDebugUnitTest

# Signierte Release-APK lokal bauen
gradle :app:assembleRelease -PversionName=1.0.1 -PversionCode=10001001
```

---

## Lizenz

Privates Projekt unter der [MIT-Lizenz](LICENSE).

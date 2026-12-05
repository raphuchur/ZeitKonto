# ZeitKonto

> **Hinweis – Privates KI-Projekt**
>
> Bei **ZeitKonto** handelt es sich um ein **rein privates, mit KI erstelltes Projekt** für den persönlichen Gebrauch. Die App erhebt keinen Anspruch auf Vollständigkeit, rechtliche Verbindlichkeit im Sinne einer offiziellen Arbeitszeiterfassung oder professionellen Support. Die Nutzung erfolgt eigenverantwortlich.

**ZeitKonto** ist eine moderne, vollständig lokal arbeitende Android-App (Kotlin & Jetpack Compose) zur Erfassung von zusätzlicher Arbeitszeit im Homeoffice und unterwegs – ergänzend zur regulären Firmen-Stechuhr.

---

## Funktionsumfang

- **Live-Stempeluhr:** Jederzeit ein- und ausstempeln mit sekundengenauer Stoppuhr. Die laufende Sitzung wird lokal gespeichert und überlebt App- und Geräte-Neustarts.
- **Zusatzzeit-Guthaben:** Automatische Summierung aller geleisteten Zusatzstunden abzüglich gebuchter SD-Zeiten.
- **Manuelle Zeiteinträge:** Erfassung über **Stunden & Minuten** oder **Start- & Endzeit**, inklusive **anpassbarem Pausenabzug** und **Notiz**.
- **SD buchen:** Eigene Buchungsaktion zum Abziehen von Überstunden beim Übertrag in die Firmen-Zeiterfassung – standardmäßig **7,5 Stunden**, jederzeit frei anpassbar.
- **Monatliche Übersicht & A4-PDF-Export:** Monatsweise Auswertung mit Einzelliste aller Arbeitszeiten, allen SD-Buchungen, Monatssaldo sowie Gesamtsaldo. Direkt als A4-PDF speicherbar oder teilbar (ohne Speicherberechtigungen).
- **100 % Lokal & JSON-Backup (Export / Import):** Keine Cloud, kein Login, keine Server. Vollständiger JSON-Export und -Import (wahlweise *Zusammenführen* oder *Vollständig ersetzen*) für eigene Backups und den Gerätewechsel.
- **Modernes Design:** Material Design 3 in Schieferblau mit Hell-, Dunkel- und Systemmodus.

---

## Technologie-Stack

- **Sprache & UI:** Kotlin, Jetpack Compose, Material Design 3
- **Lokale Persistenz:** Room (SQLite) & Jetpack DataStore Preferences
- **Backup-Format:** Versioniertes JSON (`schemaVersion = 1`) via Moshi
- **PDF-Erzeugung:** Natives Android `PdfDocument` (A4, mehrseitig)
- **Dateizugriff:** Android Storage Access Framework (`CreateDocument` / `OpenDocument`) & `FileProvider` (keine kritischen Speicherberechtigungen)

---

## Lokaler Build & Tests

Voraussetzungen: JDK 17+ und Android SDK (API 36).

```bash
# Unit-Tests ausführen
gradle :app:testDebugUnitTest

# Debug-APK bauen
gradle :app:assembleDebug

# Release-Build mit eigener SemVer-Version (optional)
gradle :app:assembleRelease -PversionName=1.0.0 -PversionCode=10000
```

---

## Versionierung, Changelog & GitHub Releases

Das Projekt nutzt **Semantic Versioning** (`MAJOR.MINOR.PATCH`) sowie ein Changelog im Format *Keep a Changelog* (`CHANGELOG.md`).

### Neues Release veröffentlichen

1. Änderungen in `CHANGELOG.md` unter der neuen Version dokumentieren (z. B. `## [1.1.0] - YYYY-MM-DD`).
2. Änderungen committen und pushen.
3. Git-Tag erstellen und pushen:

```bash
git tag v1.1.0
git push origin v1.1.0
```

Der GitHub-Actions-Workflow (`.github/workflows/android-release.yml`) baut die App automatisch, führt die Unit-Tests aus, liest die Release-Notes aus `CHANGELOG.md` aus und erstellt eine fertige **GitHub-Release-Seite** mit angehängter APK-Datei.

> **Optional für signierte Release-APKs in GitHub Actions:**
> Hinterlege unter *Settings → Secrets and variables → Actions* die Secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` (optional, wird tolerant abgeglichen bzw. automatisch aus dem Keystore erkannt) und `KEY_PASSWORD`. Ohne diese Secrets erzeugt der Workflow automatisch eine installierbare Debug-APK für die Release-Seite.

---

## Lizenz

Privates Projekt unter der [MIT-Lizenz](LICENSE).

package com.example.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
    @Json(name = "tag_name") val tagName: String = "",
    @Json(name = "name") val name: String? = null,
    @Json(name = "body") val body: String? = null,
    @Json(name = "html_url") val htmlUrl: String? = null,
    @Json(name = "published_at") val publishedAt: String? = null,
    @Json(name = "draft") val draft: Boolean = false,
    @Json(name = "prerelease") val prerelease: Boolean = false,
    @Json(name = "assets") val assets: List<GitHubAssetDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubAssetDto(
    @Json(name = "name") val name: String = "",
    @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
    @Json(name = "size") val size: Long = 0L,
    @Json(name = "content_type") val contentType: String? = null
)

data class ReleaseChangelogEntry(
    val versionName: String,
    val tagName: String,
    val title: String,
    val publishedDateFormatted: String,
    val releaseNotes: String
)

data class ChangelogSection(
    val heading: String?,
    val items: List<String>
)

data class ReleaseUpdateInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val publishedDateFormatted: String,
    val htmlUrl: String,
    val apkFileName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val changelogEntries: List<ReleaseChangelogEntry> = listOf(
        ReleaseChangelogEntry(
            versionName = versionName,
            tagName = tagName,
            title = title,
            publishedDateFormatted = publishedDateFormatted,
            releaseNotes = releaseNotes
        )
    )
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseUpdateInfo) : UpdateCheckResult()
    data class UpToDate(val latestVersion: String?) : UpdateCheckResult()
    data class Failure(val message: String) : UpdateCheckResult()
}

data class ReleasesFetchResult(
    val updateResult: UpdateCheckResult,
    val allReleases: List<ReleaseChangelogEntry> = emptyList()
)

class AppUpdateManager(
    private val httpClient: OkHttpClient = defaultHttpClient()
) {

    companion object {
        const val GITHUB_OWNER = "raphuchur"
        const val GITHUB_REPO = "ZeitKonto"
        const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        const val RELEASES_LIST_API_URL =
            "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases?per_page=20"
        const val GITHUB_REPO_URL =
            "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
        const val RELEASES_WEB_URL =
            "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        const val DEFAULT_AUTO_UPDATE_INTERVAL_MINUTES = 24 * 60 // 24 Stunden
        const val MIN_AUTO_UPDATE_INTERVAL_MINUTES = 1
        const val MAX_AUTO_UPDATE_INTERVAL_MINUTES = 7 * 24 * 60 // 7 Tage
        val AUTO_UPDATE_INTERVAL_PRESETS = listOf(5, 15, 60, 360, 1440)
        const val DAILY_CHECK_INTERVAL_MILLIS = DEFAULT_AUTO_UPDATE_INTERVAL_MINUTES * 60L * 1000L
        const val STALE_EXPORT_MAX_AGE_MILLIS = 24L * 60L * 60L * 1000L
        private const val UPDATES_CACHE_DIR = "updates"
        private const val EXPORTS_CACHE_DIR = "exports"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

        private val moshi: Moshi = Moshi.Builder().build()
        private val releaseAdapter = moshi.adapter(GitHubReleaseDto::class.java)
        private val releaseListAdapter = moshi.adapter<List<GitHubReleaseDto>>(
            Types.newParameterizedType(List::class.java, GitHubReleaseDto::class.java)
        )

        val LOCAL_FALLBACK_CHANGELOG: List<ReleaseChangelogEntry> = listOf(
            ReleaseChangelogEntry(
                versionName = "2.6.0",
                tagName = "v2.6.0",
                title = "ZeitKonto v2.6.0",
                publishedDateFormatted = "12.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **Sicherheitsabfrage bei negativem SD-Guthaben:** Reicht das Zeitguthaben für eine SD-Buchung nicht aus, erscheint vor dem Abbuchen eine Bestätigungsabfrage mit Hinweis, dass das Konto dadurch in negative Stunden gerät.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "2.5.0",
                tagName = "v2.5.0",
                title = "ZeitKonto v2.5.0",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **Benutzerdefinierter SD- & Pausenabzug:** Eigene Werte für Standard-SD (Stunden & Minuten) und Standard-Pause (0–240 Min.) direkt in den Einstellungen festlegbar.
                    - **Stempeluhr-Benachrichtigung schaltbar:** Neuer Ein-/Aus-Schalter in den Einstellungen zum Aktivieren oder Deaktivieren der Statusleisten-Benachrichtigung.

                    ### Geändert
                    - **SD-Vorauswahl:** `7,7 h` wurde entfernt und durch *Benutzerdefiniert* ersetzt.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "2.4.0",
                tagName = "v2.4.0",
                title = "ZeitKonto v2.4.0",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Geändert
                    - **Release v2.4.0:** Enthält das automatische Ausstempeln nach 10:45 Std. mit Abfrage zur tatsächlichen Arbeitszeit, das einstellbare Update-Prüfintervall, volle Arbeitstage im Zusatzzeit-Guthaben sowie die dynamische Amber-Hervorhebung für *SD buchen*.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "2.3.1",
                tagName = "v2.3.1",
                title = "ZeitKonto v2.3.1",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Geändert
                    - **Volle Arbeitstage im Zusatzzeit-Guthaben:** Zeigt zusätzlich die vollen Arbeitstage passend zur eingestellten SD-Zeit an (z. B. 7,5 h SD → 6 h = 0 Tage, 9 h = 1 Tag).
                    - **Dynamische Hervorhebung für „SD buchen“:** Nutzt dieselbe Farbe wie *Manuell erfassen* und wechselt erst auf Amber, sobald mehr als 0 volle Arbeitstage Zusatzzeit-Guthaben vorhanden sind.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "2.3.0",
                tagName = "v2.3.0",
                title = "ZeitKonto v2.3.0",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **Automatisches Ausstempeln nach 10:45 Std.:** Beendet laufende Sitzungen nach 10 Std. Arbeitszeit inkl. 45 Min. Pause automatisch und fragt beim nächsten Öffnen der App nach der tatsächlichen Arbeitszeit (direkt anpassbar oder so übernehmbar).
                    - **Einstellbare Update-Abfragehäufigkeit:** Standardmäßig 24 Stunden, jetzt frei konfigurierbar (z. B. **5 Min.**, **15 Min.**, **1 Std.**, **6 Std.**, **24 Std.** oder eigenes Minuten-Intervall).
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "2.2.0",
                tagName = "v2.2.0",
                title = "ZeitKonto v2.2.0",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **Automatische gesetzliche Mindestpause (ArbZG § 4):** Standardmäßig werden je nach Arbeitszeit automatisch **0 Min.** (bis 6 Std.), **30 Min.** (über 6 bis 9 Std.) oder **45 Min.** (über 9 Std.) Pause vorausgewählt – beim Ausstempeln wie auch bei manuellen Einträgen. Jederzeit direkt änderbar oder in den Einstellungen fest einstellbar.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "2.1.1",
                tagName = "v2.1.1",
                title = "ZeitKonto v2.1.1",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Geändert
                    - **Neues App-Symbol:** Modernes, blaues **Stempeluhr**-Icon als adaptives Launcher-Symbol (inklusive runder und hochauflösender Varianten).
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "2.1.0",
                tagName = "v2.1.0",
                title = "ZeitKonto v2.1.0",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **Anleitung & README in „Über ZeitKonto“:** Strukturierte Nutzungsanleitung zu Stempeluhr, Widget, SD-Buchung, PDF-Berichten, Backup & Updates sowie die formatierte **README** direkt offline in den Einstellungen abrufbar.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "2.0.1",
                tagName = "v2.0.1",
                title = "ZeitKonto v2.0.1",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **GitHub-Repository-Link in „Über ZeitKonto“:** Neuer ausklappbarer Bereich in den Einstellungen mit Versionsanzeige und direktem Link zu `github.com/raphuchur/ZeitKonto`.

                    ### Geändert
                    - **Aufgeräumtere Oberfläche & PDF-Kopfzeile:** Das „100 % lokal“-Banner in den Einstellungen, die Unterzeile „Rein lokale Zeiterfassung“ im PDF-Kopf sowie nicht funktionale Hinweistexte wurden entfernt.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "2.0.0",
                tagName = "v2.0.0",
                title = "ZeitKonto v2.0.0",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **Laufende Stempeluhr-Benachrichtigung:** Zeigt Startzeit, nativ mitlaufende Stoppuhr und direkten *Ausstempeln*-Button in der Android-Statusleiste.
                    - **Adaptives Homescreen-Widget:** Größenadaptives Widget (Kompakt, Mittel, Groß) mit laufender Zeit, Zusatzzeit-Guthaben sowie direktem Ein- und Ausstempeln – Einstempeln startet direkt am Homescreen, Ausstempeln öffnet den bekannten Abschluss-Dialog.
                    - **Neustart-Resilienz:** Aktive Sitzungen stellen Benachrichtigung und Widget nach Neustart oder Update automatisch wieder her.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "1.4.1",
                tagName = "v1.4.1",
                title = "ZeitKonto v1.4.1",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **PDF ansehen:** Direkte mehrseitige In-App-PDF-Vorschau mit Zoom-Steuerung sowie Schnellaktionen zum Öffnen in einer externen PDF-App, Speichern oder Teilen.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "1.4.0",
                tagName = "v1.4.0",
                title = "ZeitKonto v1.4.0",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **Jährlicher & Gesamt-PDF-Export:** Im Reiter *Berichte* lässt sich nun zwischen **Monat**, **Jahr** und **Gesamt** wechseln und direkt als mehrseitiges A4-PDF speichern oder teilen.
                    - **Optionale PDF-Kopfzeile:** Name, Unternehmen und Abteilung erscheinen übersichtlich im Kopf der exportierten PDF-Datei (komplett optional).
                    - **Profil & PDF-Angaben in Einstellungen:** Neuer ausklappbarer Bereich sowie eine einmalige, überspringbare Abfrage beim App-Start.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "1.3.2",
                tagName = "v1.3.2",
                title = "ZeitKonto v1.3.2",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Geändert
                    - **Aufgeräumter Reiter „Einstellungen“:** Neuer Titel und ausklappbare Bereiche für Datensicherung, Standardwerte & Darstellung sowie App-Updates & Changelog mit direkter Statusvorschau.
                    - **Intelligenter Backup-Hinweis beim Update:** Ist das automatische lokale Backup aktiv, wird die manuelle Backup-Aufforderung im Update-Dialog ausgeblendet.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "1.3.1",
                tagName = "v1.3.1",
                title = "ZeitKonto v1.3.1",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **Ein- & Ausstempelzeit bearbeitbar:** Einstempel- und Ausstempelzeit lassen sich direkt beim Ausstempeln per Uhrzeit-Auswahl korrigieren (z. B. wenn das Ausstempeln vergessen wurde); die Arbeitsdauer aktualisiert sich automatisch.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "1.3.0",
                tagName = "v1.3.0",
                title = "ZeitKonto v1.3.0",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **GFS-Backup-Retention (Grandfather-Father-Son):** Behält automatisch die 5 neuesten Änderungen, 7 tägliche, 4 wöchentliche und 12 monatliche Sicherungen nach dem Union-Prinzip.
                    - **Formatiertes Multi-Version-Changelog:** Zeigt beim Update alle übersprungenen Versionen sauber formatiert an – plus vollständigen Changelog-Verlauf in den Einstellungen (auch offline).

                    ### Geändert
                    - **Zeitnahe APK- & Cache-Bereinigung:** Heruntergeladene Update-APKs werden sofort bei Abbruch, beim Schließen des Update-Dialogs sowie beim App-Start gelöscht; alte temporäre Share-Exporte (> 24 Std.) werden ebenfalls aufgeräumt.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "1.2.0",
                tagName = "v1.2.0",
                title = "ZeitKonto v1.2.0",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **Automatisches lokales JSON-Backup:** Freie Ordnerwahl über Androids Storage Access Framework ohne Cloud und ohne breite Speicherberechtigungen.
                    - **Nach jeder Änderung & täglich:** Automatische Sicherung nach Datenänderungen (entprellt) sowie täglich beim App-Start.

                    ### Geändert
                    - **Kein Android-System-Backup:** `android:allowBackup` deaktiviert; Datensicherung erfolgt transparent und lokal per JSON.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "1.1.0",
                tagName = "v1.1.0",
                title = "ZeitKonto v1.1.0",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **In-App Auto-Update:** Tägliche oder manuelle Update-Prüfung gegen GitHub Releases von `raphuchur/ZeitKonto`.
                    - **Direkter APK-Download:** Streaming-Download der signierten Release-APK mit Fortschrittsanzeige und Übergabe an den Android-Installer.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "1.0.1",
                tagName = "v1.0.1",
                title = "ZeitKonto v1.0.1",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **Automatische GitHub-Releases:** Signierte Release-APKs werden bei jedem Push auf `main` verifiziert und veröffentlicht.

                    ### Behoben
                    - **Keystore-Signierung & CI-Stabilität:** Monoton steigender `versionCode` und JDK-21-Build-Pipeline für zuverlässige Updates ohne Datenverlust.
                """.trimIndent()
            ),
            ReleaseChangelogEntry(
                versionName = "1.0.0",
                tagName = "v1.0.0",
                title = "ZeitKonto v1.0.0",
                publishedDateFormatted = "05.12.2026",
                releaseNotes = """
                    ### Hinzugefügt
                    - **Live-Stempeluhr, manuelle Einträge & SD-Buchungen:** Rein lokale Zusatzzeit-Verwaltung mit Room & DataStore.
                    - **Monatsübersicht, A4-PDF-Export & JSON-Sicherung:** Monatssalden, PDF-Berichte und manueller JSON-Export/-Import.
                """.trimIndent()
            )
        )

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        fun sanitizeUpdateIntervalMinutes(minutes: Int): Int {
            return minutes.coerceIn(
                MIN_AUTO_UPDATE_INTERVAL_MINUTES,
                MAX_AUTO_UPDATE_INTERVAL_MINUTES
            )
        }

        fun shouldRunAutoUpdateCheck(
            autoEnabled: Boolean,
            lastCheckMillis: Long?,
            intervalMinutes: Int = DEFAULT_AUTO_UPDATE_INTERVAL_MINUTES,
            nowMillis: Long = System.currentTimeMillis()
        ): Boolean {
            if (!autoEnabled) return false
            if (lastCheckMillis == null) return true
            val intervalMillis = sanitizeUpdateIntervalMinutes(intervalMinutes).toLong() * 60_000L
            return (nowMillis - lastCheckMillis) >= intervalMillis
        }

        fun shouldRunDailyCheck(
            autoEnabled: Boolean,
            lastCheckMillis: Long?,
            nowMillis: Long = System.currentTimeMillis()
        ): Boolean {
            return shouldRunAutoUpdateCheck(
                autoEnabled = autoEnabled,
                lastCheckMillis = lastCheckMillis,
                intervalMinutes = DEFAULT_AUTO_UPDATE_INTERVAL_MINUTES,
                nowMillis = nowMillis
            )
        }

        fun formatUpdateIntervalGerman(minutes: Int): String {
            val safe = sanitizeUpdateIntervalMinutes(minutes)
            return when {
                safe == 1 -> "1 Minute"
                safe < 60 -> "$safe Minuten"
                safe == 60 -> "1 Stunde"
                safe % 60 == 0 -> "${safe / 60} Stunden"
                else -> "${safe / 60} Std. ${safe % 60} Min."
            }
        }

        fun formatUpdateIntervalShort(minutes: Int): String {
            val safe = sanitizeUpdateIntervalMinutes(minutes)
            return when {
                safe < 60 -> "$safe Min."
                safe % 60 == 0 -> "${safe / 60} Std."
                else -> "${safe / 60}h ${safe % 60}m"
            }
        }

        fun normalizeVersion(raw: String): String {
            return raw.trim().removePrefix("v").removePrefix("V")
        }

        /**
         * Compares two SemVer strings (e.g. "1.2.0" vs "1.1.0" or "1.1.0" vs "1.1.0-dev.3").
         * Returns > 0 if versionA > versionB, < 0 if versionA < versionB, 0 if equal.
         */
        fun compareSemVer(versionA: String, versionB: String): Int {
            val cleanA = normalizeVersion(versionA)
            val cleanB = normalizeVersion(versionB)

            val coreA = cleanA.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
            val coreB = cleanB.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
            val maxParts = maxOf(coreA.size, coreB.size, 3)

            for (i in 0 until maxParts) {
                val partA = coreA.getOrElse(i) { 0 }
                val partB = coreB.getOrElse(i) { 0 }
                if (partA != partB) {
                    return partA.compareTo(partB)
                }
            }

            val preA = cleanA.substringAfter('-', "")
            val preB = cleanB.substringAfter('-', "")
            return when {
                preA.isEmpty() && preB.isNotEmpty() -> 1
                preA.isNotEmpty() && preB.isEmpty() -> -1
                else -> preA.compareTo(preB)
            }
        }

        fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
            return compareSemVer(remoteVersion, currentVersion) > 0
        }

        fun parseChangelogSections(markdown: String): List<ChangelogSection> {
            val sections = mutableListOf<ChangelogSection>()
            var currentHeading: String? = null
            var currentItems = mutableListOf<String>()

            fun flushCurrent() {
                if (currentHeading != null || currentItems.isNotEmpty()) {
                    if (currentItems.isNotEmpty()) {
                        sections.add(ChangelogSection(currentHeading, currentItems.toList()))
                    }
                    currentItems = mutableListOf()
                }
            }

            markdown.lines().forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isBlank() || line == "---" || line == "***") {
                    return@forEach
                }
                when {
                    line.startsWith("#") -> {
                        val heading = line.trimStart('#').trim()
                        if (heading.isNotBlank()) {
                            // Ignore top-level release title lines duplicating the version pill
                            if (line.startsWith("###") || !heading.startsWith("ZeitKonto", ignoreCase = true)) {
                                flushCurrent()
                                currentHeading = heading
                            }
                        }
                    }

                    line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ") -> {
                        val item = line.drop(2).trim()
                        if (item.isNotBlank()) {
                            currentItems.add(item)
                        }
                    }

                    else -> {
                        currentItems.add(line)
                    }
                }
            }
            flushCurrent()
            return sections
        }

        private fun dtoToChangelogEntry(dto: GitHubReleaseDto, remoteVersion: String): ReleaseChangelogEntry {
            val cleanedNotes = dto.body
                ?.trim()
                ?.ifBlank { "Neue Version v$remoteVersion von ZeitKonto verfügbar." }
                ?: "Neue Version v$remoteVersion von ZeitKonto verfügbar."
            return ReleaseChangelogEntry(
                versionName = remoteVersion,
                tagName = dto.tagName.trim().ifBlank { "v$remoteVersion" },
                title = dto.name?.trim()?.ifBlank { "ZeitKonto v$remoteVersion" }
                    ?: "ZeitKonto v$remoteVersion",
                publishedDateFormatted = formatIsoDateGerman(dto.publishedAt),
                releaseNotes = cleanedNotes
            )
        }

        private fun findSignedReleaseApk(dto: GitHubReleaseDto): GitHubAssetDto? {
            return dto.assets.firstOrNull { asset ->
                val lowerName = asset.name.lowercase(Locale.ROOT)
                lowerName.endsWith(".apk") &&
                    !lowerName.contains("debug") &&
                    asset.browserDownloadUrl.startsWith("https://", ignoreCase = true)
            }
        }

        fun parseLatestRelease(json: String, currentVersion: String): UpdateCheckResult {
            val dto = try {
                releaseAdapter.fromJson(json)
            } catch (_: Exception) {
                return UpdateCheckResult.Failure("Release-Antwort konnte nicht gelesen werden.")
            } ?: return UpdateCheckResult.Failure("Leere Antwort von GitHub erhalten.")

            if (dto.draft || dto.prerelease) {
                return UpdateCheckResult.UpToDate(null)
            }

            val remoteVersion = normalizeVersion(dto.tagName)
            if (remoteVersion.isBlank()) {
                return UpdateCheckResult.Failure("Keine gültige Versionsnummer im GitHub-Release gefunden.")
            }

            if (!isNewerVersion(remoteVersion, currentVersion)) {
                return UpdateCheckResult.UpToDate(remoteVersion)
            }

            val signedApkAsset = findSignedReleaseApk(dto)
                ?: return UpdateCheckResult.Failure(
                    "Release v$remoteVersion enthält keine signierte Release-APK."
                )

            val entry = dtoToChangelogEntry(dto, remoteVersion)
            val releaseInfo = ReleaseUpdateInfo(
                versionName = entry.versionName,
                tagName = entry.tagName,
                title = entry.title,
                releaseNotes = entry.releaseNotes,
                publishedDateFormatted = entry.publishedDateFormatted,
                htmlUrl = dto.htmlUrl?.takeIf { it.startsWith("https://") } ?: RELEASES_WEB_URL,
                apkFileName = signedApkAsset.name,
                apkDownloadUrl = signedApkAsset.browserDownloadUrl,
                apkSizeBytes = signedApkAsset.size,
                changelogEntries = listOf(entry)
            )
            return UpdateCheckResult.UpdateAvailable(releaseInfo)
        }

        /**
         * Parses a GitHub `/releases` JSON array, builds the complete published changelog history,
         * and aggregates every skipped release newer than [currentVersion] into `changelogEntries`.
         */
        fun parseReleasesList(json: String, currentVersion: String): ReleasesFetchResult {
            val rawList = try {
                releaseListAdapter.fromJson(json)
            } catch (_: Exception) {
                return ReleasesFetchResult(
                    updateResult = UpdateCheckResult.Failure("Release-Liste konnte nicht gelesen werden.")
                )
            } ?: return ReleasesFetchResult(
                updateResult = UpdateCheckResult.Failure("Leere Release-Antwort von GitHub erhalten.")
            )

            val validReleases = rawList
                .filter { !it.draft && !it.prerelease }
                .mapNotNull { dto ->
                    val normalized = normalizeVersion(dto.tagName)
                    if (normalized.isBlank()) null else dto to normalized
                }
                .sortedWith { a, b -> compareSemVer(b.second, a.second) }

            val allChangelogEntries = validReleases.map { (dto, version) ->
                dtoToChangelogEntry(dto, version)
            }

            if (validReleases.isEmpty()) {
                return ReleasesFetchResult(
                    updateResult = UpdateCheckResult.UpToDate(null),
                    allReleases = emptyList()
                )
            }

            val newerPairs = validReleases.filter { (_, version) ->
                isNewerVersion(version, currentVersion)
            }

            if (newerPairs.isEmpty()) {
                return ReleasesFetchResult(
                    updateResult = UpdateCheckResult.UpToDate(validReleases.first().second),
                    allReleases = allChangelogEntries
                )
            }

            val (latestDto, latestVersion) = newerPairs.first()
            val signedApkAsset = findSignedReleaseApk(latestDto)
                ?: return ReleasesFetchResult(
                    updateResult = UpdateCheckResult.Failure(
                        "Release v$latestVersion enthält keine signierte Release-APK."
                    ),
                    allReleases = allChangelogEntries
                )

            val newerChangelogEntries = newerPairs.map { (dto, version) ->
                dtoToChangelogEntry(dto, version)
            }
            val latestEntry = newerChangelogEntries.first()

            val releaseInfo = ReleaseUpdateInfo(
                versionName = latestEntry.versionName,
                tagName = latestEntry.tagName,
                title = latestEntry.title,
                releaseNotes = latestEntry.releaseNotes,
                publishedDateFormatted = latestEntry.publishedDateFormatted,
                htmlUrl = latestDto.htmlUrl?.takeIf { it.startsWith("https://") } ?: RELEASES_WEB_URL,
                apkFileName = signedApkAsset.name,
                apkDownloadUrl = signedApkAsset.browserDownloadUrl,
                apkSizeBytes = signedApkAsset.size,
                changelogEntries = newerChangelogEntries
            )

            return ReleasesFetchResult(
                updateResult = UpdateCheckResult.UpdateAvailable(releaseInfo),
                allReleases = allChangelogEntries
            )
        }

        fun formatFileSizeGerman(bytes: Long): String {
            if (bytes <= 0L) return "Unbekannte Größe"
            val kb = bytes / 1024.0
            if (kb < 1024.0) {
                return String.format(Locale.GERMANY, "%.0f KB", kb)
            }
            val mb = kb / 1024.0
            return String.format(Locale.GERMANY, "%.1f MB", mb)
        }

        fun formatIsoDateGerman(isoDate: String?): String {
            if (isoDate.isNullOrBlank()) return ""
            return try {
                val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = parser.parse(isoDate) ?: return ""
                val formatter = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY)
                formatter.format(parsed)
            } catch (_: Exception) {
                ""
            }
        }

        fun canInstallPackages(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.packageManager.canRequestPackageInstalls()
            } else {
                true
            }
        }

        fun buildInstallPermissionSettingsIntent(context: Context): Intent {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } else {
                Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        fun buildInstallApkIntent(context: Context, apkFile: File): Intent {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            return Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        /**
         * Deletes all cached update APKs and `.part` files in `cacheDir/updates/`.
         */
        fun cleanupCachedUpdates(context: Context): Int {
            return cleanupDirectory(File(context.cacheDir, UPDATES_CACHE_DIR))
        }

        /**
         * Deletes temporary shared PDF/JSON export files in `cacheDir/exports/` older than [maxAgeMillis].
         */
        fun cleanupStaleExports(
            context: Context,
            maxAgeMillis: Long = STALE_EXPORT_MAX_AGE_MILLIS,
            nowMillis: Long = System.currentTimeMillis()
        ): Int {
            val dir = File(context.cacheDir, EXPORTS_CACHE_DIR)
            if (!dir.exists() || !dir.isDirectory) return 0
            var deleted = 0
            dir.listFiles()?.forEach { file ->
                val age = nowMillis - file.lastModified()
                if (file.isFile && age >= maxAgeMillis) {
                    if (runCatching { file.delete() }.getOrDefault(false)) {
                        deleted++
                    }
                }
            }
            return deleted
        }

        fun cleanupAppCaches(
            context: Context,
            nowMillis: Long = System.currentTimeMillis()
        ): Int {
            return cleanupCachedUpdates(context) + cleanupStaleExports(context, nowMillis = nowMillis)
        }

        internal fun cleanupDirectory(dir: File): Int {
            if (!dir.exists() || !dir.isDirectory) return 0
            var deleted = 0
            dir.listFiles()?.forEach { file ->
                if (runCatching { file.delete() }.getOrDefault(false)) {
                    deleted++
                }
            }
            return deleted
        }
    }

    suspend fun fetchReleasesAndCheckUpdate(currentVersion: String): ReleasesFetchResult =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(RELEASES_LIST_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ZeitKonto/$currentVersion")
                .get()
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    when {
                        response.isSuccessful -> {
                            val body = response.body?.string().orEmpty()
                            parseReleasesList(body, currentVersion)
                        }
                        response.code == 404 -> {
                            ReleasesFetchResult(UpdateCheckResult.UpToDate(null))
                        }
                        response.code == 403 -> {
                            ReleasesFetchResult(
                                UpdateCheckResult.Failure(
                                    "GitHub-Anfragelimit kurzzeitig erreicht. Bitte später erneut versuchen."
                                )
                            )
                        }
                        else -> {
                            ReleasesFetchResult(
                                UpdateCheckResult.Failure(
                                    "Update-Prüfung fehlgeschlagen (HTTP ${response.code})."
                                )
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                ReleasesFetchResult(
                    UpdateCheckResult.Failure(
                        "Keine Verbindung zu GitHub. Bitte Internetverbindung prüfen."
                    )
                )
            } catch (e: Exception) {
                ReleasesFetchResult(
                    UpdateCheckResult.Failure(
                        "Update-Prüfung fehlgeschlagen: ${e.localizedMessage ?: "Unbekannter Fehler"}"
                    )
                )
            }
        }

    suspend fun checkForUpdate(currentVersion: String): UpdateCheckResult {
        return fetchReleasesAndCheckUpdate(currentVersion).updateResult
    }

    suspend fun downloadApk(
        context: Context,
        release: ReleaseUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!release.apkDownloadUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Unsichere Download-URL."))
        }

        val updatesDir = File(context.cacheDir, UPDATES_CACHE_DIR).apply { mkdirs() }
        // Clean stale files before starting a fresh download
        cleanupDirectory(updatesDir)

        val safeFileName = "ZeitKonto-v${release.versionName.replace(Regex("[^0-9A-Za-z._-]"), "_")}.apk"
        val partFile = File(updatesDir, "$safeFileName.part")
        val targetFile = File(updatesDir, safeFileName)

        val request = Request.Builder()
            .url(release.apkDownloadUrl)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "ZeitKonto/${release.versionName}")
            .get()
            .build()

        val call = httpClient.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("Download fehlgeschlagen (HTTP ${response.code}).")
                    )
                }

                val body = response.body
                    ?: return@withContext Result.failure(IOException("Leere Download-Antwort."))

                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                var downloadedBytes = 0L
                onProgress(0L, totalBytes)

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var lastReportedBytes = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            if (downloadedBytes - lastReportedBytes >= 64 * 1024 || read == 0) {
                                lastReportedBytes = downloadedBytes
                                onProgress(downloadedBytes, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }

                if (downloadedBytes <= 0L) {
                    partFile.delete()
                    return@withContext Result.failure(IOException("Heruntergeladene APK ist leer."))
                }

                if (targetFile.exists()) {
                    targetFile.delete()
                }
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }

                onProgress(downloadedBytes, if (totalBytes > 0L) totalBytes else downloadedBytes)
                Result.success(targetFile)
            }
        } catch (e: CancellationException) {
            call.cancel()
            cleanupDirectory(updatesDir)
            throw e
        } catch (e: Exception) {
            cleanupDirectory(updatesDir)
            Result.failure(e)
        }
    }
}

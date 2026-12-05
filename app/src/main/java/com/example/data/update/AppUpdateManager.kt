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

data class ReleaseUpdateInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val publishedDateFormatted: String,
    val htmlUrl: String,
    val apkFileName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseUpdateInfo) : UpdateCheckResult()
    data class UpToDate(val latestVersion: String?) : UpdateCheckResult()
    data class Failure(val message: String) : UpdateCheckResult()
}

class AppUpdateManager(
    private val httpClient: OkHttpClient = defaultHttpClient()
) {

    companion object {
        const val GITHUB_OWNER = "raphuchur"
        const val GITHUB_REPO = "ZeitKonto"
        const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        const val RELEASES_WEB_URL =
            "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        const val DAILY_CHECK_INTERVAL_MILLIS = 24L * 60L * 60L * 1000L
        private const val UPDATES_CACHE_DIR = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

        private val moshi: Moshi = Moshi.Builder().build()
        private val releaseAdapter = moshi.adapter(GitHubReleaseDto::class.java)

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        fun shouldRunDailyCheck(
            autoEnabled: Boolean,
            lastCheckMillis: Long?,
            nowMillis: Long = System.currentTimeMillis()
        ): Boolean {
            if (!autoEnabled) return false
            if (lastCheckMillis == null) return true
            return (nowMillis - lastCheckMillis) >= DAILY_CHECK_INTERVAL_MILLIS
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

        fun parseLatestRelease(json: String, currentVersion: String): UpdateCheckResult {
            val dto = try {
                releaseAdapter.fromJson(json)
            } catch (e: Exception) {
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

            val signedApkAsset = dto.assets.firstOrNull { asset ->
                val lowerName = asset.name.lowercase(Locale.ROOT)
                lowerName.endsWith(".apk") &&
                    !lowerName.contains("debug") &&
                    asset.browserDownloadUrl.startsWith("https://", ignoreCase = true)
            } ?: return UpdateCheckResult.Failure(
                "Release v$remoteVersion enthält keine signierte Release-APK."
            )

            val cleanedNotes = dto.body
                ?.trim()
                ?.ifBlank { "Neue Version v$remoteVersion von ZeitKonto verfügbar." }
                ?: "Neue Version v$remoteVersion von ZeitKonto verfügbar."

            val releaseInfo = ReleaseUpdateInfo(
                versionName = remoteVersion,
                tagName = dto.tagName.trim().ifBlank { "v$remoteVersion" },
                title = dto.name?.trim()?.ifBlank { "ZeitKonto v$remoteVersion" }
                    ?: "ZeitKonto v$remoteVersion",
                releaseNotes = cleanedNotes,
                publishedDateFormatted = formatIsoDateGerman(dto.publishedAt),
                htmlUrl = dto.htmlUrl?.takeIf { it.startsWith("https://") } ?: RELEASES_WEB_URL,
                apkFileName = signedApkAsset.name,
                apkDownloadUrl = signedApkAsset.browserDownloadUrl,
                apkSizeBytes = signedApkAsset.size
            )
            return UpdateCheckResult.UpdateAvailable(releaseInfo)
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

        fun cleanupCachedUpdates(context: Context) {
            val dir = File(context.cacheDir, UPDATES_CACHE_DIR)
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles()?.forEach { file ->
                    runCatching { file.delete() }
                }
            }
        }
    }

    suspend fun checkForUpdate(currentVersion: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ZeitKonto/$currentVersion")
                .get()
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    when {
                        response.isSuccessful -> {
                            val body = response.body?.string().orEmpty()
                            parseLatestRelease(body, currentVersion)
                        }
                        response.code == 404 -> {
                            UpdateCheckResult.UpToDate(null)
                        }
                        response.code == 403 -> {
                            UpdateCheckResult.Failure(
                                "GitHub-Anfragelimit kurzzeitig erreicht. Bitte später erneut versuchen."
                            )
                        }
                        else -> {
                            UpdateCheckResult.Failure(
                                "Update-Prüfung fehlgeschlagen (HTTP ${response.code})."
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                UpdateCheckResult.Failure(
                    "Keine Verbindung zu GitHub. Bitte Internetverbindung prüfen."
                )
            } catch (e: Exception) {
                UpdateCheckResult.Failure(
                    "Update-Prüfung fehlgeschlagen: ${e.localizedMessage ?: "Unbekannter Fehler"}"
                )
            }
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
        updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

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
            runCatching { partFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            Result.failure(e)
        }
    }
}

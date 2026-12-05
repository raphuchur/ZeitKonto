package com.example.data.backup

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.EntrySource
import com.example.data.local.EntryType
import com.example.data.local.ThemeMode
import com.example.data.local.TimeEntryEntity
import com.example.data.preferences.ActiveClockSession
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.UserProfile
import com.example.util.BreakPolicy
import com.example.util.DateTimeUtils
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.UUID

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appName: String = "ZeitKonto",
    val appVersion: String = "1.0.0",
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val settings: BackupSettings = BackupSettings(),
    val activeSession: BackupActiveSession? = null,
    val entries: List<BackupEntry> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@JsonClass(generateAdapter = true)
data class BackupSettings(
    val defaultSdMinutes: Int = 450,
    val defaultBreakMinutes: Int = BreakPolicy.AUTO_STATUTORY_BREAK,
    val themeMode: String = ThemeMode.SYSTEM.storageValue,
    val profileName: String = "",
    val profileCompany: String = "",
    val profileDepartment: String = ""
)

@JsonClass(generateAdapter = true)
data class BackupActiveSession(
    val startedAtMillis: Long,
    val note: String = ""
)

@JsonClass(generateAdapter = true)
data class BackupEntry(
    val uuid: String,
    val type: String,
    val dateEpochDay: Long,
    val yearMonth: String? = null,
    val startTimeMinutes: Int? = null,
    val endTimeMinutes: Int? = null,
    val grossMinutes: Int,
    val breakMinutes: Int = 0,
    val netMinutes: Int? = null,
    val signedMinutes: Int? = null,
    val note: String = "",
    val source: String = EntrySource.MANUAL.storageValue,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class ParsedBackup(
    val schemaVersion: Int,
    val appVersion: String,
    val exportedAtMillis: Long,
    val defaultSdMinutes: Int,
    val defaultBreakMinutes: Int,
    val themeMode: ThemeMode,
    val activeSession: ActiveClockSession?,
    val entries: List<TimeEntryEntity>,
    val userProfile: UserProfile = UserProfile()
)

object BackupManager {

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val adapter by lazy {
        moshi.adapter(BackupPayload::class.java).indent("  ")
    }

    fun serializeBackup(
        entries: List<TimeEntryEntity>,
        preferences: AppPreferences,
        appVersion: String,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val payload = BackupPayload(
            schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
            appVersion = appVersion,
            exportedAtMillis = nowMillis,
            settings = BackupSettings(
                defaultSdMinutes = preferences.defaultSdMinutes,
                defaultBreakMinutes = preferences.defaultBreakMinutes,
                themeMode = preferences.themeMode.storageValue,
                profileName = preferences.userProfile.name,
                profileCompany = preferences.userProfile.company,
                profileDepartment = preferences.userProfile.department
            ),
            activeSession = preferences.activeSession?.let {
                BackupActiveSession(
                    startedAtMillis = it.startedAtMillis,
                    note = it.note
                )
            },
            entries = entries.map { entry ->
                BackupEntry(
                    uuid = entry.uuid,
                    type = entry.type,
                    dateEpochDay = entry.dateEpochDay,
                    yearMonth = entry.yearMonth,
                    startTimeMinutes = entry.startTimeMinutes,
                    endTimeMinutes = entry.endTimeMinutes,
                    grossMinutes = entry.grossMinutes,
                    breakMinutes = entry.breakMinutes,
                    netMinutes = entry.netMinutes,
                    signedMinutes = entry.signedMinutes,
                    note = entry.note,
                    source = entry.source,
                    createdAtMillis = entry.createdAtMillis,
                    updatedAtMillis = entry.updatedAtMillis
                )
            }
        )
        return adapter.toJson(payload)
    }

    fun parseAndValidateBackup(json: String): Result<ParsedBackup> {
        return runCatching {
            val trimmed = json.trim()
            require(trimmed.isNotEmpty()) { "Die ausgewählte Datei ist leer." }

            val payload = adapter.fromJson(trimmed)
                ?: throw IllegalArgumentException("Ungültiges JSON-Backup-Format.")

            require(payload.schemaVersion in 1..BackupPayload.CURRENT_SCHEMA_VERSION) {
                "Nicht unterstützte Backup-Version (${payload.schemaVersion})."
            }

            val sanitizedEntries = payload.entries.map { raw ->
                val type = EntryType.fromStorage(raw.type)
                val source = EntrySource.fromStorage(raw.source)
                val isSd = type == EntryType.SD_BOOKING
                val safeGross = raw.grossMinutes.coerceAtLeast(1)
                val safeBreak = if (isSd) 0 else raw.breakMinutes.coerceIn(0, safeGross)
                val netMinutes = (safeGross - safeBreak).coerceAtLeast(0)
                val signedMinutes = if (isSd) -netMinutes else netMinutes
                val derivedYearMonth = DateTimeUtils.epochDayToYearMonth(raw.dateEpochDay).toStorageString()
                val safeUuid = raw.uuid.trim().ifEmpty { UUID.randomUUID().toString() }

                TimeEntryEntity(
                    id = 0L,
                    uuid = safeUuid,
                    type = type.storageValue,
                    dateEpochDay = raw.dateEpochDay,
                    yearMonth = derivedYearMonth,
                    startTimeMinutes = if (isSd) null else raw.startTimeMinutes?.coerceIn(0, 1439),
                    endTimeMinutes = if (isSd) null else raw.endTimeMinutes?.coerceIn(0, 1439),
                    grossMinutes = safeGross,
                    breakMinutes = safeBreak,
                    netMinutes = netMinutes,
                    signedMinutes = signedMinutes,
                    note = raw.note.trim().take(500),
                    source = source.storageValue,
                    createdAtMillis = raw.createdAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    updatedAtMillis = raw.updatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
                )
            }

            ParsedBackup(
                schemaVersion = payload.schemaVersion,
                appVersion = payload.appVersion.ifBlank { "1.0.0" },
                exportedAtMillis = payload.exportedAtMillis,
                defaultSdMinutes = payload.settings.defaultSdMinutes.coerceIn(15, 1440),
                defaultBreakMinutes = BreakPolicy.sanitizeSetting(payload.settings.defaultBreakMinutes),
                themeMode = ThemeMode.fromStorage(payload.settings.themeMode),
                activeSession = payload.activeSession?.takeIf { it.startedAtMillis > 0L }?.let {
                    ActiveClockSession(
                        startedAtMillis = it.startedAtMillis,
                        note = it.note.trim().take(500)
                    )
                },
                entries = sanitizedEntries,
                userProfile = UserProfile(
                    name = payload.settings.profileName.trim().take(120),
                    company = payload.settings.profileCompany.trim().take(120),
                    department = payload.settings.profileDepartment.trim().take(120)
                )
            )
        }
    }

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray) {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(bytes)
            stream.flush()
        } ?: throw IllegalStateException("Ausgabedatei konnte nicht geöffnet werden.")
    }

    fun readTextFromUri(context: Context, uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.readBytes().toString(StandardCharsets.UTF_8)
        } ?: throw IllegalStateException("Backup-Datei konnte nicht gelesen werden.")
    }

    fun createShareableExportFile(context: Context, fileName: String, bytes: ByteArray): Pair<File, Uri> {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        file.writeBytes(bytes)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    fun createShareableExportUri(context: Context, fileName: String, bytes: ByteArray): Uri {
        return createShareableExportFile(context, fileName, bytes).second
    }
}

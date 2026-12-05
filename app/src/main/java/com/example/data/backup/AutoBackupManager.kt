package com.example.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class ManagedBackupFile(
    val documentId: String,
    val displayName: String,
    val lastModifiedMillis: Long
)

/**
 * Grandfather-Father-Son (GFS) backup retention policy combined with a short-term
 * recent-changes buffer:
 * - [recentCount]: Keep the newest N backups regardless of timestamp (fast undo for rapid edits).
 * - [dailyCount]: Keep the newest backup per distinct calendar day for the newest D days.
 * - [weeklyCount]: Keep the newest backup per distinct ISO week (Mon-Sun) for the newest W weeks.
 * - [monthlyCount]: Keep the newest backup per distinct calendar month for the newest M months.
 *
 * A file is retained if it satisfies ANY tier (union semantics), preventing duplicate files while
 * preserving a full year of recovery points with minimal storage footprint.
 */
data class GfsRetentionPolicy(
    val recentCount: Int = 5,
    val dailyCount: Int = 7,
    val weeklyCount: Int = 4,
    val monthlyCount: Int = 12
)

data class RetentionSummary(
    val totalKept: Int,
    val recentKept: Int,
    val dailyKept: Int,
    val weeklyKept: Int,
    val monthlyKept: Int
)

data class GfsRetentionResult(
    val keptFiles: List<ManagedBackupFile>,
    val filesToPrune: List<ManagedBackupFile>,
    val summary: RetentionSummary
)

sealed class AutoBackupOutcome {
    data class Success(
        val fileName: String,
        val keptCount: Int,
        val deletedCount: Int,
        val timestampMillis: Long,
        val retentionSummary: RetentionSummary
    ) : AutoBackupOutcome()

    data object PermissionLost : AutoBackupOutcome()
    data class Failure(val message: String) : AutoBackupOutcome()
}

object AutoBackupManager {

    const val AUTO_BACKUP_PREFIX = "ZeitKonto_AutoBackup_"
    const val AUTO_BACKUP_SUFFIX = ".json"
    const val DAILY_BACKUP_INTERVAL_MILLIS = 24L * 60L * 60L * 1000L
    const val CHANGE_DEBOUNCE_MILLIS = 2_000L

    val DEFAULT_RETENTION_POLICY = GfsRetentionPolicy(
        recentCount = 5,
        dailyCount = 7,
        weeklyCount = 4,
        monthlyCount = 12
    )

    private val FILE_TIMESTAMP_REGEX = Regex(
        """^ZeitKonto_AutoBackup_(\d{4}-\d{2}-\d{2}_\d{2}-\d{2}-\d{2})\.json$""",
        RegexOption.IGNORE_CASE
    )

    fun shouldRunDailyBackup(
        enabled: Boolean,
        treeUri: String?,
        lastAutoBackupMillis: Long?,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!enabled || treeUri.isNullOrBlank()) return false
        if (lastAutoBackupMillis == null) return true
        return (nowMillis - lastAutoBackupMillis) >= DAILY_BACKUP_INTERVAL_MILLIS
    }

    fun buildAutoBackupFileName(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).apply {
            this.timeZone = timeZone
        }
        return "$AUTO_BACKUP_PREFIX${formatter.format(Date(nowMillis))}$AUTO_BACKUP_SUFFIX"
    }

    fun isManagedAutoBackupFile(displayName: String): Boolean {
        return displayName.startsWith(AUTO_BACKUP_PREFIX) &&
            displayName.endsWith(AUTO_BACKUP_SUFFIX, ignoreCase = true)
    }

    /**
     * Parses the backup timestamp from the structured filename (`yyyy-MM-dd_HH-mm-ss`) so GFS
     * buckets remain deterministic even if files are copied across devices (which alters mtime).
     */
    fun parseTimestampFromFileName(
        displayName: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        val match = FILE_TIMESTAMP_REGEX.matchEntire(displayName) ?: return null
        val timestampToken = match.groupValues[1]
        return runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).apply {
                isLenient = false
                this.timeZone = timeZone
            }
            parser.parse(timestampToken)?.time
        }.getOrNull()
    }

    fun evaluateGfsRetention(
        files: List<ManagedBackupFile>,
        policy: GfsRetentionPolicy = DEFAULT_RETENTION_POLICY,
        timeZone: TimeZone = TimeZone.getDefault()
    ): GfsRetentionResult {
        val managed = files.filter { isManagedAutoBackupFile(it.displayName) }
        if (managed.isEmpty()) {
            return GfsRetentionResult(
                keptFiles = emptyList(),
                filesToPrune = emptyList(),
                summary = RetentionSummary(0, 0, 0, 0, 0)
            )
        }

        val sortedNewestFirst = managed
            .map { file ->
                val effectiveTs = parseTimestampFromFileName(file.displayName, timeZone)
                    ?: file.lastModifiedMillis
                file to effectiveTs
            }
            .sortedWith(
                compareByDescending<Pair<ManagedBackupFile, Long>> { it.second }
                    .thenByDescending { it.first.displayName }
            )

        val safeRecent = policy.recentCount.coerceAtLeast(1)
        val safeDaily = policy.dailyCount.coerceAtLeast(0)
        val safeWeekly = policy.weeklyCount.coerceAtLeast(0)
        val safeMonthly = policy.monthlyCount.coerceAtLeast(0)

        val keptIds = LinkedHashSet<String>()
        val keptDays = LinkedHashSet<String>()
        val keptWeeks = LinkedHashSet<String>()
        val keptMonths = LinkedHashSet<String>()
        var recentKept = 0

        val calendar = Calendar.getInstance(timeZone, Locale.GERMANY).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
        }

        for ((index, pair) in sortedNewestFirst.withIndex()) {
            val (file, timestampMillis) = pair
            calendar.timeInMillis = timestampMillis

            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH) + 1
            val day = calendar.get(Calendar.DAY_OF_MONTH)
            val isoWeekYear = calendar.weekYear
            val isoWeek = calendar.get(Calendar.WEEK_OF_YEAR)

            val dayKey = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
            val weekKey = String.format(Locale.US, "%04d-W%02d", isoWeekYear, isoWeek)
            val monthKey = String.format(Locale.US, "%04d-%02d", year, month)

            var shouldKeep = false

            if (index < safeRecent) {
                shouldKeep = true
                recentKept++
            }
            if (safeDaily > 0 && keptDays.size < safeDaily && dayKey !in keptDays) {
                keptDays.add(dayKey)
                shouldKeep = true
            }
            if (safeWeekly > 0 && keptWeeks.size < safeWeekly && weekKey !in keptWeeks) {
                keptWeeks.add(weekKey)
                shouldKeep = true
            }
            if (safeMonthly > 0 && keptMonths.size < safeMonthly && monthKey !in keptMonths) {
                keptMonths.add(monthKey)
                shouldKeep = true
            }

            if (shouldKeep) {
                keptIds.add(file.documentId)
            }
        }

        val keptFiles = sortedNewestFirst.map { it.first }.filter { it.documentId in keptIds }
        val toPrune = sortedNewestFirst.map { it.first }.filter { it.documentId !in keptIds }

        return GfsRetentionResult(
            keptFiles = keptFiles,
            filesToPrune = toPrune,
            summary = RetentionSummary(
                totalKept = keptFiles.size,
                recentKept = recentKept,
                dailyKept = keptDays.size,
                weeklyKept = keptWeeks.size,
                monthlyKept = keptMonths.size
            )
        )
    }

    fun selectFilesToPrune(
        files: List<ManagedBackupFile>,
        policy: GfsRetentionPolicy = DEFAULT_RETENTION_POLICY,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<ManagedBackupFile> {
        return evaluateGfsRetention(files = files, policy = policy, timeZone = timeZone).filesToPrune
    }

    fun takePersistableFolderPermission(context: Context, treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(treeUri, flags)
    }

    fun hasWritePermission(context: Context, treeUri: Uri): Boolean {
        return context.contentResolver.persistedUriPermissions.any { permission ->
            permission.uri == treeUri && permission.isReadPermission && permission.isWritePermission
        }
    }

    fun extractReadableFolderLabel(context: Context, treeUri: Uri): String {
        val fallback = runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            docId.substringAfter(':', docId).trim('/').ifBlank { docId }
        }.getOrDefault("Gewählter Ordner")

        return runCatching {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            val displayName = context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }

            if (!displayName.isNullOrBlank() && fallback.contains('/')) {
                fallback
            } else {
                displayName?.takeIf { it.isNotBlank() } ?: fallback
            }
        }.getOrDefault(fallback)
    }

    suspend fun writeAutoBackup(
        context: Context,
        treeUri: Uri,
        jsonBytes: ByteArray,
        nowMillis: Long = System.currentTimeMillis(),
        policy: GfsRetentionPolicy = DEFAULT_RETENTION_POLICY
    ): AutoBackupOutcome = withContext(Dispatchers.IO) {
        if (!hasWritePermission(context, treeUri)) {
            return@withContext AutoBackupOutcome.PermissionLost
        }

        val resolver = context.contentResolver
        val treeDocId = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (_: Exception) {
            return@withContext AutoBackupOutcome.PermissionLost
        }

        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        val fileName = buildAutoBackupFileName(nowMillis)

        val createdUri = try {
            DocumentsContract.createDocument(resolver, parentDocUri, "application/json", fileName)
        } catch (_: SecurityException) {
            return@withContext AutoBackupOutcome.PermissionLost
        } catch (e: Exception) {
            return@withContext AutoBackupOutcome.Failure(
                "Backup-Datei konnte nicht erstellt werden: ${e.localizedMessage ?: "Ordner nicht erreichbar"}"
            )
        } ?: return@withContext AutoBackupOutcome.Failure(
            "Der gewählte Backup-Ordner ist nicht mehr beschreibbar."
        )

        try {
            resolver.openOutputStream(createdUri, "wt")?.use { stream ->
                stream.write(jsonBytes)
                stream.flush()
            } ?: throw IllegalStateException("Ausgabestream konnte nicht geöffnet werden.")
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }
            return@withContext AutoBackupOutcome.Failure(
                "Automatisches Backup fehlgeschlagen: ${e.localizedMessage ?: "Schreibfehler"}"
            )
        }

        val managedFiles = queryManagedBackups(context, treeUri, treeDocId)
        val evaluation = evaluateGfsRetention(files = managedFiles, policy = policy)
        var deletedCount = 0
        for (oldFile in evaluation.filesToPrune) {
            val oldUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, oldFile.documentId)
            val deleted = runCatching { DocumentsContract.deleteDocument(resolver, oldUri) }.getOrDefault(false)
            if (deleted) {
                deletedCount++
            }
        }

        val keptCount = (managedFiles.size - deletedCount).coerceAtLeast(1)
        val finalSummary = evaluation.summary.copy(totalKept = keptCount)
        AutoBackupOutcome.Success(
            fileName = fileName,
            keptCount = keptCount,
            deletedCount = deletedCount,
            timestampMillis = nowMillis,
            retentionSummary = finalSummary
        )
    }

    private fun queryManagedBackups(
        context: Context,
        treeUri: Uri,
        treeDocId: String
    ): List<ManagedBackupFile> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        val result = mutableListOf<ManagedBackupFile>()
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    val lastMod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                    if (!docId.isNullOrBlank() && !name.isNullOrBlank() && isManagedAutoBackupFile(name)) {
                        result.add(
                            ManagedBackupFile(
                                documentId = docId,
                                displayName = name,
                                lastModifiedMillis = lastMod
                            )
                        )
                    }
                }
            }
        }
        return result
    }
}

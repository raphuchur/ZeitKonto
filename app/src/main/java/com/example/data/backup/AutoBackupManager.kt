package com.example.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ManagedBackupFile(
    val documentId: String,
    val displayName: String,
    val lastModifiedMillis: Long
)

sealed class AutoBackupOutcome {
    data class Success(
        val fileName: String,
        val keptCount: Int,
        val deletedCount: Int,
        val timestampMillis: Long
    ) : AutoBackupOutcome()

    data object PermissionLost : AutoBackupOutcome()
    data class Failure(val message: String) : AutoBackupOutcome()
}

object AutoBackupManager {

    const val AUTO_BACKUP_PREFIX = "ZeitKonto_AutoBackup_"
    const val AUTO_BACKUP_SUFFIX = ".json"
    const val MAX_RETAINED_BACKUPS = 7
    const val DAILY_BACKUP_INTERVAL_MILLIS = 24L * 60L * 60L * 1000L
    const val CHANGE_DEBOUNCE_MILLIS = 2_000L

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

    fun buildAutoBackupFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US)
        return "$AUTO_BACKUP_PREFIX${formatter.format(Date(nowMillis))}$AUTO_BACKUP_SUFFIX"
    }

    fun isManagedAutoBackupFile(displayName: String): Boolean {
        return displayName.startsWith(AUTO_BACKUP_PREFIX) &&
            displayName.endsWith(AUTO_BACKUP_SUFFIX, ignoreCase = true)
    }

    fun selectFilesToPrune(
        files: List<ManagedBackupFile>,
        maxKeep: Int = MAX_RETAINED_BACKUPS
    ): List<ManagedBackupFile> {
        val safeKeep = maxKeep.coerceAtLeast(1)
        val managed = files.filter { isManagedAutoBackupFile(it.displayName) }
        if (managed.size <= safeKeep) return emptyList()

        return managed
            .sortedWith(
                compareByDescending<ManagedBackupFile> { it.lastModifiedMillis }
                    .thenByDescending { it.displayName }
            )
            .drop(safeKeep)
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
        nowMillis: Long = System.currentTimeMillis()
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
        val filesToPrune = selectFilesToPrune(managedFiles, MAX_RETAINED_BACKUPS)
        var deletedCount = 0
        for (oldFile in filesToPrune) {
            val oldUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, oldFile.documentId)
            val deleted = runCatching { DocumentsContract.deleteDocument(resolver, oldUri) }.getOrDefault(false)
            if (deleted) {
                deletedCount++
            }
        }

        val keptCount = (managedFiles.size - deletedCount).coerceAtLeast(1)
        AutoBackupOutcome.Success(
            fileName = fileName,
            keptCount = keptCount,
            deletedCount = deletedCount,
            timestampMillis = nowMillis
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

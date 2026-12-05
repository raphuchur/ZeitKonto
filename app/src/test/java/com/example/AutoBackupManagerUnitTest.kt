package com.example

import com.example.data.backup.AutoBackupManager
import com.example.data.backup.ManagedBackupFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoBackupManagerUnitTest {

    @Test
    fun dailyBackupRespectsEnabledFolderAnd24HourInterval() {
        val now = 1_765_000_000_000L
        val folder = "content://com.android.externalstorage.documents/tree/primary%3ADocuments"
        val twentyThreeHoursAgo = now - (23L * 60L * 60L * 1000L)
        val twentyFourHoursAgo = now - (24L * 60L * 60L * 1000L)

        assertTrue(AutoBackupManager.shouldRunDailyBackup(true, folder, null, now))
        assertFalse(AutoBackupManager.shouldRunDailyBackup(true, folder, twentyThreeHoursAgo, now))
        assertTrue(AutoBackupManager.shouldRunDailyBackup(true, folder, twentyFourHoursAgo, now))
        assertFalse(AutoBackupManager.shouldRunDailyBackup(false, folder, null, now))
        assertFalse(AutoBackupManager.shouldRunDailyBackup(true, null, null, now))
        assertFalse(AutoBackupManager.shouldRunDailyBackup(true, "", null, now))
    }

    @Test
    fun managedFileFilterMatchesOnlyAutoBackupJsonFiles() {
        assertTrue(AutoBackupManager.isManagedAutoBackupFile("ZeitKonto_AutoBackup_2026-12-05_12-00-00.json"))
        assertTrue(AutoBackupManager.isManagedAutoBackupFile("ZeitKonto_AutoBackup_2026-12-05_12-00-00.JSON"))
        assertFalse(AutoBackupManager.isManagedAutoBackupFile("ZeitKonto_Backup_2026-12-05_12-00-00.json"))
        assertFalse(AutoBackupManager.isManagedAutoBackupFile("notes.json"))
        assertFalse(AutoBackupManager.isManagedAutoBackupFile("ZeitKonto_AutoBackup_2026-12-05.pdf"))
    }

    @Test
    fun selectFilesToPruneKeepsSevenNewestAndIgnoresUnrelatedFiles() {
        val managed = (1..9).map { index ->
            ManagedBackupFile(
                documentId = "doc_$index",
                displayName = "ZeitKonto_AutoBackup_2026-12-0${index}_10-00-00.json",
                lastModifiedMillis = index * 10_000L
            )
        }
        val unrelated = listOf(
            ManagedBackupFile("other_1", "personal_notes.txt", 1L),
            ManagedBackupFile("other_2", "ZeitKonto_Backup_manual.json", 2L)
        )

        val toPrune = AutoBackupManager.selectFilesToPrune(managed + unrelated, maxKeep = 7)
        assertEquals(2, toPrune.size)
        assertEquals(listOf("doc_2", "doc_1"), toPrune.map { it.documentId })
    }

    @Test
    fun generatedFileNameMatchesManagedPattern() {
        val fileName = AutoBackupManager.buildAutoBackupFileName(1_765_000_000_000L)
        assertTrue(AutoBackupManager.isManagedAutoBackupFile(fileName))
    }
}

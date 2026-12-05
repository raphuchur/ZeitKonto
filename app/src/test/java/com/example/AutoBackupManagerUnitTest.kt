package com.example

import com.example.data.backup.AutoBackupManager
import com.example.data.backup.GfsRetentionPolicy
import com.example.data.backup.ManagedBackupFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class AutoBackupManagerUnitTest {

    private val utc = TimeZone.getTimeZone("UTC")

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
    fun parseTimestampFromFileNameExtractsValidTimestampAndRejectsInvalid() {
        val parsed = AutoBackupManager.parseTimestampFromFileName(
            "ZeitKonto_AutoBackup_2026-12-05_14-30-15.json",
            timeZone = utc
        )
        assertNotNull(parsed)
        assertEquals(
            "ZeitKonto_AutoBackup_2026-12-05_14-30-15.json",
            AutoBackupManager.buildAutoBackupFileName(parsed!!, timeZone = utc)
        )
        assertNull(AutoBackupManager.parseTimestampFromFileName("notes.json", timeZone = utc))
    }

    @Test
    fun rapidSameDayEditsKeepFiveRecentAndPruneOlderSameDayCopies() {
        // 8 rapid edits on the same day -> only 5 newest should be kept (plus day/week/month are already satisfied by newest)
        val sameDayFiles = (1..8).map { hour ->
            ManagedBackupFile(
                documentId = "edit_$hour",
                displayName = String.format("ZeitKonto_AutoBackup_2026-12-05_%02d-00-00.json", hour),
                lastModifiedMillis = 1_000L // deliberately identical mtime to verify filename priority
            )
        }
        val unrelated = listOf(
            ManagedBackupFile("other_1", "personal_notes.txt", 1L),
            ManagedBackupFile("other_2", "ZeitKonto_Backup_manual.json", 2L)
        )

        val result = AutoBackupManager.evaluateGfsRetention(
            files = sameDayFiles + unrelated,
            policy = GfsRetentionPolicy(recentCount = 5, dailyCount = 7, weeklyCount = 4, monthlyCount = 12),
            timeZone = utc
        )

        assertEquals(listOf("edit_8", "edit_7", "edit_6", "edit_5", "edit_4"), result.keptFiles.map { it.documentId })
        assertEquals(listOf("edit_3", "edit_2", "edit_1"), result.filesToPrune.map { it.documentId })
        assertEquals(5, result.summary.totalKept)
        assertEquals(5, result.summary.recentKept)
        assertEquals(1, result.summary.dailyKept)
        assertEquals(1, result.summary.weeklyKept)
        assertEquals(1, result.summary.monthlyKept)
    }

    @Test
    fun gfsRetainsDailyWeeklyAndMonthlyCopiesAcrossFullYearAndPrunesExcess() {
        // Construct backups spanning 15 months (2025-10 through 2026-12) plus dense recent days & weeks
        val files = listOf(
            // 2026-12: 6 edits on Dec 5 (only top 5 kept) + 7 distinct days Dec 5..Nov 29
            backup("d1205_6", "2026-12-05_16-00-00"),
            backup("d1205_5", "2026-12-05_15-00-00"),
            backup("d1205_4", "2026-12-05_14-00-00"),
            backup("d1205_3", "2026-12-05_13-00-00"),
            backup("d1205_2", "2026-12-05_12-00-00"),
            backup("d1205_1_prune", "2026-12-05_11-00-00"),
            backup("d1204", "2026-12-04_18-00-00"),
            backup("d1203", "2026-12-03_18-00-00"),
            backup("d1202", "2026-12-02_18-00-00"),
            backup("d1201", "2026-12-01_18-00-00"),
            backup("d1130", "2026-11-30_18-00-00"),
            backup("d1129", "2026-11-29_18-00-00"), // 7th distinct day (ISO week 48)
            // Older days in week 48 -> should be pruned (daily cap 7 already reached, week 48 already covered by d1129)
            backup("d1128_prune", "2026-11-28_18-00-00"),
            // Distinct ISO weeks: week 47 & week 46 (with 2 entries in week 47; only newest kept)
            backup("w47_new", "2026-11-22_18-00-00"),
            backup("w47_old_prune", "2026-11-20_18-00-00"),
            backup("w46_new", "2026-11-15_18-00-00"),
            // 5th distinct ISO week in same month (Nov) -> exceeds 4 weeks and Nov already has a monthly copy -> pruned
            backup("w45_nov_prune", "2026-11-08_18-00-00"),
            // Monthly backups going back 14 months (Oct 2026 back to Oct 2025):
            // 12 months kept: 2026-12, 2026-11, 2026-10 .. 2026-01 (total 12 months)
            // 2025-12 and 2025-11 -> 13th and 14th months -> pruned!
            backup("m2026_10_new", "2026-10-25_18-00-00"),
            backup("m2026_10_old_prune", "2026-10-05_18-00-00"),
            backup("m2026_09", "2026-09-20_18-00-00"),
            backup("m2026_08", "2026-08-20_18-00-00"),
            backup("m2026_07", "2026-07-20_18-00-00"),
            backup("m2026_06", "2026-06-20_18-00-00"),
            backup("m2026_05", "2026-05-20_18-00-00"),
            backup("m2026_04", "2026-04-20_18-00-00"),
            backup("m2026_03", "2026-03-20_18-00-00"),
            backup("m2026_02", "2026-02-20_18-00-00"),
            backup("m2026_01", "2026-01-20_18-00-00"),
            backup("m2025_12_prune", "2025-12-20_18-00-00"),
            backup("m2025_11_prune", "2025-11-20_18-00-00")
        )

        val result = AutoBackupManager.evaluateGfsRetention(
            files = files,
            policy = AutoBackupManager.DEFAULT_RETENTION_POLICY,
            timeZone = utc
        )

        val prunedIds = result.filesToPrune.map { it.documentId }.toSet()
        val keptIds = result.keptFiles.map { it.documentId }.toSet()

        assertTrue("d1205_6" in keptIds)
        assertTrue("d1205_2" in keptIds)
        assertTrue("d1205_1_prune" in prunedIds)
        assertTrue("d1129" in keptIds)
        assertTrue("d1128_prune" in prunedIds)
        assertTrue("w47_new" in keptIds)
        assertTrue("w47_old_prune" in prunedIds)
        assertTrue("w46_new" in keptIds)
        assertTrue("w45_nov_prune" in prunedIds)
        assertTrue("m2026_10_new" in keptIds)
        assertTrue("m2026_10_old_prune" in prunedIds)
        assertTrue("m2026_01" in keptIds)
        assertTrue("m2025_12_prune" in prunedIds)
        assertTrue("m2025_11_prune" in prunedIds)

        assertEquals(5, result.summary.recentKept)
        assertEquals(7, result.summary.dailyKept)
        assertEquals(4, result.summary.weeklyKept)
        assertEquals(12, result.summary.monthlyKept)
        assertEquals(keptIds.size, result.summary.totalKept)
    }

    @Test
    fun generatedFileNameMatchesManagedPattern() {
        val fileName = AutoBackupManager.buildAutoBackupFileName(1_765_000_000_000L, timeZone = utc)
        assertTrue(AutoBackupManager.isManagedAutoBackupFile(fileName))
    }

    private fun backup(id: String, timestamp: String): ManagedBackupFile {
        return ManagedBackupFile(
            documentId = id,
            displayName = "ZeitKonto_AutoBackup_$timestamp.json",
            lastModifiedMillis = 0L
        )
    }
}

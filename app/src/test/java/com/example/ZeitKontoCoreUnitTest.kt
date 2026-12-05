package com.example

import com.example.data.backup.BackupManager
import com.example.data.local.EntrySource
import com.example.data.local.EntryType
import com.example.data.local.ThemeMode
import com.example.data.local.TimeEntryEntity
import com.example.data.preferences.ActiveClockSession
import com.example.data.preferences.AppPreferences
import com.example.util.DateTimeUtils
import com.example.util.YearMonthKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZeitKontoCoreUnitTest {

    @Test
    fun dateTimeUtils_formatsSignedDurationAndYearMonthCorrectly() {
        assertEquals("+7:30 Std.", DateTimeUtils.formatSignedHoursMinutes(450))
        assertEquals("−7:30 Std.", DateTimeUtils.formatSignedHoursMinutes(-450))
        assertEquals("0:00 Std.", DateTimeUtils.formatSignedHoursMinutes(0))
        assertEquals("01:05:09", DateTimeUtils.formatElapsedSeconds(3_909_000L))

        val dec2026 = YearMonthKey(2026, 12)
        assertEquals("2026-12", dec2026.toStorageString())
        assertEquals("Dezember 2026", dec2026.formatGermanLabel())
        assertEquals(YearMonthKey(2027, 1), dec2026.next())
        assertEquals(YearMonthKey(2026, 11), dec2026.previous())
    }

    @Test
    fun backupManager_roundTripPreservesEntriesAndSanitizesSdAndBreaks() {
        val epochDay = DateTimeUtils.ymdToEpochDay(2026, 12, 5)
        val entries = listOf(
            TimeEntryEntity(
                id = 1L,
                uuid = "work-1",
                type = EntryType.WORK.storageValue,
                dateEpochDay = epochDay,
                yearMonth = "2026-12",
                startTimeMinutes = 18 * 60,
                endTimeMinutes = 20 * 60 + 30,
                grossMinutes = 150,
                breakMinutes = 15,
                netMinutes = 135,
                signedMinutes = 135,
                note = "Homeoffice Abendschicht",
                source = EntrySource.MANUAL.storageValue,
                createdAtMillis = 1_700_000_000_000L,
                updatedAtMillis = 1_700_000_000_000L
            ),
            TimeEntryEntity(
                id = 2L,
                uuid = "sd-1",
                type = EntryType.SD_BOOKING.storageValue,
                dateEpochDay = epochDay,
                yearMonth = "2026-12",
                grossMinutes = 450,
                breakMinutes = 0,
                netMinutes = 450,
                signedMinutes = -450,
                note = "SD-Tag gebucht",
                source = EntrySource.SD.storageValue,
                createdAtMillis = 1_700_000_100_000L,
                updatedAtMillis = 1_700_000_100_000L
            )
        )
        val prefs = AppPreferences(
            activeSession = ActiveClockSession(startedAtMillis = 1_700_000_200_000L, note = "Unterwegs"),
            defaultSdMinutes = 450,
            defaultBreakMinutes = 15,
            themeMode = ThemeMode.DARK
        )

        val json = BackupManager.serializeBackup(
            entries = entries,
            preferences = prefs,
            appVersion = "1.0.0",
            nowMillis = 1_700_000_300_000L
        )
        val parsedResult = BackupManager.parseAndValidateBackup(json)
        assertTrue(parsedResult.isSuccess)

        val parsed = parsedResult.getOrThrow()
        assertEquals(2, parsed.entries.size)
        assertEquals(135, parsed.entries[0].signedMinutes)
        assertEquals(15, parsed.entries[0].breakMinutes)
        assertEquals(-450, parsed.entries[1].signedMinutes)
        assertEquals(0, parsed.entries[1].breakMinutes)
        assertEquals(ThemeMode.DARK, parsed.themeMode)
        assertEquals(450, parsed.defaultSdMinutes)
        assertEquals("Unterwegs", parsed.activeSession?.note)
    }

    @Test
    fun backupManager_rejectsInvalidJson() {
        val result = BackupManager.parseAndValidateBackup("{invalid json")
        assertTrue(result.isFailure)
    }
}

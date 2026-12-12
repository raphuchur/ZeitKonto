package com.example

import com.example.data.backup.BackupManager
import com.example.data.local.EntrySource
import com.example.data.local.EntryType
import com.example.data.local.ThemeMode
import com.example.data.local.TimeEntryEntity
import com.example.data.preferences.ActiveClockSession
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.UserProfile
import com.example.util.DateTimeUtils
import com.example.util.YearMonthKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertEquals(DateTimeUtils.ymdToEpochDay(2026, 12, 31), DateTimeUtils.endOfYearEpochDay(2026))
    }

    @Test
    fun backupManager_roundTripPreservesEntriesProfileAndSanitizesSdAndBreaks() {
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
            themeMode = ThemeMode.DARK,
            userProfile = UserProfile(
                name = "Max Mustermann",
                company = "Muster GmbH",
                department = "Entwicklung"
            )
        )

        val json = BackupManager.serializeBackup(
            entries = entries,
            preferences = prefs,
            appVersion = "1.4.0",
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
        assertEquals("Max Mustermann", parsed.userProfile.name)
        assertEquals("Muster GmbH", parsed.userProfile.company)
        assertEquals("Entwicklung", parsed.userProfile.department)
        assertEquals("Max Mustermann · Muster GmbH · Entwicklung", parsed.userProfile.summaryLine())
    }

    @Test
    fun backupManager_parsesLegacySchemaWithoutProfileFields() {
        val legacyJson = """
            {
              "schemaVersion": 1,
              "appName": "ZeitKonto",
              "appVersion": "1.3.2",
              "exportedAtMillis": 1700000300000,
              "settings": {
                "defaultSdMinutes": 450,
                "defaultBreakMinutes": 30,
                "themeMode": "SYSTEM"
              },
              "entries": []
            }
        """.trimIndent()

        val result = BackupManager.parseAndValidateBackup(legacyJson)
        assertTrue(result.isSuccess)
        val parsed = result.getOrThrow()
        assertFalse(parsed.userProfile.hasAnyData)
        assertEquals("", parsed.userProfile.summaryLine())
    }

    @Test
    fun backupManager_rejectsInvalidJson() {
        val result = BackupManager.parseAndValidateBackup("{invalid json")
        assertTrue(result.isFailure)
    }

    @Test
    fun widgetSizeTier_adaptsToCompactMediumAndLargeBounds() {
        assertEquals(
            com.example.widget.WidgetSizeTier.COMPACT,
            com.example.widget.ZeitKontoClockWidgetProvider.selectWidgetSizeTier(140, 60)
        )
        assertEquals(
            com.example.widget.WidgetSizeTier.COMPACT,
            com.example.widget.ZeitKontoClockWidgetProvider.selectWidgetSizeTier(220, 72)
        )
        assertEquals(
            com.example.widget.WidgetSizeTier.MEDIUM,
            com.example.widget.ZeitKontoClockWidgetProvider.selectWidgetSizeTier(210, 110)
        )
        assertEquals(
            com.example.widget.WidgetSizeTier.LARGE,
            com.example.widget.ZeitKontoClockWidgetProvider.selectWidgetSizeTier(270, 160)
        )
    }

    @Test
    fun widgetChronometerBase_computesElapsedOffsetAccurately() {
        val startedAt = 1_700_000_000_000L
        val nowWall = startedAt + 95_000L
        val nowElapsed = 500_000L

        assertEquals(
            405_000L,
            com.example.widget.ZeitKontoClockWidgetProvider.calculateChronometerBase(
                startedAtMillis = startedAt,
                nowWallMillis = nowWall,
                nowElapsedRealtime = nowElapsed
            )
        )
        assertEquals(
            nowElapsed,
            com.example.widget.ZeitKontoClockWidgetProvider.calculateChronometerBase(
                startedAtMillis = nowWall + 10_000L,
                nowWallMillis = nowWall,
                nowElapsedRealtime = nowElapsed
            )
        )
    }

    @Test
    fun breakPolicy_appliesGermanStatutoryMinimumBreakAndPreservesFixedOverrides() {
        // Bis zu 6 Stunden -> 0 Min.
        assertEquals(0, com.example.util.BreakPolicy.statutoryMinimumBreakMinutes(240)) // 4:00 Std.
        assertEquals(0, com.example.util.BreakPolicy.statutoryMinimumBreakMinutes(360)) // 6:00 Std.

        // Mehr als 6 bis 9 Stunden -> 30 Min.
        assertEquals(30, com.example.util.BreakPolicy.statutoryMinimumBreakMinutes(361)) // 6:01 Std.
        assertEquals(30, com.example.util.BreakPolicy.statutoryMinimumBreakMinutes(390)) // 6:30 Std.
        assertEquals(30, com.example.util.BreakPolicy.statutoryMinimumBreakMinutes(540)) // 9:00 Std.

        // Mehr als 9 Stunden -> 45 Min.
        assertEquals(45, com.example.util.BreakPolicy.statutoryMinimumBreakMinutes(541)) // 9:01 Std.
        assertEquals(45, com.example.util.BreakPolicy.statutoryMinimumBreakMinutes(600)) // 10:00 Std.

        // Auto vs. fixed resolution
        assertEquals(
            30,
            com.example.util.BreakPolicy.resolveDefaultBreakMinutes(
                com.example.util.BreakPolicy.AUTO_STATUTORY_BREAK,
                390
            )
        )
        assertEquals(
            0,
            com.example.util.BreakPolicy.resolveDefaultBreakMinutes(
                com.example.util.BreakPolicy.AUTO_STATUTORY_BREAK,
                240
            )
        )
        assertEquals(15, com.example.util.BreakPolicy.resolveDefaultBreakMinutes(15, 390))
        assertEquals(
            com.example.util.BreakPolicy.AUTO_STATUTORY_BREAK,
            com.example.util.BreakPolicy.sanitizeSetting(com.example.util.BreakPolicy.AUTO_STATUTORY_BREAK)
        )

        // Backup round-trip preserves automatic statutory setting
        val json = BackupManager.serializeBackup(
            entries = emptyList(),
            preferences = AppPreferences(defaultBreakMinutes = com.example.util.BreakPolicy.AUTO_STATUTORY_BREAK),
            appVersion = "2.2.0",
            nowMillis = 1_700_000_000_000L
        )
        val parsed = BackupManager.parseAndValidateBackup(json).getOrThrow()
        assertEquals(com.example.util.BreakPolicy.AUTO_STATUTORY_BREAK, parsed.defaultBreakMinutes)
    }

    @Test
    fun autoClockOutPolicy_triggersExactlyAt10Hours45Minutes() {
        val startedAt = 1_700_000_000_000L
        assertEquals(645, com.example.util.AutoClockOutPolicy.MAX_GROSS_SESSION_MINUTES)
        assertEquals(
            startedAt + (645L * 60_000L),
            com.example.util.AutoClockOutPolicy.computeAutoEndMillis(startedAt)
        )

        val oneSecondBefore = startedAt + (645L * 60_000L) - 1_000L
        val exactLimit = startedAt + (645L * 60_000L)
        val oneHourPast = exactLimit + (60L * 60_000L)

        assertFalse(com.example.util.AutoClockOutPolicy.isExpired(startedAt, oneSecondBefore))
        assertEquals(1_000L, com.example.util.AutoClockOutPolicy.remainingMillis(startedAt, oneSecondBefore))
        assertTrue(com.example.util.AutoClockOutPolicy.isExpired(startedAt, exactLimit))
        assertEquals(0L, com.example.util.AutoClockOutPolicy.remainingMillis(startedAt, exactLimit))
        assertTrue(com.example.util.AutoClockOutPolicy.isExpired(startedAt, oneHourPast))
    }

    @Test
    fun fullSdWorkDays_computesWholeDaysAndFormatsGermanSingularPlural() {
        // 7,5 h SD (450 Min.)
        assertEquals(0, DateTimeUtils.fullSdWorkDays(balanceMinutes = -120, sdDayMinutes = 450))
        assertEquals(0, DateTimeUtils.fullSdWorkDays(balanceMinutes = 0, sdDayMinutes = 450))
        assertEquals(0, DateTimeUtils.fullSdWorkDays(balanceMinutes = 360, sdDayMinutes = 450)) // 6 h -> 0 Tage
        assertEquals(1, DateTimeUtils.fullSdWorkDays(balanceMinutes = 450, sdDayMinutes = 450)) // 7,5 h -> 1 Tag
        assertEquals(1, DateTimeUtils.fullSdWorkDays(balanceMinutes = 540, sdDayMinutes = 450)) // 9 h -> 1 Tag
        assertEquals(2, DateTimeUtils.fullSdWorkDays(balanceMinutes = 900, sdDayMinutes = 450)) // 15 h -> 2 Tage

        // 8,0 h SD (480 Min.)
        assertEquals(0, DateTimeUtils.fullSdWorkDays(balanceMinutes = 450, sdDayMinutes = 480))
        assertEquals(1, DateTimeUtils.fullSdWorkDays(balanceMinutes = 480, sdDayMinutes = 480))

        assertEquals("0 Tage", DateTimeUtils.formatFullWorkDaysGerman(0))
        assertEquals("1 Tag", DateTimeUtils.formatFullWorkDaysGerman(1))
        assertEquals("2 Tage", DateTimeUtils.formatFullWorkDaysGerman(2))
    }

    @Test
    fun sdBookingNegativeBalanceCheck_detectsInsufficientBalanceAccurately() {
        // New booking: 10 h balance - 7.5 h SD = +2.5 h -> OK
        assertEquals(150, DateTimeUtils.balanceAfterSdBooking(600, 450))
        assertFalse(DateTimeUtils.willSdBookingCauseNegativeBalance(600, 450))

        // Exact balance: 7.5 h balance - 7.5 h SD = 0 -> OK (not negative)
        assertEquals(0, DateTimeUtils.balanceAfterSdBooking(450, 450))
        assertFalse(DateTimeUtils.willSdBookingCauseNegativeBalance(450, 450))

        // Insufficient balance: 6 h balance - 7.5 h SD = -1.5 h -> triggers warning
        assertEquals(-90, DateTimeUtils.balanceAfterSdBooking(360, 450))
        assertTrue(DateTimeUtils.willSdBookingCauseNegativeBalance(360, 450))

        // Already negative balance -> triggers warning
        assertEquals(-510, DateTimeUtils.balanceAfterSdBooking(-60, 450))
        assertTrue(DateTimeUtils.willSdBookingCauseNegativeBalance(-60, 450))

        // Editing existing -450 min SD entry: total balance +100 (pre-SD +550)
        assertEquals(70, DateTimeUtils.balanceAfterSdBooking(100, 480, existingEntrySignedMinutes = -450))
        assertFalse(DateTimeUtils.willSdBookingCauseNegativeBalance(100, 480, existingEntrySignedMinutes = -450))

        assertEquals(-50, DateTimeUtils.balanceAfterSdBooking(100, 600, existingEntrySignedMinutes = -450))
        assertTrue(DateTimeUtils.willSdBookingCauseNegativeBalance(100, 600, existingEntrySignedMinutes = -450))
    }
}

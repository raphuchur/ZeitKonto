package com.example.data.repository

import com.example.data.local.EntrySource
import com.example.data.local.EntryType
import com.example.data.local.ThemeMode
import com.example.data.local.TimeEntryDao
import com.example.data.local.TimeEntryEntity
import com.example.data.preferences.ActiveClockSession
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.preferences.UserProfile
import com.example.util.DateTimeUtils
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class TimeTrackerRepository(
    private val dao: TimeEntryDao,
    private val preferences: AppPreferencesRepository,
    private val onClockDataMutated: (suspend () -> Unit)? = null
) {

    val entriesFlow: Flow<List<TimeEntryEntity>> = dao.observeAllEntries()
    val preferencesFlow: Flow<AppPreferences> = preferences.preferencesFlow

    suspend fun getAllEntriesOnce(): List<TimeEntryEntity> = dao.getAllEntriesOnce()

    suspend fun getPreferencesSnapshot(): AppPreferences = preferences.getSnapshot()

    suspend fun clockIn(nowMillis: Long = System.currentTimeMillis(), note: String = "") {
        preferences.startActiveSession(nowMillis, note.trim())
        notifyClockDataMutated()
    }

    suspend fun updateActiveSessionNote(note: String) {
        preferences.updateActiveSessionNote(note)
    }

    suspend fun discardActiveSession() {
        preferences.clearActiveSession()
        notifyClockDataMutated()
    }

    suspend fun clockOutAndSave(
        startedAtMillis: Long,
        endedAtMillis: Long,
        grossMinutes: Int,
        breakMinutes: Int,
        note: String,
        startTimeMinutes: Int = DateTimeUtils.millisToMinutesOfDayLocal(startedAtMillis),
        endTimeMinutes: Int = DateTimeUtils.millisToMinutesOfDayLocal(endedAtMillis)
    ) {
        val safeGross = grossMinutes.coerceAtLeast(1)
        val safeBreak = breakMinutes.coerceIn(0, safeGross)
        val netMinutes = (safeGross - safeBreak).coerceAtLeast(0)
        val epochDay = DateTimeUtils.millisToEpochDayLocal(startedAtMillis)
        val yearMonth = DateTimeUtils.epochDayToYearMonth(epochDay).toStorageString()
        val now = System.currentTimeMillis()

        val entity = TimeEntryEntity(
            uuid = UUID.randomUUID().toString(),
            type = EntryType.WORK.storageValue,
            dateEpochDay = epochDay,
            yearMonth = yearMonth,
            startTimeMinutes = startTimeMinutes.coerceIn(0, 1439),
            endTimeMinutes = endTimeMinutes.coerceIn(0, 1439),
            grossMinutes = safeGross,
            breakMinutes = safeBreak,
            netMinutes = netMinutes,
            signedMinutes = netMinutes,
            note = note.trim(),
            source = EntrySource.CLOCK.storageValue,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.insert(entity)
        preferences.clearActiveSession()
        notifyClockDataMutated()
    }

    suspend fun savePendingAutoClockOut(
        startedAtMillis: Long,
        endedAtMillis: Long,
        grossMinutes: Int,
        breakMinutes: Int,
        note: String,
        startTimeMinutes: Int = DateTimeUtils.millisToMinutesOfDayLocal(startedAtMillis),
        endTimeMinutes: Int = DateTimeUtils.millisToMinutesOfDayLocal(endedAtMillis)
    ) {
        val safeGross = grossMinutes.coerceAtLeast(1)
        val safeBreak = breakMinutes.coerceIn(0, safeGross)
        val netMinutes = (safeGross - safeBreak).coerceAtLeast(0)
        val epochDay = DateTimeUtils.millisToEpochDayLocal(startedAtMillis)
        val yearMonth = DateTimeUtils.epochDayToYearMonth(epochDay).toStorageString()
        val now = System.currentTimeMillis()

        val entity = TimeEntryEntity(
            uuid = UUID.randomUUID().toString(),
            type = EntryType.WORK.storageValue,
            dateEpochDay = epochDay,
            yearMonth = yearMonth,
            startTimeMinutes = startTimeMinutes.coerceIn(0, 1439),
            endTimeMinutes = endTimeMinutes.coerceIn(0, 1439),
            grossMinutes = safeGross,
            breakMinutes = safeBreak,
            netMinutes = netMinutes,
            signedMinutes = netMinutes,
            note = note.trim(),
            source = EntrySource.CLOCK.storageValue,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.insert(entity)
        preferences.clearPendingAutoClockOut()
        notifyClockDataMutated()
    }

    suspend fun discardPendingAutoClockOut() {
        preferences.clearPendingAutoClockOut()
        notifyClockDataMutated()
    }

    suspend fun addWorkEntry(
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        grossMinutes: Int,
        breakMinutes: Int,
        note: String,
        source: EntrySource = EntrySource.MANUAL
    ) {
        val safeGross = grossMinutes.coerceAtLeast(1)
        val safeBreak = breakMinutes.coerceIn(0, safeGross)
        val netMinutes = (safeGross - safeBreak).coerceAtLeast(0)
        val yearMonth = DateTimeUtils.epochDayToYearMonth(dateEpochDay).toStorageString()
        val now = System.currentTimeMillis()

        dao.insert(
            TimeEntryEntity(
                uuid = UUID.randomUUID().toString(),
                type = EntryType.WORK.storageValue,
                dateEpochDay = dateEpochDay,
                yearMonth = yearMonth,
                startTimeMinutes = startTimeMinutes,
                endTimeMinutes = endTimeMinutes,
                grossMinutes = safeGross,
                breakMinutes = safeBreak,
                netMinutes = netMinutes,
                signedMinutes = netMinutes,
                note = note.trim(),
                source = source.storageValue,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        notifyClockDataMutated()
    }

    suspend fun addSdBooking(
        dateEpochDay: Long,
        durationMinutes: Int,
        note: String
    ) {
        val safeMinutes = durationMinutes.coerceAtLeast(1)
        val yearMonth = DateTimeUtils.epochDayToYearMonth(dateEpochDay).toStorageString()
        val now = System.currentTimeMillis()

        dao.insert(
            TimeEntryEntity(
                uuid = UUID.randomUUID().toString(),
                type = EntryType.SD_BOOKING.storageValue,
                dateEpochDay = dateEpochDay,
                yearMonth = yearMonth,
                startTimeMinutes = null,
                endTimeMinutes = null,
                grossMinutes = safeMinutes,
                breakMinutes = 0,
                netMinutes = safeMinutes,
                signedMinutes = -safeMinutes,
                note = note.trim().ifEmpty { "SD-Buchung" },
                source = EntrySource.SD.storageValue,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        notifyClockDataMutated()
    }

    suspend fun updateEntry(
        existing: TimeEntryEntity,
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        grossMinutes: Int,
        breakMinutes: Int,
        note: String
    ) {
        val isSd = existing.entryType == EntryType.SD_BOOKING
        val safeGross = grossMinutes.coerceAtLeast(1)
        val safeBreak = if (isSd) 0 else breakMinutes.coerceIn(0, safeGross)
        val netMinutes = (safeGross - safeBreak).coerceAtLeast(0)
        val signedMinutes = if (isSd) -netMinutes else netMinutes
        val yearMonth = DateTimeUtils.epochDayToYearMonth(dateEpochDay).toStorageString()

        dao.update(
            existing.copy(
                dateEpochDay = dateEpochDay,
                yearMonth = yearMonth,
                startTimeMinutes = if (isSd) null else startTimeMinutes,
                endTimeMinutes = if (isSd) null else endTimeMinutes,
                grossMinutes = safeGross,
                breakMinutes = safeBreak,
                netMinutes = netMinutes,
                signedMinutes = signedMinutes,
                note = note.trim().ifEmpty { if (isSd) "SD-Buchung" else "" },
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        notifyClockDataMutated()
    }

    suspend fun deleteEntry(id: Long) {
        dao.deleteById(id)
        notifyClockDataMutated()
    }

    suspend fun mergeImportedEntries(entries: List<TimeEntryEntity>): Int {
        val existingUuids = dao.getAllUuids().toHashSet()
        val newEntries = entries.filter { it.uuid !in existingUuids }.map { it.copy(id = 0L) }
        if (newEntries.isEmpty()) return 0
        val insertedIds = dao.insertAllIgnoreConflicts(newEntries)
        val count = insertedIds.count { it != -1L }
        if (count > 0) {
            notifyClockDataMutated()
        }
        return count
    }

    suspend fun replaceAllWithBackup(
        entries: List<TimeEntryEntity>,
        defaultSdMinutes: Int,
        defaultBreakMinutes: Int,
        themeMode: ThemeMode,
        activeSession: ActiveClockSession?,
        userProfile: UserProfile? = null
    ): Int {
        val cleanEntries = entries.map { it.copy(id = 0L) }
        dao.replaceAll(cleanEntries)
        preferences.applyRestoredSettings(
            defaultSdMinutes = defaultSdMinutes,
            defaultBreakMinutes = defaultBreakMinutes,
            themeMode = themeMode,
            activeSession = activeSession,
            userProfile = userProfile
        )
        notifyClockDataMutated()
        return cleanEntries.size
    }

    private suspend fun notifyClockDataMutated() {
        runCatching { onClockDataMutated?.invoke() }
    }

    suspend fun setDefaultSdMinutes(minutes: Int) = preferences.setDefaultSdMinutes(minutes)

    suspend fun setDefaultBreakMinutes(minutes: Int) = preferences.setDefaultBreakMinutes(minutes)

    suspend fun setThemeMode(themeMode: ThemeMode) = preferences.setThemeMode(themeMode)

    suspend fun setClockNotificationEnabled(enabled: Boolean) {
        preferences.setClockNotificationEnabled(enabled)
        notifyClockDataMutated()
    }

    suspend fun setUserProfile(name: String, company: String, department: String) =
        preferences.setUserProfile(name = name, company = company, department = department)

    suspend fun markProfilePromptShown() = preferences.markProfilePromptShown()

    suspend fun recordBackupTimestamp(millis: Long = System.currentTimeMillis()) =
        preferences.setLastBackupMillis(millis)

    suspend fun setAutoUpdateCheckEnabled(enabled: Boolean) =
        preferences.setAutoUpdateCheckEnabled(enabled)

    suspend fun setAutoUpdateIntervalMinutes(minutes: Int) =
        preferences.setAutoUpdateIntervalMinutes(minutes)

    suspend fun recordUpdateCheckTimestamp(millis: Long = System.currentTimeMillis()) =
        preferences.setLastUpdateCheckMillis(millis)

    suspend fun setDismissedUpdateVersion(version: String?) =
        preferences.setDismissedUpdateVersion(version)

    suspend fun setAutoBackupEnabled(enabled: Boolean) =
        preferences.setAutoBackupEnabled(enabled)

    suspend fun setAutoBackupFolder(treeUri: String, folderLabel: String, enable: Boolean = true) =
        preferences.setAutoBackupFolder(treeUri = treeUri, folderLabel = folderLabel, enable = enable)

    suspend fun clearAutoBackupFolder() =
        preferences.clearAutoBackupFolder()

    suspend fun recordAutoBackupResult(timestampMillis: Long, keptCount: Int) =
        preferences.recordAutoBackupResult(timestampMillis = timestampMillis, keptCount = keptCount)
}

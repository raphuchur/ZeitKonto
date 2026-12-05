package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.backup.BackupManager
import com.example.data.backup.ParsedBackup
import com.example.data.local.EntrySource
import com.example.data.local.EntryType
import com.example.data.local.ThemeMode
import com.example.data.local.TimeEntryEntity
import com.example.data.pdf.MonthlyPdfData
import com.example.data.pdf.MonthlyPdfExporter
import com.example.data.preferences.ActiveClockSession
import com.example.data.preferences.AppPreferences
import com.example.data.repository.TimeTrackerRepository
import com.example.util.DateTimeUtils
import com.example.util.YearMonthKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

enum class HistoryFilter {
    ALL,
    WORK,
    SD_BOOKING
}

data class MonthlySummary(
    val month: YearMonthKey,
    val entries: List<TimeEntryEntity>,
    val workMinutes: Int,
    val sdMinutes: Int,
    val netMinutes: Int,
    val cumulativeBalanceAtMonthEnd: Int
)

data class PendingImportPreview(
    val backup: ParsedBackup,
    val fileName: String
)

data class ShareRequest(
    val uri: Uri,
    val mimeType: String,
    val chooserTitle: String
)

data class TimeTrackerUiState(
    val isLoading: Boolean = true,
    val allEntries: List<TimeEntryEntity> = emptyList(),
    val filteredHistoryEntries: List<TimeEntryEntity> = emptyList(),
    val recentEntries: List<TimeEntryEntity> = emptyList(),
    val totalBalanceMinutes: Int = 0,
    val currentMonthNetMinutes: Int = 0,
    val activeSession: ActiveClockSession? = null,
    val defaultSdMinutes: Int = 450,
    val defaultBreakMinutes: Int = 0,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val lastBackupMillis: Long? = null,
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    val selectedMonth: YearMonthKey = YearMonthKey.current(),
    val monthlySummary: MonthlySummary = MonthlySummary(
        month = YearMonthKey.current(),
        entries = emptyList(),
        workMinutes = 0,
        sdMinutes = 0,
        netMinutes = 0,
        cumulativeBalanceAtMonthEnd = 0
    ),
    val pendingImport: PendingImportPreview? = null,
    val snackbarMessage: String? = null,
    val pendingShare: ShareRequest? = null,
    val isExportBusy: Boolean = false
)

class TimeTrackerViewModel(
    private val repository: TimeTrackerRepository
) : ViewModel() {

    private val selectedMonthFlow = MutableStateFlow(YearMonthKey.current())
    private val historyFilterFlow = MutableStateFlow(HistoryFilter.ALL)
    private val pendingImportFlow = MutableStateFlow<PendingImportPreview?>(null)
    private val snackbarMessageFlow = MutableStateFlow<String?>(null)
    private val pendingShareFlow = MutableStateFlow<ShareRequest?>(null)
    private val isExportBusyFlow = MutableStateFlow(false)

    private val coreDataFlow = combine(
        repository.entriesFlow,
        repository.preferencesFlow,
        selectedMonthFlow,
        historyFilterFlow
    ) { entries, prefs, selectedMonth, filter ->
        CoreUiInputs(entries, prefs, selectedMonth, filter)
    }

    private val transientUiFlow = combine(
        pendingImportFlow,
        snackbarMessageFlow,
        pendingShareFlow,
        isExportBusyFlow
    ) { pendingImport, snackbar, share, busy ->
        TransientUiInputs(pendingImport, snackbar, share, busy)
    }

    val uiState: StateFlow<TimeTrackerUiState> = combine(
        coreDataFlow,
        transientUiFlow
    ) { core, transient ->
        val entries = core.entries
        val prefs = core.prefs
        val totalBalance = entries.sumOf { it.signedMinutes }
        val currentMonthKey = YearMonthKey.current().toStorageString()
        val currentMonthNet = entries
            .filter { it.yearMonth == currentMonthKey }
            .sumOf { it.signedMinutes }

        val filteredHistory = when (core.filter) {
            HistoryFilter.ALL -> entries
            HistoryFilter.WORK -> entries.filter { it.entryType == EntryType.WORK }
            HistoryFilter.SD_BOOKING -> entries.filter { it.entryType == EntryType.SD_BOOKING }
        }

        val selectedMonthStorage = core.selectedMonth.toStorageString()
        val monthEntries = entries.filter { it.yearMonth == selectedMonthStorage }
        val monthWorkMinutes = monthEntries
            .filter { it.entryType == EntryType.WORK }
            .sumOf { it.netMinutes }
        val monthSdMinutes = monthEntries
            .filter { it.entryType == EntryType.SD_BOOKING }
            .sumOf { it.netMinutes }
        val monthNetMinutes = monthWorkMinutes - monthSdMinutes

        val endOfSelectedMonthEpochDay = DateTimeUtils.endOfMonthEpochDay(core.selectedMonth)
        val cumulativeBalanceAtMonthEnd = entries
            .filter { it.dateEpochDay <= endOfSelectedMonthEpochDay }
            .sumOf { it.signedMinutes }

        TimeTrackerUiState(
            isLoading = false,
            allEntries = entries,
            filteredHistoryEntries = filteredHistory,
            recentEntries = entries.take(5),
            totalBalanceMinutes = totalBalance,
            currentMonthNetMinutes = currentMonthNet,
            activeSession = prefs.activeSession,
            defaultSdMinutes = prefs.defaultSdMinutes,
            defaultBreakMinutes = prefs.defaultBreakMinutes,
            themeMode = prefs.themeMode,
            lastBackupMillis = prefs.lastBackupMillis,
            historyFilter = core.filter,
            selectedMonth = core.selectedMonth,
            monthlySummary = MonthlySummary(
                month = core.selectedMonth,
                entries = monthEntries,
                workMinutes = monthWorkMinutes,
                sdMinutes = monthSdMinutes,
                netMinutes = monthNetMinutes,
                cumulativeBalanceAtMonthEnd = cumulativeBalanceAtMonthEnd
            ),
            pendingImport = transient.pendingImport,
            snackbarMessage = transient.snackbarMessage,
            pendingShare = transient.pendingShare,
            isExportBusy = transient.isExportBusy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TimeTrackerUiState()
    )

    fun clockIn() {
        viewModelScope.launch {
            repository.clockIn(System.currentTimeMillis())
            snackbarMessageFlow.value = "Stempeluhr gestartet."
        }
    }

    fun updateActiveSessionNote(note: String) {
        viewModelScope.launch {
            repository.updateActiveSessionNote(note)
        }
    }

    fun discardActiveSession() {
        viewModelScope.launch {
            repository.discardActiveSession()
            snackbarMessageFlow.value = "Laufende Erfassung verworfen."
        }
    }

    fun clockOutAndSave(
        startedAtMillis: Long,
        endedAtMillis: Long,
        grossMinutes: Int,
        breakMinutes: Int,
        note: String,
        startTimeMinutes: Int = DateTimeUtils.millisToMinutesOfDayLocal(startedAtMillis),
        endTimeMinutes: Int = DateTimeUtils.millisToMinutesOfDayLocal(endedAtMillis)
    ) {
        viewModelScope.launch {
            repository.clockOutAndSave(
                startedAtMillis = startedAtMillis,
                endedAtMillis = endedAtMillis,
                grossMinutes = grossMinutes,
                breakMinutes = breakMinutes,
                note = note,
                startTimeMinutes = startTimeMinutes,
                endTimeMinutes = endTimeMinutes
            )
            val net = (grossMinutes - breakMinutes).coerceAtLeast(0)
            snackbarMessageFlow.value =
                "Ausgestempelt: ${DateTimeUtils.formatSignedHoursMinutes(net)} gutgeschrieben."
        }
    }

    fun addManualWorkEntry(
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        grossMinutes: Int,
        breakMinutes: Int,
        note: String
    ) {
        viewModelScope.launch {
            repository.addWorkEntry(
                dateEpochDay = dateEpochDay,
                startTimeMinutes = startTimeMinutes,
                endTimeMinutes = endTimeMinutes,
                grossMinutes = grossMinutes,
                breakMinutes = breakMinutes,
                note = note,
                source = EntrySource.MANUAL
            )
            val net = (grossMinutes - breakMinutes).coerceAtLeast(0)
            snackbarMessageFlow.value =
                "Arbeitszeit gespeichert (${DateTimeUtils.formatSignedHoursMinutes(net)})."
        }
    }

    fun addSdBooking(
        dateEpochDay: Long,
        durationMinutes: Int,
        note: String
    ) {
        viewModelScope.launch {
            repository.addSdBooking(
                dateEpochDay = dateEpochDay,
                durationMinutes = durationMinutes,
                note = note
            )
            snackbarMessageFlow.value =
                "SD gebucht (${DateTimeUtils.formatSignedHoursMinutes(-durationMinutes)})."
        }
    }

    fun updateEntry(
        existing: TimeEntryEntity,
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        grossMinutes: Int,
        breakMinutes: Int,
        note: String
    ) {
        viewModelScope.launch {
            repository.updateEntry(
                existing = existing,
                dateEpochDay = dateEpochDay,
                startTimeMinutes = startTimeMinutes,
                endTimeMinutes = endTimeMinutes,
                grossMinutes = grossMinutes,
                breakMinutes = breakMinutes,
                note = note
            )
            snackbarMessageFlow.value = "Buchung aktualisiert."
        }
    }

    fun deleteEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteEntry(id)
            snackbarMessageFlow.value = "Buchung gelöscht."
        }
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        historyFilterFlow.value = filter
    }

    fun selectPreviousMonth() {
        selectedMonthFlow.value = selectedMonthFlow.value.previous()
    }

    fun selectNextMonth() {
        selectedMonthFlow.value = selectedMonthFlow.value.next()
    }

    fun selectCurrentMonth() {
        selectedMonthFlow.value = YearMonthKey.current()
    }

    fun setDefaultSdMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.setDefaultSdMinutes(minutes)
            snackbarMessageFlow.value =
                "Standard-SD-Abzug auf ${DateTimeUtils.formatCompactHoursGerman(minutes)} gesetzt."
        }
    }

    fun setDefaultBreakMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.setDefaultBreakMinutes(minutes)
            snackbarMessageFlow.value = "Standard-Pausenabzug auf $minutes Min. gesetzt."
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun buildSuggestedPdfFileName(): String {
        val month = selectedMonthFlow.value.toStorageString()
        return "ZeitKonto_${month}.pdf"
    }

    fun buildSuggestedBackupFileName(): String {
        return "ZeitKonto_Backup_${DateTimeUtils.formatFileTimestamp()}.json"
    }

    fun exportMonthlyPdfToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            isExportBusyFlow.value = true
            try {
                val state = uiState.value
                val pdfBytes = withContext(Dispatchers.Default) {
                    MonthlyPdfExporter.generateMonthlyPdfBytes(buildPdfData(state))
                }
                withContext(Dispatchers.IO) {
                    BackupManager.writeBytesToUri(context, uri, pdfBytes)
                }
                snackbarMessageFlow.value = "Monats-PDF erfolgreich gespeichert."
            } catch (e: Exception) {
                snackbarMessageFlow.value = "PDF-Export fehlgeschlagen: ${e.localizedMessage ?: "Unbekannter Fehler"}"
            } finally {
                isExportBusyFlow.value = false
            }
        }
    }

    fun shareMonthlyPdf(context: Context) {
        viewModelScope.launch {
            isExportBusyFlow.value = true
            try {
                val state = uiState.value
                val pdfBytes = withContext(Dispatchers.Default) {
                    MonthlyPdfExporter.generateMonthlyPdfBytes(buildPdfData(state))
                }
                val fileName = buildSuggestedPdfFileName()
                val shareUri = withContext(Dispatchers.IO) {
                    BackupManager.createShareableExportUri(context, fileName, pdfBytes)
                }
                pendingShareFlow.value = ShareRequest(
                    uri = shareUri,
                    mimeType = "application/pdf",
                    chooserTitle = "Monatsübersicht PDF teilen"
                )
            } catch (e: Exception) {
                snackbarMessageFlow.value = "PDF konnte nicht geteilt werden: ${e.localizedMessage ?: "Unbekannter Fehler"}"
            } finally {
                isExportBusyFlow.value = false
            }
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            isExportBusyFlow.value = true
            try {
                val now = System.currentTimeMillis()
                val entries = repository.getAllEntriesOnce()
                val prefs = repository.getPreferencesSnapshot()
                val jsonBytes = withContext(Dispatchers.Default) {
                    BackupManager.serializeBackup(
                        entries = entries,
                        preferences = prefs,
                        appVersion = BuildConfig.VERSION_NAME,
                        nowMillis = now
                    ).toByteArray(StandardCharsets.UTF_8)
                }
                withContext(Dispatchers.IO) {
                    BackupManager.writeBytesToUri(context, uri, jsonBytes)
                }
                repository.recordBackupTimestamp(now)
                snackbarMessageFlow.value = "JSON-Backup mit ${entries.size} Einträgen gespeichert."
            } catch (e: Exception) {
                snackbarMessageFlow.value = "Backup fehlgeschlagen: ${e.localizedMessage ?: "Unbekannter Fehler"}"
            } finally {
                isExportBusyFlow.value = false
            }
        }
    }

    fun shareBackup(context: Context) {
        viewModelScope.launch {
            isExportBusyFlow.value = true
            try {
                val now = System.currentTimeMillis()
                val entries = repository.getAllEntriesOnce()
                val prefs = repository.getPreferencesSnapshot()
                val jsonBytes = withContext(Dispatchers.Default) {
                    BackupManager.serializeBackup(
                        entries = entries,
                        preferences = prefs,
                        appVersion = BuildConfig.VERSION_NAME,
                        nowMillis = now
                    ).toByteArray(StandardCharsets.UTF_8)
                }
                val fileName = buildSuggestedBackupFileName()
                val shareUri = withContext(Dispatchers.IO) {
                    BackupManager.createShareableExportUri(context, fileName, jsonBytes)
                }
                repository.recordBackupTimestamp(now)
                pendingShareFlow.value = ShareRequest(
                    uri = shareUri,
                    mimeType = "application/json",
                    chooserTitle = "ZeitKonto Backup teilen"
                )
            } catch (e: Exception) {
                snackbarMessageFlow.value = "Backup konnte nicht geteilt werden: ${e.localizedMessage ?: "Unbekannter Fehler"}"
            } finally {
                isExportBusyFlow.value = false
            }
        }
    }

    fun inspectBackupFromUri(context: Context, uri: Uri, displayName: String) {
        viewModelScope.launch {
            isExportBusyFlow.value = true
            try {
                val content = withContext(Dispatchers.IO) {
                    BackupManager.readTextFromUri(context, uri)
                }
                val parsed = withContext(Dispatchers.Default) {
                    BackupManager.parseAndValidateBackup(content)
                }
                parsed.onSuccess { backup ->
                    pendingImportFlow.value = PendingImportPreview(
                        backup = backup,
                        fileName = displayName
                    )
                }.onFailure { error ->
                    snackbarMessageFlow.value = "Ungültige Backup-Datei: ${error.localizedMessage ?: "Formatfehler"}"
                }
            } catch (e: Exception) {
                snackbarMessageFlow.value = "Backup konnte nicht gelesen werden: ${e.localizedMessage ?: "Lesefehler"}"
            } finally {
                isExportBusyFlow.value = false
            }
        }
    }

    fun confirmImport(replaceAll: Boolean) {
        val preview = pendingImportFlow.value ?: return
        viewModelScope.launch {
            isExportBusyFlow.value = true
            try {
                val backup = preview.backup
                val count = if (replaceAll) {
                    repository.replaceAllWithBackup(
                        entries = backup.entries,
                        defaultSdMinutes = backup.defaultSdMinutes,
                        defaultBreakMinutes = backup.defaultBreakMinutes,
                        themeMode = backup.themeMode,
                        activeSession = backup.activeSession
                    )
                } else {
                    repository.mergeImportedEntries(backup.entries)
                }
                pendingImportFlow.value = null
                snackbarMessageFlow.value = if (replaceAll) {
                    "Datenbank ersetzt: $count Einträge wiederhergestellt."
                } else {
                    "Zusammengeführt: $count neue Einträge übernommen."
                }
            } catch (e: Exception) {
                snackbarMessageFlow.value = "Import fehlgeschlagen: ${e.localizedMessage ?: "Unbekannter Fehler"}"
            } finally {
                isExportBusyFlow.value = false
            }
        }
    }

    fun dismissImportPreview() {
        pendingImportFlow.value = null
    }

    fun consumeSnackbar() {
        snackbarMessageFlow.value = null
    }

    fun consumeShareRequest() {
        pendingShareFlow.value = null
    }

    private fun buildPdfData(state: TimeTrackerUiState): MonthlyPdfData {
        return MonthlyPdfData(
            month = state.monthlySummary.month,
            entries = state.monthlySummary.entries,
            monthWorkMinutes = state.monthlySummary.workMinutes,
            monthSdMinutes = state.monthlySummary.sdMinutes,
            monthNetMinutes = state.monthlySummary.netMinutes,
            cumulativeBalanceAtMonthEnd = state.monthlySummary.cumulativeBalanceAtMonthEnd,
            currentTotalBalance = state.totalBalanceMinutes
        )
    }

    private data class CoreUiInputs(
        val entries: List<TimeEntryEntity>,
        val prefs: AppPreferences,
        val selectedMonth: YearMonthKey,
        val filter: HistoryFilter
    )

    private data class TransientUiInputs(
        val pendingImport: PendingImportPreview?,
        val snackbarMessage: String?,
        val pendingShare: ShareRequest?,
        val isExportBusy: Boolean
    )

    class Factory(private val repository: TimeTrackerRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TimeTrackerViewModel(repository) as T
        }
    }
}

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
import com.example.data.pdf.MonthlyPdfExporter
import com.example.data.pdf.PdfReportScope
import com.example.data.pdf.ReportPdfData
import com.example.data.preferences.ActiveClockSession
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.PendingAutoClockOut
import com.example.data.preferences.UserProfile
import com.example.data.repository.TimeTrackerRepository
import com.example.util.BreakPolicy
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
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Locale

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

data class ReportSummary(
    val scope: PdfReportScope = PdfReportScope.MONTH,
    val month: YearMonthKey = YearMonthKey.current(),
    val year: Int = YearMonthKey.current().year,
    val periodLabel: String = YearMonthKey.current().formatGermanLabel(),
    val entries: List<TimeEntryEntity> = emptyList(),
    val workMinutes: Int = 0,
    val sdMinutes: Int = 0,
    val netMinutes: Int = 0,
    val cumulativeBalanceAtPeriodEnd: Int = 0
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

data class PdfPreviewRequest(
    val file: File,
    val uri: Uri,
    val fileName: String,
    val title: String
)

data class TimeTrackerUiState(
    val isLoading: Boolean = true,
    val allEntries: List<TimeEntryEntity> = emptyList(),
    val filteredHistoryEntries: List<TimeEntryEntity> = emptyList(),
    val recentEntries: List<TimeEntryEntity> = emptyList(),
    val totalBalanceMinutes: Int = 0,
    val currentMonthNetMinutes: Int = 0,
    val activeSession: ActiveClockSession? = null,
    val pendingAutoClockOut: PendingAutoClockOut? = null,
    val defaultSdMinutes: Int = 450,
    val defaultBreakMinutes: Int = BreakPolicy.AUTO_STATUTORY_BREAK,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val clockNotificationEnabled: Boolean = true,
    val lastBackupMillis: Long? = null,
    val userProfile: UserProfile = UserProfile(),
    val shouldShowProfilePrompt: Boolean = false,
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    val reportScope: PdfReportScope = PdfReportScope.MONTH,
    val selectedMonth: YearMonthKey = YearMonthKey.current(),
    val selectedYear: Int = YearMonthKey.current().year,
    val monthlySummary: MonthlySummary = MonthlySummary(
        month = YearMonthKey.current(),
        entries = emptyList(),
        workMinutes = 0,
        sdMinutes = 0,
        netMinutes = 0,
        cumulativeBalanceAtMonthEnd = 0
    ),
    val reportSummary: ReportSummary = ReportSummary(),
    val pendingImport: PendingImportPreview? = null,
    val snackbarMessage: String? = null,
    val pendingShare: ShareRequest? = null,
    val pendingPdfPreview: PdfPreviewRequest? = null,
    val isExportBusy: Boolean = false
)

class TimeTrackerViewModel(
    private val repository: TimeTrackerRepository
) : ViewModel() {

    private val reportScopeFlow = MutableStateFlow(PdfReportScope.MONTH)
    private val selectedMonthFlow = MutableStateFlow(YearMonthKey.current())
    private val selectedYearFlow = MutableStateFlow(YearMonthKey.current().year)
    private val historyFilterFlow = MutableStateFlow(HistoryFilter.ALL)
    private val pendingImportFlow = MutableStateFlow<PendingImportPreview?>(null)
    private val snackbarMessageFlow = MutableStateFlow<String?>(null)
    private val pendingShareFlow = MutableStateFlow<ShareRequest?>(null)
    private val pendingPdfPreviewFlow = MutableStateFlow<PdfPreviewRequest?>(null)
    private val isExportBusyFlow = MutableStateFlow(false)

    private val reportPeriodFlow = combine(
        reportScopeFlow,
        selectedMonthFlow,
        selectedYearFlow
    ) { scope, month, year ->
        ReportPeriodSelection(scope = scope, month = month, year = year)
    }

    private val coreDataFlow = combine(
        repository.entriesFlow,
        repository.preferencesFlow,
        reportPeriodFlow,
        historyFilterFlow
    ) { entries, prefs, period, filter ->
        CoreUiInputs(entries, prefs, period, filter)
    }

    private val transientUiFlow = combine(
        pendingImportFlow,
        snackbarMessageFlow,
        pendingShareFlow,
        pendingPdfPreviewFlow,
        isExportBusyFlow
    ) { pendingImport, snackbar, share, pdfPreview, busy ->
        TransientUiInputs(pendingImport, snackbar, share, pdfPreview, busy)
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

        val selectedMonth = core.period.month
        val selectedYear = core.period.year
        val selectedMonthStorage = selectedMonth.toStorageString()
        val monthEntries = entries.filter { it.yearMonth == selectedMonthStorage }
        val monthWorkMinutes = monthEntries
            .filter { it.entryType == EntryType.WORK }
            .sumOf { it.netMinutes }
        val monthSdMinutes = monthEntries
            .filter { it.entryType == EntryType.SD_BOOKING }
            .sumOf { it.netMinutes }
        val monthNetMinutes = monthWorkMinutes - monthSdMinutes

        val endOfSelectedMonthEpochDay = DateTimeUtils.endOfMonthEpochDay(selectedMonth)
        val cumulativeBalanceAtMonthEnd = entries
            .filter { it.dateEpochDay <= endOfSelectedMonthEpochDay }
            .sumOf { it.signedMinutes }

        val monthlySummary = MonthlySummary(
            month = selectedMonth,
            entries = monthEntries,
            workMinutes = monthWorkMinutes,
            sdMinutes = monthSdMinutes,
            netMinutes = monthNetMinutes,
            cumulativeBalanceAtMonthEnd = cumulativeBalanceAtMonthEnd
        )

        val reportSummary = when (core.period.scope) {
            PdfReportScope.MONTH -> ReportSummary(
                scope = PdfReportScope.MONTH,
                month = selectedMonth,
                year = selectedYear,
                periodLabel = selectedMonth.formatGermanLabel(),
                entries = monthEntries,
                workMinutes = monthWorkMinutes,
                sdMinutes = monthSdMinutes,
                netMinutes = monthNetMinutes,
                cumulativeBalanceAtPeriodEnd = cumulativeBalanceAtMonthEnd
            )

            PdfReportScope.YEAR -> {
                val yearPrefix = String.format(Locale.US, "%04d-", selectedYear)
                val yearEntries = entries.filter { it.yearMonth.startsWith(yearPrefix) }
                val yearWorkMinutes = yearEntries
                    .filter { it.entryType == EntryType.WORK }
                    .sumOf { it.netMinutes }
                val yearSdMinutes = yearEntries
                    .filter { it.entryType == EntryType.SD_BOOKING }
                    .sumOf { it.netMinutes }
                val endOfYearEpochDay = DateTimeUtils.endOfYearEpochDay(selectedYear)
                val cumulativeAtYearEnd = entries
                    .filter { it.dateEpochDay <= endOfYearEpochDay }
                    .sumOf { it.signedMinutes }
                ReportSummary(
                    scope = PdfReportScope.YEAR,
                    month = selectedMonth,
                    year = selectedYear,
                    periodLabel = selectedYear.toString(),
                    entries = yearEntries,
                    workMinutes = yearWorkMinutes,
                    sdMinutes = yearSdMinutes,
                    netMinutes = yearWorkMinutes - yearSdMinutes,
                    cumulativeBalanceAtPeriodEnd = cumulativeAtYearEnd
                )
            }

            PdfReportScope.ALL -> {
                val allWorkMinutes = entries
                    .filter { it.entryType == EntryType.WORK }
                    .sumOf { it.netMinutes }
                val allSdMinutes = entries
                    .filter { it.entryType == EntryType.SD_BOOKING }
                    .sumOf { it.netMinutes }
                val dateRangeLabel = if (entries.isEmpty()) {
                    "Alle Buchungen"
                } else {
                    val minDay = entries.minOf { it.dateEpochDay }
                    val maxDay = entries.maxOf { it.dateEpochDay }
                    if (minDay == maxDay) {
                        DateTimeUtils.formatEpochDayGermanShort(minDay)
                    } else {
                        "${DateTimeUtils.formatEpochDayGermanShort(minDay)} – ${DateTimeUtils.formatEpochDayGermanShort(maxDay)}"
                    }
                }
                ReportSummary(
                    scope = PdfReportScope.ALL,
                    month = selectedMonth,
                    year = selectedYear,
                    periodLabel = dateRangeLabel,
                    entries = entries,
                    workMinutes = allWorkMinutes,
                    sdMinutes = allSdMinutes,
                    netMinutes = allWorkMinutes - allSdMinutes,
                    cumulativeBalanceAtPeriodEnd = totalBalance
                )
            }
        }

        TimeTrackerUiState(
            isLoading = false,
            allEntries = entries,
            filteredHistoryEntries = filteredHistory,
            recentEntries = entries.take(5),
            totalBalanceMinutes = totalBalance,
            currentMonthNetMinutes = currentMonthNet,
            activeSession = prefs.activeSession,
            pendingAutoClockOut = prefs.pendingAutoClockOut,
            defaultSdMinutes = prefs.defaultSdMinutes,
            defaultBreakMinutes = prefs.defaultBreakMinutes,
            themeMode = prefs.themeMode,
            clockNotificationEnabled = prefs.clockNotificationEnabled,
            lastBackupMillis = prefs.lastBackupMillis,
            userProfile = prefs.userProfile,
            shouldShowProfilePrompt = !prefs.profilePromptShown,
            historyFilter = core.filter,
            reportScope = core.period.scope,
            selectedMonth = selectedMonth,
            selectedYear = selectedYear,
            monthlySummary = monthlySummary,
            reportSummary = reportSummary,
            pendingImport = transient.pendingImport,
            snackbarMessage = transient.snackbarMessage,
            pendingShare = transient.pendingShare,
            pendingPdfPreview = transient.pendingPdfPreview,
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

    fun confirmPendingAutoClockOut(
        startedAtMillis: Long,
        endedAtMillis: Long,
        grossMinutes: Int,
        breakMinutes: Int,
        note: String,
        startTimeMinutes: Int = DateTimeUtils.millisToMinutesOfDayLocal(startedAtMillis),
        endTimeMinutes: Int = DateTimeUtils.millisToMinutesOfDayLocal(endedAtMillis)
    ) {
        viewModelScope.launch {
            repository.savePendingAutoClockOut(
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
                "Arbeitszeit übernommen: ${DateTimeUtils.formatSignedHoursMinutes(net)} gutgeschrieben."
        }
    }

    fun discardPendingAutoClockOut() {
        viewModelScope.launch {
            repository.discardPendingAutoClockOut()
            snackbarMessageFlow.value = "Automatische Erfassung verworfen."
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

    fun setReportScope(scope: PdfReportScope) {
        reportScopeFlow.value = scope
    }

    fun selectPreviousPeriod() {
        when (reportScopeFlow.value) {
            PdfReportScope.MONTH -> selectedMonthFlow.value = selectedMonthFlow.value.previous()
            PdfReportScope.YEAR -> selectedYearFlow.value = (selectedYearFlow.value - 1).coerceAtLeast(2000)
            PdfReportScope.ALL -> Unit
        }
    }

    fun selectNextPeriod() {
        when (reportScopeFlow.value) {
            PdfReportScope.MONTH -> selectedMonthFlow.value = selectedMonthFlow.value.next()
            PdfReportScope.YEAR -> selectedYearFlow.value = (selectedYearFlow.value + 1).coerceAtMost(2100)
            PdfReportScope.ALL -> Unit
        }
    }

    fun selectCurrentPeriod() {
        when (reportScopeFlow.value) {
            PdfReportScope.MONTH -> selectedMonthFlow.value = YearMonthKey.current()
            PdfReportScope.YEAR -> selectedYearFlow.value = YearMonthKey.current().year
            PdfReportScope.ALL -> Unit
        }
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
            snackbarMessageFlow.value = if (BreakPolicy.isAutomatic(minutes)) {
                "Standard-Pausenabzug auf gesetzliche Mindestpause gesetzt."
            } else {
                "Standard-Pausenabzug auf $minutes Min. gesetzt."
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setClockNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setClockNotificationEnabled(enabled)
            snackbarMessageFlow.value = if (enabled) {
                "Stempeluhr-Benachrichtigung aktiviert."
            } else {
                "Stempeluhr-Benachrichtigung deaktiviert."
            }
        }
    }

    fun saveUserProfile(
        name: String,
        company: String,
        department: String,
        showSnackbar: Boolean = true
    ) {
        viewModelScope.launch {
            repository.setUserProfile(
                name = name,
                company = company,
                department = department
            )
            if (showSnackbar) {
                val hasData = name.isNotBlank() || company.isNotBlank() || department.isNotBlank()
                snackbarMessageFlow.value = if (hasData) {
                    "PDF-Profildaten gespeichert."
                } else {
                    "PDF-Profildaten zurückgesetzt."
                }
            }
        }
    }

    fun dismissProfilePrompt() {
        viewModelScope.launch {
            repository.markProfilePromptShown()
        }
    }

    fun buildSuggestedPdfFileName(): String {
        return when (reportScopeFlow.value) {
            PdfReportScope.MONTH -> "ZeitKonto_${selectedMonthFlow.value.toStorageString()}.pdf"
            PdfReportScope.YEAR -> "ZeitKonto_Jahr_${selectedYearFlow.value}.pdf"
            PdfReportScope.ALL -> "ZeitKonto_Gesamt_${DateTimeUtils.formatFileDate()}.pdf"
        }
    }

    fun buildSuggestedBackupFileName(): String {
        return "ZeitKonto_Backup_${DateTimeUtils.formatFileTimestamp()}.json"
    }

    fun exportReportPdfToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            isExportBusyFlow.value = true
            try {
                val state = uiState.value
                val pdfBytes = withContext(Dispatchers.Default) {
                    MonthlyPdfExporter.generateReportPdfBytes(buildReportPdfData(state))
                }
                withContext(Dispatchers.IO) {
                    BackupManager.writeBytesToUri(context, uri, pdfBytes)
                }
                snackbarMessageFlow.value = when (state.reportSummary.scope) {
                    PdfReportScope.MONTH -> "Monats-PDF erfolgreich gespeichert."
                    PdfReportScope.YEAR -> "Jahres-PDF erfolgreich gespeichert."
                    PdfReportScope.ALL -> "Gesamt-PDF erfolgreich gespeichert."
                }
            } catch (e: Exception) {
                snackbarMessageFlow.value = "PDF-Export fehlgeschlagen: ${e.localizedMessage ?: "Unbekannter Fehler"}"
            } finally {
                isExportBusyFlow.value = false
            }
        }
    }

    fun shareReportPdf(context: Context) {
        viewModelScope.launch {
            isExportBusyFlow.value = true
            try {
                val state = uiState.value
                val pdfBytes = withContext(Dispatchers.Default) {
                    MonthlyPdfExporter.generateReportPdfBytes(buildReportPdfData(state))
                }
                val fileName = buildSuggestedPdfFileName()
                val shareUri = withContext(Dispatchers.IO) {
                    BackupManager.createShareableExportUri(context, fileName, pdfBytes)
                }
                val chooserTitle = when (state.reportSummary.scope) {
                    PdfReportScope.MONTH -> "Monatsübersicht PDF teilen"
                    PdfReportScope.YEAR -> "Jahresübersicht PDF teilen"
                    PdfReportScope.ALL -> "Gesamtübersicht PDF teilen"
                }
                pendingShareFlow.value = ShareRequest(
                    uri = shareUri,
                    mimeType = "application/pdf",
                    chooserTitle = chooserTitle
                )
            } catch (e: Exception) {
                snackbarMessageFlow.value = "PDF konnte nicht geteilt werden: ${e.localizedMessage ?: "Unbekannter Fehler"}"
            } finally {
                isExportBusyFlow.value = false
            }
        }
    }

    fun previewReportPdf(context: Context) {
        viewModelScope.launch {
            isExportBusyFlow.value = true
            try {
                val state = uiState.value
                val pdfBytes = withContext(Dispatchers.Default) {
                    MonthlyPdfExporter.generateReportPdfBytes(buildReportPdfData(state))
                }
                val fileName = buildSuggestedPdfFileName()
                val (file, uri) = withContext(Dispatchers.IO) {
                    BackupManager.createShareableExportFile(context, fileName, pdfBytes)
                }
                val previewTitle = when (state.reportSummary.scope) {
                    PdfReportScope.MONTH -> "Monatsübersicht · ${state.reportSummary.periodLabel}"
                    PdfReportScope.YEAR -> "Jahresübersicht · ${state.reportSummary.periodLabel}"
                    PdfReportScope.ALL -> "Gesamtübersicht"
                }
                pendingPdfPreviewFlow.value = PdfPreviewRequest(
                    file = file,
                    uri = uri,
                    fileName = fileName,
                    title = previewTitle
                )
            } catch (e: Exception) {
                snackbarMessageFlow.value = "PDF-Vorschau fehlgeschlagen: ${e.localizedMessage ?: "Unbekannter Fehler"}"
            } finally {
                isExportBusyFlow.value = false
            }
        }
    }

    fun dismissPdfPreview() {
        pendingPdfPreviewFlow.value = null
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
                        activeSession = backup.activeSession,
                        userProfile = backup.userProfile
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

    private fun buildReportPdfData(state: TimeTrackerUiState): ReportPdfData {
        val summary = state.reportSummary
        return ReportPdfData(
            scope = summary.scope,
            periodLabel = summary.periodLabel,
            entries = summary.entries,
            periodWorkMinutes = summary.workMinutes,
            periodSdMinutes = summary.sdMinutes,
            periodNetMinutes = summary.netMinutes,
            cumulativeBalanceAtPeriodEnd = summary.cumulativeBalanceAtPeriodEnd,
            currentTotalBalance = state.totalBalanceMinutes,
            userProfile = state.userProfile
        )
    }

    private data class ReportPeriodSelection(
        val scope: PdfReportScope,
        val month: YearMonthKey,
        val year: Int
    )

    private data class CoreUiInputs(
        val entries: List<TimeEntryEntity>,
        val prefs: AppPreferences,
        val period: ReportPeriodSelection,
        val filter: HistoryFilter
    )

    private data class TransientUiInputs(
        val pendingImport: PendingImportPreview?,
        val snackbarMessage: String?,
        val pendingShare: ShareRequest?,
        val pendingPdfPreview: PdfPreviewRequest?,
        val isExportBusy: Boolean
    )

    class Factory(private val repository: TimeTrackerRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TimeTrackerViewModel(repository) as T
        }
    }
}

package com.example.ui.backup

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.backup.AutoBackupManager
import com.example.data.backup.AutoBackupOutcome
import com.example.data.backup.BackupManager
import com.example.data.backup.RetentionSummary
import com.example.data.repository.TimeTrackerRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.nio.charset.StandardCharsets

data class AutoBackupUiState(
    val enabled: Boolean = false,
    val folderUri: String? = null,
    val folderLabel: String? = null,
    val lastAutoBackupMillis: Long? = null,
    val retainedBackupCount: Int = 0,
    val retentionSummary: RetentionSummary? = null,
    val hasFolderPermission: Boolean = false,
    val isRunning: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null
) {
    val isConfigured: Boolean
        get() = !folderUri.isNullOrBlank()

    val isPermissionLost: Boolean
        get() = isConfigured && !hasFolderPermission

    val isActivelyProtecting: Boolean
        get() = enabled && isConfigured && hasFolderPermission
}

class AutoBackupViewModel(
    private val appContext: Context,
    private val repository: TimeTrackerRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AutoBackupUiState())
    val uiState: StateFlow<AutoBackupUiState> = _uiState.asStateFlow()

    private val backupMutex = Mutex()

    init {
        observePreferences()
        observeDataChangesForAutoBackup()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            repository.preferencesFlow.collect { prefs ->
                val uriString = prefs.autoBackupTreeUri
                val hasPermission = checkPermission(uriString)
                _uiState.update { current ->
                    current.copy(
                        enabled = prefs.autoBackupEnabled,
                        folderUri = uriString,
                        folderLabel = prefs.autoBackupFolderLabel,
                        lastAutoBackupMillis = prefs.lastAutoBackupMillis,
                        retainedBackupCount = prefs.lastAutoBackupCount,
                        hasFolderPermission = hasPermission,
                        errorMessage = if (uriString.isNullOrBlank() || hasPermission) {
                            current.errorMessage
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }

    private fun observeDataChangesForAutoBackup() {
        viewModelScope.launch {
            val trackedSettingsFlow = repository.preferencesFlow
                .map { prefs ->
                    listOf(
                        prefs.defaultSdMinutes,
                        prefs.defaultBreakMinutes,
                        prefs.themeMode,
                        prefs.userProfile
                    )
                }
                .distinctUntilChanged()

            combine(repository.entriesFlow, trackedSettingsFlow) { entries, settings ->
                entries to settings
            }
                .distinctUntilChanged()
                .drop(1)
                .collectLatest {
                    delay(AutoBackupManager.CHANGE_DEBOUNCE_MILLIS)
                    val snapshot = repository.getPreferencesSnapshot()
                    if (snapshot.autoBackupEnabled && !snapshot.autoBackupTreeUri.isNullOrBlank()) {
                        executeBackup(showSuccessSnackbar = false)
                    }
                }
        }
    }

    fun runDailyBackupIfDue() {
        viewModelScope.launch {
            val snapshot = repository.getPreferencesSnapshot()
            val isDue = AutoBackupManager.shouldRunDailyBackup(
                enabled = snapshot.autoBackupEnabled,
                treeUri = snapshot.autoBackupTreeUri,
                lastAutoBackupMillis = snapshot.lastAutoBackupMillis
            )
            if (isDue) {
                executeBackup(showSuccessSnackbar = false)
            }
        }
    }

    fun refreshPermissionState() {
        val currentUri = _uiState.value.folderUri
        val hasPermission = checkPermission(currentUri)
        _uiState.update { it.copy(hasFolderPermission = hasPermission) }
    }

    fun onFolderSelected(treeUri: Uri) {
        viewModelScope.launch {
            val permissionTaken = runCatching {
                AutoBackupManager.takePersistableFolderPermission(appContext, treeUri)
            }
            if (permissionTaken.isFailure) {
                _uiState.update {
                    it.copy(
                        errorMessage = "Ordnerzugriff konnte nicht dauerhaft gespeichert werden.",
                        snackbarMessage = "Ordnerzugriff konnte nicht freigegeben werden."
                    )
                }
                return@launch
            }

            val label = AutoBackupManager.extractReadableFolderLabel(appContext, treeUri)
            repository.setAutoBackupFolder(
                treeUri = treeUri.toString(),
                folderLabel = label,
                enable = true
            )
            _uiState.update {
                it.copy(
                    hasFolderPermission = true,
                    errorMessage = null
                )
            }
            executeBackup(showSuccessSnackbar = true)
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoBackupEnabled(enabled)
            if (enabled) {
                val snapshot = repository.getPreferencesSnapshot()
                val uriString = snapshot.autoBackupTreeUri
                if (!uriString.isNullOrBlank() && checkPermission(uriString)) {
                    if (AutoBackupManager.shouldRunDailyBackup(
                            enabled = true,
                            treeUri = uriString,
                            lastAutoBackupMillis = snapshot.lastAutoBackupMillis
                        )
                    ) {
                        executeBackup(showSuccessSnackbar = false)
                    }
                }
            }
        }
    }

    fun runBackupNow() {
        viewModelScope.launch {
            executeBackup(showSuccessSnackbar = true)
        }
    }

    fun clearConfiguredFolder() {
        viewModelScope.launch {
            repository.clearAutoBackupFolder()
            _uiState.update {
                it.copy(
                    hasFolderPermission = false,
                    retentionSummary = null,
                    errorMessage = null,
                    snackbarMessage = "Automatischer Backup-Ordner entfernt."
                )
            }
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private suspend fun executeBackup(showSuccessSnackbar: Boolean) {
        backupMutex.withLock {
            val snapshot = repository.getPreferencesSnapshot()
            val uriString = snapshot.autoBackupTreeUri
            if (uriString.isNullOrBlank()) {
                if (showSuccessSnackbar) {
                    _uiState.update {
                        it.copy(snackbarMessage = "Bitte wähle zuerst einen lokalen Backup-Ordner.")
                    }
                }
                return
            }

            val treeUri = runCatching { Uri.parse(uriString) }.getOrNull()
            if (treeUri == null) {
                _uiState.update {
                    it.copy(
                        hasFolderPermission = false,
                        errorMessage = "Ungültiger Backup-Ordner. Bitte wähle den Ordner neu aus."
                    )
                }
                return
            }

            _uiState.update { it.copy(isRunning = true, errorMessage = null) }

            val nowMillis = System.currentTimeMillis()
            val jsonBytes = try {
                val entries = repository.getAllEntriesOnce()
                val json = BackupManager.serializeBackup(
                    entries = entries,
                    preferences = snapshot,
                    appVersion = BuildConfig.VERSION_NAME,
                    nowMillis = nowMillis
                )
                json.toByteArray(StandardCharsets.UTF_8)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        errorMessage = "Backup konnte nicht erstellt werden: ${e.localizedMessage ?: "Unbekannter Fehler"}",
                        snackbarMessage = if (showSuccessSnackbar) "Automatisches Backup fehlgeschlagen." else null
                    )
                }
                return
            }

            when (
                val outcome = AutoBackupManager.writeAutoBackup(
                    context = appContext,
                    treeUri = treeUri,
                    jsonBytes = jsonBytes,
                    nowMillis = nowMillis
                )
            ) {
                is AutoBackupOutcome.Success -> {
                    repository.recordAutoBackupResult(
                        timestampMillis = outcome.timestampMillis,
                        keptCount = outcome.keptCount
                    )
                    _uiState.update {
                        it.copy(
                            isRunning = false,
                            hasFolderPermission = true,
                            retentionSummary = outcome.retentionSummary,
                            errorMessage = null,
                            snackbarMessage = if (showSuccessSnackbar) {
                                "Automatisches Backup gespeichert (${outcome.keptCount} Kopien im GFS-Verlauf)."
                            } else {
                                it.snackbarMessage
                            }
                        )
                    }
                }

                AutoBackupOutcome.PermissionLost -> {
                    _uiState.update {
                        it.copy(
                            isRunning = false,
                            hasFolderPermission = false,
                            errorMessage = null,
                            snackbarMessage = if (showSuccessSnackbar) {
                                "Ordnerzugriff abgelaufen – bitte Backup-Ordner neu wählen."
                            } else {
                                it.snackbarMessage
                            }
                        )
                    }
                }

                is AutoBackupOutcome.Failure -> {
                    _uiState.update {
                        it.copy(
                            isRunning = false,
                            errorMessage = outcome.message,
                            snackbarMessage = if (showSuccessSnackbar) outcome.message else it.snackbarMessage
                        )
                    }
                }
            }
        }
    }

    private fun checkPermission(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return runCatching {
            AutoBackupManager.hasWritePermission(appContext, Uri.parse(uriString))
        }.getOrDefault(false)
    }

    class Factory(
        private val appContext: Context,
        private val repository: TimeTrackerRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AutoBackupViewModel::class.java)) {
                return AutoBackupViewModel(appContext, repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

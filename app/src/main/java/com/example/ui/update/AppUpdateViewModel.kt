package com.example.ui.update

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.repository.TimeTrackerRepository
import com.example.data.update.AppUpdateManager
import com.example.data.update.ReleaseChangelogEntry
import com.example.data.update.ReleaseUpdateInfo
import com.example.data.update.UpdateCheckResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed class UpdateStatus {
    data object Idle : UpdateStatus()
    data class Checking(val isManual: Boolean) : UpdateStatus()
    data class UpToDate(val latestVersion: String?) : UpdateStatus()
    data class UpdateAvailable(val release: ReleaseUpdateInfo) : UpdateStatus()
    data class Downloading(
        val release: ReleaseUpdateInfo,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateStatus() {
        val progressFraction: Float?
            get() = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
    }

    data class ReadyToInstall(
        val release: ReleaseUpdateInfo,
        val apkFile: File,
        val needsInstallPermission: Boolean
    ) : UpdateStatus()

    data class Error(
        val message: String,
        val release: ReleaseUpdateInfo? = null
    ) : UpdateStatus()
}

data class ChangelogHistoryState(
    val isSheetOpen: Boolean = false,
    val isLoading: Boolean = false,
    val entries: List<ReleaseChangelogEntry> = AppUpdateManager.LOCAL_FALLBACK_CHANGELOG,
    val isOfflineFallback: Boolean = true
)

data class AppUpdateUiState(
    val installedVersion: String = BuildConfig.VERSION_NAME,
    val autoUpdateCheckEnabled: Boolean = true,
    val autoUpdateIntervalMinutes: Int = AppUpdateManager.DEFAULT_AUTO_UPDATE_INTERVAL_MINUTES,
    val lastUpdateCheckMillis: Long? = null,
    val dismissedUpdateVersion: String? = null,
    val status: UpdateStatus = UpdateStatus.Idle,
    val showUpdateSheet: Boolean = false,
    val pendingInstallFile: File? = null,
    val snackbarMessage: String? = null,
    val changelogHistory: ChangelogHistoryState = ChangelogHistoryState()
) {
    val activeRelease: ReleaseUpdateInfo?
        get() = when (val s = status) {
            is UpdateStatus.UpdateAvailable -> s.release
            is UpdateStatus.Downloading -> s.release
            is UpdateStatus.ReadyToInstall -> s.release
            is UpdateStatus.Error -> s.release
            else -> null
        }

    val bannerRelease: ReleaseUpdateInfo?
        get() {
            val release = activeRelease ?: return null
            return if (release.versionName != dismissedUpdateVersion) release else null
        }

    val isChecking: Boolean
        get() = status is UpdateStatus.Checking
}

class AppUpdateViewModel(
    private val repository: TimeTrackerRepository,
    private val updateManager: AppUpdateManager = AppUpdateManager()
) : ViewModel() {

    private val statusFlow = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    private val showUpdateSheetFlow = MutableStateFlow(false)
    private val pendingInstallFileFlow = MutableStateFlow<File?>(null)
    private val snackbarMessageFlow = MutableStateFlow<String?>(null)
    private val changelogHistoryFlow = MutableStateFlow(ChangelogHistoryState())

    private var hasRunStartupCleanup = false
    private var lastAutoAttemptMillis: Long? = null
    private var hasFetchedRemoteHistory = false
    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var historyJob: Job? = null

    private data class CoreUpdateState(
        val status: UpdateStatus,
        val showSheet: Boolean,
        val pendingInstall: File?,
        val snackbar: String?,
        val history: ChangelogHistoryState
    )

    private val coreStateFlow = combine(
        statusFlow,
        showUpdateSheetFlow,
        pendingInstallFileFlow,
        snackbarMessageFlow,
        changelogHistoryFlow
    ) { status, showSheet, pendingInstall, snackbar, history ->
        CoreUpdateState(
            status = status,
            showSheet = showSheet,
            pendingInstall = pendingInstall,
            snackbar = snackbar,
            history = history
        )
    }

    val uiState: StateFlow<AppUpdateUiState> = combine(
        repository.preferencesFlow,
        coreStateFlow
    ) { prefs, core ->
        AppUpdateUiState(
            installedVersion = BuildConfig.VERSION_NAME,
            autoUpdateCheckEnabled = prefs.autoUpdateCheckEnabled,
            autoUpdateIntervalMinutes = prefs.autoUpdateIntervalMinutes,
            lastUpdateCheckMillis = prefs.lastUpdateCheckMillis,
            dismissedUpdateVersion = prefs.dismissedUpdateVersion,
            status = core.status,
            showUpdateSheet = core.showSheet,
            pendingInstallFile = core.pendingInstall,
            snackbarMessage = core.snackbar,
            changelogHistory = core.history
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUpdateUiState()
    )

    fun runDailyCheckIfDue(context: Context) {
        runAutoCheckIfDue(context)
    }

    fun runAutoCheckIfDue(context: Context) {
        val appContext = context.applicationContext
        val shouldCleanup = !hasRunStartupCleanup
        if (shouldCleanup) {
            hasRunStartupCleanup = true
        }

        viewModelScope.launch {
            if (shouldCleanup) {
                withContext(Dispatchers.IO) {
                    AppUpdateManager.cleanupAppCaches(appContext)
                }
            }
            if (statusFlow.value is UpdateStatus.Checking ||
                statusFlow.value is UpdateStatus.Downloading
            ) {
                return@launch
            }
            val prefs = repository.getPreferencesSnapshot()
            val now = System.currentTimeMillis()
            val lastReferenceMillis = listOfNotNull(
                prefs.lastUpdateCheckMillis,
                lastAutoAttemptMillis
            ).maxOrNull()

            if (AppUpdateManager.shouldRunAutoUpdateCheck(
                    autoEnabled = prefs.autoUpdateCheckEnabled,
                    lastCheckMillis = lastReferenceMillis,
                    intervalMinutes = prefs.autoUpdateIntervalMinutes,
                    nowMillis = now
                )
            ) {
                lastAutoAttemptMillis = now
                executeUpdateCheck(isManual = false)
            }
        }
    }

    fun checkForUpdateManually() {
        executeUpdateCheck(isManual = true)
    }

    private fun executeUpdateCheck(isManual: Boolean) {
        if (statusFlow.value is UpdateStatus.Downloading) return
        checkJob?.cancel()
        checkJob = viewModelScope.launch {
            statusFlow.value = UpdateStatus.Checking(isManual = isManual)
            val fetchResult = updateManager.fetchReleasesAndCheckUpdate(BuildConfig.VERSION_NAME)
            val now = System.currentTimeMillis()

            if (fetchResult.allReleases.isNotEmpty()) {
                hasFetchedRemoteHistory = true
                changelogHistoryFlow.value = changelogHistoryFlow.value.copy(
                    entries = fetchResult.allReleases,
                    isOfflineFallback = false,
                    isLoading = false
                )
            }

            when (val result = fetchResult.updateResult) {
                is UpdateCheckResult.UpdateAvailable -> {
                    repository.recordUpdateCheckTimestamp(now)
                    if (isManual) {
                        repository.setDismissedUpdateVersion(null)
                    }
                    statusFlow.value = UpdateStatus.UpdateAvailable(result.release)
                    if (isManual) {
                        showUpdateSheetFlow.value = true
                    }
                }

                is UpdateCheckResult.UpToDate -> {
                    repository.recordUpdateCheckTimestamp(now)
                    statusFlow.value = UpdateStatus.UpToDate(result.latestVersion)
                    if (isManual) {
                        snackbarMessageFlow.value =
                            "ZeitKonto ist bereits aktuell (v${BuildConfig.VERSION_NAME})."
                    }
                }

                is UpdateCheckResult.Failure -> {
                    if (isManual) {
                        statusFlow.value = UpdateStatus.Error(result.message)
                        snackbarMessageFlow.value = result.message
                    } else {
                        // Fail silently on background daily startup check so offline usage stays calm
                        statusFlow.value = UpdateStatus.Idle
                    }
                }
            }
        }
    }

    fun openChangelogHistory() {
        changelogHistoryFlow.value = changelogHistoryFlow.value.copy(isSheetOpen = true)
        if (!hasFetchedRemoteHistory) {
            refreshChangelogHistory()
        }
    }

    fun refreshChangelogHistory() {
        historyJob?.cancel()
        historyJob = viewModelScope.launch {
            changelogHistoryFlow.value = changelogHistoryFlow.value.copy(isLoading = true)
            val fetchResult = updateManager.fetchReleasesAndCheckUpdate(BuildConfig.VERSION_NAME)
            if (fetchResult.allReleases.isNotEmpty()) {
                hasFetchedRemoteHistory = true
                changelogHistoryFlow.value = changelogHistoryFlow.value.copy(
                    isLoading = false,
                    entries = fetchResult.allReleases,
                    isOfflineFallback = false
                )
            } else {
                changelogHistoryFlow.value = changelogHistoryFlow.value.copy(
                    isLoading = false,
                    entries = AppUpdateManager.LOCAL_FALLBACK_CHANGELOG,
                    isOfflineFallback = true
                )
            }
        }
    }

    fun closeChangelogHistory() {
        changelogHistoryFlow.value = changelogHistoryFlow.value.copy(isSheetOpen = false)
    }

    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoUpdateCheckEnabled(enabled)
            if (enabled) {
                lastAutoAttemptMillis = null
            }
        }
    }

    fun setAutoUpdateIntervalMinutes(minutes: Int, context: Context) {
        val safe = AppUpdateManager.sanitizeUpdateIntervalMinutes(minutes)
        viewModelScope.launch {
            repository.setAutoUpdateIntervalMinutes(safe)
            lastAutoAttemptMillis = null
            snackbarMessageFlow.value =
                "Update-Prüfung auf alle ${AppUpdateManager.formatUpdateIntervalGerman(safe)} eingestellt."
            runAutoCheckIfDue(context)
        }
    }

    fun openUpdateSheet() {
        if (uiState.value.activeRelease != null) {
            showUpdateSheetFlow.value = true
        }
    }

    /**
     * Closes the update sheet and immediately deletes any downloaded-but-uninstalled APK
     * from `cacheDir/updates/` so the app does not retain unused installer files.
     */
    fun closeUpdateSheet(context: Context) {
        showUpdateSheetFlow.value = false
        val appContext = context.applicationContext
        when (val current = statusFlow.value) {
            is UpdateStatus.ReadyToInstall -> {
                statusFlow.value = UpdateStatus.UpdateAvailable(current.release)
                viewModelScope.launch(Dispatchers.IO) {
                    AppUpdateManager.cleanupCachedUpdates(appContext)
                }
            }

            is UpdateStatus.Error -> {
                current.release?.let { statusFlow.value = UpdateStatus.UpdateAvailable(it) }
                viewModelScope.launch(Dispatchers.IO) {
                    AppUpdateManager.cleanupCachedUpdates(appContext)
                }
            }

            else -> Unit
        }
    }

    fun dismissBannerForCurrentRelease() {
        val version = uiState.value.activeRelease?.versionName ?: return
        viewModelScope.launch {
            repository.setDismissedUpdateVersion(version)
        }
    }

    fun startDownloadAndInstall(context: Context) {
        val release = uiState.value.activeRelease ?: return
        val appContext = context.applicationContext

        // If APK is already downloaded and valid, jump directly to install
        val currentStatus = statusFlow.value
        if (currentStatus is UpdateStatus.ReadyToInstall &&
            currentStatus.release.versionName == release.versionName &&
            currentStatus.apkFile.exists() &&
            currentStatus.apkFile.length() > 0L
        ) {
            triggerInstall(appContext)
            return
        }

        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            statusFlow.value = UpdateStatus.Downloading(
                release = release,
                downloadedBytes = 0L,
                totalBytes = release.apkSizeBytes
            )

            try {
                val downloadResult = updateManager.downloadApk(
                    context = appContext,
                    release = release,
                    onProgress = { downloaded, total ->
                        statusFlow.value = UpdateStatus.Downloading(
                            release = release,
                            downloadedBytes = downloaded,
                            totalBytes = total
                        )
                    }
                )

                downloadResult.onSuccess { apkFile ->
                    val canInstall = AppUpdateManager.canInstallPackages(appContext)
                    statusFlow.value = UpdateStatus.ReadyToInstall(
                        release = release,
                        apkFile = apkFile,
                        needsInstallPermission = !canInstall
                    )
                    if (canInstall) {
                        pendingInstallFileFlow.value = apkFile
                    }
                }.onFailure { error ->
                    statusFlow.value = UpdateStatus.Error(
                        message = error.localizedMessage ?: "Download fehlgeschlagen.",
                        release = release
                    )
                }
            } catch (e: CancellationException) {
                statusFlow.value = UpdateStatus.UpdateAvailable(release)
                throw e
            }
        }
    }

    fun cancelDownload(context: Context) {
        val release = uiState.value.activeRelease
        val appContext = context.applicationContext
        downloadJob?.cancel()
        downloadJob = null
        if (release != null) {
            statusFlow.value = UpdateStatus.UpdateAvailable(release)
        }
        viewModelScope.launch(Dispatchers.IO) {
            AppUpdateManager.cleanupCachedUpdates(appContext)
        }
    }

    fun triggerInstall(context: Context) {
        val current = statusFlow.value as? UpdateStatus.ReadyToInstall ?: return
        if (!current.apkFile.exists()) {
            statusFlow.value = UpdateStatus.UpdateAvailable(current.release)
            return
        }
        val canInstall = AppUpdateManager.canInstallPackages(context)
        if (canInstall) {
            statusFlow.value = current.copy(needsInstallPermission = false)
            pendingInstallFileFlow.value = current.apkFile
        } else {
            statusFlow.value = current.copy(needsInstallPermission = true)
        }
    }

    fun refreshInstallPermissionState(context: Context) {
        val current = statusFlow.value as? UpdateStatus.ReadyToInstall ?: return
        if (!current.apkFile.exists()) {
            statusFlow.value = UpdateStatus.UpdateAvailable(current.release)
            return
        }
        val canInstall = AppUpdateManager.canInstallPackages(context)
        if (current.needsInstallPermission && canInstall) {
            statusFlow.value = current.copy(needsInstallPermission = false)
        }
    }

    fun consumeInstallRequest() {
        pendingInstallFileFlow.value = null
    }

    fun consumeSnackbar() {
        snackbarMessageFlow.value = null
    }

    class Factory(
        private val repository: TimeTrackerRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppUpdateViewModel(repository = repository) as T
        }
    }
}

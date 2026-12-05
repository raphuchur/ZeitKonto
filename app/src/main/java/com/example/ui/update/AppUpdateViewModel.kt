package com.example.ui.update

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.repository.TimeTrackerRepository
import com.example.data.update.AppUpdateManager
import com.example.data.update.ReleaseUpdateInfo
import com.example.data.update.UpdateCheckResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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

data class AppUpdateUiState(
    val installedVersion: String = BuildConfig.VERSION_NAME,
    val autoUpdateCheckEnabled: Boolean = true,
    val lastUpdateCheckMillis: Long? = null,
    val dismissedUpdateVersion: String? = null,
    val status: UpdateStatus = UpdateStatus.Idle,
    val showUpdateSheet: Boolean = false,
    val pendingInstallFile: File? = null,
    val snackbarMessage: String? = null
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

    private var hasTriggeredDailyCheck = false
    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    val uiState: StateFlow<AppUpdateUiState> = combine(
        repository.preferencesFlow,
        statusFlow,
        showUpdateSheetFlow,
        pendingInstallFileFlow,
        snackbarMessageFlow
    ) { prefs, status, showSheet, pendingInstall, snackbar ->
        AppUpdateUiState(
            installedVersion = BuildConfig.VERSION_NAME,
            autoUpdateCheckEnabled = prefs.autoUpdateCheckEnabled,
            lastUpdateCheckMillis = prefs.lastUpdateCheckMillis,
            dismissedUpdateVersion = prefs.dismissedUpdateVersion,
            status = status,
            showUpdateSheet = showSheet,
            pendingInstallFile = pendingInstall,
            snackbarMessage = snackbar
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUpdateUiState()
    )

    fun runDailyCheckIfDue(context: Context) {
        if (hasTriggeredDailyCheck) return
        hasTriggeredDailyCheck = true

        viewModelScope.launch {
            AppUpdateManager.cleanupCachedUpdates(context.applicationContext)
            val prefs = repository.getPreferencesSnapshot()
            if (AppUpdateManager.shouldRunDailyCheck(
                    autoEnabled = prefs.autoUpdateCheckEnabled,
                    lastCheckMillis = prefs.lastUpdateCheckMillis
                )
            ) {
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
            val result = updateManager.checkForUpdate(BuildConfig.VERSION_NAME)
            val now = System.currentTimeMillis()

            when (result) {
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

    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoUpdateCheckEnabled(enabled)
        }
    }

    fun openUpdateSheet() {
        if (uiState.value.activeRelease != null) {
            showUpdateSheetFlow.value = true
        }
    }

    fun closeUpdateSheet() {
        showUpdateSheetFlow.value = false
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

    fun cancelDownload() {
        val release = uiState.value.activeRelease
        downloadJob?.cancel()
        downloadJob = null
        if (release != null) {
            statusFlow.value = UpdateStatus.UpdateAvailable(release)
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

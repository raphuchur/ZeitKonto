package com.example.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.EntryType
import com.example.data.local.TimeEntryEntity
import com.example.data.update.AppUpdateManager
import com.example.notification.ClockNotificationManager
import com.example.sync.ClockSystemSync
import com.example.ui.components.ChangelogHistorySheet
import com.example.ui.components.ClockOutConfirmationSheet
import com.example.ui.components.PdfPreviewDialog
import com.example.ui.components.ProfileOnboardingDialog
import com.example.ui.components.SdBookingSheet
import com.example.ui.components.UpdateDetailsSheet
import com.example.ui.components.WorkEntrySheet
import com.example.util.AutoClockOutPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.ui.screens.BackupSettingsScreen
import com.example.ui.screens.ClockScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MonthReportScreen
import com.example.ui.backup.AutoBackupViewModel
import com.example.ui.theme.ZeitKontoTheme
import com.example.ui.update.AppUpdateViewModel

private enum class ZeitKontoTab(
    val labelRes: Int,
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    CLOCK(
        labelRes = R.string.nav_clock,
        titleRes = R.string.app_name,
        selectedIcon = Icons.Filled.Schedule,
        unselectedIcon = Icons.Outlined.Schedule,
        tag = "nav_tab_clock"
    ),
    HISTORY(
        labelRes = R.string.nav_history,
        titleRes = R.string.history_title,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        tag = "nav_tab_history"
    ),
    MONTH(
        labelRes = R.string.nav_month,
        titleRes = R.string.month_title,
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        tag = "nav_tab_month"
    ),
    BACKUP(
        labelRes = R.string.nav_backup,
        titleRes = R.string.backup_title,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        tag = "nav_tab_backup"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZeitKontoApp(
    viewModel: TimeTrackerViewModel,
    updateViewModel: AppUpdateViewModel,
    autoBackupViewModel: AutoBackupViewModel,
    externalClockOutTrigger: StateFlow<Long?> = remember { MutableStateFlow(null) },
    onConsumeExternalClockOutTrigger: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val autoBackupState by autoBackupViewModel.uiState.collectAsStateWithLifecycle()
    val externalClockOutMillis by externalClockOutTrigger.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(ZeitKontoTab.CLOCK) }
    var pendingClockOutMillis by remember { mutableStateOf<Long?>(null) }
    var dismissedAutoReviewStartMillis by remember { mutableStateOf<Long?>(null) }
    var showManualWorkSheet by remember { mutableStateOf(false) }
    var showSdBookingSheet by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<TimeEntryEntity?>(null) }
    var notificationsEnabled by remember {
        mutableStateOf(ClockNotificationManager.hasNotificationPermission(context))
    }
    var hasPromptedNotificationPermission by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsEnabled = ClockNotificationManager.hasNotificationPermission(context)
        if (granted) {
            coroutineScope.launch(Dispatchers.IO) {
                ClockSystemSync.syncAll(context)
            }
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    context.getString(R.string.notification_permission_denied_hint)
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        updateViewModel.runAutoCheckIfDue(context)
        autoBackupViewModel.runDailyBackupIfDue()
        coroutineScope.launch(Dispatchers.IO) {
            ClockSystemSync.syncAll(context)
        }
    }

    // Foreground watcher: automatically clock out active session if 10h 45m elapses while app is open
    LaunchedEffect(uiState.activeSession?.startedAtMillis) {
        val startedAt = uiState.activeSession?.startedAtMillis ?: return@LaunchedEffect
        while (true) {
            if (AutoClockOutPolicy.isExpired(startedAt)) {
                withContext(Dispatchers.IO) {
                    ClockSystemSync.syncAll(context)
                }
                break
            }
            val remaining = AutoClockOutPolicy.remainingMillis(startedAt)
            delay(remaining.coerceIn(1_000L, 30_000L))
        }
    }

    // Periodic foreground update check respecting configurable interval (e.g. 5 min or 24h)
    LaunchedEffect(
        updateState.autoUpdateCheckEnabled,
        updateState.autoUpdateIntervalMinutes,
        updateState.lastUpdateCheckMillis
    ) {
        if (!updateState.autoUpdateCheckEnabled) return@LaunchedEffect
        val intervalMillis = AppUpdateManager
            .sanitizeUpdateIntervalMinutes(updateState.autoUpdateIntervalMinutes)
            .toLong() * 60_000L
        while (true) {
            val lastCheck = updateState.lastUpdateCheckMillis
            val waitMillis = if (lastCheck == null) {
                0L
            } else {
                ((lastCheck + intervalMillis) - System.currentTimeMillis()).coerceAtLeast(0L)
            }
            if (waitMillis > 0L) {
                delay(waitMillis.coerceAtMost(60_000L))
            } else {
                updateViewModel.runAutoCheckIfDue(context)
                delay(intervalMillis.coerceAtMost(60_000L))
            }
        }
    }

    LaunchedEffect(externalClockOutMillis, uiState.isLoading, uiState.activeSession) {
        val triggerMillis = externalClockOutMillis
        if (triggerMillis != null && !uiState.isLoading) {
            selectedTab = ZeitKontoTab.CLOCK
            if (uiState.activeSession != null) {
                pendingClockOutMillis = triggerMillis
            }
            onConsumeExternalClockOutTrigger()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateViewModel.refreshInstallPermissionState(context)
                updateViewModel.runAutoCheckIfDue(context)
                autoBackupViewModel.refreshPermissionState()
                val nowEnabled = ClockNotificationManager.hasNotificationPermission(context)
                notificationsEnabled = nowEnabled
                coroutineScope.launch(Dispatchers.IO) {
                    ClockSystemSync.syncAll(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Return to primary Clock tab on system back press from secondary tabs
    BackHandler(enabled = selectedTab != ZeitKontoTab.CLOCK) {
        selectedTab = ZeitKontoTab.CLOCK
    }

    val pdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportReportPdfToUri(context, uri)
        }
    }

    val backupCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(context, uri)
        }
    }

    val backupOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.inspectBackupFromUri(
                context = context,
                uri = uri,
                displayName = uri.lastPathSegment ?: "backup.json"
            )
        }
    }

    val autoBackupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            autoBackupViewModel.onFolderSelected(treeUri)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeSnackbar()
        }
    }

    LaunchedEffect(updateState.snackbarMessage) {
        val message = updateState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            updateViewModel.consumeSnackbar()
        }
    }

    LaunchedEffect(autoBackupState.snackbarMessage) {
        val message = autoBackupState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            autoBackupViewModel.consumeSnackbar()
        }
    }

    LaunchedEffect(updateState.pendingInstallFile) {
        val apkFile = updateState.pendingInstallFile
        if (apkFile != null) {
            runCatching {
                context.startActivity(AppUpdateManager.buildInstallApkIntent(context, apkFile))
            }.onFailure {
                snackbarHostState.showSnackbar(
                    "Android-Installer konnte nicht gestartet werden."
                )
            }
            updateViewModel.consumeInstallRequest()
        }
    }

    LaunchedEffect(uiState.pendingShare) {
        val request = uiState.pendingShare
        if (request != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = request.mimeType
                putExtra(Intent.EXTRA_STREAM, request.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, request.chooserTitle))
            viewModel.consumeShareRequest()
        }
    }

    ZeitKontoTheme(themeMode = uiState.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 700.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = stringResource(selectedTab.titleRes),
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        )
                    )
                },
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (selectedTab == ZeitKontoTab.HISTORY) {
                        FloatingActionButton(
                            onClick = { showManualWorkSheet = true },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("history_add_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.cd_add_entry)
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar {
                            ZeitKontoTab.entries.forEach { tab ->
                                val isSelected = selectedTab == tab
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            ZeitKontoTab.entries.forEach { tab ->
                                val isSelected = selectedTab == tab
                                NavigationRailItem(
                                    selected = isSelected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)

                        when (selectedTab) {
                            ZeitKontoTab.CLOCK -> ClockScreen(
                                uiState = uiState,
                                bannerRelease = updateState.bannerRelease,
                                onOpenUpdateDetails = updateViewModel::openUpdateSheet,
                                onDismissUpdateBanner = updateViewModel::dismissBannerForCurrentRelease,
                                onOpenAutoClockOutReview = {
                                    dismissedAutoReviewStartMillis = null
                                },
                                onClockIn = {
                                    viewModel.clockIn()
                                    if (uiState.clockNotificationEnabled &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !ClockNotificationManager.hasNotificationPermission(context) &&
                                        !hasPromptedNotificationPermission
                                    ) {
                                        hasPromptedNotificationPermission = true
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onRequestClockOut = { endedAt -> pendingClockOutMillis = endedAt },
                                onUpdateActiveNote = viewModel::updateActiveSessionNote,
                                onDiscardActiveSession = viewModel::discardActiveSession,
                                onOpenManualEntry = { showManualWorkSheet = true },
                                onOpenSdBooking = { showSdBookingSheet = true },
                                onEditEntry = { entry -> editingEntry = entry },
                                onNavigateToHistory = { selectedTab = ZeitKontoTab.HISTORY },
                                modifier = contentModifier
                            )

                            ZeitKontoTab.HISTORY -> HistoryScreen(
                                uiState = uiState,
                                onSelectFilter = viewModel::setHistoryFilter,
                                onEditEntry = { entry -> editingEntry = entry },
                                modifier = contentModifier
                            )

                            ZeitKontoTab.MONTH -> MonthReportScreen(
                                uiState = uiState,
                                onSelectScope = viewModel::setReportScope,
                                onPreviousPeriod = viewModel::selectPreviousPeriod,
                                onNextPeriod = viewModel::selectNextPeriod,
                                onResetToCurrentPeriod = viewModel::selectCurrentPeriod,
                                onPreviewPdfClick = { viewModel.previewReportPdf(context) },
                                onSavePdfClick = {
                                    pdfCreateLauncher.launch(viewModel.buildSuggestedPdfFileName())
                                },
                                onSharePdfClick = { viewModel.shareReportPdf(context) },
                                onEditEntry = { entry -> editingEntry = entry },
                                modifier = contentModifier
                            )

                            ZeitKontoTab.BACKUP -> BackupSettingsScreen(
                                uiState = uiState,
                                updateState = updateState,
                                autoBackupState = autoBackupState,
                                onPickAutoBackupFolder = {
                                    autoBackupFolderLauncher.launch(null)
                                },
                                onToggleAutoBackup = autoBackupViewModel::setAutoBackupEnabled,
                                onRunAutoBackupNow = autoBackupViewModel::runBackupNow,
                                onClearAutoBackupFolder = autoBackupViewModel::clearConfiguredFolder,
                                onSaveBackupClick = {
                                    backupCreateLauncher.launch(viewModel.buildSuggestedBackupFileName())
                                },
                                onShareBackupClick = { viewModel.shareBackup(context) },
                                onImportBackupClick = {
                                    backupOpenLauncher.launch(
                                        arrayOf("application/json", "text/plain", "*/*")
                                    )
                                },
                                onConfirmImportMerge = { viewModel.confirmImport(replaceAll = false) },
                                onConfirmImportReplace = { viewModel.confirmImport(replaceAll = true) },
                                onDismissImportPreview = viewModel::dismissImportPreview,
                                onDefaultSdMinutesChange = viewModel::setDefaultSdMinutes,
                                onDefaultBreakMinutesChange = viewModel::setDefaultBreakMinutes,
                                onThemeModeChange = viewModel::setThemeMode,
                                onSaveUserProfile = { name, company, department ->
                                    viewModel.saveUserProfile(name, company, department)
                                },
                                notificationsEnabled = notificationsEnabled,
                                onToggleClockNotification = { enabled ->
                                    viewModel.setClockNotificationEnabled(enabled)
                                    if (enabled &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !ClockNotificationManager.hasNotificationPermission(context) &&
                                        !hasPromptedNotificationPermission
                                    ) {
                                        hasPromptedNotificationPermission = true
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onManageNotificationsClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !notificationsEnabled &&
                                        !hasPromptedNotificationPermission
                                    ) {
                                        hasPromptedNotificationPermission = true
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        runCatching {
                                            context.startActivity(
                                                ClockNotificationManager.buildNotificationSettingsIntent(context)
                                            )
                                        }
                                    }
                                },
                                onToggleAutoUpdateCheck = updateViewModel::setAutoUpdateCheckEnabled,
                                onSelectAutoUpdateInterval = { minutes ->
                                    updateViewModel.setAutoUpdateIntervalMinutes(minutes, context)
                                },
                                onCheckUpdatesNow = updateViewModel::checkForUpdateManually,
                                onOpenAvailableUpdate = updateViewModel::openUpdateSheet,
                                onOpenChangelogHistory = updateViewModel::openChangelogHistory,
                                onOpenGitHubRepo = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdateManager.GITHUB_REPO_URL))
                                        )
                                    }
                                },
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }

            val activeSession = uiState.activeSession
            val clockOutMillis = pendingClockOutMillis
            val pendingAutoReview = uiState.pendingAutoClockOut
            val showAutoReviewSheet = pendingAutoReview != null &&
                dismissedAutoReviewStartMillis != pendingAutoReview.startedAtMillis &&
                !(activeSession != null && clockOutMillis != null)

            if (activeSession != null && clockOutMillis != null) {
                ClockOutConfirmationSheet(
                    startedAtMillis = activeSession.startedAtMillis,
                    endedAtMillis = clockOutMillis,
                    initialNote = activeSession.note,
                    defaultBreakMinutes = uiState.defaultBreakMinutes,
                    onDismiss = { pendingClockOutMillis = null },
                    onConfirm = { startTimeMinutes, endTimeMinutes, grossMinutes, breakMinutes, note ->
                        viewModel.clockOutAndSave(
                            startedAtMillis = activeSession.startedAtMillis,
                            endedAtMillis = clockOutMillis,
                            grossMinutes = grossMinutes,
                            breakMinutes = breakMinutes,
                            note = note,
                            startTimeMinutes = startTimeMinutes,
                            endTimeMinutes = endTimeMinutes
                        )
                        pendingClockOutMillis = null
                    }
                )
            } else if (pendingAutoReview != null &&
                dismissedAutoReviewStartMillis != pendingAutoReview.startedAtMillis
            ) {
                ClockOutConfirmationSheet(
                    startedAtMillis = pendingAutoReview.startedAtMillis,
                    endedAtMillis = pendingAutoReview.autoEndedAtMillis,
                    initialNote = pendingAutoReview.note,
                    defaultBreakMinutes = uiState.defaultBreakMinutes,
                    isAutoClockOutReview = true,
                    onDismiss = {
                        dismissedAutoReviewStartMillis = pendingAutoReview.startedAtMillis
                    },
                    onDiscard = {
                        dismissedAutoReviewStartMillis = null
                        viewModel.discardPendingAutoClockOut()
                    },
                    onConfirm = { startTimeMinutes, endTimeMinutes, grossMinutes, breakMinutes, note ->
                        dismissedAutoReviewStartMillis = null
                        viewModel.confirmPendingAutoClockOut(
                            startedAtMillis = pendingAutoReview.startedAtMillis,
                            endedAtMillis = pendingAutoReview.autoEndedAtMillis,
                            grossMinutes = grossMinutes,
                            breakMinutes = breakMinutes,
                            note = note,
                            startTimeMinutes = startTimeMinutes,
                            endTimeMinutes = endTimeMinutes
                        )
                    }
                )
            }

            if (showManualWorkSheet) {
                WorkEntrySheet(
                    existingEntry = null,
                    defaultBreakMinutes = uiState.defaultBreakMinutes,
                    onDismiss = { showManualWorkSheet = false },
                    onSave = { dateEpochDay, startTime, endTime, gross, breakMins, note ->
                        viewModel.addManualWorkEntry(
                            dateEpochDay = dateEpochDay,
                            startTimeMinutes = startTime,
                            endTimeMinutes = endTime,
                            grossMinutes = gross,
                            breakMinutes = breakMins,
                            note = note
                        )
                        showManualWorkSheet = false
                    }
                )
            }

            if (showSdBookingSheet) {
                SdBookingSheet(
                    existingEntry = null,
                    defaultSdMinutes = uiState.defaultSdMinutes,
                    currentTotalBalanceMinutes = uiState.totalBalanceMinutes,
                    onDismiss = { showSdBookingSheet = false },
                    onSave = { dateEpochDay, durationMinutes, note ->
                        viewModel.addSdBooking(
                            dateEpochDay = dateEpochDay,
                            durationMinutes = durationMinutes,
                            note = note
                        )
                        showSdBookingSheet = false
                    }
                )
            }

            val currentEditing = editingEntry
            if (currentEditing != null) {
                if (currentEditing.entryType == EntryType.SD_BOOKING) {
                    SdBookingSheet(
                        existingEntry = currentEditing,
                        defaultSdMinutes = uiState.defaultSdMinutes,
                        currentTotalBalanceMinutes = uiState.totalBalanceMinutes,
                        onDismiss = { editingEntry = null },
                        onSave = { dateEpochDay, durationMinutes, note ->
                            viewModel.updateEntry(
                                existing = currentEditing,
                                dateEpochDay = dateEpochDay,
                                startTimeMinutes = null,
                                endTimeMinutes = null,
                                grossMinutes = durationMinutes,
                                breakMinutes = 0,
                                note = note
                            )
                            editingEntry = null
                        },
                        onDelete = { id ->
                            viewModel.deleteEntry(id)
                            editingEntry = null
                        }
                    )
                } else {
                    WorkEntrySheet(
                        existingEntry = currentEditing,
                        defaultBreakMinutes = uiState.defaultBreakMinutes,
                        onDismiss = { editingEntry = null },
                        onSave = { dateEpochDay, startTime, endTime, gross, breakMins, note ->
                            viewModel.updateEntry(
                                existing = currentEditing,
                                dateEpochDay = dateEpochDay,
                                startTimeMinutes = startTime,
                                endTimeMinutes = endTime,
                                grossMinutes = gross,
                                breakMinutes = breakMins,
                                note = note
                            )
                            editingEntry = null
                        },
                        onDelete = { id ->
                            viewModel.deleteEntry(id)
                            editingEntry = null
                        }
                    )
                }
            }

            val sheetRelease = updateState.activeRelease
            if (updateState.showUpdateSheet && sheetRelease != null) {
                UpdateDetailsSheet(
                    updateState = updateState,
                    release = sheetRelease,
                    isAutoBackupActive = autoBackupState.isActivelyProtecting,
                    onDismiss = { updateViewModel.closeUpdateSheet(context) },
                    onStartDownload = { updateViewModel.startDownloadAndInstall(context) },
                    onCancelDownload = { updateViewModel.cancelDownload(context) },
                    onInstallNow = { updateViewModel.triggerInstall(context) },
                    onOpenInstallPermissionSettings = {
                        runCatching {
                            context.startActivity(
                                AppUpdateManager.buildInstallPermissionSettingsIntent(context)
                            )
                        }
                    },
                    onCreateBackupBeforeUpdate = {
                        backupCreateLauncher.launch(viewModel.buildSuggestedBackupFileName())
                    },
                    onOpenReleaseInBrowser = { url ->
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    }
                )
            }

            if (updateState.changelogHistory.isSheetOpen) {
                ChangelogHistorySheet(
                    historyState = updateState.changelogHistory,
                    installedVersion = updateState.installedVersion,
                    onDismiss = updateViewModel::closeChangelogHistory,
                    onRefresh = updateViewModel::refreshChangelogHistory
                )
            }

            val previewRequest = uiState.pendingPdfPreview
            if (previewRequest != null) {
                PdfPreviewDialog(
                    request = previewRequest,
                    onDismiss = viewModel::dismissPdfPreview,
                    onOpenExternal = {
                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(previewRequest.uri, "application/pdf")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            context.startActivity(viewIntent)
                        }.onFailure {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    "Keine externe PDF-App gefunden – nutze „Teilen“ oder „Speichern“."
                                )
                            }
                        }
                    },
                    onSaveClick = {
                        pdfCreateLauncher.launch(previewRequest.fileName)
                    },
                    onShareClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, previewRequest.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, previewRequest.title))
                    }
                )
            }

            val noOtherModalOpen = pendingClockOutMillis == null &&
                !showAutoReviewSheet &&
                !showManualWorkSheet &&
                !showSdBookingSheet &&
                editingEntry == null &&
                !updateState.showUpdateSheet &&
                !updateState.changelogHistory.isSheetOpen &&
                uiState.pendingImport == null &&
                uiState.pendingPdfPreview == null

            if (!uiState.isLoading && uiState.shouldShowProfilePrompt && noOtherModalOpen) {
                ProfileOnboardingDialog(
                    initialProfile = uiState.userProfile,
                    onSave = { name, company, department ->
                        viewModel.saveUserProfile(name, company, department, showSnackbar = true)
                    },
                    onSkip = viewModel::dismissProfilePrompt
                )
            }
        }
    }
}

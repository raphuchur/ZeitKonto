package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.ThemeMode
import com.example.data.update.AppUpdateManager
import com.example.ui.PendingImportPreview
import com.example.ui.TimeTrackerUiState
import com.example.ui.backup.AutoBackupUiState
import com.example.ui.components.AppGuideSheet
import com.example.ui.components.AppUpdatesSettingsContent
import com.example.ui.components.AutoBackupSettingsContent
import com.example.ui.components.ProfileSettingsContent
import com.example.ui.components.ReadmeViewerSheet
import com.example.ui.theme.LocalZeitKontoColors
import com.example.ui.update.AppUpdateUiState
import com.example.util.BreakPolicy
import com.example.util.DateTimeUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupSettingsScreen(
    uiState: TimeTrackerUiState,
    updateState: AppUpdateUiState,
    autoBackupState: AutoBackupUiState,
    onPickAutoBackupFolder: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onRunAutoBackupNow: () -> Unit,
    onClearAutoBackupFolder: () -> Unit,
    onSaveBackupClick: () -> Unit,
    onShareBackupClick: () -> Unit,
    onImportBackupClick: () -> Unit,
    onConfirmImportMerge: () -> Unit,
    onConfirmImportReplace: () -> Unit,
    onDismissImportPreview: () -> Unit,
    onDefaultSdMinutesChange: (Int) -> Unit,
    onDefaultBreakMinutesChange: (Int) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSaveUserProfile: (String, String, String) -> Unit,
    notificationsEnabled: Boolean,
    onToggleClockNotification: (Boolean) -> Unit,
    onManageNotificationsClick: () -> Unit,
    onToggleAutoUpdateCheck: (Boolean) -> Unit,
    onSelectAutoUpdateInterval: (Int) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onOpenAvailableUpdate: () -> Unit,
    onOpenChangelogHistory: () -> Unit,
    onOpenGitHubRepo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalZeitKontoColors.current

    var profileExpanded by rememberSaveable { mutableStateOf(false) }
    var backupExpanded by rememberSaveable { mutableStateOf(false) }
    var preferencesExpanded by rememberSaveable { mutableStateOf(false) }
    var updatesExpanded by rememberSaveable { mutableStateOf(false) }
    var aboutExpanded by rememberSaveable { mutableStateOf(false) }
    var showGuideSheet by rememberSaveable { mutableStateOf(false) }
    var showReadmeSheet by rememberSaveable { mutableStateOf(false) }

    // Surface urgent states automatically so warnings or available updates are never missed
    LaunchedEffect(autoBackupState.isPermissionLost) {
        if (autoBackupState.isPermissionLost) {
            backupExpanded = true
        }
    }
    LaunchedEffect(updateState.activeRelease?.versionName) {
        if (updateState.activeRelease != null) {
            updatesExpanded = true
        }
    }

    val themeLabel = when (uiState.themeMode) {
        ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
        ThemeMode.LIGHT -> stringResource(R.string.theme_light)
        ThemeMode.DARK -> stringResource(R.string.theme_dark)
    }

    val backupSubtitle = when {
        autoBackupState.isPermissionLost ->
            stringResource(R.string.settings_group_backup_subtitle_permission_lost)
        autoBackupState.isActivelyProtecting ->
            stringResource(R.string.settings_group_backup_subtitle_auto, autoBackupState.retainedBackupCount)
        else ->
            stringResource(R.string.settings_group_backup_subtitle_manual, uiState.allEntries.size)
    }

    val breakSummaryLabel = if (BreakPolicy.isAutomatic(uiState.defaultBreakMinutes)) {
        stringResource(R.string.settings_default_break_auto_short)
    } else {
        stringResource(R.string.settings_default_break_fixed_short, uiState.defaultBreakMinutes)
    }

    val preferencesSubtitle = stringResource(
        R.string.settings_group_preferences_subtitle_v2,
        DateTimeUtils.formatCompactHoursGerman(uiState.defaultSdMinutes),
        breakSummaryLabel,
        themeLabel
    )

    val profileSubtitle = if (uiState.userProfile.hasAnyData) {
        uiState.userProfile.summaryLine()
    } else {
        stringResource(R.string.settings_group_profile_subtitle_empty)
    }

    val availableRelease = updateState.activeRelease
    val updatesSubtitle = if (availableRelease != null) {
        stringResource(R.string.settings_group_updates_subtitle_available, availableRelease.versionName)
    } else if (updateState.autoUpdateCheckEnabled) {
        "Version v${updateState.installedVersion} · Auto alle ${
            AppUpdateManager.formatUpdateIntervalShort(updateState.autoUpdateIntervalMinutes)
        }"
    } else {
        stringResource(R.string.settings_group_updates_subtitle_installed, updateState.installedVersion)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "section_profile") {
            ExpandableSettingsSection(
                title = stringResource(R.string.settings_group_profile_title),
                subtitle = profileSubtitle,
                icon = Icons.Outlined.Badge,
                expanded = profileExpanded,
                onToggle = { profileExpanded = !profileExpanded },
                headerTestTag = "settings_section_profile_header"
            ) {
                ProfileSettingsContent(
                    profile = uiState.userProfile,
                    onSave = onSaveUserProfile
                )
            }
        }

        item(key = "section_backup") {
            ExpandableSettingsSection(
                title = stringResource(R.string.settings_group_backup_title),
                subtitle = backupSubtitle,
                icon = Icons.Outlined.Backup,
                expanded = backupExpanded,
                onToggle = { backupExpanded = !backupExpanded },
                iconContainerColor = if (autoBackupState.isPermissionLost) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                iconTint = if (autoBackupState.isPermissionLost) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.primary
                },
                subtitleColor = if (autoBackupState.isPermissionLost) {
                    MaterialTheme.colorScheme.error
                } else if (autoBackupState.isActivelyProtecting) {
                    extended.workAccent
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                badgeText = if (autoBackupState.isActivelyProtecting) "Aktiv" else null,
                badgeContainerColor = extended.workContainer,
                badgeContentColor = extended.workAccent,
                headerTestTag = "settings_section_backup_header"
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AutoBackupSettingsContent(
                        state = autoBackupState,
                        onPickFolder = onPickAutoBackupFolder,
                        onToggleEnabled = onToggleAutoBackup,
                        onRunBackupNow = onRunAutoBackupNow,
                        onClearFolder = onClearAutoBackupFolder
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.backup_manual_subsection_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(R.string.backup_section_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.backup_entry_count, uiState.allEntries.size),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = if (uiState.lastBackupMillis != null) {
                                        stringResource(
                                            R.string.backup_last_date,
                                            DateTimeUtils.formatDateTimeGerman(uiState.lastBackupMillis)
                                        )
                                    } else {
                                        stringResource(R.string.backup_never)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = onSaveBackupClick,
                            enabled = !uiState.isExportBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("backup_export_save_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_backup_save))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onShareBackupClick,
                                enabled = !uiState.isExportBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("backup_export_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_backup_share))
                            }

                            OutlinedButton(
                                onClick = onImportBackupClick,
                                enabled = !uiState.isExportBusy,
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp)
                                    .testTag("backup_import_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.UploadFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Importieren")
                            }
                        }
                    }
                }
            }
        }

        item(key = "section_preferences") {
            ExpandableSettingsSection(
                title = stringResource(R.string.settings_group_preferences_title),
                subtitle = preferencesSubtitle,
                icon = Icons.Outlined.Tune,
                expanded = preferencesExpanded,
                onToggle = { preferencesExpanded = !preferencesExpanded },
                headerTestTag = "settings_section_preferences_header"
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val sdPresets = listOf(
                        420 to "7,0 h",
                        450 to "7,5 h",
                        480 to "8,0 h"
                    )
                    val isCustomSd = sdPresets.none { it.first == uiState.defaultSdMinutes }
                    var showCustomSdInput by remember { mutableStateOf(false) }
                    var customSdHoursText by remember(uiState.defaultSdMinutes) {
                        mutableStateOf((uiState.defaultSdMinutes / 60).toString())
                    }
                    var customSdMinutesText by remember(uiState.defaultSdMinutes) {
                        mutableStateOf((uiState.defaultSdMinutes % 60).toString())
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.settings_default_sd),
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            sdPresets.forEach { (mins, label) ->
                                FilterChip(
                                    selected = !showCustomSdInput && uiState.defaultSdMinutes == mins,
                                    onClick = {
                                        showCustomSdInput = false
                                        onDefaultSdMinutesChange(mins)
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("default_sd_$mins")
                                )
                            }
                            FilterChip(
                                selected = showCustomSdInput || isCustomSd,
                                onClick = {
                                    customSdHoursText = (uiState.defaultSdMinutes / 60).toString()
                                    customSdMinutesText = (uiState.defaultSdMinutes % 60).toString()
                                    showCustomSdInput = !showCustomSdInput
                                },
                                label = {
                                    Text(
                                        if (isCustomSd && !showCustomSdInput) {
                                            "${stringResource(R.string.settings_custom_option)} (${
                                                DateTimeUtils.formatCompactHoursGerman(uiState.defaultSdMinutes)
                                            })"
                                        } else {
                                            stringResource(R.string.settings_custom_option)
                                        }
                                    )
                                },
                                modifier = Modifier.testTag("default_sd_custom_chip")
                            )
                        }

                        AnimatedVisibility(visible = showCustomSdInput) {
                            val parsedH = customSdHoursText.toIntOrNull() ?: 0
                            val parsedM = customSdMinutesText.toIntOrNull() ?: 0
                            val totalSdMinutes = (parsedH * 60) + parsedM
                            val isValidSd = (customSdHoursText.isNotEmpty() || customSdMinutesText.isNotEmpty()) &&
                                parsedM in 0..59 &&
                                totalSdMinutes in 15..1440
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customSdHoursText,
                                    onValueChange = { raw ->
                                        customSdHoursText = raw.filter(Char::isDigit).take(2)
                                    },
                                    label = { Text(stringResource(R.string.field_hours)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("default_sd_custom_hours_input")
                                )
                                OutlinedTextField(
                                    value = customSdMinutesText,
                                    onValueChange = { raw ->
                                        customSdMinutesText = raw.filter(Char::isDigit).take(2)
                                    },
                                    label = { Text(stringResource(R.string.field_minutes)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("default_sd_custom_minutes_input")
                                )
                                FilledTonalButton(
                                    onClick = {
                                        if (isValidSd) {
                                            onDefaultSdMinutesChange(totalSdMinutes)
                                            showCustomSdInput = false
                                        }
                                    },
                                    enabled = isValidSd,
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("default_sd_custom_apply")
                                ) {
                                    Text(stringResource(R.string.settings_custom_apply))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    val breakPresets = listOf(0, 15, 30, 45)
                    val isCustomBreak = !BreakPolicy.isAutomatic(uiState.defaultBreakMinutes) &&
                        uiState.defaultBreakMinutes !in breakPresets
                    var showCustomBreakInput by remember { mutableStateOf(false) }
                    var customBreakText by remember(uiState.defaultBreakMinutes) {
                        mutableStateOf(
                            if (BreakPolicy.isAutomatic(uiState.defaultBreakMinutes)) {
                                "30"
                            } else {
                                uiState.defaultBreakMinutes.toString()
                            }
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.settings_default_break),
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = !showCustomBreakInput && BreakPolicy.isAutomatic(uiState.defaultBreakMinutes),
                                onClick = {
                                    showCustomBreakInput = false
                                    onDefaultBreakMinutesChange(BreakPolicy.AUTO_STATUTORY_BREAK)
                                },
                                label = { Text(stringResource(R.string.settings_default_break_auto)) },
                                modifier = Modifier.testTag("default_break_auto")
                            )
                            breakPresets.forEach { mins ->
                                FilterChip(
                                    selected = !showCustomBreakInput && uiState.defaultBreakMinutes == mins,
                                    onClick = {
                                        showCustomBreakInput = false
                                        onDefaultBreakMinutesChange(mins)
                                    },
                                    label = { Text("$mins Min.") },
                                    modifier = Modifier.testTag("default_break_$mins")
                                )
                            }
                            FilterChip(
                                selected = showCustomBreakInput || isCustomBreak,
                                onClick = {
                                    customBreakText = if (BreakPolicy.isAutomatic(uiState.defaultBreakMinutes)) {
                                        "30"
                                    } else {
                                        uiState.defaultBreakMinutes.toString()
                                    }
                                    showCustomBreakInput = !showCustomBreakInput
                                },
                                label = {
                                    Text(
                                        if (isCustomBreak && !showCustomBreakInput) {
                                            "${stringResource(R.string.settings_custom_option)} (${uiState.defaultBreakMinutes} Min.)"
                                        } else {
                                            stringResource(R.string.settings_custom_option)
                                        }
                                    )
                                },
                                modifier = Modifier.testTag("default_break_custom_chip")
                            )
                        }

                        AnimatedVisibility(visible = showCustomBreakInput) {
                            val parsedBreak = customBreakText.toIntOrNull()
                            val isValidBreak = parsedBreak != null && parsedBreak in 0..240
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customBreakText,
                                    onValueChange = { raw ->
                                        customBreakText = raw.filter(Char::isDigit).take(3)
                                    },
                                    label = { Text(stringResource(R.string.settings_custom_break_label)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("default_break_custom_input")
                                )
                                FilledTonalButton(
                                    onClick = {
                                        if (parsedBreak != null && isValidBreak) {
                                            onDefaultBreakMinutesChange(parsedBreak)
                                            showCustomBreakInput = false
                                        }
                                    },
                                    enabled = isValidBreak,
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("default_break_custom_apply")
                                ) {
                                    Text(stringResource(R.string.settings_custom_apply))
                                }
                            }
                        }

                        if (BreakPolicy.isAutomatic(uiState.defaultBreakMinutes)) {
                            Text(
                                text = stringResource(R.string.settings_default_break_auto_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.settings_theme),
                            style = MaterialTheme.typography.labelLarge
                        )
                        val modes = listOf(
                            ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                            ThemeMode.LIGHT to stringResource(R.string.theme_light),
                            ThemeMode.DARK to stringResource(R.string.theme_dark)
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            modes.forEachIndexed { index, (mode, label) ->
                                SegmentedButton(
                                    selected = uiState.themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                                    modifier = Modifier.testTag("theme_mode_${mode.storageValue.lowercase()}")
                                ) {
                                    Text(label)
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    val isClockNotificationActive = uiState.clockNotificationEnabled && notificationsEnabled
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isClockNotificationActive) {
                                    Icons.Outlined.NotificationsActive
                                } else {
                                    Icons.Outlined.NotificationsOff
                                },
                                contentDescription = null,
                                tint = if (isClockNotificationActive) {
                                    extended.workAccent
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_notifications_title),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = when {
                                        !uiState.clockNotificationEnabled ->
                                            stringResource(R.string.settings_notifications_turned_off)
                                        notificationsEnabled ->
                                            stringResource(R.string.settings_notifications_enabled)
                                        else ->
                                            stringResource(R.string.settings_notifications_disabled)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = uiState.clockNotificationEnabled,
                                onCheckedChange = onToggleClockNotification,
                                modifier = Modifier.testTag("settings_clock_notification_switch")
                            )
                        }

                        AnimatedVisibility(visible = uiState.clockNotificationEnabled && !notificationsEnabled) {
                            OutlinedButton(
                                onClick = onManageNotificationsClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_enable_notifications_button")
                            ) {
                                Text(stringResource(R.string.settings_notifications_action_allow))
                            }
                        }
                    }
                }
            }
        }

        item(key = "section_updates") {
            ExpandableSettingsSection(
                title = stringResource(R.string.settings_group_updates_title),
                subtitle = updatesSubtitle,
                icon = Icons.Outlined.SystemUpdate,
                expanded = updatesExpanded,
                onToggle = { updatesExpanded = !updatesExpanded },
                subtitleColor = if (availableRelease != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                badgeText = availableRelease?.let { "v${it.versionName}" },
                badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                badgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                headerTestTag = "settings_section_updates_header"
            ) {
                AppUpdatesSettingsContent(
                    updateState = updateState,
                    onToggleAutoCheck = onToggleAutoUpdateCheck,
                    onSelectAutoUpdateInterval = onSelectAutoUpdateInterval,
                    onCheckNow = onCheckUpdatesNow,
                    onOpenAvailableUpdate = onOpenAvailableUpdate,
                    onOpenChangelogHistory = onOpenChangelogHistory,
                    showTitleRow = false
                )
            }
        }

        item(key = "section_about") {
            ExpandableSettingsSection(
                title = stringResource(R.string.settings_group_about_title),
                subtitle = stringResource(
                    R.string.settings_group_about_subtitle,
                    BuildConfig.VERSION_NAME
                ),
                icon = Icons.Outlined.Info,
                expanded = aboutExpanded,
                onToggle = { aboutExpanded = !aboutExpanded },
                headerTestTag = "settings_section_about_header"
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AboutActionRow(
                        title = stringResource(R.string.about_guide_title),
                        subtitle = stringResource(R.string.about_guide_subtitle),
                        leadingIcon = Icons.AutoMirrored.Outlined.MenuBook,
                        trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        trailingContentDescription = stringResource(R.string.about_guide_title),
                        testTag = "settings_about_guide_row",
                        onClick = { showGuideSheet = true }
                    )

                    AboutActionRow(
                        title = stringResource(R.string.about_readme_title),
                        subtitle = stringResource(R.string.about_readme_subtitle),
                        leadingIcon = Icons.Outlined.Description,
                        trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        trailingContentDescription = stringResource(R.string.about_readme_title),
                        testTag = "settings_about_readme_row",
                        onClick = { showReadmeSheet = true }
                    )

                    AboutActionRow(
                        title = stringResource(R.string.about_github_title),
                        subtitle = stringResource(R.string.about_github_repo_label),
                        leadingIcon = Icons.Outlined.Code,
                        trailingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                        trailingContentDescription = stringResource(R.string.about_open_github_action),
                        testTag = "settings_about_github_row",
                        onClick = onOpenGitHubRepo
                    )
                }
            }
        }

        item(key = "backup_bottom_spacer") {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showGuideSheet) {
        AppGuideSheet(
            onDismiss = { showGuideSheet = false }
        )
    }

    if (showReadmeSheet) {
        ReadmeViewerSheet(
            onDismiss = { showReadmeSheet = false },
            onOpenOnGitHub = onOpenGitHubRepo
        )
    }

    uiState.pendingImport?.let { preview ->
        ImportPreviewDialog(
            preview = preview,
            onMerge = onConfirmImportMerge,
            onReplace = onConfirmImportReplace,
            onDismiss = onDismissImportPreview
        )
    }
}

@Composable
private fun AboutActionRow(
    title: String,
    subtitle: String,
    leadingIcon: ImageVector,
    trailingIcon: ImageVector,
    trailingContentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = trailingIcon,
                contentDescription = trailingContentDescription,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ExpandableSettingsSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    headerTestTag: String,
    iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    badgeText: String? = null,
    badgeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    badgeContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    content: @Composable () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "settings_chevron_rotation"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag(headerTestTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(iconContainerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = badgeContainerColor
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = badgeContentColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(modifier = Modifier.padding(16.dp)) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportPreviewDialog(
    preview: PendingImportPreview,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(
                        R.string.import_dialog_summary,
                        preview.backup.entries.size,
                        DateTimeUtils.formatDateTimeGerman(preview.backup.exportedAtMillis),
                        preview.backup.appVersion
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.import_mode_merge),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(R.string.import_mode_merge_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Text(
                            text = stringResource(R.string.import_mode_replace),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = stringResource(R.string.import_mode_replace_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onMerge,
                modifier = Modifier.testTag("import_confirm_merge_button")
            ) {
                Text("Zusammenführen")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("import_cancel_button")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                TextButton(
                    onClick = onReplace,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("import_confirm_replace_button")
                ) {
                    Text("Ersetzen")
                }
            }
        }
    )
}

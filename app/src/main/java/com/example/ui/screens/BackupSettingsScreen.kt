package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.ThemeMode
import com.example.ui.PendingImportPreview
import com.example.ui.TimeTrackerUiState
import com.example.ui.backup.AutoBackupUiState
import com.example.ui.components.AppUpdatesSettingsCard
import com.example.ui.components.AutoBackupSettingsCard
import com.example.ui.theme.LocalZeitKontoColors
import com.example.ui.update.AppUpdateUiState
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
    onToggleAutoUpdateCheck: (Boolean) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onOpenAvailableUpdate: () -> Unit,
    onOpenChangelogHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalZeitKontoColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "privacy_banner") {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = extended.workContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, extended.workAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = extended.workAccent
                    )
                    Text(
                        text = stringResource(R.string.backup_privacy_badge),
                        style = MaterialTheme.typography.titleSmall,
                        color = extended.workAccent
                    )
                }
            }
        }

        item(key = "auto_backup_card") {
            AutoBackupSettingsCard(
                state = autoBackupState,
                onPickFolder = onPickAutoBackupFolder,
                onToggleEnabled = onToggleAutoBackup,
                onRunBackupNow = onRunAutoBackupNow,
                onClearFolder = onClearAutoBackupFolder
            )
        }

        item(key = "backup_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.backup_section_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = stringResource(R.string.backup_section_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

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
                            .height(50.dp)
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
                                .weight(1.25f)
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

        item(key = "settings_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_section_title),
                        style = MaterialTheme.typography.titleLarge
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.settings_default_sd),
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                420 to "7,0 h",
                                450 to "7,5 h",
                                462 to "7,7 h",
                                480 to "8,0 h"
                            ).forEach { (mins, label) ->
                                FilterChip(
                                    selected = uiState.defaultSdMinutes == mins,
                                    onClick = { onDefaultSdMinutesChange(mins) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("default_sd_$mins")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.settings_default_break),
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0, 15, 30, 45).forEach { mins ->
                                FilterChip(
                                    selected = uiState.defaultBreakMinutes == mins,
                                    onClick = { onDefaultBreakMinutesChange(mins) },
                                    label = { Text("$mins Min.") },
                                    modifier = Modifier.testTag("default_break_$mins")
                                )
                            }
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
                }
            }
        }

        item(key = "app_updates_card") {
            AppUpdatesSettingsCard(
                updateState = updateState,
                onToggleAutoCheck = onToggleAutoUpdateCheck,
                onCheckNow = onCheckUpdatesNow,
                onOpenAvailableUpdate = onOpenAvailableUpdate,
                onOpenChangelogHistory = onOpenChangelogHistory
            )
        }

        item(key = "about_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.about_section_title),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(R.string.about_ai_notice, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item(key = "backup_bottom_spacer") {
            Spacer(modifier = Modifier.height(16.dp))
        }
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

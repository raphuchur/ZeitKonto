package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TimerOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TimeEntryEntity
import com.example.data.preferences.ActiveClockSession
import com.example.data.preferences.PendingAutoClockOut
import com.example.data.update.ReleaseUpdateInfo
import com.example.ui.TimeTrackerUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EntryRowCard
import com.example.ui.components.UpdateAvailableBanner
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZeitKontoColors
import com.example.util.DateTimeUtils
import kotlinx.coroutines.delay

@Composable
fun ClockScreen(
    uiState: TimeTrackerUiState,
    bannerRelease: ReleaseUpdateInfo?,
    onOpenUpdateDetails: () -> Unit,
    onDismissUpdateBanner: () -> Unit,
    onOpenAutoClockOutReview: () -> Unit,
    onClockIn: () -> Unit,
    onRequestClockOut: (endedAtMillis: Long) -> Unit,
    onUpdateActiveNote: (String) -> Unit,
    onDiscardActiveSession: () -> Unit,
    onOpenManualEntry: () -> Unit,
    onOpenSdBooking: () -> Unit,
    onEditEntry: (TimeEntryEntity) -> Unit,
    onNavigateToHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDiscardConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        uiState.pendingAutoClockOut?.let { pending ->
            item(key = "pending_auto_clock_out_banner") {
                PendingAutoClockOutBanner(
                    pending = pending,
                    onReviewClick = onOpenAutoClockOutReview
                )
            }
        }

        if (bannerRelease != null) {
            item(key = "update_banner") {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn() + expandVertically(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    UpdateAvailableBanner(
                        release = bannerRelease,
                        onOpenDetails = onOpenUpdateDetails,
                        onDismiss = onDismissUpdateBanner
                    )
                }
            }
        }

        val fullSdWorkDays = DateTimeUtils.fullSdWorkDays(
            balanceMinutes = uiState.totalBalanceMinutes,
            sdDayMinutes = uiState.defaultSdMinutes
        )

        item(key = "hero_balance") {
            BalanceHeroCard(
                totalBalanceMinutes = uiState.totalBalanceMinutes,
                fullSdWorkDays = fullSdWorkDays,
                defaultSdMinutes = uiState.defaultSdMinutes,
                currentMonthNetMinutes = uiState.currentMonthNetMinutes,
                totalEntriesCount = uiState.allEntries.size
            )
        }

        item(key = "live_clock") {
            LiveClockCard(
                activeSession = uiState.activeSession,
                onClockIn = onClockIn,
                onClockOutClick = { onRequestClockOut(System.currentTimeMillis()) },
                onUpdateNote = onUpdateActiveNote,
                onDiscardClick = { showDiscardConfirm = true }
            )
        }

        item(key = "quick_actions") {
            QuickActionsRow(
                defaultSdMinutes = uiState.defaultSdMinutes,
                hasAvailableSdDay = fullSdWorkDays > 0,
                onOpenManualEntry = onOpenManualEntry,
                onOpenSdBooking = onOpenSdBooking
            )
        }

        item(key = "recent_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.recent_entries_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (uiState.allEntries.isNotEmpty()) {
                    TextButton(
                        onClick = onNavigateToHistory,
                        modifier = Modifier.testTag("see_all_entries_button")
                    ) {
                        Text(stringResource(R.string.see_all))
                    }
                }
            }
        }

        if (uiState.recentEntries.isEmpty()) {
            item(key = "empty_recent") {
                EmptyStateCard(
                    icon = Icons.Outlined.Schedule,
                    title = stringResource(R.string.empty_recent_title),
                    subtitle = stringResource(R.string.empty_recent_hint)
                )
            }
        } else {
            items(
                items = uiState.recentEntries,
                key = { it.id }
            ) { entry ->
                EntryRowCard(
                    entry = entry,
                    onClick = { onEditEntry(entry) }
                )
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text(stringResource(R.string.discard_session_title)) },
            text = { Text(stringResource(R.string.discard_session_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDiscardActiveSession()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.action_discard_session))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun PendingAutoClockOutBanner(
    pending: PendingAutoClockOut,
    onReviewClick: () -> Unit
) {
    Card(
        onClick = onReviewClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_auto_clockout_banner"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.TimerOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.auto_clock_out_pending_banner_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = stringResource(
                        R.string.auto_clock_out_pending_banner_body,
                        DateTimeUtils.formatClockTimeMillis(pending.startedAtMillis)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                )
            }
            FilledTonalButton(
                onClick = onReviewClick,
                modifier = Modifier.testTag("pending_auto_clockout_review_button")
            ) {
                Text(stringResource(R.string.auto_clock_out_pending_banner_action))
            }
        }
    }
}

@Composable
private fun BalanceHeroCard(
    totalBalanceMinutes: Int,
    fullSdWorkDays: Int,
    defaultSdMinutes: Int,
    currentMonthNetMinutes: Int,
    totalEntriesCount: Int
) {
    val extended = LocalZeitKontoColors.current
    val gradient = Brush.linearGradient(
        colors = listOf(extended.heroStart, extended.heroEnd)
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(gradient)
            .padding(22.dp)
            .testTag("balance_hero_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.balance_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = extended.heroMuted
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = extended.heroOnSurface.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = DateTimeUtils.formatDecimalHoursGerman(
                            totalBalanceMinutes,
                            includeSign = true
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = extended.heroOnSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = DateTimeUtils.formatSignedHoursMinutes(totalBalanceMinutes),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = extended.heroOnSurface,
                modifier = Modifier.testTag("total_balance_value")
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = extended.heroOnSurface.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("total_balance_work_days")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.balance_full_work_days_label,
                            DateTimeUtils.formatCompactHoursGerman(defaultSdMinutes)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.heroMuted
                    )
                    Text(
                        text = DateTimeUtils.formatFullWorkDaysGerman(fullSdWorkDays),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = extended.heroOnSurface
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroStatPill(
                    label = stringResource(R.string.month_balance_short),
                    value = DateTimeUtils.formatSignedHoursMinutes(currentMonthNetMinutes, " h"),
                    modifier = Modifier.weight(1f)
                )
                HeroStatPill(
                    label = stringResource(R.string.total_entries_short),
                    value = totalEntriesCount.toString(),
                    modifier = Modifier.weight(0.75f)
                )
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val extended = LocalZeitKontoColors.current
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = extended.heroOnSurface.copy(alpha = 0.11f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = extended.heroMuted
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily
                ),
                color = extended.heroOnSurface
            )
        }
    }
}

@Composable
private fun LiveClockCard(
    activeSession: ActiveClockSession?,
    onClockIn: () -> Unit,
    onClockOutClick: () -> Unit,
    onUpdateNote: (String) -> Unit,
    onDiscardClick: () -> Unit
) {
    val extended = LocalZeitKontoColors.current
    val isActive = activeSession != null

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeSession?.startedAtMillis) {
        if (activeSession != null) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "clock_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) extended.workAccent else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .alpha(if (isActive) pulseAlpha else 1f)
                            .background(
                                if (isActive) extended.workAccent else MaterialTheme.colorScheme.outline
                            )
                    )
                    Text(
                        text = if (isActive) {
                            stringResource(R.string.status_active)
                        } else {
                            stringResource(R.string.status_idle)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isActive) extended.workAccent else MaterialTheme.colorScheme.onSurface
                    )
                }

                if (activeSession != null) {
                    Text(
                        text = stringResource(
                            R.string.started_at_prefix,
                            DateTimeUtils.formatClockTimeMillis(activeSession.startedAtMillis)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (activeSession != null) {
                val elapsed = (nowMillis - activeSession.startedAtMillis).coerceAtLeast(0L)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = DateTimeUtils.formatElapsedSeconds(elapsed),
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("live_timer_text")
                    )
                    Text(
                        text = stringResource(R.string.clock_auto_stop_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                var draftNote by remember(activeSession.startedAtMillis) {
                    mutableStateOf(activeSession.note)
                }
                OutlinedTextField(
                    value = draftNote,
                    onValueChange = {
                        draftNote = it.take(500)
                        onUpdateNote(draftNote)
                    },
                    label = { Text(stringResource(R.string.field_note)) },
                    placeholder = { Text(stringResource(R.string.field_note_work_placeholder)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("active_session_note_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(visible = isActive) {
                    OutlinedButton(
                        onClick = onDiscardClick,
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("discard_clock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_discard_session),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_discard_session))
                    }
                }

                Button(
                    onClick = if (isActive) onClockOutClick else onClockIn,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isActive) extended.workAccent else MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag(if (isActive) "clock_out_button" else "clock_in_button")
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.cd_clock_status),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isActive) {
                            stringResource(R.string.action_clock_out)
                        } else {
                            stringResource(R.string.action_clock_in)
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionsRow(
    defaultSdMinutes: Int,
    hasAvailableSdDay: Boolean,
    onOpenManualEntry: () -> Unit,
    onOpenSdBooking: () -> Unit
) {
    val extended = LocalZeitKontoColors.current

    val sdContainerColor by animateColorAsState(
        targetValue = if (hasAvailableSdDay) {
            extended.sdContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "sd_card_container"
    )
    val sdBorderColor by animateColorAsState(
        targetValue = if (hasAvailableSdDay) {
            extended.sdAccent.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        label = "sd_card_border"
    )
    val sdIconContainerColor by animateColorAsState(
        targetValue = if (hasAvailableSdDay) {
            extended.sdContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        label = "sd_icon_container"
    )
    val sdIconTint by animateColorAsState(
        targetValue = if (hasAvailableSdDay) {
            extended.sdAccent
        } else {
            MaterialTheme.colorScheme.primary
        },
        label = "sd_icon_tint"
    )
    val sdSubtitleColor by animateColorAsState(
        targetValue = if (hasAvailableSdDay) {
            extended.sdAccent
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "sd_subtitle_color"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            onClick = onOpenManualEntry,
            modifier = Modifier
                .weight(1f)
                .testTag("quick_manual_entry_card"),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddCircleOutline,
                        contentDescription = stringResource(R.string.quick_manual_title),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = stringResource(R.string.quick_manual_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.quick_manual_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(
            onClick = onOpenSdBooking,
            modifier = Modifier
                .weight(1f)
                .testTag("quick_sd_booking_card"),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = sdContainerColor),
            border = BorderStroke(1.dp, sdBorderColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(sdIconContainerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EventBusy,
                        contentDescription = stringResource(R.string.quick_sd_title),
                        tint = sdIconTint
                    )
                }
                Text(
                    text = stringResource(R.string.quick_sd_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(
                        R.string.quick_sd_subtitle,
                        DateTimeUtils.formatCompactHoursGerman(defaultSdMinutes)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = sdSubtitleColor
                )
            }
        }
    }
}

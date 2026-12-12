package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TimerOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TimeEntryEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZeitKontoColors
import com.example.util.BreakPolicy
import com.example.util.DateTimeUtils
import kotlin.math.roundToInt

private enum class WorkInputMode {
    DURATION,
    TIME_RANGE
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClockOutConfirmationSheet(
    startedAtMillis: Long,
    endedAtMillis: Long,
    initialNote: String,
    defaultBreakMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (
        startTimeMinutes: Int,
        endTimeMinutes: Int,
        grossMinutes: Int,
        breakMinutes: Int,
        note: String
    ) -> Unit,
    isAutoClockOutReview: Boolean = false,
    onDiscard: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val computedMinutes = ((endedAtMillis - startedAtMillis).coerceAtLeast(60_000L) / 60_000.0)
        .roundToInt()
        .coerceAtLeast(1)

    val initialStartMinutes = DateTimeUtils.millisToMinutesOfDayLocal(startedAtMillis)
    val initialEndMinutes = DateTimeUtils.millisToMinutesOfDayLocal(endedAtMillis)
    val startEpochDay = DateTimeUtils.millisToEpochDayLocal(startedAtMillis)
    val endEpochDay = DateTimeUtils.millisToEpochDayLocal(endedAtMillis)
    val isOvernightSession = endEpochDay > startEpochDay

    var startMinutes by remember(startedAtMillis, endedAtMillis) { mutableIntStateOf(initialStartMinutes) }
    var endMinutes by remember(startedAtMillis, endedAtMillis) { mutableIntStateOf(initialEndMinutes) }
    var timesEditedManually by remember(startedAtMillis, endedAtMillis) { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val initialHoursText = (computedMinutes / 60).toString()
    val initialMinutesText = (computedMinutes % 60).toString()
    var hoursText by remember(startedAtMillis, endedAtMillis) { mutableStateOf(initialHoursText) }
    var minutesText by remember(startedAtMillis, endedAtMillis) { mutableStateOf(initialMinutesText) }
    var breakEditedManually by remember(startedAtMillis, endedAtMillis) { mutableStateOf(false) }
    var breakText by remember(startedAtMillis, endedAtMillis) {
        mutableStateOf(
            BreakPolicy.resolveDefaultBreakMinutes(defaultBreakMinutes, computedMinutes).toString()
        )
    }
    var note by remember(startedAtMillis, endedAtMillis) { mutableStateOf(initialNote) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val grossMinutes = ((hoursText.toIntOrNull() ?: 0).coerceAtLeast(0) * 60) +
        (minutesText.toIntOrNull() ?: 0).coerceIn(0, 59)

    LaunchedEffect(grossMinutes, defaultBreakMinutes, breakEditedManually) {
        if (!breakEditedManually && BreakPolicy.isAutomatic(defaultBreakMinutes)) {
            breakText = BreakPolicy.statutoryMinimumBreakMinutes(grossMinutes).toString()
        }
    }

    val breakMinutes = (breakText.toIntOrNull() ?: 0).coerceAtLeast(0)
    val netMinutes = (grossMinutes - breakMinutes).coerceAtLeast(0)
    val extended = LocalZeitKontoColors.current
    val hasUserAdjusted = timesEditedManually ||
        breakEditedManually ||
        hoursText != initialHoursText ||
        minutesText != initialMinutesText ||
        note != initialNote

    fun syncDurationFromTimes(newStart: Int, newEnd: Int) {
        val diff = if (isOvernightSession && newEnd < newStart) {
            (1440 - newStart) + newEnd
        } else {
            newEnd - newStart
        }
        if (diff > 0) {
            hoursText = (diff / 60).toString()
            minutesText = (diff % 60).toString()
            errorMessage = null
        } else {
            hoursText = "0"
            minutesText = "0"
            errorMessage = "Die Ausstempelzeit muss nach der Einstempelzeit liegen."
        }
    }

    fun syncEndTimeFromDuration(newHoursText: String, newMinutesText: String) {
        val h = (newHoursText.toIntOrNull() ?: 0).coerceAtLeast(0)
        val m = (newMinutesText.toIntOrNull() ?: 0).coerceIn(0, 59)
        val total = h * 60 + m
        if (total > 0) {
            if (startMinutes + total <= 1439) {
                endMinutes = startMinutes + total
            } else if (isOvernightSession && total < 1440) {
                endMinutes = (startMinutes + total) % 1440
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isAutoClockOutReview) {
                        stringResource(R.string.sheet_auto_clock_out_title)
                    } else {
                        stringResource(R.string.sheet_clock_out_title)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = DateTimeUtils.formatEpochDayGermanShort(startEpochDay),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (isAutoClockOutReview && onDiscard != null) {
                        IconButton(
                            onClick = { showDiscardConfirm = true },
                            modifier = Modifier.testTag("auto_clockout_discard_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.action_discard_session),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            if (isAutoClockOutReview) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auto_clockout_info_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.TimerOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(20.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.auto_clock_out_banner_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = stringResource(R.string.auto_clock_out_banner_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.clockout_time_range_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TimePickerFieldButton(
                        label = stringResource(R.string.field_clock_in_time),
                        minutesOfDay = startMinutes,
                        onClick = { showStartTimePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clockout_start_time_button")
                    )
                    TimePickerFieldButton(
                        label = stringResource(R.string.field_clock_out_time),
                        minutesOfDay = endMinutes,
                        onClick = { showEndTimePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clockout_end_time_button")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = hoursText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter(Char::isDigit).take(2)
                        hoursText = cleaned
                        syncEndTimeFromDuration(cleaned, minutesText)
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.field_hours)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("clockout_hours_input")
                )
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter(Char::isDigit).take(2)
                        minutesText = cleaned
                        syncEndTimeFromDuration(hoursText, cleaned)
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.field_minutes)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("clockout_minutes_input")
                )
            }

            BreakMinutesSelector(
                breakText = breakText,
                autoStatutoryActive = !breakEditedManually && BreakPolicy.isAutomatic(defaultBreakMinutes),
                onBreakTextChange = {
                    breakEditedManually = true
                    breakText = it
                    errorMessage = null
                }
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(500) },
                label = { Text(stringResource(R.string.field_note)) },
                placeholder = { Text(stringResource(R.string.field_note_work_placeholder)) },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clockout_note_input")
            )

            SummaryPreviewBanner(
                label = stringResource(R.string.preview_net_work),
                value = DateTimeUtils.formatSignedHoursMinutes(netMinutes),
                subValue = DateTimeUtils.formatDecimalHoursGerman(netMinutes, includeSign = true),
                accentColor = extended.workAccent,
                containerColor = extended.workContainer
            )

            errorMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("clockout_cancel_button")
                ) {
                    Text(
                        if (isAutoClockOutReview) {
                            stringResource(R.string.action_later)
                        } else {
                            stringResource(R.string.action_cancel)
                        }
                    )
                }
                Button(
                    onClick = {
                        val invalidRange = timesEditedManually && (
                            if (isOvernightSession) endMinutes == startMinutes else endMinutes <= startMinutes
                        )
                        when {
                            invalidRange ->
                                errorMessage = "Die Ausstempelzeit muss nach der Einstempelzeit liegen."
                            grossMinutes <= 0 ->
                                errorMessage = "Bitte eine Dauer größer als 0 Minuten angeben."
                            breakMinutes > grossMinutes ->
                                errorMessage = "Der Pausenabzug darf nicht größer als die Arbeitszeit sein."
                            else -> onConfirm(startMinutes, endMinutes, grossMinutes, breakMinutes, note)
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("clockout_save_button")
                ) {
                    Text(
                        when {
                            isAutoClockOutReview && !hasUserAdjusted ->
                                stringResource(R.string.action_confirm_auto_clock_out)
                            isAutoClockOutReview ->
                                stringResource(R.string.action_save_adjusted_time)
                            else ->
                                stringResource(R.string.action_save)
                        }
                    )
                }
            }
        }
    }

    if (showStartTimePicker) {
        EntryTimePickerDialog(
            title = stringResource(R.string.field_clock_in_time),
            initialMinutesOfDay = startMinutes,
            onDismiss = { showStartTimePicker = false },
            onConfirm = { picked ->
                startMinutes = picked
                timesEditedManually = true
                showStartTimePicker = false
                syncDurationFromTimes(picked, endMinutes)
            }
        )
    }

    if (showEndTimePicker) {
        EntryTimePickerDialog(
            title = stringResource(R.string.field_clock_out_time),
            initialMinutesOfDay = endMinutes,
            onDismiss = { showEndTimePicker = false },
            onConfirm = { picked ->
                endMinutes = picked
                timesEditedManually = true
                showEndTimePicker = false
                syncDurationFromTimes(startMinutes, picked)
            }
        )
    }

    if (showDiscardConfirm && onDiscard != null) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text(stringResource(R.string.auto_clock_out_discard_title)) },
            text = { Text(stringResource(R.string.auto_clock_out_discard_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDiscard()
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkEntrySheet(
    existingEntry: TimeEntryEntity? = null,
    defaultBreakMinutes: Int = BreakPolicy.AUTO_STATUTORY_BREAK,
    onDismiss: () -> Unit,
    onSave: (
        dateEpochDay: Long,
        startTimeMinutes: Int?,
        endTimeMinutes: Int?,
        grossMinutes: Int,
        breakMinutes: Int,
        note: String
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialMode = if (existingEntry?.startTimeMinutes != null && existingEntry.endTimeMinutes != null) {
        WorkInputMode.TIME_RANGE
    } else {
        WorkInputMode.DURATION
    }

    var dateEpochDay by remember { mutableLongStateOf(existingEntry?.dateEpochDay ?: DateTimeUtils.todayEpochDay()) }
    var inputMode by remember { mutableStateOf(initialMode) }
    var hoursText by remember {
        mutableStateOf(
            if (existingEntry != null) (existingEntry.grossMinutes / 60).toString() else "2"
        )
    }
    var minutesText by remember {
        mutableStateOf(
            if (existingEntry != null) (existingEntry.grossMinutes % 60).toString() else "0"
        )
    }
    var startMinutes by remember { mutableIntStateOf(existingEntry?.startTimeMinutes ?: 18 * 60) }
    var endMinutes by remember { mutableIntStateOf(existingEntry?.endTimeMinutes ?: 20 * 60) }
    var breakEditedManually by remember { mutableStateOf(existingEntry != null) }
    var breakText by remember {
        mutableStateOf(
            (existingEntry?.breakMinutes
                ?: BreakPolicy.resolveDefaultBreakMinutes(defaultBreakMinutes, 120)).toString()
        )
    }
    var note by remember { mutableStateOf(existingEntry?.note.orEmpty()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val grossMinutes = when (inputMode) {
        WorkInputMode.DURATION -> ((hoursText.toIntOrNull() ?: 0).coerceAtLeast(0) * 60) +
            (minutesText.toIntOrNull() ?: 0).coerceIn(0, 59)
        WorkInputMode.TIME_RANGE -> (endMinutes - startMinutes).coerceAtLeast(0)
    }

    LaunchedEffect(grossMinutes, defaultBreakMinutes, breakEditedManually) {
        if (!breakEditedManually && BreakPolicy.isAutomatic(defaultBreakMinutes)) {
            breakText = BreakPolicy.statutoryMinimumBreakMinutes(grossMinutes).toString()
        }
    }

    val breakMinutes = (breakText.toIntOrNull() ?: 0).coerceAtLeast(0)
    val netMinutes = (grossMinutes - breakMinutes).coerceAtLeast(0)
    val extended = LocalZeitKontoColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingEntry == null) {
                        stringResource(R.string.sheet_manual_title)
                    } else {
                        stringResource(R.string.sheet_edit_work_title)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f)
                )
                if (existingEntry != null && onDelete != null) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("delete_work_entry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            DateSelectorRow(
                dateEpochDay = dateEpochDay,
                onClick = { showDatePicker = true }
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = inputMode == WorkInputMode.DURATION,
                    onClick = {
                        inputMode = WorkInputMode.DURATION
                        errorMessage = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("mode_duration_button")
                ) {
                    Text(stringResource(R.string.field_input_mode_duration))
                }
                SegmentedButton(
                    selected = inputMode == WorkInputMode.TIME_RANGE,
                    onClick = {
                        inputMode = WorkInputMode.TIME_RANGE
                        errorMessage = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("mode_range_button")
                ) {
                    Text(stringResource(R.string.field_input_mode_range))
                }
            }

            if (inputMode == WorkInputMode.DURATION) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = hoursText,
                        onValueChange = {
                            hoursText = it.filter(Char::isDigit).take(2)
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.field_hours)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_hours_input")
                    )
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = {
                            minutesText = it.filter(Char::isDigit).take(2)
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.field_minutes)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_minutes_input")
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(30 to "0,5 h", 60 to "1 h", 120 to "2 h", 240 to "4 h", 450 to "7,5 h").forEach { (mins, label) ->
                        FilterChip(
                            selected = grossMinutes == mins,
                            onClick = {
                                hoursText = (mins / 60).toString()
                                minutesText = (mins % 60).toString()
                                errorMessage = null
                            },
                            label = { Text(label) }
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TimePickerFieldButton(
                        label = stringResource(R.string.field_start_time),
                        minutesOfDay = startMinutes,
                        onClick = { showStartTimePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("start_time_button")
                    )
                    TimePickerFieldButton(
                        label = stringResource(R.string.field_end_time),
                        minutesOfDay = endMinutes,
                        onClick = { showEndTimePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("end_time_button")
                    )
                }
            }

            BreakMinutesSelector(
                breakText = breakText,
                autoStatutoryActive = !breakEditedManually && BreakPolicy.isAutomatic(defaultBreakMinutes),
                onBreakTextChange = {
                    breakEditedManually = true
                    breakText = it
                    errorMessage = null
                }
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(500) },
                label = { Text(stringResource(R.string.field_note)) },
                placeholder = { Text(stringResource(R.string.field_note_work_placeholder)) },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_note_input")
            )

            SummaryPreviewBanner(
                label = stringResource(R.string.preview_net_work),
                value = DateTimeUtils.formatSignedHoursMinutes(netMinutes),
                subValue = DateTimeUtils.formatDecimalHoursGerman(netMinutes, includeSign = true),
                accentColor = extended.workAccent,
                containerColor = extended.workContainer
            )

            errorMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("manual_cancel_button")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        when {
                            inputMode == WorkInputMode.TIME_RANGE && endMinutes <= startMinutes ->
                                errorMessage = "Die Endzeit muss nach der Startzeit liegen."
                            grossMinutes <= 0 ->
                                errorMessage = "Bitte eine Dauer größer als 0 Minuten angeben."
                            breakMinutes > grossMinutes ->
                                errorMessage = "Der Pausenabzug darf nicht größer als die Arbeitszeit sein."
                            else -> onSave(
                                dateEpochDay,
                                if (inputMode == WorkInputMode.TIME_RANGE) startMinutes else null,
                                if (inputMode == WorkInputMode.TIME_RANGE) endMinutes else null,
                                grossMinutes,
                                breakMinutes,
                                note
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("manual_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showDatePicker) {
        EntryDatePickerDialog(
            initialEpochDay = dateEpochDay,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                dateEpochDay = it
                showDatePicker = false
            }
        )
    }

    if (showStartTimePicker) {
        EntryTimePickerDialog(
            title = stringResource(R.string.field_start_time),
            initialMinutesOfDay = startMinutes,
            onDismiss = { showStartTimePicker = false },
            onConfirm = {
                startMinutes = it
                showStartTimePicker = false
                errorMessage = null
            }
        )
    }

    if (showEndTimePicker) {
        EntryTimePickerDialog(
            title = stringResource(R.string.field_end_time),
            initialMinutesOfDay = endMinutes,
            onDismiss = { showEndTimePicker = false },
            onConfirm = {
                endMinutes = it
                showEndTimePicker = false
                errorMessage = null
            }
        )
    }

    if (showDeleteConfirm && existingEntry != null && onDelete != null) {
        DeleteConfirmationDialog(
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                onDelete(existingEntry.id)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SdBookingSheet(
    existingEntry: TimeEntryEntity? = null,
    defaultSdMinutes: Int = 450,
    currentTotalBalanceMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (dateEpochDay: Long, durationMinutes: Int, note: String) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialDuration = existingEntry?.netMinutes ?: defaultSdMinutes

    var dateEpochDay by remember { mutableLongStateOf(existingEntry?.dateEpochDay ?: DateTimeUtils.todayEpochDay()) }
    var hoursText by remember { mutableStateOf((initialDuration / 60).toString()) }
    var minutesText by remember { mutableStateOf((initialDuration % 60).toString()) }
    var note by remember { mutableStateOf(existingEntry?.note ?: "SD-Buchung") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showNegativeBalanceConfirm by remember { mutableStateOf(false) }

    val durationMinutes = ((hoursText.toIntOrNull() ?: 0).coerceAtLeast(0) * 60) +
        (minutesText.toIntOrNull() ?: 0).coerceIn(0, 59)

    val adjustedBalance = DateTimeUtils.balanceAfterSdBooking(
        currentTotalBalanceMinutes = currentTotalBalanceMinutes,
        sdDurationMinutes = durationMinutes,
        existingEntrySignedMinutes = existingEntry?.signedMinutes ?: 0
    )
    val willBeNegative = adjustedBalance < 0

    val extended = LocalZeitKontoColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingEntry == null) {
                        stringResource(R.string.sheet_sd_title)
                    } else {
                        stringResource(R.string.sheet_edit_sd_title)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f)
                )
                if (existingEntry != null && onDelete != null) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("delete_sd_entry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            DateSelectorRow(
                dateEpochDay = dateEpochDay,
                onClick = { showDatePicker = true }
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    450 to "7,5 h (Standard)",
                    225 to "3,75 h (½ Tag)",
                    480 to "8,0 h",
                    240 to "4,0 h"
                ).forEach { (mins, label) ->
                    FilterChip(
                        selected = durationMinutes == mins,
                        onClick = {
                            hoursText = (mins / 60).toString()
                            minutesText = (mins % 60).toString()
                            errorMessage = null
                        },
                        label = { Text(label) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = hoursText,
                    onValueChange = {
                        hoursText = it.filter(Char::isDigit).take(2)
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.field_hours)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sd_hours_input")
                )
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = {
                        minutesText = it.filter(Char::isDigit).take(2)
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.field_minutes)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sd_minutes_input")
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(500) },
                label = { Text(stringResource(R.string.field_note)) },
                placeholder = { Text(stringResource(R.string.field_note_sd_placeholder)) },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sd_note_input")
            )

            SummaryPreviewBanner(
                label = stringResource(R.string.preview_sd_deduction),
                value = DateTimeUtils.formatSignedHoursMinutes(-durationMinutes),
                subValue = "${stringResource(R.string.preview_new_balance)}: ${
                    DateTimeUtils.formatSignedHoursMinutes(adjustedBalance)
                }",
                accentColor = if (willBeNegative) MaterialTheme.colorScheme.error else extended.sdAccent,
                containerColor = if (willBeNegative) MaterialTheme.colorScheme.errorContainer else extended.sdContainer
            )

            errorMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("sd_cancel_button")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        if (durationMinutes <= 0) {
                            errorMessage = "Bitte eine Dauer größer als 0 Minuten angeben."
                        } else if (willBeNegative) {
                            showNegativeBalanceConfirm = true
                        } else {
                            onSave(dateEpochDay, durationMinutes, note)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.sdAccent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("sd_confirm_button")
                ) {
                    Text(
                        if (existingEntry == null) {
                            stringResource(R.string.action_book_sd)
                        } else {
                            stringResource(R.string.action_save)
                        }
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        EntryDatePickerDialog(
            initialEpochDay = dateEpochDay,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                dateEpochDay = it
                showDatePicker = false
            }
        )
    }

    if (showDeleteConfirm && existingEntry != null && onDelete != null) {
        DeleteConfirmationDialog(
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                onDelete(existingEntry.id)
            }
        )
    }

    if (showNegativeBalanceConfirm) {
        NegativeBalanceSdConfirmDialog(
            deductionMinutes = durationMinutes,
            resultingBalanceMinutes = adjustedBalance,
            isEditing = existingEntry != null,
            onDismiss = { showNegativeBalanceConfirm = false },
            onConfirm = {
                showNegativeBalanceConfirm = false
                onSave(dateEpochDay, durationMinutes, note)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BreakMinutesSelector(
    breakText: String,
    autoStatutoryActive: Boolean = false,
    onBreakTextChange: (String) -> Unit
) {
    val currentBreak = breakText.toIntOrNull() ?: 0
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.field_break_minutes),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (autoStatutoryActive) {
                Text(
                    text = stringResource(R.string.break_auto_statutory_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(0, 15, 30, 45, 60).forEach { preset ->
                FilterChip(
                    selected = currentBreak == preset,
                    onClick = { onBreakTextChange(preset.toString()) },
                    label = { Text("$preset Min.") }
                )
            }
        }
        OutlinedTextField(
            value = breakText,
            onValueChange = { onBreakTextChange(it.filter(Char::isDigit).take(3)) },
            label = { Text("Individueller Pausenabzug (Min.)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("break_minutes_input")
        )
    }
}

@Composable
private fun DateSelectorRow(
    dateEpochDay: Long,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("date_selector_button"),
        shape = MaterialTheme.shapes.small
    ) {
        Icon(
            imageVector = Icons.Outlined.CalendarToday,
            contentDescription = stringResource(R.string.cd_date_picker),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "${stringResource(R.string.field_date)}: ${
                DateTimeUtils.formatEpochDayGermanWithWeekday(dateEpochDay)
            }",
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun TimePickerFieldButton(
    label: String,
    minutesOfDay: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(54.dp),
        shape = MaterialTheme.shapes.small
    ) {
        Icon(
            imageVector = Icons.Outlined.Schedule,
            contentDescription = label,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.Start) {
            Text(text = label, style = MaterialTheme.typography.labelSmall)
            Text(
                text = "${DateTimeUtils.formatMinutesOfDay(minutesOfDay)} Uhr",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily)
            )
        }
    }
}

@Composable
private fun SummaryPreviewBanner(
    label: String,
    value: String,
    subValue: String,
    accentColor: androidx.compose.ui.graphics.Color,
    containerColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor
                )
                Text(
                    text = subValue,
                    style = MaterialTheme.typography.bodySmall,
                    color = accentColor.copy(alpha = 0.85f)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryDatePickerDialog(
    initialEpochDay: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = DateTimeUtils.epochDayToUtcMillis(initialEpochDay)
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val selected = state.selectedDateMillis
                    if (selected != null) {
                        onConfirm(DateTimeUtils.utcMillisToEpochDay(selected))
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text("Übernehmen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    ) {
        DatePicker(state = state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryTimePickerDialog(
    title: String,
    initialMinutesOfDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = (initialMinutesOfDay / 60).coerceIn(0, 23),
        initialMinute = (initialMinutesOfDay % 60).coerceIn(0, 59),
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text("Übernehmen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun DeleteConfirmationDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_confirm_title)) },
        text = { Text(stringResource(R.string.delete_confirm_message)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun NegativeBalanceSdConfirmDialog(
    deductionMinutes: Int,
    resultingBalanceMinutes: Int,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(stringResource(R.string.sd_negative_balance_confirm_title))
        },
        text = {
            Text(
                text = stringResource(
                    R.string.sd_negative_balance_confirm_message,
                    DateTimeUtils.formatSignedHoursMinutes(-deductionMinutes),
                    DateTimeUtils.formatSignedHoursMinutes(resultingBalanceMinutes)
                )
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("sd_negative_confirm_button")
            ) {
                Text(
                    if (isEditing) {
                        stringResource(R.string.action_save_anyway)
                    } else {
                        stringResource(R.string.action_book_sd_anyway)
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("sd_negative_cancel_button")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

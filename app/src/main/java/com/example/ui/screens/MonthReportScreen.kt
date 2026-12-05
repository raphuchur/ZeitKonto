package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.EntryType
import com.example.data.local.TimeEntryEntity
import com.example.data.pdf.PdfReportScope
import com.example.ui.TimeTrackerUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EntryRowCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZeitKontoColors
import com.example.util.DateTimeUtils
import com.example.util.YearMonthKey

@Composable
fun MonthReportScreen(
    uiState: TimeTrackerUiState,
    onSelectScope: (PdfReportScope) -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onResetToCurrentPeriod: () -> Unit,
    onPreviewPdfClick: () -> Unit,
    onSavePdfClick: () -> Unit,
    onSharePdfClick: () -> Unit,
    onEditEntry: (TimeEntryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = uiState.reportSummary
    val scope = summary.scope
    val extended = LocalZeitKontoColors.current
    val currentMonth = YearMonthKey.current()
    val isCurrentPeriod = when (scope) {
        PdfReportScope.MONTH -> summary.month == currentMonth
        PdfReportScope.YEAR -> summary.year == currentMonth.year
        PdfReportScope.ALL -> true
    }

    val scopes = listOf(
        PdfReportScope.MONTH to stringResource(R.string.report_scope_month),
        PdfReportScope.YEAR to stringResource(R.string.report_scope_year),
        PdfReportScope.ALL to stringResource(R.string.report_scope_all)
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "report_scope_selector") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                scopes.forEachIndexed { index, (itemScope, label) ->
                    SegmentedButton(
                        selected = scope == itemScope,
                        onClick = { onSelectScope(itemScope) },
                        shape = SegmentedButtonDefaults.itemShape(index, scopes.size),
                        modifier = Modifier.testTag("report_scope_${itemScope.name.lowercase()}")
                    ) {
                        Text(label)
                    }
                }
            }
        }

        item(key = "period_stepper") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (scope == PdfReportScope.ALL) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DateRange,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.report_all_period_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = summary.periodLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("selected_period_label")
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = onPreviousPeriod,
                            modifier = Modifier.testTag("previous_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = if (scope == PdfReportScope.YEAR) {
                                    stringResource(R.string.cd_previous_year)
                                } else {
                                    stringResource(R.string.cd_previous_month)
                                }
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = summary.periodLabel,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("selected_period_label")
                            )
                            if (!isCurrentPeriod) {
                                TextButton(
                                    onClick = onResetToCurrentPeriod,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Text(
                                        text = if (scope == PdfReportScope.YEAR) {
                                            stringResource(R.string.report_reset_current_year)
                                        } else {
                                            stringResource(R.string.report_reset_current_month)
                                        },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onNextPeriod,
                            modifier = Modifier.testTag("next_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = if (scope == PdfReportScope.YEAR) {
                                    stringResource(R.string.cd_next_year)
                                } else {
                                    stringResource(R.string.cd_next_month)
                                }
                            )
                        }
                    }
                }
            }
        }

        item(key = "kpi_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MonthKpiCard(
                        label = stringResource(R.string.kpi_work_month),
                        value = DateTimeUtils.formatSignedHoursMinutes(summary.workMinutes, " h"),
                        subValue = DateTimeUtils.formatDecimalHoursGerman(summary.workMinutes),
                        accent = extended.workAccent,
                        modifier = Modifier.weight(1f)
                    )
                    MonthKpiCard(
                        label = stringResource(R.string.kpi_sd_month),
                        value = if (summary.sdMinutes > 0) {
                            DateTimeUtils.formatSignedHoursMinutes(-summary.sdMinutes, " h")
                        } else {
                            "0:00 h"
                        },
                        subValue = DateTimeUtils.formatDecimalHoursGerman(summary.sdMinutes),
                        accent = if (summary.sdMinutes > 0) extended.sdAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (scope == PdfReportScope.ALL) {
                        val workCount = summary.entries.count { it.entryType == EntryType.WORK }
                        val sdCount = summary.entries.count { it.entryType == EntryType.SD_BOOKING }
                        MonthKpiCard(
                            label = stringResource(R.string.total_entries_short),
                            value = "${summary.entries.size}",
                            subValue = "$workCount Arbeit · $sdCount SD",
                            accent = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        MonthKpiCard(
                            label = if (scope == PdfReportScope.YEAR) {
                                stringResource(R.string.kpi_net_year)
                            } else {
                                stringResource(R.string.kpi_net_month)
                            },
                            value = DateTimeUtils.formatSignedHoursMinutes(summary.netMinutes, " h"),
                            subValue = DateTimeUtils.formatDecimalHoursGerman(summary.netMinutes, includeSign = true),
                            accent = if (summary.netMinutes >= 0) MaterialTheme.colorScheme.primary else extended.sdAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    MonthKpiCard(
                        label = stringResource(R.string.kpi_total_balance),
                        value = DateTimeUtils.formatSignedHoursMinutes(summary.cumulativeBalanceAtPeriodEnd, " h"),
                        subValue = if (summary.cumulativeBalanceAtPeriodEnd != uiState.totalBalanceMinutes) {
                            "Aktuell: ${DateTimeUtils.formatSignedHoursMinutes(uiState.totalBalanceMinutes, " h")}"
                        } else {
                            DateTimeUtils.formatDecimalHoursGerman(summary.cumulativeBalanceAtPeriodEnd, includeSign = true)
                        },
                        accent = MaterialTheme.colorScheme.primary,
                        highlighted = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "pdf_export_card") {
            val pdfCardTitle = when (scope) {
                PdfReportScope.MONTH -> stringResource(R.string.pdf_card_title_month)
                PdfReportScope.YEAR -> stringResource(R.string.pdf_card_title_year)
                PdfReportScope.ALL -> stringResource(R.string.pdf_card_title_all)
            }
            val pdfCardDesc = when (scope) {
                PdfReportScope.MONTH -> stringResource(R.string.pdf_card_desc_month)
                PdfReportScope.YEAR -> stringResource(R.string.pdf_card_desc_year)
                PdfReportScope.ALL -> stringResource(R.string.pdf_card_desc_all)
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pdfCardTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = pdfCardDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (uiState.isExportBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Badge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (uiState.userProfile.hasAnyData) {
                                    stringResource(R.string.pdf_profile_preview, uiState.userProfile.summaryLine())
                                } else {
                                    stringResource(R.string.pdf_profile_empty_hint)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = onPreviewPdfClick,
                        enabled = !uiState.isExportBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_pdf_preview_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_pdf_preview))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onSavePdfClick,
                            enabled = !uiState.isExportBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_pdf_save_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_pdf_save))
                        }

                        OutlinedButton(
                            onClick = onSharePdfClick,
                            enabled = !uiState.isExportBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_pdf_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_pdf_share))
                        }
                    }
                }
            }
        }

        item(key = "month_entries_heading") {
            val sectionTitle = when (scope) {
                PdfReportScope.MONTH -> stringResource(R.string.month_entries_section)
                PdfReportScope.YEAR -> stringResource(R.string.year_entries_section, summary.year)
                PdfReportScope.ALL -> stringResource(R.string.all_entries_section)
            }
            Text(
                text = "$sectionTitle (${summary.entries.size})",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (summary.entries.isEmpty()) {
            item(key = "month_empty") {
                val emptyTitle = when (scope) {
                    PdfReportScope.MONTH -> stringResource(R.string.empty_month_title)
                    PdfReportScope.YEAR -> stringResource(R.string.empty_year_title, summary.year)
                    PdfReportScope.ALL -> stringResource(R.string.empty_all_report_title)
                }
                val emptyHint = when (scope) {
                    PdfReportScope.MONTH -> stringResource(R.string.empty_month_hint)
                    PdfReportScope.YEAR -> stringResource(R.string.empty_year_hint)
                    PdfReportScope.ALL -> stringResource(R.string.empty_all_report_hint)
                }
                EmptyStateCard(
                    icon = Icons.Outlined.CalendarMonth,
                    title = emptyTitle,
                    subtitle = emptyHint
                )
            }
        } else {
            items(
                items = summary.entries,
                key = { it.id }
            ) { entry ->
                EntryRowCard(
                    entry = entry,
                    onClick = { onEditEntry(entry) }
                )
            }
        }

        item(key = "month_bottom_spacer") {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MonthKpiCard(
    label: String,
    value: String,
    subValue: String,
    accent: Color,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
            Text(
                text = subValue,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.EntryType
import com.example.data.local.TimeEntryEntity
import com.example.ui.HistoryFilter
import com.example.ui.TimeTrackerUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EntryRowCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZeitKontoColors
import com.example.util.DateTimeUtils
import com.example.util.YearMonthKey

@Composable
fun HistoryScreen(
    uiState: TimeTrackerUiState,
    onSelectFilter: (HistoryFilter) -> Unit,
    onEditEntry: (TimeEntryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val workCount = remember(uiState.allEntries) {
        uiState.allEntries.count { it.entryType == EntryType.WORK }
    }
    val sdCount = remember(uiState.allEntries) {
        uiState.allEntries.count { it.entryType == EntryType.SD_BOOKING }
    }
    val groupedByMonth = remember(uiState.filteredHistoryEntries) {
        uiState.filteredHistoryEntries
            .groupBy { it.yearMonth }
            .entries
            .sortedByDescending { it.key }
    }
    val extended = LocalZeitKontoColors.current

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = uiState.historyFilter == HistoryFilter.ALL,
                onClick = { onSelectFilter(HistoryFilter.ALL) },
                label = { Text("${stringResource(R.string.filter_all)} (${uiState.allEntries.size})") },
                modifier = Modifier.testTag("filter_all_chip")
            )
            FilterChip(
                selected = uiState.historyFilter == HistoryFilter.WORK,
                onClick = { onSelectFilter(HistoryFilter.WORK) },
                label = { Text("${stringResource(R.string.filter_work)} ($workCount)") },
                modifier = Modifier.testTag("filter_work_chip")
            )
            FilterChip(
                selected = uiState.historyFilter == HistoryFilter.SD_BOOKING,
                onClick = { onSelectFilter(HistoryFilter.SD_BOOKING) },
                label = { Text("${stringResource(R.string.filter_sd)} ($sdCount)") },
                modifier = Modifier.testTag("filter_sd_chip")
            )
        }

        if (groupedByMonth.isEmpty()) {
            BoxEmptyWrapper(
                title = stringResource(R.string.empty_history_title),
                subtitle = stringResource(R.string.empty_history_hint)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                groupedByMonth.forEach { (monthKeyRaw, monthEntries) ->
                    val monthLabel = YearMonthKey.parse(monthKeyRaw)?.formatGermanLabel() ?: monthKeyRaw
                    val monthDelta = monthEntries.sumOf { it.signedMinutes }

                    item(key = "header_$monthKeyRaw") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = monthLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = DateTimeUtils.formatSignedHoursMinutes(monthDelta, " h"),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = if (monthDelta >= 0) extended.workAccent else extended.sdAccent
                            )
                        }
                    }

                    items(
                        items = monthEntries,
                        key = { it.id }
                    ) { entry ->
                        EntryRowCard(
                            entry = entry,
                            onClick = { onEditEntry(entry) }
                        )
                    }
                }

                item(key = "history_bottom_spacer") {
                    Spacer(modifier = Modifier.height(72.dp))
                }
            }
        }
    }
}

@Composable
private fun BoxEmptyWrapper(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        EmptyStateCard(
            icon = Icons.Outlined.History,
            title = title,
            subtitle = subtitle
        )
    }
}

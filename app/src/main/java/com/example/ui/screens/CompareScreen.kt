package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ComparisonRecord
import com.example.data.model.ComparisonStatus
import com.example.data.model.FareCalculator
import com.example.data.model.TransitFormatters
import com.example.ui.components.StationCodePill
import com.example.ui.components.StatusBadge
import com.example.ui.state.CompareFilter
import com.example.ui.state.MainUiState
import com.example.ui.theme.LocalTransitStatusColors
import com.example.ui.theme.MonoStyles

@Composable
fun CompareScreen(
    uiState: MainUiState,
    onRefreshComparison: () -> Unit,
    onSyncPending: () -> Unit,
    onSelectFilter: (CompareFilter) -> Unit,
    onOpenServerSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalTransitStatusColors.current
    val report = uiState.comparisonReport

    val filteredRecords = remember(report, uiState.compareFilter) {
        val list = report?.records.orEmpty()
        when (uiState.compareFilter) {
            CompareFilter.ALL -> list
            CompareFilter.ISSUES -> list.filter { it.status != ComparisonStatus.MATCHED }
            CompareFilter.MISSING -> list.filter {
                it.status == ComparisonStatus.MISSING_ON_SERVER ||
                    it.status == ComparisonStatus.MISSING_LOCAL
            }
            CompareFilter.MISMATCHED -> list.filter { it.status == ComparisonStatus.MISMATCHED }
            CompareFilter.MATCHED -> list.filter { it.status == ComparisonStatus.MATCHED }
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            item(key = "header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Local vs Server",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (report != null) {
                                "Last checked ${TransitFormatters.formatClock(report.fetchedAtMillis)}"
                            } else {
                                "Compare Room records against central SQLite"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenServerSettings,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("URL")
                    }
                }
            }

            item(key = "actions") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onRefreshComparison,
                        enabled = !uiState.isComparing,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("refresh_compare_button")
                    ) {
                        if (uiState.isComparing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (uiState.isComparing) "Checking…" else "Compare now")
                    }
                    OutlinedButton(
                        onClick = onSyncPending,
                        enabled = !uiState.isSyncing && !uiState.offlineMode && uiState.pendingCount > 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync (${uiState.pendingCount})")
                    }
                }
            }

            if (uiState.comparisonError != null) {
                item(key = "error_banner") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = statusColors.alertBg,
                        border = BorderStroke(1.dp, statusColors.alert.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.offlineMode) Icons.Rounded.CloudOff else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = statusColors.alert
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Server comparison unavailable",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = statusColors.alert
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = uiState.comparisonError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (report != null) {
                item(key = "summary_metrics") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CompareStatTile(
                            label = "MATCHED",
                            value = report.matchedCount.toString(),
                            color = statusColors.synced,
                            bgColor = statusColors.syncedBg,
                            modifier = Modifier.weight(1f)
                        )
                        CompareStatTile(
                            label = "NO SERVER",
                            value = report.missingOnServerCount.toString(),
                            color = statusColors.pending,
                            bgColor = statusColors.pendingBg,
                            modifier = Modifier.weight(1f)
                        )
                        CompareStatTile(
                            label = "NO LOCAL",
                            value = report.missingLocalCount.toString(),
                            color = statusColors.info,
                            bgColor = statusColors.infoBg,
                            modifier = Modifier.weight(1f)
                        )
                        CompareStatTile(
                            label = "MISMATCH",
                            value = report.mismatchedCount.toString(),
                            color = statusColors.alert,
                            bgColor = statusColors.alertBg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "filters") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        CompareFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = uiState.compareFilter == filter,
                                onClick = { onSelectFilter(filter) },
                                label = { Text(filter.label) },
                                modifier = Modifier.testTag("compare_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                if (filteredRecords.isEmpty()) {
                    item(key = "empty_filtered") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = statusColors.synced,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (report.records.isEmpty()) "No records yet" else "No records in this filter",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (report.records.isEmpty()) {
                                        "Create taps on the Gate tab, sync them, then compare."
                                    } else {
                                        "Switch filters to inspect other reconciliation states."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = filteredRecords,
                        key = { it.id }
                    ) { record ->
                        ComparisonRecordCard(record = record)
                    }
                }

                // Server revenue snapshot
                item(key = "revenue_footer") {
                    val totalEntries = report.serverSummaries.sumOf { it.entries }
                    val totalExits = report.serverSummaries.sumOf { it.exits }
                    val totalRevenueSen = report.serverSummaries.sumOf { it.revenueSen }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Server Totals (36 Stations)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Entries: $totalEntries • Exits: $totalExits • Revenue: ${FareCalculator.formatRm(totalRevenueSen)} (${FareCalculator.DEMO_DISCLAIMER})",
                                style = MonoStyles.dataText,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (!uiState.isComparing && uiState.comparisonError == null) {
                item(key = "prompt") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CompareArrows,
                                contentDescription = null,
                                tint = statusColors.amberAccent,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Ready to reconcile",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Tap Compare now to check every local Room transaction against the central Flask SQLite database.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun CompareStatTile(
    label: String,
    value: String,
    color: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, color.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
        ) {
            Text(
                text = value,
                style = MonoStyles.metricValue,
                color = color,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ComparisonRecordCard(record: ComparisonRecord) {
    val statusColors = LocalTransitStatusColors.current
    val (label, color, bg) = when (record.status) {
        ComparisonStatus.MATCHED -> Triple("MATCHED", statusColors.synced, statusColors.syncedBg)
        ComparisonStatus.MISSING_ON_SERVER -> Triple("MISSING SERVER", statusColors.pending, statusColors.pendingBg)
        ComparisonStatus.MISSING_LOCAL -> Triple("MISSING LOCAL", statusColors.info, statusColors.infoBg)
        ComparisonStatus.MISMATCHED -> Triple("MISMATCH", statusColors.alert, statusColors.alertBg)
    }
    val stationCode = record.local?.stationCode ?: record.remote?.stationCode ?: "--"
    val typeText = record.local?.type?.wireValue ?: record.remote?.type ?: "--"
    val fareSen = record.local?.fareSen ?: record.remote?.fareSen ?: 0

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (record.status == ComparisonStatus.MISMATCHED) 1.5.dp else 1.dp,
            color = if (record.status == ComparisonStatus.MISMATCHED) statusColors.alert
            else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("compare_row_${record.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                StationCodePill(code = stationCode)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$typeText • ${FareCalculator.formatRm(fareSen)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = TransitFormatters.shortTxId(record.id),
                        style = MonoStyles.dataText,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(label = label, textColor = color, backgroundColor = bg)
            }

            if (record.mismatches.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(6.dp))
                record.mismatches.forEach { reason ->
                    Text(
                        text = "• $reason",
                        style = MaterialTheme.typography.bodySmall,
                        color = color
                    )
                }
            }
        }
    }
}

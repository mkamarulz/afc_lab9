package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FareCalculator
import com.example.data.model.GateTransaction
import com.example.data.model.SyncStatus
import com.example.data.model.TransactionType
import com.example.data.model.TransitFormatters
import com.example.ui.components.StationCodePill
import com.example.ui.components.StatusBadge
import com.example.ui.state.MainUiState
import com.example.ui.theme.LocalTransitStatusColors
import com.example.ui.theme.MonoStyles

@Composable
fun GateScreen(
    uiState: MainUiState,
    onOpenDeviceStationPicker: () -> Unit,
    onOpenOriginStationPicker: () -> Unit,
    onOpenServerSettings: () -> Unit,
    onToggleOffline: (Boolean) -> Unit,
    onSelectType: (TransactionType) -> Unit,
    onCardNumberChange: (String) -> Unit,
    onRandomizeCard: () -> Unit,
    onSaveTransaction: () -> Unit,
    onGenerateFiveJourneys: () -> Unit,
    onSyncNow: () -> Unit,
    onToggleRiskNote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalTransitStatusColors.current

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // 1. Hero Station Terminal & Telemetry Header
            item(key = "hero") {
                StationHeroCard(
                    uiState = uiState,
                    onPickStation = onOpenDeviceStationPicker,
                    onOpenServerSettings = onOpenServerSettings,
                    onToggleOffline = onToggleOffline,
                    onSyncNow = onSyncNow
                )
            }

            // 2. Offline Balance Risk Educational Note
            item(key = "risk_note") {
                OfflineRiskCard(
                    expanded = uiState.showRiskNoteExpanded,
                    isOffline = uiState.offlineMode,
                    onToggle = onToggleRiskNote
                )
            }

            // 3. Transaction Composer Card
            item(key = "composer") {
                TransactionComposerCard(
                    uiState = uiState,
                    onSelectType = onSelectType,
                    onCardNumberChange = onCardNumberChange,
                    onRandomizeCard = onRandomizeCard,
                    onOpenOriginPicker = onOpenOriginStationPicker,
                    onSaveTransaction = onSaveTransaction,
                    onGenerateFiveJourneys = onGenerateFiveJourneys
                )
            }

            // 4. Local Queue Header
            item(key = "queue_header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Local Room Queue",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${uiState.transactions.size} saved on device • saved before sending",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (uiState.pendingCount > 0 && !uiState.offlineMode) {
                        TextButton(
                            onClick = onSyncNow,
                            enabled = !uiState.isSyncing,
                            modifier = Modifier.testTag("queue_sync_button")
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Retry (${uiState.pendingCount})")
                        }
                    }
                }
            }

            // 5. Recent Transactions or Empty State
            if (uiState.transactions.isEmpty()) {
                item(key = "empty_queue") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(vertical = 28.dp, horizontal = 20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = statusColors.amberAccent,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No gate taps saved yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Save a manual tap or generate 5 demo journeys above. Every record lands in Room first before WorkManager sends it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(
                    items = uiState.transactions,
                    key = { it.id }
                ) { tx ->
                    TransactionRowCard(transaction = tx)
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun StationHeroCard(
    uiState: MainUiState,
    onPickStation: () -> Unit,
    onOpenServerSettings: () -> Unit,
    onToggleOffline: (Boolean) -> Unit,
    onSyncNow: () -> Unit
) {
    val statusColors = LocalTransitStatusColors.current
    val station = uiState.activeStation
    val positionLabel = if (uiState.activeStationIndex >= 0) {
        "Stop ${uiState.activeStationIndex + 1} of ${uiState.stations.size}"
    } else {
        "Station"
    }

    val heroBrush = Brush.linearGradient(
        colors = listOf(
            statusColors.heroSurface,
            Color(0xFF1A2742)
        )
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(heroBrush)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar: label + server button + demo badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            if (uiState.offlineMode) statusColors.alert else statusColors.synced
                        )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (uiState.offlineMode) "OFFLINE QUEUE" else "AUTO-SYNC READY",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uiState.offlineMode) Color(0xFFFCA5A5) else Color(0xFF6EE7B7),
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.1f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onOpenServerSettings() }
                        .testTag("server_settings_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Dns,
                            contentDescription = "Server settings",
                            tint = statusColors.amberAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = uiState.serverBaseUrl
                                .removePrefix("http://")
                                .removePrefix("https://")
                                .trimEnd('/'),
                            style = MonoStyles.dataText,
                            color = statusColors.heroOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Active Station Picker Row
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onPickStation() }
                    .testTag("active_station_picker_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 68.dp)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    StationCodePill(
                        code = uiState.selectedStationCode,
                        darkBackdrop = true
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = station?.name ?: "Select Station",
                            style = MaterialTheme.typography.headlineSmall,
                            color = statusColors.heroOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$positionLabel • Tap to switch device station",
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColors.heroMuted
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = "Change station",
                        tint = statusColors.amberAccent
                    )
                }
            }

            // Metrics Strip: Pending, Synced, Last Sync
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HeroMetricTile(
                    label = "PENDING",
                    value = uiState.pendingCount.toString(),
                    accentColor = if (uiState.pendingCount > 0) statusColors.amberAccent else statusColors.heroMuted,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pending_count_tile")
                )
                HeroMetricTile(
                    label = "SYNCED",
                    value = uiState.syncedCount.toString(),
                    accentColor = Color(0xFF34D399),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("synced_count_tile")
                )
                HeroMetricTile(
                    label = "LAST SYNC",
                    value = if (uiState.lastSyncTimeMillis == null) "Never"
                    else TransitFormatters.formatShortTime(uiState.lastSyncTimeMillis),
                    accentColor = statusColors.heroOnSurface,
                    compactText = true,
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("last_sync_tile")
                )
            }

            // Offline Switch + Sync Now Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = if (uiState.offlineMode) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                    contentDescription = null,
                    tint = if (uiState.offlineMode) Color(0xFFFCA5A5) else Color(0xFF6EE7B7),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.offline_mode),
                        style = MaterialTheme.typography.titleSmall,
                        color = statusColors.heroOnSurface
                    )
                    Text(
                        text = if (uiState.offlineMode) stringResource(R.string.offline_mode_desc)
                        else stringResource(R.string.online_mode_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColors.heroMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = uiState.offlineMode,
                    onCheckedChange = onToggleOffline,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = statusColors.alert,
                        uncheckedThumbColor = Color(0xFF0F172A),
                        uncheckedTrackColor = Color(0xFF34D399)
                    ),
                    modifier = Modifier.testTag("offline_mode_switch")
                )
            }

            // Manual Sync Now action bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Last: ${TransitFormatters.formatClock(uiState.lastSyncTimeMillis)}",
                    style = MonoStyles.dataText,
                    color = statusColors.heroMuted,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = onSyncNow,
                    enabled = !uiState.isSyncing && !uiState.offlineMode,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = statusColors.amberAccent,
                        contentColor = Color(0xFF0F172A),
                        disabledContainerColor = Color.White.copy(alpha = 0.14f),
                        disabledContentColor = statusColors.heroMuted
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("sync_now_button")
                ) {
                    if (uiState.isSyncing) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = Color(0xFF0F172A),
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (uiState.isSyncing) "Syncing…" else stringResource(R.string.sync_now),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    value: String,
    accentColor: Color,
    compactText: Boolean = false,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalTransitStatusColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = statusColors.heroMuted,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = if (compactText) MonoStyles.fareValue else MonoStyles.metricValue,
            color = accentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun OfflineRiskCard(
    expanded: Boolean,
    isOffline: Boolean,
    onToggle: () -> Unit
) {
    val statusColors = LocalTransitStatusColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isOffline) statusColors.alertBg else statusColors.pendingBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (isOffline) statusColors.alert.copy(alpha = 0.35f)
            else statusColors.pending.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onToggle() }
            .testTag("offline_risk_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = if (isOffline) statusColors.alert else statusColors.pending,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.risk_note_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isOffline) statusColors.alert else statusColors.pending,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(R.string.demo_fare_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse note" else "Expand note",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Text(
                        text = stringResource(R.string.risk_note_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Teaching demo note: mock card numbers & fares only. No official transit logos or live fare tables.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionComposerCard(
    uiState: MainUiState,
    onSelectType: (TransactionType) -> Unit,
    onCardNumberChange: (String) -> Unit,
    onRandomizeCard: () -> Unit,
    onOpenOriginPicker: () -> Unit,
    onSaveTransaction: () -> Unit,
    onGenerateFiveJourneys: () -> Unit
) {
    val statusColors = LocalTransitStatusColors.current

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.create_transaction),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                StatusBadge(
                    label = FareCalculator.DEMO_DISCLAIMER,
                    textColor = statusColors.pending,
                    backgroundColor = statusColors.pendingBg
                )
            }

            // Entry / Exit Segmented Control
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(TransactionType.ENTRY, TransactionType.EXIT)
                options.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = uiState.draftType == type,
                        onClick = { onSelectType(type) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        icon = {
                            Icon(
                                imageVector = if (type == TransactionType.ENTRY) {
                                    Icons.AutoMirrored.Rounded.Login
                                } else {
                                    Icons.AutoMirrored.Rounded.Logout
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("type_segment_${type.wireValue.lowercase()}")
                    ) {
                        Text(if (type == TransactionType.ENTRY) "Entry (RM0.00)" else "Exit (Calc fare)")
                    }
                }
            }

            // Mock Card Number Input + Randomize button
            OutlinedTextField(
                value = uiState.draftCardNumber,
                onValueChange = onCardNumberChange,
                singleLine = true,
                label = { Text("Mock card number (synthetic)") },
                textStyle = MonoStyles.dataText.copy(color = MaterialTheme.colorScheme.onSurface),
                trailingIcon = {
                    IconButton(
                        onClick = onRandomizeCard,
                        modifier = Modifier.testTag("randomize_card_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Casino,
                            contentDescription = "Generate mock card number"
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_number_input")
            )

            // Origin station selector shown for EXIT taps
            AnimatedVisibility(visible = uiState.draftType == TransactionType.EXIT) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenOriginPicker() }
                        .testTag("origin_station_picker_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = statusColors.pending,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Entry station (for distance count)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${uiState.draftOriginStationCode} ${uiState.originStation?.name.orEmpty()}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "Pick entry station",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Live Fare Preview Banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uiState.draftType == TransactionType.ENTRY) {
                                "Entry gate tap • 0 sen"
                            } else {
                                "${uiState.draftStopsTravelled} stops by list index • cap RM6.00"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (uiState.draftType == TransactionType.ENTRY) {
                                "Fare charged on exit"
                            } else {
                                "RM1.20 + (${uiState.draftStopsTravelled} × RM0.15) • ${FareCalculator.DEMO_DISCLAIMER}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = FareCalculator.formatRm(uiState.draftFareSen),
                            style = MonoStyles.metricValue,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${uiState.draftFareSen} sen",
                            style = MonoStyles.dataText,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Action Buttons: Save & Queue + Generate 5 Journeys
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onSaveTransaction,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("save_transaction_button")
                ) {
                    Text(
                        text = stringResource(R.string.save_and_queue),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                OutlinedButton(
                    onClick = onGenerateFiveJourneys,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("generate_5_journeys_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.generate_five_journeys),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionRowCard(transaction: GateTransaction) {
    val statusColors = LocalTransitStatusColors.current
    val (statusText, statusColor, statusBg) = when (transaction.syncStatus) {
        SyncStatus.SYNCED -> Triple("SYNCED", statusColors.synced, statusColors.syncedBg)
        SyncStatus.PENDING -> Triple("PENDING", statusColors.pending, statusColors.pendingBg)
        SyncStatus.FAILED -> Triple("FAILED", statusColors.alert, statusColors.alertBg)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tx_row_${transaction.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                StationCodePill(code = transaction.stationCode)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = transaction.type.wireValue,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (transaction.originStationCode != null) {
                            Text(
                                text = "from ${transaction.originStationCode}",
                                style = MonoStyles.dataText,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = TransitFormatters.formatCardDisplay(transaction.cardNumber),
                        style = MonoStyles.dataText,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = FareCalculator.formatRm(transaction.fareSen),
                        style = MonoStyles.fareValue,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${transaction.fareSen} sen",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${TransitFormatters.shortTxId(transaction.id)} • ${TransitFormatters.formatShortTime(transaction.timestampMillis)}",
                    style = MonoStyles.dataText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                StatusBadge(
                    label = statusText,
                    textColor = statusColor,
                    backgroundColor = statusBg
                )
            }

            if (!transaction.lastError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = transaction.lastError,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColors.alert,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

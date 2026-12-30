package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.ServerSettingsSheet
import com.example.ui.components.StationPickerSheet
import com.example.ui.screens.CompareScreen
import com.example.ui.screens.GateScreen
import com.example.ui.screens.StationsScreen
import com.example.ui.state.AppTab
import com.example.ui.state.MainUiState
import com.example.ui.state.MainViewModel
import com.example.ui.theme.PYStationSyncTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as StationSyncApp

        setContent {
            PYStationSyncTheme {
                val mainViewModel: MainViewModel = viewModel(
                    factory = MainViewModel.Factory(app.container.repository)
                )
                val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()

                PYStationSyncScaffold(
                    uiState = uiState,
                    viewModel = mainViewModel
                )
            }
        }
    }
}

@Composable
private fun PYStationSyncScaffold(
    uiState: MainUiState,
    viewModel: MainViewModel
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearSnackbar()
        }
    }

    // Back press on secondary tabs returns to Gate home tab.
    if (uiState.activeTab != AppTab.GATE) {
        BackHandler { viewModel.selectTab(AppTab.GATE) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = uiState.activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    TabIcon(
                                        tab = tab,
                                        selected = selected,
                                        pendingCount = uiState.pendingCount
                                    )
                                },
                                label = { Text(tabLabel(tab)) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        AppTab.entries.forEach { tab ->
                            val selected = uiState.activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    TabIcon(
                                        tab = tab,
                                        selected = selected,
                                        pendingCount = uiState.pendingCount
                                    )
                                },
                                label = { Text(tabLabel(tab)) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }

                when (uiState.activeTab) {
                    AppTab.GATE -> GateScreen(
                        uiState = uiState,
                        onOpenDeviceStationPicker = { viewModel.openDeviceStationPicker(true) },
                        onOpenOriginStationPicker = { viewModel.openOriginStationPicker(true) },
                        onOpenServerSettings = { viewModel.openServerSettings(true) },
                        onToggleOffline = viewModel::toggleOfflineMode,
                        onSelectType = viewModel::setDraftType,
                        onCardNumberChange = viewModel::setDraftCardNumber,
                        onRandomizeCard = viewModel::randomizeCardNumber,
                        onSaveTransaction = viewModel::saveManualTransaction,
                        onGenerateFiveJourneys = viewModel::generateFiveJourneys,
                        onSyncNow = viewModel::triggerImmediateSync,
                        onToggleRiskNote = viewModel::toggleRiskNote,
                        modifier = Modifier.weight(1f)
                    )
                    AppTab.STATIONS -> StationsScreen(
                        uiState = uiState,
                        onQueryChange = viewModel::setStationQuery,
                        onSelectStation = { code ->
                            viewModel.selectDeviceStation(code)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    AppTab.COMPARE -> CompareScreen(
                        uiState = uiState,
                        onRefreshComparison = viewModel::refreshComparison,
                        onSyncPending = viewModel::triggerImmediateSync,
                        onSelectFilter = viewModel::setCompareFilter,
                        onOpenServerSettings = { viewModel.openServerSettings(true) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (uiState.showDeviceStationPicker) {
        StationPickerSheet(
            title = "Select device station",
            stations = uiState.stations,
            selectedCode = uiState.selectedStationCode,
            onSelect = viewModel::selectDeviceStation,
            onDismiss = { viewModel.openDeviceStationPicker(false) }
        )
    }

    if (uiState.showOriginStationPicker) {
        StationPickerSheet(
            title = "Select entry station",
            stations = uiState.stations,
            selectedCode = uiState.draftOriginStationCode,
            onSelect = viewModel::selectOriginStation,
            onDismiss = { viewModel.openOriginStationPicker(false) }
        )
    }

    if (uiState.showServerSettingsSheet) {
        ServerSettingsSheet(
            currentUrl = uiState.serverBaseUrl,
            onSaveUrl = viewModel::updateServerUrl,
            onSyncNow = {
                viewModel.openServerSettings(false)
                viewModel.triggerImmediateSync()
            },
            onClearLocal = viewModel::clearLocalRecords,
            onDismiss = { viewModel.openServerSettings(false) }
        )
    }
}

@Composable
private fun TabIcon(tab: AppTab, selected: Boolean, pendingCount: Int) {
    val icon = when (tab) {
        AppTab.GATE -> if (selected) Icons.Rounded.SyncAlt else Icons.Outlined.SyncAlt
        AppTab.STATIONS -> if (selected) Icons.Rounded.Train else Icons.Outlined.Train
        AppTab.COMPARE -> if (selected) Icons.Rounded.CompareArrows else Icons.Outlined.CompareArrows
    }
    if (tab == AppTab.GATE && pendingCount > 0) {
        BadgedBox(
            badge = {
                Badge { Text(if (pendingCount > 99) "99+" else pendingCount.toString()) }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tabLabel(tab))
        }
    } else {
        Icon(imageVector = icon, contentDescription = tabLabel(tab))
    }
}

@Composable
private fun tabLabel(tab: AppTab): String = when (tab) {
    AppTab.GATE -> stringResource(R.string.nav_gate)
    AppTab.STATIONS -> stringResource(R.string.nav_stations)
    AppTab.COMPARE -> stringResource(R.string.nav_compare)
}

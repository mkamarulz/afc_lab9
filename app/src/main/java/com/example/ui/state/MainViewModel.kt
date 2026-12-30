package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettings
import com.example.data.model.ComparisonReport
import com.example.data.model.FareCalculator
import com.example.data.model.GateTransaction
import com.example.data.model.Station
import com.example.data.model.TransactionType
import com.example.data.model.TransitFormatters
import com.example.data.repository.TransitRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab {
    GATE,
    STATIONS,
    COMPARE
}

enum class CompareFilter(val label: String) {
    ALL("All"),
    ISSUES("Issues"),
    MISSING("Missing"),
    MISMATCHED("Mismatched"),
    MATCHED("Matched")
}

data class MainUiState(
    val activeTab: AppTab = AppTab.GATE,
    val stations: List<Station> = emptyList(),
    val selectedStationCode: String = AppSettings.DEFAULT_STATION_CODE,
    val offlineMode: Boolean = false,
    val serverBaseUrl: String = AppSettings.DEFAULT_SERVER_URL,
    val lastSyncTimeMillis: Long? = null,
    val transactions: List<GateTransaction> = emptyList(),
    val pendingCount: Int = 0,
    val syncedCount: Int = 0,
    val isSyncing: Boolean = false,
    // Gate composer fields
    val draftType: TransactionType = TransactionType.EXIT,
    val draftCardNumber: String = "9990482190341122",
    val draftOriginStationCode: String = "PY01",
    // Station screen search
    val stationQuery: String = "",
    // Compare screen state
    val isComparing: Boolean = false,
    val comparisonReport: ComparisonReport? = null,
    val comparisonError: String? = null,
    val compareFilter: CompareFilter = CompareFilter.ALL,
    // Ephemeral feedback
    val snackbarMessage: String? = null,
    val showDeviceStationPicker: Boolean = false,
    val showOriginStationPicker: Boolean = false,
    val showServerSettingsSheet: Boolean = false,
    val showRiskNoteExpanded: Boolean = false
) {
    val activeStation: Station?
        get() = stations.firstOrNull { it.code.equals(selectedStationCode, ignoreCase = true) }

    val activeStationIndex: Int
        get() = stations.indexOfFirst { it.code.equals(selectedStationCode, ignoreCase = true) }

    val originStation: Station?
        get() = stations.firstOrNull { it.code.equals(draftOriginStationCode, ignoreCase = true) }

    val draftFareSen: Int
        get() = FareCalculator.calculateFareSen(
            type = draftType,
            stations = stations,
            entryStationCode = draftOriginStationCode,
            exitStationCode = selectedStationCode
        )

    val draftStopsTravelled: Int
        get() = if (draftType == TransactionType.EXIT) {
            FareCalculator.stationsTravelled(stations, draftOriginStationCode, selectedStationCode)
        } else 0
}

class MainViewModel(
    private val repository: TransitRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MainUiState(
            stations = repository.stations,
            draftOriginStationCode = repository.stations.firstOrNull()?.code ?: "PY01"
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.settingsFlow,
                repository.transactionsFlow,
                repository.pendingCountFlow,
                repository.syncedCountFlow
            ) { settings, txs, pending, synced ->
                Quad(settings, txs, pending, synced)
            }.collect { (settings, txs, pending, synced) ->
                _uiState.update { current ->
                    current.copy(
                        selectedStationCode = settings.selectedStationCode,
                        offlineMode = settings.offlineMode,
                        serverBaseUrl = settings.serverBaseUrl,
                        lastSyncTimeMillis = settings.lastSyncTimeMillis,
                        transactions = txs,
                        pendingCount = pending,
                        syncedCount = synced
                    )
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == AppTab.COMPARE && _uiState.value.comparisonReport == null) {
            refreshComparison()
        }
    }

    fun openDeviceStationPicker(open: Boolean) {
        _uiState.update { it.copy(showDeviceStationPicker = open) }
    }

    fun openOriginStationPicker(open: Boolean) {
        _uiState.update { it.copy(showOriginStationPicker = open) }
    }

    fun openServerSettings(open: Boolean) {
        _uiState.update { it.copy(showServerSettingsSheet = open) }
    }

    fun toggleRiskNote() {
        _uiState.update { it.copy(showRiskNoteExpanded = !it.showRiskNoteExpanded) }
    }

    fun selectDeviceStation(code: String) {
        viewModelScope.launch {
            repository.selectStation(code)
            val name = repository.findStation(code)?.name.orEmpty()
            _uiState.update {
                it.copy(
                    showDeviceStationPicker = false,
                    snackbarMessage = "Device station set to $code $name"
                )
            }
        }
    }

    fun selectOriginStation(code: String) {
        _uiState.update {
            it.copy(
                draftOriginStationCode = code,
                showOriginStationPicker = false
            )
        }
    }

    fun setDraftType(type: TransactionType) {
        _uiState.update { it.copy(draftType = type) }
    }

    fun setDraftCardNumber(card: String) {
        val cleaned = card.filter { it.isDigit() || it.isLetter() }.take(20)
        _uiState.update { it.copy(draftCardNumber = cleaned) }
    }

    fun randomizeCardNumber() {
        _uiState.update { it.copy(draftCardNumber = TransitFormatters.generateMockCardNumber()) }
    }

    fun setStationQuery(query: String) {
        _uiState.update { it.copy(stationQuery = query) }
    }

    fun setCompareFilter(filter: CompareFilter) {
        _uiState.update { it.copy(compareFilter = filter) }
    }

    fun toggleOfflineMode(offline: Boolean) {
        viewModelScope.launch {
            repository.setOfflineMode(offline)
            val message = if (offline) {
                "Offline mode ON — transactions will queue in Room"
            } else {
                "Online — queued transactions scheduled for sync"
            }
            _uiState.update { it.copy(snackbarMessage = message) }
            if (!offline) {
                triggerImmediateSync()
            }
        }
    }

    fun updateServerUrl(url: String) {
        viewModelScope.launch {
            repository.updateServerUrl(url)
            _uiState.update {
                it.copy(
                    showServerSettingsSheet = false,
                    snackbarMessage = "Server endpoint updated"
                )
            }
        }
    }

    fun saveManualTransaction() {
        val state = _uiState.value
        val station = state.activeStation ?: return
        viewModelScope.launch {
            val saved = repository.createTransaction(
                cardNumber = state.draftCardNumber,
                stationCode = station.code,
                type = state.draftType,
                originStationCode = state.draftOriginStationCode
            )
            val fareText = FareCalculator.formatRm(saved.fareSen)
            val msg = if (state.offlineMode) {
                "Saved ${saved.type.wireValue} ($fareText) to Room queue (offline)"
            } else {
                "Saved ${saved.type.wireValue} ($fareText) to Room & queued sync"
            }
            _uiState.update { it.copy(snackbarMessage = msg) }
            if (!state.offlineMode) {
                triggerImmediateSync()
            }
        }
    }

    fun generateFiveJourneys() {
        val state = _uiState.value
        val stationCode = state.selectedStationCode
        viewModelScope.launch {
            val created = repository.generateFiveJourneys(stationCode)
            val msg = if (state.offlineMode) {
                "Queued 5 journeys (${created.size} taps) in Room while offline"
            } else {
                "Generated 5 journeys (${created.size} taps) — syncing…"
            }
            _uiState.update { it.copy(snackbarMessage = msg) }
            if (!state.offlineMode) {
                triggerImmediateSync()
            }
        }
    }

    fun triggerImmediateSync() {
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val result = repository.syncNow(force = false)
            val msg = when {
                result.errorMessage != null && result.uploadedCount == 0 && result.duplicateCount == 0 ->
                    "Sync deferred: ${result.errorMessage}"
                result.uploadedCount == 0 && result.duplicateCount == 0 && result.failedCount == 0 ->
                    "All records are already synced"
                else -> buildString {
                    append("Synced ${result.uploadedCount}")
                    if (result.duplicateCount > 0) append(", ${result.duplicateCount} duplicates ignored")
                    if (result.rejectedCount > 0) append(", ${result.rejectedCount} rejected")
                }
            }
            _uiState.update {
                it.copy(
                    isSyncing = false,
                    snackbarMessage = msg
                )
            }
        }
    }

    fun refreshComparison() {
        if (_uiState.value.isComparing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isComparing = true, comparisonError = null) }
            val result = repository.compareWithServer()
            result.fold(
                onSuccess = { report ->
                    _uiState.update {
                        it.copy(
                            isComparing = false,
                            comparisonReport = report,
                            comparisonError = null
                        )
                    }
                },
                onFailure = { ex ->
                    _uiState.update {
                        it.copy(
                            isComparing = false,
                            comparisonError = ex.message ?: "Unable to reach central server"
                        )
                    }
                }
            )
        }
    }

    fun clearLocalRecords() {
        viewModelScope.launch {
            repository.clearLocalRecords()
            _uiState.update {
                it.copy(
                    showServerSettingsSheet = false,
                    comparisonReport = null,
                    snackbarMessage = "Local Room queue cleared"
                )
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    class Factory(private val repository: TransitRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}

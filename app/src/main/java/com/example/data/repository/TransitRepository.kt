package com.example.data.repository

import com.example.data.local.AppSettings
import com.example.data.local.GateTransactionDao
import com.example.data.local.GateTransactionEntity
import com.example.data.local.SettingsRepository
import com.example.data.model.ComparisonReport
import com.example.data.model.FareCalculator
import com.example.data.model.GateTransaction
import com.example.data.model.Station
import com.example.data.model.SyncResult
import com.example.data.model.SyncStatus
import com.example.data.model.TransactionType
import com.example.data.model.TransitFormatters
import com.example.data.sync.SyncEngine
import com.example.data.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import kotlin.random.Random

class TransitRepository(
    val stations: List<Station>,
    private val dao: GateTransactionDao,
    private val settingsRepository: SettingsRepository,
    private val syncEngine: SyncEngine,
    private val syncScheduler: SyncScheduler,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    val transactionsFlow: Flow<List<GateTransaction>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    val pendingCountFlow: Flow<Int> = dao.observePendingCount()
    val syncedCountFlow: Flow<Int> = dao.observeSyncedCount()
    val settingsFlow: Flow<AppSettings> = settingsRepository.settingsFlow

    fun findStation(code: String): Station? =
        stations.firstOrNull { it.code.equals(code, ignoreCase = true) }

    suspend fun selectStation(code: String) {
        if (findStation(code) != null) {
            settingsRepository.setSelectedStationCode(code)
        }
    }

    suspend fun setOfflineMode(offline: Boolean) {
        settingsRepository.setOfflineMode(offline)
        if (!offline) {
            // Reconnected: immediately schedule WorkManager retry for queued items.
            syncScheduler.enqueuePendingSync()
        }
    }

    suspend fun updateServerUrl(url: String) {
        settingsRepository.setServerBaseUrl(url)
    }

    /**
     * Step 1: Always persist to Room FIRST before attempting any network send.
     * Step 2: Schedule persistent WorkManager sync (survives process death & app restarts).
     */
    suspend fun createTransaction(
        cardNumber: String,
        stationCode: String,
        type: TransactionType,
        originStationCode: String?,
        explicitId: String? = null
    ): GateTransaction {
        val now = nowProvider()
        val fareSen = FareCalculator.calculateFareSen(
            type = type,
            stations = stations,
            entryStationCode = originStationCode,
            exitStationCode = stationCode
        )
        val cleanCard = cardNumber.filter { it.isDigit() || it.isLetter() }.ifBlank {
            TransitFormatters.generateMockCardNumber()
        }
        val entity = GateTransactionEntity(
            id = explicitId ?: "TX-${UUID.randomUUID().toString().uppercase().take(12)}",
            cardNumber = cleanCard,
            stationCode = stationCode,
            type = type.wireValue,
            fareSen = fareSen,
            timestampIso = TransitFormatters.toIsoUtc(now),
            timestampMillis = now,
            originStationCode = if (type == TransactionType.EXIT) originStationCode else null,
            syncStatus = SyncStatus.PENDING.name
        )
        dao.insertIgnore(entity)

        val settings = settingsRepository.getSettings()
        if (!settings.offlineMode) {
            syncScheduler.enqueuePendingSync()
        }
        return entity.toDomain()
    }

    /**
     * Generates 5 realistic mock journeys (each journey = 1 ENTRY tap + 1 EXIT tap = 10 records),
     * saves ALL 10 records into Room before queuing WorkManager sync.
     */
    suspend fun generateFiveJourneys(activeStationCode: String): List<GateTransaction> {
        val baseTime = nowProvider()
        val random = Random(baseTime)
        val entities = mutableListOf<GateTransactionEntity>()
        val activeIndex = stations.indexOfFirst { it.code == activeStationCode }.coerceAtLeast(0)

        for (i in 0 until 5) {
            val card = TransitFormatters.generateMockCardNumber(random)
            val useActiveAsExit = i % 2 == 0
            val otherIndex = generateSequence { random.nextInt(stations.size) }
                .first { it != activeIndex }

            val entryStation = if (useActiveAsExit) stations[otherIndex] else stations[activeIndex]
            val exitStation = if (useActiveAsExit) stations[activeIndex] else stations[otherIndex]

            val entryMillis = baseTime - ((5 - i) * 180_000L)
            val exitMillis = entryMillis + 90_000L + (random.nextInt(1, 4) * 30_000L)
            val exitFare = FareCalculator.calculateFareSen(
                type = TransactionType.EXIT,
                stations = stations,
                entryStationCode = entryStation.code,
                exitStationCode = exitStation.code
            )

            entities.add(
                GateTransactionEntity(
                    id = "TX-${UUID.randomUUID().toString().uppercase().take(12)}",
                    cardNumber = card,
                    stationCode = entryStation.code,
                    type = TransactionType.ENTRY.wireValue,
                    fareSen = 0,
                    timestampIso = TransitFormatters.toIsoUtc(entryMillis),
                    timestampMillis = entryMillis,
                    originStationCode = null,
                    syncStatus = SyncStatus.PENDING.name
                )
            )
            entities.add(
                GateTransactionEntity(
                    id = "TX-${UUID.randomUUID().toString().uppercase().take(12)}",
                    cardNumber = card,
                    stationCode = exitStation.code,
                    type = TransactionType.EXIT.wireValue,
                    fareSen = exitFare,
                    timestampIso = TransitFormatters.toIsoUtc(exitMillis),
                    timestampMillis = exitMillis,
                    originStationCode = entryStation.code,
                    syncStatus = SyncStatus.PENDING.name
                )
            )
        }

        dao.insertAllIgnore(entities)

        val settings = settingsRepository.getSettings()
        if (!settings.offlineMode) {
            syncScheduler.enqueuePendingSync()
        }
        return entities.map { it.toDomain() }
    }

    suspend fun syncNow(force: Boolean = false): SyncResult {
        val result = syncEngine.syncPending(forceIgnoreOfflineFlag = force)
        if (result.failedCount > 0 && !force) {
            syncScheduler.enqueuePendingSync()
        }
        return result
    }

    suspend fun scheduleRetryIfPending() {
        val settings = settingsRepository.getSettings()
        if (!settings.offlineMode && dao.getUnsent().isNotEmpty()) {
            syncScheduler.enqueuePendingSync()
        }
    }

    suspend fun compareWithServer(): Result<ComparisonReport> = syncEngine.compareWithServer(stations)

    suspend fun clearLocalRecords() {
        dao.clearAll()
    }
}

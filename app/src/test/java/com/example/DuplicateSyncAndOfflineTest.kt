package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettings
import com.example.data.local.SettingsRepository
import com.example.data.local.StationAssetLoader
import com.example.data.model.ComparisonStatus
import com.example.data.model.ServerTransaction
import com.example.data.model.SyncStatus
import com.example.data.model.TransactionType
import com.example.data.remote.BatchUploadRequestDto
import com.example.data.remote.BatchUploadResponseDto
import com.example.data.remote.CentralServerApi
import com.example.data.remote.CentralServerApiProvider
import com.example.data.remote.HealthResponseDto
import com.example.data.remote.RejectedRecordDto
import com.example.data.remote.ServerTransactionDto
import com.example.data.remote.StationSummaryDto
import com.example.data.remote.SummaryResponseDto
import com.example.data.remote.TransactionListResponseDto
import com.example.data.remote.TransactionPayloadDto
import com.example.data.repository.TransitRepository
import com.example.data.sync.SyncEngine
import com.example.data.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DuplicateSyncAndOfflineTest {

    private lateinit var db: AppDatabase
    private lateinit var settings: InMemorySettingsRepository
    private lateinit var fakeServer: FakeCentralServerApi
    private lateinit var fakeScheduler: RecordingSyncScheduler
    private lateinit var syncEngine: SyncEngine
    private lateinit var repository: TransitRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val stations = StationAssetLoader().loadFromAssets(context)
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settings = InMemorySettingsRepository()
        fakeServer = FakeCentralServerApi(validStationCodes = stations.map { it.code }.toSet())
        fakeScheduler = RecordingSyncScheduler()
        syncEngine = SyncEngine(
            dao = db.gateTransactionDao(),
            settingsRepository = settings,
            apiProvider = object : CentralServerApiProvider {
                override fun getApi(baseUrl: String): CentralServerApi = fakeServer
            },
            nowProvider = { 1_700_000_000_000L }
        )
        repository = TransitRepository(
            stations = stations,
            dao = db.gateTransactionDao(),
            settingsRepository = settings,
            syncEngine = syncEngine,
            syncScheduler = fakeScheduler,
            nowProvider = { 1_700_000_000_000L }
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun duplicateSend_storesOnlyOnceOnServerAndMarksLocalSynced() = runTest {
        val tx = repository.createTransaction(
            cardNumber = "9990111122223333",
            stationCode = "PY23",
            type = TransactionType.EXIT,
            originStationCode = "PY01",
            explicitId = "TX-DUP-TEST-1"
        )

        // First send accepts the record.
        val first = syncEngine.syncPending()
        assertEquals(1, first.uploadedCount)
        assertEquals(0, first.duplicateCount)
        assertEquals(1, fakeServer.stored.size)

        // Simulate retry of the SAME ID (e.g., lost ACK before local status updated).
        db.gateTransactionDao().markAttemptFailed(tx.id, SyncStatus.PENDING.name, "Simulated timeout")
        val second = syncEngine.syncPending()
        assertEquals(0, second.uploadedCount)
        assertEquals(1, second.duplicateCount)
        assertEquals(1, fakeServer.stored.size)

        val localAfter = db.gateTransactionDao().getAll().first()
        assertEquals(SyncStatus.SYNCED.name, localAfter.syncStatus)
    }

    @Test
    fun offlineThenReconnect_queuesLocallyInRoomThenSyncsAll() = runTest {
        // 1. Go offline
        repository.setOfflineMode(true)
        assertEquals(0, fakeScheduler.enqueueCount)

        // 2. Save 1 manual tap + 5 generated journeys (10 taps) = 11 total
        repository.createTransaction(
            cardNumber = "9990555566667777",
            stationCode = "PY23",
            type = TransactionType.ENTRY,
            originStationCode = null
        )
        repository.generateFiveJourneys("PY23")

        assertEquals(11, repository.pendingCountFlow.first())
        assertEquals(0, repository.syncedCountFlow.first())
        assertEquals(0, fakeServer.stored.size)

        // Attempting sync while offline does nothing.
        val offlineResult = syncEngine.syncPending()
        assertEquals(0, offlineResult.uploadedCount)
        assertEquals(0, fakeServer.stored.size)

        // 3. Reconnect -> scheduler enqueued, worker syncs all 11 rows.
        repository.setOfflineMode(false)
        assertTrue(fakeScheduler.enqueueCount >= 1)

        val reconnectResult = syncEngine.syncPending()
        assertEquals(11, reconnectResult.uploadedCount)
        assertEquals(0, repository.pendingCountFlow.first())
        assertEquals(11, repository.syncedCountFlow.first())
        assertEquals(11, fakeServer.stored.size)
        assertNotNull(settings.getSettings().lastSyncTimeMillis)
    }

    @Test
    fun unknownStationCode_isRejectedByServerAndMarkedFailed() = runTest {
        repository.setOfflineMode(true)
        repository.createTransaction(
            cardNumber = "9990000011112222",
            stationCode = "PY02", // Intentional omitted gap code
            type = TransactionType.ENTRY,
            originStationCode = null,
            explicitId = "TX-BAD-CODE"
        )
        repository.setOfflineMode(false)

        val result = syncEngine.syncPending()
        assertEquals(0, result.uploadedCount)
        assertEquals(1, result.rejectedCount)
        assertEquals(0, fakeServer.stored.size)

        val row = db.gateTransactionDao().getAll().first()
        assertEquals(SyncStatus.FAILED.name, row.syncStatus)
        assertTrue(row.lastError.orEmpty().contains("PY02"))
    }

    @Test
    fun comparisonReport_flagsMatchedMissingAndMismatched() = runTest {
        repository.setOfflineMode(true)
        val matched = repository.createTransaction("999001", "PY01", TransactionType.ENTRY, null, "TX-M1")
        val missingServer = repository.createTransaction("999002", "PY03", TransactionType.ENTRY, null, "TX-MS")
        val mismatched = repository.createTransaction("999003", "PY04", TransactionType.EXIT, "PY01", "TX-MM")

        fakeServer.stored["TX-M1"] = ServerTransaction(
            id = matched.id,
            cardNumber = matched.cardNumber,
            stationCode = matched.stationCode,
            type = matched.type.wireValue,
            fareSen = matched.fareSen,
            timestampIso = matched.timestampIso
        )
        // TX-MM exists on server with a tampered fare (999 sen vs local fare).
        fakeServer.stored["TX-MM"] = ServerTransaction(
            id = mismatched.id,
            cardNumber = mismatched.cardNumber,
            stationCode = mismatched.stationCode,
            type = mismatched.type.wireValue,
            fareSen = 999,
            timestampIso = mismatched.timestampIso
        )
        // TX-ONLY-SERVER exists only on server.
        fakeServer.stored["TX-ONLY-SERVER"] = ServerTransaction(
            id = "TX-ONLY-SERVER",
            cardNumber = "999099",
            stationCode = "PY41",
            type = "EXIT",
            fareSen = 600,
            timestampIso = "2026-12-30T10:00:00Z"
        )

        repository.setOfflineMode(false)
        val report = syncEngine.compareWithServer(repository.stations).getOrThrow()

        assertEquals(1, report.matchedCount)
        assertEquals(1, report.missingOnServerCount)
        assertEquals(1, report.missingLocalCount)
        assertEquals(1, report.mismatchedCount)

        val msRec = report.records.first { it.id == missingServer.id }
        assertEquals(ComparisonStatus.MISSING_ON_SERVER, msRec.status)
        val mmRec = report.records.first { it.id == mismatched.id }
        assertEquals(ComparisonStatus.MISMATCHED, mmRec.status)
        assertTrue(mmRec.mismatches.any { it.contains("Fare") })
    }

    private class InMemorySettingsRepository : SettingsRepository {
        private val state = MutableStateFlow(AppSettings())
        override val settingsFlow: Flow<AppSettings> = state
        override suspend fun getSettings(): AppSettings = state.value
        override suspend fun setSelectedStationCode(code: String) {
            state.value = state.value.copy(selectedStationCode = code)
        }
        override suspend fun setOfflineMode(offline: Boolean) {
            state.value = state.value.copy(offlineMode = offline)
        }
        override suspend fun setServerBaseUrl(url: String) {
            state.value = state.value.copy(serverBaseUrl = url)
        }
        override suspend fun setLastSyncTimeMillis(timestampMillis: Long) {
            state.value = state.value.copy(lastSyncTimeMillis = timestampMillis)
        }
    }

    private class RecordingSyncScheduler : SyncScheduler {
        var enqueueCount = 0
        override fun enqueuePendingSync() {
            enqueueCount++
        }
    }

    private class FakeCentralServerApi(
        private val validStationCodes: Set<String>
    ) : CentralServerApi {
        val stored = linkedMapOf<String, ServerTransaction>()

        override suspend fun getHealth(): Response<HealthResponseDto> =
            Response.success(HealthResponseDto("ok", validStationCodes.size, stored.size))

        override suspend fun postTransaction(payload: TransactionPayloadDto): Response<BatchUploadResponseDto> =
            postBatch(BatchUploadRequestDto(listOf(payload)))

        override suspend fun postBatch(request: BatchUploadRequestDto): Response<BatchUploadResponseDto> {
            val accepted = mutableListOf<String>()
            val duplicates = mutableListOf<String>()
            val rejected = mutableListOf<RejectedRecordDto>()

            for (item in request.transactions) {
                if (item.stationCode !in validStationCodes) {
                    rejected.add(RejectedRecordDto(item.id, "Unknown station_code '${item.stationCode}'"))
                } else if (stored.containsKey(item.id)) {
                    duplicates.add(item.id)
                } else {
                    stored[item.id] = ServerTransaction(
                        id = item.id,
                        cardNumber = item.cardNumber,
                        stationCode = item.stationCode,
                        type = item.type,
                        fareSen = item.fareSen,
                        timestampIso = item.timestampIso
                    )
                    accepted.add(item.id)
                }
            }
            return Response.success(
                BatchUploadResponseDto(
                    status = "ok",
                    acceptedIds = accepted,
                    duplicateIds = duplicates,
                    rejected = rejected
                )
            )
        }

        override suspend fun getTransactions(stationCode: String?): Response<TransactionListResponseDto> {
            val list = stored.values
                .filter { stationCode == null || it.stationCode == stationCode }
                .map {
                    ServerTransactionDto(
                        id = it.id,
                        cardNumber = it.cardNumber,
                        stationCode = it.stationCode,
                        type = it.type,
                        fareSen = it.fareSen,
                        timestampIso = it.timestampIso
                    )
                }
            return Response.success(TransactionListResponseDto(list.size, list))
        }

        override suspend fun getSummary(): Response<SummaryResponseDto> {
            val stations = validStationCodes.sorted().map { code ->
                val matching = stored.values.filter { it.stationCode == code }
                StationSummaryDto(
                    code = code,
                    name = code,
                    entries = matching.count { it.type == "ENTRY" },
                    exits = matching.count { it.type == "EXIT" },
                    revenueSen = matching.sumOf { it.fareSen }
                )
            }
            return Response.success(
                SummaryResponseDto(
                    stations = stations,
                    totalEntries = stations.sumOf { it.entries },
                    totalExits = stations.sumOf { it.exits },
                    totalRevenueSen = stations.sumOf { it.revenueSen }
                )
            )
        }
    }
}

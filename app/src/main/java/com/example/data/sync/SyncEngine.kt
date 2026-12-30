package com.example.data.sync

import com.example.data.local.GateTransactionDao
import com.example.data.local.SettingsRepository
import com.example.data.model.ComparisonRecord
import com.example.data.model.ComparisonReport
import com.example.data.model.ComparisonStatus
import com.example.data.model.GateTransaction
import com.example.data.model.ServerTransaction
import com.example.data.model.Station
import com.example.data.model.StationSummaryRow
import com.example.data.model.SyncResult
import com.example.data.model.SyncStatus
import com.example.data.remote.BatchUploadRequestDto
import com.example.data.remote.CentralServerApiProvider
import com.example.data.remote.TransactionPayloadDto
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SyncEngine(
    private val dao: GateTransactionDao,
    private val settingsRepository: SettingsRepository,
    private val apiProvider: CentralServerApiProvider,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val syncMutex = Mutex()

    /**
     * Uploads all unsent Room transactions in a batch to the central server.
     * Both newly accepted IDs and duplicate IDs (already stored server-side) are marked SYNCED.
     */
    suspend fun syncPending(forceIgnoreOfflineFlag: Boolean = false): SyncResult = syncMutex.withLock {
        val settings = settingsRepository.getSettings()
        if (settings.offlineMode && !forceIgnoreOfflineFlag) {
            return SyncResult(
                uploadedCount = 0,
                duplicateCount = 0,
                failedCount = 0,
                rejectedCount = 0,
                errorMessage = "Offline mode is enabled"
            )
        }

        val unsent = dao.getUnsent()
        if (unsent.isEmpty()) {
            return SyncResult(
                uploadedCount = 0,
                duplicateCount = 0,
                failedCount = 0,
                rejectedCount = 0
            )
        }

        val payloads = unsent.map { entity ->
            TransactionPayloadDto(
                id = entity.id,
                cardNumber = entity.cardNumber,
                stationCode = entity.stationCode,
                type = entity.type,
                fareSen = entity.fareSen,
                timestampIso = entity.timestampIso,
                originStationCode = entity.originStationCode
            )
        }

        return try {
            val api = apiProvider.getApi(settings.serverBaseUrl)
            val response = api.postBatch(BatchUploadRequestDto(transactions = payloads))
            if (response.isSuccessful) {
                val body = response.body()
                if (body == null) {
                    val msg = "Empty server response"
                    unsent.forEach { dao.markAttemptFailed(it.id, SyncStatus.FAILED.name, msg) }
                    return SyncResult(0, 0, unsent.size, 0, msg)
                }

                val syncedIds = (body.acceptedIds + body.duplicateIds).distinct()
                if (syncedIds.isNotEmpty()) {
                    dao.markSynced(syncedIds)
                }
                body.rejected.forEach { rej ->
                    if (!rej.id.isNullOrBlank()) {
                        dao.markAttemptFailed(rej.id, SyncStatus.FAILED.name, "Rejected: ${rej.reason}")
                    }
                }
                if (syncedIds.isNotEmpty() || body.rejected.isEmpty()) {
                    settingsRepository.setLastSyncTimeMillis(nowProvider())
                }
                SyncResult(
                    uploadedCount = body.acceptedIds.size,
                    duplicateCount = body.duplicateIds.size,
                    failedCount = 0,
                    rejectedCount = body.rejected.size,
                    errorMessage = if (body.rejected.isNotEmpty()) {
                        "${body.rejected.size} rejected by server"
                    } else null
                )
            } else {
                val errBody = response.errorBody()?.string()?.take(180).orEmpty()
                val msg = "HTTP ${response.code()}${if (errBody.isNotBlank()) ": $errBody" else ""}"
                unsent.forEach { dao.markAttemptFailed(it.id, SyncStatus.PENDING.name, msg) }
                SyncResult(0, 0, unsent.size, 0, msg)
            }
        } catch (ex: Exception) {
            val msg = ex.message ?: ex.javaClass.simpleName
            unsent.forEach { dao.markAttemptFailed(it.id, SyncStatus.PENDING.name, msg) }
            SyncResult(0, 0, unsent.size, 0, msg)
        }
    }

    /**
     * Fetches server transactions and summary, then compares every record against local Room data.
     */
    suspend fun compareWithServer(stations: List<Station>): Result<ComparisonReport> {
        val settings = settingsRepository.getSettings()
        if (settings.offlineMode) {
            return Result.failure(IllegalStateException("Offline mode is turned on. Switch online to compare with the server."))
        }
        return try {
            val api = apiProvider.getApi(settings.serverBaseUrl)
            val txResp = api.getTransactions()
            if (!txResp.isSuccessful) {
                return Result.failure(IllegalStateException("Server returned HTTP ${txResp.code()} fetching transactions"))
            }
            val remoteList = txResp.body()?.transactions.orEmpty().map { dto ->
                ServerTransaction(
                    id = dto.id,
                    cardNumber = dto.cardNumber,
                    stationCode = dto.stationCode,
                    type = dto.type,
                    fareSen = dto.fareSen,
                    timestampIso = dto.timestampIso,
                    receivedAt = dto.receivedAt
                )
            }

            val summaryResp = api.getSummary()
            val serverSummaries = if (summaryResp.isSuccessful) {
                summaryResp.body()?.stations.orEmpty().map { dto ->
                    StationSummaryRow(
                        code = dto.code,
                        name = dto.name,
                        entries = dto.entries,
                        exits = dto.exits,
                        revenueSen = dto.revenueSen
                    )
                }
            } else {
                stations.map { StationSummaryRow(it.code, it.name, 0, 0, 0) }
            }

            val localList = dao.getAll().map { it.toDomain() }
            Result.success(
                buildComparisonReport(
                    localList = localList,
                    remoteList = remoteList,
                    serverSummaries = serverSummaries,
                    fetchedAtMillis = nowProvider()
                )
            )
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    companion object {
        fun buildComparisonReport(
            localList: List<GateTransaction>,
            remoteList: List<ServerTransaction>,
            serverSummaries: List<StationSummaryRow>,
            fetchedAtMillis: Long
        ): ComparisonReport {
            val localById = localList.associateBy { it.id }
            val remoteById = remoteList.associateBy { it.id }
            val allIds = (localById.keys + remoteById.keys).toList()

            val records = allIds.map { id ->
                val local = localById[id]
                val remote = remoteById[id]
                when {
                    local != null && remote == null -> ComparisonRecord(
                        id = id,
                        status = ComparisonStatus.MISSING_ON_SERVER,
                        local = local,
                        remote = null,
                        mismatches = listOf("Not yet present on central server")
                    )
                    local == null && remote != null -> ComparisonRecord(
                        id = id,
                        status = ComparisonStatus.MISSING_LOCAL,
                        local = null,
                        remote = remote,
                        mismatches = listOf("Present on server only (missing locally)")
                    )
                    local != null && remote != null -> {
                        val diffs = mutableListOf<String>()
                        if (!local.stationCode.equals(remote.stationCode, ignoreCase = true)) {
                            diffs.add("Station: local ${local.stationCode} vs server ${remote.stationCode}")
                        }
                        if (!local.type.wireValue.equals(remote.type, ignoreCase = true)) {
                            diffs.add("Type: local ${local.type.wireValue} vs server ${remote.type}")
                        }
                        if (local.fareSen != remote.fareSen) {
                            diffs.add("Fare: local ${local.fareSen} sen vs server ${remote.fareSen} sen")
                        }
                        if (local.cardNumber != remote.cardNumber) {
                            diffs.add("Card: local ${local.cardNumber} vs server ${remote.cardNumber}")
                        }
                        ComparisonRecord(
                            id = id,
                            status = if (diffs.isEmpty()) ComparisonStatus.MATCHED else ComparisonStatus.MISMATCHED,
                            local = local,
                            remote = remote,
                            mismatches = diffs
                        )
                    }
                    else -> error("Unreachable comparison state")
                }
            }.sortedWith(
                compareBy<ComparisonRecord> {
                    when (it.status) {
                        ComparisonStatus.MISMATCHED -> 0
                        ComparisonStatus.MISSING_ON_SERVER -> 1
                        ComparisonStatus.MISSING_LOCAL -> 2
                        ComparisonStatus.MATCHED -> 3
                    }
                }.thenByDescending { it.local?.timestampMillis ?: 0L }
                    .thenByDescending { it.remote?.timestampIso.orEmpty() }
            )

            return ComparisonReport(
                records = records,
                matchedCount = records.count { it.status == ComparisonStatus.MATCHED },
                missingOnServerCount = records.count { it.status == ComparisonStatus.MISSING_ON_SERVER },
                missingLocalCount = records.count { it.status == ComparisonStatus.MISSING_LOCAL },
                mismatchedCount = records.count { it.status == ComparisonStatus.MISMATCHED },
                serverSummaries = serverSummaries,
                fetchedAtMillis = fetchedAtMillis
            )
        }
    }
}

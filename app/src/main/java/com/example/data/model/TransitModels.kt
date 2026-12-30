package com.example.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class Station(
    val code: String,
    val name: String
)

enum class TransactionType(val wireValue: String) {
    ENTRY("ENTRY"),
    EXIT("EXIT");

    companion object {
        fun fromWire(value: String): TransactionType =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: ENTRY
    }
}

enum class SyncStatus {
    PENDING,
    SYNCED,
    FAILED
}

data class GateTransaction(
    val id: String,
    val cardNumber: String,
    val stationCode: String,
    val type: TransactionType,
    val fareSen: Int,
    val timestampIso: String,
    val timestampMillis: Long,
    val originStationCode: String?,
    val syncStatus: SyncStatus,
    val retryCount: Int,
    val lastError: String?
)

data class ServerTransaction(
    val id: String,
    val cardNumber: String,
    val stationCode: String,
    val type: String,
    val fareSen: Int,
    val timestampIso: String,
    val receivedAt: String? = null
)

data class StationSummaryRow(
    val code: String,
    val name: String,
    val entries: Int,
    val exits: Int,
    val revenueSen: Int
)

enum class ComparisonStatus {
    MATCHED,
    MISSING_ON_SERVER,
    MISSING_LOCAL,
    MISMATCHED
}

data class ComparisonRecord(
    val id: String,
    val status: ComparisonStatus,
    val local: GateTransaction?,
    val remote: ServerTransaction?,
    val mismatches: List<String>
)

data class ComparisonReport(
    val records: List<ComparisonRecord>,
    val matchedCount: Int,
    val missingOnServerCount: Int,
    val missingLocalCount: Int,
    val mismatchedCount: Int,
    val serverSummaries: List<StationSummaryRow>,
    val fetchedAtMillis: Long
)

data class SyncResult(
    val uploadedCount: Int,
    val duplicateCount: Int,
    val failedCount: Int,
    val rejectedCount: Int,
    val errorMessage: String? = null
)

package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class TransactionPayloadDto(
    val id: String,
    @Json(name = "card_number")
    val cardNumber: String,
    @Json(name = "station_code")
    val stationCode: String,
    val type: String,
    @Json(name = "fare_sen")
    val fareSen: Int,
    @Json(name = "timestamp")
    val timestampIso: String,
    @Json(name = "origin_station_code")
    val originStationCode: String? = null
)

@JsonClass(generateAdapter = true)
data class BatchUploadRequestDto(
    val transactions: List<TransactionPayloadDto>
)

@JsonClass(generateAdapter = true)
data class RejectedRecordDto(
    val id: String? = null,
    val reason: String
)

@JsonClass(generateAdapter = true)
data class BatchUploadResponseDto(
    val status: String,
    @Json(name = "accepted_ids")
    val acceptedIds: List<String> = emptyList(),
    @Json(name = "duplicate_ids")
    val duplicateIds: List<String> = emptyList(),
    val rejected: List<RejectedRecordDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ServerTransactionDto(
    val id: String,
    @Json(name = "card_number")
    val cardNumber: String,
    @Json(name = "station_code")
    val stationCode: String,
    val type: String,
    @Json(name = "fare_sen")
    val fareSen: Int,
    @Json(name = "timestamp")
    val timestampIso: String,
    @Json(name = "received_at")
    val receivedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class TransactionListResponseDto(
    val count: Int,
    val transactions: List<ServerTransactionDto>
)

@JsonClass(generateAdapter = true)
data class StationSummaryDto(
    val code: String,
    val name: String,
    val entries: Int,
    val exits: Int,
    @Json(name = "revenue_sen")
    val revenueSen: Int
)

@JsonClass(generateAdapter = true)
data class SummaryResponseDto(
    val stations: List<StationSummaryDto>,
    @Json(name = "total_entries")
    val totalEntries: Int,
    @Json(name = "total_exits")
    val totalExits: Int,
    @Json(name = "total_revenue_sen")
    val totalRevenueSen: Int
)

@JsonClass(generateAdapter = true)
data class HealthResponseDto(
    val status: String,
    @Json(name = "station_count")
    val stationCount: Int,
    @Json(name = "transaction_count")
    val transactionCount: Int
)

package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.GateTransaction
import com.example.data.model.SyncStatus
import com.example.data.model.TransactionType

@Entity(tableName = "gate_transactions")
data class GateTransactionEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "card_number")
    val cardNumber: String,
    @ColumnInfo(name = "station_code")
    val stationCode: String,
    val type: String,
    @ColumnInfo(name = "fare_sen")
    val fareSen: Int,
    @ColumnInfo(name = "timestamp_iso")
    val timestampIso: String,
    @ColumnInfo(name = "timestamp_millis")
    val timestampMillis: Long,
    @ColumnInfo(name = "origin_station_code")
    val originStationCode: String?,
    @ColumnInfo(name = "sync_status")
    val syncStatus: String,
    @ColumnInfo(name = "retry_count")
    val retryCount: Int = 0,
    @ColumnInfo(name = "last_error")
    val lastError: String? = null
) {
    fun toDomain(): GateTransaction = GateTransaction(
        id = id,
        cardNumber = cardNumber,
        stationCode = stationCode,
        type = TransactionType.fromWire(type),
        fareSen = fareSen,
        timestampIso = timestampIso,
        timestampMillis = timestampMillis,
        originStationCode = originStationCode,
        syncStatus = runCatching { SyncStatus.valueOf(syncStatus) }.getOrDefault(SyncStatus.PENDING),
        retryCount = retryCount,
        lastError = lastError
    )

    companion object {
        fun fromDomain(tx: GateTransaction): GateTransactionEntity = GateTransactionEntity(
            id = tx.id,
            cardNumber = tx.cardNumber,
            stationCode = tx.stationCode,
            type = tx.type.wireValue,
            fareSen = tx.fareSen,
            timestampIso = tx.timestampIso,
            timestampMillis = tx.timestampMillis,
            originStationCode = tx.originStationCode,
            syncStatus = tx.syncStatus.name,
            retryCount = tx.retryCount,
            lastError = tx.lastError
        )
    }
}

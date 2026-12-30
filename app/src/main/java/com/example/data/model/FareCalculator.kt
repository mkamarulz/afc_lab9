package com.example.data.model

import kotlin.math.abs
import kotlin.math.min

/**
 * Demo fare calculator for teaching purposes ONLY ("demo fare, not official").
 *
 * Rules:
 * - ENTRY tap fare is always 0 sen (RM0.00).
 * - EXIT tap fare is base 120 sen (RM1.20) + 15 sen (RM0.15) per station travelled,
 *   capped at 600 sen (RM6.00).
 * - Stations travelled is counted strictly by list position in stations.json,
 *   NOT by numeric subtraction of PY codes (which contain intentional gaps).
 */
object FareCalculator {
    const val BASE_FARE_SEN = 120
    const val PER_STATION_SEN = 15
    const val MAX_FARE_SEN = 600
    const val DEMO_DISCLAIMER = "demo fare, not official"

    fun calculateFareSen(
        type: TransactionType,
        stations: List<Station>,
        entryStationCode: String?,
        exitStationCode: String
    ): Int {
        if (type == TransactionType.ENTRY) return 0
        if (entryStationCode.isNullOrBlank()) return BASE_FARE_SEN

        val entryIndex = stations.indexOfFirst { it.code.equals(entryStationCode, ignoreCase = true) }
        val exitIndex = stations.indexOfFirst { it.code.equals(exitStationCode, ignoreCase = true) }

        if (entryIndex < 0 || exitIndex < 0) return BASE_FARE_SEN
        val stationsTravelled = abs(exitIndex - entryIndex)
        return min(MAX_FARE_SEN, BASE_FARE_SEN + (stationsTravelled * PER_STATION_SEN))
    }

    fun stationsTravelled(
        stations: List<Station>,
        entryStationCode: String?,
        exitStationCode: String
    ): Int {
        if (entryStationCode.isNullOrBlank()) return 0
        val entryIndex = stations.indexOfFirst { it.code.equals(entryStationCode, ignoreCase = true) }
        val exitIndex = stations.indexOfFirst { it.code.equals(exitStationCode, ignoreCase = true) }
        if (entryIndex < 0 || exitIndex < 0) return 0
        return abs(exitIndex - entryIndex)
    }

    fun formatRm(fareSen: Int): String {
        val clamped = fareSen.coerceAtLeast(0)
        val ringgit = clamped / 100
        val sen = clamped % 100
        return "RM%d.%02d".format(ringgit, sen)
    }
}

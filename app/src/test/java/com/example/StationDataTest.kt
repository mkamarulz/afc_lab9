package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.StationAssetLoader
import com.example.data.model.FareCalculator
import com.example.data.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StationDataTest {

    private val expectedCodesInOrder = listOf(
        "PY01", "PY03", "PY04", "PY05", "PY06", "PY07", "PY08", "PY09", "PY10",
        "PY11", "PY12", "PY13", "PY14", "PY15", "PY16", "PY17", "PY18", "PY19",
        "PY20", "PY21", "PY22", "PY23", "PY24", "PY27", "PY28", "PY29", "PY31",
        "PY32", "PY33", "PY34", "PY36", "PY37", "PY38", "PY39", "PY40", "PY41"
    )

    @Test
    fun stationsJson_hasExactly36UniqueOperatingStationsInExactOrder() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val stations = StationAssetLoader().loadFromAssets(context)

        assertEquals("Expected exactly 36 stations", 36, stations.size)
        val codes = stations.map { it.code }
        assertEquals("Station codes must be unique", 36, codes.toSet().size)
        assertEquals("Station codes must match exact operating order", expectedCodesInOrder, codes)

        val omitted = listOf("PY02", "PY25", "PY26", "PY30", "PY35")
        omitted.forEach { gapCode ->
            assertFalse("Gap code $gapCode must NOT be present", codes.contains(gapCode))
        }
        assertTrue(stations.all { it.name.isNotBlank() })
        assertEquals("Kwasa Damansara", stations.first().name)
        assertEquals("Putrajaya Sentral", stations.last().name)
    }

    @Test
    fun fareCalculator_usesListPositionAndCapsAtRm600() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val stations = StationAssetLoader().loadFromAssets(context)

        // Entry is always 0 sen.
        assertEquals(0, FareCalculator.calculateFareSen(TransactionType.ENTRY, stations, "PY01", "PY41"))

        // PY01 (idx 0) -> PY03 (idx 1): 1 stop by list position = 120 + 15 = 135 sen (NOT 150!)
        assertEquals(135, FareCalculator.calculateFareSen(TransactionType.EXIT, stations, "PY01", "PY03"))
        assertEquals("RM1.35", FareCalculator.formatRm(135))

        // PY24 (idx 22) -> PY27 (idx 23): 1 stop across gap = 135 sen (NOT 165!)
        assertEquals(135, FareCalculator.calculateFareSen(TransactionType.EXIT, stations, "PY24", "PY27"))

        // Full line PY01 (idx 0) -> PY41 (idx 35): 35 stops -> 120 + 525 = 645 -> capped at 600 sen.
        assertEquals(600, FareCalculator.calculateFareSen(TransactionType.EXIT, stations, "PY01", "PY41"))
        assertEquals("RM6.00", FareCalculator.formatRm(600))
    }
}

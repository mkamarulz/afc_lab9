package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

object TransitFormatters {
    private fun utcIsoFormatter(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private fun localTimeFormatter(): SimpleDateFormat =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private fun localDateTimeFormatter(): SimpleDateFormat =
        SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault())

    fun toIsoUtc(millis: Long): String = utcIsoFormatter().format(Date(millis))

    fun formatClock(millis: Long?): String =
        if (millis == null || millis <= 0L) "Never" else localDateTimeFormatter().format(Date(millis))

    fun formatShortTime(millis: Long): String = localTimeFormatter().format(Date(millis))

    fun formatCardDisplay(cardNumber: String): String {
        val digits = cardNumber.filter { it.isDigit() }
        return if (digits.length >= 8) {
            digits.chunked(4).joinToString(" ")
        } else {
            cardNumber
        }
    }

    fun generateMockCardNumber(random: Random = Random.Default): String {
        // Synthetic demo prefix 9990 (not a real issuer IIN)
        val body = (1..12).joinToString("") { random.nextInt(0, 10).toString() }
        return "9990$body"
    }

    fun shortTxId(id: String): String =
        if (id.length > 14) "${id.take(8)}…${id.takeLast(4)}" else id
}

package com.tally.data.fx

import com.tally.core.time.Clock
import com.tally.di.IoDispatcher
import com.tally.domain.fx.ExchangeRates
import com.tally.domain.fx.RateResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.math.BigDecimal
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

/**
 * [ExchangeRates] from Frankfurter, a free service that publishes central-bank
 * reference rates (ADR-0011). This is the only network call in the app. It sends
 * a currency code and a date, and nothing about the payment.
 */
class FrankfurterExchangeRates
    @Inject
    constructor(
        private val clock: Clock,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : ExchangeRates {
        override suspend fun gbpRate(
            currency: String,
            date: LocalDate,
        ): RateResult =
            withContext(ioDispatcher) {
                val today = clock.now().toLocalDateTime(TimeZone.UTC).date
                val onTheDay = if (date < today) fetch("$BASE_URL/$currency/GBP?date=$date") else RateResult.NotPublished
                // Today's rate may not be out yet, so today uses the latest one. So does a day with no rate.
                if (onTheDay == RateResult.NotPublished) fetch("$BASE_URL/$currency/GBP") else onTheDay
            }

        private fun fetch(url: String): RateResult {
            val connection = URL(url).openConnection() as HttpURLConnection
            return try {
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                // Replaces Android's default, which names the phone model.
                connection.setRequestProperty("User-Agent", "Spendwise")
                val status = connection.responseCode
                val body = if (status == HttpURLConnection.HTTP_OK) connection.inputStream.bufferedReader().use { it.readText() } else ""
                readRate(status, body)
            } catch (_: IOException) {
                RateResult.TryLater
            } finally {
                connection.disconnect()
            }
        }

        private companion object {
            const val BASE_URL = "https://api.frankfurter.dev/v2/rate"
            const val TIMEOUT_MS = 8_000
        }
    }

private const val HTTP_UNPROCESSABLE = 422

/** Reads one Frankfurter reply, e.g. `{"date":"2026-12-20","base":"JPY","quote":"GBP","rate":0.0048343}`. */
internal fun readRate(
    status: Int,
    body: String,
): RateResult =
    when (status) {
        HttpURLConnection.HTTP_OK -> parseRate(body)?.let(RateResult::Found) ?: RateResult.TryLater
        HttpURLConnection.HTTP_NOT_FOUND, HTTP_UNPROCESSABLE -> RateResult.NotPublished
        else -> RateResult.TryLater
    }

private fun parseRate(body: String): BigDecimal? =
    try {
        Json.parseToJsonElement(body).jsonObject["rate"]
            ?.jsonPrimitive
            ?.content
            ?.toBigDecimalOrNull()
            ?.takeIf { it.signum() > 0 }
    } catch (_: IllegalArgumentException) {
        // Not the JSON we expect, e.g. a hotel Wi-Fi sign-in page.
        null
    }

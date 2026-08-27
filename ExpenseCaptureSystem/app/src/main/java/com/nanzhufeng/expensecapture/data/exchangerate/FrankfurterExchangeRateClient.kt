package com.nanzhufeng.expensecapture.data.exchangerate

import java.net.URL
import java.time.LocalDate
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class FrankfurterExchangeRateClient : ExchangeRateClient {
    override suspend fun fetch(request: RateRequest): ExchangeRateQuote = withContext(Dispatchers.IO) {
        val connection = requestUrl(request).openConnection() as HttpsURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.setRequestProperty("Accept", "application/json")
            val status = connection.responseCode
            if (status !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText().take(MAX_BODY_CHARS) }
                error("汇率服务返回 HTTP $status${detail?.let { ": $it" }.orEmpty()}")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText().take(MAX_BODY_CHARS) }
            parseResponse(body)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val TIMEOUT_MILLIS = 10_000
        private const val MAX_BODY_CHARS = 64 * 1024

        internal fun requestUrl(request: RateRequest): URL {
            require(request.currencyCode in setOf("USD", "HKD"))
            val date = LocalDate.ofEpochDay(request.requestedEpochDay)
            return URL(
                "https://api.frankfurter.dev/v2/rate/${request.currencyCode}/CNY" +
                    "?date=$date&providers=ECB"
            )
        }

        internal fun parseResponse(raw: String): ExchangeRateQuote {
            val json = Json.parseToJsonElement(raw).jsonObject
            return ExchangeRateQuote(
                referenceDate = LocalDate.parse(json.getValue("date").jsonPrimitive.content),
                base = json.getValue("base").jsonPrimitive.content,
                quote = json.getValue("quote").jsonPrimitive.content,
                rate = json.getValue("rate").jsonPrimitive.double
            )
        }
    }
}

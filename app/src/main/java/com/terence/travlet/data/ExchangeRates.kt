package com.terence.travlet.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Gets exchange rates from the free Frankfurter API (European Central Bank data).
 * Week 4: save the result in Room so conversion still works offline.
 */
object ExchangeRates {

    /** Currencies the app offers in the currency picker. */
    val supported = listOf("JPY", "KRW", "CNY", "THB", "SGD", "EUR", "GBP", "USD", "AUD", "HKD")

    /** Returns how many [to] you get for 1 [from], e.g. rate("JPY", "HKD") ≈ 0.05. */
    suspend fun rate(from: String, to: String): Double = withContext(Dispatchers.IO) {
        if (from == to) return@withContext 1.0
        val url = URL("https://api.frankfurter.app/latest?from=$from&to=$to")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body).getJSONObject("rates").getDouble(to)
        } finally {
            connection.disconnect()
        }
    }
}

package com.terence.travlet.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** A rate and where it came from, so the screen can say "offline, using yesterday's rate". */
data class RateResult(val rate: Double, val fetchedAt: Long, val fromCache: Boolean)

/**
 * Exchange rates from the free Frankfurter API (European Central Bank data).
 * Every rate fetched is saved in the database, and used when there's no internet.
 */
object ExchangeRates {

    /**
     * Currencies offered in the pickers. All are covered by the European Central Bank.
     * (Taiwan dollars are not, so TWD can be scanned but not converted.)
     */
    val supported = listOf(
        "HKD", "JPY", "KRW", "CNY", "THB", "SGD", "MYR", "INR",
        "EUR", "GBP", "USD", "AUD", "CAD", "CHF", "NZD",
    )

    /** How many [to] you get for 1 [from]. Tries the internet first, then the saved rate. */
    suspend fun rate(from: String, to: String, db: TravletDatabase): RateResult = withContext(Dispatchers.IO) {
        if (from == to) return@withContext RateResult(1.0, System.currentTimeMillis(), fromCache = false)
        try {
            val fresh = fetch(from, to)
            val now = System.currentTimeMillis()
            db.saveRate(from, to, fresh, now)
            RateResult(fresh, now, fromCache = false)
        } catch (e: Exception) {
            val saved = db.cachedRate(from, to) ?: throw e
            RateResult(saved.first, saved.second, fromCache = true)
        }
    }

    private fun fetch(from: String, to: String): Double {
        val url = URL("https://api.frankfurter.app/latest?from=$from&to=$to")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(body).getJSONObject("rates").getDouble(to)
        } finally {
            connection.disconnect()
        }
    }
}

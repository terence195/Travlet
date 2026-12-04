package com.terence.travlet.data

import java.util.Locale

/** Used before the first trip is set up. */
const val DEFAULT_HOME_CURRENCY = "CAD"
const val DEFAULT_LOCAL_CURRENCY = "HKD"

private val symbols = mapOf(
    "HKD" to "HK$", "JPY" to "¥", "KRW" to "₩", "CNY" to "CN¥", "TWD" to "NT$",
    "THB" to "฿", "EUR" to "€", "GBP" to "£", "USD" to "US$", "SGD" to "S$", "AUD" to "A$",
    "MYR" to "RM", "INR" to "₹", "CAD" to "C$", "CHF" to "CHF ", "NZD" to "NZ$",
)

private val noDecimals = setOf("JPY", "KRW", "TWD")

/** formatMoney(60.2, "HKD") -> "HK$60.20", formatMoney(1180.0, "JPY") -> "¥1,180" */
fun formatMoney(amount: Double, currency: String, decimals: Boolean = true): String {
    val symbol = symbols[currency] ?: "$currency "
    val pattern = if (currency in noDecimals || !decimals) "%,.0f" else "%,.2f"
    val sign = if (amount < 0) "-" else ""
    return sign + symbol + String.format(Locale.US, pattern, kotlin.math.abs(amount))
}

/** 0.236 -> "24%" */
fun formatPercent(fraction: Double): String = "${(fraction * 100).let { kotlin.math.round(it).toInt() }}%"

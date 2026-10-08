package com.terence.travlet.data

import java.util.Locale

/** Week 1 default. Later this comes from a settings screen. */
const val HOME_CURRENCY = "HKD"

private val symbols = mapOf(
    "HKD" to "HK$", "JPY" to "¥", "KRW" to "₩", "CNY" to "CN¥", "TWD" to "NT$",
    "THB" to "฿", "EUR" to "€", "GBP" to "£", "USD" to "US$", "SGD" to "S$", "AUD" to "A$",
)

private val noDecimals = setOf("JPY", "KRW", "TWD")

/** formatMoney(60.2, "HKD") -> "HK$60.20", formatMoney(1180.0, "JPY") -> "¥1,180" */
fun formatMoney(amount: Double, currency: String): String {
    val symbol = symbols[currency] ?: "$currency "
    val pattern = if (currency in noDecimals) "%,.0f" else "%,.2f"
    return symbol + String.format(Locale.US, pattern, amount)
}

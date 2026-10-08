package com.terence.travlet.data

/**
 * A price found in a piece of text.
 * [currency] is an ISO code like "JPY", or null when the text gave no clue
 * (e.g. a bare "$" or a menu price with no symbol). The app then uses the
 * trip's local currency.
 */
data class ParsedPrice(
    val amount: Double,
    val currency: String?,
    val raw: String,
)

/**
 * Finds prices in text read by the camera.
 *
 * Handles symbols before or after the number (¥1,280 / 980円 / 1.280,00 €)
 * and both number styles (1,280.50 and 1.280,50).
 * Pure Kotlin, no Android code, so it can be unit tested on your computer.
 */
object PriceParser {

    // Longest symbols first so "HK$" wins over "$".
    private val prefixSymbols = linkedMapOf(
        "HK$" to "HKD", "NT$" to "TWD", "US$" to "USD", "S$" to "SGD", "A$" to "AUD",
        "¥" to "JPY", "￥" to "JPY", "€" to "EUR", "£" to "GBP", "₩" to "KRW", "฿" to "THB",
        "$" to null,
    )

    private val suffixSymbols = mapOf(
        "円" to "JPY", "원" to "KRW", "元" to "CNY", "€" to "EUR", "฿" to "THB", "บาท" to "THB",
    )

    private val isoCodes = setOf(
        "JPY", "KRW", "CNY", "TWD", "THB", "EUR", "GBP", "USD", "HKD", "SGD", "AUD", "MYR", "CHF",
    )

    // Currencies that never use decimals, so "1.280" means one thousand two hundred and eighty.
    private val noDecimalCurrencies = setOf("JPY", "KRW", "TWD")

    private val prefixPattern = prefixSymbols.keys
        .sortedByDescending { it.length }
        .joinToString("|") { Regex.escape(it) }

    private val suffixPattern = (suffixSymbols.keys + isoCodes)
        .sortedByDescending { it.length }
        .joinToString("|") { Regex.escape(it) }

    // 1) prefix symbol   2) number   3) suffix symbol or ISO code
    private val priceRegex = Regex(
        "($prefixPattern)?\\s?" +
            "(\\d{1,3}(?:[.,]\\d{3})+(?:[.,]\\d{1,2})?|\\d+(?:[.,]\\d{1,2})?)" +
            "\\s?($suffixPattern)?(?![\\d.,])"
    )

    /** Returns every price found in one line of text. */
    fun parseLine(line: String): List<ParsedPrice> {
        val text = line.trim()
        val results = mutableListOf<ParsedPrice>()

        for (match in priceRegex.findAll(text)) {
            val prefix = match.groupValues[1]
            val number = match.groupValues[2]
            val suffix = match.groupValues[3]

            val numberStart = match.groups[2]!!.range.first
            // Skip digits glued to other digits or separators, e.g. "03-1234-5678" or "11:00".
            if (numberStart > 0 && text[numberStart - 1] in "-:/") continue

            val hasSymbol = prefix.isNotEmpty() || suffix.isNotEmpty()
            if (!hasSymbol && !isBareMenuPrice(text, match)) continue

            val currency = when {
                prefix.isNotEmpty() -> prefixSymbols[prefix]
                suffix in suffixSymbols -> suffixSymbols[suffix]
                suffix in isoCodes -> suffix
                else -> null
            }

            val amount = parseNumber(number, currency) ?: continue
            if (amount <= 0.0) continue
            results += ParsedPrice(amount, currency, match.value.trim())
        }
        return results
    }

    /**
     * A number with no currency symbol only counts as a price when it is the
     * last thing on a line that also has words, like "Gyoza 450" on a menu.
     */
    private fun isBareMenuPrice(text: String, match: MatchResult): Boolean {
        val numberRange = match.groups[2]!!.range
        val endsLine = numberRange.last == text.lastIndex
        val before = text.substring(0, numberRange.first)
        val separatedBySpace = before.isEmpty() || before.last().isWhitespace()
        return endsLine && separatedBySpace && before.any { it.isLetter() }
    }

    /** Turns "1,280" / "1.280,50" / "12,50" into a Double. */
    fun parseNumber(number: String, currency: String?): Double? {
        val lastDot = number.lastIndexOf('.')
        val lastComma = number.lastIndexOf(',')

        val normalised = when {
            // Both used: whichever comes last is the decimal point.
            lastDot >= 0 && lastComma >= 0 ->
                if (lastComma > lastDot) number.replace(".", "").replace(',', '.')
                else number.replace(",", "")

            // Only commas: "1,280" is thousands, "12,50" is a decimal.
            lastComma >= 0 ->
                if (number.length - lastComma - 1 == 3 || currency in noDecimalCurrencies) number.replace(",", "")
                else number.replace(',', '.')

            // Only dots: "1.280" is thousands (common in Europe), "12.50" is a decimal.
            lastDot >= 0 ->
                if (number.length - lastDot - 1 == 3 || currency in noDecimalCurrencies) number.replace(".", "")
                else number

            else -> number
        }
        return normalised.toDoubleOrNull()
    }
}

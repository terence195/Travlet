package com.terence.travlet.data

/**
 * A price found in a piece of text.
 * [currency] is the ISO code its sign points to, or null when there is no sign or the sign
 * is shared by several countries. [sourceCurrency] then falls back to the trip's currency.
 * [hasSymbol] is false for a plain number. On a receipt with a total, plain numbers above
 * the total are kept as items; elsewhere they are dropped if the photo also has prices
 * with a currency sign.
 */
data class ParsedPrice(
    val amount: Double,
    val currency: String?,
    val raw: String,
    val hasSymbol: Boolean = true,
)

/**
 * Finds prices in text read by the camera.
 *
 * Handles currency signs before or after the number, and both number styles
 * (comma or dot for thousands).
 */
object PriceParser {

    private val isoCodes = setOf(
        "JPY", "KRW", "CNY", "TWD", "THB", "EUR", "GBP", "USD", "HKD", "SGD", "AUD", "MYR", "CHF", "INR",
        "CAD", "NZD",
    )

    // Signs written before the number. Null means the sign is used by several countries,
    // so the trip's currency decides.
    private val prefixSymbols: Map<String, String?> = mapOf(
        "HK$" to "HKD", "NT$" to "TWD", "US$" to "USD", "S$" to "SGD", "A$" to "AUD",
        "¥" to "JPY", "￥" to "JPY", "€" to "EUR", "£" to "GBP", "₩" to "KRW", "฿" to "THB",
        "₹" to "INR", "RMB" to "CNY",
        "$" to null,
    ) + isoCodes.associateWith { it }

    // Signs written after the number. Null means the sign is shared by several currencies.
    private val suffixSymbols: Map<String, String?> = mapOf(
        "円" to "JPY", "원" to "KRW", "元" to null, "圓" to null, "€" to "EUR", "฿" to "THB", "บาท" to "THB",
    )

    // Currencies that never use decimals, so a dot or comma always separates thousands.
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
            "(?<![\\d.,])(\\d{1,3}(?:[.,]\\d{3})+(?:[.,]\\d{1,2})?|\\d+(?:[.,]\\d{1,2})?)" +
            "\\s?($suffixPattern)?(?![\\d.,])"
    )

    // Words that mark the next number as an ID or a count rather than a price.
    private val idWordBefore = Regex(
        "(?:\\bno\\.?|#|\\bid|\\btel|\\btable|\\broom|\\bqty|\\bx|×|番号|番|卓|席|階|第|点数|個数" +
            "|檯號|枱號|桌號|桌号|檯|枱|桌|編號|编号|單號|单号|號|号|人數|人数|件數|件数|數量|数量)\\s*[:：]?$",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Returns every price found in one line of text.
     * [allowSingleDigit] lets a plain one-digit number count. It is only switched on
     * for the item lines of a receipt, where a small number really is a price.
     */
    fun parseLine(line: String, allowSingleDigit: Boolean = false): List<ParsedPrice> {
        val text = line.trim()
        val results = mutableListOf<ParsedPrice>()

        for (match in priceRegex.findAll(text)) {
            val prefix = match.groupValues[1]
            val number = match.groupValues[2]
            val suffix = match.groupValues[3]
            val numberRange = match.groups[2]!!.range

            // Skip numbers that are part of a phone number, time or code.
            if (numberRange.first > 0 && text[numberRange.first - 1] in "-:/#") continue
            // A percentage is a tax rate or discount, never a price.
            if (text.getOrNull(match.range.last + 1) == '%') continue

            val hasSymbol = prefix.isNotEmpty() || suffix.isNotEmpty()
            val currency = when {
                prefix.isNotEmpty() -> prefixSymbols[prefix]
                suffix in suffixSymbols -> suffixSymbols[suffix]
                suffix in isoCodes -> suffix
                else -> null
            }
            val amount = parseNumber(number, currency) ?: continue
            if (amount <= 0.0) continue
            if (!hasSymbol && !isBareMenuPrice(text, numberRange, number, amount, allowSingleDigit)) continue

            results += ParsedPrice(amount, currency, match.value.trim(), hasSymbol)
        }
        return results
    }

    /**
     * A looser search, used only when [parseLine] found nothing anywhere on the photo.
     * Any number that could be a price counts, even on a line of its own, unless it is
     * clearly a time, date, phone or receipt number, percentage, code or single digit.
     */
    fun parseLoose(line: String): List<ParsedPrice> {
        val text = line.trim()
        val results = mutableListOf<ParsedPrice>()
        for (match in priceRegex.findAll(text)) {
            val prefix = match.groupValues[1]
            val number = match.groupValues[2]
            val suffix = match.groupValues[3]
            val numberRange = match.groups[2]!!.range
            val before = text.getOrNull(numberRange.first - 1)
            val after = text.getOrNull(match.range.last + 1)
            if (before != null && before in "-:/#") continue
            if (after != null && after in "%:/-") continue
            val hasSymbol = prefix.isNotEmpty() || suffix.isNotEmpty()
            val currency = when {
                prefix.isNotEmpty() -> prefixSymbols[prefix]
                suffix.isNotEmpty() -> suffixSymbols[suffix] ?: suffix.takeIf { it in isoCodes }
                else -> null
            }
            val amount = parseNumber(number, currency) ?: continue
            if (amount <= 0.0 || amount >= 1_000_000) continue
            if (!hasSymbol) {
                if (number.count { it.isDigit() } < 2) continue
                if (number.length > 1 && number[0] == '0' && number[1].isDigit()) continue
                if (idWordBefore.containsMatchIn(text.substring(0, numberRange.first).trimEnd())) continue
            }
            results += ParsedPrice(amount, currency, match.value.trim(), hasSymbol)
        }
        return results
    }

    /**
     * The currency a price is really in, given the trip's [localCurrency].
     *  - No sign, or one shared by several countries: the trip's currency.
     *  - ¥ means yen in Japan but yuan in China, so on a CNY trip it is read as CNY.
     */
    fun sourceCurrency(price: ParsedPrice, localCurrency: String): String = when {
        price.currency == null -> localCurrency
        price.currency == "JPY" && localCurrency == "CNY" && ('¥' in price.raw || '￥' in price.raw) -> "CNY"
        else -> price.currency
    }

    /**
     * A number with no currency symbol only counts as a price when it looks
     * like the price at the end of a menu or receipt line.
     */
    private fun isBareMenuPrice(
        text: String, numberRange: IntRange, number: String, amount: Double, allowSingleDigit: Boolean,
    ): Boolean {
        val endsLine = numberRange.last == text.lastIndex
        val before = text.substring(0, numberRange.first)
        val separatedBySpace = before.isNotEmpty() && before.last().isWhitespace()
        if (!endsLine || !separatedBySpace || before.none { it.isLetter() }) return false

        val digits = number.count { it.isDigit() }
        if (digits < 2 && !allowSingleDigit) return false
        if (number.length > 1 && number[0] == '0' && number[1].isDigit()) return false  // codes start with 0
        if (amount >= 1_000_000) return false                          // barcodes, receipt numbers
        if (idWordBefore.containsMatchIn(before.trimEnd())) return false
        return true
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

            // Only commas: three digits after it means thousands, otherwise a decimal.
            lastComma >= 0 ->
                if (number.length - lastComma - 1 == 3 || currency in noDecimalCurrencies) number.replace(",", "")
                else number.replace(',', '.')

            // Only dots: same rule, since Europe writes thousands with a dot.
            lastDot >= 0 ->
                if (number.length - lastDot - 1 == 3 || currency in noDecimalCurrencies) number.replace(".", "")
                else number

            else -> number
        }
        return normalised.toDoubleOrNull()
    }
}

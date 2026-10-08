package com.terence.travlet.data

/** What a row of a receipt is about. */
enum class RowKind { TOTAL, ITEM, IGNORE }

/**
 * Decides which receipt rows are real prices.
 *
 * A receipt shows many amounts that are not what you paid: the cash you
 * handed over (現金 ¥10,000), your change (お釣 ¥9,315), the number of items
 * (商品数: 1) and the tax (消費税 50). This looks at the words on each row.
 *
 * Latin words are matched as whole words (so "TAX" doesn't hit "TAXI");
 * Japanese, Chinese, Korean and Thai words are matched anywhere, ignoring
 * spaces, because OCR often reads 合計 as "合 計".
 */
object ReceiptRules {

    // Checked first: "SUBTOTAL" contains "TOTAL", but it isn't what you paid.
    private val subtotal = Words(
        latin = listOf("SUBTOTAL", "SUB-TOTAL", "SUB TOTAL", "ZWISCHENSUMME"),
        asian = listOf("小計", "小计"),
    )

    private val total = Words(
        latin = listOf("TOTAL", "GRAND TOTAL", "AMOUNT DUE", "BALANCE DUE", "SUMME", "GESAMT", "TOTALE"),
        asian = listOf("合計", "総計", "お会計", "ご請求", "合计", "总计", "합계", "총액", "รวมทั้งสิ้น", "ยอดรวม"),
    )

    private val ignore = Words(
        latin = listOf(
            "CASH", "TENDER", "TENDERED", "RECEIVED", "CHANGE",
            "CREDIT", "VISA", "MASTERCARD", "CARD",
            "QTY", "ITEMS", "TAX", "VAT", "GST", "MWST", "TEL", "FAX", "PHONE",
        ),
        asian = listOf(
            "現金", "お預", "預り", "預かり", "お釣", "釣銭", "おつり", "找零", "找赎", "거스름", "ทอน",
            "クレジット", "カード",
            "商品数", "点数", "個数", "消費税", "内税", "外税", "税額", "電話", "レジ", "担当",
        ),
    )

    fun classify(rowText: String): RowKind = when {
        subtotal.matches(rowText) -> RowKind.IGNORE
        total.matches(rowText) -> RowKind.TOTAL
        ignore.matches(rowText) -> RowKind.IGNORE
        else -> RowKind.ITEM
    }

    private class Words(latin: List<String>, private val asian: List<String>) {
        private val latinRegex = Regex(
            latin.joinToString("|", prefix = "(?<![A-Z])(", postfix = ")(?![A-Z])") { Regex.escape(it) }
        )

        fun matches(text: String): Boolean {
            val upper = text.uppercase().replace(Regex("\\s+"), " ")
            val noSpaces = text.filterNot { it.isWhitespace() }
            return latinRegex.containsMatchIn(upper) || asian.any { it in noSpaces }
        }
    }
}

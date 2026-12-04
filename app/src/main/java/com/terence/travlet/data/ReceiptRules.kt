package com.terence.travlet.data

/** What a row of a receipt is about. */
enum class RowKind { TOTAL, ITEM, IGNORE }

/**
 * Decides which receipt rows are real prices.
 *
 * A receipt shows many amounts that are not what you paid: cash handed over,
 * change, item counts, tax, points and receipt numbers. This looks at the
 * words on each row.
 *
 * Latin words are matched as whole words so short words don't match inside
 * longer ones. Japanese, Chinese, Korean and Thai words are matched anywhere,
 * ignoring spaces, because OCR often puts spaces between the characters.
 */
object ReceiptRules {

    // Checked first, because a subtotal line also contains the word for total.
    private val subtotal = Words(
        latin = listOf("SUBTOTAL", "SUB-TOTAL", "SUB TOTAL", "ZWISCHENSUMME"),
        asian = listOf("小計", "小计"),
    )

    private val total = Words(
        latin = listOf("TOTAL", "GRAND TOTAL", "AMOUNT DUE", "BALANCE DUE", "SUMME", "GESAMT", "TOTALE"),
        asian = listOf(
            "合計", "総計", "お会計", "ご請求",                                   // Japanese (合計 is also Traditional Chinese)
            "總計", "總額", "總數", "合共", "總共", "應付", "實付",                // Traditional Chinese
            "合计", "总计", "总额", "总数", "总共", "应付", "实付",                // Simplified Chinese
            "합계", "총액", "รวมทั้งสิ้น", "ยอดรวม",                               // Korean, Thai
        ),
    )

    private val ignore = Words(
        latin = listOf(
            // money handed over and change
            "CASH", "TENDER", "TENDERED", "RECEIVED", "CHANGE",
            // card payments repeat the total
            "CREDIT", "VISA", "MASTERCARD", "CARD",
            // counts, tax, discounts, points
            "QTY", "ITEMS", "TAX", "VAT", "GST", "MWST", "SERVICE CHARGE",
            "DISCOUNT", "POINTS", "ROUNDING",
            // contact details and reference numbers
            "TEL", "FAX", "PHONE", "INVOICE", "RECEIPT", "ORDER",
        ),
        asian = listOf(
            "現金", "お預", "預り", "預かり", "お釣", "釣銭", "おつり", "找零", "找赎", "거스름", "ทอน",
            "クレジット", "カード",
            "商品数", "点数", "個数", "消費税", "内税", "外税", "税額", "対象",
            "ポイント", "割引", "値引",
            "電話", "レジ", "担当", "登録番号", "伝票", "会員", "領収",
            // Chinese, Traditional then Simplified: cash and change, ways to pay,
            // counts, tax and service charge, discounts and points, reference numbers
            "找續", "找贖", "找回", "實收", "收款", "信用卡", "八達通", "支付寶", "微信",
            "件數", "數量", "人數", "稅額", "增值稅", "服務費", "折扣", "積分", "會員",
            "單號", "發票", "收據", "編號", "檯號", "枱號", "桌號",
            "现金", "实收", "八达通", "支付宝",
            "件数", "数量", "人数", "税额", "增值税", "服务费", "积分", "会员",
            "电话", "单号", "发票", "收据", "编号", "桌号",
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

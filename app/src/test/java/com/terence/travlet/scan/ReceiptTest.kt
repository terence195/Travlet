package com.terence.travlet.scan

import com.terence.travlet.data.ReceiptRules
import com.terence.travlet.data.RowKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptTest {

    /** The rows of the AEON Liquor receipt, as the scanner joins them. */
    private val aeonReceipt = listOf(
        "領収証",
        "イオンリカー株式会社",
        "☆Happy Merry Christmas☆",
        "年末年始も休まず通常営業",
        "TVバーリアル 685",
        "合 計 ¥685",
        "現金 ¥10,000",
        "お 釣 ¥9.315",
        "お買上げ商品数: 1",
        "(消費税等) 50",
    )

    @Test fun receiptTotalComesFirst() {
        val prices = TextScanner.pricesFromRows(aeonReceipt)
        assertEquals("Total", prices[0].label)
        assertEquals(685.0, prices[0].price.amount, 0.001)
        assertEquals("JPY", prices[0].price.currency)
        assertTrue(prices[0].isTotal)
    }

    @Test fun receiptSkipsCashChangeCountAndTax() {
        val amounts = TextScanner.pricesFromRows(aeonReceipt).map { it.price.amount }
        assertEquals(listOf(685.0, 685.0), amounts) // the total, then the one item
    }

    @Test fun receiptItemKeepsItsName() {
        val item = TextScanner.pricesFromRows(aeonReceipt)[1]
        assertEquals("TVバーリアル", item.label)
    }

    @Test fun subtotalIsNotTheTotal() {
        assertEquals(RowKind.IGNORE, ReceiptRules.classify("SUBTOTAL 12.00"))
        assertEquals(RowKind.TOTAL, ReceiptRules.classify("TOTAL 13.08"))
    }

    @Test fun wordsInsideOtherWordsDontCount() {
        assertEquals(RowKind.ITEM, ReceiptRules.classify("TAXI ¥2,000"))
        assertEquals(RowKind.ITEM, ReceiptRules.classify("Hotel breakfast 1,500"))
    }

    @Test fun totalWithTaxNoteStillCounts() {
        assertEquals(RowKind.TOTAL, ReceiptRules.classify("合計(税込) ¥1,280"))
    }

    @Test fun menusStillWork() {
        val prices = TextScanner.pricesFromRows(listOf("醤油らーめん ¥980", "餃子 ¥450"))
        assertEquals(listOf(980.0, 450.0), prices.map { it.price.amount })
    }

    @Test fun piecesAtSameHeightBecomeOneRow() {
        val rows = TextScanner.groupIntoRows(
            listOf(
                TextScanner.Piece("¥685", left = 300, top = 100, bottom = 140),
                TextScanner.Piece("合 計", left = 20, top = 102, bottom = 138),
                TextScanner.Piece("現金", left = 20, top = 150, bottom = 185),
                TextScanner.Piece("¥10,000", left = 280, top = 152, bottom = 184),
            )
        )
        assertEquals(listOf("合 計 ¥685", "現金 ¥10,000"), rows)
    }
}

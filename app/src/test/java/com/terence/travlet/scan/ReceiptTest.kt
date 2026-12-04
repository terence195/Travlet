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
        assertEquals("TVバーリアル", TextScanner.pricesFromRows(aeonReceipt)[1].label)
    }

    @Test fun nothingBelowTheTotalIsKept() {
        val rows = listOf(
            "Ramen 980", "Gyoza 450",
            "TOTAL ¥1,430",
            "Stamp card 12", "Next visit coupon 500", "Thank you 2026",
        )
        assertEquals(listOf(1430.0, 980.0, 450.0), TextScanner.pricesFromRows(rows).map { it.price.amount })
    }

    @Test fun numbersBiggerThanTheTotalAreDropped() {
        val rows = listOf("Shop 4520", "Ramen 980", "合計 ¥980")
        assertEquals(listOf(980.0, 980.0), TextScanner.pricesFromRows(rows).map { it.price.amount })
    }

    @Test fun priceTagKeepsOnlyPricesWithACurrencySign() {
        val rows = listOf(
            "北海道ポテトチップス",
            "内容量 500",
            "本体価格 ¥980",
            "(税込 ¥1,078)",
            "JAN 4901234567894",
            "Lot 2611",
        )
        val prices = TextScanner.pricesFromRows(rows)
        assertEquals(listOf(1078.0, 980.0), prices.map { it.price.amount })
        assertEquals(listOf("Price incl. tax", "Price before tax"), prices.map { it.label })
    }

    @Test fun menuWithTaxNoteKeepsItemNames() {
        val prices = TextScanner.pricesFromRows(listOf("醤油らーめん ¥980(税込)", "餃子 ¥450(税込)"))
        assertEquals(listOf(980.0, 450.0), prices.map { it.price.amount })
        assertTrue(prices[0].label.startsWith("醤油らーめん"))
    }

    @Test fun menuWithoutCurrencySignsStillWorks() {
        val prices = TextScanner.pricesFromRows(listOf("Ramen 980", "Gyoza 450", "Open 11:00-22:00", "Table 7"))
        assertEquals(listOf(980.0, 450.0), prices.map { it.price.amount })
    }

    @Test fun menusStillWork() {
        val prices = TextScanner.pricesFromRows(listOf("醤油らーめん ¥980", "餃子 ¥450"))
        assertEquals(listOf(980.0, 450.0), prices.map { it.price.amount })
    }

    @Test fun twoSizesOnOneRow() {
        val prices = TextScanner.pricesFromRows(listOf("Latte Small ¥450 Large ¥650"))
        assertEquals(listOf(450.0, 650.0), prices.map { it.price.amount })
        assertEquals("Latte Small Large", prices[0].label)
    }

    @Test fun hongKongReceipt() {
        val rows = listOf(
            "大家樂 快餐", "檯號 12",
            "奶茶 18", "菠蘿包 12",
            "合共 $30.0",
            "現金 $100.0", "找續 $70.0", "八達通餘額 $52.3", "多謝惠顧 2026",
        )
        val prices = TextScanner.pricesFromRows(rows)
        assertEquals(listOf(30.0, 18.0, 12.0), prices.map { it.price.amount })
        assertEquals(listOf("Total", "奶茶", "菠蘿包"), prices.map { it.label })
    }

    @Test fun mainlandChinaReceipt() {
        val rows = listOf("牛肉面 28", "可乐 6", "小计 ¥34", "合计 ¥34", "实收 ¥50", "找零 ¥16", "积分 340")
        val prices = TextScanner.pricesFromRows(rows)
        assertEquals(listOf(34.0, 28.0, 6.0), prices.map { it.price.amount })
    }

    @Test fun chineseTotalWords() {
        for (row in listOf("總計 $120", "应付金额 ¥88", "合共 HK$45", "總額 58元")) {
            assertEquals(row, RowKind.TOTAL, ReceiptRules.classify(row))
        }
        for (row in listOf("服務費 $12", "八達通 $45", "信用卡 ¥88", "发票号码 12345678")) {
            assertEquals(row, RowKind.IGNORE, ReceiptRules.classify(row))
        }
    }

    @Test fun tiltedReceiptRowsStillLineUp() {
        // Photo taken at about 8 degrees: the right-hand price sits 40 px lower than its label.
        val rows = TextScanner.groupIntoRows(
            listOf(
                TextScanner.Piece("合計", left = 20, top = 100, right = 100, bottom = 140, angle = 8f),
                TextScanner.Piece("¥685", left = 300, top = 140, right = 380, bottom = 180, angle = 8f),
                TextScanner.Piece("現金", left = 20, top = 160, right = 100, bottom = 200, angle = 8f),
                TextScanner.Piece("¥10,000", left = 300, top = 200, right = 400, bottom = 240, angle = 8f),
            )
        )
        assertEquals(listOf("合計 ¥685", "現金 ¥10,000"), rows)
    }

    @Test fun looseFallbackFindsPricesOnTheirOwnLines() {
        // Nothing the strict rules accept: no currency signs and every number on its own line.
        val lines = listOf("STARBUCKS", "Latte", "38", "Muffin", "22", "19/11/2026 14:32", "Tel 2345 6789", "60")
        assertTrue(TextScanner.pricesFromRows(lines).isEmpty())
        val prices = TextScanner.loosePrices(lines)
        assertEquals(listOf(60.0, 38.0, 22.0), prices.map { it.price.amount })
    }

    @Test fun looseFallbackSkipsCashAndChange() {
        val prices = TextScanner.loosePrices(listOf("45.50", "CASH 100.00", "CHANGE 54.50"))
        assertEquals(listOf(45.5), prices.map { it.price.amount })
    }

    @Test fun datesAreNotReadAsPrices() {
        assertTrue(com.terence.travlet.data.PriceParser.parseLine("Date 2026.11.19").isEmpty())
        assertTrue(com.terence.travlet.data.PriceParser.parseLoose("2026.11.19").isEmpty())
    }

    @Test fun subtotalIsNotTheTotal() {
        assertEquals(RowKind.IGNORE, ReceiptRules.classify("SUBTOTAL 12.00"))
        assertEquals(RowKind.TOTAL, ReceiptRules.classify("TOTAL 13.08"))
    }

    @Test fun pointsDiscountsAndTaxRatesAreIgnored() {
        assertEquals(RowKind.IGNORE, ReceiptRules.classify("ポイント残高 350"))
        assertEquals(RowKind.IGNORE, ReceiptRules.classify("(10%対象 ¥685)"))
        assertEquals(RowKind.IGNORE, ReceiptRules.classify("値引 -50"))
        assertEquals(RowKind.IGNORE, ReceiptRules.classify("登録番号 T1234567890123"))
    }

    @Test fun wordsInsideOtherWordsDontCount() {
        assertEquals(RowKind.ITEM, ReceiptRules.classify("TAXI ¥2,000"))
        assertEquals(RowKind.ITEM, ReceiptRules.classify("Hotel breakfast 1,500"))
    }

    @Test fun totalWithTaxNoteStillCounts() {
        assertEquals(RowKind.TOTAL, ReceiptRules.classify("合計(税込) ¥1,280"))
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

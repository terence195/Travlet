package com.terence.travlet.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceParserTest {

    private fun single(line: String): ParsedPrice {
        val found = PriceParser.parseLine(line)
        assertEquals("Expected one price in \"$line\" but got $found", 1, found.size)
        return found[0]
    }

    private fun none(line: String) =
        assertTrue("Expected no price in \"$line\"", PriceParser.parseLine(line).isEmpty())

    @Test fun yenWithComma() {
        val p = single("¥1,280")
        assertEquals(1280.0, p.amount, 0.001)
        assertEquals("JPY", p.currency)
    }

    @Test fun japaneseMenuLine() {
        val p = single("豚骨らーめん ¥1,180")
        assertEquals(1180.0, p.amount, 0.001)
        assertEquals("JPY", p.currency)
    }

    @Test fun yenSuffix() {
        val p = single("980円")
        assertEquals(980.0, p.amount, 0.001)
        assertEquals("JPY", p.currency)
    }

    @Test fun euroStyleNumber() {
        val p = single("1.280,00 €")
        assertEquals(1280.0, p.amount, 0.001)
        assertEquals("EUR", p.currency)
    }

    @Test fun euroDecimalComma() {
        val p = single("€12,50")
        assertEquals(12.5, p.amount, 0.001)
        assertEquals("EUR", p.currency)
    }

    @Test fun taiwanDollar() {
        val p = single("NT$350")
        assertEquals(350.0, p.amount, 0.001)
        assertEquals("TWD", p.currency)
    }

    @Test fun thaiBahtWithSpace() {
        val p = single("฿ 89")
        assertEquals(89.0, p.amount, 0.001)
        assertEquals("THB", p.currency)
    }

    @Test fun hongKongDollar() {
        val p = single("HK$60.20")
        assertEquals(60.2, p.amount, 0.001)
        assertEquals("HKD", p.currency)
    }

    @Test fun koreanWon() {
        val p = single("12,000원")
        assertEquals(12000.0, p.amount, 0.001)
        assertEquals("KRW", p.currency)
    }

    @Test fun poundSterling() {
        val p = single("£3.50")
        assertEquals(3.5, p.amount, 0.001)
        assertEquals("GBP", p.currency)
    }

    @Test fun isoCodeSuffix() {
        val p = single("Total 45.90 EUR")
        assertEquals(45.9, p.amount, 0.001)
        assertEquals("EUR", p.currency)
    }

    @Test fun plainDollarIsAmbiguous() {
        val p = single("$4.99")
        assertEquals(4.99, p.amount, 0.001)
        assertNull(p.currency)
        assertTrue(p.hasSymbol)
    }

    @Test fun bareMenuPrice() {
        val p = single("Gyoza 450")
        assertEquals(450.0, p.amount, 0.001)
        assertNull(p.currency)
        assertTrue(!p.hasSymbol)
    }

    @Test fun twoPricesOnOneLine() {
        val found = PriceParser.parseLine("Small ¥450  Large ¥650")
        assertEquals(listOf(450.0, 650.0), found.map { it.amount })
    }

    @Test fun priceRange() {
        val found = PriceParser.parseLine("¥500-¥800")
        assertEquals(listOf(500.0, 800.0), found.map { it.amount })
    }

    @Test fun yuanSignDoesNotSayWhichCurrency() {
        val p = single("58元")
        assertEquals(58.0, p.amount, 0.001)
        assertNull(p.currency)
        assertTrue(p.hasSymbol)
        assertEquals("HKD", PriceParser.sourceCurrency(p, "HKD"))
        assertEquals("CNY", PriceParser.sourceCurrency(p, "CNY"))
    }

    @Test fun currencyCodeBeforeTheNumber() {
        val p = single("HKD 58.00")
        assertEquals(58.0, p.amount, 0.001)
        assertEquals("HKD", p.currency)
    }

    @Test fun yenSignMeansYuanOnAChinaTrip() {
        val p = single("牛肉面 ¥28")
        assertEquals("CNY", PriceParser.sourceCurrency(p, "CNY"))
        assertEquals("JPY", PriceParser.sourceCurrency(p, "JPY"))
        assertEquals("JPY", PriceParser.sourceCurrency(p, "HKD"))
    }

    @Test fun rupeeSign() {
        assertEquals("INR", single("₹250").currency)
    }

    // Numbers that are not prices
    @Test fun ignoresChineseTableNumber() = none("檯號 12")
    @Test fun ignoresChineseReceiptNumber() = none("单号 20261117")
    @Test fun ignoresPhoneNumbers() = none("Tel 03-1234-5678")
    @Test fun ignoresOpeningHours() = none("Open 11:00-22:00")
    @Test fun ignoresNumbersInsideWords() = none("Table 4 seats")
    @Test fun ignoresDates() = none("2026/11/10 14:32")
    @Test fun ignoresTableNumber() = none("Table 12")
    @Test fun ignoresSingleDigit() = none("Coffee 3")
    @Test fun ignoresReceiptNumber() = none("Order No. 1234")
    @Test fun ignoresCodesWithLeadingZero() = none("Store 0123")
    @Test fun ignoresBarcodes() = none("JAN 4901234567894")
    @Test fun ignoresPercentages() = none("Sale 30%")
    @Test fun ignoresQuantity() = none("Onigiri x 12")
    @Test fun ignoresJapaneseCounter() = none("レジ番号 12")
}

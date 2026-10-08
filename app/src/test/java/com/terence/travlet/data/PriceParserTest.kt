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
    }

    @Test fun bareMenuPrice() {
        val p = single("Gyoza 450")
        assertEquals(450.0, p.amount, 0.001)
        assertNull(p.currency)
    }

    @Test fun ignoresPhoneNumbers() {
        assertTrue(PriceParser.parseLine("Tel 03-1234-5678").isEmpty())
    }

    @Test fun ignoresOpeningHours() {
        assertTrue(PriceParser.parseLine("Open 11:00-22:00").isEmpty())
    }

    @Test fun ignoresNumbersInsideWords() {
        assertTrue(PriceParser.parseLine("Table 4 seats").isEmpty())
    }

    @Test fun twoPricesOnOneLine() {
        val found = PriceParser.parseLine("Small ¥450  Large ¥650")
        assertEquals(listOf(450.0, 650.0), found.map { it.amount })
    }
}

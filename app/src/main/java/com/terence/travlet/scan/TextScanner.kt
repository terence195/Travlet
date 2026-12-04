package com.terence.travlet.scan

import com.google.mlkit.vision.text.Text
import com.terence.travlet.data.ParsedPrice
import com.terence.travlet.data.PriceParser
import com.terence.travlet.data.ReceiptRules
import com.terence.travlet.data.RowKind

/** One price on the results screen, with a label like "Tonkotsu ramen". */
data class DetectedPrice(
    val label: String,
    val price: ParsedPrice,
    val isTotal: Boolean = false,
)

/**
 * Turns ML Kit's result into a short list of real prices.
 *
 * 1. ML Kit often reads the left and right side of a receipt or menu as
 *    separate pieces. Pieces at the same height are glued back into one row,
 *    left to right.
 * 2. Rows about cash, change, tax and points are skipped ([ReceiptRules]).
 * 3. Plain numbers with no currency sign are only trusted when nothing better
 *    is on the photo (see [pricesFromRows]).
 */
object TextScanner {

    fun findPrices(result: Text): List<DetectedPrice> {
        val pieces = result.textBlocks.flatMap { it.lines }.mapNotNull { line ->
            line.boundingBox?.let { Piece(line.text, it.left, it.top, it.right, it.bottom, line.angle) }
        }
        val rows = groupIntoRows(pieces)
        // Strict rules first. If they find nothing, try looser ones rather than giving up,
        // checking each piece on its own too in case the rows were joined wrongly.
        return pricesFromRows(rows).ifEmpty { loosePrices(rows + pieces.map { it.text }) }
    }

    /** A piece of text, where it sits on the photo, and how tilted it is (degrees). */
    data class Piece(
        val text: String,
        val left: Int,
        val top: Int,
        val right: Int = left,
        val bottom: Int,
        val angle: Float = 0f,
    ) {
        val height get() = bottom - top
        val centerX get() = (left + right) / 2.0
        val centerY get() = (top + bottom) / 2.0
    }

    /**
     * Joins pieces that sit on the same line of the receipt into rows, top to bottom,
     * each row read left to right.
     *
     * On a tilted photo, a label and its price sit at slightly different heights.
     * The pieces are first turned back by the typical tilt of the lines, then pieces
     * whose middles are within about half a line height are put on the same row.
     */
    fun groupIntoRows(pieces: List<Piece>): List<String> {
        if (pieces.isEmpty()) return emptyList()
        val tilt = Math.toRadians(pieces.map { it.angle.toDouble() }.sorted()[pieces.size / 2])
        val cos = Math.cos(tilt)
        val sin = Math.sin(tilt)
        // Position of each piece's middle once the tilt is undone.
        fun levelY(p: Piece) = -p.centerX * sin + p.centerY * cos
        fun levelX(p: Piece) = p.centerX * cos + p.centerY * sin

        val rows = mutableListOf<MutableList<Piece>>()
        for (piece in pieces.sortedBy { levelY(it) }) {
            val row = rows.lastOrNull()
            val sameRow = row != null && row.any { other ->
                val gap = Math.abs(levelY(piece) - levelY(other))
                gap < minOf(piece.height, other.height) * 0.6
            }
            if (sameRow) row!!.add(piece) else rows.add(mutableListOf(piece))
        }
        return rows.map { row -> row.sortedBy { levelX(it) }.joinToString(" ") { it.text } }
    }

    /**
     * The fallback when the strict rules found nothing: every number that could be a price,
     * in the order it appears, skipping cash, change and similar rows.
     * The biggest one is put first, since on a receipt that is usually the total.
     */
    fun loosePrices(lines: List<String>): List<DetectedPrice> {
        val found = lines
            .filter { ReceiptRules.classify(it) != RowKind.IGNORE }
            .flatMap { line ->
                PriceParser.parseLoose(line).map { price ->
                    val words = line.replace(price.raw, " ").replace(Regex("\\s+"), " ").trim()
                        .trim('.', '…', '-', ':', '：', ' ')
                    price to words
                }
            }
            .distinctBy { (price, _) -> price.amount }
            .take(12)
        if (found.isEmpty()) return emptyList()
        val biggest = found.maxBy { (price, _) -> price.amount }
        return (listOf(biggest) + (found - biggest)).mapIndexed { i, (price, words) ->
            DetectedPrice(words.ifEmpty { "Price ${i + 1}" }, price)
        }
    }

    private class Candidate(val row: Int, val kind: RowKind, val text: String, val price: ParsedPrice)

    private val inclTax = Regex("税込|TAX\\s*INCL|INCL\\.?\\s*TAX|INC\\.?\\s*TAX", RegexOption.IGNORE_CASE)
    private val beforeTax = Regex("税抜|本体|EXCL\\.?\\s*TAX|BEFORE\\s*TAX", RegexOption.IGNORE_CASE)
    private val taxWords = Regex(
        "税込|税抜|本体|価格|TAX\\s*INCL(UDED)?|INCL\\.?\\s*TAX|INC\\.?\\s*TAX|EXCL\\.?\\s*TAX|BEFORE\\s*TAX|PRICE",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Picks the real prices out of the rows. Pure Kotlin so it can be unit tested with plain strings.
     *
     * Which plain numbers (no currency sign) are kept:
     *  - Receipt (a total was found): only rows above the total, and never more than the total.
     *    Everything below the total (cash, change, points, receipt numbers) is dropped.
     *  - Price tag or menu with currency signs: plain numbers are dropped, since the real
     *    prices are the ones with a sign.
     *  - Nothing has a currency sign (some menus): plain numbers are kept.
     */
    fun pricesFromRows(rows: List<String>): List<DetectedPrice> {
        val kinds = rows.map { ReceiptRules.classify(it) }

        // Where the receipt's total is, if there is one.
        val totalRow = rows.indices.firstOrNull { kinds[it] == RowKind.TOTAL && PriceParser.parseLine(rows[it]).isNotEmpty() }

        val candidates = rows.flatMapIndexed { index, row ->
            if (kinds[index] == RowKind.IGNORE) emptyList()
            else {
                // Item lines above a total may have one-digit prices.
                val itemLine = totalRow != null && index < totalRow
                PriceParser.parseLine(row, allowSingleDigit = itemLine).map { Candidate(index, kinds[index], row, it) }
            }
        }

        val totals = candidates.filter { it.kind == RowKind.TOTAL }
        val totalAmount = totals.maxOfOrNull { it.price.amount }
        val anySymbol = candidates.any { it.price.hasSymbol }

        val kept = candidates.filter { c ->
            when {
                c.kind == RowKind.TOTAL -> true
                totalRow != null -> c.row < totalRow && c.price.amount <= totalAmount!!
                !c.price.hasSymbol -> !anySymbol
                else -> true
            }
        }

        // rank: 0 total, 1 price including tax, 2 ordinary item, 3 price before tax
        val found = kept.mapIndexed { i, c ->
            if (c.kind == RowKind.TOTAL) return@mapIndexed 0 to DetectedPrice("Total", c.price, isTotal = true)

            // The row's words without any of its prices.
            var words = c.text
            kept.filter { it.row == c.row }.forEach { words = words.replace(it.price.raw, " ") }
            words = words.replace(Regex("\\s+"), " ").trim().trim('.', '…', '-', ':', '：', ' ')
            val onlyTaxWords = taxWords.replace(words, "").none { it.isLetter() }

            when {
                inclTax.containsMatchIn(c.text) && onlyTaxWords -> 1 to DetectedPrice("Price incl. tax", c.price)
                beforeTax.containsMatchIn(c.text) && onlyTaxWords -> 3 to DetectedPrice("Price before tax", c.price)
                else -> 2 to DetectedPrice(words.ifEmpty { "Price ${i + 1}" }, c.price)
            }
        }

        return found
            .distinctBy { (_, p) -> Triple(p.label, p.price.amount, p.isTotal) }
            .sortedBy { it.first }
            .map { it.second }
    }
}

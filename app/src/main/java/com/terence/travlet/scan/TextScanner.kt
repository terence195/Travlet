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
 * Turns ML Kit's result into a list of prices.
 *
 * 1. ML Kit often reads the left and right side of a receipt or menu as
 *    separate pieces ("合計" and "¥685"). We glue pieces at the same height
 *    back into one row, left to right.
 * 2. Each row is checked with [ReceiptRules] so cash handed over, change,
 *    item counts and tax are skipped, and the total is put first.
 */
object TextScanner {

    fun findPrices(result: Text): List<DetectedPrice> {
        val pieces = result.textBlocks.flatMap { it.lines }.mapNotNull { line ->
            line.boundingBox?.let { Piece(line.text, it.left, it.top, it.bottom) }
        }
        return pricesFromRows(groupIntoRows(pieces))
    }

    /** A piece of text and where it sits on the photo. */
    data class Piece(val text: String, val left: Int, val top: Int, val bottom: Int) {
        val height get() = bottom - top
    }

    /** Joins pieces whose heights overlap by at least half into rows, top to bottom. */
    fun groupIntoRows(pieces: List<Piece>): List<String> {
        val rows = mutableListOf<MutableList<Piece>>()
        for (piece in pieces.sortedBy { (it.top + it.bottom) / 2 }) {
            val row = rows.lastOrNull()
            val sameRow = row != null && row.any { other ->
                val overlap = minOf(piece.bottom, other.bottom) - maxOf(piece.top, other.top)
                overlap > minOf(piece.height, other.height) / 2
            }
            if (sameRow) row!!.add(piece) else rows.add(mutableListOf(piece))
        }
        return rows.map { row -> row.sortedBy { it.left }.joinToString(" ") { it.text } }
    }

    /** Pure Kotlin so it can be unit tested with plain strings. */
    fun pricesFromRows(rows: List<String>): List<DetectedPrice> {
        val found = mutableListOf<DetectedPrice>()
        for (row in rows) {
            val kind = ReceiptRules.classify(row)
            if (kind == RowKind.IGNORE) continue
            for (price in PriceParser.parseLine(row)) {
                val label = when (kind) {
                    RowKind.TOTAL -> "Total"
                    else -> row.replace(price.raw, "").trim().trim('.', '…', '-', ':', ' ')
                        .ifEmpty { "Price ${found.size + 1}" }
                }
                found += DetectedPrice(label, price, isTotal = kind == RowKind.TOTAL)
            }
        }
        // Totals first, then items in the order they appear.
        return found.distinctBy { Triple(it.label, it.price.amount, it.isTotal) }
            .sortedByDescending { it.isTotal }
    }
}

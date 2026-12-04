package com.terence.travlet.ui.theme

import androidx.compose.ui.graphics.Color

// Travlet palette.
val Mist = Color(0xFFEEF1F4)       // app background
val Paper = Color(0xFFFFFFFF)      // sheets and panels
val Ink = Color(0xFF1E2A44)        // text, primary buttons, selected price panel
val Slate = Color(0xFF5D6780)      // secondary text
val Line = Color(0xFFDCE1E8)       // dividers
val Track = Color(0xFFE3E8EF)      // empty part of progress bars
val InkSoft = Color(0xFFC3CBDA)    // secondary text on Ink
val BarMuted = Color(0xFF8FA3C7)   // spent part of the budget bar
val CameraDark = Color(0xFF262B33) // behind the camera preview

// Budget status. The darker shades are for text so it stays readable.
val Sage = Color(0xFF4F8A6B)
val SageText = Color(0xFF3D6E54)
val Ochre = Color(0xFFC1882B)
val OchreText = Color(0xFF8E6216)

// Category colours for charts (differ in lightness, not just hue).
val CatFood = Ink
val CatTransport = Color(0xFF5B7BB5)
val CatShopping = Color(0xFFA9BEE0)
val CatOther = Color(0xFFD5DBE4)

// Budget bars change colour as the money runs out.
val BudgetGreen = Color(0xFF4F8A6B)
val BudgetYellow = Color(0xFFD9A400)
val BudgetOrange = Color(0xFFE07020)
val BudgetRed = Color(0xFFC8372D)

/** Bar colour for how much of a budget is used: 0.5 = 50%. */
fun budgetColor(fractionUsed: Double): Color = when {
    fractionUsed >= 1.0 -> BudgetRed
    fractionUsed >= 0.75 -> BudgetOrange
    fractionUsed >= 0.5 -> BudgetYellow
    else -> BudgetGreen
}

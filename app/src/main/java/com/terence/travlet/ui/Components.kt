package com.terence.travlet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.terence.travlet.ui.theme.Ink
import com.terence.travlet.ui.theme.Line
import com.terence.travlet.ui.theme.Paper
import com.terence.travlet.ui.theme.Slate
import com.terence.travlet.ui.theme.Track

// ---------- Icons (simple stroke icons, so no extra icon library is needed) ----------

private fun strokeIcon(name: String, pathData: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = PathParser().parsePathString(pathData).toNodes(),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()

val WalletIcon = strokeIcon("Wallet", "M5 6h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2zM3 10h18M16 15h2")
val ChartIcon = strokeIcon("Chart", "M4 20V10M10 20V4M16 20v-7M22 20H2")
val BackIcon = strokeIcon("Back", "M15 18l-6-6 6-6")
val ScanIcon = strokeIcon("Scan", "M4 8V6a2 2 0 0 1 2-2h2M16 4h2a2 2 0 0 1 2 2v2M20 16v2a2 2 0 0 1-2 2h-2M8 20H6a2 2 0 0 1-2-2v-2M8 12h8")
val EditIcon = strokeIcon("Edit", "M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z")
val TrashIcon = strokeIcon("Delete", "M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6M10 11v6M14 11v6")
val ProfileIcon = strokeIcon("Profile", "M20 21a8 8 0 0 0-16 0M12 13a4 4 0 1 0 0-8 4 4 0 0 0 0 8z")
val MenuIcon = strokeIcon("Menu", "M4 6h16M4 12h16M4 18h16")
val GalleryIcon = strokeIcon("Photos", "M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM8.5 11a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3zM21 15l-5-5L5 20")
// One icon per spending category, shown for expenses that have no photo.
val FoodIcon = strokeIcon("Food", "M7 2v20M4 2v5a3 3 0 0 0 6 0V2M17 22V2c-2.5 1.5-4 4.5-4 9h4")
val TransportIcon = strokeIcon("Transport", "M6 3h12a2 2 0 0 1 2 2v11H4V5a2 2 0 0 1 2-2zM4 11h16M7 16v3M17 16v3M8 13.5h.01M16 13.5h.01")
val ShoppingIcon = strokeIcon("Shopping", "M6 7h12l1 14H5L6 7zM9 7a3 3 0 0 1 6 0")
val StayIcon = strokeIcon("Stay", "M3 11l9-8 9 8M5 9.5V20h14V9.5M10 20v-6h4v6")
val FunIcon = strokeIcon("Fun", "M12 3l2.8 5.7 6.2.9-4.5 4.4 1.1 6.2L12 17.3l-5.6 2.9 1.1-6.2L3 9.6l6.2-.9z")
val OtherIcon = strokeIcon("Other", "M6 2h12v20l-3-2-3 2-3-2-3 2zM9 7h6M9 11h6M9 15h4")

/** The icon for a category (Food, Transport, Shopping, Stay, Fun, Other). */
fun categoryIcon(category: String): ImageVector = when (category) {
    "Food" -> FoodIcon
    "Transport" -> TransportIcon
    "Shopping" -> ShoppingIcon
    "Stay" -> StayIcon
    "Fun" -> FunIcon
    else -> OtherIcon
}


// ---------- Shared pieces ----------

@Composable
fun RoundIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    container: Color = Paper,
    content: Color = Ink,
    size: Dp = 44.dp,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(size),
        colors = IconButtonDefaults.iconButtonColors(containerColor = container, contentColor = content),
    ) { Icon(icon, contentDescription = description) }
}

/** A thick rounded progress bar. [fraction] is clamped to 0..1. */
@Composable
fun ProgressBar(fraction: Double, color: Color, modifier: Modifier = Modifier, track: Color = Track, height: Dp = 10.dp) {
    Box(modifier.fillMaxWidth().height(height).background(track, RoundedCornerShape(height / 2))) {
        val f = fraction.coerceIn(0.0, 1.0).toFloat()
        if (f > 0f) {
            Box(Modifier.fillMaxWidth(f).height(height).background(color, RoundedCornerShape(height / 2)))
        }
    }
}

/** A white rounded panel used on the trip and spending screens. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth().background(Paper, RoundedCornerShape(24.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) { content() }
}

/** Button that opens a list of currency codes. */
@Composable
fun CurrencyField(label: String, value: String, onChange: (String) -> Unit, options: List<String>) {
    var open by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Slate)
        Box {
            OutlinedButton(onClick = { open = true }, shape = RoundedCornerShape(12.dp), modifier = Modifier.widthIn(min = 120.dp)) {
                Text(value, style = MaterialTheme.typography.bodyLarge, color = Ink)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { code ->
                    DropdownMenuItem(text = { Text(code) }, onClick = { onChange(code); open = false })
                }
            }
        }
    }
}

enum class Tab { Trip, Spending }

/** Bottom bar on the trip and spending screens: Trip, Scan (big), Spending. */
@Composable
fun BottomBar(current: Tab, onTrip: () -> Unit, onScan: () -> Unit, onSpending: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Paper).navigationBarsPadding()) {
        HorizontalDivider(color = Line)
        Row(
            Modifier.fillMaxWidth().height(80.dp).padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabButton("Trip", WalletIcon, current == Tab.Trip, onTrip)
            RoundIconButton(ScanIcon, "Scan a price", onScan, container = Ink, content = Paper, size = 60.dp)
            TabButton("Spending", ChartIcon, current == Tab.Spending, onSpending)
        }
    }
}

@Composable
private fun TabButton(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) Ink else Slate
    TextButton(onClick = onClick, modifier = Modifier.widthIn(min = 72.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}

package com.terence.travlet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.terence.travlet.data.HOME_CURRENCY
import com.terence.travlet.data.formatMoney
import com.terence.travlet.ui.theme.Ink
import com.terence.travlet.ui.theme.Line
import com.terence.travlet.ui.theme.Mist
import com.terence.travlet.ui.theme.Paper
import com.terence.travlet.ui.theme.Slate

/** One saved expense. Week 4: turn this into a Room @Entity. */
data class Expense(
    val label: String,
    val originalAmount: Double,
    val originalCurrency: String,
    val homeAmount: Double,
    val category: String,
    val time: Long = System.currentTimeMillis(),
)

/**
 * Screen 3, first version: lists what has been saved so far.
 * Expenses only live in memory until Room is added in week 4.
 * Week 5: add the trip budget panel from the mockup above the list.
 */
@Composable
fun TripScreen(expenses: List<Expense>, onBack: () -> Unit) {
    val total = expenses.sumOf { it.homeAmount }

    Column(Modifier.fillMaxSize().background(Mist).statusBarsPadding().padding(horizontal = 24.dp)) {
        Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp),
                colors = IconButtonDefaults.iconButtonColors(containerColor = Paper, contentColor = Ink),
            ) { Icon(BackIcon, contentDescription = "Back to camera") }
        }
        Text("Tokyo", style = MaterialTheme.typography.headlineLarge)
        Text(
            "${formatMoney(total, HOME_CURRENCY)} spent so far",
            style = MaterialTheme.typography.bodyMedium,
            color = Slate,
            modifier = Modifier.padding(bottom = 20.dp),
        )

        if (expenses.isEmpty()) {
            Text("Nothing saved yet. Scan a price and tap Save expense.", style = MaterialTheme.typography.bodyMedium, color = Slate)
        }

        LazyColumn {
            items(expenses.reversed()) { e ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(e.label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${e.category}, ${formatMoney(e.originalAmount, e.originalCurrency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Slate,
                        )
                    }
                    Text(formatMoney(e.homeAmount, HOME_CURRENCY), style = MaterialTheme.typography.titleMedium)
                }
                HorizontalDivider(color = Line)
            }
        }
    }
}

/** Screen 4 placeholder. Week 6: category chart and daily bars from the mockup. */
@Composable
fun SpendingScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Mist).statusBarsPadding().padding(horizontal = 24.dp)) {
        Row(Modifier.padding(vertical = 12.dp)) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp),
                colors = IconButtonDefaults.iconButtonColors(containerColor = Paper, contentColor = Ink),
            ) { Icon(BackIcon, contentDescription = "Back to camera") }
        }
        Text("Spending", style = MaterialTheme.typography.headlineMedium)
        Text("Charts come in week 6.", style = MaterialTheme.typography.bodyMedium, color = Slate)
    }
}

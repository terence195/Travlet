package com.terence.travlet.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.terence.travlet.data.Budget
import com.terence.travlet.data.Expense
import com.terence.travlet.data.Trip
import com.terence.travlet.data.formatMoney
import com.terence.travlet.data.formatPercent
import com.terence.travlet.ui.theme.CatFood
import com.terence.travlet.ui.theme.CatOther
import com.terence.travlet.ui.theme.CatShopping
import com.terence.travlet.ui.theme.CatTransport
import com.terence.travlet.ui.theme.Ink
import com.terence.travlet.ui.theme.Mist
import com.terence.travlet.ui.theme.Ochre
import com.terence.travlet.ui.theme.OchreText
import com.terence.travlet.ui.theme.Slate
import com.terence.travlet.ui.theme.Track
import java.time.LocalDate

/** Colours for up to six categories; they differ in lightness, not just hue. */
private val categoryColors = listOf(CatFood, CatTransport, CatShopping, Color(0xFF7C8AA8), Color(0xFFB9C6DD), CatOther)

/** Where the money went: spending by category and by day. */
@Composable
fun SpendingScreen(
    trip: Trip?,
    expenses: List<Expense>,
    onTrip: () -> Unit,
    onScan: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Mist)) {
        Column(
            Modifier.weight(1f).statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (trip == null || expenses.isEmpty()) {
                Text("Spending", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(8.dp))
                Text(
                    if (trip == null) "Set up a trip first, then saved expenses appear here as charts."
                    else "No expenses yet. Scan a price and save it to see your charts.",
                    style = MaterialTheme.typography.bodyMedium, color = Slate, modifier = Modifier.padding(horizontal = 8.dp),
                )
            } else {
                val today = LocalDate.now()
                val total = expenses.sumOf { it.homeAmount }
                val average = Budget.dailyAverage(trip, expenses, today)
                val daysSoFar = Budget.dayNumber(trip, today)
                Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
                    Text("Spending in ${trip.name}", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${formatMoney(total, trip.homeCurrency, false)} over $daysSoFar ${if (daysSoFar == 1) "day" else "days"}, " +
                            "${formatMoney(average, trip.homeCurrency, false)} a day on average",
                        style = MaterialTheme.typography.bodyMedium, color = Slate,
                    )
                }
                CategoryPanel(trip, expenses)
                DailyPanel(trip, expenses, today)
            }
        }
        BottomBar(Tab.Spending, onTrip = onTrip, onScan = onScan, onSpending = {})
    }
}

@Composable
private fun CategoryPanel(trip: Trip, expenses: List<Expense>) {
    val totals = Budget.byCategory(expenses)
    val sum = totals.sumOf { it.second }
    val description = totals.joinToString { (c, v) -> "$c ${formatPercent(v / sum)}" }

    Panel {
        Text("By category", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Canvas(Modifier.size(132.dp).semantics { contentDescription = "Spending by category: $description" }) {
                val stroke = 24.dp.toPx()
                val diameter = size.minDimension - stroke
                val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
                var startAngle = -90f
                totals.forEachIndexed { i, (_, value) ->
                    val sweep = (value / sum * 360).toFloat()
                    drawArc(
                        color = categoryColors[i % categoryColors.size],
                        startAngle = startAngle, sweepAngle = sweep, useCenter = false,
                        topLeft = topLeft, size = Size(diameter, diameter), style = Stroke(stroke),
                    )
                    startAngle += sweep
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                totals.forEachIndexed { i, (category, value) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(categoryColors[i % categoryColors.size], RoundedCornerShape(3.dp)))
                        Text(category, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(start = 8.dp))
                        Text(formatMoney(value, trip.homeCurrency, false), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyPanel(trip: Trip, expenses: List<Expense>, today: LocalDate) {
    val days = Budget.byDay(trip, expenses)
    val plan = trip.plan()                         // the budget for each day
    val dailyBudget = trip.budget / trip.days      // the average, for the sentence below
    val custom = trip.dailyBudgets != null
    val maxValue = maxOf(days.maxOf { it.second }, plan.max()) * 1.1
    val overDays = days.indices.count { i -> !days[i].first.isAfter(today) && days[i].second > plan[i] }
    val daysSoFar = days.count { (day, _) -> !day.isAfter(today) }
    val chartHeight = 150.dp
    val barWidth = 28.dp

    Panel {
        Column {
            Text("Each day", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Text(
                when {
                    overDays == 0 && custom -> "Every day so far stayed within its budget"
                    overDays == 0 -> "Every day so far stayed within ${formatMoney(dailyBudget, trip.homeCurrency, false)}"
                    custom -> "$overDays of $daysSoFar ${if (daysSoFar == 1) "day" else "days"} went over that day's budget"
                    else -> "$overDays of $daysSoFar ${if (daysSoFar == 1) "day" else "days"} went over your ${formatMoney(dailyBudget, trip.homeCurrency, false)} daily budget"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (overDays == 0) Slate else OchreText,
            )
        }
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Box {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                    days.forEachIndexed { i, (day, value) ->
                        val future = day.isAfter(today)
                        val color = when {
                            future -> Track
                            value > plan[i] -> Ochre
                            else -> Ink
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.width(barWidth).height(chartHeight), contentAlignment = Alignment.BottomCenter) {
                                val h = if (future || value <= 0) 4.dp else chartHeight * (value / maxValue).toFloat()
                                Box(
                                    Modifier.width(barWidth).height(h)
                                        .background(color, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                        .semantics { contentDescription = "$day: ${formatMoney(value, trip.homeCurrency, false)}" },
                                )
                            }
                            Text(
                                day.dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (day == today) Ink else Slate,
                                fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
                // Dashed mark at each day's budget (one straight line when every day is the same)
                Canvas(Modifier.matchParentSizeWidth(barWidth, days.size).height(chartHeight)) {
                    val bar = barWidth.toPx()
                    val gap = 10.dp.toPx()
                    plan.forEachIndexed { i, amount ->
                        val y = size.height * (1 - (amount / maxValue)).toFloat()
                        // From half a gap before this bar to half a gap after it, kept inside the chart.
                        val x0 = (i * (bar + gap) - gap / 2).coerceAtLeast(0f)
                        val x1 = (i * (bar + gap) + bar + gap / 2).coerceAtMost(size.width)
                        drawLine(
                            color = Color(0xFF9AA4B8), start = Offset(x0, y), end = Offset(x1, y),
                            strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                        )
                    }
                }
            }
        }
        Text(if (custom) "Dashed marks: each day's budget" else "Dashed line: daily budget", style = MaterialTheme.typography.labelSmall, color = Slate)
    }
}

/** Width of the whole bar row: n bars plus the 10 dp gaps between them. */
private fun Modifier.matchParentSizeWidth(barWidth: Dp, n: Int): Modifier =
    this.width(barWidth * n + 10.dp * (n - 1).coerceAtLeast(0))

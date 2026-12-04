package com.terence.travlet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.terence.travlet.data.Budget
import com.terence.travlet.data.BudgetSummary
import com.terence.travlet.data.CATEGORIES
import com.terence.travlet.data.ExchangeRates
import com.terence.travlet.data.RateResult
import com.terence.travlet.data.TravletDatabase
import com.terence.travlet.data.expenseTimeOn
import com.terence.travlet.data.formatMoney
import com.terence.travlet.data.formatPercent
import com.terence.travlet.ui.theme.Ink
import com.terence.travlet.ui.theme.Mist
import com.terence.travlet.ui.theme.OchreText
import com.terence.travlet.ui.theme.Paper
import com.terence.travlet.ui.theme.Slate
import java.time.LocalDate

/**
 * Add an expense by typing it in, for when there is nothing to scan
 * (a taxi, a market stall, a tip) or the scan didn't work.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManualExpenseScreen(
    localCurrency: String,
    homeCurrency: String,
    summary: BudgetSummary?,
    db: TravletDatabase,
    /** The days this expense can be logged on (start of the trip up to today). */
    allowedDays: ClosedRange<LocalDate>,
    onSave: (label: String, amount: Double, currency: String, homeAmount: Double, category: String, time: Long) -> Unit,
    onCancel: () -> Unit,
) {
    // Today, or the nearest trip day when the trip hasn't started or has ended.
    var day by remember { mutableStateOf(LocalDate.now().coerceIn(allowedDays.start, allowedDays.endInclusive)) }
    var name by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(localCurrency) }
    var category by remember { mutableStateOf(CATEGORIES.first()) }
    var rate by remember { mutableStateOf<RateResult?>(null) }
    var rateFailed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    // Get the exchange rate whenever the currency changes (saved rate is used when offline).
    LaunchedEffect(currency, homeCurrency, attempt) {
        rate = null
        rateFailed = false
        try {
            rate = ExchangeRates.rate(currency, homeCurrency, db)
        } catch (e: Exception) {
            rateFailed = true
        }
    }

    val amount = amountText.toDoubleOrNull()
    val converted = if (amount != null && rate != null) amount * rate!!.rate else null

    fun save() {
        error = when {
            amount == null || amount <= 0 -> "Enter an amount above zero."
            converted == null -> "Waiting for the exchange rate. Try again in a moment."
            else -> null
        }
        if (error != null) return
        // With no name typed, the category is used as the name.
        onSave(name.trim().ifBlank { category }, amount!!, currency, converted!!, category, expenseTimeOn(day))
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Mist)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(BackIcon, "Cancel", onCancel)
            Text("Add expense", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 14.dp))
        }

        Panel {
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("What was it? (optional)") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { text -> amountText = text.filter { it.isDigit() || it == '.' } },
                    label = { Text("Amount") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                CurrencyField("Currency", currency, { currency = it }, ExchangeRates.supported)
            }

            when {
                rateFailed -> Column {
                    Text(
                        "No exchange rate for $currency yet. Connect to the internet once to download it.",
                        style = MaterialTheme.typography.bodyMedium, color = OchreText,
                    )
                    TextButton(onClick = { attempt++ }) { Text("Try again") }
                }
                converted != null -> Column {
                    Text(formatMoney(converted, homeCurrency), style = MaterialTheme.typography.headlineMedium)
                    if (summary != null) {
                        val share = Budget.shareOfToday(converted, summary)
                        Text(
                            if (share != null) "Uses ${formatPercent(share)} of what is left today (${formatMoney(summary.remainingToday, homeCurrency)})"
                            else "You've already used today's budget",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (share == null || share > 1.0) OchreText else Slate,
                        )
                    }
                }
            }
        }

        Panel {
            DateField("Day it was spent", day, allowedDays, onChange = { day = it })
        }

        Panel {
            Text("Category", style = MaterialTheme.typography.labelSmall, color = Slate)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CATEGORIES.forEach { item ->
                    FilterChip(
                        selected = category == item,
                        onClick = { category = item },
                        label = { Text(item) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Ink,
                            selectedLabelColor = Paper,
                        ),
                    )
                }
            }
        }

        error?.let { Text(it, color = OchreText, style = MaterialTheme.typography.bodyMedium) }

        Button(
            onClick = ::save,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink),
        ) { Text("Save expense", style = MaterialTheme.typography.bodyLarge) }
    }
}

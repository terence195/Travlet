package com.terence.travlet.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.terence.travlet.data.DEFAULT_HOME_CURRENCY
import com.terence.travlet.data.DEFAULT_LOCAL_CURRENCY
import com.terence.travlet.data.ExchangeRates
import com.terence.travlet.data.Trip
import com.terence.travlet.data.formatMoney
import com.terence.travlet.ui.theme.Ink
import com.terence.travlet.ui.theme.Mist
import com.terence.travlet.ui.theme.OchreText
import com.terence.travlet.ui.theme.Slate
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Create a new trip ([existing] = null) or edit the current one.
 * The budget is in the home currency.
 */
@Composable
fun TripEditorScreen(
    existing: Trip?,
    onSave: (Trip) -> Unit,
    onCancel: () -> Unit,
    /** Home currency suggested for a new trip (from Settings). */
    defaultHomeCurrency: String = DEFAULT_HOME_CURRENCY,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var home by remember { mutableStateOf(existing?.homeCurrency ?: defaultHomeCurrency) }
    var local by remember { mutableStateOf(existing?.localCurrency ?: DEFAULT_LOCAL_CURRENCY) }
    var budgetText by remember { mutableStateOf(existing?.budget?.let { "%.0f".format(it) } ?: "") }
    var start by remember { mutableStateOf(existing?.startDate ?: LocalDate.now()) }
    var daysText by remember { mutableStateOf(existing?.days?.toString() ?: "7") }
    var error by remember { mutableStateOf<String?>(null) }

    // Optional budget for each day. When off, the total is split evenly across the days.
    var perDay by remember { mutableStateOf(existing?.dailyBudgets != null) }
    var dayTexts by remember { mutableStateOf(existing?.dailyBudgets?.map(::wholeAmount) ?: emptyList<String>()) }

    /** Fills or trims the per-day list to [n] days; new days get the even share. */
    fun fitDays(n: Int) {
        if (n !in 1..365) return
        val even = (budgetText.toDoubleOrNull() ?: 0.0) / n
        dayTexts = List(n) { i -> dayTexts.getOrNull(i) ?: wholeAmount(even) }
    }

    /** With per-day amounts, the trip budget is their total. */
    fun updateTotal(texts: List<String>) {
        budgetText = wholeAmount(texts.sumOf { it.toDoubleOrNull() ?: 0.0 })
    }

    fun save() {
        val days = daysText.toIntOrNull()
        val amounts = if (perDay) dayTexts.map { it.toDoubleOrNull() } else null
        val budget = if (amounts != null) amounts.sumOf { it ?: 0.0 } else budgetText.replace(",", "").toDoubleOrNull()
        error = when {
            name.isBlank() -> "Give the trip a name, like \"Tokyo\"."
            days == null || days !in 1..365 -> "Enter a trip length between 1 and 365 days."
            amounts != null && (amounts.size != days || amounts.any { it == null || it < 0 }) ->
                "Enter an amount for every day (0 is fine)."
            budget == null || budget <= 0 -> "Enter a budget above zero."
            else -> null
        }
        if (error != null) return
        val budgetChanged = existing != null && existing.budget != budget
        onSave(
            Trip(
                id = existing?.id ?: 0,
                name = name.trim(),
                homeCurrency = home,
                localCurrency = local,
                budget = budget!!,
                startDate = start,
                days = days!!,
                // A new budget means the 80% / 100% warnings should be able to fire again.
                notified80 = if (budgetChanged) false else existing?.notified80 ?: false,
                notified100 = if (budgetChanged) false else existing?.notified100 ?: false,
                dailyBudgets = amounts?.map { it ?: 0.0 },
            )
        )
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
            Text(
                if (existing == null) "New trip" else "Edit trip",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 14.dp),
            )
        }

        Panel {
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("Trip name") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CurrencyField("Prices are in", local, { local = it }, ExchangeRates.supported)
                CurrencyField("Your currency", home, { home = it }, ExchangeRates.supported)
            }
            OutlinedTextField(
                value = budgetText, onValueChange = { budgetText = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("Budget for the whole trip ($home)") }, singleLine = true,
                // With per-day amounts this is their total, so it can't be typed in.
                readOnly = perDay,
                supportingText = { if (perDay) Text("Total of the daily amounts below") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Panel {
            Text("Starts", style = MaterialTheme.typography.labelSmall, color = Slate)
            OutlinedButton(
                onClick = {
                    DatePickerDialog(context, { _, y, m, d -> start = LocalDate.of(y, m + 1, d) },
                        start.year, start.monthValue - 1, start.dayOfMonth).show()
                },
                shape = RoundedCornerShape(12.dp),
            ) { Text(start.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy")), color = Ink) }
            OutlinedTextField(
                value = daysText,
                onValueChange = { text ->
                    daysText = text.filter(Char::isDigit)
                    if (perDay) daysText.toIntOrNull()?.let { fitDays(it); updateTotal(dayTexts) }
                },
                label = { Text("Number of days") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Panel {
            val days = daysText.toIntOrNull()?.takeIf { it in 1..365 }
            val average = days?.let { d -> budgetText.toDoubleOrNull()?.let { it / d } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Different budget for each day", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (perDay) "Set how much you plan to spend each day"
                        else average?.let { "Off: about ${formatMoney(it, home, decimals = false)} a day, every day" }
                            ?: "Off: the budget is split evenly",
                        style = MaterialTheme.typography.labelSmall, color = Slate,
                    )
                }
                Switch(
                    checked = perDay,
                    onCheckedChange = { on ->
                        perDay = on
                        // Start from the even split, so you only change the days that differ.
                        if (on && days != null) { dayTexts = emptyList(); fitDays(days) }
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = Ink),
                )
            }
            if (perDay && days != null) {
                dayTexts.forEachIndexed { i, text ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Day ${i + 1}, " + start.plusDays(i.toLong()).format(DateTimeFormatter.ofPattern("EEE d MMM")),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = text,
                            onValueChange = { new ->
                                dayTexts = dayTexts.toMutableList().also { it[i] = new.filter { c -> c.isDigit() || c == '.' } }
                                updateTotal(dayTexts)
                            },
                            singleLine = true,
                            prefix = { Text(home + " ") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.width(150.dp),
                        )
                    }
                }
                TextButton(onClick = {
                    val total = budgetText.toDoubleOrNull() ?: 0.0
                    dayTexts = List(days) { wholeAmount(total / days) }
                    updateTotal(dayTexts)
                }) { Text("Split the total evenly again", color = Ink) }
            }
        }

        error?.let { Text(it, color = OchreText, style = MaterialTheme.typography.bodyMedium) }

        Button(
            onClick = ::save,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink),
        ) { Text(if (existing == null) "Create trip" else "Save changes", style = MaterialTheme.typography.bodyLarge) }
    }
}

/** 400.0 -> "400", 133.33 -> "133.33": an amount as it should appear in a text box. */
private fun wholeAmount(amount: Double): String =
    if (amount % 1.0 == 0.0) amount.toLong().toString() else String.format(java.util.Locale.US, "%.2f", amount)

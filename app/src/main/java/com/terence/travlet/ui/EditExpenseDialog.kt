package com.terence.travlet.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.terence.travlet.data.CATEGORIES
import com.terence.travlet.ui.theme.Ink
import com.terence.travlet.ui.theme.OchreText
import com.terence.travlet.ui.theme.Paper
import java.time.LocalDate
import java.util.Locale

/** 685.0 -> "685", 60.2 -> "60.20": the amount as it should appear in the text box. */
fun amountForEditing(amount: Double): String =
    if (amount % 1.0 == 0.0) amount.toLong().toString() else String.format(Locale.US, "%.2f", amount)

/**
 * A pop-up for correcting an expense's name and amount.
 * Used in two places: to fix a scanned price before saving it, and to edit a saved expense.
 *
 * [category] = null hides the category chips (the scan results screen has its own).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditExpenseDialog(
    title: String,
    name: String,
    amount: Double,
    currency: String,
    category: String?,
    onSave: (name: String, amount: Double, category: String?, day: LocalDate?) -> Unit,
    onDismiss: () -> Unit,
    /** The day it was spent, and the days it can move to. null hides the day. */
    day: LocalDate? = null,
    allowedDays: ClosedRange<LocalDate>? = null,
) {
    var chosenDay by remember { mutableStateOf(day) }
    var nameText by remember { mutableStateOf(name) }
    var amountText by remember { mutableStateOf(amountForEditing(amount)) }
    var chosen by remember { mutableStateOf(category) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nameText, onValueChange = { nameText = it },
                    label = { Text("Name") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { text -> amountText = text.filter { it.isDigit() || it == '.' } },
                    label = { Text("Amount ($currency)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                val shownDay = chosenDay
                if (shownDay != null && allowedDays != null) {
                    DateField("Day", shownDay, allowedDays, onChange = { chosenDay = it })
                }
                if (chosen != null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CATEGORIES.forEach { item ->
                            FilterChip(
                                selected = chosen == item,
                                onClick = { chosen = item },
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
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val newAmount = amountText.toDoubleOrNull()
                if (newAmount == null || newAmount <= 0) {
                    error = "Enter an amount above zero."
                } else {
                    onSave(nameText.trim().ifBlank { name }, newAmount, chosen, chosenDay)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

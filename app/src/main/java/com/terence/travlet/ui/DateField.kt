package com.terence.travlet.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.terence.travlet.data.describeDay
import com.terence.travlet.ui.theme.Ink
import com.terence.travlet.ui.theme.Slate
import java.time.LocalDate
import java.time.ZoneId

/**
 * A button showing a day (Today, Yesterday, or a date) that opens a calendar.
 * Only days in [allowed] can be picked.
 */
@Composable
fun DateField(
    label: String?,
    date: LocalDate,
    allowed: ClosedRange<LocalDate>,
    onChange: (LocalDate) -> Unit,
    textColor: Color = Ink,
    labelColor: Color = Slate,
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        label?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = labelColor) }
        OutlinedButton(
            onClick = {
                val zone = ZoneId.systemDefault()
                DatePickerDialog(
                    context,
                    { _, y, m, d -> onChange(LocalDate.of(y, m + 1, d)) },
                    date.year, date.monthValue - 1, date.dayOfMonth,
                ).apply {
                    datePicker.minDate = allowed.start.atStartOfDay(zone).toInstant().toEpochMilli()
                    datePicker.maxDate = allowed.endInclusive.atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
                }.show()
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = textColor),
        ) { Text(describeDay(date), style = MaterialTheme.typography.bodyLarge) }
    }
}

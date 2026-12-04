package com.terence.travlet.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.terence.travlet.data.BudgetStatus
import com.terence.travlet.data.BudgetSummary
import com.terence.travlet.data.Expense
import com.terence.travlet.data.PhotoStore
import com.terence.travlet.data.Trip
import com.terence.travlet.data.formatMoney
import com.terence.travlet.data.formatPercent
import com.terence.travlet.scan.DetectedPrice
import com.terence.travlet.ui.theme.Ink
import com.terence.travlet.ui.theme.budgetColor
import com.terence.travlet.ui.theme.Line
import com.terence.travlet.ui.theme.Mist
import com.terence.travlet.ui.theme.Ochre
import com.terence.travlet.ui.theme.OchreText
import com.terence.travlet.ui.theme.SageText
import com.terence.travlet.ui.theme.Slate
import com.terence.travlet.ui.theme.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date

/** The trip budget and every saved expense. */
@Composable
fun TripScreen(
    trip: Trip?,
    expenses: List<Expense>,
    summary: BudgetSummary?,
    onEditTrip: () -> Unit,
    onNewTrip: () -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    onUpdateExpense: (Expense) -> Unit,
    onAddExpense: () -> Unit,
    onOpenTrips: () -> Unit,
    onScan: () -> Unit,
    onSpending: () -> Unit,
    /** The trip's currency, so an uploaded receipt is read in the right script. */
    localCurrency: String,
    /** An uploaded receipt had prices on it: show them, as after a scan. */
    onPhotoRead: (prices: List<DetectedPrice>, photoPath: String?) -> Unit,
) {
    val upload = rememberPhotoUpload(localCurrency, onPhotoRead)
    Column(Modifier.fillMaxSize().background(Mist)) {
        Column(Modifier.weight(1f).statusBarsPadding()) {
            if (trip == null || summary == null) {
                NoTripYet(onNewTrip)
            } else {
                TripOverview(trip, expenses, summary, onEditTrip, onNewTrip, onDeleteExpense, onUpdateExpense, onAddExpense, onOpenTrips, upload)
            }
        }
        BottomBar(Tab.Trip, onTrip = {}, onScan = onScan, onSpending = onSpending)
    }
}

@Composable
private fun NoTripYet(onNewTrip: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("No trip yet", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Set a budget for your trip, and Travlet will show how much each price uses and warn you before you overspend.",
            style = MaterialTheme.typography.bodyMedium, color = Slate, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onNewTrip,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink),
            modifier = Modifier.height(52.dp),
        ) { Text("Set up a trip", style = MaterialTheme.typography.bodyLarge) }
    }
}

private val dayFormat = DateTimeFormatter.ofPattern("d MMM")

@Composable
private fun TripOverview(
    trip: Trip,
    expenses: List<Expense>,
    summary: BudgetSummary,
    onEditTrip: () -> Unit,
    onNewTrip: () -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    onUpdateExpense: (Expense) -> Unit,
    onAddExpense: () -> Unit,
    onOpenTrips: () -> Unit,
    upload: PhotoUpload,
) {
    var toDelete by remember { mutableStateOf<Expense?>(null) }
    var toEdit by remember { mutableStateOf<Expense?>(null) }
    val today = LocalDate.now()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(MenuIcon, "All trips", onOpenTrips)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(trip.name, style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "${trip.startDate.format(dayFormat)} to ${trip.endDate.format(dayFormat)}, day ${summary.dayNumber} of ${trip.days}",
                        style = MaterialTheme.typography.bodyMedium, color = Slate,
                    )
                }
                RoundIconButton(EditIcon, "Edit trip", onEditTrip)
            }
        }

        item {
            Panel(Modifier.padding(horizontal = 16.dp)) {
                val (statusText, statusColor, _) = when (summary.status) {
                    BudgetStatus.ON_TRACK -> Triple("On track", SageText, Ink)
                    BudgetStatus.CAREFUL -> Triple("Spending fast", OchreText, Ochre)
                    BudgetStatus.OVER -> Triple("Over budget", OchreText, Ochre)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Text(
                        formatMoney(summary.remaining, trip.homeCurrency, decimals = false),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp),
                        modifier = Modifier.weight(1f),
                    )
                    Text(statusText, style = MaterialTheme.typography.labelLarge, color = statusColor)
                }
                Text(
                    "left of ${formatMoney(trip.budget, trip.homeCurrency, decimals = false)}",
                    style = MaterialTheme.typography.bodyMedium, color = Slate,
                )
                ProgressBar(summary.fractionUsed, budgetColor(summary.fractionUsed))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${formatMoney(summary.spent, trip.homeCurrency)} spent", style = MaterialTheme.typography.labelSmall, color = Slate)
                    Text(formatPercent(summary.fractionUsed), style = MaterialTheme.typography.labelSmall, color = Slate)
                }
                HorizontalDivider(color = Line)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Today", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${formatMoney(summary.spentToday, trip.homeCurrency, decimals = false)} of ${formatMoney(summary.todayAllowance, trip.homeCurrency, decimals = false)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                ProgressBar(summary.fractionToday, budgetColor(summary.fractionToday))
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 24.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Expenses", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { upload.pick() }, enabled = !upload.busy) {
                    Text(if (upload.busy) "Reading…" else "Upload", color = Ink)
                }
                TextButton(onClick = onAddExpense) { Text("Add manually", color = Ink) }
            }
            if (expenses.isEmpty()) {
                Text(
                    "Nothing saved yet. Scan a price, upload a receipt photo, or tap Add manually.",
                    style = MaterialTheme.typography.bodyMedium, color = Slate,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            } else {
                Text(
                    "Tap an expense to edit it.",
                    style = MaterialTheme.typography.labelSmall, color = Slate,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }

        // Grouped by day, newest first
        expenses.groupBy { it.date() }.toSortedMap(compareByDescending { it }).forEach { (day, list) ->
            item {
                Text(
                    if (day == today) "Today" else day.format(dayFormat),
                    style = MaterialTheme.typography.labelSmall, color = Slate,
                    modifier = Modifier.padding(start = 24.dp, top = 12.dp),
                )
            }
            items(list, key = { it.id }) { e -> ExpenseRow(e, trip.homeCurrency, onEdit = { toEdit = e }, onDelete = { toDelete = e }) }
        }

        item {
            TextButton(onClick = onNewTrip, modifier = Modifier.padding(start = 12.dp, top = 16.dp)) {
                Text("Start a new trip", color = Slate)
            }
        }
    }

    toEdit?.let { e ->
        EditExpenseDialog(
            title = "Edit expense",
            name = e.label,
            amount = e.originalAmount,
            currency = e.originalCurrency,
            category = e.category,
            day = e.date(),
            allowedDays = trip.loggableDays(LocalDate.now()).let { it.start..maxOf(it.endInclusive, e.date()) },
            onSave = { name, amount, category, day ->
                // Keep the exchange rate from the day it was saved: the converted amount scales with the new one.
                val rate = if (e.originalAmount > 0) e.homeAmount / e.originalAmount else 1.0
                val edited = e.copy(label = name, originalAmount = amount, homeAmount = amount * rate, category = category ?: e.category)
                onUpdateExpense(if (day != null) edited.movedTo(day) else edited)
                toEdit = null
            },
            onDismiss = { toEdit = null },
        )
    }

    toDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete this expense?") },
            text = { Text("${e.label}, ${formatMoney(e.homeAmount, trip.homeCurrency)}") },
            confirmButton = { TextButton(onClick = { onDeleteExpense(e); toDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ExpenseRow(e: Expense, home: String, onEdit: () -> Unit, onDelete: () -> Unit) {
    val time = remember(e.time) { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(e.time)) }
    var enlarged by remember { mutableStateOf(false) }
    if (enlarged && e.photoPath != null) PhotoViewer(e.photoPath, onClose = { enlarged = false })
    Column(Modifier.padding(horizontal = 24.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onEdit).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Thumbnail(e.photoPath, e.category, onClick = { enlarged = true })
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(e.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                Text(
                    "${e.category}, $time, ${formatMoney(e.originalAmount, e.originalCurrency)}",
                    style = MaterialTheme.typography.labelSmall, color = Slate,
                )
            }
            Text(formatMoney(e.homeAmount, home), style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = onDelete) { Icon(TrashIcon, contentDescription = "Delete ${e.label}", tint = Slate) }
        }
        HorizontalDivider(color = Line)
    }
}

/**
 * Small photo of the scan, loaded in the background. Tap it to see it full screen.
 * Expenses with no photo (typed in by hand) show their category's icon instead.
 */
@Composable
private fun Thumbnail(path: String?, category: String, onClick: () -> Unit) {
    val bitmap by produceState<Bitmap?>(null, path) {
        value = path?.let { withContext(Dispatchers.IO) { runCatching { PhotoStore.thumbnail(it, 128) }.getOrNull() } }
    }
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Track)
            .then(if (path != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val photo = bitmap
        if (photo != null) {
            Image(photo.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else if (path == null) {
            Icon(categoryIcon(category), contentDescription = category, tint = Slate, modifier = Modifier.size(22.dp))
        }
    }
}

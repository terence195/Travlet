package com.terence.travlet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.terence.travlet.data.Trip
import com.terence.travlet.data.formatMoney
import com.terence.travlet.ui.theme.Ink
import com.terence.travlet.ui.theme.budgetColor
import com.terence.travlet.ui.theme.Mist
import com.terence.travlet.ui.theme.Slate
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val drawerDate = DateTimeFormatter.ofPattern("d MMM yyyy")

/**
 * The side panel that lists every trip, newest first.
 * Tap a trip to switch to it; its expenses, budget and charts are kept.
 */
@Composable
fun TripsDrawer(
    trips: List<Trip>,
    spentByTrip: Map<Long, Double>,
    currentTripId: Long?,
    userName: String,
    onSelect: (Trip) -> Unit,
    onNewTrip: () -> Unit,
    onOpenSettings: () -> Unit,
    onDelete: (Trip) -> Unit,
) {
    val today = LocalDate.now()
    // The trip waiting for delete confirmation, or null when no dialog is showing.
    var toDelete by remember { mutableStateOf<Trip?>(null) }
    Column(Modifier.fillMaxHeight().padding(horizontal = 12.dp, vertical = 16.dp)) {
        Row(Modifier.padding(start = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (userName.isBlank()) "Trips" else "${userName.trim()}'s trips",
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            RoundIconButton(ProfileIcon, "Profile and settings", onOpenSettings, container = Mist)
        }

        if (trips.isEmpty()) {
            Text(
                "No trips yet. Create one to start tracking a budget.",
                style = MaterialTheme.typography.bodyMedium, color = Slate,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }

        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            items(trips, key = { it.id }) { trip ->
                val spent = spentByTrip[trip.id] ?: 0.0
                val selected = trip.id == currentTripId
                val whenText = when {
                    trip.endDate.isBefore(today) -> "Ended ${trip.endDate.format(drawerDate)}"
                    trip.startDate.isAfter(today) -> "Starts ${trip.startDate.format(drawerDate)}"
                    else -> "On now, until ${trip.endDate.format(drawerDate)}"
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) Mist else Color.Transparent)
                        .clickable { onSelect(trip) }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(trip.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1)
                        if (selected) Text("Open", style = MaterialTheme.typography.labelSmall, color = Slate)
                        IconButton(onClick = { toDelete = trip }, modifier = Modifier.size(40.dp)) {
                            Icon(TrashIcon, contentDescription = "Delete ${trip.name}", tint = Slate, modifier = Modifier.size(20.dp))
                        }
                    }
                    Text(whenText, style = MaterialTheme.typography.labelSmall, color = Slate)
                    ProgressBar(
                        fraction = if (trip.budget > 0) spent / trip.budget else 0.0,
                        color = budgetColor(if (trip.budget > 0) spent / trip.budget else 0.0),
                        height = 6.dp,
                    )
                    Text(
                        "${formatMoney(spent, trip.homeCurrency, decimals = false)} of ${formatMoney(trip.budget, trip.homeCurrency, decimals = false)}",
                        style = MaterialTheme.typography.labelSmall, color = Slate,
                    )
                }
            }
        }

        Button(
            onClick = onNewTrip,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ink),
        ) { Text("New trip", style = MaterialTheme.typography.bodyLarge) }
    }

    toDelete?.let { trip ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete ${trip.name}?") },
            text = { Text("This deletes the trip and all of its expenses. It can't be undone.") },
            confirmButton = { TextButton(onClick = { onDelete(trip); toDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
}

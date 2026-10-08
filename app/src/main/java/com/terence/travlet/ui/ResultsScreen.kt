package com.terence.travlet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.terence.travlet.data.ExchangeRates
import com.terence.travlet.data.HOME_CURRENCY
import com.terence.travlet.data.formatMoney
import com.terence.travlet.scan.DetectedPrice
import com.terence.travlet.ui.theme.Ink
import com.terence.travlet.ui.theme.InkSoft
import com.terence.travlet.ui.theme.Line
import com.terence.travlet.ui.theme.Mist
import com.terence.travlet.ui.theme.Paper
import com.terence.travlet.ui.theme.Slate

val categories = listOf("Food", "Transport", "Shopping", "Other")

/** Screen 2: the prices that were found, converted into the home currency. */
@Composable
fun ResultsScreen(
    prices: List<DetectedPrice>,
    localCurrency: String,
    onBack: () -> Unit,
    onSave: (DetectedPrice, Double, String) -> Unit,
) {
    // Each price uses its own currency if the text showed one (¥, €…), else the trip's.
    val sources = remember(prices, localCurrency) {
        prices.map { it.price.currency ?: localCurrency }.distinct()
    }
    var rates by remember { mutableStateOf<Map<String, Double>>(emptyMap()) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(0) }

    LaunchedEffect(sources, attempt) {
        failed = false
        try {
            rates = sources.associateWith { ExchangeRates.rate(it, HOME_CURRENCY) }
        } catch (e: Exception) {
            failed = true
        }
    }

    Column(Modifier.fillMaxSize().background(Mist).statusBarsPadding()) {
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp),
                colors = IconButtonDefaults.iconButtonColors(containerColor = Paper, contentColor = Ink),
            ) { Icon(BackIcon, contentDescription = "Back to camera") }
            Column(Modifier.padding(start = 14.dp)) {
                Text(
                    if (prices.size == 1) "1 price found" else "${prices.size} prices found",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text("Tap one to log it", style = MaterialTheme.typography.bodyMedium, color = Slate)
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .background(Paper, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
        ) {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 8.dp)) {
                itemsIndexed(prices) { index, item ->
                    val source = item.price.currency ?: localCurrency
                    val converted = rates[source]?.let { item.price.amount * it }
                    if (index == selected) {
                        SelectedPrice(item, source, converted, onSave)
                    } else {
                        PriceRow(item, source, converted, onClick = { selected = index })
                    }
                }
            }

            if (failed) {
                Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Couldn't get exchange rates. Check your internet connection.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Slate,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = { attempt++ }) { Text("Try again") }
                }
            } else {
                rates[localCurrency]?.let { r ->
                    Text(
                        "1 $localCurrency = ${"%.4f".format(r)} $HOME_CURRENCY",
                        style = MaterialTheme.typography.labelSmall,
                        color = Slate,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PriceRow(item: DetectedPrice, source: String, converted: Double?, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(item.label, style = MaterialTheme.typography.bodyLarge)
                Text(formatMoney(item.price.amount, source), style = MaterialTheme.typography.bodyMedium, color = Slate)
            }
            Text(
                converted?.let { formatMoney(it, HOME_CURRENCY) } ?: "…",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        HorizontalDivider(color = Line)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedPrice(
    item: DetectedPrice,
    source: String,
    converted: Double?,
    onSave: (DetectedPrice, Double, String) -> Unit,
) {
    var category by remember(item) { mutableStateOf(categories.first()) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .background(Ink, RoundedCornerShape(20.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column {
            Text(
                "${item.label}, ${formatMoney(item.price.amount, source)}",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSoft,
            )
            Text(
                converted?.let { formatMoney(it, HOME_CURRENCY) } ?: "Converting…",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
            )
        }

        // Week 5: add the budget bar here ("Uses 24% of what is left today").

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { name ->
                FilterChip(
                    selected = category == name,
                    onClick = { category = name },
                    label = { Text(name) },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.Transparent,
                        labelColor = Color.White,
                        selectedContainerColor = Color.White,
                        selectedLabelColor = Ink,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = category == name,
                        borderColor = Color(0x59FFFFFF),
                        selectedBorderColor = Color.White,
                    ),
                )
            }
        }

        Button(
            onClick = { converted?.let { onSave(item, it, category) } },
            enabled = converted != null,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Ink),
        ) { Text("Save expense", style = MaterialTheme.typography.bodyLarge) }
    }
}

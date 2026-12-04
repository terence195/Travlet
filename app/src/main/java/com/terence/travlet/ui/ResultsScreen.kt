package com.terence.travlet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import com.terence.travlet.data.Budget
import com.terence.travlet.data.BudgetSummary
import com.terence.travlet.data.CATEGORIES
import com.terence.travlet.data.ExchangeRates
import com.terence.travlet.data.PriceParser
import com.terence.travlet.data.RateResult
import com.terence.travlet.data.TravletDatabase
import com.terence.travlet.data.expenseTimeOn
import com.terence.travlet.data.formatMoney
import com.terence.travlet.data.formatPercent
import com.terence.travlet.scan.DetectedPrice
import com.terence.travlet.scan.LabelTranslator
import com.terence.travlet.ui.theme.BarMuted
import com.terence.travlet.ui.theme.Ink
import com.terence.travlet.ui.theme.InkSoft
import com.terence.travlet.ui.theme.Line
import com.terence.travlet.ui.theme.Mist
import com.terence.travlet.ui.theme.Ochre
import com.terence.travlet.ui.theme.Paper
import com.terence.travlet.ui.theme.Slate
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date

/** The prices that were found, converted into the home currency. */
@Composable
fun ResultsScreen(
    prices: List<DetectedPrice>,
    localCurrency: String,
    homeCurrency: String,
    summary: BudgetSummary?,
    db: TravletDatabase,
    /** Days the receipt can be logged on, or null with no trip yet. */
    allowedDays: ClosedRange<LocalDate>?,
    onBack: () -> Unit,
    onSave: (item: DetectedPrice, sourceCurrency: String, homeAmount: Double, category: String, time: Long) -> Unit,
) {
    // The day this receipt is from: today unless the user picks an earlier trip day.
    var day by remember {
        mutableStateOf(allowedDays?.let { LocalDate.now().coerceIn(it.start, it.endInclusive) } ?: LocalDate.now())
    }
    // Each price uses the currency its sign shows, else the trip's currency.
    // The scanned prices, kept in a list of our own so one can be corrected before saving.
    var items by remember(prices) { mutableStateOf(prices) }
    /** Position of the price being corrected, or null when the pop-up is closed. */
    var editing by remember { mutableStateOf<Int?>(null) }
    /** Suggested English names: position -> translation. Only used if you tap Use. */
    var translations by remember(prices) { mutableStateOf<Map<Int, String>>(emptyMap()) }

    // Translate item names into English in the background, as a suggestion only.
    // The scanned name is kept unless you choose the translation, because a misread
    // name translates into nonsense.
    LaunchedEffect(prices, localCurrency) {
        prices.forEachIndexed { i, p ->
            if (p.isTotal || p.label.startsWith("Price")) return@forEachIndexed
            val english = runCatching { LabelTranslator.toEnglish(p.label, localCurrency) }.getOrNull()
                ?: return@forEachIndexed
            translations = translations + (i to english)
        }
    }
    val sources = remember(items, localCurrency) { items.map { PriceParser.sourceCurrency(it.price, localCurrency) }.distinct() }
    var rates by remember { mutableStateOf<Map<String, RateResult>>(emptyMap()) }
    var failed by remember { mutableStateOf<List<String>>(emptyList()) }
    var attempt by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(0) }

    LaunchedEffect(sources, homeCurrency, attempt) {
        val found = mutableMapOf<String, RateResult>()
        val missing = mutableListOf<String>()
        for (code in sources) {
            try {
                found[code] = ExchangeRates.rate(code, homeCurrency, db)
            } catch (e: Exception) {
                missing += code
            }
        }
        rates = found
        failed = missing
    }

    Column(Modifier.fillMaxSize().background(Mist).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(BackIcon, "Back to camera", onBack)
            Column(Modifier.padding(start = 14.dp)) {
                Text(
                    if (prices.size == 1) "1 price found" else "${prices.size} prices found",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text("Tap one to log it", style = MaterialTheme.typography.bodyMedium, color = Slate)
            }
            Spacer(Modifier.weight(1f))
            if (allowedDays != null) DateField(null, day, allowedDays, onChange = { day = it })
        }

        Column(
            Modifier
                .fillMaxSize()
                .background(Paper, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
        ) {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 8.dp)) {
                itemsIndexed(items) { index, item ->
                    val source = PriceParser.sourceCurrency(item.price, localCurrency)
                    val converted = rates[source]?.let { item.price.amount * it.rate }
                    if (index == selected) {
                        SelectedPrice(
                            item, source, homeCurrency, converted, summary,
                            translation = translations[index]?.takeIf { it != item.label },
                            onUseTranslation = { english ->
                                items = items.toMutableList().also { it[index] = it[index].copy(label = english) }
                            },
                            onEdit = { editing = index },
                        ) { category ->
                            converted?.let { onSave(item, source, it, category, expenseTimeOn(day)) }
                        }
                    } else {
                        PriceRow(item, translations[index]?.takeIf { it != item.label }, source, homeCurrency, converted, summary, onClick = { selected = index })
                    }
                }
            }
            RateNote(localCurrency, homeCurrency, rates, failed, onRetry = { attempt++ })
        }
    }

    val index = editing
    val item = index?.let { items.getOrNull(it) }
    if (index != null && item != null) {
        EditExpenseDialog(
            title = "Fix this price",
            name = item.label,
            amount = item.price.amount,
            currency = PriceParser.sourceCurrency(item.price, localCurrency),
            category = null,
            onSave = { name, amount, _, _ ->
                items = items.toMutableList().also {
                    it[index] = item.copy(label = name, price = item.price.copy(amount = amount))
                }
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun RateNote(local: String, home: String, rates: Map<String, RateResult>, failed: List<String>, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (failed.isNotEmpty()) {
            Text(
                "No exchange rate for ${failed.joinToString()} yet. Connect to the internet once to download it.",
                style = MaterialTheme.typography.labelSmall, color = Slate, textAlign = TextAlign.Center,
            )
            TextButton(onClick = onRetry) { Text("Try again") }
        }
        rates[local]?.let { r ->
            val note = "1 $local = ${"%.4f".format(r.rate)} $home"
            val text = if (r.fromCache) {
                "$note (offline, rate from ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(r.fetchedAt))})"
            } else note
            Text(text, style = MaterialTheme.typography.labelSmall, color = Slate, textAlign = TextAlign.Center)
        }
    }
}

/** "20% of today" for list rows, or null with no trip. */
private fun shareLabel(converted: Double?, summary: BudgetSummary?): String? {
    if (converted == null || summary == null) return null
    val share = Budget.shareOfToday(converted, summary) ?: return "Over today's budget"
    return "${formatPercent(share)} of today"
}

@Composable
private fun PriceRow(
    item: DetectedPrice,
    /** Suggested English name, shown under the scanned one. */
    translation: String?,
    source: String,
    home: String,
    converted: Double?,
    summary: BudgetSummary?,
    onClick: () -> Unit,
) {
    Column(Modifier.clickable(onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(item.label, style = MaterialTheme.typography.bodyLarge)
                translation?.let { Text("English: $it", style = MaterialTheme.typography.labelSmall, color = Slate) }
                Text(formatMoney(item.price.amount, source), style = MaterialTheme.typography.bodyMedium, color = Slate)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(converted?.let { formatMoney(it, home) } ?: "…", style = MaterialTheme.typography.titleMedium)
                shareLabel(converted, summary)?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = Slate)
                }
            }
        }
        HorizontalDivider(color = Line)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedPrice(
    item: DetectedPrice,
    source: String,
    home: String,
    converted: Double?,
    summary: BudgetSummary?,
    translation: String?,
    onUseTranslation: (String) -> Unit,
    onEdit: () -> Unit,
    onSave: (category: String) -> Unit,
) {
    var category by remember(item.price.raw) { mutableStateOf(CATEGORIES.first()) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .background(Ink, RoundedCornerShape(20.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${item.label}, ${formatMoney(item.price.amount, source)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onEdit) { Text("Edit", color = Color.White) }
            }
            translation?.let { english ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("English: $english", style = MaterialTheme.typography.bodyMedium, color = InkSoft, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onUseTranslation(english) }) { Text("Use", color = Color.White) }
                }
            }
            Text(
                converted?.let { formatMoney(it, home) } ?: "Converting…",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
            )
        }

        if (summary != null && converted != null) BudgetImpact(converted, home, summary)

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CATEGORIES.forEach { name ->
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
            onClick = { onSave(category) },
            enabled = converted != null,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Ink),
        ) { Text("Save expense", style = MaterialTheme.typography.bodyLarge) }
    }
}

/** Two-part bar: already spent today (muted) and this price (white), plus a sentence. */
@Composable
private fun BudgetImpact(price: Double, home: String, summary: BudgetSummary) {
    val allowance = summary.todayAllowance
    val spentPart = if (allowance > 0) (summary.spentToday / allowance).coerceIn(0.0, 1.0) else 1.0
    val pricePart = if (allowance > 0) (price / allowance).coerceIn(0.0, 1.0 - spentPart) else 0.0
    val share = Budget.shareOfToday(price, summary)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().height(8.dp).background(Color(0x29FFFFFF), RoundedCornerShape(4.dp))) {
            if (spentPart > 0) Row(Modifier.weight(spentPart.toFloat()).height(8.dp).background(BarMuted)) {}
            if (pricePart > 0) Row(Modifier.weight(pricePart.toFloat()).height(8.dp).background(Color.White)) {}
            val rest = 1.0 - spentPart - pricePart
            if (rest > 0) Row(Modifier.weight(rest.toFloat()).height(8.dp)) {}
        }
        Text(
            if (share != null) {
                "Uses ${formatPercent(share)} of what is left today (${formatMoney(summary.remainingToday, home)})"
            } else {
                "You've already used today's budget"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (share == null || share > 1.0) Ochre else InkSoft,
        )
    }
}

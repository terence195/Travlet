package com.terence.travlet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.terence.travlet.data.ExchangeRates
import com.terence.travlet.ui.theme.Ink
import com.terence.travlet.ui.theme.Mist
import com.terence.travlet.ui.theme.Slate

/**
 * Profile and settings, opened from the top of the trips side panel.
 * Every change is saved straight away.
 */
@Composable
fun SettingsScreen(
    userName: String,
    onUserNameChange: (String) -> Unit,
    defaultHomeCurrency: String,
    onDefaultHomeCurrencyChange: (String) -> Unit,
    budgetAlerts: Boolean,
    onBudgetAlertsChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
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
            RoundIconButton(BackIcon, "Back", onBack)
            Text("Settings", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 14.dp))
        }

        Panel {
            SectionTitle("Profile")
            OutlinedTextField(
                value = userName, onValueChange = onUserNameChange,
                label = { Text("Your name") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Panel {
            SectionTitle("Currencies")
            CurrencyField("Your currency (used for new trips)", defaultHomeCurrency, onDefaultHomeCurrencyChange, ExchangeRates.supported)
            Text(
                "The currency prices are in is set for each trip, under Edit trip.",
                style = MaterialTheme.typography.labelSmall, color = Slate,
            )
        }

        Panel {
            SectionTitle("Notifications")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Budget alerts", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Tell me when a trip reaches 80% and 100% of its budget",
                        style = MaterialTheme.typography.labelSmall, color = Slate,
                    )
                }
                Switch(
                    checked = budgetAlerts,
                    onCheckedChange = onBudgetAlertsChange,
                    colors = SwitchDefaults.colors(checkedTrackColor = Ink),
                )
            }
        }

        Text("Travlet 1.0", style = MaterialTheme.typography.labelSmall, color = Slate, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
}

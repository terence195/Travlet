package com.terence.travlet

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.terence.travlet.scan.DetectedPrice
import com.terence.travlet.ui.Expense
import com.terence.travlet.ui.ResultsScreen
import com.terence.travlet.ui.ScanScreen
import com.terence.travlet.ui.SpendingScreen
import com.terence.travlet.ui.TripScreen
import com.terence.travlet.ui.theme.TravletTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { TravletTheme { TravletApp() } }
    }
}

private enum class Screen { Scan, Results, Trip, Spending }

/** Holds the app's state and switches between the four screens. */
@Composable
fun TravletApp() {
    val context = LocalContext.current
    var screen by remember { mutableStateOf(Screen.Scan) }
    var localCurrency by remember { mutableStateOf("JPY") }
    var found by remember { mutableStateOf<List<DetectedPrice>>(emptyList()) }
    val expenses = remember { mutableStateListOf<Expense>() }

    BackHandler(enabled = screen != Screen.Scan) { screen = Screen.Scan }

    when (screen) {
        Screen.Scan -> ScanScreen(
            localCurrency = localCurrency,
            onLocalCurrencyChange = { localCurrency = it },
            onPricesFound = { found = it; screen = Screen.Results },
            onOpenTrip = { screen = Screen.Trip },
            onOpenSpending = { screen = Screen.Spending },
        )

        Screen.Results -> ResultsScreen(
            prices = found,
            localCurrency = localCurrency,
            onBack = { screen = Screen.Scan },
            onSave = { item, homeAmount, category ->
                expenses += Expense(
                    label = item.label,
                    originalAmount = item.price.amount,
                    originalCurrency = item.price.currency ?: localCurrency,
                    homeAmount = homeAmount,
                    category = category,
                )
                Toast.makeText(context, "Expense saved", Toast.LENGTH_SHORT).show()
                screen = Screen.Trip
            },
        )

        Screen.Trip -> TripScreen(expenses = expenses, onBack = { screen = Screen.Scan })
        Screen.Spending -> SpendingScreen(onBack = { screen = Screen.Scan })
    }
}

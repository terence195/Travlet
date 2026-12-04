package com.terence.travlet

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.terence.travlet.data.Expense
import com.terence.travlet.notify.BudgetNotifier
import com.terence.travlet.scan.DetectedPrice
import com.terence.travlet.ui.LaunchScreen
import com.terence.travlet.ui.ManualExpenseScreen
import com.terence.travlet.ui.ResultsScreen
import com.terence.travlet.ui.ScanScreen
import com.terence.travlet.ui.SettingsScreen
import com.terence.travlet.ui.SpendingScreen
import com.terence.travlet.ui.TripEditorScreen
import com.terence.travlet.ui.TripScreen
import com.terence.travlet.ui.TripsDrawer
import com.terence.travlet.ui.theme.Mist
import com.terence.travlet.ui.theme.Paper
import com.terence.travlet.ui.theme.TravletTheme
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        BudgetNotifier.createChannel(this)
        setContent { TravletTheme { TravletApp() } }
    }
}

private enum class Screen { Scan, Results, Trip, EditTrip, NewTrip, Spending, AddExpense, Settings }

/** Switches between the screens and passes them the shared [AppState]. */
@Composable
fun TravletApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val app = remember { AppState(context) }
    var screen by remember { mutableStateOf(Screen.Scan) }
    var found by remember { mutableStateOf<List<DetectedPrice>>(emptyList()) }
    var photoPath by remember { mutableStateOf<String?>(null) }
    /** Where to go after a trip is saved (back to the results if saving needed a trip first). */
    var afterTripSaved by remember { mutableStateOf(Screen.Trip) }

    // Android 13+ asks before an app may show notifications (used for budget warnings).
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    // The logo is shown for a moment when the app opens.
    var showLaunch by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(1000)
        showLaunch = false
    }

    LaunchedEffect(Unit) {
        app.load()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !BudgetNotifier.canNotify(context)) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** The screen Settings was opened from, to go back to. */
    var beforeSettings by remember { mutableStateOf(Screen.Scan) }

    BackHandler(enabled = screen != Screen.Scan) {
        screen = when (screen) {
            Screen.EditTrip, Screen.NewTrip, Screen.AddExpense -> Screen.Trip
            Screen.Settings -> beforeSettings
            else -> Screen.Scan
        }
    }

    // The side panel listing every trip.
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    fun openTrips() { scope.launch { drawerState.open() } }
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        // Swiping it open only works on the three main screens.
        gesturesEnabled = drawerState.isOpen || screen == Screen.Scan || screen == Screen.Trip || screen == Screen.Spending,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = Paper) {
                TripsDrawer(
                    trips = app.trips,
                    spentByTrip = app.spentByTrip,
                    currentTripId = app.trip?.id,
                    userName = app.userName,
                    onDelete = { trip -> scope.launch { app.deleteTrip(trip.id) } },
                    onOpenSettings = {
                        scope.launch { drawerState.close() }
                        if (screen != Screen.Settings) beforeSettings = screen
                        screen = Screen.Settings
                    },
                    onSelect = { picked ->
                        scope.launch {
                            app.selectTrip(picked.id)
                            drawerState.close()
                            screen = Screen.Trip
                        }
                    },
                    onNewTrip = {
                        scope.launch { drawerState.close() }
                        afterTripSaved = Screen.Trip
                        screen = Screen.NewTrip
                    },
                )
            }
        },
    ) {
        Box(Modifier.fillMaxSize().background(Mist)) {
            when (screen) {
                Screen.Scan -> ScanScreen(
                    localCurrency = app.localCurrency,
                    onPricesFound = { prices, photo -> found = prices; photoPath = photo; screen = Screen.Results },
                    onOpenTrip = { screen = Screen.Trip },
                    onOpenTrips = { openTrips() },
                    onAddManually = {
                        if (app.trip == null) {
                            Toast.makeText(context, "Set up a trip first", Toast.LENGTH_SHORT).show()
                            afterTripSaved = Screen.AddExpense
                            screen = Screen.NewTrip
                        } else {
                            screen = Screen.AddExpense
                        }
                    },
                )

                Screen.Results -> ResultsScreen(
                    prices = found,
                    localCurrency = app.localCurrency,
                    homeCurrency = app.homeCurrency,
                    summary = app.summary(),
                    db = app.db,
                    allowedDays = app.trip?.loggableDays(LocalDate.now()),
                    onBack = { screen = Screen.Scan },
                    onSave = { item, source, homeAmount, category, time ->
                        val trip = app.trip
                        if (trip == null) {
                            Toast.makeText(context, "Set up a trip first, then save again", Toast.LENGTH_SHORT).show()
                            afterTripSaved = Screen.Results
                            screen = Screen.NewTrip
                        } else {
                            scope.launch {
                                app.addExpense(
                                    Expense(
                                        tripId = trip.id,
                                        label = item.label,
                                        originalAmount = item.price.amount,
                                        originalCurrency = source,
                                        homeAmount = homeAmount,
                                        category = category,
                                        time = time,
                                        photoPath = photoPath,
                                    )
                                )
                                Toast.makeText(context, "Expense saved", Toast.LENGTH_SHORT).show()
                                screen = Screen.Trip
                            }
                        }
                    },
                )

                Screen.Trip -> TripScreen(
                    trip = app.trip,
                    expenses = app.expenses,
                    summary = app.summary(),
                    onEditTrip = { afterTripSaved = Screen.Trip; screen = Screen.EditTrip },
                    onNewTrip = { afterTripSaved = Screen.Trip; screen = Screen.NewTrip },
                    onDeleteExpense = { e -> scope.launch { app.deleteExpense(e) } },
                    onUpdateExpense = { e -> scope.launch { app.updateExpense(e) } },
                    onAddExpense = { screen = Screen.AddExpense },
                    onOpenTrips = { openTrips() },
                    onScan = { screen = Screen.Scan },
                    onSpending = { screen = Screen.Spending },
                    localCurrency = app.localCurrency,
                    onPhotoRead = { prices, photo -> found = prices; photoPath = photo; screen = Screen.Results },
                )

                Screen.EditTrip, Screen.NewTrip -> TripEditorScreen(
                    existing = if (screen == Screen.EditTrip) app.trip else null,
                    onSave = { trip -> scope.launch { app.saveTrip(trip); screen = afterTripSaved } },
                    onCancel = { screen = Screen.Trip },
                    defaultHomeCurrency = app.defaultHomeCurrency,
                )

                Screen.Settings -> SettingsScreen(
                    userName = app.userName,
                    onUserNameChange = { app.updateUserName(it) },
                    defaultHomeCurrency = app.defaultHomeCurrency,
                    onDefaultHomeCurrencyChange = { app.updateDefaultHomeCurrency(it) },
                    budgetAlerts = app.budgetAlerts,
                    onBudgetAlertsChange = { app.updateBudgetAlerts(it) },
                    onBack = { screen = beforeSettings },
                )

                Screen.AddExpense -> ManualExpenseScreen(
                    localCurrency = app.localCurrency,
                    homeCurrency = app.homeCurrency,
                    summary = app.summary(),
                    db = app.db,
                    allowedDays = app.trip?.loggableDays(LocalDate.now()) ?: LocalDate.now()..LocalDate.now(),
                    onSave = { label, amount, currency, homeAmount, category, time ->
                        val trip = app.trip
                        if (trip != null) {
                            scope.launch {
                                app.addExpense(
                                    Expense(
                                        tripId = trip.id,
                                        label = label,
                                        originalAmount = amount,
                                        originalCurrency = currency,
                                        homeAmount = homeAmount,
                                        category = category,
                                        time = time,
                                    )
                                )
                                Toast.makeText(context, "Expense saved", Toast.LENGTH_SHORT).show()
                                screen = Screen.Trip
                            }
                        }
                    },
                    onCancel = { screen = Screen.Trip },
                )

                Screen.Spending -> SpendingScreen(
                    trip = app.trip,
                    expenses = app.expenses,
                    onTrip = { screen = Screen.Trip },
                    onScan = { screen = Screen.Scan },
                )
            }
        }
    }

    // Drawn last, so it covers the camera until it disappears.
    if (showLaunch) LaunchScreen()
}

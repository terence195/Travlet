package com.terence.travlet

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.terence.travlet.data.Budget
import com.terence.travlet.data.BudgetSummary
import com.terence.travlet.data.DEFAULT_HOME_CURRENCY
import com.terence.travlet.data.DEFAULT_LOCAL_CURRENCY
import com.terence.travlet.data.Expense
import com.terence.travlet.data.PhotoStore
import com.terence.travlet.data.TravletDatabase
import com.terence.travlet.data.Trip
import com.terence.travlet.notify.BudgetNotifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * The app's shared data: the current trip and its expenses.
 * Screens read these values; changes go through the functions below,
 * which save to the database and then refresh, so every screen updates.
 */
class AppState(context: Context) {

    private val appContext = context.applicationContext
    val db = TravletDatabase(appContext)

    var trip by mutableStateOf<Trip?>(null)
        private set
    var expenses by mutableStateOf<List<Expense>>(emptyList())
        private set
    var loaded by mutableStateOf(false)
        private set

    /** Every trip, newest first, and how much was spent on each (for the trips side panel). */
    var trips by mutableStateOf<List<Trip>>(emptyList())
        private set
    var spentByTrip by mutableStateOf<Map<Long, Double>>(emptyMap())
        private set

    // Remembers which trip is open, so the app reopens on the same one.
    private val prefs = appContext.getSharedPreferences("travlet", Context.MODE_PRIVATE)

    // Profile and settings (changed on the Settings screen).
    var userName by mutableStateOf(prefs.getString("user_name", "") ?: "")
        private set
    var defaultHomeCurrency by mutableStateOf(prefs.getString("default_home_currency", null) ?: DEFAULT_HOME_CURRENCY)
        private set
    var budgetAlerts by mutableStateOf(prefs.getBoolean("budget_alerts", true))
        private set

    fun updateUserName(name: String) {
        userName = name
        prefs.edit().putString("user_name", name).apply()
    }

    fun updateDefaultHomeCurrency(code: String) {
        defaultHomeCurrency = code
        prefs.edit().putString("default_home_currency", code).apply()
    }

    fun updateBudgetAlerts(on: Boolean) {
        budgetAlerts = on
        prefs.edit().putBoolean("budget_alerts", on).apply()
    }

    /** Currency of prices being scanned. Follows the trip, or a default before the first trip. */
    var localCurrency by mutableStateOf(DEFAULT_LOCAL_CURRENCY)
        private set

    val homeCurrency: String get() = trip?.homeCurrency ?: defaultHomeCurrency

    fun summary(today: LocalDate = LocalDate.now()): BudgetSummary? =
        trip?.let { Budget.summarize(it, expenses, today) }

    suspend fun load() {
        val (t, list) = withContext(Dispatchers.IO) {
            // The trip picked last time, or the newest one if none was picked.
            val t = db.trip(prefs.getLong("open_trip", -1)) ?: db.currentTrip()
            t to (t?.let { db.expensesFor(it.id) } ?: emptyList())
        }
        val (all, totals) = withContext(Dispatchers.IO) { db.allTrips() to db.spentByTrip() }
        trip = t
        expenses = list
        trips = all
        spentByTrip = totals
        t?.let { localCurrency = it.localCurrency }
        loaded = true
    }

    /** Saves a trip and opens it (a newly created trip becomes the open one). */
    suspend fun saveTrip(newTrip: Trip) {
        val id = withContext(Dispatchers.IO) { db.saveTrip(newTrip) }
        selectTrip(id)
    }

    /** Deletes a trip, its expenses and their saved photos. If it was the open trip, the newest one opens. */
    suspend fun deleteTrip(id: Long) {
        withContext(Dispatchers.IO) {
            db.expensesFor(id).forEach { PhotoStore.delete(it.photoPath) }
            db.deleteTrip(id)
        }
        if (prefs.getLong("open_trip", -1) == id) prefs.edit().remove("open_trip").apply()
        load()
    }

    /** Switches to another trip, e.g. an old one picked in the side panel. */
    suspend fun selectTrip(id: Long) {
        prefs.edit().putLong("open_trip", id).apply()
        load()
    }

    suspend fun changeLocalCurrency(code: String) {
        localCurrency = code
        trip?.let { if (it.localCurrency != code) saveTrip(it.copy(localCurrency = code)) }
    }

    /** Saves an expense, then sends any budget warning it triggers (80% / 100%). */
    suspend fun addExpense(expense: Expense) {
        val current = trip ?: return
        withContext(Dispatchers.IO) { db.addExpense(expense.copy(tripId = current.id)) }

        val spentAfter = expenses.sumOf { it.homeAmount } + expense.homeAmount
        val warnings = Budget.newWarnings(current, spentAfter)
        if (warnings.isNotEmpty() && budgetAlerts) {
            BudgetNotifier.warn(appContext, current, warnings.max(), spentAfter)
            withContext(Dispatchers.IO) {
                db.saveTrip(current.copy(
                    notified80 = current.notified80 || 80 in warnings,
                    notified100 = current.notified100 || 100 in warnings,
                ))
            }
        }
        load()
    }

    suspend fun updateExpense(expense: Expense) {
        withContext(Dispatchers.IO) { db.updateExpense(expense) }
        load()
    }

    suspend fun deleteExpense(expense: Expense) {
        withContext(Dispatchers.IO) {
            db.deleteExpense(expense.id)
            PhotoStore.delete(expense.photoPath)
        }
        load()
    }
}

package com.terence.travlet.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate

/**
 * The app's SQLite database, stored on the phone.
 *
 * Three tables:
 *  - trips:    name, currencies, budget, dates, which warnings were sent
 *  - expenses: each saved price, already converted to the home currency
 *  - rates:    the last exchange rate fetched for each currency pair, for offline use
 *
 * Call these functions from a background thread (Dispatchers.IO).
 */
class TravletDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "travlet.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE trips (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                home_currency TEXT NOT NULL,
                local_currency TEXT NOT NULL,
                budget REAL NOT NULL,
                start_day INTEGER NOT NULL,
                days INTEGER NOT NULL,
                notified80 INTEGER NOT NULL DEFAULT 0,
                notified100 INTEGER NOT NULL DEFAULT 0,
                daily_budgets TEXT
            )"""
        )
        db.execSQL(
            """CREATE TABLE expenses (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                trip_id INTEGER NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
                label TEXT NOT NULL,
                original_amount REAL NOT NULL,
                original_currency TEXT NOT NULL,
                home_amount REAL NOT NULL,
                category TEXT NOT NULL,
                time INTEGER NOT NULL,
                photo_path TEXT
            )"""
        )
        db.execSQL("CREATE INDEX expenses_trip ON expenses(trip_id)")
        db.execSQL(
            """CREATE TABLE rates (
                base TEXT NOT NULL,
                quote TEXT NOT NULL,
                rate REAL NOT NULL,
                fetched_at INTEGER NOT NULL,
                PRIMARY KEY (base, quote)
            )"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 2 added an optional budget for each day, stored as comma-separated amounts.
        if (oldVersion < 2) db.execSQL("ALTER TABLE trips ADD COLUMN daily_budgets TEXT")
    }

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    // ---------- Trips ----------

    /** The most recently created trip (used when no trip has been picked yet). */
    fun currentTrip(): Trip? =
        readableDatabase.rawQuery("SELECT * FROM trips ORDER BY id DESC LIMIT 1", null).use { c ->
            if (c.moveToFirst()) c.toTrip() else null
        }

    fun trip(id: Long): Trip? =
        readableDatabase.rawQuery("SELECT * FROM trips WHERE id = ?", arrayOf(id.toString())).use { c ->
            if (c.moveToFirst()) c.toTrip() else null
        }

    /** Deletes a trip and all of its expenses. */
    fun deleteTrip(id: Long) {
        writableDatabase.delete("expenses", "trip_id = ?", arrayOf(id.toString()))
        writableDatabase.delete("trips", "id = ?", arrayOf(id.toString()))
    }

    /** Every trip, newest first (for the trips side panel). */
    fun allTrips(): List<Trip> =
        readableDatabase.rawQuery("SELECT * FROM trips ORDER BY id DESC", null).use { c ->
            buildList { while (c.moveToNext()) add(c.toTrip()) }
        }

    /** Total spent on each trip, in that trip's home currency: trip id -> amount. */
    fun spentByTrip(): Map<Long, Double> =
        readableDatabase.rawQuery("SELECT trip_id, SUM(home_amount) FROM expenses GROUP BY trip_id", null).use { c ->
            buildMap { while (c.moveToNext()) put(c.getLong(0), c.getDouble(1)) }
        }

    /** Adds a new trip (id = 0) or updates an existing one. Returns its id. */
    fun saveTrip(trip: Trip): Long {
        val values = ContentValues().apply {
            put("name", trip.name)
            put("home_currency", trip.homeCurrency)
            put("local_currency", trip.localCurrency)
            put("budget", trip.budget)
            put("start_day", trip.startDate.toEpochDay())
            put("days", trip.days)
            put("notified80", if (trip.notified80) 1 else 0)
            put("notified100", if (trip.notified100) 1 else 0)
            put("daily_budgets", trip.dailyBudgets?.joinToString(","))
        }
        return if (trip.id == 0L) {
            writableDatabase.insertOrThrow("trips", null, values)
        } else {
            writableDatabase.update("trips", values, "id = ?", arrayOf(trip.id.toString()))
            trip.id
        }
    }

    private fun Cursor.toTrip() = Trip(
        id = getLong(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")),
        homeCurrency = getString(getColumnIndexOrThrow("home_currency")),
        localCurrency = getString(getColumnIndexOrThrow("local_currency")),
        budget = getDouble(getColumnIndexOrThrow("budget")),
        startDate = LocalDate.ofEpochDay(getLong(getColumnIndexOrThrow("start_day"))),
        days = getInt(getColumnIndexOrThrow("days")),
        notified80 = getInt(getColumnIndexOrThrow("notified80")) == 1,
        notified100 = getInt(getColumnIndexOrThrow("notified100")) == 1,
        dailyBudgets = getColumnIndexOrThrow("daily_budgets").let { col ->
            if (isNull(col)) null
            else getString(col).split(",").mapNotNull { it.trim().toDoubleOrNull() }.takeIf { it.isNotEmpty() }
        },
    )

    // ---------- Expenses ----------

    fun expensesFor(tripId: Long): List<Expense> =
        readableDatabase.rawQuery(
            "SELECT * FROM expenses WHERE trip_id = ? ORDER BY time DESC", arrayOf(tripId.toString())
        ).use { c ->
            buildList { while (c.moveToNext()) add(c.toExpense()) }
        }

    fun addExpense(expense: Expense): Long {
        val values = ContentValues().apply {
            put("trip_id", expense.tripId)
            put("label", expense.label)
            put("original_amount", expense.originalAmount)
            put("original_currency", expense.originalCurrency)
            put("home_amount", expense.homeAmount)
            put("category", expense.category)
            put("time", expense.time)
            put("photo_path", expense.photoPath)
        }
        return writableDatabase.insertOrThrow("expenses", null, values)
    }

    /** Saves changes to an expense's name, amounts, category and day. */
    fun updateExpense(expense: Expense) {
        val values = ContentValues().apply {
            put("label", expense.label)
            put("original_amount", expense.originalAmount)
            put("home_amount", expense.homeAmount)
            put("category", expense.category)
            put("time", expense.time)
        }
        writableDatabase.update("expenses", values, "id = ?", arrayOf(expense.id.toString()))
    }

    fun deleteExpense(id: Long) {
        writableDatabase.delete("expenses", "id = ?", arrayOf(id.toString()))
    }

    private fun Cursor.toExpense() = Expense(
        id = getLong(getColumnIndexOrThrow("id")),
        tripId = getLong(getColumnIndexOrThrow("trip_id")),
        label = getString(getColumnIndexOrThrow("label")),
        originalAmount = getDouble(getColumnIndexOrThrow("original_amount")),
        originalCurrency = getString(getColumnIndexOrThrow("original_currency")),
        homeAmount = getDouble(getColumnIndexOrThrow("home_amount")),
        category = getString(getColumnIndexOrThrow("category")),
        time = getLong(getColumnIndexOrThrow("time")),
        photoPath = getColumnIndexOrThrow("photo_path").let { if (isNull(it)) null else getString(it) },
    )

    // ---------- Exchange-rate cache ----------

    fun saveRate(base: String, quote: String, rate: Double, fetchedAt: Long) {
        val values = ContentValues().apply {
            put("base", base); put("quote", quote); put("rate", rate); put("fetched_at", fetchedAt)
        }
        writableDatabase.insertWithOnConflict("rates", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Returns (rate, fetchedAt) or null if this pair was never fetched. */
    fun cachedRate(base: String, quote: String): Pair<Double, Long>? =
        readableDatabase.rawQuery(
            "SELECT rate, fetched_at FROM rates WHERE base = ? AND quote = ?", arrayOf(base, quote)
        ).use { c -> if (c.moveToFirst()) c.getDouble(0) to c.getLong(1) else null }
}

package com.terence.travlet.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Categories shown as chips when saving an expense. */
val CATEGORIES = listOf("Food", "Transport", "Shopping", "Stay", "Fun", "Other")

/**
 * A trip with a budget.
 * [budget] is in [homeCurrency]; prices are scanned in [localCurrency].
 * [dailyBudgets] is a planned amount for each day, when you set them yourself
 * (more on a theme-park day, less on a beach day). null means the budget is
 * spread evenly, which is the default.
 */
data class Trip(
    val id: Long = 0,
    val name: String,
    val homeCurrency: String,
    val localCurrency: String,
    val budget: Double,
    val startDate: LocalDate,
    val days: Int,
    val notified80: Boolean = false,
    val notified100: Boolean = false,
    val dailyBudgets: List<Double>? = null,
) {
    val endDate: LocalDate get() = startDate.plusDays(days - 1L)

    /**
     * The days an expense can be logged on: from the first day of the trip up to today.
     * Before the trip starts (planning ahead) or after it ends, every day of the trip is allowed.
     */
    fun loggableDays(today: LocalDate): ClosedRange<LocalDate> {
        val last = if (today in startDate..endDate) today else endDate
        return startDate..last
    }

    /** The planned amount for each day: your own amounts, or the budget split evenly. */
    fun plan(): List<Double> =
        dailyBudgets?.takeIf { it.size == days } ?: List(days) { budget / days }
}

/** One saved expense. [homeAmount] is already converted into the trip's home currency. */
data class Expense(
    val id: Long = 0,
    val tripId: Long,
    val label: String,
    val originalAmount: Double,
    val originalCurrency: String,
    val homeAmount: Double,
    val category: String,
    val time: Long = System.currentTimeMillis(),
    val photoPath: String? = null,
) {
    fun date(zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(time).atZone(zone).toLocalDate()

    /** The same expense moved to another day, keeping its time of day. */
    fun movedTo(day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Expense {
        if (day == date(zone)) return this
        val timeOfDay = Instant.ofEpochMilli(time).atZone(zone).toLocalTime()
        return copy(time = day.atTime(timeOfDay).atZone(zone).toInstant().toEpochMilli())
    }
}

/**
 * When to record a new expense for [day]: now if it's today,
 * otherwise midday on that day (so it lands on the right day in every chart).
 */
fun expenseTimeOn(day: LocalDate, now: java.time.ZonedDateTime = java.time.ZonedDateTime.now()): Long =
    if (day == now.toLocalDate()) now.toInstant().toEpochMilli()
    else day.atTime(12, 0).atZone(now.zone).toInstant().toEpochMilli()

/** "Today", "Yesterday", or a short date like "Mon 24 Nov". */
fun describeDay(day: LocalDate, today: LocalDate = LocalDate.now()): String = when (day) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> day.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.ENGLISH))
}

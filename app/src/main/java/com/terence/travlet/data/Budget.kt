package com.terence.travlet.data

import java.time.LocalDate
import java.time.ZoneId

enum class BudgetStatus { ON_TRACK, CAREFUL, OVER }

/** Everything the trip screen needs to know about the budget, worked out once. */
data class BudgetSummary(
    val budget: Double,
    val spent: Double,
    val remaining: Double,
    /** How much can be spent today so the money lasts: what's left before today, spread over the days left. */
    val todayAllowance: Double,
    val spentToday: Double,
    val remainingToday: Double,
    val dayNumber: Int,
    val days: Int,
    val status: BudgetStatus,
) {
    val fractionUsed: Double get() = if (budget <= 0) 0.0 else spent / budget
    val fractionToday: Double get() = if (todayAllowance <= 0) 1.0 else spentToday / todayAllowance
}

/**
 * Budget maths. Pure Kotlin (no Android), so it is unit tested.
 *
 * The daily allowance adapts: if you overspend on day 1, the money left is
 * spread over the remaining days, so each later day gets a little less.
 * With your own amount for each day, the money left is shared out in the same
 * proportions as your plan, so a big day stays bigger than a small one.
 */
object Budget {

    fun summarize(
        trip: Trip,
        expenses: List<Expense>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): BudgetSummary {
        val spent = expenses.sumOf { it.homeAmount }
        val spentToday = expenses.filter { it.date(zone) == today }.sumOf { it.homeAmount }
        val dayNumber = dayNumber(trip, today)
        val plan = trip.plan()
        val daysLeftIncludingToday = (trip.days - dayNumber + 1).coerceAtLeast(1)
        val leftBeforeToday = (trip.budget - (spent - spentToday)).coerceAtLeast(0.0)
        // Today's share of what's left, in proportion to the plan for the days remaining.
        val planStillToCome = plan.subList(dayNumber - 1, plan.size).sum()
        val todayAllowance = if (planStillToCome > 0) {
            leftBeforeToday * plan[dayNumber - 1] / planStillToCome
        } else {
            leftBeforeToday / daysLeftIncludingToday
        }

        val expectedSoFar = plan.take(dayNumber).sum()
        val status = when {
            spent > trip.budget -> BudgetStatus.OVER
            spent > expectedSoFar -> BudgetStatus.CAREFUL
            else -> BudgetStatus.ON_TRACK
        }

        return BudgetSummary(
            budget = trip.budget,
            spent = spent,
            remaining = trip.budget - spent,
            todayAllowance = todayAllowance,
            spentToday = spentToday,
            remainingToday = todayAllowance - spentToday,
            dayNumber = dayNumber,
            days = trip.days,
            status = status,
        )
    }

    /** Day 1 is the start date. Clamped to the trip, so planning before or reviewing after still works. */
    fun dayNumber(trip: Trip, today: LocalDate): Int =
        (today.toEpochDay() - trip.startDate.toEpochDay() + 1).toInt().coerceIn(1, trip.days)

    /**
     * Share of what's left today that a price would use (0.24 = 24%),
     * or null when nothing is left today.
     */
    fun shareOfToday(price: Double, summary: BudgetSummary): Double? =
        if (summary.remainingToday > 0) price / summary.remainingToday else null

    /** Budget warnings (80 or 100 percent) newly reached by spending [spentAfter], not yet sent. */
    fun newWarnings(trip: Trip, spentAfter: Double): List<Int> {
        if (trip.budget <= 0) return emptyList()
        val used = spentAfter / trip.budget
        return buildList {
            if (used >= 0.8 && !trip.notified80) add(80)
            if (used >= 1.0 && !trip.notified100) add(100)
        }
    }

    /** Total per category, biggest first. */
    fun byCategory(expenses: List<Expense>): List<Pair<String, Double>> =
        expenses.groupBy { it.category }
            .map { (category, items) -> category to items.sumOf { it.homeAmount } }
            .sortedByDescending { it.second }

    /** Total for every day of the trip, in order (days with no spending are 0). */
    fun byDay(trip: Trip, expenses: List<Expense>, zone: ZoneId = ZoneId.systemDefault()): List<Pair<LocalDate, Double>> {
        val totals = expenses.groupBy { it.date(zone) }.mapValues { (_, items) -> items.sumOf { it.homeAmount } }
        return (0 until trip.days).map { i ->
            val day = trip.startDate.plusDays(i.toLong())
            day to (totals[day] ?: 0.0)
        }
    }

    /** Average spent per day so far (days up to and including today). */
    fun dailyAverage(trip: Trip, expenses: List<Expense>, today: LocalDate): Double =
        expenses.sumOf { it.homeAmount } / dayNumber(trip, today)
}

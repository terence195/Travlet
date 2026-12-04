package com.terence.travlet.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class BudgetTest {

    private val utc = ZoneOffset.UTC
    private val start = LocalDate.of(2026, 10, 12)
    private val trip = Trip(
        id = 1, name = "Tokyo", homeCurrency = "HKD", localCurrency = "JPY",
        budget = 2800.0, startDate = start, days = 7,
    )

    private fun spend(amount: Double, day: LocalDate, category: String = "Food") = Expense(
        tripId = 1, label = "x", originalAmount = amount, originalCurrency = "HKD",
        homeAmount = amount, category = category,
        time = day.atTime(12, 0).toInstant(utc).toEpochMilli(),
    )

    @Test fun firstDayAllowanceIsBudgetSplitEvenly() {
        val s = Budget.summarize(trip, emptyList(), start, utc)
        assertEquals(400.0, s.todayAllowance, 0.001)
        assertEquals(1, s.dayNumber)
        assertEquals(BudgetStatus.ON_TRACK, s.status)
    }

    @Test fun overspendingShrinksLaterDays() {
        // Spent 1,000 on day 1, so 1,800 is spread over the 6 days left.
        val s = Budget.summarize(trip, listOf(spend(1000.0, start)), start.plusDays(1), utc)
        assertEquals(300.0, s.todayAllowance, 0.001)
        assertEquals(BudgetStatus.CAREFUL, s.status)
    }

    private fun twoDaysThenToday(today: LocalDate) =
        listOf(spend(400.0, start), spend(400.0, start.plusDays(1)), spend(145.0, today))

    @Test fun todayCountsSeparately() {
        val today = start.plusDays(2)
        val s = Budget.summarize(trip, twoDaysThenToday(today), today, utc)
        assertEquals(145.0, s.spentToday, 0.001)
        assertEquals(400.0, s.todayAllowance, 0.001) // 2,000 left over 5 days
        assertEquals(255.0, s.remainingToday, 0.001)
    }

    @Test fun shareOfTodayMatchesMockup() {
        val today = start.plusDays(2)
        val s = Budget.summarize(trip, twoDaysThenToday(today), today, utc)
        assertEquals(0.236, Budget.shareOfToday(60.2, s)!!, 0.001) // "Uses 24% of what is left today"
    }

    @Test fun noShareWhenNothingLeftToday() {
        val s = Budget.summarize(trip, listOf(spend(500.0, start)), start, utc)
        assertNull(Budget.shareOfToday(10.0, s))
    }

    @Test fun overBudget() {
        val s = Budget.summarize(trip, listOf(spend(3000.0, start)), start, utc)
        assertEquals(BudgetStatus.OVER, s.status)
        assertEquals(-200.0, s.remaining, 0.001)
    }

    @Test fun warningsFireOnceEach() {
        assertEquals(emptyList<Int>(), Budget.newWarnings(trip, 2000.0))
        assertEquals(listOf(80), Budget.newWarnings(trip, 2300.0))
        assertEquals(listOf(80, 100), Budget.newWarnings(trip, 2900.0))
        assertEquals(listOf(100), Budget.newWarnings(trip.copy(notified80 = true), 2900.0))
        assertEquals(emptyList<Int>(), Budget.newWarnings(trip.copy(notified80 = true, notified100 = true), 2900.0))
    }

    @Test fun totalsByCategoryAndDay() {
        val list = listOf(
            spend(100.0, start, "Food"), spend(50.0, start, "Transport"),
            spend(30.0, start.plusDays(1), "Food"),
        )
        assertEquals(listOf("Food" to 130.0, "Transport" to 50.0), Budget.byCategory(list))
        val days = Budget.byDay(trip, list, utc)
        assertEquals(7, days.size)
        assertEquals(150.0, days[0].second, 0.001)
        assertEquals(30.0, days[1].second, 0.001)
        assertEquals(0.0, days[2].second, 0.001)
    }

    // ---------- Different budget for each day ----------

    private val planned = trip.copy(dailyBudgets = listOf(1000.0, 200.0, 200.0, 200.0, 200.0, 500.0, 500.0))

    @Test fun evenSplitIsTheDefault() {
        assertEquals(List(7) { 400.0 }, trip.plan())
    }

    @Test fun ownDailyAmountsAreUsed() {
        assertEquals(1000.0, Budget.summarize(planned, emptyList(), start, utc).todayAllowance, 0.001)
        // Spent exactly the plan on day 1, so day 2 gets its planned 200.
        val s = Budget.summarize(planned, listOf(spend(1000.0, start)), start.plusDays(1), utc)
        assertEquals(200.0, s.todayAllowance, 0.001)
        assertEquals(BudgetStatus.ON_TRACK, s.status)
    }

    @Test fun overspendingIsSharedOutInProportion() {
        // Spent 1,400 on day 1: 1,400 is left for a plan of 1,800, so each day gets 7/9 of its plan.
        val s = Budget.summarize(planned, listOf(spend(1400.0, start)), start.plusDays(1), utc)
        assertEquals(200.0 * 1400 / 1800, s.todayAllowance, 0.001)
        assertEquals(BudgetStatus.CAREFUL, s.status)
    }

    @Test fun wrongLengthPlanFallsBackToEvenSplit() {
        assertEquals(List(7) { 400.0 }, trip.copy(dailyBudgets = listOf(100.0, 200.0)).plan())
    }

    // ---------- Logging an expense on an earlier day ----------

    @Test fun loggableDaysRunFromTripStartToToday() {
        val today = start.plusDays(3)
        assertEquals(start..today, trip.loggableDays(today))
        // Before or after the trip, the whole trip can be used.
        assertEquals(start..trip.endDate, trip.loggableDays(start.minusDays(5)))
        assertEquals(start..trip.endDate, trip.loggableDays(trip.endDate.plusDays(5)))
    }

    @Test fun earlierDayExpensesAreRecordedAtMidday() {
        val now = start.plusDays(2).atTime(18, 30).atZone(utc)
        assertEquals(now.toInstant().toEpochMilli(), expenseTimeOn(start.plusDays(2), now))
        val earlier = expenseTimeOn(start, now)
        assertEquals(start.atTime(12, 0).toInstant(utc).toEpochMilli(), earlier)
        // It now counts towards day 1 in the totals.
        val e = spend(10.0, start).copy(time = earlier)
        assertEquals(10.0, Budget.byDay(trip, listOf(e), utc)[0].second, 0.001)
    }

    @Test fun movingAnExpenseKeepsItsTimeOfDay() {
        val e = spend(10.0, start.plusDays(2)).copy(time = start.plusDays(2).atTime(19, 45).toInstant(utc).toEpochMilli())
        val moved = e.movedTo(start, utc)
        assertEquals(start, moved.date(utc))
        assertEquals(start.atTime(19, 45).toInstant(utc).toEpochMilli(), moved.time)
    }

    @Test fun dayNames() {
        val today = LocalDate.of(2026, 11, 25)
        assertEquals("Today", describeDay(today, today))
        assertEquals("Yesterday", describeDay(today.minusDays(1), today))
        assertEquals("Mon 23 Nov", describeDay(today.minusDays(2), today))
    }

    @Test fun dayNumberStaysInsideTrip() {
        assertEquals(1, Budget.dayNumber(trip, start.minusDays(3)))
        assertEquals(7, Budget.dayNumber(trip, start.plusDays(30)))
    }
}

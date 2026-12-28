package com.kang.pocketledger.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpendingInsightsTest {
    private val today = LocalDate.of(2024, 3, 4) // 周一
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun entry(
        id: Long,
        fen: Long,
        date: LocalDate = today,
        source: String = Source.MANUAL,
        hour: Int = 14,
    ) = Expense(id, date.toString(), "项目$id", fen,
        date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli(), source)

    @Test fun previousPeriodUsesRealCalendarDaysAndDoesNotPadAShortMonth() {
        val feb = today.minusMonths(1)
        val report = LedgerState(listOf(
            entry(1, 15, feb.withDayOfMonth(29)),
            entry(2, 10, feb.minusMonths(1).withDayOfMonth(31)),
            entry(3, 99, today),
        )).report(Period.MONTH, feb, today)
        assertEquals(29, report.days.size)
        assertEquals(31, report.previousDays.size)
        assertEquals(15L, report.totalFen)
        assertEquals(10L, report.previousDays.last().totalFen)
        assertEquals(5L, report.changeFen)
        assertEquals(50.0, report.changePercent!!, 0.0)
        assertEquals(1L, report.averageFen!!)
    }

    @Test fun dayComparisonSeparatesUnknownTimesAndRoundsMeanToFen() {
        val previous = today.minusDays(1)
        val report = LedgerState(listOf(
            entry(1, 5), entry(2, 10),
            entry(3, 19, previous, hour = 23),
            entry(4, 11, previous).copy(createdAt = 0),
        )).report(Period.DAY, today, today, zone)
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L, 19L, 11L), report.previousTimeSlots.map { it.totalFen })
        assertEquals(-50.0, report.changePercent!!, 0.0)
        assertEquals(8L, report.averageFen!!)
    }

    @Test fun noBaselineOrNoTransactionsDoesNotInventPercentagesOrAnAverageTicket() {
        val empty = LedgerState().report(Period.DAY, today, today)
        assertNull(empty.changePercent)
        assertNull(empty.averageFen)
        val currentOnly = LedgerState(listOf(entry(1, 500))).report(Period.DAY, today, today)
        assertNull(currentOnly.changePercent)
        val lastOnly = LedgerState(listOf(entry(1, 500, today.minusDays(1)))).report(Period.DAY, today, today)
        assertEquals(-100.0, lastOnly.changePercent!!, 0.0)
    }

    @Test fun compositionKeepsAllSmallGroupsReachableAndWidgetSourceIndependent() {
        val expenses = (1L..6L).map { entry(it, it * 100L) } + entry(7, 1, source = Source.WIDGET)
        val report = LedgerState(expenses).report(Period.WEEK, today, today)
        val ranking = report.ranking(bySource = false)
        val slices = ranking.composition()
        assertEquals(listOf(600L, 500L, 400L, 601L), slices.map { it.totalFen })
        assertEquals(report.totalFen, slices.sumOf { it.totalFen })
        assertEquals(expenses.map { it.id }, slices.flatMap { it.expenses }.map { it.id }.sorted())
        assertEquals(listOf("手动", "小组件"), report.ranking(bySource = true).composition().map { it.label })
        assertTrue(emptyList<ExpenseGroup>().composition().isEmpty())
    }

    @Test fun dayFiltersRespectCustomBudgetsAndIncludeZeroSpendInAll() {
        val state = LedgerState(
            expenses = listOf(entry(1, 201), entry(2, 200, today.minusDays(1))),
            budgets = mapOf(today.toString() to 200L),
            defaultBudgetFen = 200L,
        )
        val book = state.monthBook(YearMonth.from(today), today)
        assertEquals(4, book.days.count(DayFilter.ALL::matches))
        assertEquals(book.recordedDays, book.days.count(DayFilter.RECORDED::matches))
        assertEquals(listOf(today), book.days.filter(DayFilter.OVERSPENT::matches).map { it.date })
        assertEquals(1L, book.overspendFen)
    }
}

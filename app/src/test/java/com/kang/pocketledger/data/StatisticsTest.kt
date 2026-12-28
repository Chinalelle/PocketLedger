package com.kang.pocketledger.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class StatisticsTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2025, 1, 1) // 周三
    private fun entry(id: Long, offset: Long, fen: Long, hour: Int = 12,
                      reason: String = "午饭", source: String = Source.MANUAL): Expense {
        val date = today.plusDays(offset)
        val time = date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        return Expense(id, date.toString(), reason, fen, time, source)
    }

    @Test fun dayUsesLocalFourHourSlotsAndPreservesUnknownTimes() {
        val items = (0..23).map { entry(it.toLong(), 0, 101, it) } +
            entry(25, 0, 5).copy(createdAt = 0) + entry(26, -1, 8)
        val report = LedgerState(items).report(Period.DAY, today, today, zone)
        assertEquals(listOf(404L, 404L, 404L, 404L, 404L, 404L, 5L), report.timeSlots.map { it.totalFen })
        assertEquals(report.totalFen, report.timeSlots.sumOf { it.totalFen })
        assertEquals(8L, report.previousFen)
    }

    @Test fun weekSpansYearAndComparesOnlyMondayThroughWednesday() {
        val state = LedgerState(listOf(
            entry(1, -9, 90), entry(2, -7, 70), entry(3, -6, 60),
            entry(4, -2, 25), entry(5, 0, 101), entry(6, 1, 45),
        ), budgets = mapOf(today.toString() to 100L))
        val report = state.report(Period.WEEK, today, today)
        assertEquals(today.minusDays(2)..today, report.range)
        assertEquals(listOf(25L, 0L, 101L), report.days.map { it.totalFen })
        assertEquals(126L, report.totalFen)
        assertEquals(20100L, report.budgetFen)
        assertEquals(1, report.overspentDays)
        assertEquals(160L, report.previousFen)
        assertEquals(7, state.report(Period.WEEK, today.minusWeeks(1), today).days.size)
    }

    @Test fun monthlyReportMatchesLedgerAndDoesNotIncludeFutureBudgetOrExpenses() {
        val date = today.plusDays(3)
        val state = LedgerState(listOf(entry(1, 0, 1), entry(2, 3, 20000), entry(3, 4, 200),
            entry(4, -31, 20), entry(5, -27, 100)), budgets = mapOf(date.toString() to 1234L))
        val report = state.report(Period.MONTH, date, date)
        val book = state.monthBook(YearMonth.from(date), date)
        assertEquals(book.days, report.days)
        assertEquals(book.totalFen, report.totalFen)
        assertEquals(book.savedFen, report.budgetFen - report.totalFen)
        assertEquals(20L, report.previousFen)
        assertEquals(4, report.days.size)
    }

    @Test fun monthNavigationHandlesLeapYearAndShorterPreviousMonth() {
        val march = LocalDate.of(2024, 3, 30)
        val february = Period.MONTH.move(march, -1)
        assertEquals(LocalDate.of(2024, 2, 1), february)
        val febRange = Period.MONTH.range(february, march)
        assertEquals(29, febRange.endInclusive.dayOfMonth)
        assertEquals(febRange, Period.MONTH.previous(Period.MONTH.range(march, march)))
        assertEquals(31, Period.MONTH.previous(febRange).endInclusive.dayOfMonth)
        assertEquals(28, LedgerState().report(Period.MONTH, february.minusYears(1), today).days.size)
    }

    @Test fun rankingsAndSearchUseRecordedLabelsAndExactCents() {
        val state = LedgerState(listOf(
            entry(1, -1, 1250), entry(2, 0, 121, source = Source.WECHAT),
            entry(3, 0, 1300, reason = "Coffee", source = Source.ALIPAY)))
        val report = state.report(Period.WEEK, today, today)
        assertEquals(listOf(1371L, 1300L), report.ranking(false).map { it.totalFen })
        assertEquals(listOf("支付宝", "手动", "微信"), report.ranking(true).map { it.label })
        assertEquals(report.totalFen, report.ranking(true).sumOf { it.totalFen })
        fun ids(q: String) = state.historyGroups(q).flatMap { it.second }.map { it.id }
        assertEquals(listOf(2L, 1L), ids("午饭"))
        assertEquals(listOf(3L), ids("coffee"))
        assertEquals(listOf(2L), ids("微信"))
        assertEquals(listOf(1L), ids(" ¥12.5 "))
        assertEquals(listOf(1L), ids("2024-12"))
        assertTrue(ids("12").isEmpty())
    }

    @Test fun emptyReportHasZeroSpendAndClampsToToday() {
        for (period in Period.entries) {
            val report = LedgerState().report(period, today.plusYears(1), today)
            assertEquals(today, report.range.endInclusive)
            assertEquals(0L, report.totalFen)
            assertEquals(0L, report.previousFen)
            assertTrue(report.ranking(false).isEmpty())
            assertTrue(report.days.isNotEmpty())
        }
    }
}

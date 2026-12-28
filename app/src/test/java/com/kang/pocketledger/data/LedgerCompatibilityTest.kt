package com.kang.pocketledger.data

import com.kang.pocketledger.notify.PayParser
import com.kang.pocketledger.ui.sanitizeAmount
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class LedgerCompatibilityTest {
    private val date = LocalDate.of(2026, 12, 28)
    private val old = """{"v":1,"expenses":[{"id":10,"date":"2026-12-28","reason":"早餐","fen":1050,"ts":43}],
        "budgets":{"2026-12-28":900},"defaultBudget":7000,"autoBook":false}"""

    @Test fun oldDataAndNewWidgetEntriesRoundTrip() {
        val before = requireNotNull(LedgerCodec.decode(old))
        assertEquals(DEFAULT_TAGS, before.tags)
        assertFalse(before.autoBook)
        assertEquals(Source.MANUAL, before.expenses.single().source)
        assertEquals(150L, before.dayBook(date).overspendFen)
        val next = before.copy(tags = emptyList(), expenses = before.expenses +
            Expense(11, date.toString(), "早餐", 300, 44, Source.WIDGET))
        assertEquals(next, LedgerCodec.decode(LedgerCodec.encode(next)))
        assertEquals(450L, next.dayBook(date).overspendFen)
        assertEquals(150L, before.dayBook(date).overspendFen)
    }

    @Test fun badDateAndDuplicateKeyDoNotCrashHistory() {
        val raw = """{"v":1,"expenses":[{"id":1,"date":"invalid","fen":4},
            {"id":2,"date":"2026-02-01","fen":4},{"id":2,"date":"2026-02-01","fen":7}]}"""
        val valid = requireNotNull(LedgerCodec.decode(raw)).historyGroups().single().second
        assertEquals(2, valid.distinctBy { it.id }.size)
        assertEquals(11L, valid.sumOf { it.amountFen })
        assertNull(LedgerCodec.decode("broken"))
        assertNull(LedgerCodec.decode("""{"v":2}"""))
        assertEquals(LedgerState(), LedgerCodec.decode(null))
    }

    @Test fun balanceCoversEmptyDaysAndExcludesFutureDates() {
        val state = requireNotNull(LedgerCodec.decode(old))
        val book = state.monthBook(YearMonth.from(date), date)
        assertEquals(27 * 7000L - 150, book.savedFen)
        assertEquals(state.savedUntil(date) + state.dayBook(date).remainderFen, book.savedFen)
        assertTrue(state.monthBook(YearMonth.from(date.plusMonths(1)), date).days.isEmpty())
    }

    @Test fun historyCombinesDateSourceAndSearch() {
        val state = LedgerState(listOf(
            Expense(1, date.toString(), "早餐", 913L, 1, Source.MANUAL),
            Expense(2, date.toString(), "早餐", 913L, 2, Source.WIDGET),
            Expense(3, date.minusDays(7).toString(), "早餐", 913L, 3, Source.WIDGET),
        ))
        assertEquals(2L, state.historyGroups("9.13", Source.WIDGET, date.minusDays(6)).single().second.single().id)
        assertEquals(2, state.historyGroups("小组件").size)
    }

    @Test fun amountInputAndCentsUseSamePrecision() {
        assertEquals("0.05", sanitizeAmount(".05"))
        assertEquals("12.50", sanitizeAmount("12..509"))
        assertEquals(123450L, Money.parse("1,234.50"))
        assertEquals(1L, Money.parse("0.005"))
        assertNull(Money.parse("-1"))
        assertNull(Money.parse("1e99999"))
    }

    @Test fun notificationSourcesAndRefunds() {
        assertEquals(4L, PayParser.parse(PayParser.WECHAT_PKG, "微信支付", "已支付¥0.04").hit?.amountFen)
        assertEquals(123456L, PayParser.parse(PayParser.ALIPAY_PKG, "支付宝", "消费1,234.56元").hit?.amountFen)
        assertNull(PayParser.parse(PayParser.ALIPAY_PKG, "支付宝", "退款到账 ¥20.00").hit)
        assertNull(PayParser.parse("unrelated", "微信支付", "已支付¥20.00").hit)
    }
}

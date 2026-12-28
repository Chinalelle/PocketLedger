package com.kang.pocketledger.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.StringWriter
import java.time.Instant
import java.time.ZoneId

class ExpenseCsvTest {
    private val tea = Expense(
        id = 13L, date = "2026-12-03", reason = "红茶", amountFen = 1250L,
        createdAt = Instant.parse("2026-12-02T16:09:07Z").toEpochMilli(), source = Source.WECHAT,
    )
    private val header = "\uFEFF日期,时间,标签或事由,支出（元）,来源\r\n"

    private fun render(vararg rows: Expense): String =
        StringWriter().also { ExpenseCsv.write(it, rows.toList(), ZoneId.of("Asia/Shanghai")) }.toString()

    @Test fun emitsBomAndExactLocalTimeAndDecimalsWithoutGrouping() {
        assertEquals(header, render())
        assertEquals(
            header +
                "\"2026-12-03\",00:09:07,\"红茶\",12.50,\"微信\"\r\n" +
                "\"2026-12-03\",,\"红茶\",1000.01,\"手动\"\r\n",
            render(tea, tea.copy(amountFen = 100001L, createdAt = 0L, source = Source.MANUAL)),
        )
        assertTrue(render(tea.copy(amountFen = Long.MAX_VALUE)).contains(",92233720368547758.07,"))
    }

    @Test fun backdatedWidgetEntryRetainsChosenDateAndSource() {
        val widgetEntry = tea.copy(date = "2026-11-30", source = Source.WIDGET)
        assertEquals(header + "\"2026-11-30\",00:09:07,\"红茶\",12.50,\"小组件\"\r\n", render(widgetEntry))
    }

    @Test fun preservesCommasQuotesAndLineBreaksWithinOneCell() {
        val row = tea.copy(reason = "茶, \"桂花\"\r\n加冰")
        assertTrue(render(row).contains(",\"茶, \"\"桂花\"\"\r\n加冰\",12.50,"))
    }

    @Test fun protectsFormulaLikeTagsIncludingWhitespaceAndFullwidthPrefixes() {
        for (tag in listOf("=1+2", "+5", "-2+1", "@foo", " \t=1", "\uFEFF=1", "＝1", "\r\n＋1")) {
            assertTrue(tag, render(tea.copy(reason = tag)).contains(",\"'$tag\","))
        }
        assertTrue(render(tea.copy(reason = "茶+冰")).contains(",\"茶+冰\","))
    }
}

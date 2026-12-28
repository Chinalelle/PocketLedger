package com.kang.pocketledger.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 日期小工具。用 ISO 字符串做 Map 键，读写都省事。 */
object Dates {
    val ISO: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun key(date: LocalDate): String = date.format(ISO)
    fun parse(text: String): LocalDate = LocalDate.parse(text, ISO)
    fun today(): LocalDate = LocalDate.now()

    fun weekdayShort(date: LocalDate): String = when (date.dayOfWeek.value) {
        1 -> "一"
        2 -> "二"
        3 -> "三"
        4 -> "四"
        5 -> "五"
        6 -> "六"
        else -> "日"
    }

    fun weekdayCn(date: LocalDate): String = "周" + weekdayShort(date)

    fun timeOf(epochMillis: Long): String =
        LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(epochMillis), java.time.ZoneId.systemDefault())
            .format(TIME)

    fun monthTitle(month: YearMonth): String = "${month.year}年${month.monthValue}月"
    fun dayTitle(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"
}

/** 金额换算：分 <-> 元字符串。 */
object Money {
    private val CENTS = java.math.BigDecimal(100)

    /** 12.50 */
    fun plain(fen: Long): String {
        val negative = fen < 0
        val abs = kotlin.math.abs(fen)
        return buildString {
            if (negative) append('-')
            append(String.format(Locale.CHINA, "%,d.%02d", abs / 100, abs % 100))
        }
    }

    /** ¥12.50 */
    fun withSymbol(fen: Long): String = (if (fen < 0) "-¥" else "¥") + plain(kotlin.math.abs(fen))

    /** 输入解析：接受 "12" / "12.5" / "12.50" / "12.345"（四舍五入到分）。 */
    fun parse(input: String): Long? {
        val text = input.trim().replace('，', '.').replace(",", "")
        if (text.length !in 1..32 || text.any { it !in '0'..'9' && it != '.' }) return null
        val value = text.toBigDecimalOrNull() ?: return null
        if (value.signum() < 0) return null
        return try {
            value.multiply(CENTS).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
        } catch (_: ArithmeticException) {
            null
        }
    }
}

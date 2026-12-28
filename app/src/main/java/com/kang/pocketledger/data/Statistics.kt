package com.kang.pocketledger.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class Period {
    DAY, WEEK, MONTH;

    fun start(date: LocalDate): LocalDate = when (this) {
        DAY -> date
        WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        MONTH -> date.withDayOfMonth(1)
    }

    fun move(date: LocalDate, amount: Long): LocalDate = when (this) {
        DAY -> date.plusDays(amount)
        WEEK -> date.plusWeeks(amount)
        MONTH -> start(date).plusMonths(amount)
    }

    fun range(anchor: LocalDate, today: LocalDate): ClosedRange<LocalDate> {
        val first = start(minOf(anchor, today))
        return first..minOf(move(first, 1).minusDays(1), today)
    }

    // 未结束的周、月只与上一期相同天数对比。短月取月底，完整月份则整月对比。
    fun previous(range: ClosedRange<LocalDate>): ClosedRange<LocalDate> {
        val first = move(range.start, -1)
        val last = range.start.minusDays(1)
        val complete = range.endInclusive.plusDays(1) == move(range.start, 1)
        val offset = range.endInclusive.toEpochDay() - range.start.toEpochDay()
        return first..if (complete) last else minOf(first.plusDays(offset), last)
    }
}

data class ExpenseGroup(val label: String, val expenses: List<Expense>) {
    val totalFen = expenses.sumOf { it.amountFen }
}

data class SpendingReport(
    val period: Period,
    val range: ClosedRange<LocalDate>,
    val days: List<DayBook>,
    val previousDays: List<DayBook>,
    val timeSlots: List<ExpenseGroup>,
    val previousTimeSlots: List<ExpenseGroup>,
) {
    val expenses = days.flatMap { it.expenses }
    val totalFen = days.sumOf { it.totalFen }
    val budgetFen = days.sumOf { it.budgetFen }
    val overspentDays = days.count { it.isOverspent }
    val previousFen = previousDays.sumOf { it.totalFen }
    val changeFen = totalFen - previousFen
    // 零基数时没有可解释的环比百分比，仍可展示两期的原始账单。
    val changePercent = if (previousFen == 0L) null else changeFen * 100.0 / previousFen

    val averageFen: Long? = run {
        val count = if (period == Period.DAY) expenses.size else days.size
        if (count == 0) null else totalFen / count + if (totalFen % count * 2 >= count) 1L else 0L
    }

    fun ranking(bySource: Boolean): List<ExpenseGroup> =
        expenses.groupBy { if (bySource) Source.label(it.source) else it.reason }
            .map { (label, entries) -> ExpenseGroup(label, entries) }
            .sortedByDescending { it.totalFen }
}

/** 环图只保留几个主要分组；尾部仍能打开查看每一笔。 */
fun List<ExpenseGroup>.composition(limit: Int = 4): List<ExpenseGroup> {
    require(limit >= 2)
    if (size <= limit) return this
    val others = drop(limit - 1)
    return take(limit - 1) + ExpenseGroup("其余 ${others.size} 项", others.flatMap { it.expenses })
}

enum class DayFilter {
    ALL, RECORDED, OVERSPENT;

    fun matches(day: DayBook): Boolean = when (this) {
        ALL -> true
        RECORDED -> day.expenses.isNotEmpty()
        OVERSPENT -> day.isOverspent
    }
}

fun LedgerState.report(
    period: Period,
    anchor: LocalDate,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
): SpendingReport {
    val range = period.range(anchor, today)
    // 月度与统计复用日期索引和预算规则；日期以原始账本为准，时区仅影响日内分组。
    fun books(span: ClosedRange<LocalDate>) =
        generateSequence(span.start) { it.plusDays(1) }
            .takeWhile { it <= span.endInclusive }
            .map { dayBook(it) }.toList()

    val days = books(range)
    val previous = books(period.previous(range))
    return SpendingReport(
        period, range, days, previous,
        if (period == Period.DAY) days.single().timeSlots(zone) else emptyList(),
        if (period == Period.DAY) previous.single().timeSlots(zone) else emptyList(),
    )
}

private fun DayBook.timeSlots(zone: ZoneId): List<ExpenseGroup> {
    val bySlot = expenses.groupBy {
        if (it.createdAt <= 0) -1 else Instant.ofEpochMilli(it.createdAt).atZone(zone).hour / 4
    }
    return buildList {
        for (i in 0..5) {
            val start = (i * 4).toString().padStart(2, '0')
            val end = (i * 4 + 4).toString().padStart(2, '0')
            add(ExpenseGroup("$start:00–$end:00", bySlot[i].orEmpty()))
        }
        bySlot[-1]?.let { add(ExpenseGroup("时间未知", it)) }
    }
}

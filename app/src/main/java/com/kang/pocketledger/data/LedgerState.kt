package com.kang.pocketledger.data

import java.time.LocalDate
import java.time.YearMonth

/** 记一笔时的默认快捷标签；用户可以在设置里改。 */
val DEFAULT_TAGS: List<String> = listOf(
    "早饭", "午饭", "晚饭", "水果", "零食", "咖啡",
    "交通", "日用品", "文具", "娱乐", "医药", "话费",
)

/** 一笔记录的来源。自动记账会写入 wechat / alipay，界面据此打标签。 */
object Source {
    const val MANUAL = "manual"
    const val WIDGET = "widget"
    const val WECHAT = "wechat"
    const val ALIPAY = "alipay"

    fun label(source: String): String = when (source) {
        WIDGET -> "小组件"
        WECHAT -> "微信"
        ALIPAY -> "支付宝"
        else -> "手动"
    }
}

/** 一笔消费。金额一律用「分」存整数，避免浮点误差。 */
data class Expense(
    val id: Long,
    val date: String,          // yyyy-MM-dd
    val reason: String,
    val amountFen: Long,
    val createdAt: Long,       // epoch millis，用于同一天内排序与显示时间
    val source: String = Source.MANUAL,
)

/** 一天的结算结果。 */
data class DayBook(
    val date: LocalDate,
    val expenses: List<Expense>,
    val totalFen: Long,
    val budgetFen: Long,
) {
    /** 预算 - 消费。负数代表超支。 */
    val remainderFen: Long get() = budgetFen - totalFen

    /** 存钱罐进账：预算有结余就存进去，超支则为负——从罐里扣。 */
    val savingFen: Long get() = remainderFen

    val overspendFen: Long get() = (-remainderFen).coerceAtLeast(0)

    val isOverspent: Boolean get() = remainderFen < 0
}

/** 一个月的汇总。 */
data class MonthBook(
    val month: YearMonth,
    val days: List<DayBook>,        // 只含 1 号到今天
    val totalFen: Long,
    val budgetFen: Long,
    val savedFen: Long,
    val overspendDays: Int,
    val overspendFen: Long,
    val recordCount: Int,
    val recordedDays: Int,
)

/**
 * 全部账本数据。任何一次写操作都会生成新的不可变快照并落盘，
 * 这样 Compose 只要比较引用就能知道要不要重组。
 */
data class LedgerState(
    val expenses: List<Expense> = emptyList(),
    val budgets: Map<String, Long> = emptyMap(),  // 单日覆盖预算（分）
    val defaultBudgetFen: Long = Ledger.DEFAULT_DAILY_BUDGET_FEN,
    /** 自动记账总开关：开启后才会把微信/支付宝的支付通知记成账。 */
    val autoBook: Boolean = true,
    /** 记一笔时展示的快捷标签，顺序即显示顺序。 */
    val tags: List<String> = DEFAULT_TAGS,
) {
    // 每份快照只建一次索引，切换统计周期或翻月时无需对每一天扫描全部账单。
    private val byDay by lazy {
        expenses.groupBy { it.date }.mapValues { (_, list) -> list.sortedBy { it.createdAt } }
    }

    fun expensesOn(date: String): List<Expense> = byDay[date].orEmpty()
    fun totalOn(date: String): Long = expensesOn(date).sumOf { it.amountFen }

    fun budgetOn(date: String): Long = budgets[date] ?: defaultBudgetFen

    /** 当天是否已结束：只有过去的日期才真正结算入罐。 */
    fun isFinished(date: String, today: LocalDate): Boolean =
        Dates.parse(date).isBefore(today)

    fun dayBook(date: LocalDate): DayBook {
        val key = Dates.key(date)
        val list = expensesOn(key)
        return DayBook(
            date = date,
            expenses = list,
            totalFen = list.sumOf { it.amountFen },
            budgetFen = budgetOn(key),
        )
    }

    fun monthBook(month: YearMonth, today: LocalDate): MonthBook {
        val last = when {
            month > YearMonth.from(today) -> 0
            month == YearMonth.from(today) -> today.dayOfMonth
            else -> month.lengthOfMonth()
        }
        val days = (1..last).map { day -> dayBook(month.atDay(day)) }
        val withRecords = days.filter { it.expenses.isNotEmpty() }
        return MonthBook(
            month = month,
            days = days,
            totalFen = days.sumOf { it.totalFen },
            budgetFen = days.sumOf { it.budgetFen },
            savedFen = days.sumOf { it.savingFen },
            overspendDays = days.count { it.isOverspent },
            overspendFen = days.sumOf { it.overspendFen },
            recordCount = days.sumOf { it.expenses.size },
            recordedDays = withRecords.size,
        )
    }

    /** 只统计「已结束」日期的真实入罐金额，用于今日页的本月进度展示。 */
    fun savedUntil(today: LocalDate): Long {
        val first = today.withDayOfMonth(1)
        var sum = 0L
        var d = first
        while (d.isBefore(today)) {
            val key = Dates.key(d)
            // 超支为负：从存钱罐里扣回来，所以这里不能 clamp
            sum += budgetOn(key) - totalOn(key)
            d = d.plusDays(1)
        }
        return sum
    }

    /** 历史记录：金额按元精确查找，也可以查原因、来源或 ISO 日期。 */
    fun historyGroups(query: String = "", source: String? = null, since: LocalDate? = null): List<Pair<LocalDate, List<Expense>>> {
        val text = query.trim()
        val amount = Money.parse(text.removePrefix("¥").removePrefix("￥"))
        val start = since?.let(Dates::key)
        return expenses.filter {
            (source == null || it.source == source) && (start == null || it.date >= start) &&
                (text.isEmpty() || it.reason.contains(text, ignoreCase = true) ||
                Source.label(it.source).contains(text) || ("-" in text && it.date.contains(text)) ||
                it.amountFen == amount)
        }.groupBy { it.date }
            .entries
            .sortedByDescending { it.key }
            .map { (date, list) -> Dates.parse(date) to list.sortedByDescending { it.createdAt } }
    }

    fun budgetLabel(date: String): String = Money.plain(budgetOn(date))
}

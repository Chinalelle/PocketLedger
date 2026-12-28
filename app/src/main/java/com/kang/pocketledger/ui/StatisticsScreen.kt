package com.kang.pocketledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kang.pocketledger.data.*
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

private val Period.unitName get() = when (this) {
    Period.DAY -> "日"
    Period.WEEK -> "周"
    Period.MONTH -> "月"
}

private fun LocalDate.shortDate() = "$monthValue/$dayOfMonth"

private fun ClosedRange<LocalDate>.dateSpan(): String {
    val first = start.shortDate()
    val last = if (start.year == endInclusive.year) endInclusive.shortDate() else "${endInclusive.year}/${endInclusive.shortDate()}"
    return if (start == endInclusive) first else "$first – $last"
}

@Composable
fun StatisticsScreen(state: LedgerState, today: LocalDate, onOpenExpense: (Expense) -> Unit) {
    var period by rememberSaveable { mutableStateOf(Period.WEEK) }
    // null 随今天滚动，选中过去的周期时保持用户所在位置。
    var pinned by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var lineChart by rememberSaveable { mutableStateOf(true) }
    var compare by rememberSaveable { mutableStateOf(false) }
    var bySource by rememberSaveable { mutableStateOf(false) }
    val anchor = minOf(pinned ?: today, today)
    val report = remember(state, period, anchor, today) { state.report(period, anchor, today) }
    val ranking = remember(report, bySource) { report.ranking(bySource) }
    var detail by remember(report) { mutableStateOf<ExpenseGroup?>(null) }
    val title = when (period) {
        Period.DAY -> "${anchor.year}年${Dates.dayTitle(anchor)}  ${Dates.weekdayCn(anchor)}"
        Period.WEEK -> "${report.range.start.year}年  ${report.range.dateSpan()}"
        Period.MONTH -> Dates.monthTitle(YearMonth.from(anchor))
    }
    val subtitle = when {
        period == Period.DAY -> "共 ${report.expenses.size} 笔"
        report.overspentDays > 0 -> "${report.expenses.size} 笔 · ${report.overspentDays} 天超支"
        else -> "${report.days.size} 天 · ${report.expenses.size} 笔"
    }
    val inset = Modifier.padding(horizontal = 20.dp)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader("消费统计", subtitle) {
                ReportSwitcher(Period.entries.map { it.unitName }, period.ordinal, Modifier.width(138.dp)) {
                    period = Period.entries[it]
                    if (period.start(anchor) == period.start(today)) pinned = null
                }
            }
            Column(inset) {
                ReportNavigation(
                    title = title,
                    unit = period.unitName,
                    isCurrent = today in report.range,
                    onPrevious = { pinned = period.move(anchor, -1) },
                    onNext = {
                        val next = period.move(anchor, 1)
                        pinned = next.takeIf { period.start(it) < period.start(today) }
                    },
                    onCurrent = { pinned = null },
                )
                Spacer(Modifier.height(6.dp))
                ReportSummary(report) { detail = it }
            }
        }
        item {
            PaperCard(inset) {
                TrendPanel(report, today, lineChart, compare,
                    onChartChange = { lineChart = it },
                    onCompare = { compare = !compare },
                    onOpen = { detail = it })
            }
        }
        if (ranking.isNotEmpty()) {
            item {
                PaperCard(inset) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ChartTitle("支出构成", Modifier.weight(1f))
                            ReportSwitcher(listOf("原因", "来源"), if (bySource) 1 else 0, Modifier.width(124.dp)) {
                                bySource = it == 1
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        CompositionChart(ranking, report.totalFen) { detail = it }
                    }
                }
            }
            item {
                Row(inset, verticalAlignment = Alignment.CenterVertically) {
                    ChartTitle("支出排行", Modifier.weight(1f))
                    Text("共 ${ranking.size} 项", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(ranking, key = { it.label }) { group ->
                RankRow(group, report.totalFen) { detail = group }
            }
        }
    }
    detail?.let { group ->
        ExpenseDetails(group, onDismiss = { detail = null }, onOpenExpense = {
            detail = null
            onOpenExpense(it)
        })
    }
}

@Composable
private fun ReportSummary(report: SpendingReport, onOpen: (ExpenseGroup) -> Unit) {
    val previous = report.period.previous(report.range)
    val change = report.changeFen
    val remaining = report.budgetFen - report.totalFen
    val last = if (report.period == Period.DAY) "前一天" else "上${report.period.unitName}"
    val previousTitle = "$last ${previous.dateSpan()}"
    val comparison = when {
        report.previousFen == 0L -> "无记录"
        change == 0L -> "持平"
        else -> (if (change > 0) "多花 " else "少花 ") + Money.withSymbol(abs(change))
    }
    val warning = Color(0xFFFFB29D)
    PaperCard {
        ReportBanner {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = report.expenses.isNotEmpty(), onClickLabel = "查看本期明细") {
                            onOpen(ExpenseGroup("${report.range.dateSpan()} 总支出", report.expenses))
                        },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("总支出", style = MaterialTheme.typography.labelMedium, color = Mint)
                        if (report.expenses.isNotEmpty()) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(16.dp), tint = Mint)
                        }
                    }
                    ReportMoney(report.totalFen, 34)
                }
                report.changePercent?.let { rate ->
                    val text = when {
                        rate == 0.0 -> "持平"
                        rate > 0 -> "↑ ${percentText(rate)}"
                        else -> "↓ ${percentText(-rate)}"
                    }
                    Text("环比 $text", Modifier.widthIn(max = 120.dp)
                        .background(Color.White.copy(alpha = .1f), RoundedCornerShape(30.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                        color = if (rate > 0) warning else Mint, fontWeight = FontWeight.SemiBold,
                        autoSize = TextAutoSize.StepBased(9.sp, 12.sp), maxLines = 1)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryMetric(if (report.period == Period.DAY) "笔均" else "日均", report.averageFen)
                SummaryMetric("预算", report.budgetFen)
                SummaryMetric(if (remaining < 0L) "超支" else "结余", abs(remaining),
                    if (remaining < 0L) warning else Apricot)
            }
        }
        val colors = MaterialTheme.colorScheme
        Row(
            Modifier.fillMaxWidth()
                .clickable(enabled = report.previousFen > 0, onClickLabel = "查看上期明细") {
                    onOpen(ExpenseGroup(previousTitle, report.previousDays.flatMap { it.expenses }))
                }
                .padding(horizontal = 18.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val amount = if (report.previousFen > 0) "   ${Money.withSymbol(report.previousFen)}" else ""
            Text(previousTitle + amount, Modifier.weight(1f), color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
            Text(comparison, Modifier.widthIn(max = 125.dp), color = colors.onSurface,
                fontWeight = FontWeight.SemiBold, autoSize = TextAutoSize.StepBased(9.sp, 13.sp), maxLines = 1)
            if (report.previousFen > 0L) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(16.dp), tint = colors.outline)
            }
        }
    }
}

@Composable
private fun RowScope.SummaryMetric(label: String, fen: Long?, color: Color = Color.White) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = Mint, style = MaterialTheme.typography.labelMedium)
        if (fen == null) Text("—", color = color) else ReportMoney(fen, 16, color = color)
    }
}

@Composable
private fun ChartTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, fontWeight = FontWeight.Bold, maxLines = 1,
        autoSize = TextAutoSize.StepBased(12.sp, 17.sp))
}

@Composable
private fun TrendPanel(
    report: SpendingReport,
    today: LocalDate,
    lineChart: Boolean,
    compare: Boolean,
    onChartChange: (Boolean) -> Unit,
    onCompare: () -> Unit,
    onOpen: (ExpenseGroup) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val period = report.period
    val canCompare = lineChart && report.previousFen > 0L &&
        (period != Period.DAY || report.previousTimeSlots.take(6).any { it.totalFen > 0 })
    val title = when {
        period == Period.DAY -> "时段支出"
        period == Period.MONTH && !lineChart -> "消费日历"
        else -> "每日支出"
    }
    Column(Modifier.padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChartTitle(title, Modifier.weight(1f))
            val alternative = if (period == Period.MONTH) "日历" else "柱状图"
            ReportSwitcher(listOf("折线图", alternative), if (lineChart) 0 else 1, Modifier.width(138.dp)) {
                onChartChange(it == 0)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (period == Period.DAY) "每 4 小时 · 元" else "红色为超支 · 元",
                Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            if (canCompare) {
                Text(if (compare) "隐藏上期虚线" else "对比上期",
                    Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onCompare)
                        .padding(horizontal = 8.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.labelMedium, color = colors.primary)
            }
        }
        if (lineChart) {
            SpendingLine(report, compare && canCompare, onOpen)
        } else if (period == Period.MONTH) {
            CalendarChart(report.days, today, onOpen)
        } else {
            SpendingBars(report, today, onOpen)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            when {
                report.expenses.isEmpty() -> "这段时间没有消费记录"
                lineChart && period == Period.DAY -> "按记账时间分组，点圆点查看本期明细"
                lineChart -> "点圆点查看当天明细"
                period == Period.DAY -> "按记账时间分组，点柱子查看明细"
                period == Period.WEEK -> "点柱子查看当天明细"
                else -> "横条越长，支出越多。点日期查看明细"
            },
            style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun RankRow(group: ExpenseGroup, totalFen: Long, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val percentage = percentText(group.totalFen * 100.0 / totalFen)
    Surface(onClick = onClick, modifier = Modifier.padding(horizontal = 20.dp),
        shape = RoundedCornerShape(18.dp), color = colors.surface) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(group.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${group.expenses.size} 笔 · $percentage", style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant)
                ReportMoney(group.totalFen, 15, Modifier.widthIn(max = 110.dp), colors.onSurface)
            }
            BudgetBar(group.totalFen, totalFen, colors.primary, colors.surfaceContainerHigh, height = 5.dp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseDetails(group: ExpenseGroup, onDismiss: () -> Unit, onOpenExpense: (Expense) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.background) {
        val groups = remember(group) { LedgerState(expenses = group.expenses).historyGroups() }
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(group.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(if (groups.isEmpty()) "没有消费记录"
                    else "${group.expenses.size} 笔  ·  共 ${Money.withSymbol(group.totalFen)}",
                    style = MaterialTheme.typography.bodyMedium)
            }
            groups.forEach { (date, entries) ->
                item { SectionTitle("${date.year}年${Dates.dayTitle(date)}  ${Dates.weekdayCn(date)}") }
                items(entries, key = { it.id }) { expense ->
                    ExpenseRow(expense = expense, onClick = { onOpenExpense(expense) })
                }
            }
        }
    }
}

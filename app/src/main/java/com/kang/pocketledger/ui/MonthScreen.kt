package com.kang.pocketledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kang.pocketledger.data.*
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun MonthScreen(
    state: LedgerState,
    today: LocalDate,
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    onPickDay: (LocalDate) -> Unit,
    onEditDefaultBudget: () -> Unit,
) {
    val current = YearMonth.from(today)
    val book = remember(state, month, today) { state.monthBook(month, today) }
    var filter by rememberSaveable { mutableStateOf(DayFilter.ALL) }
    var latestFirst by rememberSaveable { mutableStateOf(true) }
    val visible = remember(book, filter, latestFirst) {
        val days = book.days.filter(filter::matches)
        if (latestFirst) days.asReversed() else days
    }
    val colors = MaterialTheme.colorScheme

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            PageHeader("月度账单", "记账 ${book.recordedDays} 天 · ${book.recordCount} 笔") {
                Row(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(colors.surface)
                        .clickable(onClickLabel = "修改每日默认预算", onClick = onEditDefaultBudget)
                        .padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.widthIn(max = 105.dp)) {
                        Text("每日默认预算", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        ReportMoney(state.defaultBudgetFen, 15, color = colors.primary)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp), tint = colors.primary)
                }
            }
            Column(Modifier.padding(horizontal = 20.dp)) {
                ReportNavigation(
                    title = Dates.monthTitle(month),
                    unit = "月",
                    isCurrent = month == current,
                    onPrevious = { onMonthChange(month.minusMonths(1)) },
                    onNext = { onMonthChange(month.plusMonths(1)) },
                    onCurrent = { onMonthChange(current) },
                )
                Spacer(Modifier.height(6.dp))
                MonthSummary(book, month == current)
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("每日账目", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { latestFirst = !latestFirst }) {
                        Text(if (latestFirst) "日期从近到远 ↓" else "日期从远到近 ↑",
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
                ReportSwitcher(
                    labels = listOf("全部 ${book.days.size}", "有支出 ${book.recordedDays}", "超支 ${book.overspendDays}"),
                    selected = filter.ordinal,
                    modifier = Modifier.fillMaxWidth(),
                ) { filter = DayFilter.entries[it] }
                Spacer(Modifier.height(14.dp))
            }
        }
        if (visible.isEmpty()) {
            item {
                PaperCard(Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        if (filter == DayFilter.OVERSPENT) "这个月没有超支的日子" else "这个月还没有支出记录",
                        Modifier.padding(20.dp), color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        itemsIndexed(visible, key = { _, day -> Dates.key(day.date) }) { index, day ->
            val top = if (index == 0) 24.dp else 0.dp
            val bottom = if (index == visible.lastIndex) 24.dp else 0.dp
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(top, top, bottom, bottom)).background(colors.surface),
            ) {
                DayLedgerRow(day, day.date == today) { onPickDay(day.date) }
                if (index != visible.lastIndex) {
                    HorizontalDivider(Modifier.padding(start = 72.dp, end = 18.dp),
                        color = colors.outlineVariant.copy(alpha = .6f))
                }
            }
        }
        if (visible.isNotEmpty()) {
            item {
                Text("点某一天可调整当天预算。超支金额会从存钱罐中扣除。",
                    Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MonthSummary(book: MonthBook, current: Boolean) {
    val warning = Color(0xFFFFB29D)
    val utilization = if (book.budgetFen <= 0L) 0.0 else book.totalFen * 100.0 / book.budgetFen
    PaperCard {
        ReportBanner {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("累计支出", style = MaterialTheme.typography.labelMedium, color = Mint)
                    Spacer(Modifier.height(4.dp))
                    ReportMoney(book.totalFen, 28)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(if (current) "存钱罐 · 含今日预计" else "存钱罐",
                        style = MaterialTheme.typography.labelMedium, color = Mint, maxLines = 1,
                        autoSize = TextAutoSize.StepBased(9.sp, 12.sp))
                    Spacer(Modifier.height(4.dp))
                    ReportMoney(book.savedFen, 28, color = if (book.savedFen < 0) warning else Apricot)
                }
            }
            BudgetBar(book.totalFen, book.budgetFen, if (book.savedFen < 0) warning else Apricot,
                Color.White.copy(alpha = .16f), height = 7.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("${book.days.size} 天预算  ${Money.withSymbol(book.budgetFen)}",
                    Modifier.weight(1f), color = Mint, autoSize = TextAutoSize.StepBased(9.sp, 13.sp), maxLines = 1)
                Text("已用 ${percentText(utilization)}", color = if (book.savedFen < 0) warning else Mint,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("超支 ${book.overspendDays} 天", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                Text("合计超支  ${Money.withSymbol(book.overspendFen)}",
                    color = if (book.overspendDays > 0) LedgerColors.current().overspend else MaterialTheme.colorScheme.onSurface,
                    autoSize = TextAutoSize.StepBased(9.sp, 14.sp), maxLines = 1, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DayLedgerRow(day: DayBook, isToday: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ledger = LedgerColors.current()
    val accent = if (day.isOverspent) ledger.overspend else ledger.saving
    val badge = when {
        isToday -> colors.primary
        day.isOverspent -> ledger.overspendSoft
        else -> colors.surfaceContainer
    }
    val prefix = if (isToday) "预计" else ""
    val result = if (day.isOverspent) "扣 ${Money.withSymbol(day.overspendFen)}" else "存 ${Money.withSymbol(day.savingFen)}"
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "修改当天预算", onClick = onClick)
            .padding(start = 16.dp, end = 12.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.width(44.dp).heightIn(min = 48.dp).background(badge, RoundedCornerShape(14.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("${day.date.dayOfMonth}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = if (isToday) colors.onPrimary else if (day.isOverspent) accent else colors.onSurface)
            Text(if (isToday) "今天" else Dates.weekdayCn(day.date), style = MaterialTheme.typography.labelSmall,
                color = if (isToday) colors.onPrimary else colors.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(if (day.expenses.isEmpty()) "没有消费" else "${day.expenses.size} 笔消费",
                fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
            Text("预算 ${Money.withSymbol(day.budgetFen)}", color = colors.onSurfaceVariant,
                autoSize = TextAutoSize.StepBased(9.sp, 12.sp), maxLines = 1)
        }
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1.15f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            ReportMoney(day.totalFen, 16, color = colors.onSurface)
            Text("$prefix$result", color = accent, autoSize = TextAutoSize.StepBased(9.sp, 12.sp), maxLines = 1)
        }
        Spacer(Modifier.width(4.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(17.dp), tint = colors.outline)
    }
}

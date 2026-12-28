package com.kang.pocketledger.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kang.pocketledger.R
import com.kang.pocketledger.data.*
import java.time.LocalDate

@Composable
fun TodayScreen(
    state: LedgerState,
    today: LocalDate,
    onEditBudget: (LocalDate) -> Unit,
    onOpenExpense: (Expense) -> Unit,
    onSettings: () -> Unit,
    onMonth: () -> Unit,
    onAdd: () -> Unit,
) {
    val book = remember(state, today) { state.dayBook(today) }
    val saved = remember(state, today) { state.savedUntil(today) + book.savingFen }
    val edges = Modifier.padding(horizontal = 20.dp)
    val c = MaterialTheme.colorScheme
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            PageHeader("小钱罐", "${today.year}年${Dates.dayTitle(today)}  ${Dates.weekdayCn(today)}") {
                IconButton(onSettings, Modifier.background(c.surface, CircleShape)) {
                    Icon(painterResource(R.drawable.line_settings), "设置", tint = c.onSurface)
                }
            }
        }
        item { BudgetHero(book, edges) { onEditBudget(today) } }
        item {
            Row(edges.padding(top = 6.dp, bottom = 8.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(c.surface).clickable(onClick = onMonth).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.background(c.secondaryContainer, CircleShape).size(42.dp), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.line_coin), null, tint = c.secondary)
                }
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text("本月存钱罐", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (book.isOverspent) "今日预计扣出 ${Money.withSymbol(book.overspendFen)}"
                        else "今日预计存入 ${Money.withSymbol(book.savingFen)}",
                        style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(Money.withSymbol(saved), fontSize = 19.sp, letterSpacing = (-0.4).sp,
                        fontWeight = FontWeight.Bold, color = if (saved >= 0) c.primary else c.error)
                    Text("含今日预计", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                }
                Icon(painterResource(R.drawable.line_arrow), null, Modifier.padding(start = 6.dp).size(16.dp),
                    tint = c.onSurfaceVariant)
            }
        }
        item { SectionTitle("今日账单", edges, "${book.expenses.size} 笔") }
        if (book.expenses.isEmpty()) {
            item {
                EmptyHint("今天还没有账单", "点这里记下第一笔支出",
                    edges.clip(RoundedCornerShape(24.dp)).clickable(onClick = onAdd))
            }
        } else {
            items(book.expenses.asReversed(), key = { it.id }) { expense ->
                ExpenseRow(expense, { onOpenExpense(expense) }, edges)
            }
        }
        item {
            Text("每天零点结算，结余存入罐中，超支从罐中扣除。", modifier = edges.padding(top = 8.dp),
                style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
        }
    }
}

@Composable
private fun BudgetHero(book: DayBook, modifier: Modifier, onBudget: () -> Unit) {
    val contrast = if (book.isOverspent) Color(0xFFFFBCA8) else Apricot
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
        .background(Brush.linearGradient(heroColors()))
        .clickable(onClickLabel = "修改今日预算", onClick = onBudget).padding(horizontal = 22.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("今日已花", color = Mint, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                BasicText(Money.withSymbol(book.totalFen), modifier = Modifier.fillMaxWidth().height(62.dp),
                    style = TextStyle(color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = (-1.3).sp),
                    maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 46.sp))
                val pct = book.totalFen * 100.0 / book.budgetFen
                Text("已用预算 ${"%.1f".format(java.util.Locale.CHINA, pct).removeSuffix(".0")}%",
                    fontSize = 12.sp, color = Mint)
            }
            Image(painterResource(jarDrawable()), null, Modifier.fillMaxWidth(0.36f).aspectRatio(1f))
        }
        Spacer(Modifier.height(14.dp))
        BudgetBar(book.totalFen, book.budgetFen, contrast, Color.White.copy(alpha = 0.18f))
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("今日预算", color = Mint, fontSize = 13.sp)
                    Icon(painterResource(R.drawable.line_edit), null, Modifier.padding(start = 5.dp).size(13.dp), tint = Mint)
                }
                Text(Money.withSymbol(book.budgetFen), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(if (book.isOverspent) "今日超支" else "今日剩余", color = Mint, fontSize = 13.sp)
                Text(Money.withSymbol(if (book.isOverspent) book.overspendFen else book.remainderFen),
                    color = contrast, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

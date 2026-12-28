package com.kang.pocketledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kang.pocketledger.R
import com.kang.pocketledger.data.*

@Composable
fun PageHeader(title: String, subtitle: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp))
        }
        actions()
    }
}

@Composable
fun PaperCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surface),
        content = content)
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun BudgetBar(usedFen: Long, budgetFen: Long, fill: Color, track: Color,
              modifier: Modifier = Modifier, height: Dp = 7.dp) {
    val fraction = if (budgetFen <= 0) 0f else (usedFen.toFloat() / budgetFen).coerceIn(0f, 1f)
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(CircleShape).background(fill))
    }
}

// 图标只是辅助辨识，统计分组始终以用户的实际标签为准。
private fun expenseIcon(reason: String) = when {
    reason.any { it in "茶咖饮奶" } -> R.drawable.line_coffee
    reason.contains("水果") -> R.drawable.line_leaf
    reason.any { it in "饭餐食面菜吃果" } -> R.drawable.line_meal
    reason.any { it in "车铁交行油" } -> R.drawable.line_transit
    reason.any { it in "买购品衣物" } -> R.drawable.line_shopping
    reason.any { it in "医药健" } -> R.drawable.line_leaf
    else -> R.drawable.line_wallet
}

@Composable
fun ExpenseRow(expense: Expense, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val icon = expenseIcon(expense.reason)
    val (bg, ink) = when (icon) {
        R.drawable.line_meal, R.drawable.line_coffee -> c.secondaryContainer to c.secondary
        R.drawable.line_transit, R.drawable.line_shopping -> c.tertiaryContainer to c.tertiary
        else -> c.primaryContainer to c.primary
    }
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).background(bg, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(22.dp), tint = ink)
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(expense.reason, fontWeight = FontWeight.Medium, color = c.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            val time = if (expense.createdAt > 0) Dates.timeOf(expense.createdAt) else "时间未知"
            Text("$time  ·  ${Source.label(expense.source)}", style = MaterialTheme.typography.labelSmall,
                color = c.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
        Text(Money.withSymbol(expense.amountFen), fontSize = 18.sp, letterSpacing = (-0.3).sp,
            fontWeight = FontWeight.SemiBold, color = c.onSurface, maxLines = 1)
    }
}

@Composable
fun EmptyHint(title: String, hint: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    PaperCard(modifier) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(48.dp).background(c.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.line_receipt), null, tint = c.primary)
            }
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp))
        }
    }
}

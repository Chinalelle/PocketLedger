package com.kang.pocketledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import com.kang.pocketledger.data.Source
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kang.pocketledger.data.Dates
import com.kang.pocketledger.data.Expense
import com.kang.pocketledger.data.LedgerState
import com.kang.pocketledger.data.Money
import java.time.LocalDate

/** 历史页：所有消费按天倒序排开，点开可改可删。 */
@Composable
fun HistoryScreen(
    state: LedgerState,
    today: LocalDate,
    onOpenExpense: (Expense) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf<String?>(null) }
    var recent by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val groups = remember(state.expenses, query, source, recent, today) {
        state.historyGroups(query, source, if (recent) today.minusDays(6) else null)
    }
    val count = groups.sumOf { it.second.size }
    val totalFen = groups.sumOf { (_, list) -> list.sumOf { it.amountFen } }
    val colors = MaterialTheme.colorScheme

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            PageHeader(
                title = "历史记录",
                subtitle = if (state.expenses.isEmpty()) "还没有记录"
                else "共 $count 笔 · 合计 ${Money.withSymbol(totalFen)}",
            )
        }

        if (state.expenses.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("查原因、来源、日期或金额") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = if (query.isEmpty()) null else ({
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "清空搜索")
                        }
                    }),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = colors.surface,
                        unfocusedBorderColor = colors.surface, focusedContainerColor = colors.surface),
                )
            }
        }

        if (state.expenses.isNotEmpty()) {
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    item { FilterChip(recent, { recent = !recent }, { Text("近 7 天") }, shape = RoundedCornerShape(40)) }
                    items(listOf(Source.MANUAL, Source.WIDGET, Source.WECHAT, Source.ALIPAY)) { s ->
                        FilterChip(source == s, { source = if (source == s) null else s },
                            { Text(Source.label(s)) }, shape = RoundedCornerShape(40))
                    }
                }
            }
        }
        if (groups.isEmpty()) {
            item {
                if (state.expenses.isEmpty()) {
                    EmptyHint("这里还很干净", "每一笔都会按日期归好", Modifier.padding(horizontal = 20.dp))
                } else {
                    EmptyHint("没有匹配的账单", "试试换个关键词，或取消筛选", Modifier.padding(horizontal = 20.dp))
                }
            }
        } else {
            groups.forEach { (date, list) ->
                item(key = "h-${Dates.key(date)}") {
                    DayGroupHeader(
                        date = date,
                        totalFen = list.sumOf { it.amountFen },
                        today = today,
                        count = list.size,
                    )
                }
                items(list, key = { it.id }) { expense ->
                    ExpenseRow(
                        expense = expense,
                        onClick = { onOpenExpense(expense) },
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
            }
            item {
                Text(
                    text = "点任意一笔可以改金额、改原因，或者删掉。",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun DayGroupHeader(
    date: LocalDate,
    totalFen: Long,
    today: LocalDate,
    count: Int,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (date.year == today.year) "${Dates.dayTitle(date)}  ${Dates.weekdayCn(date)}"
                else "${date.year}年${Dates.dayTitle(date)}",
            style = MaterialTheme.typography.titleSmall,
            color = colors.onBackground,
        )
        if (date == today) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "今天",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onPrimaryContainer,
                modifier = Modifier
                    .background(colors.primaryContainer, RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Text(
            text = "$count 笔",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = Money.withSymbol(totalFen),
            style = MaterialTheme.typography.titleSmall,
            color = colors.onBackground,
        )
    }
}

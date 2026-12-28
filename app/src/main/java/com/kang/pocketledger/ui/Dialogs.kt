package com.kang.pocketledger.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kang.pocketledger.data.Dates
import com.kang.pocketledger.data.Expense
import com.kang.pocketledger.data.Money
import java.time.LocalDate

/**
 * 设置某天的预算。
 * 「只改这一天」是日常用法；想整体调高/调低就用「每天默认」。
 */
@Composable
fun BudgetDialog(
    date: LocalDate,
    currentFen: Long,
    isCustom: Boolean,
    defaultFen: Long,
    onDismiss: () -> Unit,
    onConfirm: (amountFen: Long, asDefault: Boolean) -> Unit,
    onReset: () -> Unit,
    defaultOnly: Boolean = false,
) {
    var text by rememberSaveable { mutableStateOf(Money.plain(currentFen).replace(",", "")) }
    var asDefault by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(if (defaultOnly) "每日默认预算" else "设置预算", fontWeight = FontWeight.Bold)
                Text(
                    text = if (defaultOnly) "已单独设置预算的日期不受影响" else "${Dates.dayTitle(date)} ${Dates.weekdayCn(date)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "结余会存进罐中，超支会从罐中扣除。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = sanitizeAmount(it)
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("每日预算") },
                    prefix = { Text("¥") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (error != null) {
                    Text(
                        text = error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (!defaultOnly) ScopeOption(
                    selected = !asDefault,
                    title = "只设置这一天",
                    subtitle = "其它日子仍用默认预算 ${Money.withSymbol(defaultFen)}",
                    onClick = { asDefault = false },
                )
                if (!defaultOnly) ScopeOption(
                    selected = asDefault,
                    title = "设为每天的默认预算",
                    subtitle = "所有没有单独设置过的日子都改成这个数",
                    onClick = { asDefault = true },
                )
                if (isCustom) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = onReset) {
                        Text("恢复为默认 ${Money.withSymbol(defaultFen)}")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val fen = Money.parse(text)
                if (fen == null || fen <= 0) {
                    error = "填一个大于 0 的金额"
                } else {
                    onConfirm(fen, defaultOnly || asDefault)
                }
            }) { Text("保存", fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
        shape = RoundedCornerShape(26.dp),
    )
}

@Composable
private fun ScopeOption(
    selected: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(6.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 删除一笔记录前的确认。 */
@Composable
fun DeleteExpenseDialog(
    expense: Expense,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("删除这笔记录？") },
        text = {
            Column {
                Text("「${expense.reason}」 ${Money.withSymbol(expense.amountFen)}")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "当天的支出和存钱罐余额会重新计算。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("删除", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        shape = RoundedCornerShape(26.dp),
    )
}

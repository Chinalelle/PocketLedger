package com.kang.pocketledger.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kang.pocketledger.R
import com.kang.pocketledger.data.*
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseScreen(
    existing: Expense?, copy: Expense?, initialAmount: String, fromWidget: Boolean,
    onDismiss: () -> Unit,
    onSave: (LocalDate, String, Long) -> Unit,
    onDelete: () -> Unit, onCopy: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val initial = existing ?: copy
    var reason by rememberSaveable { mutableStateOf(initial?.reason.orEmpty()) }
    var amount by rememberSaveable {
        mutableStateOf(initial?.let { Money.plain(it.amountFen).replace(",", "") } ?: initialAmount)
    }
    val today = Dates.today()
    var date by rememberSaveable { mutableStateOf(existing?.let { Dates.parse(it.date) } ?: today) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    val amountFocus = remember { FocusRequester() }
    val tags = Ledger.state.tags
    val fen = Money.parse(amount)
    val valid = fen != null && fen > 0
    BackHandler(onBack = onDismiss)
    LaunchedEffect(Unit) { if (amount.isEmpty()) amountFocus.requestFocus() }
    Surface(Modifier.fillMaxSize(), color = c.background, contentColor = c.onBackground) {
        Box(contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 620.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onDismiss) { Icon(Icons.Default.Close, "取消") }
                    Text(when {
                        existing != null -> "修改账单"
                        fromWidget -> "小组件记账"
                        copy != null -> "再记一笔"
                        else -> "记一笔"
                    }, modifier = Modifier.weight(1f), fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    if (existing != null) {
                        IconButton(onCopy) { Icon(painterResource(R.drawable.line_copy), "复制到今天", tint = c.primary) }
                        TextButton(onDelete) { Text("删除", color = c.error) }
                    }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    PaperCard {
                        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("支出金额", fontSize = 14.sp, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                                Row(Modifier.clip(CircleShape).background(c.surfaceContainer).clickable { pickDate = true }
                                    .padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(R.drawable.line_calendar), "选择日期", Modifier.size(16.dp), tint = c.primary)
                                    val prefix = when {
                                        date == today -> "今天 · "
                                        date.year != today.year -> "${date.year}年"
                                        else -> ""
                                    }
                                    Text(prefix + Dates.dayTitle(date), Modifier.padding(start = 6.dp),
                                        fontSize = 13.sp, color = c.primary)
                                }
                            }
                            Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("¥", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = c.primary)
                                Spacer(Modifier.width(10.dp))
                                BasicTextField(amount, { amount = sanitizeAmount(it) },
                                    modifier = Modifier.weight(1f).focusRequester(amountFocus), singleLine = true,
                                    textStyle = TextStyle(fontSize = if (amount.length > 8) 34.sp else 44.sp,
                                        fontWeight = FontWeight.Bold, color = c.onSurface),
                                    cursorBrush = SolidColor(c.primary),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                    decorationBox = { inner ->
                                        if (amount.isEmpty()) Text("0.00", fontSize = 44.sp, fontWeight = FontWeight.Bold,
                                            color = c.outlineVariant)
                                        inner()
                                    })
                            }
                            HorizontalDivider(color = c.outlineVariant)
                            TextField(reason, { reason = it.take(30) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                                placeholder = { Text("选择下方标签，或填写消费原因", fontSize = 14.sp) },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                colors = TextFieldDefaults.colors(focusedContainerColor = c.surface,
                                    unfocusedContainerColor = c.surface, unfocusedIndicatorColor = c.surface))
                        }
                    }
                    if (tags.isNotEmpty()) {
                        SectionTitle("快捷标签")
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            tags.forEach { tag ->
                                val selected = reason == tag
                                Text(tag, modifier = Modifier.clip(RoundedCornerShape(15.dp))
                                    .background(if (selected) c.primary else c.surface)
                                    .clickable { reason = tag }.padding(horizontal = 18.dp, vertical = 12.dp),
                                    color = if (selected) c.onPrimary else c.onSurface, fontSize = 15.sp)
                            }
                        }
                    }
                    if (fromWidget) Text("保存后会清空桌面金额，取消则保留。", style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                }
                Button(onClick = { if (valid) onSave(date, reason, checkNotNull(fen)) },
                    enabled = valid, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
                        .height(54.dp), shape = RoundedCornerShape(18.dp)) {
                    Text(if (existing == null) "记账完毕" else "保存修改", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    if (pickDate) {
        // Material 日历以 UTC 零点为单位，直接用 epochDay 避免本地时区偏移。
        val dayMs = 86_400_000L
        val picker = rememberDatePickerState(initialSelectedDateMillis = date.toEpochDay() * dayMs,
            yearRange = 1900..today.year, selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today.toEpochDay() * dayMs
            })
        DatePickerDialog(onDismissRequest = { pickDate = false },
            confirmButton = { TextButton({
                picker.selectedDateMillis?.let { date = LocalDate.ofEpochDay(it / dayMs) }
                pickDate = false
            }) { Text("确定") } },
            dismissButton = { TextButton({ pickDate = false }) { Text("取消") } }) {
            DatePicker(picker, title = null, headline = null, showModeToggle = false)
        }
    }
}

internal fun sanitizeAmount(raw: String): String {
    val digits = raw.replace('。', '.').replace('，', '.').filter { it in '0'..'9' || it == '.' }
    val yuan = digits.substringBefore('.').take(7)
    if ('.' !in digits) return yuan
    return yuan.ifEmpty { "0" } + "." + digits.substringAfter('.').replace(".", "").take(2)
}

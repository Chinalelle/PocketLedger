package com.kang.pocketledger.ui

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kang.pocketledger.R
import com.kang.pocketledger.data.Ledger
import com.kang.pocketledger.data.Money
import com.kang.pocketledger.data.Source
import com.kang.pocketledger.notify.AutoLog
import com.kang.pocketledger.notify.PayNotificationListener
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun isNotificationAccessGranted(context: Context): Boolean =
    context.getSystemService(NotificationManager::class.java)?.isNotificationListenerAccessGranted(
        ComponentName(context, PayNotificationListener::class.java),
    ) == true

private fun openNotificationAccessSettings(context: Context) {
    // HyperOS 的部分版本只响应指定组件名，最后保留应用详情作为兜底。
    val candidates = listOf(
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        Intent().setComponent(
            ComponentName(
                "com.android.settings",
                "com.android.settings.Settings\$NotificationAccessSettingsActivity",
            ),
        ),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()),
    )
    for (intent in candidates) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isSuccess) return
    }
}

@Composable
internal fun SettingsAutoBook() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val colors = MaterialTheme.colorScheme
    val enabled = Ledger.state.autoBook
    val entries = AutoLog.entries
    var clearLogs by rememberSaveable { mutableStateOf(false) }
    var granted by remember(context) { mutableStateOf(isNotificationAccessGranted(context)) }
    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = isNotificationAccessGranted(context)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        SettingsHeading("自动记录支付")
                        SettingsNote("从微信和支付宝的支付通知识别支出。")
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = Ledger::setAutoBook,
                        modifier = Modifier.semantics { contentDescription = "自动记录支付" },
                    )
                }
                HorizontalDivider(color = colors.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        if (granted) Icons.Default.CheckCircle else Icons.Default.Notifications,
                        null, Modifier.size(18.dp), tint = colors.primary,
                    )
                    Text(
                        if (granted) "通知使用权已开启" else "通知使用权未开启",
                        style = MaterialTheme.typography.titleSmall, color = colors.primary,
                    )
                }
                if (granted) {
                    SettingsNote(
                        if (enabled) "会自动跳过收款、退款和红包。已记的支出可在账本中修改或删除。"
                        else "自动记账已暂停。若要同时停止读取通知和记录诊断日志，请在系统设置中关闭通知使用权。",
                    )
                    TextButton(onClick = { openNotificationAccessSettings(context) }) { Text("管理通知使用权") }
                } else {
                    val name = stringResource(R.string.app_name)
                    SettingsNote("在系统设置中允许「$name」读取通知。小米手机上，这项权限叫「读取、回复和控制通知」。")
                    Button(
                        onClick = { openNotificationAccessSettings(context) },
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("去开启通知使用权") }
                }
            }
        }
        item {
            SettingsCard {
                SettingsHeading("支付通知诊断")
                SettingsNote("本机保留最近 30 条相关通知和识别结果。漏记时，请检查支付应用能否发送通知，以及系统是否限制了后台运行。")
                if (entries.isEmpty()) {
                    SettingsNote("还没有收到支付通知。")
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsNote("点开可查看原文", Modifier.weight(1f))
                        TextButton(onClick = { clearLogs = true }) { Text("清空日志", color = colors.error) }
                    }
                }
            }
        }
        items(entries) { entry -> LogRow(entry) }
    }
    if (clearLogs) {
        AlertDialog(
            onDismissRequest = { clearLogs = false },
            title = { Text("清空诊断日志？") },
            text = { Text("将删除本机保留的支付通知和识别结果，已记的账单会保留。") },
            confirmButton = {
                TextButton(onClick = {
                    AutoLog.clear()
                    clearLogs = false
                }) { Text("清空", color = colors.error) }
            },
            dismissButton = { TextButton(onClick = { clearLogs = false }) { Text("取消") } },
        )
    }
}

private val logClock = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")

@Composable
private fun LogRow(entry: AutoLog.Entry) {
    val colors = MaterialTheme.colorScheme
    val ledger = LedgerColors.current()
    val saved = entry.result == "已记账"
    val time = remember(entry.at) { Instant.ofEpochMilli(entry.at).atZone(ZoneId.systemDefault()).format(logClock) }
    val raw = listOf(entry.title, entry.body).filter(String::isNotBlank).joinToString("\n")
    var showRaw by remember(entry) { mutableStateOf(false) }
    PaperCard {
        Column(
            Modifier.fillMaxWidth().clickable(enabled = raw.isNotEmpty()) { showRaw = !showRaw }
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val source = when (entry.source) {
                    Source.WECHAT, Source.ALIPAY -> Source.label(entry.source)
                    else -> AutoLog.labelOf(entry.pkg)
                }
                Text(source, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                entry.amountFen?.let {
                    Text(Money.withSymbol(it), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                if (raw.isNotEmpty()) {
                    Icon(
                        if (showRaw) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        if (showRaw) "收起原文" else "查看原文", tint = colors.onSurfaceVariant,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    entry.result,
                    modifier = Modifier.weight(1f, fill = false)
                        .background(if (saved) ledger.savingSoft else ledger.overspendSoft, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (saved) ledger.saving else ledger.overspend,
                )
                SettingsNote(time)
            }
            if (showRaw) SettingsNote(raw)
        }
    }
}

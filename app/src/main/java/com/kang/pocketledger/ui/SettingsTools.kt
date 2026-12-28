package com.kang.pocketledger.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.ContentResolver
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.descendants
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kang.pocketledger.R
import com.kang.pocketledger.data.Dates
import com.kang.pocketledger.data.Expense
import com.kang.pocketledger.data.ExpenseCsv
import com.kang.pocketledger.data.Ledger
import com.kang.pocketledger.widget.QuickEntryProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SettingsTools(onChooseTags: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        WidgetCard(onChooseTags)
        ExportCard()
        UpdateCard()
    }
}

@Composable
private fun WidgetCard(onChooseTags: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val tags = Ledger.state.tags
    val preset = ThemePreferences.current
    val emptyLabel = stringResource(R.string.widget_fill)
    val manager = remember(context) { AppWidgetManager.getInstance(context) }
    var manual by remember(manager) {
        mutableStateOf(!runCatching { manager.isRequestPinAppWidgetSupported }.getOrDefault(false))
    }
    SettingsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingsHeading("桌面小组件", Modifier.weight(1f))
            Text(
                "4 × 2", style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.background(colors.primaryContainer, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                color = colors.onPrimaryContainer,
            )
        }

        // 与桌面使用同一份布局。这里仅做预览，避免用户误操作产生真实账单。
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.widget_entry, android.widget.FrameLayout(ctx), false) as ViewGroup).apply {
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    descendants.forEach {
                        it.isClickable = false
                        it.isFocusable = false
                    }
                    requireViewById<TextView>(R.id.widget_status).text = "桌面预览"
                }
            },
            modifier = Modifier.fillMaxWidth().height(156.dp).clearAndSetSemantics {},
            update = { preview ->
                com.kang.pocketledger.widget.WidgetAppearance.preview(preview, preset)
                val ids = intArrayOf(R.id.widget_tag_1, R.id.widget_tag_2, R.id.widget_tag_3)
                ids.forEachIndexed { index, id ->
                    preview.requireViewById<TextView>(id).text =
                        tags.getOrNull(index) ?: emptyLabel
                }
            },
        )
        SettingsNote("前三个标签会显示在桌面。输入金额后，点标签即可记账。点更多「•••」可带着金额回到应用，补填标签后保存。")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!manual) {
                Button(
                    onClick = {
                        // 只有桌面同意处理请求，仍需用户在系统弹窗中确认放置。
                        manual = !runCatching {
                            manager.requestPinAppWidget(
                                ComponentName(context, QuickEntryProvider::class.java), null, null,
                            )
                        }.getOrDefault(false)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Text("添加到桌面", Modifier.padding(start = 4.dp))
                }
            }
            TextButton(onClick = onChooseTags) { Text("调整标签") }
        }
        if (manual) {
            val name = stringResource(R.string.app_name)
            SettingsNote("长按桌面空白处，打开「小组件」，找到「$name」并拖到桌面。")
        }
    }
}

@Composable
private fun ExportCard(export: ExpenseExportViewModel = viewModel()) {
    val context = LocalContext.current
    val expenses = Ledger.state.expenses
    val name = stringResource(R.string.app_name)
    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) export.save(context.contentResolver, uri, expenses)
    }
    var missingPicker by remember { mutableStateOf(false) }
    SettingsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingsHeading("支出明细", Modifier.weight(1f))
            FilledTonalButton(
                enabled = expenses.isNotEmpty() && !export.saving,
                shape = RoundedCornerShape(16.dp),
                onClick = {
                    missingPicker = runCatching {
                        createFile.launch("$name-支出-${Dates.today()}.csv")
                    }.isFailure
                },
            ) { Text(if (export.saving) "导出中…" else "导出 CSV") }
        }
        SettingsNote(
            if (expenses.isEmpty()) "记下第一笔支出后，即可导出明细。"
            else "共 ${expenses.size} 笔，包含日期、时间、标签或事由、金额和来源，可用 WPS 或 Excel 查看。",
        )
        val feedback = if (missingPicker) "无法打开文件选择器，请检查系统文件管理器。" else export.result
        feedback?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Lock, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            SettingsNote("记账在本机完成。导出的文件不含通知原文，请选择可信的保存位置。")
        }
    }
}

/** 文件写入独立于页面生命周期，切换标签或旋转屏幕不会截断正在导出的文件。 */
internal class ExpenseExportViewModel : ViewModel() {
    var saving by mutableStateOf(false)
        private set
    var result by mutableStateOf<String?>(null)
        private set

    fun save(resolver: ContentResolver, uri: Uri, expenses: List<Expense>) {
        if (saving) return
        saving = true
        result = null
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    checkNotNull(resolver.openOutputStream(uri, "wt")).bufferedWriter(Charsets.UTF_8).use {
                        ExpenseCsv.write(it, expenses)
                    }
                }
                result = "已导出 ${expenses.size} 笔支出"
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                result = "导出未完成，请检查保存位置和剩余空间。"
            } finally {
                saving = false
            }
        }
    }
}

package com.kang.pocketledger.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper

class QuickEntryProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action?.startsWith(QuickEntryWidget.KEY_ACTION) == true) {
            QuickEntryWidget.press(context, intent) { id, revision ->
                // 每次按键立即写入，短时间内连续输入时只重绘最新读数，减少桌面布局更新。
                val pending = goAsync()
                Handler(Looper.getMainLooper()).postDelayed({
                    try {
                        if (WidgetStore(context, id).draft == revision) {
                            QuickEntryWidget.display(context, id, revision)
                        }
                    } finally {
                        pending.finish()
                    }
                }, 75)
            }
        } else {
            super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { QuickEntryWidget.render(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        QuickEntryWidget.render(context, manager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetStore(context, it).clear() }
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        // 从系统备份恢复时实例编号可能改变。保留金额，更换实例标识和草稿版本。
        val drafts = oldWidgetIds.map { WidgetStore(context, it).draft }
        onDeleted(context, oldWidgetIds)
        newWidgetIds.forEachIndexed { index, id ->
            val amount = drafts.getOrNull(index)?.amount ?: return@forEachIndexed
            WidgetStore(context, id).apply {
                ensureInstance()
                update(WidgetDraft.create(id, amount))
            }
        }
    }
}

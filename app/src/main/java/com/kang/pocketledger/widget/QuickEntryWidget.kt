package com.kang.pocketledger.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.annotation.MainThread
import com.kang.pocketledger.MainActivity
import com.kang.pocketledger.R
import com.kang.pocketledger.data.Dates
import com.kang.pocketledger.data.Ledger
import com.kang.pocketledger.data.Money
import com.kang.pocketledger.data.Source
import java.time.LocalDate

/** 广播、Activity 和标签变更都在主线程串行处理。桌面上的每个实例各有一份未入账草稿。 */
@MainThread
object QuickEntryWidget {
    internal const val KEY_ACTION = "com.kang.pocketledger.widget.KEY."
    private const val OPEN_ACTION = "com.kang.pocketledger.widget.OPEN"
    private const val INSTANCE = "instance"
    private const val TAG = "tag"
    private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    private val keys = listOf(
        R.id.widget_key_0, R.id.widget_key_1, R.id.widget_key_2, R.id.widget_key_3,
        R.id.widget_key_4, R.id.widget_key_5, R.id.widget_key_6, R.id.widget_key_7,
        R.id.widget_key_8, R.id.widget_key_9,
    ).mapIndexed { index, id -> id to index.toString() } + listOf(
        R.id.widget_key_decimal to ".",
        R.id.widget_key_delete to WidgetDraft.BACKSPACE,
    )
    private val tags = listOf(R.id.widget_tag_1, R.id.widget_tag_2, R.id.widget_tag_3)

    /** 入口只接受本机已绑定实例。金额不经 Intent 传递，读取最后一次按键后的草稿。 */
    fun open(context: Context, intent: Intent): WidgetDraft? {
        if (intent.action != OPEN_ACTION) return null
        val store = verifiedStore(context, intent) ?: return null
        if (!isBound(context, store.id)) return null
        return store.draft
    }

    fun save(context: Context, token: String, date: LocalDate, reason: String, amountFen: Long): Boolean {
        val id = token.substringBefore(':').toIntOrNull() ?: return false
        val store = WidgetStore(context, id)
        if (store.draft?.token != token || !isBound(context, id)) return false
        val next = WidgetDraft.create(id)
        // 同一个 SharedPreferences.Editor 落盘，避免记账成功但旧金额仍然留在桌面。
        Ledger.addExpense(date, reason, amountFen, Source.WIDGET) { store.write(next, it) }
            ?: return false
        val message = context.getString(R.string.widget_done, Money.withSymbol(amountFen))
        display(context, id, next, message)
        return true
    }

    fun refresh(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        manager.getAppWidgetIds(ComponentName(context, QuickEntryProvider::class.java))
            .forEach { render(context, manager, it) }
    }

    private fun isBound(context: Context, id: Int) =
        AppWidgetManager.getInstance(context).getAppWidgetInfo(id)?.provider ==
            ComponentName(context, QuickEntryProvider::class.java)

    private fun verifiedStore(context: Context, intent: Intent): WidgetStore? {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return null
        val instance = intent.getStringExtra(INSTANCE) ?: return null
        return WidgetStore(context, id).takeIf { it.instance == instance }
    }

    internal fun press(context: Context, intent: Intent, renderAmount: (Int, WidgetDraft) -> Unit) {
        val store = verifiedStore(context, intent) ?: return
        val draft = store.draft ?: return
        val key = intent.action?.removePrefix(KEY_ACTION) ?: return
        if (key.startsWith(TAG)) {
            val index = key.removePrefix(TAG).toIntOrNull() ?: return
            val tag = intent.getStringExtra(TAG) ?: return
            // 桌面启动器仍显示旧标签时，不能按新位置误记为另一类。
            if (index !in tags.indices || Ledger.state.tags.getOrNull(index) != tag) {
                render(context, AppWidgetManager.getInstance(context), store.id)
                return
            }
            val fen = draft.positiveFen
            if (fen == null) {
                display(context, store.id, draft, context.getString(R.string.widget_need_amount))
            } else if (!save(context, draft.token, Dates.today(), tag, fen)) {
                display(context, store.id, draft, context.getString(R.string.widget_not_saved))
            }
        } else {
            val revised = draft.press(key)
            if (revised == draft) return
            store.update(revised)
            renderAmount(store.id, revised)
        }
    }

    /** 按键时只更新读数和状态，避免每输入一位都重新创建全部 PendingIntent。 */
    internal fun display(context: Context, id: Int, draft: WidgetDraft, message: String? = null) {
        val views = RemoteViews(context.packageName, R.layout.widget_entry)
        bindAmount(context, views, draft, message)
        AppWidgetManager.getInstance(context).partiallyUpdateAppWidget(id, views)
    }

    private fun bindAmount(context: Context, views: RemoteViews, draft: WidgetDraft, message: String? = null) {
        val amount = context.getString(R.string.widget_amount, draft.amount.ifEmpty { "0.00" })
        views.setTextViewText(R.id.widget_amount, amount)
        views.setTextViewText(R.id.widget_status, message ?: context.getString(R.string.widget_title))
    }

    internal fun render(context: Context, manager: AppWidgetManager, id: Int) {
        val store = WidgetStore(context, id)
        val instance = store.ensureInstance()
        val views = RemoteViews(context.packageName, R.layout.widget_entry)
        bindAmount(context, views, store.draft ?: return)
        WidgetAppearance.bind(context, views)

        fun Intent.forWidget() = putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(INSTANCE, instance)

        // PendingIntent 不按 extras 区分，实例号用作 requestCode，按键和标签分别进入 action 与 identifier。
        fun button(key: String, tag: String? = null): PendingIntent {
            val intent = Intent(context, QuickEntryProvider::class.java).forWidget()
                .setAction(KEY_ACTION + key)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            if (tag != null) {
                intent.identifier = tag
                intent.putExtra(TAG, tag)
            }
            return PendingIntent.getBroadcast(context, id, intent, FLAGS)
        }

        val open = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).forWidget()
                .setAction(OPEN_ACTION)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            FLAGS,
        )
        views.setOnClickPendingIntent(R.id.widget_more, open)
        keys.forEach { (view, key) -> views.setOnClickPendingIntent(view, button(key)) }
        tags.forEachIndexed { index, view ->
            val tag = Ledger.state.tags.getOrNull(index)
            views.setTextViewText(view, tag ?: context.getString(R.string.widget_fill))
            val description = if (tag != null) context.getString(R.string.widget_save, tag)
                else context.getString(R.string.widget_more)
            views.setContentDescription(view, description)
            views.setOnClickPendingIntent(view, if (tag == null) open else button(TAG + index, tag))
        }
        manager.updateAppWidget(id, views)
    }
}

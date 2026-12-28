package com.kang.pocketledger.widget

import android.content.Context
import android.content.SharedPreferences
import com.kang.pocketledger.data.Ledger
import java.util.UUID
import androidx.core.content.edit

/** 组件实例的入口标识在重新添加时更换；每一次金额修改另换草稿版本。 */
internal class WidgetStore(context: Context, val id: Int) {
    private val prefs = context.getSharedPreferences(Ledger.PREFS_NAME, Context.MODE_PRIVATE)
    private val instanceKey = "widget_${id}_instance"
    private val tokenKey = "widget_${id}_token"
    private val amountKey = "widget_${id}_amount"

    val instance: String? get() = prefs.getString(instanceKey, null)
    val draft: WidgetDraft?
        get() {
            val token = prefs.getString(tokenKey, null) ?: return null
            return WidgetDraft(token, prefs.getString(amountKey, "").orEmpty())
        }

    fun ensureInstance(): String {
        val instance = instance ?: UUID.randomUUID().toString()
        if (draft == null || this.instance == null) {
            prefs.edit {
                putString(instanceKey, instance)
                write(WidgetDraft.create(id), this)
            }
        }
        return instance
    }

    fun write(draft: WidgetDraft, editor: SharedPreferences.Editor) {
        editor.putString(tokenKey, draft.token).putString(amountKey, draft.amount)
    }

    fun update(draft: WidgetDraft) {
        prefs.edit { write(draft, this) }
    }

    fun clear() {
        prefs.edit { remove(instanceKey).remove(tokenKey).remove(amountKey) }
    }
}

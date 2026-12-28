package com.kang.pocketledger.widget

import com.kang.pocketledger.data.Money
import java.util.UUID

/** token 只标记一次编辑版本。即使退格后重新输入相同金额，旧编辑器也不能再次入账。 */
data class WidgetDraft(val token: String, val amount: String) {
    internal val widgetId: Int get() = token.substringBefore(':').toInt()
    internal val positiveFen: Long? get() = Money.parse(amount)?.takeIf { it > 0 }

    internal fun press(key: String): WidgetDraft {
        val next = when {
            key == BACKSPACE -> amount.dropLast(1)
            key == "." -> if ('.' in amount) amount else amount.ifEmpty { "0" } + "."
            key.length != 1 || key[0] !in '0'..'9' -> amount
            amount == "0" -> key
            '.' in amount -> if (amount.substringAfter('.').length < 2) amount + key else amount
            amount.length < 7 -> amount + key
            else -> amount
        }
        return if (next == amount) this else create(widgetId, next)
    }

    internal companion object {
        const val BACKSPACE = "backspace"
        fun create(id: Int, amount: String = "") = WidgetDraft("$id:${UUID.randomUUID()}", amount)
    }
}

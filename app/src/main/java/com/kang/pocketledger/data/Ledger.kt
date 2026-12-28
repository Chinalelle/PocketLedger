package com.kang.pocketledger.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate

/**
 * 账本的唯一入口：持有内存状态 + SharedPreferences 落盘。
 * App 体量小，用「整份 JSON 覆盖写」最简单，且天然原子（SharedPreferences 的 apply 是原子的）。
 */
object Ledger {
    const val DEFAULT_DAILY_BUDGET_FEN = 10_000L // 100 元

    const val PREFS_NAME = "pocket_ledger"
    private const val KEY_DATA = "ledger_v1"

    private var prefs: SharedPreferences? = null
    private var lastId = 0L
    private var tagsChanged: (() -> Unit)? = null

    var state by mutableStateOf(LedgerState())
        private set

    @Synchronized
    fun attach(context: Context, onTagsChanged: (() -> Unit)? = null) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p
        tagsChanged = onTagsChanged
        val raw = p.getString(KEY_DATA, null)
        state = LedgerCodec.decode(raw) ?: run {
            p.edit { putString("invalid_ledger_v1", raw) }
            LedgerState()
        }
        lastId = (state.expenses.maxOfOrNull { it.id } ?: 0L).coerceAtLeast(0L)
    }

    /** 记录一笔消费。reason 为空时给个占位，避免列表里出现空白行。 */
    @Synchronized
    fun addExpense(
        date: LocalDate,
        reason: String,
        amountFen: Long,
        source: String = Source.MANUAL,
        alsoWrite: (SharedPreferences.Editor) -> Unit = {},
    ): Expense? {
        if (amountFen <= 0) return null
        val item = Expense(
            id = ++lastId,
            date = Dates.key(date),
            reason = reason.trim().ifEmpty { "未命名消费" },
            amountFen = amountFen,
            createdAt = System.currentTimeMillis(),
            source = source,
        )
        commit(state.copy(expenses = state.expenses + item), alsoWrite)
        return item
    }

    @Synchronized
    fun setAutoBook(enabled: Boolean) {
        commit(state.copy(autoBook = enabled))
    }

    // ---------- 快捷标签 ----------

    const val MAX_TAGS = 30
    const val TAG_MAX_LEN = 8

    @Synchronized
    fun addTag(name: String) {
        val tag = normalizeTag(name) ?: return
        if (state.tags.size >= MAX_TAGS || state.tags.contains(tag)) return
        commit(state.copy(tags = state.tags + tag))
    }

    @Synchronized
    fun removeTag(name: String) {
        commit(state.copy(tags = state.tags.filterNot { it == name }))
    }

    @Synchronized
    fun renameTag(old: String, newName: String) {
        val tag = normalizeTag(newName) ?: return
        if (tag != old && state.tags.contains(tag)) return
        commit(state.copy(tags = state.tags.map { if (it == old) tag else it }))
    }

    /** 把第 from 个标签挪到 to 位置（上移/下移都是它）。 */
    @Synchronized
    fun moveTag(from: Int, to: Int) {
        val list = state.tags.toMutableList()
        if (from !in list.indices || to !in list.indices || from == to) return
        val item = list.removeAt(from)
        list.add(to, item)
        commit(state.copy(tags = list))
    }

    internal fun normalizeTag(raw: String): String? =
        raw.trim().replace(Regex("""\s+"""), "").take(TAG_MAX_LEN).ifEmpty { null }

    @Synchronized
    fun updateExpense(id: Long, reason: String, amountFen: Long, date: LocalDate? = null) {
        if (amountFen <= 0) return
        commit(
            state.copy(
                expenses = state.expenses.map {
                    if (it.id == id) {
                        it.copy(date = date?.let(Dates::key) ?: it.date, reason = reason.trim().ifEmpty { "未命名消费" }, amountFen = amountFen)
                    } else it
                },
            ),
        )
    }

    @Synchronized
    fun deleteExpense(id: Long) {
        commit(state.copy(expenses = state.expenses.filterNot { it.id == id }))
    }

    @Synchronized
    fun restoreExpense(expense: Expense) {
        if (state.expenses.none { it.id == expense.id }) {
            commit(state.copy(expenses = state.expenses + expense))
        }
    }

    /** 设置某一天的预算；传 null 表示恢复使用默认预算。 */
    @Synchronized
    fun setBudget(date: LocalDate, amountFen: Long?) {
        val key = Dates.key(date)
        val newBudgets = state.budgets.toMutableMap()
        if (amountFen == null) newBudgets.remove(key) else newBudgets[key] = amountFen
        commit(state.copy(budgets = newBudgets))
    }

    /** 调整默认预算并移除当日覆盖，一次写入避免出现中间状态。 */
    @Synchronized
    fun setDefaultBudget(amountFen: Long, resetDate: LocalDate? = null) {
        if (amountFen <= 0) return
        val budgets = resetDate?.let { state.budgets - Dates.key(it) } ?: state.budgets
        commit(state.copy(defaultBudgetFen = amountFen, budgets = budgets))
    }

    // 桌面记账时同时清空对应草稿，两个变更共用同一次磁盘提交。
    private fun commit(next: LedgerState, alsoWrite: (SharedPreferences.Editor) -> Unit = {}) {
        val changed = next.tags != state.tags
        checkNotNull(prefs).edit {
            putString(KEY_DATA, LedgerCodec.encode(next))
            alsoWrite(this)
        }
        state = next
        if (changed) tagsChanged?.invoke()
    }
}

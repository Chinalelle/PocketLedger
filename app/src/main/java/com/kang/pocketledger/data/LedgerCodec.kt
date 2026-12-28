package com.kang.pocketledger.data

import org.json.JSONArray
import org.json.JSONObject

/** v1 JSON 协议与 Android 存储解耦。 */
internal object LedgerCodec {
    fun encode(s: LedgerState): String {
        val expenses = JSONArray()
        s.expenses.forEach { e ->
            expenses.put(
                JSONObject()
                    .put("id", e.id)
                    .put("date", e.date)
                    .put("reason", e.reason)
                    .put("fen", e.amountFen)
                    .put("ts", e.createdAt)
                    .put("src", e.source),
            )
        }
        val budgets = JSONObject()
        s.budgets.forEach { (date, fen) -> budgets.put(date, fen) }
        val tags = JSONArray()
        s.tags.forEach { tags.put(it) }
        return JSONObject()
            .put("v", 1)
            .put("expenses", expenses)
            .put("budgets", budgets)
            .put("defaultBudget", s.defaultBudgetFen)
            .put("autoBook", s.autoBook)
            .put("tags", tags)
            .toString()
    }

    /** 损坏的根对象与全新账本分别处理，便于写入前保留原文。 */
    fun decode(raw: String?): LedgerState? {
        if (raw.isNullOrBlank()) return LedgerState()
        return try {
            val root = JSONObject(raw)
            require(root.optInt("v", 1) == 1)
            val expenses = mutableListOf<Expense>()
            val ids = mutableSetOf<Long>()
            var fallbackId = -1L
            val arr = root.optJSONArray("expenses") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val date = o.optString("date")
                val fen = o.optLong("fen")
                if (fen <= 0 || runCatching { Dates.parse(date) }.isFailure) continue
                val rawId = o.optLong("id")
                val id = if (rawId > 0 && ids.add(rawId)) rawId else fallbackId--
                expenses += Expense(
                    id = id,
                    date = date,
                    reason = o.optString("reason").ifEmpty { "未命名消费" },
                    amountFen = fen,
                    createdAt = o.optLong("ts"),
                    source = o.optString("src", Source.MANUAL).ifEmpty { Source.MANUAL },
                )
            }
            val budgets = mutableMapOf<String, Long>()
            root.optJSONObject("budgets")?.let { obj ->
                obj.keys().forEach { key ->
                    val v = obj.optLong(key)
                    if (v > 0) budgets[key] = v
                }
            }
            val def = root.optLong("defaultBudget", Ledger.DEFAULT_DAILY_BUDGET_FEN)
            // 没有 tags 字段（老版本数据）就用默认标签；有字段但被清空则尊重用户的清空
            val tagsArr = root.optJSONArray("tags")
            val tags = if (tagsArr == null) {
                DEFAULT_TAGS
            } else {
                (0 until tagsArr.length())
                    .mapNotNull { i -> tagsArr.optString(i).trim().ifEmpty { null } }
            }
            LedgerState(
                expenses = expenses,
                budgets = budgets,
                defaultBudgetFen = if (def > 0) def else Ledger.DEFAULT_DAILY_BUDGET_FEN,
                autoBook = root.optBoolean("autoBook", true),
                tags = tags,
            )
        } catch (_: Exception) {
            null
        }
    }
}

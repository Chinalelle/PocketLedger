package com.kang.pocketledger.notify

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kang.pocketledger.data.Source
import org.json.JSONArray
import org.json.JSONObject

/**
 * 最近收到并处理过的支付通知（最多 30 条）。
 * 用途有两个：自动记账出错时能回溯原文；通知文案改版后能照着调解析规则。
 * 只存微信/支付宝的通知，全部留在本机，可一键清空。
 */
object AutoLog {
    private const val PREFS = "pocket_ledger_autolog"
    private const val KEY = "entries"
    private const val MAX = 30

    data class Entry(
        val at: Long,
        val pkg: String,
        val source: String,
        val title: String,
        val body: String,
        val result: String,
        val amountFen: Long?,
    )

    private var prefs: SharedPreferences? = null

    var entries by mutableStateOf<List<Entry>>(emptyList())
        private set

    fun attach(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        entries = decode(p.getString(KEY, null))
    }

    fun add(entry: Entry) {
        val next = (listOf(entry) + entries).take(MAX)
        entries = next
        prefs?.edit { putString(KEY, encode(next)) }
    }

    fun clear() {
        entries = emptyList()
        prefs?.edit { remove(KEY) }
    }

    fun labelOf(pkg: String): String = when (pkg) {
        PayParser.WECHAT_PKG -> "微信"
        PayParser.ALIPAY_PKG -> "支付宝"
        else -> pkg.substringAfterLast('.').ifBlank { pkg }
    }

    private fun encode(list: List<Entry>): String {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject()
                    .put("at", e.at)
                    .put("pkg", e.pkg)
                    .put("src", e.source)
                    .put("title", e.title)
                    .put("body", e.body)
                    .put("result", e.result)
                    .put("fen", e.amountFen),
            )
        }
        return arr.toString()
    }

    private fun decode(raw: String?): List<Entry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                Entry(
                    at = o.optLong("at"),
                    pkg = o.optString("pkg"),
                    source = o.optString("src", Source.WECHAT),
                    title = o.optString("title"),
                    body = o.optString("body"),
                    result = o.optString("result"),
                    amountFen = if (o.has("fen") && !o.isNull("fen")) o.optLong("fen") else null,
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

/**
 * 去重：同一条通知的重复回调、以及同一笔支付产生的多条通知，都只记一次。
 * 窗口刻意留得很短（20 秒），避免把「连着买两次同样金额」误判成重复。
 */
object AutoDedup {
    private const val WINDOW_MS = 20_000L
    private val recent = mutableListOf<Triple<String, String, Long>>()

    @Synchronized
    fun allow(notificationKey: String, source: String, amountFen: Long, now: Long): Boolean {
        recent.removeAll { now - it.third > WINDOW_MS }
        val amountKey = "$source|$amountFen"
        if (recent.any { it.first == notificationKey }) return false
        if (recent.any { it.second == amountKey }) return false
        recent.add(Triple(notificationKey, amountKey, now))
        return true
    }

    @Synchronized
    fun reset() = recent.clear()
}

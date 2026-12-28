package com.kang.pocketledger.notify

import com.kang.pocketledger.data.Money
import com.kang.pocketledger.data.Source

/**
 * 从微信/支付宝的通知里认出「一笔支出」。
 *
 * 这里不联网、不读聊天记录，只看系统通知栏里那条支付提醒。
 * 各版本通知文案常有差异，所以规则刻意写得宽松：
 * 先要求「像支付」+「不含收入词」+「来源对得上」，再去抠金额。
 */
object PayParser {

    const val WECHAT_PKG = "com.tencent.mm"
    const val ALIPAY_PKG = "com.eg.android.AlipayGphone"

    data class Hit(
        val source: String,
        val amountFen: Long,
        val merchant: String?,
        val title: String,
        val body: String,
    )

    /** 解析失败的原因，用于诊断日志。 */
    enum class Miss { NOT_PAY_APP, INCOME, NOT_SPEND, NO_AMOUNT }

    data class Result(val hit: Hit?, val miss: Miss?)

    // 金额：¥12.50 / ￥12 / 12.50元 / 支出 12.50
    private val AMOUNT_SYMBOL = Regex("""[¥￥]\s*(\d{1,7}(?:\.\d{1,2})?)""")
    private val AMOUNT_YUAN = Regex("""(\d{1,7}(?:\.\d{1,2})?)\s*元""")
    private val AMOUNT_AFTER_WORD = Regex(
        """(?:支出|消费|付款|支付|扣款|金额|共计)[：:\s]{0,3}[¥￥]?\s*(\d{1,7}(?:\.\d{1,2})?)""",
    )

    private val INCOME_WORDS = listOf(
        "收款", "到账", "收入", "退款", "已退回", "返还", "向你转账", "转账给你",
        "红包已", "提现", "转入", "收款成功",
    )
    private val SPEND_WORDS = listOf(
        "支付成功", "付款成功", "支付凭证", "已支付", "已付款", "支出", "扣款", "扣费",
        "消费", "付款", "支付",
    )

    private val MERCHANT_PATTERNS = listOf(
        Regex("""(?:向|给)\s*([^\s，,。；;：:（(]{1,24}?)\s*(?:付款|转账|支付|消费)"""),
        Regex("""(?:付款给|支付给|转给)\s*([^\s，,。；;：:（(]{1,24})"""),
        Regex("""[—\-–]\s*([^\s，,。；;：:（(]{2,24})$"""),
    )

    fun sourceOf(pkg: String): String? = when (pkg) {
        WECHAT_PKG -> Source.WECHAT
        ALIPAY_PKG -> Source.ALIPAY
        else -> null
    }

    /** 包名不可靠时的兜底（仅调试用）：按文本里的字样猜来源。 */
    fun guessSource(text: String): String? = when {
        text.contains("微信支付") -> Source.WECHAT
        text.contains("支付宝") -> Source.ALIPAY
        else -> null
    }

    /** 粗筛：只放行确实带支付字样的通知，免得微信聊天通知也进诊断日志。 */
    fun looksLikePayNotice(source: String, text: String): Boolean = when (source) {
        Source.WECHAT -> text.contains("微信支付")
        Source.ALIPAY -> text.contains("支付宝")
        else -> false
    }

    fun parse(pkg: String, title: String, body: String, sourceOverride: String? = null): Result {
        val source = sourceOverride ?: sourceOf(pkg) ?: return Result(null, Miss.NOT_PAY_APP)
        val text = normalize("$title $body")
        if (text.isBlank()) return Result(null, Miss.NOT_SPEND)

        // 收入类通知（收款、退款、红包）不能记成消费
        if (INCOME_WORDS.any { text.contains(it) }) return Result(null, Miss.INCOME)

        // 得先像一笔支出
        if (SPEND_WORDS.none { text.contains(it) }) return Result(null, Miss.NOT_SPEND)

        // 来源自证：防止把微信聊天里的“支付”字样当成账单
        if (source == Source.WECHAT && !text.contains("微信支付")) return Result(null, Miss.NOT_SPEND)
        if (source == Source.ALIPAY && !text.contains("支付宝")) return Result(null, Miss.NOT_SPEND)

        val amountText = AMOUNT_SYMBOL.find(text)?.groupValues?.get(1)
            ?: AMOUNT_YUAN.find(text)?.groupValues?.get(1)
            ?: AMOUNT_AFTER_WORD.find(text)?.groupValues?.get(1)
            ?: return Result(null, Miss.NO_AMOUNT)

        val fen = Money.parse(amountText) ?: return Result(null, Miss.NO_AMOUNT)
        if (fen <= 0L) return Result(null, Miss.NO_AMOUNT)

        val merchant = MERCHANT_PATTERNS
            .firstNotNullOfOrNull { it.find(text)?.groupValues?.get(1)?.trim() }
            ?.takeIf { it.isNotBlank() && it != text }

        return Result(Hit(source, fen, merchant, title.trim(), body.trim()), null)
    }

    /** 去掉千分位逗号、压平换行，方便正则匹配。 */
    private fun normalize(raw: String): String {
        var s = raw
        // 1,234.50 -> 1234.50（反复处理，兼容 1,234,567.89）
        repeat(3) {
            s = s.replace(Regex("""(\d),(\d{3})(?=\D|$)"""), "$1$2")
        }
        return s.replace('\n', ' ').replace(Regex("""\s+"""), " ").trim()
    }
}

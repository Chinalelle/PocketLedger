package com.kang.pocketledger.notify

import android.app.Notification
import android.content.pm.ApplicationInfo
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.kang.pocketledger.data.Dates
import com.kang.pocketledger.data.Ledger
import com.kang.pocketledger.data.Source

/**
 * 自动记账的入口：监听通知栏，把微信/支付宝的支付成功通知记成一笔账。
 *
 * 这是「读通知」，不是「接入支付接口」——微信支付和支付宝都不对个人开放账单 API，
 * 通知栏是唯一能在手机上实时拿到每一笔支出的地方。
 *
 * 只在微信/支付宝这两条通知上动手，其它 App 的通知一律不碰。
 */
class PayNotificationListener : NotificationListenerService() {

    /** 用 debuggable 标记判断是否为调试包，省得为 BuildConfig 再开一个构建开关。 */
    private val isDebugBuild: Boolean
        get() = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    override fun onCreate() {
        super.onCreate()
        // 服务可能被系统单独拉起，这里保证账本和日志都已就绪
        Ledger.attach(applicationContext)
        AutoLog.attach(applicationContext)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        AutoDedup.reset()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val sbn = sbn ?: return
        val pkg = sbn.packageName
        val notification = sbn.notification ?: return
        val (title, body) = extractText(notification)

        // 来源：正式包只认微信/支付宝的包名（防止别的 App 伪造一条“微信支付”通知就记账）；
        // 调试包额外允许按文本猜来源，方便用 adb 发伪造通知验证解析规则。
        val source: String = PayParser.sourceOf(pkg)
            ?: (if (isDebugBuild) PayParser.guessSource("$title $body") else null)
            ?: return
        // 粗筛：微信里大部分通知是聊天消息，不碰、也不写日志
        if (!PayParser.looksLikePayNotice(source, "$title $body")) return

        val now = System.currentTimeMillis()

        if (!Ledger.state.autoBook) {
            AutoLog.add(
                AutoLog.Entry(
                    at = now, pkg = pkg, source = source, title = title, body = body,
                    result = "自动记账已关闭", amountFen = null,
                ),
            )
            return
        }

        val result = PayParser.parse(pkg, title, body, source)
        val hit = result.hit
        if (hit == null) {
            AutoLog.add(
                AutoLog.Entry(
                    at = now, pkg = pkg, source = source, title = title, body = body,
                    result = missText(result.miss), amountFen = null,
                ),
            )
            return
        }

        if (!AutoDedup.allow(sbn.key, hit.source, hit.amountFen, now)) {
            AutoLog.add(
                AutoLog.Entry(
                    at = now, pkg = pkg, source = source, title = title, body = body,
                    result = "重复通知，跳过", amountFen = hit.amountFen,
                ),
            )
            return
        }

        val reason = hit.merchant
            ?: if (hit.source == Source.WECHAT) "微信支付" else "支付宝"
        Ledger.addExpense(Dates.today(), reason, hit.amountFen, hit.source)

        AutoLog.add(
            AutoLog.Entry(
                at = now, pkg = pkg, source = source, title = title, body = body,
                result = "已记账", amountFen = hit.amountFen,
            ),
        )
    }

    /** 通知的文字分散在好几个 extra 里，全拿上再做判断。 */
    private fun extractText(notification: Notification): Pair<String, String> {
        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val parts = listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
            extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString(),
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString(" "),
            // 有些版本正文为空、只在滚动提示里带金额，所以 ticker 也要读
            notification.tickerText?.toString(),
        ).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return title to parts.joinToString(" ")
    }

    private fun missText(miss: PayParser.Miss?): String = when (miss) {
        PayParser.Miss.NOT_PAY_APP -> "不是微信/支付宝"
        PayParser.Miss.INCOME -> "像收入，跳过"
        PayParser.Miss.NOT_SPEND -> "不像支付通知"
        PayParser.Miss.NO_AMOUNT -> "没认出金额"
        null -> "未识别"
    }
}

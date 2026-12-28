package com.kang.pocketledger.data

import java.io.Writer
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 只导出用户可见的支出明细，不写通知正文、内部编号或配置。 */
object ExpenseCsv {
    private val clock = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)

    fun write(output: Writer, expenses: List<Expense>, zone: ZoneId = ZoneId.systemDefault()) {
        // BOM 让 Excel / WPS 在打开中文 CSV 时自动识别 UTF-8。
        output.write("\uFEFF日期,时间,标签或事由,支出（元）,来源\r\n")
        for (item in expenses) {
            val time = if (item.createdAt > 0L) {
                Instant.ofEpochMilli(item.createdAt).atZone(zone).format(clock)
            } else ""
            val amount = BigDecimal.valueOf(item.amountFen, 2).toPlainString()
            output.write("${cell(item.date)},$time,${cell(item.reason)},$amount,${cell(Source.label(item.source))}\r\n")
        }
    }

    // CSV 的双引号只负责分隔。表格软件解析单元格时仍可执行公式，需显式标为文本。
    private fun cell(text: String): String {
        val first = text.firstOrNull {
            !it.isWhitespace() && !it.isISOControl() && it.category != CharCategory.FORMAT
        }
        val prefix = if (first != null && first in "=+-@＝＋－＠") "'" else ""
        return "\"" + prefix + text.replace("\"", "\"\"") + "\""
    }
}

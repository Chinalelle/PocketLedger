package com.kang.pocketledger.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kang.pocketledger.data.*
import java.time.LocalDate
import java.math.BigDecimal
import java.math.RoundingMode

// 常用金额直接显示到分。大额使用中文缩写，点开可查看原值。
private fun scaleLabel(fen: Long): String {
    val amount = BigDecimal.valueOf(fen, 2)
    val (scale, suffix) = when {
        fen < 100_000L -> 0 to ""
        fen < 1_000_000L -> 3 to "千"
        fen < 10_000_000_000L -> 4 to "万"
        else -> 8 to "亿"
    }
    val short = if (scale == 0) amount else amount.movePointLeft(scale).setScale(1, RoundingMode.HALF_UP)
    return short.stripTrailingZeros().toPlainString() + suffix
}

private fun DayBook.detail() = ExpenseGroup("${Dates.dayTitle(date)}  ${Dates.weekdayCn(date)}", expenses)

@Composable
internal fun SpendingBars(report: SpendingReport, today: LocalDate, onOpen: (ExpenseGroup) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val daily = report.period == Period.DAY
    val count = if (daily) report.timeSlots.size else 7
    val maxFen = if (daily) report.timeSlots.maxOf { it.totalFen } else report.days.maxOf { it.totalFen }
    val warning = LedgerColors.current().overspend

    // 所有柱子共用同一基线和最高值。尚未到来的日期不按零消费处理。
    Row(Modifier.fillMaxWidth()) {
        repeat(count) { i ->
            val day = if (daily) null else report.days.getOrNull(i)
            val group = if (daily) report.timeSlots[i] else day?.detail()
            val date = report.range.start.plusDays(i.toLong())
            val accent = if (day?.isOverspent == true) warning else colors.primary
            val fen = group?.totalFen ?: 0L
            val label = when {
                !daily -> Dates.weekdayCn(date)
                i == 6 -> "未知"
                else -> "${i * 4}–${i * 4 + 4}"
            }
            val available = if (group == null) Modifier else Modifier
                .semantics { contentDescription = "${group.label}，${Money.withSymbol(fen)}" }
                .clickable(onClickLabel = "查看明细") { onOpen(group) }
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                    .background(if (day?.date == today) colors.primaryContainer.copy(alpha = 0.55f) else Color.Transparent)
                    .then(available).padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(if (group == null) "—" else scaleLabel(fen), autoSize = TextAutoSize.StepBased(8.sp, 11.sp),
                    maxLines = 1, fontWeight = FontWeight.SemiBold,
                    color = if (fen == 0L) colors.onSurfaceVariant else accent)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.height(94.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    if (fen > 0) {
                        Box(Modifier.width(18.dp).height((94f * fen / maxFen).coerceAtLeast(2f).dp)
                            .background(accent, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)))
                    }
                }
                Spacer(Modifier.fillMaxWidth().height(1.dp).background(colors.outlineVariant))
                Text(label, Modifier.padding(top = 4.dp), fontSize = 11.sp, maxLines = 1,
                    color = if (group == null) colors.outline else colors.onSurface)
                if (!daily) {
                    Text("${date.dayOfMonth}日", style = MaterialTheme.typography.labelSmall,
                        color = if (group == null) colors.outline else colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun CalendarChart(days: List<DayBook>, today: LocalDate, onOpen: (ExpenseGroup) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val first = days.first().date
    val offset = first.dayOfWeek.value - 1
    val maxFen = days.maxOf { it.totalFen }
    val ledger = LedgerColors.current()
    val rows = (offset + first.lengthOfMonth() + 6) / 7
    Row(Modifier.fillMaxWidth()) {
        "一二三四五六日".forEach {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(it.toString(), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
    }
    repeat(rows) { week ->
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            repeat(7) { column ->
                val index = week * 7 + column - offset
                val day = days.getOrNull(index)
                val cell = Modifier.weight(1f).padding(horizontal = 2.dp)
                if (day == null) {
                    Box(cell.height(48.dp), contentAlignment = Alignment.Center) {
                        if (index in 0 until first.lengthOfMonth()) {
                            Text("${index + 1}", color = colors.outline, fontSize = 12.sp)
                        }
                    }
                } else {
                    val accent = if (day.isOverspent) ledger.overspend else colors.primary
                    val isToday = day.date == today
                    val bg = when {
                        isToday -> colors.primaryContainer
                        day.isOverspent -> ledger.overspendSoft
                        else -> colors.surfaceContainer
                    }
                    Column(
                        cell.clip(RoundedCornerShape(10.dp)).background(bg)
                            .semantics {
                                contentDescription = "${Dates.dayTitle(day.date)}，${Money.withSymbol(day.totalFen)}" +
                                    if (day.isOverspent) "，超支" else ""
                            }
                            .clickable(onClickLabel = "查看明细") { onOpen(day.detail()) }
                            .heightIn(min = 48.dp).padding(horizontal = 1.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(if (isToday) "今" else "${index + 1}", fontSize = 12.sp, lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium, color = colors.onSurface)
                        BudgetBar(day.totalFen, maxFen, accent, colors.outlineVariant,
                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp), height = 4.dp)
                        Text(scaleLabel(day.totalFen), color = if (day.totalFen > 0) accent else colors.onSurfaceVariant,
                            autoSize = TextAutoSize.StepBased(8.sp, 10.sp), lineHeight = 14.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SpendingLine(report: SpendingReport, compare: Boolean, onOpen: (ExpenseGroup) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val warning = LedgerColors.current().overspend
    val daily = report.period == Period.DAY
    val monthly = report.period == Period.MONTH
    // 时间未知的旧账单不能放在 24 点之后，单列在折线外。
    val groups = remember(report) { if (daily) report.timeSlots.take(6) else report.days.map { it.detail() } }
    val previous = remember(report, compare) {
        when {
            !compare -> emptyList()
            daily -> report.previousTimeSlots.take(6).map { it.totalFen }
            else -> report.previousDays.map { it.totalFen }
        }
    }
    // 月长不一致时按实际天数对齐，短月末尾不补零支出。
    val count = if (daily) 6 else maxOf(7, groups.size, previous.size)
    val peak = maxOf(groups.maxOf { it.totalFen }, previous.maxOrNull() ?: 0L)
    val dense = count > 14
    val plotHeight = 146.dp
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(
            Modifier.width(44.dp).height(plotHeight),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End,
        ) {
            listOf(peak, peak / 2, 0L).forEachIndexed { i, fen ->
                Text(if (fen == 0L && i != 2) "" else scaleLabel(fen),
                    color = colors.onSurfaceVariant, autoSize = TextAutoSize.StepBased(8.sp, 11.sp),
                    maxLines = 1, lineHeight = 16.sp)
            }
        }
        Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth().height(plotHeight)) {
                Canvas(Modifier.matchParentSize().padding(vertical = 8.dp)) {
                    val step = size.width / count
                    fun point(index: Int, fen: Long) = Offset(
                        (index + 0.5f) * step, size.height * (1f - fen.toFloat() / peak.coerceAtLeast(1L)),
                    )
                    val points = groups.mapIndexed { i, group -> point(i, group.totalFen) }
                    for (i in 0..2) {
                        val y = i * size.height / 2
                        drawLine(colors.outlineVariant, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                    }
                    if (previous.isNotEmpty()) {
                        val reference = previous.mapIndexed(::point)
                        val referenceColor = colors.secondary
                        val dashed = Path().apply {
                            moveTo(reference.first().x, reference.first().y)
                            reference.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(dashed, referenceColor, style = Stroke(
                            width = 1.8.dp.toPx(), pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(4.dp.toPx(), 4.dp.toPx()),
                            ),
                        ))
                        reference.forEach { drawCircle(referenceColor, 2.5.dp.toPx(), it) }
                    }
                    val path = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    if (points.size > 1) {
                        val area = Path().apply {
                            addPath(path)
                            lineTo(points.last().x, size.height)
                            lineTo(points.first().x, size.height)
                            close()
                        }
                        drawPath(area, Brush.verticalGradient(listOf(colors.primary.copy(alpha = .21f), Color.Transparent)))
                        drawPath(path, colors.primary, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
                    }
                    points.forEachIndexed { i, point ->
                        val over = !daily && report.days[i].isOverspent
                        val radius = if (dense) 3.dp.toPx() else 4.5.dp.toPx()
                        drawCircle(colors.surface, radius + 1.dp.toPx(), point)
                        drawCircle(if (over) warning else colors.primary, radius, point)
                    }
                }
                // 每个横坐标整列都能点，图形和点击区域使用相同的列宽。
                Row(Modifier.matchParentSize()) {
                    repeat(count) { i ->
                        val group = groups.getOrNull(i)
                        val prior = previous.getOrNull(i)?.let { "，上期 ${Money.withSymbol(it)}" }.orEmpty()
                        val action = if (group == null) Modifier else Modifier
                            .semantics { contentDescription = "${group.label}，${Money.withSymbol(group.totalFen)}$prior" }
                            .clickable(onClickLabel = "查看明细") { onOpen(group) }
                        Spacer(Modifier.fillMaxHeight().weight(1f).then(action))
                    }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val step = maxWidth / count
                val interval = if (monthly) (count + 5) / 6 else 1
                val labelWidth = minOf(step * interval, 42.dp)
                for (i in 0 until count step interval) {
                    val label = when (report.period) {
                        Period.DAY -> "${i * 4}–${i * 4 + 4}"
                        Period.WEEK -> Dates.weekdayCn(report.range.start.plusDays(i.toLong()))
                        Period.MONTH -> "${i + 1}日"
                    }
                    val x = (step * (i + .5f) - labelWidth / 2).coerceIn(0.dp, maxWidth - labelWidth)
                    Box(Modifier.offset(x = x).width(labelWidth), contentAlignment = Alignment.Center) {
                        Text(label, autoSize = TextAutoSize.StepBased(8.sp, 11.sp), maxLines = 1,
                            color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
    report.timeSlots.getOrNull(6)?.let { unknown ->
        Text("另有时间未知的支出 ${Money.withSymbol(unknown.totalFen)}  查看明细",
            Modifier.clickable { onOpen(unknown) }.padding(vertical = 8.dp),
            color = colors.primary, style = MaterialTheme.typography.bodySmall)
    }
}

/** 图例与扇区都可打开对应明细。长尾原因收进第四组，完整排行仍逐项展示。 */
@Composable
internal fun CompositionChart(ranking: List<ExpenseGroup>, totalFen: Long, onOpen: (ExpenseGroup) -> Unit) {
    if (ranking.isEmpty() || totalFen <= 0L) return
    val groups = remember(ranking) { ranking.composition() }
    val colors = MaterialTheme.colorScheme
    val palette = listOf(colors.primary, Color(0xFFEBAF54), Color(0xFF7595CC), Color(0xFF92B5A9))
    val open by rememberUpdatedState(onOpen)
    val arcs = remember(groups, totalFen) { groups.map { (it.totalFen * 360.0 / totalFen).toFloat() } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.widthIn(max = 345.dp).fillMaxWidth(.40f).aspectRatio(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize().pointerInput(groups) {
                detectTapGestures { tap ->
                    val offset = tap - Offset(size.width / 2f, size.height / 2f)
                    val radius = minOf(size.width, size.height) / 2f
                    if (offset.getDistance() !in radius * .6f..radius) return@detectTapGestures
                    val angle = (Math.toDegrees(kotlin.math.atan2(offset.y, offset.x).toDouble()) + 450.0) % 360.0
                    var end = 0f
                    val index = arcs.indexOfFirst { sweep ->
                        end += sweep
                        angle < end
                    }
                    if (index >= 0) open(groups[index])
                }
            }) {
                val thickness = size.minDimension * .14f
                inset(thickness / 2f) {
                    var start = -90f
                    arcs.forEachIndexed { index, sweep ->
                        val gap = if (groups.size == 1) 0f else minOf(2f, sweep * .1f)
                        drawArc(palette[index], start + gap / 2, sweep - gap, false, style = Stroke(thickness))
                        start += sweep
                    }
                }
            }
            Column(Modifier.fillMaxWidth(.6f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${ranking.size}", fontWeight = FontWeight.Bold, color = colors.onSurface,
                    autoSize = TextAutoSize.StepBased(10.sp, 23.sp), maxLines = 1)
                Text("项支出", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
        Column(Modifier.weight(1f)) {
            groups.forEachIndexed { index, group ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onOpen(group) }
                        .heightIn(min = 42.dp).padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Spacer(Modifier.size(9.dp).background(palette[index], CircleShape))
                    Text(group.label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(percentText(group.totalFen * 100.0 / totalFen), style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurface, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

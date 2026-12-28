package com.kang.pocketledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kang.pocketledger.data.Money
import java.util.Locale

@Composable
internal fun ReportNavigation(
    title: String,
    unit: String,
    isCurrent: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCurrent: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, if (unit == "月") "上个月" else "上一$unit", tint = colors.primary)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1,
                autoSize = TextAutoSize.StepBased(11.sp, 16.sp))
            if (!isCurrent) {
                TextButton(
                    onClick = onCurrent,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.height(36.dp),
                ) {
                    Text(if (unit == "日") "回到今天" else "回到本$unit", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        IconButton(onClick = onNext, enabled = !isCurrent) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, if (unit == "月") "下个月" else "下一$unit",
                tint = if (isCurrent) colors.outlineVariant else colors.primary)
        }
    }
}

@Composable
internal fun ReportSwitcher(
    labels: List<String>,
    selected: Int,
    modifier: Modifier = Modifier,
    select: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.selectableGroup()
            .background(colors.surfaceContainerHigh, RoundedCornerShape(18.dp))
            .padding(3.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val active = index == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(15.dp))
                    .background(if (active) colors.primary else Color.Transparent)
                    .selectable(active, role = Role.Tab) { select(index) }
                    .heightIn(min = 38.dp).padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (active) colors.onPrimary else colors.onSurfaceVariant,
                    autoSize = TextAutoSize.StepBased(10.sp, 14.sp), maxLines = 1,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
            }
        }
    }
}

/** 月度与统计使用相同的深色摘要区，数字保持单行。 */
@Composable
internal fun ReportBanner(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(Brush.linearGradient(listOf(Forest, lerp(Forest, Color.Black, .19f))))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
internal fun ReportMoney(
    fen: Long,
    maxSp: Int,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    Text(Money.withSymbol(fen), modifier = modifier, color = color, fontWeight = FontWeight.Bold,
        autoSize = TextAutoSize.StepBased(9.sp, maxSp.sp), maxLines = 1)
}

internal fun percentText(value: Double): String =
    if (value > 0 && value < .05) "<0.1%"
    else String.format(Locale.CHINA, "%.1f%%", value)

package com.kang.pocketledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun SettingsThemes() {
    val context = LocalContext.current
    val selected = ThemePreferences.current
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 14.dp).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsHeading("应用与桌面")
        SettingsNote("切换后立即应用，桌面快捷记账组件同步更新；金额草稿和账本不会改变。")
        ThemePreset.entries.forEach { preset ->
            val p = preset.palette
            val swatches = if (p == null) listOf(Color(0xFFF5F7F3), Color(0xFF104F43), Color(0xFFD9F3E5), Color(0xFFFFD278))
                else listOf(Color(p.background), Color(p.hero), Color(p.widgetTag), Color(p.widgetMore))
            val active = selected == preset
            Surface(shape = RoundedCornerShape(20.dp),
                color = if (active) colors.primaryContainer else colors.surface,
                contentColor = if (active) colors.onPrimaryContainer else colors.onSurface,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .selectable(active, role = Role.RadioButton, onClick = { ThemePreferences.select(context, preset) })) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(76.dp, 52.dp).clip(RoundedCornerShape(12.dp)).background(swatches[0])) {
                        Column(Modifier.fillMaxSize().padding(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(6.dp)).background(swatches[1]))
                            Row(Modifier.fillMaxWidth().weight(0.65f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(swatches[2]))
                                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(swatches[3]))
                            }
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(preset.label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                        Text(preset.subtitle, style = MaterialTheme.typography.bodySmall,
                            color = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant)
                    }
                    RadioButton(selected = active, onClick = null)
                }
            }
        }
    }
}

package com.kang.pocketledger.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kang.pocketledger.widget.QuickEntryWidget

/** Stable keys, independent of ledger/draft storage. */
enum class ThemePreset(val label: String, val subtitle: String, val palette: ThemePalette?) {
    FROST("霜雾银", "银灰锁屏 · 雾白与石墨", ThemePalette(false,
        0xFFF1F2F3.toInt(), 0xFFFFFFFF.toInt(), 0xFFF7F8F9.toInt(), 0xFFE8EBEE.toInt(), 0xFFDEE2E5.toInt(), 0xFF505861.toInt(), 0xFFFFFFFF.toInt(), 0xFFDCE1E6.toInt(), 0xFF323940.toInt(), 0xFF262A30.toInt(), 0xFF5A6168.toInt(), 0xFF787F86.toInt(), 0xFF4C5158.toInt(), 0xFFE3E6EA.toInt(), 0xFFF4F7FA.toInt(), 0xFFE3E5E8.toInt(), 0xFFCFD3D7.toInt(), 0xFFFAFBFC.toInt(), 0xFFF8F9FA.toInt(), 0xFF505861.toInt(), 0xFF292E34.toInt(), 0xFF505861.toInt(), 0xFF35404A.toInt(), 0xFFFFFFFF.toInt())),
    BLUE("烟雨蓝", "清冷蓝灰 · 清透安静", ThemePalette(false,
        0xFFEDF2F6.toInt(), 0xFFFFFFFF.toInt(), 0xFFF5F8FA.toInt(), 0xFFE1E9F0.toInt(), 0xFFD4DFE9.toInt(), 0xFF405E7A.toInt(), 0xFFFFFFFF.toInt(), 0xFFD9E6F1.toInt(), 0xFF28475F.toInt(), 0xFF233543.toInt(), 0xFF536875.toInt(), 0xFF708491.toInt(), 0xFF3B5870.toInt(), 0xFFD9E7F3.toInt(), 0xFFAED7EE.toInt(), 0xFFDDE8F0.toInt(), 0xFFC6D6E2.toInt(), 0xFFF7FAFC.toInt(), 0xFFF4F8FB.toInt(), 0xFF405E7A.toInt(), 0xFF233543.toInt(), 0xFF405E7A.toInt(), 0xFF28475F.toInt(), 0xFFFFFFFF.toInt())),
    OAT("暖砂米", "暖灰纸感 · 柔和奶咖", ThemePalette(false,
        0xFFF5F1EB.toInt(), 0xFFFFFCF7.toInt(), 0xFFFAF7F2.toInt(), 0xFFEDE6DC.toInt(), 0xFFE4DACD.toInt(), 0xFF755D46.toInt(), 0xFFFFFFFF.toInt(), 0xFFE9DDCE.toInt(), 0xFF513D2A.toInt(), 0xFF342B23.toInt(), 0xFF6D6153.toInt(), 0xFF89796A.toInt(), 0xFF66513F.toInt(), 0xFFF0E4D4.toInt(), 0xFFF8DDAF.toInt(), 0xFFEBE2D5.toInt(), 0xFFDED1C1.toInt(), 0xFFFFFCF7.toInt(), 0xFFF8F3EB.toInt(), 0xFF755D46.toInt(), 0xFF342B23.toInt(), 0xFF624F3B.toInt(), 0xFF513D2A.toInt(), 0xFFFFFFFF.toInt())),
    GRAPHITE("曜石黑", "石墨夜色 · 冷白数字", ThemePalette(true,
        0xFF16181B.toInt(), 0xFF22252A.toInt(), 0xFF1C1F23.toInt(), 0xFF292D33.toInt(), 0xFF333840.toInt(), 0xFFDBE0E5.toInt(), 0xFF272B30.toInt(), 0xFF393F47.toInt(), 0xFFEDF0F3.toInt(), 0xFFF1F3F5.toInt(), 0xFFBCC3CB.toInt(), 0xFF858E99.toInt(), 0xFF393E45.toInt(), 0xFFD7DDE4.toInt(), 0xFFF4F6FA.toInt(), 0xFF292D33.toInt(), 0xFF1B1E22.toInt(), 0xFF373C44.toInt(), 0xFF444B55.toInt(), 0xFFCFD6DD.toInt(), 0xFFF1F3F5.toInt(), 0xFFD7DDE4.toInt(), 0xFFF0F3F6.toInt(), 0xFF24292F.toInt())),
    SYSTEM("松林绿", "经典绿 · 跟随系统深浅色", null);

    companion object {
        fun fromKey(key: String?): ThemePreset = entries.firstOrNull { it.name == key } ?: FROST
    }
}

data class ThemePalette(
    val dark: Boolean,
    val background: Int, val surface: Int, val low: Int, val container: Int, val high: Int,
    val primary: Int, val onPrimary: Int, val soft: Int, val onSoft: Int, val foreground: Int, val muted: Int, val outline: Int,
    val hero: Int, val heroMuted: Int, val heroAccent: Int,
    val widgetBody: Int, val widgetPad: Int, val widgetKey: Int, val widgetTag: Int, val widgetMore: Int,
    val widgetInk: Int, val widgetStatus: Int, val widgetTagInk: Int, val widgetMoreInk: Int,
)

object ThemePreferences {
    private const val FILE = "appearance_v1"
    private const val KEY = "theme"
    var current by mutableStateOf(ThemePreset.FROST)
        private set

    fun attach(context: Context) {
        current = ThemePreset.fromKey(context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null))
    }

    fun select(context: Context, preset: ThemePreset) {
        if (current == preset) return
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, preset.name).apply()
        current = preset
        // Full render applies only appearance, does not reset a pending amount or ledger.
        QuickEntryWidget.refresh(context.applicationContext)
    }
}

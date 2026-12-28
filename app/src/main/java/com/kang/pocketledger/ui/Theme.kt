package com.kang.pocketledger.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.lerp
import com.kang.pocketledger.R
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

private val ClassicForest = Color(0xFF104F43)
private val ClassicMint = Color(0xFFD9F3E5)
private val ClassicApricot = Color(0xFFFFD278)
private val Ink = Color(0xFF162D27)
private val Pine = Color(0xFF146552)
private val Coral = Color(0xFFAC422F)
private val Light = lightColorScheme(
    primary = Pine, onPrimary = Color.White,
    primaryContainer = ClassicMint, onPrimaryContainer = ClassicForest,
    secondary = Color(0xFF865312), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFECCA), onSecondaryContainer = Color(0xFF684313),
    tertiary = Color(0xFF465F8A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE1EAFB), onTertiaryContainer = Color(0xFF344E78),
    background = Color(0xFFF5F7F3), onBackground = Ink,
    surface = Color.White, onSurface = Ink,
    surfaceVariant = Color(0xFFE9EFEB), onSurfaceVariant = Color(0xFF5C7068),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF6F8F6),
    surfaceContainer = Color(0xFFEEF3EF), surfaceContainerHigh = Color(0xFFE8EFEB),
    surfaceContainerHighest = Color(0xFFE1EAE4),
    outline = Color(0xFF758780), outlineVariant = Color(0xFFDAE5DE),
    error = Coral, onError = Color.White,
    errorContainer = Color(0xFFFFE5DD), onErrorContainer = Color(0xFF772E23),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF91DFC3), onPrimary = Color(0xFF06382D),
    primaryContainer = Color(0xFF204F42), onPrimaryContainer = ClassicMint,
    secondary = ClassicApricot, onSecondary = Color(0xFF352300),
    secondaryContainer = Color(0xFF503D20), onSecondaryContainer = Color(0xFFFFE6B5),
    tertiary = Color(0xFFB2CCFC), onTertiary = Color(0xFF142944),
    tertiaryContainer = Color(0xFF263D5E), onTertiaryContainer = Color(0xFFD7E7FF),
    background = Color(0xFF0E1916), onBackground = Color(0xFFE9F5EE),
    surface = Color(0xFF192723), onSurface = Color(0xFFE9F5EE),
    surfaceVariant = Color(0xFF2B3C37), onSurfaceVariant = Color(0xFFB2C5BD),
    surfaceContainerLowest = Color(0xFF0E1916), surfaceContainerLow = Color(0xFF16221F),
    surfaceContainer = Color(0xFF21302B), surfaceContainerHigh = Color(0xFF263731),
    surfaceContainerHighest = Color(0xFF30433C),
    outline = Color(0xFF8B9F96), outlineVariant = Color(0xFF364941),
    error = Color(0xFFFFAA98), onError = Color(0xFF4C1409),
    errorContainer = Color(0xFF54271F), onErrorContainer = Color(0xFFFFDAD1),
)

private val LocalPreset = compositionLocalOf { ThemePreset.FROST }

val Forest: Color
    @Composable get() = LocalPreset.current.palette?.let { Color(it.hero) } ?: ClassicForest
val Mint: Color
    @Composable get() = LocalPreset.current.palette?.let { Color(it.heroMuted) } ?: ClassicMint
val Apricot: Color
    @Composable get() = LocalPreset.current.palette?.let { Color(it.heroAccent) } ?: ClassicApricot

@Composable
internal fun heroColors(): List<Color> {
    val p = LocalPreset.current.palette
    if (p == null) return listOf(Color(0xFF176754), ClassicForest, Color(0xFF0A473B))
    val hero = Color(p.hero)
    return listOf(lerp(hero, Color.White, .07f), hero, lerp(hero, Color.Black, .15f))
}

@Composable
internal fun jarDrawable(): Int = when (LocalPreset.current) {
    ThemePreset.FROST -> R.drawable.coin_jar_frost
    ThemePreset.BLUE -> R.drawable.coin_jar_blue
    ThemePreset.OAT -> R.drawable.coin_jar_oat
    ThemePreset.GRAPHITE -> R.drawable.coin_jar_graphite
    ThemePreset.SYSTEM -> R.drawable.coin_jar
}

private fun paletteScheme(p: ThemePalette): androidx.compose.material3.ColorScheme {
    val base = if (p.dark) Dark else Light
    val background = Color(p.background)
    val foreground = Color(p.foreground)
    val primary = Color(p.primary)
    val onPrimary = Color(p.onPrimary)
    val soft = Color(p.soft)
    val onSoft = Color(p.onSoft)
    val surface = Color(p.surface)
    val container = Color(p.container)
    return base.copy(
        primary = primary, onPrimary = onPrimary, primaryContainer = soft, onPrimaryContainer = onSoft,
        secondary = primary, onSecondary = onPrimary, secondaryContainer = soft, onSecondaryContainer = onSoft,
        tertiary = if (p.dark) Color(0xFFB8C8DD) else Color(0xFF49647C),
        onTertiary = if (p.dark) Color(0xFF263746) else Color.White,
        tertiaryContainer = soft, onTertiaryContainer = onSoft,
        background = background, onBackground = foreground, surface = surface, onSurface = foreground,
        surfaceVariant = container, onSurfaceVariant = Color(p.muted),
        surfaceContainerLowest = background, surfaceContainerLow = Color(p.low),
        surfaceContainer = container, surfaceContainerHigh = Color(p.high), surfaceContainerHighest = Color(p.high),
        surfaceTint = primary, outline = Color(p.outline), outlineVariant = Color(p.high),
        inverseSurface = foreground, inverseOnSurface = background, inversePrimary = if (p.dark) Color(p.hero) else Color(p.heroMuted),
    )
}

data class LedgerColors(
    val saving: Color, val savingSoft: Color,
    val overspend: Color, val overspendSoft: Color, val budgetFill: Color,
) {
    companion object {
        @Composable
        fun current(): LedgerColors = with(MaterialTheme.colorScheme) {
            LedgerColors(primary, primaryContainer, error, errorContainer, primary)
        }
    }
}

private val Type = with(Typography()) {
    copy(
        headlineMedium = headlineMedium.copy(fontSize = 27.sp, lineHeight = 36.sp, letterSpacing = (-0.6).sp),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp),
        titleMedium = titleMedium.copy(fontSize = 17.sp, letterSpacing = 0.sp),
        bodyLarge = bodyLarge.copy(letterSpacing = 0.sp),
        bodyMedium = bodyMedium.copy(letterSpacing = 0.sp),
        labelSmall = labelSmall.copy(fontSize = 12.sp, lineHeight = 17.sp, letterSpacing = 0.sp),
    )
}

@Composable
fun PocketLedgerTheme(content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val preset = ThemePreferences.current
    val dark = preset.palette?.dark ?: systemDark
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    val scheme = preset.palette?.let(::paletteScheme) ?: if (dark) Dark else Light
    CompositionLocalProvider(LocalPreset provides preset) {
        MaterialTheme(colorScheme = scheme, typography = Type, content = content)
    }
}

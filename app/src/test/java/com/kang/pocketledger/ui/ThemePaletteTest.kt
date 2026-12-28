package com.kang.pocketledger.ui

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.pow

class ThemePaletteTest {
    private fun l(c: Int): Double {
        fun f(v: Int): Double = (v / 255.0).let { if (it <= .04045) it / 12.92 else ((it + .055) / 1.055).pow(2.4) }
        return .2126 * f(c ushr 16 and 255) + .7152 * f(c ushr 8 and 255) + .0722 * f(c and 255)
    }
    private fun contrast(a: Int, b: Int): Double {
        val x = l(a); val y = l(b)
        return (maxOf(x,y)+.05)/(minOf(x,y)+.05)
    }
    @Test fun keysStableAndUnknownDefaultsToFrost() {
        ThemePreset.entries.forEach { assertEquals(it, ThemePreset.fromKey(it.name)) }
        assertEquals(ThemePreset.FROST, ThemePreset.fromKey(null))
        assertEquals(ThemePreset.FROST, ThemePreset.fromKey("old-unknown"))
    }
    @Test fun accessibleTextPairs() {
        ThemePreset.entries.forEach { theme ->
            val p = theme.palette ?: return@forEach
            val pairs = listOf(p.primary to p.onPrimary, p.soft to p.onSoft, p.background to p.foreground,
                p.surface to p.foreground, p.surface to p.muted, p.container to p.muted, p.hero to p.heroMuted,
                p.hero to p.heroAccent, p.widgetBody to p.widgetInk, p.widgetBody to p.widgetStatus,
                p.widgetKey to p.widgetInk, p.widgetTag to p.widgetTagInk, p.widgetMore to p.widgetMoreInk)
            pairs.forEachIndexed { i, (a,b) -> assertTrue("${theme.name} pair $i: ${contrast(a,b)}", contrast(a,b) >= 4.5) }
        }
    }
}

package com.kang.pocketledger.widget

import android.content.Context
import android.view.View
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import com.kang.pocketledger.R
import com.kang.pocketledger.ui.ThemePreset
import com.kang.pocketledger.ui.ThemePreferences

/** Same resources and semantic colors for launcher and in-app preview. */
internal object WidgetAppearance {
    private data class Style(val shapes: IntArray, val icons: IntArray, val amount: Int, val status: Int, val keys: Int, val tags: Int)
    private val keyIds = intArrayOf(R.id.widget_key_0, R.id.widget_key_1, R.id.widget_key_2, R.id.widget_key_3,
        R.id.widget_key_4, R.id.widget_key_5, R.id.widget_key_6, R.id.widget_key_7, R.id.widget_key_8, R.id.widget_key_9, R.id.widget_key_decimal)
    private val tagIds = intArrayOf(R.id.widget_tag_1, R.id.widget_tag_2, R.id.widget_tag_3)
    private fun style(context: Context, preset: ThemePreset): Style {
        val p = preset.palette
        if (preset == ThemePreset.SYSTEM || p == null) return Style(
            intArrayOf(R.drawable.widget_body, R.drawable.widget_keypad, R.drawable.widget_key, R.drawable.widget_tag, R.drawable.widget_more),
            intArrayOf(R.drawable.widget_ic_coin, R.drawable.widget_ic_delete, R.drawable.widget_ic_more),
            0xFFFFFFFF.toInt(), context.getColor(R.color.widget_mint), context.getColor(R.color.widget_ink), context.getColor(R.color.widget_green))
        val suffix = when (preset) {
            ThemePreset.FROST -> intArrayOf(R.drawable.widget_frost_body, R.drawable.widget_frost_keypad, R.drawable.widget_frost_key, R.drawable.widget_frost_tag, R.drawable.widget_frost_more, R.drawable.widget_frost_ic_coin, R.drawable.widget_frost_ic_delete, R.drawable.widget_frost_ic_more)
            ThemePreset.BLUE -> intArrayOf(R.drawable.widget_blue_body, R.drawable.widget_blue_keypad, R.drawable.widget_blue_key, R.drawable.widget_blue_tag, R.drawable.widget_blue_more, R.drawable.widget_blue_ic_coin, R.drawable.widget_blue_ic_delete, R.drawable.widget_blue_ic_more)
            ThemePreset.OAT -> intArrayOf(R.drawable.widget_oat_body, R.drawable.widget_oat_keypad, R.drawable.widget_oat_key, R.drawable.widget_oat_tag, R.drawable.widget_oat_more, R.drawable.widget_oat_ic_coin, R.drawable.widget_oat_ic_delete, R.drawable.widget_oat_ic_more)
            ThemePreset.GRAPHITE -> intArrayOf(R.drawable.widget_graphite_body, R.drawable.widget_graphite_keypad, R.drawable.widget_graphite_key, R.drawable.widget_graphite_tag, R.drawable.widget_graphite_more, R.drawable.widget_graphite_ic_coin, R.drawable.widget_graphite_ic_delete, R.drawable.widget_graphite_ic_more)
            ThemePreset.SYSTEM -> error("System handled above")
        }
        return Style(suffix.copyOfRange(0,5), suffix.copyOfRange(5,8), p.widgetInk, p.widgetStatus, p.widgetInk, p.widgetTagInk)
    }

    private fun backgrounds(s: Style) = listOf(android.R.id.background to s.shapes[0], R.id.widget_keypad to s.shapes[1],
        R.id.widget_key_delete to s.shapes[2], R.id.widget_more to s.shapes[4]) +
        keyIds.map { it to s.shapes[2] } + tagIds.map { it to s.shapes[3] }
    private fun texts(s: Style) = listOf(R.id.widget_amount to s.amount, R.id.widget_status to s.status) +
        keyIds.map { it to s.keys } + tagIds.map { it to s.tags }

    fun bind(context: Context, views: RemoteViews) {
        val s = style(context, ThemePreferences.current)
        backgrounds(s).forEach { (id, res) -> views.setInt(id, "setBackgroundResource", res) }
        texts(s).forEach { (id, color) -> views.setTextColor(id, color) }
        views.setTextViewCompoundDrawablesRelative(R.id.widget_status, s.icons[0], 0, 0, 0)
        views.setImageViewResource(R.id.widget_key_delete, s.icons[1])
        views.setImageViewResource(R.id.widget_more, s.icons[2])
    }

    fun preview(root: View, preset: ThemePreset) {
        val s = style(root.context, preset)
        backgrounds(s).forEach { (id, res) -> root.requireViewById<View>(id).setBackgroundResource(res) }
        texts(s).forEach { (id, color) -> root.requireViewById<TextView>(id).setTextColor(color) }
        root.requireViewById<TextView>(R.id.widget_status).setCompoundDrawablesRelativeWithIntrinsicBounds(s.icons[0], 0, 0, 0)
        root.requireViewById<ImageView>(R.id.widget_key_delete).setImageResource(s.icons[1])
        root.requireViewById<ImageView>(R.id.widget_more).setImageResource(s.icons[2])
    }
}

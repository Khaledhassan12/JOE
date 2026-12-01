package com.khaledhassan.joseph.widget

import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.ui.theme.LightDark

/**
 * The colours a widget is painted in when the app's theme is Light or Dark.
 *
 * The same ones the app uses (ui/theme/Theme.kt): white with emerald in Light,
 * black with the lit emerald in Dark. A widget has no Compose theme to read
 * them from, so they are written here once.
 *
 * With the theme on System there is no palette at all ([of] is null): the
 * layouts' own colour resources take the phone's wallpaper colours, light or
 * dark as the phone is, and follow the phone when it changes without the app
 * being asked.
 */
internal class WidgetPalette(
    @DrawableRes val background: Int,
    @DrawableRes val card: Int,
    @ColorInt val text: Int,
    @ColorInt val dim: Int,
    @ColorInt val accent: Int,
    @ColorInt val alarm: Int,
) {
    companion object {
        private val LIGHT = WidgetPalette(
            background = R.drawable.widget_bg_light,
            card = R.drawable.widget_card_light,
            text = 0xFF141414.toInt(),
            dim = 0xFF414942.toInt(),
            accent = 0xFF22B96D.toInt(),
            alarm = 0xFFBE3A2D.toInt(),
        )

        private val DARK = WidgetPalette(
            background = R.drawable.widget_bg_dark,
            card = R.drawable.widget_card_dark,
            text = 0xFFE6E6E6.toInt(),
            dim = 0xFFC3C9C4.toInt(),
            accent = 0xFF3FDC8A.toInt(),
            alarm = 0xFFFF7A6B.toInt(),
        )

        /** The palette for a chosen light or dark; null for System. */
        fun of(choice: LightDark): WidgetPalette? = when (choice) {
            LightDark.PHONE -> null
            LightDark.LIGHT -> LIGHT
            LightDark.DARK -> DARK
        }
    }
}

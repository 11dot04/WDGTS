package com.wdgts.core

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color

/**
 * Material You colours, mapped the way the KWGT set uses them: surfaces from the SECONDARY palette
 * (teal-tinted, not neutral grey), cyan primary for text/accents, lavender tertiary for glyphs.
 */
class Palette private constructor(
    val surface: Int,    // card / container (secondary tone 20)
    val tile: Int,       // inset tiles, darker (secondary tone 10)
    val done: Int,       // a lit-up tile (secondary tone 40)
    val onSurface: Int,
    val muted: Int,
    val faint: Int,
    val accent: Int,     // primary tone 80, the cyan
    val onAccent: Int,
    val tertiary: Int,   // tertiary tone 80, the lavender
) {
    companion object {
        /** The black style: white, the quieter tones as white at lower alpha. Fills become outlines, so every "surface" is white too. */
        private val AOD = Palette(
            surface = Color.WHITE, tile = alpha(Color.WHITE, 90), done = alpha(Color.WHITE, 140),
            onSurface = Color.WHITE, muted = alpha(Color.WHITE, 190), faint = alpha(Color.WHITE, 120),
            accent = Color.WHITE, onAccent = Color.WHITE, tertiary = Color.WHITE,
        )

        fun of(c: Context): Palette {
            if (Look.on()) return AOD
            val night = (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            fun k(id: Int) = c.getColor(id)
            return if (night) Palette(
                surface = k(android.R.color.system_accent2_800),
                tile = k(android.R.color.system_accent2_900),
                done = k(android.R.color.system_accent2_600),
                onSurface = k(android.R.color.system_neutral1_50),
                muted = k(android.R.color.system_accent2_400),
                faint = k(android.R.color.system_accent2_500),
                accent = k(android.R.color.system_accent1_200),
                onAccent = k(android.R.color.system_accent1_900),
                tertiary = k(android.R.color.system_accent3_200),
            ) else Palette(
                surface = k(android.R.color.system_accent2_100),
                tile = k(android.R.color.system_accent2_50),
                done = k(android.R.color.system_accent2_300),
                onSurface = k(android.R.color.system_neutral1_900),
                muted = k(android.R.color.system_accent2_600),
                faint = k(android.R.color.system_accent2_400),
                accent = k(android.R.color.system_accent1_600),
                onAccent = k(android.R.color.system_accent1_0),
                tertiary = k(android.R.color.system_accent3_700),
            )
        }
    }
}

package com.wdgts.hud

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Color

/**
 * What colour the HUD writes in. The HUD sits straight on the wallpaper, so its text has to read against it: light on
 * a dark wallpaper, dark on a light one. That follows the wallpaper, not the phone's light or dark mode (a dark phone
 * can have a pale wallpaper and the other way round).
 *
 * Auto asks the system whether the wallpaper "supports dark text", which is how it decides the colour of the clock and
 * the status bar on the home screen. The preference can fix it to light or dark instead.
 */
object HudInk {
    val LIGHT: Int = Color.WHITE
    val DARK: Int = 0xFF0A0A0A.toInt()

    /** Preference values: follow the wallpaper, always light, always dark. */
    const val AUTO = 0
    const val ALWAYS_LIGHT = 1
    const val ALWAYS_DARK = 2

    /**
     * Set for the length of one preview draw, so the app can show the HUD against its own background instead of the
     * wallpaper. Null in the widget itself.
     */
    val override = ThreadLocal<Int?>()

    fun resolve(c: Context): Int = when (HudPrefs.ink(c)) {
        ALWAYS_LIGHT -> LIGHT
        ALWAYS_DARK -> DARK
        else -> if (wallpaperIsLight(c)) DARK else LIGHT
    }

    /** True when the system says the home wallpaper is light enough for dark text on top of it. */
    fun wallpaperIsLight(c: Context): Boolean = runCatching {
        val colors = WallpaperManager.getInstance(c).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        colors != null && (colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
    }.getOrDefault(false)
}

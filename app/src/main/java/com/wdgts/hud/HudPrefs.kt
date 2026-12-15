package com.wdgts.hud

import android.content.Context

/** HUD settings, kept in their own small preferences file. */
object HudPrefs {
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("hud_prefs", Context.MODE_PRIVATE)

    const val BADGE_OFF = 0
    const val BADGE_DAY_NIGHT = 1
    const val BADGE_ZONE = 2
    const val BADGE_ZONE_AWAY = 3

    /** What sits between the month and the time: nothing, a sun/moon glyph, or the time-zone burst. Off by default. */
    fun badgeMode(c: Context) = sp(c).getInt("badge_mode", BADGE_OFF)
    fun setBadgeMode(c: Context, mode: Int) = sp(c).edit().putInt("badge_mode", mode).apply()

    /** The shape of the time-zone badge: 0 burst, 1 clover, 2 and up the Material shapes of [com.wdgts.hud.engine.HudShapes.badges]. */
    fun badgeShape(c: Context) = sp(c).getInt("badge_shape", 0)
    fun setBadgeShape(c: Context, v: Int) = sp(c).edit().putInt("badge_shape", v).apply()

    const val NOTIF_CHIPS = 0
    const val NOTIF_MARKS = 1

    /** How notifications show: the chips line (an icon and a count per app), or one small Material shape per app after the date line. */
    fun notifStyle(c: Context) = sp(c).getInt("notif_style", NOTIF_CHIPS)
    fun setNotifStyle(c: Context, v: Int) = sp(c).edit().putInt("notif_style", v).apply()

    /** The zone the phone was in when "zone when away" was first used. */
    fun homeZone(c: Context): String? = sp(c).getString("home_zone", null)
    fun setHomeZone(c: Context, id: String) = sp(c).edit().putString("home_zone", id).apply()

    /** true = sun/moon switch at sunrise/sunset, false = at 06:00 and 18:00. */
    fun dayNightBySun(c: Context) = sp(c).getBoolean("day_night_sun", false)
    fun setDayNightBySun(c: Context, on: Boolean) = sp(c).edit().putBoolean("day_night_sun", on).apply()

    /** Apps whose notification counts get a chip; null = the built-in messaging list. */
    fun chipApps(c: Context): Set<String>? = sp(c).getStringSet("chip_apps", null)
    fun setChipApps(c: Context, apps: Set<String>) = sp(c).edit().putStringSet("chip_apps", apps).apply()

    /** The greeting may take over the date line for one minute per part of the day. */
    fun greetingKey(c: Context) = sp(c).getLong("greeting_key", 0L)
    fun greetingStart(c: Context) = sp(c).getLong("greeting_start", 0L)
    fun startGreeting(c: Context, key: Long, now: Long) = sp(c).edit().putLong("greeting_key", key).putLong("greeting_start", now).apply()

    /**
     * Now-playing style: 0 varies per track, 1 title then artist, 2 TITLE (BY) ARTIST, 3 TITLE (c) [ARTIST],
     * 4 TITLE + progress rings + ARTIST, 5 TITLE + album-art strip + ARTIST. Styles 2-5 take one line when they fit.
     */
    fun musicLayout(c: Context) = sp(c).getInt("music_layout", 0)
    fun setMusicLayout(c: Context, v: Int) = sp(c).edit().putInt("music_layout", v).apply()

    /** Drop the artist (keep the title) rather than let a two-line song push the HUD onto a fifth line. On by default. */
    fun dropArtistFirst(c: Context) = sp(c).getBoolean("drop_artist", true)
    fun setDropArtistFirst(c: Context, on: Boolean) = sp(c).edit().putBoolean("drop_artist", on).apply()

    const val CONTROL_ARROW = 0
    const val CONTROL_PAUSE = 1
    const val CONTROL_CASSETTE = 2
    const val CONTROL_TRANSPORT = 3

    /** The button at the end of the now-playing line: the arrow (open the player), a pause pill, the cassette pill, or previous / pause / next. */
    fun musicControl(c: Context) = sp(c).getInt("music_control", CONTROL_ARROW)
    fun setMusicControl(c: Context, v: Int) = sp(c).edit().putInt("music_control", v).apply()

    /** Material You: the date numeral, the weather bubble and the action pills take the system accent colour. */
    fun materialYou(c: Context) = sp(c).getBoolean("material_you", false)
    fun setMaterialYou(c: Context, on: Boolean) = sp(c).edit().putBoolean("material_you", on).apply()

    /** The HUD's text colour: 0 follows the wallpaper (dark text on a light one), 1 always light, 2 always dark. */
    fun ink(c: Context) = sp(c).getInt("hud_ink", 0)
    fun setInk(c: Context, v: Int) = sp(c).edit().putInt("hud_ink", v).apply()

    /** Scale the HUD's text up so it fills the widget's width / height (up to 1.5 x the base size). */
    fun fill(c: Context) = sp(c).getBoolean("hud_fill", true)
    fun setFill(c: Context, on: Boolean) = sp(c).edit().putBoolean("hud_fill", on).apply()

    // ---------------------------------------------------------------- edge padding

    const val EDGE_TIGHT = 0
    const val EDGE_NORMAL = 1
    const val EDGE_ROOMY = 2
    const val EDGE_AUTO = 3

    /** How much air the HUD leaves around its text: tight, normal, roomy, or automatic (tight where the launcher adds its own padding). */
    fun edge(c: Context) = sp(c).getInt("edge", EDGE_AUTO)
    fun setEdge(c: Context, v: Int) = sp(c).edit().putInt("edge", v).apply()

    /** Puts the chosen padding into [com.wdgts.hud.engine.Hud] so sizing, drawing and tap zones all use the same numbers. */
    fun syncGeometry(c: Context, heightPx: Int? = null) {
        var mode = edge(c)
        if (mode == EDGE_AUTO) {
            // launchers pad a widget that is two rows tall or more, and leave a one-row widget alone
            if (heightPx == null) return
            mode = if (heightPx > 100 * c.resources.displayMetrics.density) EDGE_TIGHT else EDGE_NORMAL
        }
        when (mode) {
            EDGE_TIGHT -> { com.wdgts.hud.engine.Hud.PAD_H = 1.2f; com.wdgts.hud.engine.Hud.PAD_V = 1.6f }
            EDGE_ROOMY -> { com.wdgts.hud.engine.Hud.PAD_H = 3f; com.wdgts.hud.engine.Hud.PAD_V = 4f }
            else -> { com.wdgts.hud.engine.Hud.PAD_H = 2f; com.wdgts.hud.engine.Hud.PAD_V = 2.8f }
        }
    }

    /** Draws a thin outline at the edge of the bitmap, to see whether the launcher or the HUD is leaving the margin. */
    fun showBounds(c: Context) = sp(c).getBoolean("show_bounds", false)
    fun setShowBounds(c: Context, on: Boolean) = sp(c).edit().putBoolean("show_bounds", on).apply()

    // ---------------------------------------------------------------- charging

    /** Show "FULL IN ⌊50MIN" beside the charging pill (off by default). */
    fun chargeTime(c: Context) = sp(c).getBoolean("charge_time", false)
    fun setChargeTime(c: Context, on: Boolean) = sp(c).edit().putBoolean("charge_time", on).apply()

    /** What stands beside the port glyph at low charge: 0 PLUG IN, 1 the level, 2 both. */
    fun lowChargeLine(c: Context) = sp(c).getInt("low_line", 0)
    fun setLowChargeLine(c: Context, v: Int) = sp(c).edit().putInt("low_line", v).apply()

    // ---------------------------------------------------------------- streak marks

    const val MARKS_DOTS = 0
    const val MARKS_TALLY = 1
    const val MARKS_HANDS = 2
    const val MARKS_ICONS = 3
    const val MARKS_STRIPES = 4

    /** What the streaks line shows: two staggered rows of dots, tally marks, finger-counting hands, the icons of the apps still open, or slanted stripes. */
    fun streakMarks(c: Context) = sp(c).getInt("streak_marks", MARKS_DOTS)
    fun setStreakMarks(c: Context, v: Int) = sp(c).edit().putInt("streak_marks", v).apply()

    // ---------------------------------------------------------------- data source

    const val SOURCE_BOTH = 0
    const val SOURCE_NATIVE = 1
    const val SOURCE_SMARTSPACER = 2

    /** Where the HUD gets its content: Smartspacer and the app's own sources together, the app's own only, or Smartspacer only. */
    fun source(c: Context) = sp(c).getInt("source", SOURCE_BOTH)
    fun setSource(c: Context, v: Int) = sp(c).edit().putInt("source", v).apply()

    fun usesSmartspacer(c: Context) = source(c) != SOURCE_NATIVE
    fun usesNative(c: Context) = source(c) != SOURCE_SMARTSPACER
}

package com.wdgts.hud

import android.content.Context
import com.wdgts.hud.engine.Block
import com.wdgts.hud.engine.ChipSegment
import com.wdgts.hud.engine.ShapeMark
import com.wdgts.hud.engine.TapRef
import com.wdgts.hud.engine.Token
import com.wdgts.sports.Crest
import com.wdgts.sports.Match
import com.wdgts.widgets.Sched
import java.time.ZoneId
import kotlin.concurrent.thread

/**
 * Sample complications for checking how they look without waiting for the real thing (a match, a sunset, a high AQI).
 * One sample at a time is put at the top of the HUD, in the preview and on the home screen, and it goes away by itself
 * after ten minutes so it is never left on by accident.
 */
object HudMock {
    class Case(val id: String, val label: String)
    class Group(val title: String, val cases: List<Case>)

    val GROUPS = listOf(
        Group(
            "Football",
            listOf(Case("foot_live", "Live"), Case("foot_goal", "Goal"), Case("foot_pre", "Kickoff"), Case("foot_ft", "Full time"), Case("foot_stoppage", "Stoppage")),
        ),
        Group("Sunrise and sunset", listOf(Case("sun_before", "In 20 min"), Case("sun_close", "In 7 min"), Case("sun_after", "Just after"), Case("sun_gauge", "Gauge"))),
        Group("Birthdays", listOf(Case("bday_one", "One"), Case("bday_many", "Several"))),
        Group("Bedtime", listOf(Case("bed", "In 25 min"), Case("bed_close", "In 6 min"))),
        Group("Steps", listOf(Case("steps", "6,432"), Case("steps_goal", "Goal reached"), Case("steps_gauge", "Gauge"))),
        Group("Air and rain", listOf(Case("aqi", "High AQI"), Case("aqi_gauge", "AQI gauge"), Case("rain", "Rain soon"))),
        Group("Remote tools", listOf(Case("t_compass", "Compass"), Case("t_timer", "Timer"), Case("t_sw", "Stopwatch"), Case("t_park", "Car"), Case("t_torch", "Flashlight on"), Case("t_dnd", "DND off"))),
        Group("Quick things", listOf(Case("t_ringer", "Ringer"), Case("t_coin", "Coin"), Case("t_dice", "Dice"), Case("t_speed", "Speed"), Case("t_baro", "Barometer"))),
        Group("Battery", listOf(Case("chg_low", "Low 14%"), Case("chg_plug", "Plugging in"), Case("chg_on", "Charging 62%"))),
        Group("Notifications", listOf(Case("chips2", "Two apps"), Case("chips3", "Three + more"), Case("marks", "Shapes on the date line"))),
        Group("Bluetooth", listOf(Case("bt", "Buds 78%"), Case("bt_low", "Buds 14%"))),
        Group("Event and alarm", listOf(Case("event", "In 40 min"), Case("event_soon", "In 7 min"), Case("event_now", "Now"), Case("alarm", "Alarm"))),
    )

    private const val LIFETIME_MS = 10 * 60_000L
    private const val ARSENAL = "https://a.espncdn.com/i/teamlogos/soccer/500/359.png"
    private const val CHELSEA = "https://a.espncdn.com/i/teamlogos/soccer/500/363.png"

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("hud_mock", Context.MODE_PRIVATE)

    /** The sample on show, or null once it has expired. */
    fun current(c: Context): String? {
        val p = sp(c)
        val id = p.getString("id", null) ?: return null
        return if (System.currentTimeMillis() < p.getLong("until", 0L)) id else null
    }

    /** Shows [id] (null clears it), fetches the two crests the football samples use and refreshes the HUD. */
    fun set(c: Context, id: String?) {
        val app = c.applicationContext
        val until = System.currentTimeMillis() + LIFETIME_MS
        sp(app).edit().putString("id", id).putLong("until", if (id == null) 0L else until).apply()
        if (id != null) Sched.arm(app, HudWidget::class.java, HudWidget.ACTION_TICK, until + 1_000L, 73)
        HudWidget().refreshAll(app)
        if (id != null && id.startsWith("foot")) thread(name = "hud-mock-crests") {
            Crest.ensure(app, ARSENAL); Crest.ensure(app, CHELSEA)
            HudWidget().refreshAll(app)
        }
    }

    private fun match(state: String, hs: String, aw: String, detail: String, now: Long) = Match(
        "mock", "eng.1", state, if (state == "pre") now + 25 * 60_000L else now - 70 * 60_000L,
        "Arsenal", "Chelsea", "ARS", "CHE", hs, aw, detail, ARSENAL, CHELSEA, true, "", detail,
    )

    /** Sample notification marks for the date line, while that sample is on. */
    fun marks(c: Context): List<Token>? {
        if (current(c) != "marks") return null
        val t = TapRef(HudSources.LOCAL, HudSources.SETTINGS)
        return listOf(ShapeMark(0, t), ShapeMark(1, t), ShapeMark(2, t))
    }

    /** The sample's block with the ranking class it would have for real, or null when none is on. */
    fun block(c: Context, now: Long, zone: ZoneId): Pair<Int, Block>? {
        val id = current(c) ?: return null
        fun f(m: Match, scorer: Int = 0, cls: Int = 0) = cls to HudFootball.blockFor(c, m, zone, scorer)
        return when (id) {
            "foot_live" -> f(match("in", "2", "1", "67'", now))
            "foot_goal" -> f(match("in", "2", "1", "67'", now), scorer = 1)
            "foot_stoppage" -> f(match("in", "1", "1", "90'+4'", now))
            "foot_pre" -> f(match("pre", "", "", "", now), cls = 1)
            "foot_ft" -> f(match("post", "3", "1", "FT", now), cls = 1)
            "sun_before" -> 1 to HudNative.sunBlock(c, "SUNSET", now + 20 * 60_000L, now, zone)
            "sun_close" -> 1 to HudNative.sunBlock(c, "SUNSET", now + 7 * 60_000L, now, zone)
            "sun_after" -> 1 to HudNative.sunBlock(c, "SUNSET", now - 4 * 60_000L, now, zone)
            "bday_one" -> 1 to HudNative.bdayBlock(listOf("Aman"))
            "bday_many" -> 1 to HudNative.bdayBlock(listOf("Aman", "Priya", "Rohan"))
            "bed" -> 1 to HudNative.bedBlock(25)
            "bed_close" -> 1 to HudNative.bedBlock(6)
            "steps" -> 3 to HudNative.stepsBlock(6432, false)
            "steps_gauge" -> 3 to HudNative.stepsBlock(6432, false, 0.64f)
            "aqi_gauge" -> 1 to HudNative.aqiBlock(168, 0.56f)
            "sun_gauge" -> 1 to HudNative.sunBlock(c, "SUNSET", now + 12 * 60_000L, now, zone, gauge = true)
            "steps_goal" -> 3 to HudNative.stepsBlock(10250, true)
            "aqi" -> 1 to HudNative.aqiBlock(168)
            "rain" -> 1 to HudNative.rainBlock(20)
            "event" -> HudNative.eventBlock("Weekly design sync", 40)
            "event_soon" -> HudNative.eventBlock("Weekly design sync", 7)
            "event_now" -> HudNative.eventBlock("Weekly design sync", 0)
            "alarm" -> 3 to HudNative.alarmBlock(80)
            "t_compass" -> 0 to HudTools.compassBlock(42f)
            "t_timer" -> 3 to HudTools.timerBlock(7)
            "t_sw" -> 0 to HudTools.stopwatchBlock(192_000L, true, true)
            "t_park" -> 0 to HudTools.parkBlock(340f, 45f)
            "t_torch" -> 0 to HudTools.switchBlock("FLASHLIGHT", true, HudTools.TORCH)
            "t_dnd" -> 0 to HudTools.switchBlock("DO NOT DISTURB", false, HudTools.DND)
            "t_ringer" -> 0 to HudTools.ringerBlock(android.media.AudioManager.RINGER_MODE_VIBRATE)
            "t_coin" -> 0 to HudTools.coinBlock("HEADS")
            "t_dice" -> 0 to HudTools.diceBlock(6)
            "t_speed" -> 0 to HudTools.speedBlock(42f)
            "t_baro" -> 0 to HudTools.baroBlock(1013f, 215f)
            "bt" -> 1 to HudBluetooth.blockFor("NOTHING EAR", 78)
            "bt_low" -> 1 to HudBluetooth.blockFor("NOTHING EAR", 14)
            "chg_low" -> HudSources.chargingBlock(14, false, 1f, null, false)?.let { 3 to it }
            "chg_plug" -> HudSources.chargingBlock(62, true, 0.5f, 45, false)?.let { 3 to it }
            "chg_on" -> HudSources.chargingBlock(62, true, 1f, 45, false)?.let { 3 to it }
            "chips2" -> 2 to Block("chips", listOf(listOf<Token>(
                ChipSegment(AppIconKey("com.whatsapp"), "1", 1), ChipSegment(AppIconKey("com.instagram.android"), "3", 3),
            )), pairable = true)
            "chips3" -> 2 to Block("chips", listOf(listOf<Token>(
                ChipSegment(AppIconKey("com.whatsapp"), "12", 1), ChipSegment(AppIconKey("org.telegram.messenger"), "4", 2),
                ChipSegment(AppIconKey("com.instagram.android"), "2", 2), ChipSegment(null, "+5", 3),
            )), pairable = true)
            else -> null
        }
    }
}

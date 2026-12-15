package com.wdgts.hud

import android.content.Context
import android.text.format.DateFormat
import com.wdgts.hud.engine.Badge
import com.wdgts.hud.engine.BadgeShape
import com.wdgts.hud.engine.Block
import com.wdgts.hud.engine.GlyphToken
import com.wdgts.hud.engine.HudBlocks
import com.wdgts.hud.engine.HudContent
import com.wdgts.hud.engine.HudGlyph
import com.wdgts.hud.engine.HudHeader
import com.wdgts.hud.engine.HudPlan
import com.wdgts.hud.engine.HudZones
import com.wdgts.hud.engine.MoonPhase
import com.wdgts.hud.engine.TapRef
import com.wdgts.hud.engine.Text
import com.wdgts.hud.engine.Token
import com.wdgts.hud.engine.WeatherInfo
import com.wdgts.hud.engine.smartspacer.HudSmartspacerSource
import com.wdgts.widgets.Sched
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Decides what the HUD says right now.
 *   line 1      the date. A greeting may take it over for a minute, a few times a day.
 *   line 2      the weather, right under the date, as in the reference, unless the lines are needed
 *               (then the temperature moves up into line 1 as a chip)
 *   the rest    blocks by relevance: 0 urgent (missed calls, an event in the next ten minutes) > 1 contextual
 *               (Smartspacer's top target, music, look-away, streaks, and the native sunrise/sunset, birthday, bedtime,
 *               air quality, rain) > 2 ambient (tithi, notification chips) > 3 lowest (steps, alarm and event
 *               countdowns, charging); ambient and lowest never use the fifth line
 */
object HudComposer {
    private const val GREETING_MS = 60_000L

    private class Ranked(val cls: Int, val block: Block)

    /** What the last [compose] weighed: each block's relevance class by id, the lines it had, and what it returned. */
    class Snapshot(val slots: Int, val classes: Map<String, Int>, val content: HudContent, val at: Long)

    /** For the app's ranking screen: read-only, written by every compose. */
    @Volatile var last: Snapshot? = null
        private set

    private val SUN_WORDS = Regex("SUNRISE|SUNSET")
    private val LIVE_IDS = setOf("charging", "alarm", "event", "football", "tool")

    /** [slots] = body lines available (3 on a 4-line widget, 4 when the widget is tall enough for five). */
    fun compose(c: Context, slots: Int): HudContent {
        val app = c.applicationContext
        HudPrefs.syncGeometry(app)
        val useSmartspacer = HudPrefs.usesSmartspacer(app)
        val useNative = HudPrefs.usesNative(app)
        if (useSmartspacer) HudSmartspacerSource.ensure(app) { HudWidget().refreshAll(app) }

        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val zdt = ZonedDateTime.now(zone)
        val today = zdt.toLocalDate()
        val greetingOk = greetingAllowed(c, now, zdt.hour, today)

        val ranked = ArrayList<Ranked>()
        HudSources.missedCalls()?.let { ranked += Ranked(0, it.copy(tail = true)) }
        val target = if (useSmartspacer) HudSmartspacerSource.top(c) { b -> adjustTarget(b, greetingOk) } else null
        target?.let { ranked += Ranked(1, it) }
        if (useSmartspacer) HudSmartspacerSource.extras(c, target?.id)?.let { ranked += Ranked(2, it) }   // independent complications fill what is left
        HudSources.music(c)?.let { ranked += Ranked(1, it) }
        HudSources.lookAway(now)?.let { ranked += Ranked(1, it) }
        HudSources.streaks(c, now, zone, today, zdt.hour)?.let { ranked += Ranked(1, it) }
        HudSources.tithi(c, now, zone, today)?.let { ranked += Ranked(2, it.copy(optional = true)) }
        HudSources.chips(c)?.let { ranked += Ranked(2, it.copy(optional = true, tail = true)) }
        HudSources.charging(c)?.let { ranked += Ranked(3, it.copy(optional = true)) }

        // what the tools put on the HUD (the one just pressed first, the running ones among the rest)
        for ((cls, b) in HudTools.blocks(c, now)) { if (cls == 0) ranked.add(0, Ranked(0, b)) else ranked += Ranked(cls, b) }

        // a sample complication from the test screen goes first, whatever the data source is
        HudMock.block(c, now, zone)?.let { (cls, b) -> ranked.add(0, Ranked(cls, b)) }

        // the app's own sources: each speaks only in its window; Smartspacer's equivalent wins the line when both are on
        if (useNative) {
            val fromSmartspacer = ranked.joinToString(" ") { r -> r.block.segments.flatten().filterIsInstance<Text>().joinToString(" ") { it.text } }.uppercase()
            if (!SUN_WORDS.containsMatchIn(fromSmartspacer)) HudNative.sun(c, now, zone, today)?.let { ranked += Ranked(1, it) }
            HudFootball.block(c, now, zone)?.let { (cls, b) ->
                ranked.removeAll { it.block.kind == "sports" }          // Smartspacer's head-to-head card is the same match
                ranked += Ranked(cls, b)
            }
            HudNative.birthday(c, now, today, zdt.hour)?.let { ranked += Ranked(1, it) }
            HudNative.bedtime(c, now, zone, today)?.let { ranked += Ranked(1, it) }
            HudNative.aqi(c, now)?.let { ranked += Ranked(1, it) }
            HudNative.rain(c, now)?.let { ranked += Ranked(1, it) }
            if (target?.kind != "calendar") HudNative.event(c, now)?.let { (cls, b) -> ranked += Ranked(cls, b) }
            HudNative.alarm(c, now)?.let { ranked += Ranked(3, it.copy(optional = true)) }
            HudBluetooth.block(c, now)?.let { (cls, b) -> ranked += Ranked(cls, if (cls >= 2) b.copy(optional = true) else b) }
            // steps are a resting-state complication: any live one (a call, music, an event, an alarm, charging, a score...) drops them
            val live = ranked.any { it.cls <= 1 || it.block.id in LIVE_IDS }
            if (!live) HudNative.steps(c)?.let { ranked += Ranked(4, it.copy(optional = true)) }
        }

        // a greeting takes over line 1 while it is allowed
        var takeover: List<Token>? = null
        var headerTap: TapRef? = null
        val head = ranked.firstOrNull { it.block.headline }
        if (head != null) {
            val first = head.block.segments.firstOrNull { it.isNotEmpty() }
            if (first != null) {
                takeover = first
                headerTap = first.firstNotNullOfOrNull { it.tap }
                val rest = head.block.segments.filter { it.isNotEmpty() }.drop(1)
                ranked.remove(head)
                if (rest.isNotEmpty()) ranked.add(0, Ranked(head.cls, head.block.copy(segments = rest, headline = false, compact = null, folds = emptyList())))
            }
        }

        // weather: the renderer gives it its own line under the date when that displaces nothing, else a temperature chip on line 1
        val weather: WeatherInfo? = (if (useSmartspacer) HudSmartspacerSource.weather() else null) ?: HudSources.weather(c, now, zone, today)
        val weatherBlock = weather?.let { HudBlocks.weather(it).copy(optional = true) }
        val chip = if (weather != null && takeover == null) HudBlocks.temperatureChip(weather.temp, weather.celsius, weather.glyphs) else emptyList()

        // only music and events (calendar-like targets) may take two lines; everything else gets its one-line form
        fun oneLine(b: Block): Block {
            val lines = b.segments.filter { it.isNotEmpty() }
            if (lines.size <= 1 || b.id == "music" || b.kind == "calendar") return b
            return b.copy(segments = listOf(b.compact ?: lines[0]), compact = null)
        }
        val blocks = ranked.sortedBy { it.cls }.map { oneLine(it.block.copy(urgent = it.cls == 0)) }
        val badge = headerBadge(c, now, zone, today, zdt.hour)
        val header = takeover ?: HudHeader.tokens(zdt, DateFormat.is24HourFormat(c), badge)
        val headerNoTime = if (takeover == null) HudHeader.tokens(zdt, DateFormat.is24HourFormat(c), badge, showTime = false) else null
        val content = HudContent(header, blocks, headerExtra = chip, headerTap = headerTap, weather = weatherBlock, headerCompact = headerNoTime, headerMarks = HudMock.marks(c) ?: HudSources.marks(c))
        val classes = LinkedHashMap<String, Int>()
        for (r in ranked.sortedBy { it.cls }) classes.putIfAbsent(r.block.id, r.cls)
        last = Snapshot(slots, classes, content, now)
        return content
    }

    /**
     * What to do with Smartspacer's top target before it is used. Our own now-playing block replaces the music
     * target. A greeting outside its window loses only its greeting line: its complications (the lines under it)
     * still come through; a greeting with nothing under it steps aside for the next target.
     */
    private fun adjustTarget(b: Block, greetingOk: Boolean): Block? {
        val first = (b.segments.firstOrNull()?.firstOrNull { it is Text } as? Text)?.text
        if (first != null && HudSources.isPlayingTitle(first)) return null
        if (b.headline && !greetingOk) {
            val rest = b.segments.filter { it.isNotEmpty() }.drop(1)
            return if (rest.isEmpty()) null else b.copy(segments = rest, headline = false, compact = null, folds = emptyList())
        }
        return b
    }

    /** One minute per part of the day (05-12, 12-17, 17-22), starting with the first time you look at the phone. */
    private fun greetingAllowed(c: Context, now: Long, hour: Int, today: LocalDate): Boolean {
        val part = when (hour) { in 5..11 -> 1; in 12..16 -> 2; in 17..21 -> 3; else -> 0 }
        if (part == 0) return false
        val key = today.toEpochDay() * 10 + part
        if (HudPrefs.greetingKey(c) != key) {
            if (HudSignals.screenOnSince <= 0L) return false   // nobody is looking yet
            HudPrefs.startGreeting(c, key, now)
            Sched.arm(c.applicationContext, HudWidget::class.java, HudWidget.ACTION_TICK, now + GREETING_MS + 1500L, 70)
        }
        return key == HudPrefs.greetingKey(c) && now - HudPrefs.greetingStart(c) < GREETING_MS
    }

    /** What sits between the month and the time, per the setting: sun/moon, or the time-zone burst. */
    private fun headerBadge(c: Context, now: Long, zone: ZoneId, today: LocalDate, hour: Int): Token? = when (HudPrefs.badgeMode(c)) {
        HudPrefs.BADGE_DAY_NIGHT -> {
            val night = if (HudPrefs.dayNightBySun(c)) HudSources.isNight(c, now, zone, today) else hour !in 6..17
            if (night) HudSources.moonElongation(c, zone, today)?.let { MoonPhase(it) } ?: GlyphToken(HudGlyph.MOON) else GlyphToken(HudGlyph.SUN)
        }
        HudPrefs.BADGE_ZONE -> zoneBadge(c, zone)
        HudPrefs.BADGE_ZONE_AWAY -> {
            val home = HudPrefs.homeZone(c) ?: zone.id.also { HudPrefs.setHomeZone(c, it) }
            if (home != zone.id) zoneBadge(c, zone) else null
        }
        else -> null
    }

    /** The time-zone badge in the chosen shape: the Nothing burst, the clover, or one of the Material shapes. */
    private fun zoneBadge(c: Context, zone: ZoneId): Badge {
        val text = zoneAbbreviation(zone)
        return when (val s = HudPrefs.badgeShape(c)) {
            0 -> Badge(BadgeShape.BURST, text)
            1 -> Badge(BadgeShape.CLOVER, text)
            else -> Badge(BadgeShape.SHAPE, text, poly = s - 2)
        }
    }

    /** IST, EST, ... or the offset (+5:30) when the zone has no short name. */
    private fun zoneAbbreviation(zone: ZoneId): String = HudZones.abbreviation(zone)

    /** What each tap zone fires: the date line first, then one per free line. */
    fun lineTaps(content: HudContent, slots: Int): List<TapRef?> =
        listOf(content.headerTap) + HudPlan.lineTaps(content.blocks, slots)
}

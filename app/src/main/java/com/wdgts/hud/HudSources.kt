package com.wdgts.hud

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Color
import android.os.BatteryManager
import android.provider.Telephony
import com.wdgts.core.Prefs
import com.wdgts.hud.engine.ArtStrip
import com.wdgts.hud.engine.Block
import com.wdgts.hud.engine.Badge
import com.wdgts.hud.engine.BadgeShape
import com.wdgts.hud.engine.Chip
import com.wdgts.hud.engine.CountRing
import com.wdgts.hud.engine.HudText
import com.wdgts.hud.engine.Icon
import com.wdgts.hud.engine.IconPill
import com.wdgts.hud.engine.MoonPhase
import com.wdgts.hud.engine.OutlinePill
import com.wdgts.hud.engine.ProgressMark
import com.wdgts.hud.engine.Token
import com.wdgts.hud.engine.ChargePill
import com.wdgts.hud.engine.ChipSegment
import com.wdgts.hud.engine.DotGrid
import com.wdgts.hud.engine.DotRow
import com.wdgts.hud.engine.Tally
import com.wdgts.hud.engine.GlyphToken
import com.wdgts.hud.engine.HudGlyph
import com.wdgts.hud.engine.HudRules
import com.wdgts.hud.engine.HudShapes
import com.wdgts.hud.engine.ShapeMark
import com.wdgts.hud.engine.Stripes
import com.wdgts.hud.engine.TapRef
import com.wdgts.hud.engine.Text
import com.wdgts.hud.engine.Timer
import com.wdgts.hud.engine.WeatherInfo
import com.wdgts.music.MusicState
import com.wdgts.panchang.Astro
import com.wdgts.panchang.Panchang
import com.wdgts.panchang.Paksha
import com.wdgts.panchang.numberFor
import com.wdgts.panchang.sunsetMs
import com.wdgts.widgets.GlyphMask
import com.wdgts.widgets.STREAKS
import com.wdgts.widgets.AppResolver
import com.wdgts.widgets.Streaks
import java.time.LocalDate
import java.time.ZoneId

/** Identifies an app whose monochrome icon the HUD should draw. */
data class AppIconKey(val pkg: String)

/**
 * What the device knows that Smartspacer does not: missed calls, the 20-20-20 look-away nudge, the tithi on the
 * first unlock of the day, the streaks still open late in the evening, and per-app notification counts.
 * Each source only decides what to say; ranking and placement happen in [HudComposer].
 */
object HudSources {
    /** [TapRef.targetId] for taps handled by this app (the action id is one of the constants below). */
    const val LOCAL = "local"
    const val CALLS = "CALLS"
    const val DISMISS_LOOK = "DISMISS_LOOK"
    const val DRIK = "DRIK"
    const val MUSIC_TOGGLE = "MUSIC_TOGGLE"
    const val MUSIC_PREV = "MUSIC_PREV"
    const val MUSIC_NEXT = "MUSIC_NEXT"
    const val SETTINGS = "SETTINGS"
    const val MATCH = "MATCH"
    const val BDAY = "BDAY"
    const val EVENT = "EVENT"
    const val ALARM = "ALARM"
    const val APP_PREFIX = "APP:"

    private fun tap(action: String) = TapRef(LOCAL, action)

    private val MESSAGING = listOf(
        "com.whatsapp", "com.whatsapp.w4b", "com.instagram.android", "org.telegram.messenger",
        "org.thoughtcrime.securesms", "com.facebook.orca", "com.google.android.apps.messaging",
        "com.discord", "com.slack", "com.google.android.gm", "com.snapchat.android",
    )

    /**
     * [SHAKA] NAME (+2) [→]: call me back. One caller is named, the others are a "+n". There is no "MISSED": the shaka
     * says it. When the notification chips fit on the same line they join it (and the arrow steps aside).
     */
    fun missedCalls(): Block? {
        val missed = HudSignals.missed
        if (missed.isEmpty()) return null
        val t = tap(CALLS)
        val line = ArrayList<Token>()
        line += GlyphToken(HudGlyph.SHAKA, t)
        line += Text(missed[0].uppercase(), t)
        if (missed.size > 1) line += OutlinePill("+${missed.size - 1}", t)
        return Block("missed", listOf(line + GlyphToken(HudGlyph.FOLLOWUP, t)), absorbs = "chips", absorbLine = line.toList())
    }

    /** [EYE] LOOK AWAY · 20 FT [→] / ⌊20S */
    fun lookAway(now: Long): Block? {
        val on = HudSignals.screenOnSince
        if (on <= 0 || now - maxOf(on, HudSignals.lookDismissedAt) < 20 * 60_000L) return null
        val t = tap(DISMISS_LOOK)
        return Block(
            "look",
            listOf(
                listOf(GlyphToken(HudGlyph.EYE, t), Text("LOOK AWAY · 20 FT", t), GlyphToken(HudGlyph.FOLLOWUP, t)),
                listOf(Timer("20S", t)),
            ),
        )
    }

    /** [MOON DISC] SP 5 · KARTIK [→], only in the first ten minutes after the first unlock of the day. */
    fun tithi(c: Context, now: Long, zone: ZoneId, today: LocalDate): Block? {
        if (Prefs.hudUnlockDay(c) != today.toEpochDay() || now - Prefs.hudUnlockAt(c) >= 10 * 60_000L) return null
        val d = runCatching {
            Panchang.compute(today, zone, Prefs.lat(c), Prefs.lon(c), Prefs.purnimanta(c))
        }.getOrNull() ?: return null
        val t = tap(DRIK)
        val text = "${if (d.paksha == Paksha.KRISHNA) "KP" else "SP"} ${d.numberFor(Prefs.shukla16(c))} · ${d.month.uppercase()}"
        return Block("tithi", listOf(listOf(MoonPhase(d.elongation.toFloat(), t), Text(text, t), GlyphToken(HudGlyph.FOLLOWUP, t))))
    }

    @Volatile private var moonDay = Long.MIN_VALUE
    @Volatile private var moonE = 0f

    /** Moon - Sun elongation for [today] (sunrise value, cached per day), for the moon-phase glyph. */
    fun moonElongation(c: Context, zone: ZoneId, today: LocalDate): Float? {
        if (today.toEpochDay() == moonDay) return moonE
        val d = runCatching { Panchang.compute(today, zone, Prefs.lat(c), Prefs.lon(c), Prefs.purnimanta(c)) }.getOrNull() ?: return null
        moonE = d.elongation.toFloat()
        moonDay = today.toEpochDay()
        return moonE
    }

    /** 3 STREAKS LEFT / ●●●○○○ ⌊2H 10M, shown from 22:00 until midnight while any streak is still open. */
    fun streaks(c: Context, now: Long, zone: ZoneId, today: LocalDate, hour: Int): Block? {
        val all = Streaks.list(c)
        if (hour < 22 || all.isEmpty()) return null
        val day = today.toEpochDay()
        val total = all.size
        val done = all.count { Streaks.state(c, it, day).doneToday }
        val left = total - done
        if (left <= 0) return null
        val t = tap(SETTINGS)
        val minutes = ((today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - now) / 60_000L).coerceAtLeast(1)
        val marks: List<Token> = when (HudPrefs.streakMarks(c)) {
            HudPrefs.MARKS_TALLY -> listOf(Tally(done, total, t))
            HudPrefs.MARKS_HANDS -> HudRules.hands(left.coerceAtMost(10)).map { GlyphToken(it, t) }
            HudPrefs.MARKS_STRIPES -> listOf(Stripes(done, total, t))
            HudPrefs.MARKS_ICONS -> pendingIcons(c, day, t).ifEmpty { listOf(DotGrid(done, total, t)) }
            else -> listOf(DotGrid(done, total, t))
        }
        val end = HudRules.countdownTokens(minutes.toInt(), t)
        // one line: "3 LEFT", the marks and the time to midnight; the longer wording is used when it fits
        return Block(
            "streaks",
            listOf(listOf<Token>(Text("$left LEFT", t)) + marks + end),
            folds = listOf(listOf<Token>(Text("$left STREAK${if (left > 1) "S" else ""} LEFT", t)) + marks + end),
        )
    }

    /** The monochrome icons of the streak apps still open tonight, in a row (at most five, then "+N"); web tiles and apps without an icon are skipped. */
    private fun pendingIcons(c: Context, day: Long, t: TapRef): List<Token> {
        val open = Streaks.list(c).filter { !Streaks.state(c, it, day).doneToday }
        val pkgs = open.map { AppResolver.resolve(c, it) }.filter { it.isNotEmpty() && GlyphMask.forPackage(c, it) != null }
        if (pkgs.isEmpty()) return emptyList()
        val out = ArrayList<Token>()
        for (p in pkgs.take(5)) out += Icon(AppIconKey(p), t)
        if (pkgs.size > 5) out += Text("+${pkgs.size - 5}", t)
        return out
    }

    fun defaultChipApps(): Set<String> = MESSAGING.toSet()

    /** Notification counts per app, shown as up to three differently shaped chips, busiest first. */
    fun chips(c: Context): Block? {
        if (HudPrefs.notifStyle(c) == HudPrefs.NOTIF_MARKS) return null          // the marks on the date line stand in for the chips line
        val counts = notifCounts(c)
        if (counts.isEmpty()) return null
        val tokens = ArrayList<Token>()
        val sorted = counts.entries.sortedByDescending { it.value }
        val shown = sorted.take(3)
        val rest = sorted.drop(3).sumOf { it.value }
        val total = shown.size + (if (rest > 0) 1 else 0)
        fun role(i: Int) = if (total == 1) 0 else if (i == 0) 1 else if (i == total - 1) 3 else 2
        shown.forEachIndexed { i, (pkg, n) ->
            val t = tap(APP_PREFIX + pkg)
            val count = if (n > 99) "99+" else n.toString()
            // one connected group, like a button group: [icon 1][icon 3]; an app with no glyph gets its name instead
            tokens += if (GlyphMask.forPackage(c, pkg) != null) ChipSegment(AppIconKey(pkg), count, role(i), t)
            else ChipSegment(null, "${label(c, pkg)} $count", role(i), t)
        }
        if (rest > 0) tokens += ChipSegment(null, "+$rest", role(total - 1), tap(SETTINGS))
        return Block("chips", listOf(tokens), pairable = true)
    }

    /** Notification counts of the apps that get a chip (or a mark): the settings list, else the built-in messaging apps. */
    private fun notifCounts(c: Context): Map<String, Int> {
        val allowed = HudPrefs.chipApps(c) ?: MESSAGING.toSet()
        val counts = HashMap<String, Int>()
        for (pkg in allowed) HudSignals.counts[pkg]?.takeIf { it > 0 }?.let { counts[pkg] = it }
        val sms = HudSignals.smsCount(c)
        if (sms > 0) Telephony.Sms.getDefaultSmsPackage(c)?.takeIf { it in allowed }?.let { counts[it] = sms }
        return counts
    }

    /**
     * The notification marks: one small Material shape in the ink colour for each app with notifications, busiest first,
     * at most four and then a "+". An app keeps its shape ([HudShapes.markFor]); a tap opens it. No colour and no count,
     * on purpose: the HUD is monochrome, and the shape only says which app is waiting.
     */
    fun marks(c: Context): List<Token> {
        if (HudPrefs.notifStyle(c) != HudPrefs.NOTIF_MARKS) return emptyList()
        val sorted = notifCounts(c).entries.sortedByDescending { it.value }
        if (sorted.isEmpty()) return emptyList()
        val out = ArrayList<Token>()
        for ((pkg, _) in sorted.take(MAX_MARKS)) out += ShapeMark(HudShapes.markFor(pkg), tap(APP_PREFIX + pkg))
        if (sorted.size > MAX_MARKS) out += Text("+", tap(SETTINGS))
        return out
    }

    private const val MAX_MARKS = 4

    private fun label(c: Context, pkg: String): String =
        runCatching { c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(pkg, 0)).toString() }
            .getOrDefault(pkg.substringAfterLast('.')).uppercase().take(4)

    /** Apps worth offering in Settings: the messaging list that is installed, plus whatever is notifying right now. */
    fun candidateApps(c: Context): List<Pair<String, String>> {
        val pkgs = LinkedHashSet<String>()
        pkgs += MESSAGING.filter { runCatching { c.packageManager.getApplicationInfo(it, 0) }.isSuccess }
        pkgs += HudSignals.counts.keys
        Telephony.Sms.getDefaultSmsPackage(c)?.let { pkgs += it }
        return pkgs.map { it to label(c, it) }.sortedBy { it.second }
    }

    /**
     * The now-playing block, with the player's own icon. Styles (see [HudPrefs.musicLayout]):
     *  1 plain      [icon] TITLE [→] / ARTIST
     *  2 by         [icon] TITLE (BY) ARTIST           (BY: a small knocked-out word in a filled circle)
     *  3 copyright  [icon] TITLE (c) [ARTIST]
     *  4 progress   [icon] TITLE [three rings, filled to the track position] ARTIST
     *  5 cover      [icon] TITLE [colour bar | cover | colour bar] ARTIST
     * 0 picks one per track so it does not flicker between updates. Styles 2-5 take a single line when it fits
     * (first with the button, then without) and otherwise two: the title line, then the artist with the same ornament.
     * The button at the end is the arrow, a pause pill, the cassette pill, or previous | pause | next ([HudPrefs.musicControl]).
     * Titles are cleaned of "(Official Video)" and friends.
     */
    fun music(c: Context): Block? {
        if (!(MusicState.hasSession && MusicState.playing)) return null
        val title = HudText.cleanTitle(MusicState.title).uppercase()
        if (title.isBlank()) return null
        val artist = HudText.cleanArtist(MusicState.artist).uppercase()
        val pkg = MusicState.pkg
        val t = tap(APP_PREFIX + pkg)
        val lead: Token = if (GlyphMask.forPackage(c, pkg) != null) Icon(AppIconKey(pkg), t) else GlyphToken(HudGlyph.MUSIC_NOTE, t)
        val control: List<Token> = when (HudPrefs.musicControl(c)) {
            HudPrefs.CONTROL_PAUSE -> listOf(GlyphToken(HudGlyph.PAUSE, tap(MUSIC_TOGGLE)))
            HudPrefs.CONTROL_CASSETTE -> listOf(GlyphToken(HudGlyph.CASSETTE, tap(MUSIC_TOGGLE)))
            // a connected group, like the Material button group: previous | pause | next, all filled with the icons knocked out
            HudPrefs.CONTROL_TRANSPORT -> listOf(
                ChipSegment(GlyphKey(HudGlyph.SKIP_PREV), "", 1, tap(MUSIC_PREV)),
                ChipSegment(GlyphKey(HudGlyph.PAUSE_BARS), "", 2, tap(MUSIC_TOGGLE), wide = true),
                ChipSegment(GlyphKey(HudGlyph.SKIP_NEXT), "", 3, tap(MUSIC_NEXT)),
            )
            else -> listOf(GlyphToken(HudGlyph.FOLLOWUP, t))
        }
        if (artist.isBlank()) return Block("music", listOf(listOf<Token>(lead, Text(title, t)) + control))

        val art = MusicState.art
        var style = HudPrefs.musicLayout(c)
        if (style == 0) style = 2 + Math.floorMod((title + artist).hashCode(), 4)     // 2..5; plain is only for when it is chosen
        if (style == 5 && art == null) style = 2

        val head = listOf(lead, Text(title, t))
        // [orn] sits between title and artist; [name] is the artist as the style writes it
        val orn: Token
        val name: Token
        val tail: List<Token>
        when (style) {
            2 -> { orn = Badge(BadgeShape.CIRCLE, "BY", t); name = Text(artist, t); tail = emptyList() }
            3 -> { orn = GlyphToken(HudGlyph.COPYRIGHT, t); name = Text("[$artist]", t); tail = emptyList() }
            4 -> { orn = ProgressMark(MusicState.progress(), t); name = Text(artist, t); tail = emptyList() }
            5 -> { val f = artFocus(); orn = ArtStrip(art, f.first, f.second, t); name = Text(artist, t); tail = emptyList() }
            else -> { orn = Text("·"); name = Text(artist, t); tail = emptyList() }
        }
        val oneLine = if (style == 1) emptyList() else head + orn + name + tail
        val second: List<Token> = if (style == 1) listOf(name)
            else if (style == 2) listOf(name)                 // BY only makes sense inline; under the title it is just the artist
            else listOf(orn, name)
        val compact = listOf<Token>(lead, Text(title, t), orn, name) + control
        val folds = if (oneLine.isEmpty()) emptyList() else listOf(oneLine + control, oneLine)
        // without the artist, so a two-line song does not need the fifth line (the setting can turn that off)
        val slim = if (HudPrefs.dropArtistFirst(c)) head + control else null
        return Block("music", listOf(head + control, second), compact = compact, folds = folds, slim = slim)
    }

    /** Where the subject of the cover is (0..1), from ML Kit's cut-out: the centre of its opaque pixels. 0.5 / 0.5 until the cut-out is ready. */
    @Volatile private var focusKey: Bitmap? = null
    @Volatile private var focusValue = 0.5f to 0.5f

    private fun artFocus(): Pair<Float, Float> {
        val cut = MusicState.cutout ?: return 0.5f to 0.5f
        if (cut.isRecycled) return 0.5f to 0.5f
        if (cut === focusKey) return focusValue
        val n = 48
        val small = Bitmap.createScaledBitmap(cut, n, n, true)
        val rows = IntArray(n)
        val cols = IntArray(n)
        for (y in 0 until n) for (x in 0 until n) {
            if (Color.alpha(small.getPixel(x, y)) / 255f > 0.35f) { rows[y]++; cols[x]++ }
        }
        if (small !== cut) small.recycle()
        // the subject's box, ignoring stray specks (a row or column needs at least two marked cells)
        val top = rows.indexOfFirst { it >= 2 }
        val bottom = rows.indexOfLast { it >= 2 }
        val left = cols.indexOfFirst { it >= 2 }
        val right = cols.indexOfLast { it >= 2 }
        focusValue = if (top < 0 || left < 0) (0.5f to 0.5f) else {
            val t = top.toFloat() / n
            val b = (bottom + 1).toFloat() / n
            val cx = (left + right + 1) / 2f / n
            // a subject taller than the strip is framed from the top (head and shoulders), not by its middle
            val cy = if (b - t > 0.5f) t + 0.25f else (t + b) / 2f
            cx to cy
        }
        focusKey = cut
        return focusValue
    }

    /** True when [text] is the track that is playing (so Smartspacer's own now-playing target can step aside). */
    fun isPlayingTitle(text: String): Boolean {
        if (!(MusicState.hasSession && MusicState.playing)) return false
        val t = text.trim()
        return t.equals(MusicState.title.trim(), ignoreCase = true) || MusicState.clean(t).equals(MusicState.title, ignoreCase = true)
    }

    /**
     * [USB-C] FULL IN ⌊40MIN, or TO 80% IN when the charging policy holds the battery at 80 %. The system's estimate
     * (computeChargeTimeRemaining) is used when it has one and the target is 100 %; otherwise the time is worked out from the
     * charge counter and the current. Without any estimate: [USB-C] CHARGING (42%), so a plugged-in phone always shows it.
     */
    fun charging(c: Context): Block? {
        val bi = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val plugged = bi.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val bm = c.getSystemService(BatteryManager::class.java)
        val level = bi.getIntExtra(BatteryManager.EXTRA_LEVEL, -1).let { l -> if (l < 0) -1 else l * 100 / bi.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1) }
        val low = HudPrefs.lowChargeLine(c)
        if (!plugged) return chargingBlock(level, false, 1f, null, false, lowLine = low)
        val limited = chargeLimited(bm) && level in 0..79
        val ms = if (!limited) bm.computeChargeTimeRemaining().takeIf { it > 0 } ?: estimateChargeMs(bm, 100)
                 else estimateChargeMs(bm, 80)
        val minutes = if (ms in 1..(24L * 3_600_000L)) (ms / 60_000L).coerceAtLeast(1).toInt() else null
        val held = chargeLimited(bm) && level >= 80
        return chargingBlock(level, true, HudSignals.plugProgress(System.currentTimeMillis()), minutes, limited, held, HudPrefs.chargeTime(c), low)
    }

    /**
     * The charging complication: the USB-C port as a battery. Plugged in it is the port filling in to a solid pill with the
     * charge level over it (and "FULL IN ⌊50MIN" beside it only if the setting asks). Unplugged it appears only at 20% or
     * less, with "PLUG IN" or the level beside it ([lowLine]: 0 PLUG IN, 1 the level, 2 both). [progress] animates the plug
     * going in. Also used for the test samples.
     */
    fun chargingBlock(
        level: Int, plugged: Boolean, progress: Float, minutes: Int?, limited: Boolean,
        held: Boolean = false, showTime: Boolean = false, lowLine: Int = 0,
    ): Block? {
        val t = tap(SETTINGS)
        if (level < 0 && plugged) return Block("charging", listOf(listOf<Token>(GlyphToken(HudGlyph.USB_C), Text("CHARGING", t))), pairable = true)
        if (!plugged) {
            if (level !in 0..20) return null
            val line = ArrayList<Token>()
            line += ChargePill(level, false, 1f, t)
            if (lowLine != 1) line += Text("PLUG IN", t)
            if (lowLine != 0) line += OutlinePill("$level%", t)
            return Block("charging", listOf(line), pairable = true)
        }
        val line = ArrayList<Token>()
        line += ChargePill(level, true, progress, t)
        if (held) line += Text("HELD AT 80%", t)
        else if (showTime && minutes != null) {
            line += Text(if (limited) "TO 80% IN" else "FULL IN", t)
            line += HudRules.countdownTokens(minutes, t)
        }
        return Block("charging", listOf(line), pairable = true)
    }

    // BatteryManager's charging-policy constants are hidden API (not in the public SDK), so these are their AOSP values.
    // getIntProperty is wrapped in runCatching wherever it is used, so an unknown id only yields "no limit detected".
    private const val CHARGING_POLICY_PROPERTY = 9
    private const val CHARGING_POLICY_DEFAULT = 1

    /** True when the system's charging policy is something other than the default (adaptive / long-life: it stops at about 80 %). */
    private fun chargeLimited(bm: BatteryManager): Boolean {
        val p = runCatching { bm.getIntProperty(CHARGING_POLICY_PROPERTY) }.getOrDefault(0)
        return p != 0 && p != Int.MIN_VALUE && p != CHARGING_POLICY_DEFAULT
    }

    /** Milliseconds until [target] percent from the charge counter (µAh) and the current (µA); -1 when the device reports neither. */
    private fun estimateChargeMs(bm: BatteryManager, target: Int): Long {
        fun prop(id: Int) = runCatching { bm.getIntProperty(id) }.getOrDefault(Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }
        val cur = prop(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)?.let { Math.abs(it.toLong()) } ?: return -1
        val counter = prop(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)?.toLong() ?: return -1
        val pct = prop(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: return -1
        if (cur <= 0 || counter <= 0 || pct <= 0) return -1
        val microAmps = if (cur < 20_000) cur * 1000 else cur           // some devices report mA
        val remaining = counter * 100 / pct * target / 100 - counter     // µAh still to go
        if (remaining <= 0) return -1
        return remaining * 3_600_000L / microAmps
    }

    /** What the battery reports, for working out why a charging time does not show. */
    fun chargingDump(c: Context): String {
        val bi = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = c.getSystemService(BatteryManager::class.java)
        fun prop(name: String, id: Int) = "$name=" + runCatching { bm.getIntProperty(id) }.getOrElse { "error ${it.javaClass.simpleName}" }
        return listOf(
            "plugged=${bi?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)} status=${bi?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)} level=${bi?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)}/${bi?.getIntExtra(BatteryManager.EXTRA_SCALE, -1)}",
            "computeChargeTimeRemaining=${runCatching { bm.computeChargeTimeRemaining() }.getOrElse { "error ${it.javaClass.simpleName}" }} ms",
            prop("charging_policy", CHARGING_POLICY_PROPERTY) + " (default=${CHARGING_POLICY_DEFAULT})",
            prop("current_now(uA)", BatteryManager.BATTERY_PROPERTY_CURRENT_NOW),
            prop("current_average(uA)", BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE),
            prop("charge_counter(uAh)", BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER),
            prop("capacity(%)", BatteryManager.BATTERY_PROPERTY_CAPACITY),
            "own estimate to 100%=${estimateChargeMs(bm, 100)} ms, to 80%=${estimateChargeMs(bm, 80)} ms",
        ).joinToString("\n")
    }

    /** Open-Meteo weather from Weather.kt, used when Smartspacer has none. */
    fun weather(c: Context, now: Long, zone: ZoneId, today: LocalDate): WeatherInfo? {
        val (temp, word, _) = Prefs.weather(c) ?: return null
        val look = HudRules.weatherLook(word, isNight(c, now, zone, today))
        return WeatherInfo(temp, true, look?.word, look?.glyphs.orEmpty())
    }

    fun isNight(c: Context, now: Long, zone: ZoneId, today: LocalDate): Boolean {
        val lat = Prefs.lat(c)
        val lon = Prefs.lon(c)
        return now < Astro.sunriseMs(today, zone, lat, lon) || now >= Astro.sunsetMs(today, zone, lat, lon)
    }
}

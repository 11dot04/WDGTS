package com.wdgts.hud.engine

/** Identifies what a tap should fire. targetId "local" = one of the HudSources action ids; anything else = a Smartspacer target. */
data class TapRef(val targetId: String, val actionId: String?)

/** Every SVG the HUD draws; [res] is the file name (no extension) under assets/glyphs/. */
enum class HudGlyph(val res: String) {
    SUN("hud_wx_sunny"), MOON("hud_wx_clear_night"), CLOUD("hud_wx_cloudy"),
    BREEZY("hud_wx_breezy"), RAIN("hud_wx_rain"), HAIL("hud_wx_hail"),
    THUNDER("hud_wx_thunder"), TORNADO("hud_wx_tornado"), SNOW("hud_wx_snow"),
    FLOOD("hud_wx_flood"), HAZE("hud_wx_haze"), HURRICANE("hud_wx_hurricane"),
    STORM("hud_wx_storm"), SEVERE("hud_wx_severe"),

    SPEAK("hud_speak"), FOLLOWUP("hud_followup"),

    HAND_1("hud_hand_1"), HAND_2("hud_hand_2"), HAND_3("hud_hand_3"), HAND_4("hud_hand_4"), HAND_5("hud_hand_5"),

    TEMP_100_80("hud_temp_100_80"), TEMP_70_60("hud_temp_70_60"), TEMP_50_30("hud_temp_50_30"),
    TEMP_20_10("hud_temp_20_10"), TEMP_9_0("hud_temp_9_0"),

    UNIT_F("hud_unit_f"), UNIT_C("hud_unit_c"), UNIT_K("hud_unit_k"),

    EYE("hud_eye"), PHONE("hud_phone"), CALENDAR("hud_calendar"), MOON_DISC("hud_moon_disc"),
    MUSIC_NOTE("hud_music_note"), USB_C("hud_usb_c"),
    SHAKA("hud_shaka"), STAR4("hud_star4"), ARROW_NE("hud_arrow_ne"),

    /** Player styles: the circled C used as (c), and the two single player buttons. */
    COPYRIGHT("hud_unit_c"), PAUSE("hud_pause_pill"), CASSETTE("hud_cassette_pill"),

    /** The add pill (a plus knocked out of a stadium); with FOLLOWUP and ARROW_NE it takes turns as the action pill ([ActionPills]). */
    ADD("hud_add_pill"),

    /** Material Symbols (rounded, filled) for the native complications; BALLOON and ZZZ are drawn in the Nothing style. */
    TWILIGHT("hud_m_twilight"), MASK("hud_m_masks"), THUMB_UP("hud_m_thumb_up"), STEPS("hud_m_steps"), ALARM("hud_m_alarm"),
    BALLOON("hud_balloon"), ZZZ("hud_zzz"),

    /** The arrow of the follow-up pill on its own, pointing up: the compass needle. */
    NEEDLE("hud_needle"),

    /** The filled transport icons knocked out of the previous / pause / next segments, and the earbuds of the battery complication. */
    SKIP_PREV("hud_m_skip_prev"), SKIP_NEXT("hud_m_skip_next"), PAUSE_BARS("hud_m_pause"), EARBUDS("hud_m_earbuds");

    val isWeather get() = name in WEATHER
    val isHand get() = name.startsWith("HAND_")
    val isUnit get() = name.startsWith("UNIT_")

    private companion object {
        val WEATHER = setOf("SUN", "MOON", "CLOUD", "BREEZY", "RAIN", "HAIL", "THUNDER", "TORNADO", "SNOW", "FLOOD", "HAZE", "HURRICANE", "STORM", "SEVERE")
    }
}

/** The brutalist badge shapes drawn in code (text knocked out of them); SHAPE is one of the Material 3 Expressive shapes, picked by [Badge.poly]. */
enum class BadgeShape { BURST, CLOVER, CIRCLE, SHAPE }

sealed interface Token {
    val tap: TapRef? get() = null
}

/** Free text in the body size; split into words for wrapping. */
data class Text(val text: String, override val tap: TapRef? = null) : Token

/** Filled pill, text knocked out (the date numeral). Fixed width. */
data class NumeralPill(val text: String, override val tap: TapRef? = null) : Token

/** Outlined pill, fixed width, 3 characters (the month). */
data class MonthPill(val text: String, override val tap: TapRef? = null) : Token

/** Filled stadium sized to its text with the text knocked out: the match minute between the scores (67'), or the kickoff time. */
data class ScorePill(val text: String, override val tap: TapRef? = null) : Token

/** Outlined pill sized to its text (chips such as IG 1, SMS 14). */
data class OutlinePill(val text: String, override val tap: TapRef? = null) : Token

/** Filled speech-bubble pill, word knocked out (weather condition). */
data class Bubble(val word: String, override val tap: TapRef? = null) : Token

data class GlyphToken(val glyph: HudGlyph, override val tap: TapRef? = null) : Token

/** A filled stadium with a host-drawn icon knocked out of it: the icon half of a complication ([icon pill][value pill]). */
data class IconPill(val icon: Any, override val tap: TapRef? = null) : Token

/** A ring sized to its text: small counts, like the circled C. */
data class CountRing(val text: String, override val tap: TapRef? = null) : Token

/** A burst or clover badge with a short text knocked out (time zone, notification counts). */
data class Badge(val shape: BadgeShape, val text: String, override val tap: TapRef? = null, val poly: Int = 0) : Token

/** An icon drawn by the host app through [IconPainter] (for icons that have no SVG yet). */
data class Icon(val key: Any, override val tap: TapRef? = null) : Token

/** Outlined pill with a leading icon drawn by the host app (e.g. a messaging app's monochrome icon) and a short text. */
data class Chip(val icon: Any, val text: String, override val tap: TapRef? = null) : Token

/** A row of dots: [done] filled, the rest outlined (progress such as streaks). */
data class DotRow(val done: Int, val total: Int, override val tap: TapRef? = null) : Token

/**
 * One segment of a connected group, like a Material button group: a filled rounded rectangle with the icon and the count
 * knocked out. [role] says which corners are round: 0 alone, 1 first, 2 middle, 3 last.
 */
data class ChipSegment(val icon: Any?, val text: String, val role: Int = 0, override val tap: TapRef? = null, val iconRight: Boolean = false, val wide: Boolean = false) : Token

/**
 * The USB-C port glyph (a ring with a bar inside it, the gap between them knocked out) as the battery. Unplugged it is
 * just the port, shown when the charge is low. Plugged in, the gap fills ([progress] 0..1, the plug going in) until the
 * whole thing is a solid pill; the charge [level] is a second layer over it, in the Material You accent, filling from the
 * left; the percentage is knocked out of both.
 */
data class ChargePill(val level: Int, val plugged: Boolean, val progress: Float = 1f, override val tap: TapRef? = null) : Token

/**
 * A gauge as a pill: solid, with the part up to [frac] (0..1) in the Material You accent and the text knocked out of both.
 * The charging pill's language, for steps toward the goal, the air quality on its scale, the day until sunset.
 */
data class LevelPill(val frac: Float, val text: String, override val tap: TapRef? = null) : Token

/** A switch: an outlined track with a knob. On = filled knob at the right, off = outlined knob at the left. */
data class TogglePill(val on: Boolean, override val tap: TapRef? = null) : Token

/** A needle that points to north when the phone faces [heading] degrees (0 = north, clockwise). */
data class HeadingArrow(val heading: Float, override val tap: TapRef? = null) : Token

/** The same dots as [DotRow] in two staggered rows, diagonally stacked, so a long row takes half the width. */
data class DotGrid(val done: Int, val total: Int, override val tap: TapRef? = null) : Token

/** Tally marks: four bars and a slash per five. Done ones are solid, the rest thin. */
data class Tally(val done: Int, val total: Int, override val tap: TapRef? = null) : Token

/** One notification mark: a small Material 3 Expressive shape in the ink colour, [shape] picking it from [HudShapes.marks] (stable per app). */
data class ShapeMark(val shape: Int, override val tap: TapRef? = null) : Token

/** Slanted bars, one per streak: [done] solid, the rest outlined (like the dots). */
data class Stripes(val done: Int, val total: Int, override val tap: TapRef? = null) : Token

/** A battery as a ring that fills clockwise from the top, with the percentage inside. */
data class BatteryRing(val level: Int, override val tap: TapRef? = null) : Token

/** Rounded corner bracket + underline with text above it (the "7MIN" countdown). */
data class Timer(val text: String, override val tap: TapRef? = null) : Token

/**
 * The album cover cropped to a landscape strip, centred on its subject ([focusX], [focusY] in 0..1, from ML Kit's
 * subject cut-out; 0.5 when there is none). [art] is a Bitmap, kept untyped so this file stays pure.
 */
data class ArtStrip(val art: Any?, val focusX: Float = 0.5f, val focusY: Float = 0.5f, override val tap: TapRef? = null) : Token

/** The moon as it is now: a bumpy ring with the lit part filled and craters knocked out. [elongation] is Moon - Sun in degrees (0 new, 180 full). */
data class MoonPhase(val elongation: Float, override val tap: TapRef? = null) : Token

/** Four overlapping rings; ring n is completely filled once the track passes n x 25 %, never partly ([HudRules.ringsFilled]). */
data class ProgressMark(val fraction: Float, override val tap: TapRef? = null) : Token

/** The solid block after the time. */
data object Cursor : Token

/** One explicit space-width gap. */
data object Space : Token

/**
 * One target (or the weather) as a group of lines: each non-empty segment is exactly one line,
 * wrapped never, ellipsized when too long. [pinLine] pins the block to a dynamic line (0..2).
 */
data class Block(
    val id: String,
    val segments: List<List<Token>>,
    val pinLine: Int? = null,
    /** Optional tag used to de-duplicate sources, e.g. "calendar". */
    val kind: String? = null,
    /** A headline block (e.g. the morning greeting) may take over the header line while it is relevant. */
    val headline: Boolean = false,
    /** Ambient blocks never use the fifth line; they only get the first [Hud.AMBIENT_BODY_LINES] body lines. */
    val optional: Boolean = false,
    /** A one-line version used when only one line is left, e.g. TITLE — SUBTITLE [→] instead of dropping the subtitle. */
    val compact: List<Token>? = null,
    /**
     * One-line versions in order of preference. The first that fits the line replaces the block's segments
     * (a target with its icon and state: HALO FAN [fan] ON [→]); when none fits the segments are used as they are.
     */
    val folds: List<List<Token>> = emptyList(),
    /**
     * When the block with this id is also on screen and its first line fits after [absorbLine] on one line,
     * the two become one line (missed call + notification chips); otherwise they stay as they are.
     */
    val absorbs: String? = null,
    val absorbLine: List<Token> = emptyList(),
    /** Only an urgent block (a live match, a missed call, an event in minutes) may use the fifth line. */
    val urgent: Boolean = false,
    /** A short, self-contained line (air quality, steps, rain...) that may share its line with another pairable block when both fit. */
    val pairable: Boolean = false,
    /** Pairing prefers a partner from the same group (rain, air quality and sunrise/sunset are all "weather"). */
    val group: String? = null,
    /** Goes on the last line of the content, after everything else (calls and notification chips), but keeps its place when space is short. */
    val tail: Boolean = false,
    /** Dropped first when the weather would rather have its own line than a temperature chip on line 1. */
    val droppable: Boolean = false,
    /**
     * A one-line version without the secondary information (the music block without its artist). Used instead of
     * reaching for the fifth line: the packer swaps it in when the block's two lines would push the content past
     * [Hud.AMBIENT_BODY_LINES] body lines.
     */
    val slim: List<Token>? = null,
)

/**
 * [headerExtra] is appended to the header only if the whole line still fits (the temperature chip);
 * [headerTap] is what a tap on line 1 fires (null = settings).
 */
data class HudContent(
    val header: List<Token>,
    val blocks: List<Block>,
    val headerExtra: List<Token> = emptyList(),
    val headerTap: TapRef? = null,
    /**
     * The weather as its own line. The renderer uses it when it fits without pushing anything else off the widget;
     * otherwise it falls back to [headerExtra] (the temperature chip) on line 1 with [headerCompact] (the header without the time).
     */
    val weather: Block? = null,
    val headerCompact: List<Token>? = null,
    /** Notification marks, appended after the date line (and its extras) when the whole line still fits. */
    val headerMarks: List<Token> = emptyList(),
)

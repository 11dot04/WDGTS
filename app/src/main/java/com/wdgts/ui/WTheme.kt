@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalTextApi::class)

package com.wdgts.ui

import android.app.Activity
import android.content.Context
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat

// ==========================================================
// APP-ONLY SETTINGS
// How the app itself looks. Kept apart from Prefs (which belongs to the widgets) and held as Compose state,
// so a switch recolours the whole app the moment it flips.
// ==========================================================
object UiPrefs {
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("wdgts_ui", Context.MODE_PRIVATE)
    private var loaded = false

    /** Swap the acid green for the system accent colour. */
    var materialYou by mutableStateOf(false); private set

    /** "flow" (black, filled pills, the Nothing side) or "brick" (paper, outlined pills, the Strava side). */
    var theme by mutableStateOf("flow"); private set

    /** "system" (really: whichever side the theme lives on), "light" or "dark". */
    var appearance by mutableStateOf("system"); private set
    var reducedMotion by mutableStateOf(false); private set
    var haptics by mutableStateOf(true); private set

    /** The small technical marks (ticks, spec lines, six-ray stars). */
    var micro by mutableStateOf(true); private set

    /** False until the first-run intro has been finished or skipped. */
    var onboarded by mutableStateOf(true); private set

    fun load(c: Context) {
        if (loaded) return
        loaded = true
        val s = sp(c)
        materialYou = s.getBoolean("material_you", false)
        appearance = s.getString("appearance", "system") ?: "system"
        theme = s.getString("theme", "flow") ?: "flow"
        reducedMotion = s.getBoolean("reduced_motion", false)
        haptics = s.getBoolean("haptics", true)
        micro = s.getBoolean("micro", true)
        onboarded = s.getBoolean("onboarded", false)
    }

    fun setMaterialYou(c: Context, v: Boolean) { materialYou = v; sp(c).edit().putBoolean("material_you", v).apply() }
    fun setTheme(c: Context, v: String) { theme = v; sp(c).edit().putString("theme", v).apply() }
    fun setAppearance(c: Context, v: String) { appearance = v; sp(c).edit().putString("appearance", v).apply() }
    fun setReducedMotion(c: Context, v: Boolean) { reducedMotion = v; sp(c).edit().putBoolean("reduced_motion", v).apply() }
    fun setHaptics(c: Context, v: Boolean) { haptics = v; sp(c).edit().putBoolean("haptics", v).apply() }
    fun setMicro(c: Context, v: Boolean) { micro = v; sp(c).edit().putBoolean("micro", v).apply() }
    fun setOnboarded(c: Context, v: Boolean) { onboarded = v; sp(c).edit().putBoolean("onboarded", v).apply() }
}

// ==========================================================
// PALETTE
// Two themes, both monochrome: the only colour in the app is what the widgets themselves carry (crests, album art,
// the moon). Same roles as before:
//   paper    the page
//   ink      text, outlines, and everything switched on
//   surface  the fill of a pill or plate (Brick has none: it is paper, and the shape is drawn as an outline)
// FLOW is black with filled pills, BRICK is paper with outlined ones. Material You swaps the ink for the system accent.
// ==========================================================
@Immutable
class WPalette(
    val dark: Boolean,
    /** Brick: shapes are outlines, not fills. */
    val brick: Boolean,
    val paper: Color,
    val ink: Color,
    val soft: Color,
    val surface: Color,
    val outline: Color,
    /** What "on" is filled with. Plain ink, unless Material You swaps it for the accent. */
    val acid: Color,
    val onAcid: Color,
    val acidText: Color,
) {
    /** What a shape's own edge is drawn with: full ink in Brick, the quiet outline in Flow. */
    val line: Color get() = if (brick) ink else outline
}

private fun fixedPalette(dark: Boolean, brick: Boolean) = when {
    !brick && dark -> WPalette(
        dark = true, brick = false,
        paper = Color(0xFF0A0A0A), ink = Color(0xFFF2F2EE), soft = Color(0xFF8A8A85),
        surface = Color(0xFF262625), outline = Color(0xFF4B4B48),
        acid = Color(0xFFF2F2EE), onAcid = Color(0xFF0A0A0A), acidText = Color(0xFFF2F2EE),
    )
    !brick -> WPalette(
        dark = false, brick = false,
        paper = Color(0xFFF2F2EE), ink = Color(0xFF0A0A0A), soft = Color(0xFF6C6C67),
        surface = Color(0xFFE3E3DD), outline = Color(0xFFC6C6BF),
        acid = Color(0xFF0A0A0A), onAcid = Color(0xFFF2F2EE), acidText = Color(0xFF0A0A0A),
    )
    dark -> WPalette(
        dark = true, brick = true,
        paper = Color(0xFF16181C), ink = Color(0xFFF2F2EE), soft = Color(0xFF8D9097),
        surface = Color(0xFF16181C), outline = Color(0xFF3A3D43),
        acid = Color(0xFFF2F2EE), onAcid = Color(0xFF16181C), acidText = Color(0xFFF2F2EE),
    )
    else -> WPalette(
        dark = false, brick = true,
        paper = Color(0xFFEFEFEA), ink = Color(0xFF0A0A0A), soft = Color(0xFF6C6C67),
        surface = Color(0xFFEFEFEA), outline = Color(0xFFC6C6BF),
        acid = Color(0xFF0A0A0A), onAcid = Color(0xFFEFEFEA), acidText = Color(0xFF0A0A0A),
    )
}

private fun dynamicPalette(c: Context, dark: Boolean, brick: Boolean): WPalette {
    val cs = if (dark) dynamicDarkColorScheme(c) else dynamicLightColorScheme(c)
    return WPalette(
        dark = dark, brick = brick,
        paper = cs.surface, ink = cs.onSurface, soft = cs.onSurfaceVariant,
        surface = if (brick) cs.surface else cs.surfaceContainerHigh, outline = cs.outlineVariant,
        acid = cs.primary, onAcid = cs.onPrimary, acidText = cs.primary,
    )
}

val LocalW = staticCompositionLocalOf { fixedPalette(true, false) }

@Composable
fun WdgtsTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    UiPrefs.load(ctx)
    val systemDark = isSystemInDarkTheme()
    // One look now: soft filled shapes on a tinted atmosphere. (The old Brick outline theme is no longer offered.)
    val brick = false
    val dark = when (UiPrefs.appearance) { "light" -> false; "dark" -> true; else -> systemDark }
    val you = UiPrefs.materialYou
    val palette = remember(dark, brick, you) { if (you) dynamicPalette(ctx, dark, brick) else fixedPalette(dark, brick) }

    // The system bars' icons follow the app's own light or dark, which may differ from the phone's.
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    CompositionLocalProvider(LocalW provides palette, content = content)
}

// ==========================================================
// TYPE
// Google Sans Flex for words, set sharp (ROND 0) and wide for headings: that is the editorial half of WDGTS.
// Geist Mono for every caption, the same face as the HUD.
// Each file is looked for first; a missing one falls back to the system font, so nothing crashes.
// ==========================================================
object WFonts {
    private val cache = HashMap<String, FontFamily>()
    private val present = HashMap<String, Boolean>()

    fun has(c: Context, path: String): Boolean = present.getOrPut(path) {
        runCatching { c.assets.open(path).close(); true }.getOrDefault(false)
    }

    private fun variable(c: Context, key: String, path: String, weight: Int, vararg s: FontVariation.Setting): FontFamily =
        cache.getOrPut(key) {
            if (!has(c, path)) FontFamily.Default
            else runCatching {
                FontFamily(Font(path, c.assets, FontWeight(weight), variationSettings = FontVariation.Settings(*s)))
            }.getOrDefault(FontFamily.Default)
        }

    /** Headings. Heavy, wide, sharp terminals. */
    fun display(c: Context, wdth: Float = 118f): FontFamily = variable(
        c, "display|$wdth", "fonts/display.ttf", 900,
        FontVariation.weight(900), FontVariation.width(wdth),
        FontVariation.Setting("ROND", 0f), FontVariation.Setting("opsz", 72f),
    )

    /** The big light titles on the poster of each screen. Light, wide, sharp. */
    fun poster(c: Context, wdth: Float = 112f): FontFamily = variable(
        c, "poster|$wdth", "fonts/display.ttf", 300,
        FontVariation.weight(300), FontVariation.width(wdth),
        FontVariation.Setting("ROND", 0f), FontVariation.Setting("opsz", 72f),
    )

    /** Running text. A little round so it stays friendly next to the heavy headings. */
    fun body(c: Context, weight: Int = 500): FontFamily = variable(
        c, "body|$weight", "fonts/display.ttf", weight,
        FontVariation.weight(weight), FontVariation.width(100f),
        FontVariation.Setting("ROND", 40f), FontVariation.Setting("opsz", 16f),
    )

    /** Captions: Geist Mono, found the way the HUD finds it. */
    fun mono(c: Context): FontFamily = cache.getOrPut("mono") {
        val file = runCatching { c.assets.list("fonts") }.getOrNull().orEmpty()
            .firstOrNull { it.contains("geist", true) && it.contains("mono", true) }
        if (file == null) FontFamily.Monospace
        else runCatching { FontFamily(Font("fonts/$file", c.assets, FontWeight.Medium)) }.getOrDefault(FontFamily.Monospace)
    }
}

// ==========================================================
// MOTION
// Material 3 Expressive's springs and nothing else: spatial specs move and reshape things and may overshoot a
// little, effects specs fade and recolour and never do. Switched off by "Reduce motion".
// ==========================================================
object WMotion {
    private val scheme: MotionScheme = MotionScheme.expressive()
    private val on get() = !UiPrefs.reducedMotion

    fun <T> fastSpatial(): FiniteAnimationSpec<T> = if (on) scheme.fastSpatialSpec() else snap()
    fun <T> spatial(): FiniteAnimationSpec<T> = if (on) scheme.defaultSpatialSpec() else snap()
    fun <T> slowSpatial(): FiniteAnimationSpec<T> = if (on) scheme.slowSpatialSpec() else snap()
    fun <T> fastEffects(): FiniteAnimationSpec<T> = if (on) scheme.fastEffectsSpec() else snap()
    fun <T> effects(): FiniteAnimationSpec<T> = if (on) scheme.defaultEffectsSpec() else snap()
    val enabled: Boolean get() = on
}
